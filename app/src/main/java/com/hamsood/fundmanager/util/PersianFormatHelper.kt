package com.hamsood.fundmanager.util

import java.text.SimpleDateFormat
import java.util.*

object PersianFormatHelper {
    private val weekDays = arrayOf("یکشنبه", "دوشنبه", "سه‌شنبه", "چهارشنبه", "پنج‌شنبه", "جمعه", "شنبه")
    private val monthNames = arrayOf(
        "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند"
    )

    fun getTodayFullPersianDate(): String {
        val cal = GregorianCalendar()
        val (jy, jm, jd) = gregorianToJalali(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
        val dayOfWeek = weekDays[cal.get(Calendar.DAY_OF_WEEK) - 1]
        val monthName = monthNames[(jm - 1).coerceIn(0, 11)]
        return toPersianDigits("$dayOfWeek، $jd $monthName $jy")
    }

    fun formatTimestampPersian(timestamp: Long): String {
        val cal = GregorianCalendar().apply { timeInMillis = timestamp }
        val (jy, jm, jd) = gregorianToJalali(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
        val timeStr = SimpleDateFormat("HH:mm", Locale.US).format(Date(timestamp))
        return toPersianDigits("$jy/${jm.toString().padStart(2, '0')}/${jd.toString().padStart(2, '0')} - $timeStr")
    }

    fun getCurrentMonthStartTimestamp(): Long {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -31)
        return cal.timeInMillis
    }

    private fun gregorianToJalali(gy: Int, gm: Int, gd: Int): Triple<Int, Int, Int> {
        val gdm = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
        val gy2 = if (gm > 2) gy + 1 else gy
        var days = 355666 + (365 * gy) + ((gy2 + 3) / 4) - ((gy2 + 99) / 100) + ((gy2 + 399) / 400) + gd + gdm[gm - 1]
        var jy = -1595 + (33 * (days / 12053))
        days %= 12053
        jy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            jy += (days - 1) / 365
            days = (days - 1) % 365
        }
        val jm: Int
        val jd: Int
        if (days < 186) {
            jm = 1 + (days / 31)
            jd = 1 + (days % 31)
        } else {
            jm = 7 + ((days - 186) / 30)
            jd = 1 + ((days - 186) % 30)
        }
        return Triple(jy, jm, jd)
    }

    fun toPersianDigits(input: String): String {
        return input
            .replace('0', '۰').replace('1', '۱').replace('2', '۲')
            .replace('3', '۳').replace('4', '۴').replace('5', '۵')
            .replace('6', '۶').replace('7', '۷').replace('8', '۸')
            .replace('9', '۹')
    }

    fun normalizeDigits(input: String): String {
        return input
            .replace('۰', '0').replace('۱', '1').replace('۲', '2')
            .replace('۳', '3').replace('۴', '4').replace('۵', '5')
            .replace('۶', '6').replace('۷', '7').replace('۸', '8').replace('۹', '9')
            .replace('٠', '0').replace('١', '1').replace('٢', '2')
            .replace('٣', '3').replace('٤', '4').replace('٥', '5')
            .replace('٦', '6').replace('٧', '7').replace('٨', '8').replace('٩', '9')
    }

    fun formatRialAsToman(amountInRial: Long): String {
        val toman = amountInRial / 10L
        val formatted = String.format(Locale.US, "%,d", toman)
        return "${toPersianDigits(formatted)} تومان"
    }

    fun formatShareUnits(units: Double): String {
        val str = if (units % 1.0 == 0.0) {
            units.toInt().toString()
        } else {
            String.format(Locale.US, "%.2f", units).trimEnd('0').trimEnd('.')
        }
        return toPersianDigits(str)
    }

    fun rialInputToTomanWords(rialInput: String): String {
        val cleanDigits = normalizeDigits(rialInput).filter { it.isDigit() }
        val rial = cleanDigits.toLongOrNull() ?: return "صفر تومان"
        if (rial < 10L) return "کمتر از یک تومان (مبلغ را به ریال وارد کنید)"
        val toman = rial / 10L
        val remainderRial = rial % 10L
        val words = numberToPersianWords(toman)
        return if (remainderRial == 0L) {
            "معادل: $words تومان"
        } else {
            "معادل: $words تومان و ${toPersianDigits(remainderRial.toString())} ریال"
        }
    }

    private fun numberToPersianWords(number: Long): String {
        if (number == 0L) return "صفر"
        val units = arrayOf("", "یک", "دو", "سه", "چهار", "پنج", "شش", "هفت", "هشت", "نه")
        val teens = arrayOf("ده", "یازده", "دوازده", "سیزده", "چهارده", "پانزده", "شانزده", "هفده", "هجده", "نوزده")
        val tens = arrayOf("", "", "بیست", "سی", "چهل", "پنجاه", "شصت", "هفتاد", "هشتاد", "نود")
        val hundreds = arrayOf("", "صد", "دویست", "سیصد", "چهارصد", "پانصد", "ششصد", "هفتصد", "هشتصد", "نهصد")
        val scales = arrayOf("", "هزار", "میلیون", "میلیارد", "هزار میلیارد")

        fun threeDigitsToWords(n: Int): String {
            val parts = mutableListOf<String>()
            val h = n / 100
            val rem = n % 100
            if (h > 0) parts.add(hundreds[h])
            if (rem in 10..19) {
                parts.add(teens[rem - 10])
            } else {
                val t = rem / 10
                val u = rem % 10
                if (t > 0) parts.add(tens[t])
                if (u > 0) parts.add(units[u])
            }
            return parts.joinToString(" و ")
        }

        var num = number
        var scaleIndex = 0
        val resultParts = mutableListOf<String>()

        while (num > 0 && scaleIndex < scales.size) {
            val chunk = (num % 1000).toInt()
            if (chunk > 0) {
                val chunkWords = threeDigitsToWords(chunk)
                val scaleWord = scales[scaleIndex]
                resultParts.add(0, if (scaleWord.isNotEmpty()) "$chunkWords $scaleWord" else chunkWords)
            }
            num /= 1000
            scaleIndex++
        }
        return resultParts.joinToString(" و ")
    }
}
