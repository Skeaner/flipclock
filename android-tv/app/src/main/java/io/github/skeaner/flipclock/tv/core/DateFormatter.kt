package io.github.skeaner.flipclock.tv.core

import java.util.Calendar
import java.util.Locale

/**
 * Direct Kotlin port of `_flipclock_format_date` in `srcs/flipclock.c`.
 *
 * Supported tokens:
 * - yyyy / yy / y
 * - MMMM / MMM / MM / M
 * - dd / d
 * - EEEE / EEE / EE / E
 * - '...' escaped literal text (use '' for a single apostrophe)
 */
object DateFormatter {
    private val WDAY_EN_SHORT = arrayOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
    private val WDAY_EN_FULL = arrayOf(
        "Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday"
    )
    private val WDAY_ZH_SHORT = arrayOf("周日", "周一", "周二", "周三", "周四", "周五", "周六")
    private val WDAY_ZH_FULL = arrayOf(
        "星期日", "星期一", "星期二", "星期三", "星期四", "星期五", "星期六"
    )

    private val MON_EN_SHORT = arrayOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
    )
    private val MON_EN_FULL = arrayOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December"
    )
    private val MON_ZH_SHORT = arrayOf(
        "1月", "2月", "3月", "4月", "5月", "6月",
        "7月", "8月", "9月", "10月", "11月", "12月"
    )
    private val MON_ZH_FULL = arrayOf(
        "一月", "二月", "三月", "四月", "五月", "六月",
        "七月", "八月", "九月", "十月", "十一月", "十二月"
    )

    fun format(pattern: String, lang: String, calendar: Calendar): String {
        val year = calendar.get(Calendar.YEAR)
        val monthZeroBased = calendar.get(Calendar.MONTH)
        val dayOfMonth = calendar.get(Calendar.DAY_OF_MONTH)
        // Calendar.SUNDAY == 1 .. Calendar.SATURDAY == 7 -> map to 0..6
        val dayOfWeekZeroSunday = (calendar.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY).coerceIn(0, 6)
        return format(pattern, lang, year, monthZeroBased, dayOfMonth, dayOfWeekZeroSunday)
    }

    fun format(
        pattern: String,
        lang: String,
        year: Int,
        monthZeroBased: Int,
        dayOfMonth: Int,
        dayOfWeekZeroSunday: Int
    ): String {
        val isZh = lang.equals("zh", ignoreCase = true)
        val mon = monthZeroBased.coerceIn(0, 11)
        val wday = dayOfWeekZeroSunday.coerceIn(0, 6)

        val out = StringBuilder(pattern.length + 16)
        var i = 0
        val n = pattern.length

        while (i < n) {
            val ch = pattern[i]
            if (ch == '\'') {
                i++
                if (i < n && pattern[i] == '\'') {
                    out.append('\'')
                    i++
                    continue
                }
                while (i < n) {
                    if (pattern[i] == '\'') {
                        if (i + 1 < n && pattern[i + 1] == '\'') {
                            out.append('\'')
                            i += 2
                        } else {
                            i++
                            break
                        }
                    } else {
                        out.append(pattern[i++])
                    }
                }
                continue
            }

            when (ch) {
                'y' -> {
                    var run = 0
                    while (i + run < n && pattern[i + run] == 'y') run++
                    when {
                        run >= 4 -> out.append(String.format(Locale.US, "%04d", year))
                        run == 2 -> out.append(String.format(Locale.US, "%02d", year % 100))
                        else -> out.append(year)
                    }
                    i += run
                }
                'M' -> {
                    var run = 0
                    while (i + run < n && pattern[i + run] == 'M') run++
                    when {
                        run >= 4 -> out.append(if (isZh) MON_ZH_FULL[mon] else MON_EN_FULL[mon])
                        run == 3 -> out.append(if (isZh) MON_ZH_SHORT[mon] else MON_EN_SHORT[mon])
                        run == 2 -> out.append(String.format(Locale.US, "%02d", mon + 1))
                        else -> out.append(mon + 1)
                    }
                    i += run
                }
                'd' -> {
                    var run = 0
                    while (i + run < n && pattern[i + run] == 'd') run++
                    if (run >= 2) {
                        out.append(String.format(Locale.US, "%02d", dayOfMonth))
                    } else {
                        out.append(dayOfMonth)
                    }
                    i += run
                }
                'E' -> {
                    var run = 0
                    while (i + run < n && pattern[i + run] == 'E') run++
                    if (run >= 4) {
                        out.append(if (isZh) WDAY_ZH_FULL[wday] else WDAY_EN_FULL[wday])
                    } else {
                        out.append(if (isZh) WDAY_ZH_SHORT[wday] else WDAY_EN_SHORT[wday])
                    }
                    i += run
                }
                else -> {
                    out.append(ch)
                    i++
                }
            }
        }
        return out.toString()
    }
}
