package com.hamsood.fundmanager.domain

import com.hamsood.fundmanager.data.*
import java.security.SecureRandom
import kotlin.math.roundToLong

data class MemberMonthlyPayout(
    val memberId: Long,
    val memberName: String,
    val wonShareUnitsInThisMonth: Double,   // مثلاً 1.0 برای یک سهم کامل یا 0.5 برای نصف سهم مشترک
    val totalShareUnitsInCycle: Double,
    val payableAmountRial: Long,
    val dependencyNote: String              // توضیح وابستگی در صورت برنده شدن سهم مشترک
)

class LotteryEngine(private val dao: FundDao) {
    private val secureRandom = SecureRandom()

    suspend fun runMonthlyDrawAndProcessCycle(cycle: Cycle): Result<List<MemberMonthlyPayout>> {
        if (cycle.status != CycleStatus.ACTIVE) {
            return Result.failure(Exception("این دوره قبلاً به پایان رسیده است."))
        }

        val allShares = dao.getSharesByCycle(cycle.cycleId)
        val allOwnerships = dao.getOwnershipsForShares(allShares.map { it.shareId })
        val ownershipsByShare = allOwnerships.groupBy { it.shareId }
        val allMembers = dao.getAllMembers().associateBy { it.memberId }
        val targetWinnersCount = cycle.winnersPerMonth

        val selectedWinningShares = mutableListOf<Share>()

        if (cycle.currentMonth == 1) {
            val managerShare = allShares.firstOrNull { it.isManagerPriority && it.wonInMonth == null }
            if (managerShare != null) {
                selectedWinningShares.add(managerShare)
            }

            val remainingSlots = targetWinnersCount - selectedWinningShares.size
            if (remainingSlots > 0) {
                val prevLastWinnersPool = allShares.filter {
                    it.isPrevCycleLastWinner && it.wonInMonth == null && it.shareId !in selectedWinningShares.map { s -> s.shareId }
                }.shuffled(secureRandom)

                selectedWinningShares.addAll(prevLastWinnersPool.take(remainingSlots))
            }

            val stillRemaining = targetWinnersCount - selectedWinningShares.size
            if (stillRemaining > 0) {
                val normalPool = allShares.filter {
                    it.wonInMonth == null && it.shareId !in selectedWinningShares.map { s -> s.shareId }
                }.shuffled(secureRandom)
                selectedWinningShares.addAll(normalPool.take(stillRemaining))
            }
        } else {
            val eligiblePool = allShares.filter { it.wonInMonth == null }.shuffled(secureRandom)
            if (eligiblePool.size < targetWinnersCount) {
                return Result.failure(Exception("تعداد سهم‌های باقی‌مانده کمتر از تعداد برندگان ماه است."))
            }
            selectedWinningShares.addAll(eligiblePool.take(targetWinnersCount))
        }

        val updatedShares = selectedWinningShares.map { it.copy(wonInMonth = cycle.currentMonth) }
        dao.updateShares(updatedShares)

        val totalMonthlyPoolRial = allShares.size * cycle.shareAmountRial
        val singleSharePayoutRial = totalMonthlyPoolRial / targetWinnersCount

        // محاسبه سهم هر فرد بر اساس مالکیت‌های مستقل یا مشترک در سهم‌های برنده شده این ماه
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

        val payouts = memberPayableRial.map { (memberId, payoutRial) ->
            val wonUnits = memberWonUnits[memberId] ?: 0.0
            val totalMemberUnits = allOwnerships.filter { it.memberId == memberId }.sumOf { it.percentage / 100.0 }
            val note = memberNotes[memberId]?.distinct()?.joinToString(" | ") ?: "سهم مستقل"

            dao.insertTransaction(
                FundTransaction(
                    cycleId = cycle.cycleId,
                    monthNumber = cycle.currentMonth,
                    memberId = memberId,
                    senderIdentifier = "PAYOUT_MONTH_${cycle.currentMonth}",
                    rawSmsBody = "پرداخت سهم برنده ماه ${cycle.currentMonth} ($note)",
                    amountRial = payoutRial,
                    type = TransactionType.PAYOUT,
                    source = PaymentSource.LOTTERY_PAYOUT,
                    smsHash = null,
                    timestamp = System.currentTimeMillis()
                )
            )

            MemberMonthlyPayout(
                memberId = memberId,
                memberName = allMembers[memberId]?.fullName ?: "عضو ناشناس",
                wonShareUnitsInThisMonth = wonUnits,
                totalShareUnitsInCycle = totalMemberUnits,
                payableAmountRial = payoutRial,
                dependencyNote = note
            )
        }

        if (cycle.currentMonth >= cycle.totalMonths) {
            dao.updateCycle(cycle.copy(status = CycleStatus.COMPLETED))
            autoMigrateToNextCycle(
                completedCycle = cycle,
                lastMonthWinningShares = updatedShares,
                ownershipsByShare = ownershipsByShare
            )
        } else {
            dao.updateCycle(cycle.copy(currentMonth = cycle.currentMonth + 1))
        }

        return Result.success(payouts)
    }

    private suspend fun autoMigrateToNextCycle(
        completedCycle: Cycle,
        lastMonthWinningShares: List<Share>,
        ownershipsByShare: Map<Long, List<ShareOwnership>>
    ) {
        val settings = dao.getSettings()
        val previousShares = dao.getSharesByCycle(completedCycle.cycleId)
        val lastMonthWonIds = lastMonthWinningShares.map { it.shareId }.toSet()

        val newCycleId = dao.insertCycle(
            Cycle(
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
            val hasManager = settings != null && oldOwners.any { it.memberId == settings.managerMemberId }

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
