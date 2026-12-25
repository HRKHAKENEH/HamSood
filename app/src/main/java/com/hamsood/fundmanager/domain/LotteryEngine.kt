package com.hamsood.fundmanager.domain

import com.hamsood.fundmanager.data.*
import com.hamsood.fundmanager.util.PersianFormatHelper
import kotlin.math.roundToLong

class PhysicalDrawProcessor(private val dao: FundDao) {

    suspend fun recordPhysicalDrawWinners(
        fund: Fund,
        cycle: Cycle,
        selectedWinningShares: List<Share>
    ): Result<List<WinnerPayoutRecord>> {
        if (cycle.status != CycleStatus.ACTIVE) {
            return Result.failure(Exception("این دوره قبلاً به پایان رسیده است."))
        }
        if (selectedWinningShares.size != cycle.winnersPerMonth) {
            return Result.failure(Exception("لطفاً دقیقاً ${cycle.winnersPerMonth} سهم برنده شده را انتخاب کنید."))
        }
        if (selectedWinningShares.any { it.wonInMonth != null }) {
            return Result.failure(Exception("یکی از سهم‌های انتخاب‌شده قبلاً در این دوره برنده شده است."))
        }

        val allShares = dao.getSharesByCycle(cycle.cycleId)
        val allOwnerships = dao.getOwnershipsForShares(allShares.map { it.shareId })
        val ownershipsByShare = allOwnerships.groupBy { it.shareId }
        val allMembers = dao.getMembersForFund(fund.fundId).associateBy { it.memberId }

        val updatedShares = selectedWinningShares.map { it.copy(wonInMonth = cycle.currentMonth) }
        dao.updateShares(updatedShares)

        val totalMonthlyPoolRial = allShares.size * cycle.shareAmountRial
        val singleSharePayoutRial = totalMonthlyPoolRial / cycle.winnersPerMonth

        val memberWonUnits = mutableMapOf<Long, Double>()
        val memberPayableRial = mutableMapOf<Long, Long>()
        val memberNotes = mutableMapOf<Long, MutableList<String>>()

        updatedShares.forEach { wonShare ->
            val owners = ownershipsByShare[wonShare.shareId] ?: emptyList()
            owners.forEach { own ->
                val ratio = own.percentage / 100.0
                val memberShareRial = (singleSharePayoutRial * ratio).roundToLong()
                memberWonUnits[own.memberId] = (memberWonUnits[own.memberId] ?: 0.0) + ratio
                memberPayableRial[own.memberId] = (memberPayableRial[own.memberId] ?: 0L) + memberShareRial

                if (wonShare.isSharedGroup) {
                    val partners = owners.joinToString(" + ") { o ->
                        "${allMembers[o.memberId]?.fullName ?: "عضو"} (${o.percentage.toInt()}٪)"
                    }
                    memberNotes.getOrPut(own.memberId) { mutableListOf() }
                        .add("سهم مشترک [${wonShare.shareLabel}]: $partners")
                }
            }
        }

        val createdRecords = mutableListOf<WinnerPayoutRecord>()

        memberPayableRial.forEach { (memberId, payoutRial) ->
            val member = allMembers[memberId]
            val memberName = member?.fullName ?: "عضو گرامی"
            val wonUnits = memberWonUnits[memberId] ?: 0.0
            val note = memberNotes[memberId]?.distinct()?.joinToString(" | ") ?: "سهم مستقل"
            val formattedToman = PersianFormatHelper.formatRialAsToman(payoutRial)
            val monthPersian = PersianFormatHelper.toPersianDigits(cycle.currentMonth.toString())
            val shebaInfo = if (!member?.shebaNumber.isNullOrBlank()) "\nشماره شبا ثبت‌شده: ${member?.shebaNumber}" else ""

            val smsTemplate = buildString {
                appendLine("جناب $memberName عزیز، سلام!")
                appendLine("برنده شدن شما را در قرعه‌کشی ماه $monthPersian (${fund.fundName}) صمیمانه تبریک می‌گوییم.")
                appendLine("میزان سهم برنده: ${PersianFormatHelper.formatShareUnits(wonUnits)} سهم ($note)")
                append("مبلغ قابل واریز: $formattedToman$shebaInfo\nبا آرزوی برکت و سلامتی.")
            }

            val record = WinnerPayoutRecord(
                fundId = fund.fundId,
                cycleId = cycle.cycleId,
                monthNumber = cycle.currentMonth,
                memberId = memberId,
                wonShareUnits = wonUnits,
                payableAmountRial = payoutRial,
                dependencyNote = note,
                congratulationSmsText = smsTemplate,
                transferStatus = PayoutTransferStatus.PENDING_TRANSFER
            )
            val recId = dao.insertWinnerPayoutRecord(record)
            createdRecords.add(record.copy(payoutId = recId))
        }

        if (cycle.currentMonth >= cycle.totalMonths) {
            dao.updateCycle(cycle.copy(status = CycleStatus.COMPLETED))
            autoMigrateToNextCycle(
                fund = fund,
                completedCycle = cycle,
                lastMonthWinningShares = updatedShares,
                ownershipsByShare = ownershipsByShare
            )
        } else {
            dao.updateCycle(cycle.copy(currentMonth = cycle.currentMonth + 1))
        }

        return Result.success(createdRecords)
    }

    suspend fun confirmPayoutTransferToWinner(record: WinnerPayoutRecord) {
        if (record.transferStatus == PayoutTransferStatus.TRANSFERRED) return

        val updatedRecord = record.copy(
            transferStatus = PayoutTransferStatus.TRANSFERRED,
            transferDate = System.currentTimeMillis()
        )
        dao.updateWinnerPayoutRecord(updatedRecord)

        dao.insertTransaction(
            FundTransaction(
                fundId = record.fundId,
                cycleId = record.cycleId,
                monthNumber = record.monthNumber,
                memberId = record.memberId,
                senderIdentifier = "PAYOUT_MONTH_${record.monthNumber}",
                rawSmsBody = "واریز وجه قرعه‌کشی ماه ${record.monthNumber} به حساب برنده (${record.dependencyNote})",
                amountRial = record.payableAmountRial,
                type = TransactionType.PAYOUT,
                source = PaymentSource.LOTTERY_PAYOUT,
                smsHash = null,
                timestamp = System.currentTimeMillis()
            )
        )
    }

    private suspend fun autoMigrateToNextCycle(
        fund: Fund,
        completedCycle: Cycle,
        lastMonthWinningShares: List<Share>,
        ownershipsByShare: Map<Long, List<ShareOwnership>>
    ) {
        val members = dao.getMembersForFund(fund.fundId)
        val managerId = members.firstOrNull { it.isManager }?.memberId
        val previousShares = dao.getSharesByCycle(completedCycle.cycleId)
        val lastMonthWonIds = lastMonthWinningShares.map { it.shareId }.toSet()

        val newCycleId = dao.insertCycle(
            Cycle(
                fundId = fund.fundId,
                cycleNumber = completedCycle.cycleNumber + 1,
                shareAmountRial = completedCycle.shareAmountRial,
                winnersPerMonth = completedCycle.winnersPerMonth,
                totalMonths = completedCycle.totalMonths,
                currentMonth = 1,
                status = CycleStatus.ACTIVE
            )
        )

        var managerPriorityAssigned = false
        val newOwnerships = mutableListOf<ShareOwnership>()

        previousShares.forEach { oldShare ->
            val oldOwners = ownershipsByShare[oldShare.shareId] ?: emptyList()
            val hasManager = managerId != null && oldOwners.any { it.memberId == managerId }

            var isManagerPrio = false
            if (!managerPriorityAssigned && hasManager) {
                isManagerPrio = true
                managerPriorityAssigned = true
            }

            val isPrevLastWin = !isManagerPrio && (oldShare.shareId in lastMonthWonIds)

            val newShareId = dao.insertShare(
                Share(
                    cycleId = newCycleId,
                    shareLabel = oldShare.shareLabel,
                    isSharedGroup = oldShare.isSharedGroup,
                    isManagerPriority = isManagerPrio,
                    isPrevCycleLastWinner = isPrevLastWin,
                    wonInMonth = null
                )
            )

            oldOwners.forEach { oldOwn ->
                newOwnerships.add(
                    ShareOwnership(
                        shareId = newShareId,
                        memberId = oldOwn.memberId,
                        percentage = oldOwn.percentage
                    )
                )
            }
        }

        if (newOwnerships.isNotEmpty()) {
            dao.insertShareOwnerships(newOwnerships)
        }
    }
}
