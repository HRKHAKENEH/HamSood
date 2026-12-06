package com.hamsood.fundmanager.domain

import com.hamsood.fundmanager.data.*
import java.security.SecureRandom

data class MemberMonthlyPayout(
    val memberId: Long,
    val memberName: String,
    val wonSharesCountInThisMonth: Int,
    val totalSharesInCycle: Int,
    val payableAmountRial: Long
)

class LotteryEngine(private val dao: FundDao) {
    private val secureRandom = SecureRandom()

    suspend fun runMonthlyDrawAndProcessCycle(cycle: Cycle): Result<List<MemberMonthlyPayout>> {
        if (cycle.status != CycleStatus.ACTIVE) {
            return Result.failure(Exception("این دوره قبلاً به پایان رسیده است."))
        }

        val allShares = dao.getSharesByCycle(cycle.cycleId)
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

        val payouts = updatedShares
            .groupBy { it.memberId }
            .map { (memberId, wonSharesNow) ->
                val countWonNow = wonSharesNow.size
                val payoutRial = singleSharePayoutRial * countWonNow

                dao.insertTransaction(
                    FundTransaction(
                        cycleId = cycle.cycleId,
                        monthNumber = cycle.currentMonth,
                        memberId = memberId,
                        senderIdentifier = "PAYOUT_MONTH_${cycle.currentMonth}",
                        rawSmsBody = "پرداخت سهم برنده قرعه‌کشی ماه ${cycle.currentMonth} ($countWonNow سهم)",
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
                    wonSharesCountInThisMonth = countWonNow,
                    totalSharesInCycle = allShares.count { it.memberId == memberId },
                    payableAmountRial = payoutRial
                )
            }

        if (cycle.currentMonth >= cycle.totalMonths) {
            dao.updateCycle(cycle.copy(status = CycleStatus.COMPLETED))
            autoMigrateToNextCycle(completedCycle = cycle, lastMonthWinningShares = updatedShares)
        } else {
            dao.updateCycle(cycle.copy(currentMonth = cycle.currentMonth + 1))
        }

        return Result.success(payouts)
    }

    private suspend fun autoMigrateToNextCycle(
        completedCycle: Cycle,
        lastMonthWinningShares: List<Share>
    ) {
        val settings = dao.getSettings()
        val previousShares = dao.getSharesByCycle(completedCycle.cycleId)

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

        val lastMonthWinCountByMember = lastMonthWinningShares.groupingBy { it.memberId }.eachCount().toMutableMap()
        var managerPriorityAssigned = false

        val newCycleShares = previousShares.map { oldShare ->
            var isManagerPrio = false
            var isPrevLastWin = false

            if (!managerPriorityAssigned && settings != null && oldShare.memberId == settings.managerMemberId) {
                isManagerPrio = true
                managerPriorityAssigned = true
            } else {
                val remainingPriorityCount = lastMonthWinCountByMember[oldShare.memberId] ?: 0
                if (remainingPriorityCount > 0) {
                    isPrevLastWin = true
                    lastMonthWinCountByMember[oldShare.memberId] = remainingPriorityCount - 1
                }
            }

            Share(
                cycleId = newCycleId,
                memberId = oldShare.memberId,
                isManagerPriority = isManagerPrio,
                isPrevCycleLastWinner = isPrevLastWin,
                wonInMonth = null
            )
        }

        dao.insertShares(newCycleShares)
    }
}
