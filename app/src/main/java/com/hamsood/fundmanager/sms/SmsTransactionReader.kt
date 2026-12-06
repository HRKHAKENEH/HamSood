package com.hamsood.fundmanager.sms

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Telephony
import androidx.core.content.ContextCompat
import com.hamsood.fundmanager.data.FundDao
import com.hamsood.fundmanager.data.FundTransaction
import com.hamsood.fundmanager.data.PaymentSource
import com.hamsood.fundmanager.data.TransactionType
import com.hamsood.fundmanager.util.PersianFormatHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.MessageDigest

class SmsTransactionReader(
    private val context: Context,
    private val dao: FundDao
) {
    /**
     * خواندن پیامک‌های واریزی مربوط به ماه جاری از روی تمامی حساب‌های بانکی تعریف‌شده برای صندوق
     */
    suspend fun syncCurrentMonthSmsForFund(fundId: Long, cycleId: Long, monthNumber: Int): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val hasPermission = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_SMS
            ) == PackageManager.PERMISSION_GRANTED

            if (!hasPermission) {
                return@withContext Result.failure(Exception("مجوز خواندن پیامک صادر نشده است. لطفاً دسترسی پیامک را تایید کنید."))
            }

            val fundBankAccounts = dao.getBankAccountsForFund(fundId)
            if (fundBankAccounts.isEmpty()) {
                return@withContext Result.failure(Exception("ابتدا در تب تنظیمات، حداقل یک حساب بانکی و سرشماره بانک برای صندوق تعریف کنید."))
            }

            val fundMemberIds = dao.getMembersForFund(fundId).map { it.memberId }.toSet()
            val memberAccounts = dao.getAllMemberAccounts().filter { it.memberId in fundMemberIds }
            var newlyAddedCount = 0
            val monthStartTimestamp = PersianFormatHelper.getCurrentMonthStartTimestamp()

            val uri = Telephony.Sms.Inbox.CONTENT_URI
            val projection = arrayOf(Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.DATE)
            val selection = "${Telephony.Sms.DATE} >= ?"
            val selectionArgs = arrayOf(monthStartTimestamp.toString())

            context.contentResolver.query(uri, projection, selection, selectionArgs, "${Telephony.Sms.DATE} DESC")?.use { cursor ->
                val addrIdx = cursor.getColumnIndex(Telephony.Sms.ADDRESS)
                val bodyIdx = cursor.getColumnIndex(Telephony.Sms.BODY)
                val dateIdx = cursor.getColumnIndex(Telephony.Sms.DATE)
                if (addrIdx == -1 || bodyIdx == -1 || dateIdx == -1) return@use

                while (cursor.moveToNext()) {
                    val address = cursor.getString(addrIdx) ?: ""
                    val body = cursor.getString(bodyIdx) ?: continue
                    val date = cursor.getLong(dateIdx)

                    val normalizedBody = PersianFormatHelper.normalizeDigits(body)

                    // بررسی تطابق پیامک با یکی از حساب‌های بانکی صندوق
                    val matchedFundBank = fundBankAccounts.firstOrNull { bankAcc ->
                        val senderMatch = bankAcc.smsSender.isBlank() ||
                            address.contains(bankAcc.smsSender.trim(), ignoreCase = true)
                        val accountMatch = bankAcc.accountNumber.isBlank() ||
                            normalizedBody.contains(PersianFormatHelper.normalizeDigits(bankAcc.accountNumber).trim())
                        senderMatch && accountMatch
                    } ?: continue

                    if (!isDepositSms(body)) continue

                    val hash = sha256("$fundId-$date-$body")
                    if (dao.isSmsAlreadyProcessed(hash)) continue

                    val amountRial = extractAmountRial(body) ?: continue
                    val senderAccount = extractSenderAccount(body)

                    val matchedMemberId = memberAccounts.firstOrNull { acc ->
                        val cleanAcc = PersianFormatHelper.normalizeDigits(acc.accountOrCardIdentifier).trim()
                        cleanAcc.isNotEmpty() && senderAccount != null && senderAccount.endsWith(cleanAcc)
                    }?.memberId

                    dao.insertTransaction(
                        FundTransaction(
                            fundId = fundId,
                            cycleId = cycleId,
                            monthNumber = monthNumber,
                            memberId = matchedMemberId,
                            senderIdentifier = senderAccount ?: "نامشخص",
                            destinationAccount = "${matchedFundBank.bankTitle} (${matchedFundBank.accountNumber})",
                            rawSmsBody = body,
                            amountRial = amountRial,
                            type = TransactionType.DEPOSIT,
                            source = PaymentSource.SMS_AUTO,
                            smsHash = hash,
                            timestamp = date
                        )
                    )
                    newlyAddedCount++
                }
            }
            Result.success(newlyAddedCount)
        } catch (e: SecurityException) {
            Result.failure(Exception("دسترسی به پیامک‌ها مسدود است: ${e.localizedMessage}"))
        } catch (e: Exception) {
            Result.failure(Exception("خطا در پردازش پیامک‌ها: ${e.localizedMessage}"))
        }
    }

    private fun isDepositSms(text: String): Boolean {
        val normalized = PersianFormatHelper.normalizeDigits(text)
        return normalized.contains("واریز") || normalized.contains("بستانکار") || normalized.contains("+")
    }

    private fun extractAmountRial(text: String): Long? {
        val normalized = PersianFormatHelper.normalizeDigits(text).replace(",", "").replace("،", "")
        val rialPattern = Regex("(\\d{5,14})\\s*ریال")
        rialPattern.find(normalized)?.groupValues?.get(1)?.toLongOrNull()?.let { return it }

        val prefixPattern = Regex("(?:واریز|مبلغ|\\+)[:\\s]*(\\d{5,14})")
        return prefixPattern.find(normalized)?.groupValues?.get(1)?.toLongOrNull()
    }

    private fun extractSenderAccount(text: String): String? {
        val normalized = PersianFormatHelper.normalizeDigits(text)
        val regex = Regex("(?:از|مبدا|کارت|حساب)[:\\s*]*(\\d{4,16})")
        return regex.find(normalized)?.groupValues?.get(1)
    }

    private fun sha256(input: String): String {
        return MessageDigest.getInstance("SHA-256")
            .digest(input.toByteArray())
            .joinToString("") { "%02x".format(it) }
    }
}
