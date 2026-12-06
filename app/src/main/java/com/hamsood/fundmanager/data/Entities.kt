package com.hamsood.fundmanager.data

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class CycleStatus { ACTIVE, COMPLETED }
enum class TransactionType { DEPOSIT, PAYOUT }
enum class PaymentSource { SMS_AUTO, MANUAL_CASH, LOTTERY_PAYOUT }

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

/**
 * هر رکورد Share یک سهم کامل در قرعه‌کشی است که می‌تواند متعلق به یک نفر (۱۰۰٪)
 * یا مشترک بین چند نفر (با درصدهای مشخص در جدول ShareOwnership) باشد.
 */
@Entity(tableName = "shares")
data class Share(
    @PrimaryKey(autoGenerate = true) val shareId: Long = 0,
    val cycleId: Long,
    val shareLabel: String = "",                // مثلاً "سهم مستقل" یا "سهم مشترک گروه الف"
    val isSharedGroup: Boolean = false,         // آیا این سهم بین چند نفر تقسیم شده است؟
    val isManagerPriority: Boolean = false,
    val isPrevCycleLastWinner: Boolean = false,
    val wonInMonth: Int? = null
)

/**
 * جدول مالکیت و وابستگی شرکای هر سهم (پشتیبانی از سهم‌های مستقل ۱۰۰٪ و سهم‌های مشترک کسری)
 */
@Entity(tableName = "share_ownerships")
data class ShareOwnership(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val shareId: Long,
    val memberId: Long,
    val percentage: Double // مثلاً 100.0 برای سهم کامل، یا 50.0 و 50.0 برای سهم مشترک بین دو نفر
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
