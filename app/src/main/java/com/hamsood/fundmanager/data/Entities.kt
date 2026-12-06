package com.hamsood.fundmanager.data

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class CycleStatus { ACTIVE, COMPLETED }
enum class TransactionType { DEPOSIT, PAYOUT }
enum class PaymentSource { SMS_AUTO, MANUAL_CASH, LOTTERY_PAYOUT }
enum class PayoutTransferStatus { PENDING_TRANSFER, TRANSFERRED }

@Entity(tableName = "fund_settings")
data class FundSettings(
    @PrimaryKey val id: Int = 1,
    val fundName: String,
    val targetSmsSender: String,
    val targetAccountNumber: String,
    val expectedMembersCount: Int = 0,
    val managerMemberId: Long,
    val fingerprintEnabled: Boolean = true
)

@Entity(tableName = "members")
data class Member(
    @PrimaryKey(autoGenerate = true) val memberId: Long = 0,
    val fullName: String,
    val phoneNumber: String,
    val shebaNumber: String = "",
    val isManager: Boolean = false
)

@Entity(tableName = "member_accounts")
data class MemberAccount(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val memberId: Long,
    val accountOrCardIdentifier: String
)

@Entity(tableName = "cycles")
data class Cycle(
    @PrimaryKey(autoGenerate = true) val cycleId: Long = 0,
    val cycleNumber: Int,
    val shareAmountRial: Long,
    val winnersPerMonth: Int,
    val totalMonths: Int,
    val currentMonth: Int = 1,
    val status: CycleStatus = CycleStatus.ACTIVE
)

@Entity(tableName = "shares")
data class Share(
    @PrimaryKey(autoGenerate = true) val shareId: Long = 0,
    val cycleId: Long,
    val shareLabel: String = "",
    val isSharedGroup: Boolean = false,
    val isManagerPriority: Boolean = false,
    val isPrevCycleLastWinner: Boolean = false,
    val wonInMonth: Int? = null
)

@Entity(tableName = "share_ownerships")
data class ShareOwnership(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val shareId: Long,
    val memberId: Long,
    val percentage: Double
)

@Entity(tableName = "winner_payout_records")
data class WinnerPayoutRecord(
    @PrimaryKey(autoGenerate = true) val payoutId: Long = 0,
    val cycleId: Long,
    val monthNumber: Int,
    val memberId: Long,
    val wonShareUnits: Double,
    val payableAmountRial: Long,
    val dependencyNote: String,
    val congratulationSmsText: String,
    val transferStatus: PayoutTransferStatus = PayoutTransferStatus.PENDING_TRANSFER,
    val transferDate: Long? = null
)

@Entity(tableName = "transactions")
data class FundTransaction(
    @PrimaryKey(autoGenerate = true) val txId: Long = 0,
    val cycleId: Long,
    val monthNumber: Int,
    val memberId: Long?,
    val senderIdentifier: String?,
    val rawSmsBody: String? = null,
    val amountRial: Long,
    val type: TransactionType = TransactionType.DEPOSIT,
    val source: PaymentSource,
    val smsHash: String?,
    val timestamp: Long
)
