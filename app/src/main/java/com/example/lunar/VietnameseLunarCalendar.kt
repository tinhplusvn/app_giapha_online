package com.example.lunar

import java.util.Calendar
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.sin

data class LunarDate(
    val day: Int,
    val month: Int,
    val year: Int,
    val isLeap: Boolean
) {
    fun formatShort(): String = "%02d/%02d ÂL".format(day, month) + if (isLeap) " (nhuận)" else ""
    fun formatFull(): String =
        "Ngày $day tháng $month" + (if (isLeap) " nhuận" else "") + " năm ${VietnameseLunarCalendar.canChiYear(year)} Âm lịch"
}

data class SolarDate(
    val day: Int,
    val month: Int,
    val year: Int
) {
    fun formatShort(): String = "%02d/%02d/%04d".format(day, month, year)

    fun toCalendarStartOfDay(): Calendar = Calendar.getInstance(VIETNAM_TZ).apply {
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, month - 1)
        set(Calendar.DAY_OF_MONTH, day)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }

    companion object {
        val VIETNAM_TZ: TimeZone = TimeZone.getTimeZone("Asia/Ho_Chi_Minh")

        fun today(): SolarDate {
            val cal = Calendar.getInstance(VIETNAM_TZ)
            return SolarDate(
                day = cal.get(Calendar.DAY_OF_MONTH),
                month = cal.get(Calendar.MONTH) + 1,
                year = cal.get(Calendar.YEAR)
            )
        }
    }
}

/**
 * Pure Kotlin Vietnamese Lunar Calendar converter based on the astronomical
 * algorithm published by Ho Ngoc Duc (UTC+7 Hanoi/Ho Chi Minh timezone).
 */
object VietnameseLunarCalendar {
    private const val TZ_HOURS = 7.0
    private val CAN = arrayOf("Giáp", "Ất", "Bính", "Đinh", "Mậu", "Kỷ", "Canh", "Tân", "Nhâm", "Quý")
    private val CHI = arrayOf("Tý", "Sửu", "Dần", "Mão", "Thìn", "Tỵ", "Ngọ", "Mùi", "Thân", "Dậu", "Tuất", "Hợi")

    fun canChiYear(lunarYear: Int): String {
        val canIndex = ((lunarYear + 6) % 10 + 10) % 10
        val chiIndex = ((lunarYear + 8) % 12 + 12) % 12
        return "${CAN[canIndex]} ${CHI[chiIndex]}"
    }

    fun jdFromDate(dd: Int, mm: Int, yy: Int): Long {
        val a = floor((14 - mm) / 12.0).toLong()
        val y = yy + 4800L - a
        val m = mm + 12L * a - 3L
        var jd = dd + floor((153 * m + 2) / 5.0).toLong() + 365L * y + y / 4L - y / 100L + y / 400L - 32045L
        if (jd < 2299161L) {
            jd = dd + floor((153 * m + 2) / 5.0).toLong() + 365L * y + y / 4L - 32083L
        }
        return jd
    }

    fun jdToDate(jd: Long): SolarDate {
        val a: Long
        val b: Long
        val c: Long
        if (jd > 2299160L) {
            a = jd + 32044L
            b = floor((4 * a + 3) / 146097.0).toLong()
            c = a - floor((b * 146097) / 4.0).toLong()
        } else {
            b = 0L
            c = jd + 32082L
        }
        val d = floor((4 * c + 3) / 1461.0).toLong()
        val e = c - floor((1461 * d) / 4.0).toLong()
        val m = floor((5 * e + 2) / 153.0).toLong()
        val day = (e - floor((153 * m + 2) / 5.0).toLong() + 1L).toInt()
        val month = (m + 3L - 12L * floor(m / 10.0).toLong()).toInt()
        val year = (b * 100L + d - 4800L + floor(m / 10.0).toLong()).toInt()
        return SolarDate(day = day, month = month, year = year)
    }

    private fun getNewMoonDay(k: Long, timeZone: Double): Long {
        val t = k / 1236.85
        val t2 = t * t
        val t3 = t2 * t
        val dr = PI / 180.0
        var jd1 = 2415020.75933 + 29.53058868 * k + 0.0001178 * t2 - 0.000000155 * t3
        jd1 += 0.00033 * sin((166.56 + 132.87 * t - 0.009173 * t2) * dr)
        val m = 359.2242 + 29.10535608 * k - 0.0000333 * t2 - 0.00000347 * t3
        val mpr = 306.0253 + 385.81691806 * k + 0.0107306 * t2 + 0.00001236 * t3
        val f = 21.2964 + 390.67050646 * k - 0.0016528 * t2 - 0.00000239 * t3
        var c1 = (0.1734 - 0.000393 * t) * sin(m * dr) + 0.0021 * sin(2 * dr * m)
        c1 = c1 - 0.4068 * sin(mpr * dr) + 0.0161 * sin(dr * 2 * mpr)
        c1 -= 0.0004 * sin(dr * 3 * mpr)
        c1 = c1 + 0.0104 * sin(dr * 2 * f) - 0.0051 * sin(dr * (m + mpr))
        c1 = c1 - 0.0074 * sin(dr * (m - mpr)) + 0.0004 * sin(dr * (2 * f + m))
        c1 = c1 - 0.0004 * sin(dr * (2 * f - m)) - 0.0006 * sin(dr * (2 * f + mpr))
        c1 = c1 + 0.0010 * sin(dr * (2 * f - mpr)) + 0.0005 * sin(dr * (2 * mpr + m))
        val deltaT = if (t < -11.0) {
            0.001 + 0.000839 * t + 0.0002261 * t2 - 0.00000845 * t3 - 0.000000081 * t * t3
        } else {
            -0.000278 + 0.000265 * t + 0.000262 * t2
        }
        val jdNew = jd1 + c1 - deltaT
        return floor(jdNew + 0.5 + timeZone / 24.0).toLong()
    }

    private fun getSunLongitude(jdn: Long, timeZone: Double): Int {
        val t = (jdn - 2451545.5 - timeZone / 24.0) / 36525.0
        val t2 = t * t
        val dr = PI / 180.0
        val m = 357.52910 + 35999.05030 * t - 0.0001559 * t2 - 0.00000048 * t * t2
        val l0 = 280.46645 + 36000.76983 * t + 0.0003032 * t2
        var dl = (1.914600 - 0.004817 * t - 0.000014 * t2) * sin(dr * m)
        dl += (0.019993 - 0.000101 * t) * sin(dr * 2 * m) + 0.000290 * sin(dr * 3 * m)
        var l = l0 + dl
        l *= dr
        l -= PI * 2 * floor(l / (PI * 2))
        return floor(l / PI * 6).toInt()
    }

    private fun getLunarMonth11(yy: Int, timeZone: Double): Long {
        val off = jdFromDate(31, 12, yy) - 2415021L
        val k = floor(off / 29.530588853).toLong()
        var nm = getNewMoonDay(k, timeZone)
        val sunLong = getSunLongitude(nm, timeZone)
        if (sunLong >= 9) {
            nm = getNewMoonDay(k - 1, timeZone)
        }
        return nm
    }

    private fun getLeapMonthOffset(a11: Long, timeZone: Double): Int {
        val k = floor((a11 - 2415021.076998695) / 29.530588853 + 0.5).toLong()
        var last: Int
        var i = 1
        var arc = getSunLongitude(getNewMoonDay(k + i, timeZone), timeZone)
        do {
            last = arc
            i++
            arc = getSunLongitude(getNewMoonDay(k + i, timeZone), timeZone)
        } while (arc != last && i < 14)
        return i - 1
    }

    fun convertSolar2Lunar(solar: SolarDate, timeZone: Double = TZ_HOURS): LunarDate {
        val dayNumber = jdFromDate(solar.day, solar.month, solar.year)
        val k = floor((dayNumber - 2415021.076998695) / 29.530588853).toLong()
        var monthStart = getNewMoonDay(k + 1, timeZone)
        if (monthStart > dayNumber) {
            monthStart = getNewMoonDay(k, timeZone)
        }
        var a11 = getLunarMonth11(solar.year, timeZone)
        var b11 = a11
        var lunarYear: Int
        if (a11 >= monthStart) {
            lunarYear = solar.year
            a11 = getLunarMonth11(solar.year - 1, timeZone)
        } else {
            lunarYear = solar.year + 1
            b11 = getLunarMonth11(solar.year + 1, timeZone)
        }
        val lunarDay = (dayNumber - monthStart + 1).toInt()
        val diff = floor((monthStart - a11) / 29.0).toInt()
        var lunarLeap = false
        var lunarMonth = diff + 11
        if (b11 - a11 > 365L) {
            val leapMonthDiff = getLeapMonthOffset(a11, timeZone)
            if (diff >= leapMonthDiff) {
                lunarMonth = diff + 10
                if (diff == leapMonthDiff) {
                    lunarLeap = true
                }
            }
        }
        if (lunarMonth > 12) lunarMonth -= 12
        if (lunarMonth >= 11 && diff < 4) lunarYear -= 1
        return LunarDate(lunarDay, lunarMonth, lunarYear, lunarLeap)
    }

    fun convertLunar2Solar(
        lunarDay: Int,
        lunarMonth: Int,
        lunarYear: Int,
        lunarLeap: Boolean = false,
        timeZone: Double = TZ_HOURS
    ): SolarDate {
        val a11: Long
        val b11: Long
        if (lunarMonth < 11) {
            a11 = getLunarMonth11(lunarYear - 1, timeZone)
            b11 = getLunarMonth11(lunarYear, timeZone)
        } else {
            a11 = getLunarMonth11(lunarYear, timeZone)
            b11 = getLunarMonth11(lunarYear + 1, timeZone)
        }
        val k = floor(0.5 + (a11 - 2415021.076998695) / 29.530588853).toLong()
        var off = lunarMonth - 11
        if (off < 0) off += 12
        if (b11 - a11 > 365L) {
            val leapOff = getLeapMonthOffset(a11, timeZone)
            var leapMonth = leapOff - 2
            if (leapMonth < 0) leapMonth += 12
            if (lunarLeap && lunarMonth != leapMonth) {
                return SolarDate(0, 0, 0)
            } else if (lunarLeap || off >= leapOff) {
                off += 1
            }
        }
        val monthStart = getNewMoonDay(k + off, timeZone)
        val nextMonthStart = getNewMoonDay(k + off + 1, timeZone)
        val maxDayInMonth = (nextMonthStart - monthStart).toInt().coerceAtLeast(29)
        val safeDay = lunarDay.coerceIn(1, maxDayInMonth)
        return jdToDate(monthStart + safeDay - 1)
    }

    /**
     * Returns the next upcoming Solar date and days remaining for a lunar death anniversary.
     */
    fun nextAnniversaryOccurrence(
        lunarDay: Int,
        lunarMonth: Int,
        referenceSolar: SolarDate = SolarDate.today()
    ): Pair<SolarDate, Int> {
        val refJd = jdFromDate(referenceSolar.day, referenceSolar.month, referenceSolar.year)
        val currentLunar = convertSolar2Lunar(referenceSolar)
        var bestSolar: SolarDate? = null
        var bestDays = Int.MAX_VALUE

        for (yearOffset in 0..2) {
            val candidateLunarYear = currentLunar.year + yearOffset
            val solar = convertLunar2Solar(lunarDay, lunarMonth, candidateLunarYear, false)
            if (solar.year == 0) continue
            val candJd = jdFromDate(solar.day, solar.month, solar.year)
            val diff = (candJd - refJd).toInt()
            if (diff >= 0 && diff < bestDays) {
                bestDays = diff
                bestSolar = solar
            }
        }

        val fallback = convertLunar2Solar(lunarDay, lunarMonth, currentLunar.year + 1, false)
        return (bestSolar ?: fallback) to if (bestDays == Int.MAX_VALUE) 0 else bestDays
    }
}
