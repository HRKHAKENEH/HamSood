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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.MessageDigest

class SmsTransactionReader(
    private val context: Context,
    private val dao: FundDao
) {
    suspend fun syncSmsTransactions(cycleId: Long, monthNumber: Int, fromTimestamp: Long): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val hasPermission = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_SMS
            ) == PackageManager.PERMISSION_GRANTED

            if (!hasPermission) {
                return@withContext Result.failure(Exception("مجوز خواندن پیامک صادر نشده است. لطفاً دسترسی پیامک را تایید کنید."))
            }

            val settings = dao.getSettings()
                ?: return@withContext Result.failure(Exception("ابتدا در تب تنظیمات، سرشماره بانک را ذخیره کنید."))

            val memberAccounts = dao.getAllMemberAccounts()
            var newlyAddedCount = 0

            val uri = Telephony.Sms.Inbox.CONTENT_URI
            val projection = arrayOf(Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.DATE)

            val senderFilter = settings.targetSmsSender.trim()
            val selection = if (senderFilter.isNotEmpty()) {
                "${Telephony.Sms.ADDRESS} LIKE ? AND ${Telephony.Sms.DATE} >= ?"
            } else {
                "${Telephony.Sms.DATE} >= ?"
            }

            val selectionArgs = if (senderFilter.isNotEmpty()) {
                arrayOf("%$senderFilter%", fromTimestamp.toString())
            } else {
                arrayOf(fromTimestamp.toString())
            }

            context.contentResolver.query(uri, projection, selection, selectionArgs, "${Telephony.Sms.DATE} ASC")?.use { cursor ->
                val bodyIdx = cursor.getColumnIndex(Telephony.Sms.BODY)
                val dateIdx = cursor.getColumnIndex(Telephony.Sms.DATE)
                if (bodyIdx == -1 || dateIdx == -1) return@use

                while (cursor.moveToNext()) {
                    val body = cursor.getString(bodyIdx) ?: continue
                    val date = cursor.getLong(dateIdx)

                    val targetAcc = settings.targetAccountNumber.trim()
                    if (targetAcc.isNotEmpty() && !normalizeDigits(body).contains(normalizeDigits(targetAcc))) {
                        continue
                    }

                    if (!isDepositSms(body)) continue

                    val hash = sha256("$date-$body")
                    if (dao.isSmsAlreadyProcessed(hash)) continue

                    val amountRial = extractAmountRial(body) ?: continue
                    val senderAccount = extractSenderAccount(body)

                    val matchedMemberId = memberAccounts.firstOrNull { acc ->
                        val cleanAcc = normalizeDigits(acc.accountOrCardIdentifier).trim()
                        cleanAcc.isNotEmpty() && senderAccount != null && senderAccount.endsWith(cleanAcc)
                    }?.memberId

                    dao.insertTransaction(
                        FundTransaction(
                            cycleId = cycleId,
                            monthNumber = monthNumber,
                            memberId = matchedMemberId,
                            senderIdentifier = senderAccount ?: "نامشخص",
                            rawSmsBody = body.take(160),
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
        val normalized = normalizeDigits(text)
        return normalized.contains("واریز") || normalized.contains("بستانکار") || normalized.contains("+")
    }

    private fun extractAmountRial(text: String): Long? {
        val normalized = normalizeDigits(text).replace(",", "").replace("،", "")
        val rialPattern = Regex("(\\d{5,14})\\s*ریال")
        rialPattern.find(normalized)?.groupValues?.get(1)?.toLongOrNull()?.let { return it }

        val prefixPattern = Regex("(?:واریز|مبلغ|\\+)[:\\s]*(\\d{5,14})")
        return prefixPattern.find(normalized)?.groupValues?.get(1)?.toLongOrNull()
    }

    private fun extractSenderAccount(text: String): String? {
        val normalized = normalizeDigits(text)
        val regex = Regex("(?:از|مبدا|کارت|حساب)[:\\s*]*(\\d{4,16})")
        return regex.find(normalized)?.groupValues?.get(1)
    }

    private fun normalizeDigits(input: String): String {
        return input
            .replace('۰', '0').replace('۱', '1').replace('۲', '2')
            .replace('۳', '3').replace('۴', '4').replace('۵', '5')
            .replace('۶', '6').replace('۷', '7').replace('۸', '8').replace('۹', '9')
            .replace('٠', '0').replace('١', '1').replace('٢', '2')
            .replace('٣', '3').replace('٤', '4').replace('٥', '5')
            .replace('٦', '6').replace('٧', '7').replace('٨', '8').replace('٩', '9')
    }

    private fun sha256(input: String): String {
        return MessageDigest.getInstance("SHA-256")
            .digest(input.toByteArray())
            .joinToString("") { "%02x".format(it) }
    }
}
