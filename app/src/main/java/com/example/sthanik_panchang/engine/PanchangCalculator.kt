package com.example.sthanik_panchang.engine

import com.example.sthanik_panchang.localization.PanchangLocalizer
import com.example.sthanik_panchang.model.AppPreferences
import com.example.sthanik_panchang.model.LocationData
import com.example.sthanik_panchang.model.LunarMonthSystem
import com.example.sthanik_panchang.model.Muhurta
import com.example.sthanik_panchang.model.PanchangElement
import com.example.sthanik_panchang.model.PlanetPosition
import com.example.sthanik_panchang.model.PlanetTransit
import com.example.sthanik_panchang.model.SthanikPanchang
import com.example.sthanik_panchang.model.TimeWindow
import com.example.sthanik_panchang.model.VedicTime
import com.example.sthanik_panchang.model.YearSystem
import com.example.sthanik_panchang.model.Prahara
import swisseph.SwissEph
import swisseph.SweConst
import swisseph.DblObj
import swisseph.SweDate
import swisseph.SwissLib
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.floor
import kotlin.math.roundToInt

class PanchangCalculator(private val swe: SwissEph) {

    fun calculate(timestamp: Long, location: LocationData, prefs: AppPreferences, localizer: PanchangLocalizer): SthanikPanchang {
        val zoneId = ZoneId.of(location.timezoneId ?: "Asia/Kolkata")
        val jd = unixTimestampToJd(timestamp)

        // Delta T and GMST
        val deltaT = SweDate.getDeltaT(jd)
        val gmst = SwissLib().swe_sidtime(jd)

        // Find the sunrise preceding or at the current time to get the correct Vara
        var sunriseJd = calculateSunriseSunset(jd, location, SweConst.SE_CALC_RISE)
        if (sunriseJd > jd + 0.0001) { // Small epsilon to handle precision
            sunriseJd = calculateSunriseSunset(jd - 1.0, location, SweConst.SE_CALC_RISE)
        }

        val sunsetJd = calculateSunriseSunset(sunriseJd, location, SweConst.SE_CALC_SET)
        val nextSunriseJd = calculateSunriseSunset(sunsetJd, location, SweConst.SE_CALC_RISE)

        val moonriseJd = calculateMoonriseMoonset(sunriseJd, location, SweConst.SE_CALC_RISE)
        val moonsetJd = calculateMoonriseMoonset(sunriseJd, location, SweConst.SE_CALC_SET)

        // Calculate Dinamana (Day Duration) and Ratrimana (Night Duration)
        // Calculated independently using actual sunrise/sunset times to reflect solar day length variations.
        val dayDurationJd = sunsetJd - sunriseJd
        val nightDurationJd = nextSunriseJd - sunsetJd

        val dinamana = formatDuration(dayDurationJd)
        val ratrimana = formatDuration(nightDurationJd)

        // Madhyahna and Madhyaratri
        val madhyahnaJd = (sunriseJd + sunsetJd) / 2.0
        val madhyaratriJd = (sunsetJd + nextSunriseJd) / 2.0

        // Sandhya Times (Twilight)
        val nauticalDawnJd = calculateTwilight(sunriseJd - 0.1, location, SweConst.SE_CALC_RISE, SweConst.SE_BIT_NAUTIC_TWILIGHT)
        val nauticalDuskJd = calculateTwilight(sunsetJd, location, SweConst.SE_CALC_SET, SweConst.SE_BIT_NAUTIC_TWILIGHT)

        val pratahSandhya = TimeWindow(
            name = localizer.labels.pratahSandhya,
            startTimeLocal = formatLocalTime(jdToUnixTimestamp(nauticalDawnJd), zoneId),
            endTimeLocal = formatLocalTime(jdToUnixTimestamp(sunriseJd), zoneId)
        )
        val sayamSandhya = TimeWindow(
            name = localizer.labels.sayamSandhya,
            startTimeLocal = formatLocalTime(jdToUnixTimestamp(sunsetJd), zoneId),
            endTimeLocal = formatLocalTime(jdToUnixTimestamp(nauticalDuskJd), zoneId)
        )

        // Vedic Clock Calculation
        val sunriseUtcMs = jdToUnixTimestamp(sunriseJd)
        var elapsedSeconds = (timestamp - sunriseUtcMs) / 1000.0
        if (elapsedSeconds < 0) elapsedSeconds += 86400.0
        
        val totalGhati = elapsedSeconds / 1440.0
        val ghati = floor(totalGhati).toInt()
        val remGhatiFrac = totalGhati - ghati
        val totalPala = remGhatiFrac * 60.0
        val pala = floor(totalPala).toInt()
        val remPalaFrac = totalPala - pala
        val vipala = floor(remPalaFrac * 60.0).toInt()
        
        val vedicTime = VedicTime(
            ghati = ghati,
            pala = pala,
            vipala = vipala,
            formatted = "%02d : %02d : %02d".format(ghati, pala, vipala)
        )

        val tithi = calculateTithiWithEnding(jd, localizer, prefs.lunarMonthSystem)
        val nakshatra = calculateNakshatraWithEnding(jd, localizer)
        val yoga = calculateYogaWithEnding(jd, localizer)
        val karana = calculateKaranaWithEnding(jd, localizer)
        val vara = calculateVara(jd, localizer)

        // Sunrise Tithi for labels
        val sunriseTithi = calculateTithiWithEnding(sunriseJd, localizer, prefs.lunarMonthSystem)
        val sunriseTithiName = sunriseTithi.name
        val sunriseTithiNum = sunriseTithi.number
        
        // Paksha logic
        val tithiValueAtSunrise = getTithiValueAt(sunriseJd)
        val sunrisePakshaNum = floor(tithiValueAtSunrise / 12.0).toInt() + 1
        val sunrisePaksha = localizer.getPakshaName(sunrisePakshaNum)

        val calendar = java.util.Calendar.getInstance()
        calendar.timeInMillis = timestamp
        val year = calendar.get(java.util.Calendar.YEAR)
        val gregMonth = calendar.get(java.util.Calendar.MONTH)

        val dayOfWeek = calendar.get(java.util.Calendar.DAY_OF_WEEK)
        val kalaPeriods = calculateKalaPeriods(sunriseJd, sunsetJd, dayOfWeek, zoneId, localizer)
        val muhurtas = calculateMuhurtas(sunriseJd, sunsetJd, nextSunriseJd, timestamp, zoneId, localizer)
        val praharas = calculatePraharas(sunriseJd, sunsetJd, nextSunriseJd, timestamp, zoneId, localizer)
        
        val abhijitStartJd = sunriseJd + (sunsetJd - sunriseJd) * (7.0 / 15.0)
        val abhijitEndJd = sunriseJd + (sunsetJd - sunriseJd) * (8.0 / 15.0)
        val abhijitMuhurta = TimeWindow(
            name = localizer.getMuhurtaName(8),
            startTimeLocal = formatLocalTime(jdToUnixTimestamp(abhijitStartJd), zoneId),
            endTimeLocal = formatLocalTime(jdToUnixTimestamp(abhijitEndJd), zoneId)
        )

        val sunPos = DoubleArray(6)
        val moonPos = DoubleArray(6)
        swe.swe_calc_ut(jd, SweConst.SE_SUN, SweConst.SEFLG_SWIEPH or SweConst.SEFLG_SIDEREAL, sunPos, StringBuffer(256))
        swe.swe_calc_ut(jd, SweConst.SE_MOON, SweConst.SEFLG_SWIEPH or SweConst.SEFLG_SIDEREAL, moonPos, StringBuffer(256))

        val monthInfo = calculateLunarMonthWithAdhika(jd, prefs.lunarMonthSystem, localizer)
        val ritu = calculateRitu(sunPos[0], localizer)
        val ayana = calculateAyana(sunPos[0], localizer)

        // Year and Samvatsara Logic - Reverting to baseline commit math
        val currentAmantaMonth = calculateLunarMonthWithAdhika(jd, LunarMonthSystem.AMANTA, localizer)
        val monthNum = currentAmantaMonth.number
        val tithiValue = getTithiValueAt(jd)
        val tithiNum = (floor(tithiValue / 12.0).toInt() % 30) + 1
        
        val isBeforeShakaNY = (monthNum >= 10 && gregMonth <= 4)
        val shakaYear = if (isBeforeShakaNY) year - 79 else year - 78
        val shakaSamvatsaraIdx = (shakaYear + 11) % 60
        
        val isBeforeVikramNY = isBeforeShakaNY && !(monthNum == 12 && tithiNum >= 16)
        val vikramYear = if (isBeforeVikramNY) year + 56 else year + 57
        val vikramSamvatsaraIdx = (vikramYear + 9) % 60

        val displaySamvatsaraIdx = if (prefs.yearSystem == YearSystem.VIKRAM) {
            vikramSamvatsaraIdx
        } else {
            shakaSamvatsaraIdx
        }

        val varaTransits = calculateTransitsInWindow(sunriseJd, nextSunriseJd, zoneId, localizer)
        val dayStartJd = floor(jd - 0.5) + 0.5
        val dayEndJd = dayStartJd + 1.0
        val julianTransits = calculateTransitsInWindow(dayStartJd, dayEndJd, zoneId, localizer)
        val planetPositions = calculatePlanetPositions(jd, localizer)

        return SthanikPanchang(
            date = getDayStartTimestamp(jdToUnixTimestamp(sunriseJd), zoneId),
            julianDate = jd,
            gmst = gmst,
            deltaT = deltaT,
            sunrise = jdToUnixTimestamp(sunriseJd),
            sunset = jdToUnixTimestamp(sunsetJd),
            madhyahna = jdToUnixTimestamp(madhyahnaJd),
            madhyaratri = jdToUnixTimestamp(madhyaratriJd),
            moonrise = moonriseJd?.let { jdToUnixTimestamp(it) },
            moonset = moonsetJd?.let { jdToUnixTimestamp(it) },
            dayDuration = dinamana,
            nightDuration = ratrimana,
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
            vikramSamvat = vikramYear,
            samvatsara = localizer.getSamvatsaraName(displaySamvatsaraIdx),
            shakaSamvatsaraName = localizer.getSamvatsaraName(shakaSamvatsaraIdx),
            vikramSamvatsaraName = localizer.getSamvatsaraName(vikramSamvatsaraIdx),
            sunriseTithiName = sunriseTithiName,
            sunriseTithiNumber = sunriseTithiNum,
            sunrisePaksha = sunrisePaksha,
            sunRashi = localizer.getRashiName(floor((sunPos[0] + 360.0) % 360.0 / 30.0).toInt() + 1),
            moonRashi = localizer.getRashiName(floor((moonPos[0] + 360.0) % 360.0 / 30.0).toInt() + 1),
            muhurtas = muhurtas,
            praharas = praharas,
            currentPrahara = praharas.find { it.isCurrent },
            abhijitMuhurta = abhijitMuhurta,
            rahuKaalam = kalaPeriods["Rahu"],
            yamaganda = kalaPeriods["Yama"],
            gulikaKaalam = kalaPeriods["Gulika"],
            pratahSandhya = pratahSandhya,
            sayamSandhya = sayamSandhya,
            vedicTime = vedicTime,
            varaTransits = varaTransits,
            julianTransits = julianTransits,
            planetPositions = planetPositions,
            labels = localizer.labels,
            isCalculated = true
        )
    }

    private fun formatDuration(durationJd: Double): String {
        // Round to nearest minute for display to avoid sum-to-24 visual discrepancies
        val totalMinutes = (durationJd * 1440.0).roundToInt()
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        return "%02d:%02d".format(hours, minutes)
    }

    private data class MonthInfo(val name: String, val number: Int, val isAdhika: Boolean)

    private fun calculateLunarMonthWithAdhika(jd: Double, system: LunarMonthSystem, localizer: PanchangLocalizer): MonthInfo {
        val prevNM = findNewMoon(jd, -1)
        val nextNM = findNewMoon(jd, 1)
        
        val sunPosPrev = DoubleArray(6)
        val sunPosNext = DoubleArray(6)
        val serr = StringBuffer(256)
        swe.swe_calc_ut(prevNM, SweConst.SE_SUN, SweConst.SEFLG_SWIEPH or SweConst.SEFLG_SIDEREAL, sunPosPrev, serr)
        swe.swe_calc_ut(nextNM, SweConst.SE_SUN, SweConst.SEFLG_SWIEPH or SweConst.SEFLG_SIDEREAL, sunPosNext, serr)
        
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
            val serr = StringBuffer(256)
            swe.swe_calc_ut(t, SweConst.SE_SUN, SweConst.SEFLG_SWIEPH, sun, serr)
            swe.swe_calc_ut(t, SweConst.SE_MOON, SweConst.SEFLG_SWIEPH, moon, serr)
            var d = moon[0] - sun[0]; while (d < 0) d += 360.0; return d % 360.0
        }
        if (direction > 0) currentJd += (360.0 - getDiff(currentJd)) / 12.0 else currentJd -= getDiff(currentJd) / 12.0
        return findCrossingTime(currentJd - 2.0, 0.0) { getDiff(it) }
    }

    private fun getTithiValueAt(tjd: Double): Double {
        val sun = DoubleArray(6); val moon = DoubleArray(6)
        val serr = StringBuffer(256)
        swe.swe_calc_ut(tjd, SweConst.SE_SUN, SweConst.SEFLG_SWIEPH, sun, serr)
        swe.swe_calc_ut(tjd, SweConst.SE_MOON, SweConst.SEFLG_SWIEPH, moon, serr)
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
        fun getWindow(segNum: Int, name: String) = TimeWindow(name, formatLocalTime(jdToUnixTimestamp(sunriseJd + (segNum - 1) * segment), zoneId), formatLocalTime(jdToUnixTimestamp(sunriseJd + segNum * segment), zoneId))
        val rahuMap = mapOf(1 to 8, 2 to 2, 3 to 7, 4 to 5, 5 to 6, 6 to 4, 7 to 3)
        val yamaMap = mapOf(1 to 5, 2 to 4, 3 to 3, 4 to 2, 5 to 7, 6 to 6, 7 to 1)
        val gulikaMap = mapOf(1 to 7, 2 to 6, 3 to 5, 4 to 4, 5 to 3, 6 to 2, 7 to 1)
        return mapOf("Rahu" to getWindow(rahuMap[dayOfWeek] ?: 1, labels.rahuKaalam), "Yama" to getWindow(yamaMap[dayOfWeek] ?: 1, labels.yamaganda), "Gulika" to getWindow(gulikaMap[dayOfWeek] ?: 1, labels.gulikaKaalam))
    }

    private fun calculateMuhurtas(sunriseJd: Double, sunsetJd: Double, nextSunriseJd: Double, currentUtcTimestamp: Long, zoneId: ZoneId, localizer: PanchangLocalizer): List<Muhurta> {
        val dayMuhurtaDuration = (sunsetJd - sunriseJd) / 15.0
        val nightMuhurtaDuration = (nextSunriseJd - sunsetJd) / 15.0
        val muhurtas = mutableListOf<Muhurta>()
        for (idx in 0 until 30) {
            val startJd = if (idx < 15) sunriseJd + idx * dayMuhurtaDuration else sunsetJd + (idx - 15) * nightMuhurtaDuration
            val endJd = if (idx < 15) sunriseJd + (idx + 1) * dayMuhurtaDuration else sunsetJd + (idx - 14) * nightMuhurtaDuration
            
            val startMs = jdToUnixTimestamp(startJd)
            val endMs = jdToUnixTimestamp(endJd)
            
            muhurtas.add(Muhurta(
                number = idx + 1,
                name = localizer.getMuhurtaName(idx + 1),
                startTimeUtc = startMs,
                endTimeUtc = endMs,
                startTimeLocal = formatLocalTime(startMs, zoneId),
                endTimeLocal = formatLocalTime(endMs, zoneId),
                isCurrent = currentUtcTimestamp in startMs until endMs
            ))
        }
        return muhurtas
    }

    private fun calculatePraharas(sunriseJd: Double, sunsetJd: Double, nextSunriseJd: Double, currentUtcTimestamp: Long, zoneId: ZoneId, localizer: PanchangLocalizer): List<Prahara> {
        val dDur = (sunsetJd - sunriseJd) / 4.0
        val nDur = (nextSunriseJd - sunsetJd) / 4.0
        val list = mutableListOf<Prahara>()
        for (i in 1..8) {
            val start = if (i <= 4) sunriseJd + (i - 1) * dDur else sunsetJd + (i - 5) * nDur
            val end = if (i <= 4) sunriseJd + i * dDur else sunsetJd + (i - 4) * nDur
            val sMs = jdToUnixTimestamp(start); val eMs = jdToUnixTimestamp(end)
            val progress = if (currentUtcTimestamp in sMs until eMs) (currentUtcTimestamp - sMs).toDouble() / (eMs - sMs).toDouble() else if (currentUtcTimestamp >= eMs) 1.0 else 0.0
            list.add(Prahara(i, localizer.getPraharaName(i), sMs, eMs, formatLocalTime(sMs, zoneId), formatLocalTime(eMs, zoneId), progress, currentUtcTimestamp in sMs until eMs))
        }
        return list
    }

    private fun calculateSunriseSunset(jd: Double, loc: LocationData, event: Int): Double {
        val res = DblObj()
        // Use center of the solar disc for symmetrical Dinamana/Ratrimana calculations
        val rsmi = event or SweConst.SE_BIT_DISC_CENTER
        val ret = swe.swe_rise_trans(jd, SweConst.SE_SUN, null, SweConst.SEFLG_SWIEPH, rsmi, doubleArrayOf(loc.longitude, loc.latitude, loc.altitude), 0.0, 0.0, res, StringBuffer(256))
        return if (ret >= 0) res.`val` else jd
    }

    private fun calculateTwilight(jd: Double, loc: LocationData, event: Int, twilightType: Int): Double {
        val res = DblObj()
        val epheFlags = SweConst.SEFLG_SWIEPH
        val rsmi = event or twilightType
        val ret = swe.swe_rise_trans(jd, SweConst.SE_SUN, null, epheFlags, rsmi, doubleArrayOf(loc.longitude, loc.latitude, loc.altitude), 0.0, 0.0, res, StringBuffer(256))
        return if (ret >= 0) res.`val` else jd
    }

    private fun calculateMoonriseMoonset(jd: Double, loc: LocationData, event: Int): Double? {
        val res = DblObj()
        val rsmi = event or SweConst.SE_BIT_DISC_CENTER
        val ret = swe.swe_rise_trans(jd, SweConst.SE_MOON, null, SweConst.SEFLG_SWIEPH, rsmi, doubleArrayOf(loc.longitude, loc.latitude, loc.altitude), 0.0, 0.0, res, StringBuffer(256))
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
            swe.swe_calc_ut(tjd, SweConst.SE_MOON, SweConst.SEFLG_SWIEPH or SweConst.SEFLG_SIDEREAL, moonPos, StringBuffer(256))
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
            swe.swe_calc_ut(tjd, SweConst.SE_SUN, SweConst.SEFLG_SWIEPH or SweConst.SEFLG_SIDEREAL, sun, StringBuffer(256))
            swe.swe_calc_ut(tjd, SweConst.SE_MOON, SweConst.SEFLG_SWIEPH or SweConst.SEFLG_SIDEREAL, moon, StringBuffer(256))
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
        
        repeat(30) {
            mid = (low + high) / 2.0
            val cur = func(mid)
            
            var diff = cur - targetNorm
            while (diff > 180.0) diff -= 360.0
            while (diff < -180.0) diff += 360.0
            
            if (diff < 0) low = mid else high = mid
        }
        return mid
    }

    private fun findPlanetCrossingTime(startJd: Double, endJd: Double, planetId: Int, targetDeg: Double): Double {
        var low = startJd
        var high = endJd
        val pos = DoubleArray(6)
        // Binary search for precision up to ~0.5 seconds
        repeat(22) {
            val mid = (low + high) / 2.0
            if (planetId == 100) { // Ketu
                swe.swe_calc_ut(mid, SweConst.SE_TRUE_NODE, SweConst.SEFLG_SWIEPH or SweConst.SEFLG_SIDEREAL, pos, StringBuffer(256))
                pos[0] = (pos[0] + 180.0) % 360.0
            } else {
                swe.swe_calc_ut(mid, planetId, SweConst.SEFLG_SWIEPH or SweConst.SEFLG_SIDEREAL, pos, StringBuffer(256))
            }
            var currentDeg = pos[0]
            
            // Handle Aries (0°) boundary crossing logic
            if (targetDeg == 0.0 && currentDeg > 180.0) currentDeg -= 360.0
            
            if (currentDeg < targetDeg) low = mid else high = mid
        }
        return (low + high) / 2.0
    }

    private fun calculateTransitsInWindow(
        startJd: Double, 
        endJd: Double, 
        zoneId: ZoneId, 
        localizer: PanchangLocalizer
    ): List<PlanetTransit> {
        val transits = mutableListOf<PlanetTransit>()
        val planetIds = listOf(
            SweConst.SE_SUN, SweConst.SE_MOON, SweConst.SE_MARS, 
            SweConst.SE_MERCURY, SweConst.SE_JUPITER, SweConst.SE_VENUS, SweConst.SE_SATURN,
            SweConst.SE_TRUE_NODE, 100 // Ketu
        )

        planetIds.forEach { pid ->
            val posStart = DoubleArray(6)
            val posEnd = DoubleArray(6)
            
            if (pid == 100) { // Ketu
                swe.swe_calc_ut(startJd, SweConst.SE_TRUE_NODE, SweConst.SEFLG_SWIEPH or SweConst.SEFLG_SIDEREAL, posStart, StringBuffer(256))
                posStart[0] = (posStart[0] + 180.0) % 360.0
                swe.swe_calc_ut(endJd, SweConst.SE_TRUE_NODE, SweConst.SEFLG_SWIEPH or SweConst.SEFLG_SIDEREAL, posEnd, StringBuffer(256))
                posEnd[0] = (posEnd[0] + 180.0) % 360.0
            } else {
                swe.swe_calc_ut(startJd, pid, SweConst.SEFLG_SWIEPH or SweConst.SEFLG_SIDEREAL, posStart, StringBuffer(256))
                swe.swe_calc_ut(endJd, pid, SweConst.SEFLG_SWIEPH or SweConst.SEFLG_SIDEREAL, posEnd, StringBuffer(256))
            }

            val rStart = floor(posStart[0] / 30.0).toInt()
            val rEnd = floor(posEnd[0] / 30.0).toInt()

            if (rStart != rEnd) {
                // Found a crossing
                val targetDeg = (rEnd * 30.0) % 360.0
                val tJd = findPlanetCrossingTime(startJd, endJd, pid, targetDeg)
                val ts = jdToUnixTimestamp(tJd)
                
                transits.add(PlanetTransit(
                    planetId = pid,
                    planetName = localizer.getPlanetName(pid),
                    fromRashi = localizer.getRashiName(rStart + 1),
                    toRashi = localizer.getRashiName(rEnd + 1),
                    transitionTimestamp = ts,
                    transitionTimeLocal = formatLocalTime(ts, zoneId)
                ))
            }
        }
        return transits.sortedBy { it.transitionTimestamp }
    }

    private fun calculatePlanetPositions(jd: Double, localizer: PanchangLocalizer): List<PlanetPosition> {
        val planets = listOf(
            SweConst.SE_SUN, SweConst.SE_MOON, SweConst.SE_MARS,
            SweConst.SE_MERCURY, SweConst.SE_JUPITER, SweConst.SE_VENUS,
            SweConst.SE_SATURN, SweConst.SE_TRUE_NODE, 100 // Ketu
        )
        val res = DoubleArray(6)
        return planets.map { pid ->
            if (pid == 100) { // Ketu
                swe.swe_calc_ut(jd, SweConst.SE_TRUE_NODE, SweConst.SEFLG_SWIEPH or SweConst.SEFLG_SIDEREAL, res, StringBuffer(256))
                res[0] = (res[0] + 180.0) % 360.0
            } else {
                swe.swe_calc_ut(jd, pid, SweConst.SEFLG_SWIEPH or SweConst.SEFLG_SIDEREAL, res, StringBuffer(256))
            }
            
            val lon = (res[0] + 360.0) % 360.0
            val degInRashi = lon % 30.0
            
            PlanetPosition(
                planetId = pid,
                planetName = localizer.getPlanetName(pid),
                rashiName = localizer.getRashiName(floor(lon / 30.0).toInt() + 1),
                degrees = floor(degInRashi).toInt(),
                minutes = floor((degInRashi - floor(degInRashi)) * 60.0).toInt(),
                seconds = floor(((degInRashi - floor(degInRashi)) * 60.0 - floor((degInRashi - floor(degInRashi)) * 60.0)) * 60.0).toInt(),
                longitude = lon,
                latitude = res[1],
                distance = res[2],
                longitudeSpeed = res[3],
                formattedLongitude = formatDegrees(res[0])
            )
        }
    }

    private fun formatDegrees(deg: Double): String {
        val d = floor(deg).toInt()
        val m = floor((deg - d) * 60.0).toInt()
        val s = floor(((deg - d) * 60.0 - m) * 60.0).toInt()
        return "%02d° %02d' %02d\"".format(d, m, s)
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
