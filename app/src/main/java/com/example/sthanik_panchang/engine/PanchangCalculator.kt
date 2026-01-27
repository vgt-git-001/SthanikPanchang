package com.example.sthanik_panchang.engine

import com.example.sthanik_panchang.localization.PanchangLocalizer
import com.example.sthanik_panchang.model.AppPreferences
import com.example.sthanik_panchang.model.LocationData
import com.example.sthanik_panchang.model.LunarMonthSystem
import com.example.sthanik_panchang.model.Muhurta
import com.example.sthanik_panchang.model.PanchangElement
import com.example.sthanik_panchang.model.SthanikPanchang
import com.example.sthanik_panchang.model.TimeWindow
import swisseph.SwissEph
import swisseph.SweConst
import swisseph.DblObj
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.floor

class PanchangCalculator(private val swe: SwissEph) {

    fun calculate(timestamp: Long, location: LocationData, prefs: AppPreferences, localizer: PanchangLocalizer): SthanikPanchang {
        val zoneId = ZoneId.of(location.timezoneId)
        val jd = unixTimestampToJd(timestamp)

        // Find the sunrise preceding or at the current time to get the correct Vara
        var sunriseJd = calculateSunriseSunset(jd, location, SweConst.SE_CALC_RISE)
        if (sunriseJd > jd + 0.0001) { // Small epsilon to handle precision
            sunriseJd = calculateSunriseSunset(jd - 1.0, location, SweConst.SE_CALC_RISE)
        }
        
        val sunsetJd = calculateSunriseSunset(sunriseJd, location, SweConst.SE_CALC_SET)
        val nextSunriseJd = calculateSunriseSunset(sunsetJd, location, SweConst.SE_CALC_RISE)
        
        val moonriseJd = calculateMoonriseMoonset(sunriseJd, location, SweConst.SE_CALC_RISE)
        val moonsetJd = calculateMoonriseMoonset(sunriseJd, location, SweConst.SE_CALC_SET)

        val tithi = calculateTithiWithEnding(jd, localizer, prefs.lunarMonthSystem)
        val nakshatra = calculateNakshatraWithEnding(jd, localizer)
        val yoga = calculateYogaWithEnding(jd, localizer)
        val karana = calculateKaranaWithEnding(jd, localizer)
        val vara = calculateVara(jd, localizer)

        // Sunrise Tithi for labels
        val sunriseTithi = calculateTithiWithEnding(sunriseJd, localizer, prefs.lunarMonthSystem)
        val sunriseTithiName = sunriseTithi.name
        val sunriseTithiNum = sunriseTithi.number
        val sunrisePaksha = localizer.getPakshaName(floor(getTithiValueAt(sunriseJd) / 12.0).toInt() + 1)

        val dayOfWeek = java.util.Calendar.getInstance().apply { timeInMillis = jdToUnixTimestamp(sunriseJd) }.get(java.util.Calendar.DAY_OF_WEEK)
        val kalaPeriods = calculateKalaPeriods(sunriseJd, sunsetJd, dayOfWeek, zoneId, localizer)
        val currentUtcTimestamp = timestamp
        val muhurtas = calculateMuhurtas(sunriseJd, sunsetJd, nextSunriseJd, currentUtcTimestamp, zoneId, localizer)
        
        val abhijitStartJd = sunriseJd + (sunsetJd - sunriseJd) * (7.0 / 15.0)
        val abhijitEndJd = sunriseJd + (sunsetJd - sunriseJd) * (8.0 / 15.0)
        val abhijitMuhurta = TimeWindow(
            name = localizer.getMuhurtaName(8),
            startTimeLocal = formatLocalTime(jdToUnixTimestamp(abhijitStartJd), zoneId),
            endTimeLocal = formatLocalTime(jdToUnixTimestamp(abhijitEndJd), zoneId)
        )

        val sunPos = DoubleArray(6)
        val moonPos = DoubleArray(6)
        val serr = StringBuffer()
        swe.swe_calc_ut(jd, SweConst.SE_SUN, SweConst.SEFLG_SWIEPH or SweConst.SEFLG_SIDEREAL, sunPos, serr)
        swe.swe_calc_ut(jd, SweConst.SE_MOON, SweConst.SEFLG_SWIEPH or SweConst.SEFLG_SIDEREAL, moonPos, serr)

        val monthInfo = calculateLunarMonthWithAdhika(jd, prefs.lunarMonthSystem, localizer)
        val ritu = calculateRitu(sunPos[0], localizer)
        val ayana = calculateAyana(sunPos[0], localizer)

        // Shaka & Samvatsara Logic
        val calendar = java.util.Calendar.getInstance()
        calendar.timeInMillis = timestamp
        val year = calendar.get(java.util.Calendar.YEAR)
        val gMonth = calendar.get(java.util.Calendar.MONTH) + 1
        
        var shakaYear = year - 78
        if (gMonth < 3 || (gMonth == 3 && monthInfo.number >= 12)) {
            shakaYear = year - 79
        }
        
        val samvatsaraIdx = (shakaYear + 11) % 60
        val samvatsaraName = localizer.getSamvatsaraName(samvatsaraIdx)

        return SthanikPanchang(
            date = getDayStartTimestamp(jdToUnixTimestamp(sunriseJd), zoneId),
            julianDate = jd,
            sunrise = jdToUnixTimestamp(sunriseJd),
            sunset = jdToUnixTimestamp(sunsetJd),
            moonrise = moonriseJd?.let { jdToUnixTimestamp(it) },
            moonset = moonsetJd?.let { jdToUnixTimestamp(it) },
            tithi = tithi.copy(endTimeLocal = formatLocalTime(tithi.endTimeUtc, zoneId)),
            nakshatra = nakshatra.copy(endTimeLocal = formatLocalTime(nakshatra.endTimeUtc, zoneId)),
            yoga = yoga.copy(endTimeLocal = formatLocalTime(yoga.endTimeUtc, zoneId)),
            karana = karana.copy(endTimeLocal = formatLocalTime(karana.endTimeUtc, zoneId)),
            vara = vara.copy(endTimeLocal = formatLocalTime(vara.endTimeUtc, zoneId)),
            paksha = localizer.getPakshaName(floor(getTithiValueAt(jd) / 12.0).toInt() + 1),
            lunarMonth = localizer.getMonthName(monthInfo.number, monthInfo.isAdhika),
            lunarMonthNumber = monthInfo.number,
            isAdhika = monthInfo.isAdhika,
            ritu = ritu,
            ayana = ayana,
            shakaSamvat = shakaYear,
            samvatsara = samvatsaraName,
            sunriseTithiName = sunriseTithiName,
            sunriseTithiNumber = sunriseTithiNum,
            sunrisePaksha = sunrisePaksha,
            sunRashi = localizer.getRashiName(floor((sunPos[0] + 360.0) % 360.0 / 30.0).toInt() + 1),
            moonRashi = localizer.getRashiName(floor((moonPos[0] + 360.0) % 360.0 / 30.0).toInt() + 1),
            muhurtas = muhurtas,
            abhijitMuhurta = abhijitMuhurta,
            rahuKaalam = kalaPeriods["Rahu"],
            yamaganda = kalaPeriods["Yama"],
            gulikaKaalam = kalaPeriods["Gulika"],
            labels = localizer.labels,
            isCalculated = true
        )
    }

    private data class MonthInfo(val name: String, val number: Int, val isAdhika: Boolean)

    private fun calculateLunarMonthWithAdhika(jd: Double, system: LunarMonthSystem, localizer: PanchangLocalizer): MonthInfo {
        val prevNM = findNewMoon(jd, -1)
        val nextNM = findNewMoon(jd, 1)
        
        val sunPosPrev = DoubleArray(6)
        val sunPosNext = DoubleArray(6)
        swe.swe_calc_ut(prevNM, SweConst.SE_SUN, SweConst.SEFLG_SWIEPH or SweConst.SEFLG_SIDEREAL, sunPosPrev, StringBuffer())
        swe.swe_calc_ut(nextNM, SweConst.SE_SUN, SweConst.SEFLG_SWIEPH or SweConst.SEFLG_SIDEREAL, sunPosNext, StringBuffer())
        
        val rashiPrev = floor(sunPosPrev[0] / 30.0).toInt()
        val rashiNext = floor(sunPosNext[0] / 30.0).toInt()
        
        val isAdhika = rashiPrev == rashiNext
        
        val amantaIdx = (rashiPrev + 1) % 12
        
        var finalIdx = amantaIdx
        if (system == LunarMonthSystem.PURNIMANTA) {
            val tithiValue = getTithiValueAt(jd)
            if (tithiValue >= 180.0) {
                finalIdx = (amantaIdx + 1) % 12
            }
        }

        val monthNum = finalIdx + 1
        return MonthInfo(localizer.getMonthName(monthNum, isAdhika), monthNum, isAdhika)
    }

    private fun findNewMoon(jd: Double, direction: Int): Double {
        var currentJd = jd
        fun getDiff(t: Double): Double {
            val sun = DoubleArray(6); val moon = DoubleArray(6)
            swe.swe_calc_ut(t, SweConst.SE_SUN, SweConst.SEFLG_SWIEPH, sun, StringBuffer())
            swe.swe_calc_ut(t, SweConst.SE_MOON, SweConst.SEFLG_SWIEPH, moon, StringBuffer())
            var d = moon[0] - sun[0]; while (d < 0) d += 360.0; return d % 360.0
        }
        if (direction > 0) currentJd += (360.0 - getDiff(currentJd)) / 12.0 else currentJd -= getDiff(currentJd) / 12.0
        return findCrossingTime(currentJd - 2.0, 0.0) { getDiff(it) }
    }

    private fun getTithiValueAt(tjd: Double): Double {
        val sun = DoubleArray(6); val moon = DoubleArray(6)
        swe.swe_calc_ut(tjd, SweConst.SE_SUN, SweConst.SEFLG_SWIEPH, sun, StringBuffer())
        swe.swe_calc_ut(tjd, SweConst.SE_MOON, SweConst.SEFLG_SWIEPH, moon, StringBuffer())
        var d = moon[0] - sun[0]; while (d < 0) d += 360.0; return d % 360.0
    }

    private fun calculateRitu(sunLong: Double, localizer: PanchangLocalizer): String {
        val rituIdx = (floor(((sunLong + 30.0) % 360.0) / 60.0).toInt() % 6) + 1
        return localizer.getRituName(rituIdx)
    }

    private fun calculateAyana(sunLong: Double, localizer: PanchangLocalizer) = localizer.getAyanaName(((sunLong + 360.0) % 360.0) in 270.0..360.0 || ((sunLong + 360.0) % 360.0) in 0.0..90.0)

    private fun calculateKalaPeriods(sunriseJd: Double, sunsetJd: Double, dayOfWeek: Int, zoneId: ZoneId, localizer: PanchangLocalizer): Map<String, TimeWindow> {
        val segment = (sunsetJd - sunriseJd) / 8.0
        val labels = localizer.labels
        fun getWindow(segNum: Int, name: String) = TimeWindow(name, formatLocalTime(jdToUnixTimestamp(sunriseJd + (segNum - 1) * segment), zoneId), formatLocalTime(jdToUnixTimestamp(sunriseJd + segment * segNum), zoneId))
        val rahuMap = mapOf(1 to 2, 2 to 7, 3 to 5, 4 to 6, 5 to 4, 6 to 3, 7 to 8)
        val yamaMap = mapOf(1 to 5, 2 to 6, 3 to 2, 4 to 3, 5 to 7, 6 to 4, 7 to 1)
        val gulikaMap = mapOf(1 to 3, 2 to 4, 3 to 6, 4 to 7, 5 to 5, 6 to 2, 7 to 8)
        return mapOf("Rahu" to getWindow(rahuMap[dayOfWeek] ?: 1, labels.rahuKaalam), "Yama" to getWindow(yamaMap[dayOfWeek] ?: 1, labels.yamaganda), "Gulika" to getWindow(gulikaMap[dayOfWeek] ?: 1, labels.gulikaKaalam))
    }

    private fun calculateMuhurtas(sunriseJd: Double, sunsetJd: Double, nextSunriseJd: Double, currentUtcTimestamp: Long, zoneId: ZoneId, localizer: PanchangLocalizer): List<Muhurta> {
        val dayMuhurtaDuration = (sunsetJd - sunriseJd) / 15.0
        val nightMuhurtaDuration = (nextSunriseJd - sunsetJd) / 15.0
        val muhurtas = mutableListOf<Muhurta>()
        for (i in 0 until 30) {
            val startJd = if (i < 15) sunriseJd + i * dayMuhurtaDuration else sunsetJd + (i - 15) * nightMuhurtaDuration
            val endJd = if (i < 15) sunriseJd + (i + 1) * dayMuhurtaDuration else sunsetJd + (i - 14) * nightMuhurtaDuration
            
            val startMs = jdToUnixTimestamp(startJd)
            val endMs = jdToUnixTimestamp(endJd)
            
            muhurtas.add(Muhurta(
                number = i + 1,
                name = localizer.getMuhurtaName(i + 1),
                startTimeUtc = startMs,
                endTimeUtc = endMs,
                startTimeLocal = formatLocalTime(startMs, zoneId),
                endTimeLocal = formatLocalTime(endMs, zoneId),
                isCurrent = currentUtcTimestamp in startMs until endMs
            ))
        }
        return muhurtas
    }

    private fun calculateSunriseSunset(jd: Double, loc: LocationData, event: Int): Double {
        val res = DblObj()
        val serr = StringBuffer()
        val ret = swe.swe_rise_trans(jd, SweConst.SE_SUN, null, SweConst.SEFLG_SWIEPH, event, doubleArrayOf(loc.longitude, loc.latitude, loc.altitude), 0.0, 0.0, res, serr)
        return if (ret >= 0) res.`val` else jd
    }

    private fun calculateMoonriseMoonset(jd: Double, loc: LocationData, event: Int): Double? {
        val res = DblObj()
        val serr = StringBuffer()
        val ret = swe.swe_rise_trans(jd, SweConst.SE_MOON, null, SweConst.SEFLG_SWIEPH, event, doubleArrayOf(loc.longitude, loc.latitude, loc.altitude), 0.0, 0.0, res, serr)
        return if (ret >= 0) res.`val` else null
    }

    private fun calculateTithiWithEnding(jd: Double, localizer: PanchangLocalizer, system: LunarMonthSystem = LunarMonthSystem.AMANTA): PanchangElement {
        val val1 = getTithiValueAt(jd)
        val num = floor(val1 / 12.0).toInt() + 1
        val displayNum = if (system == LunarMonthSystem.PURNIMANTA) {
            if (num > 15) num - 15 else num
        } else num
        
        val endJd = findCrossingTime(jd, floor(val1 / 12.0 + 1.0) * 12.0) { getTithiValueAt(it) }
        val durationMs = (endJd - jd) * 24.0 * 60.0 * 60.0 * 1000.0
        
        return PanchangElement(
            number = displayNum,
            name = localizer.getTithiName(displayNum),
            progress = (val1 % 12.0) / 12.0,
            endTimeUtc = jdToUnixTimestamp(endJd),
            endTimeLocal = "", // Will be filled later
            durationMinutes = durationMs / (60.0 * 1000.0)
        )
    }

    private fun calculateNakshatraWithEnding(jd: Double, localizer: PanchangLocalizer): PanchangElement {
        fun getNakVal(tjd: Double): Double {
            val moonPos = DoubleArray(6)
            swe.swe_calc_ut(tjd, SweConst.SE_MOON, SweConst.SEFLG_SWIEPH or SweConst.SEFLG_SIDEREAL, moonPos, StringBuffer())
            return (moonPos[0] + 360.0) % 360.0
        }
        val val1 = getNakVal(jd)
        val num = floor(val1 / (360.0 / 27.0)).toInt() + 1
        val endJd = findCrossingTime(jd, (num * 360.0 / 27.0)) { getNakVal(it) }
        val durationMs = (endJd - jd) * 24.0 * 60.0 * 60.0 * 1000.0
        
        return PanchangElement(
            number = num,
            name = localizer.getNakshatraName(num),
            progress = (val1 % (360.0 / 27.0)) / (360.0 / 27.0),
            endTimeUtc = jdToUnixTimestamp(endJd),
            endTimeLocal = "",
            durationMinutes = durationMs / (60.0 * 1000.0)
        )
    }

    private fun calculateYogaWithEnding(jd: Double, localizer: PanchangLocalizer): PanchangElement {
        fun getYogaVal(tjd: Double): Double {
            val sun = DoubleArray(6); val moon = DoubleArray(6)
            swe.swe_calc_ut(tjd, SweConst.SE_SUN, SweConst.SEFLG_SWIEPH or SweConst.SEFLG_SIDEREAL, sun, StringBuffer())
            swe.swe_calc_ut(tjd, SweConst.SE_MOON, SweConst.SEFLG_SWIEPH or SweConst.SEFLG_SIDEREAL, moon, StringBuffer())
            return (sun[0] + moon[0] + 360.0) % 360.0
        }
        val val1 = getYogaVal(jd)
        val num = floor(val1 / (360.0 / 27.0)).toInt() + 1
        val endJd = findCrossingTime(jd, (num * 360.0 / 27.0)) { getYogaVal(it) }
        val durationMs = (endJd - jd) * 24.0 * 60.0 * 60.0 * 1000.0

        return PanchangElement(
            number = num,
            name = localizer.getYogaName(num),
            progress = (val1 % (360.0 / 27.0)) / (360.0 / 27.0),
            endTimeUtc = jdToUnixTimestamp(endJd),
            endTimeLocal = "",
            durationMinutes = durationMs / (60.0 * 1000.0)
        )
    }

    private fun calculateKaranaWithEnding(jd: Double, localizer: PanchangLocalizer): PanchangElement {
        val val1 = getTithiValueAt(jd)
        val num = floor(val1 / 6.0).toInt() + 1
        val endJd = findCrossingTime(jd, floor(val1 / 6.0 + 1.0) * 6.0) { getTithiValueAt(it) }
        val durationMs = (endJd - jd) * 24.0 * 60.0 * 60.0 * 1000.0

        return PanchangElement(
            number = num,
            name = localizer.getKaranaName(num),
            progress = (val1 % 6.0) / 6.0,
            endTimeUtc = jdToUnixTimestamp(endJd),
            endTimeLocal = "",
            durationMinutes = durationMs / (60.0 * 1000.0)
        )
    }

    private fun calculateVara(jd: Double, localizer: PanchangLocalizer): PanchangElement {
        val dayOfWeek = (floor(jd + 0.5).toInt() + 1) % 7 + 1
        val nextDayJd = floor(jd + 0.5) + 0.5
        return PanchangElement(
            number = dayOfWeek,
            name = localizer.getVaraName(dayOfWeek),
            progress = 0.0,
            endTimeUtc = jdToUnixTimestamp(nextDayJd),
            endTimeLocal = "",
            durationMinutes = 1440.0
        )
    }

    private fun findCrossingTime(jd: Double, target: Double, func: (Double) -> Double): Double {
        var low = jd
        var high = jd + 1.5
        var mid = low
        val targetNorm = (target + 360.0) % 360.0
        
        for (i in 0 until 30) {
            mid = (low + high) / 2.0
            val cur = func(mid)
            
            var diff = cur - targetNorm
            while (diff > 180.0) diff -= 360.0
            while (diff < -180.0) diff += 360.0
            
            if (diff < 0) low = mid else high = mid
        }
        return mid
    }

    private fun unixTimestampToJd(timestamp: Long): Double = timestamp / 86400000.0 + 2440587.5
    private fun jdToUnixTimestamp(jd: Double): Long = ((jd - 2440587.5) * 86400000.0).toLong()
    private fun getDayStartTimestamp(timestamp: Long, zoneId: ZoneId): Long {
        return LocalDateTime.ofInstant(Instant.ofEpochMilli(timestamp), zoneId)
            .toLocalDate().atStartOfDay(zoneId).toInstant().toEpochMilli()
    }

    private fun formatLocalTime(timestamp: Long, zoneId: ZoneId): String {
        return LocalDateTime.ofInstant(Instant.ofEpochMilli(timestamp), zoneId)
            .format(DateTimeFormatter.ofPattern("HH:mm"))
    }
}
