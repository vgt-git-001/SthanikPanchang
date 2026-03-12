package com.example.sthanik_panchang.engine

import com.example.sthanik_panchang.localization.PanchangLocalizer
import com.example.sthanik_panchang.model.*
import swisseph.SwissEph
import swisseph.SweConst
import swisseph.DblObj
import swisseph.SweDate
import swisseph.SwissLib
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.*

class PanchangCalculator(private val swe: SwissEph) {

    // Mapping of Star Names used in Figures to RA (hours) and Dec (degrees)
    private val starCatalog = mapOf(
        "Ashwini" to (2.12 to 23.46),
        "Bharani" to (2.83 to 27.26),
        "Krittika" to (3.79 to 24.1),
        "Rohini" to (4.59 to 16.51),
        "Mrigashira" to (5.58 to 9.93),
        "Ardra" to (5.92 to 7.41),
        "Punarvasu" to (7.75 to 28.03),
        "Pushya" to (8.75 to 18.15),
        "Ashlesha" to (9.46 to -8.66),
        "Magha" to (10.14 to 11.97),
        "Purva Phalguni" to (11.23 to 20.52),
        "Uttara Phalguni" to (11.82 to 14.57),
        "Hasta" to (12.57 to -23.38),
        "Chitra" to (13.42 to -11.16),
        "Swati" to (14.26 to 19.18),
        "Vishakha" to (14.85 to -16.04),
        "Anuradha" to (16.0 to -22.62),
        "Jyeshtha" to (16.49 to -26.43),
        "Mula" to (17.56 to -37.1),
        "Purva Ashadha" to (18.4 to -34.38),
        "Uttara Ashadha" to (18.92 to -26.3),
        "Shravana" to (19.85 to 8.87),
        "Dhanishta" to (20.62 to 14.6),
        "Shatabhisha" to (22.36 to -1.38),
        "Purva Bhadrapada" to (23.08 to 15.2),
        "Uttara Bhadrapada" to (0.22 to 15.18),
        "Revati" to (1.23 to 7.58),

        // Figure Stars (Updated per audit)
        "Polaris" to (2.53 to 89.26),
        "Yildun" to (17.53 to 86.60),
        "EpsilonUMi" to (15.75 to 77.79),
        "ZetaUMi" to (15.73 to 74.15),
        "Kochab" to (14.84 to 74.15),
        "Pherkad" to (15.34 to 71.83),
        "Deneb" to (20.69 to 45.28),
        "Sadr" to (20.37 to 40.26),
        "Albireo" to (19.51 to 27.96),
        "DeltaCyg" to (19.75 to 45.13),
        "EpsilonCyg" to (20.77 to 33.97),
        "Altair" to (19.85 to 8.87),
        "Tarazed" to (19.10 to 13.86),
        "Alshain" to (19.92 to 6.40),
        "Bellatrix" to (5.42 to 6.35),
        "Alnitak" to (5.68 to -1.20),
        "Alnilam" to (5.60 to -1.20),
        "Mintaka" to (5.53 to -0.30),
        "Rigel" to (5.24 to -8.20),
        "Saiph" to (5.79 to -9.67),
        "Meissa" to (5.58 to 9.93),
        "Acrux" to (12.44 to -63.10),
        "Gacrux" to (12.52 to -57.11),
        "Mimosa" to (12.79 to -60.37),
        "DeltaCru" to (12.25 to -58.74),
        "Dubhe" to (11.06 to 61.75),
        "Merak" to (11.03 to 56.38),
        "Phecda" to (11.89 to 53.69),
        "Megrez" to (12.25 to 57.03),
        "Alioth" to (12.90 to 55.96),
        "Mizar" to (13.39 to 54.92),
        "Alkaid" to (13.79 to 49.31),

        // Other Single Stars
        "Vega" to (18.61 to 38.78),
        "Canopus" to (6.39 to -52.70),
        "Sirius" to (6.75 to -16.71),
        "Capella" to (5.27 to 46.00),
        "Procyon" to (7.66 to 5.22),
        "Algol" to (3.14 to 40.96),
        "Alcor" to (13.42 to 54.98),
        "Vishnupada" to (17.75 to -29.0)
    )

    private val nakshatraStarIds = listOf(
        "Ashwini", "Bharani", "Krittika", "Rohini", "Mrigashira", "Ardra", "Punarvasu", "Pushya", "Ashlesha",
        "Magha", "Purva Phalguni", "Uttara Phalguni", "Hasta", "Chitra", "Swati", "Vishakha", "Anuradha", "Jyeshtha",
        "Mula", "Purva Ashadha", "Uttara Ashadha", "Shravana", "Dhanishta", "Shatabhisha", "Purva Bhadrapada", "Uttara Bhadrapada", "Revati"
    )

    private val singleVedicStarIds = listOf(
        "Polaris", "Canopus", "Sirius", "Vega", "Dubhe", "Merak", "Phecda", "Megrez", "Alioth", "Mizar", "Alkaid", "Alcor", "Capella", "Sarama", "Mayavati"
    )

    private data class VedicFigure(val nameIndex: Int, val lines: List<Pair<String, String>>)

    private val vedicFigures = listOf(
        // Sisumara (Ursa Minor + tail) - Index 15
        VedicFigure(15, listOf(
            "Polaris" to "Yildun", "Yildun" to "EpsilonUMi", 
            "EpsilonUMi" to "ZetaUMi", "ZetaUMi" to "Kochab", 
            "Kochab" to "Pherkad", "Pherkad" to "ZetaUMi"
        )),
        // Hamsa (Swan/Cygnus) - Index 16
        VedicFigure(16, listOf(
            "Deneb" to "Sadr", "Sadr" to "Albireo", 
            "Sadr" to "DeltaCyg", "Sadr" to "EpsilonCyg"
        )),
        // Garuda (Eagle/Aquila) - Index 17
        VedicFigure(17, listOf(
            "Altair" to "Tarazed", "Altair" to "Alshain"
        )),
        // Prajapati (Orion) - Index 18
        VedicFigure(18, listOf(
            "Ardra" to "Bellatrix", "Bellatrix" to "Mintaka",
            "Mintaka" to "Rigel", "Rigel" to "Saiph", "Saiph" to "Ardra",
            "Mintaka" to "Alnilam", "Alnilam" to "Alnitak"
        )),
        // Trishanku (Crux) - Index 19
        VedicFigure(19, listOf(
            "Acrux" to "Gacrux", "Mimosa" to "DeltaCru"
        )),
        // Saptarsi (Big Dipper) - Index 22
        VedicFigure(22, listOf(
            "Dubhe" to "Merak", "Merak" to "Phecda", "Phecda" to "Megrez",
            "Megrez" to "Alioth", "Alioth" to "Mizar", "Mizar" to "Alkaid"
        ))
    )

    fun calculate(timestamp: Long, location: LocationData, prefs: AppPreferences, localizer: PanchangLocalizer): SthanikPanchang {
        val zoneId = ZoneId.of(location.timezoneId ?: "Asia/Kolkata")
        val jd = unixTimestampToJd(timestamp)

        val deltaT = SweDate.getDeltaT(jd)
        val gmst = SwissLib().swe_sidtime(jd)

        var sunriseJd = calculateSunriseSunset(jd, location, SweConst.SE_CALC_RISE)
        if (sunriseJd > jd + 0.0001) {
            sunriseJd = calculateSunriseSunset(jd - 1.0, location, SweConst.SE_CALC_RISE)
        }

        val sunsetJd = calculateSunriseSunset(sunriseJd, location, SweConst.SE_CALC_SET)
        val nextSunriseJd = calculateSunriseSunset(sunsetJd, location, SweConst.SE_CALC_RISE)

        val moonriseJd = calculateMoonriseMoonset(sunriseJd, location, SweConst.SE_CALC_RISE)
        val moonsetJd = calculateMoonriseMoonset(sunriseJd, location, SweConst.SE_CALC_SET)

        val dayDurationJd = sunsetJd - sunriseJd
        val nightDurationJd = nextSunriseJd - sunsetJd

        val dinamana = formatDuration(dayDurationJd)
        val ratrimana = formatDuration(nightDurationJd)

        val madhyahnaJd = (sunriseJd + sunsetJd) / 2.0
        val madhyaratriJd = (sunsetJd + nextSunriseJd) / 2.0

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

        val sunriseTithi = calculateTithiWithEnding(sunriseJd, localizer, prefs.lunarMonthSystem)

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
        val sunPosSayana = DoubleArray(6)

        synchronized(swe) {
            val iflag = when (prefs.ayanamsaType) {
                AyanamsaType.RAMAN -> SweConst.SE_SIDM_RAMAN
                AyanamsaType.KRISHNAMURTI -> SweConst.SE_SIDM_KRISHNAMURTI
                AyanamsaType.YUKTESHWAR -> SweConst.SE_SIDM_YUKTESHWAR
                AyanamsaType.LAHIRI_CHITRA -> SweConst.SE_SIDM_LAHIRI
            }
            swe.swe_set_sid_mode(iflag, 0.0, 0.0)
            
            swe.swe_calc_ut(jd, SweConst.SE_SUN, SweConst.SEFLG_SWIEPH or SweConst.SEFLG_SIDEREAL, sunPos, StringBuffer(256))
            swe.swe_calc_ut(jd, SweConst.SE_MOON, SweConst.SEFLG_SWIEPH or SweConst.SEFLG_SIDEREAL, moonPos, StringBuffer(256))
            
            // Calculate Sayana Sun for Ritu, Solar Month, and Ayana (Tropical logic)
            swe.swe_calc_ut(jd, SweConst.SE_SUN, SweConst.SEFLG_SWIEPH, sunPosSayana, StringBuffer(256))
        }

        val sunLongSayana = sunPosSayana[0]

        val monthInfo = calculateLunarMonthWithAdhika(jd, prefs.lunarMonthSystem, localizer)
        
        // Ritu, Solar Month and Ayana use Sayana (Tropical) longitude for correct Vedic mapping
        val ritu = calculateRitu(sunLong = sunLongSayana, localizer = localizer)
        val solarMonthInfo = calculateSolarMonth(sunLong = sunLongSayana, localizer = localizer)
        val ayana = calculateAyana(sunLong = sunLongSayana, localizer = localizer)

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

        val currentPlanetPositions = calculatePlanetPositions(jd, localizer)
        val sunrisePlanetPositions = calculatePlanetPositions(sunriseJd, localizer)

        // Horizontal (Alt/Az) coordinates for Sky View
        val planetSkyPositions = calculatePlanetSkyPositions(jd, location, localizer)
        val skyMarkers = calculateSkyMarkers(jd, location, localizer)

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
            solarMonth = solarMonthInfo.first,
            solarMonthNumber = solarMonthInfo.second,
            ritu = ritu,
            ayana = ayana,
            shakaSamvat = shakaYear,
            vikramSamvat = vikramYear,
            samvatsara = localizer.getSamvatsaraName(displaySamvatsaraIdx),
            shakaSamvatsaraName = localizer.getSamvatsaraName(shakaSamvatsaraIdx),
            vikramSamvatsaraName = localizer.getSamvatsaraName(vikramSamvatsaraIdx),
            sunriseTithiName = sunriseTithi.name,
            sunriseTithiNumber = sunriseTithi.number,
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
            planetPositions = currentPlanetPositions,
            sunrisePlanetPositions = sunrisePlanetPositions,
            planetSkyPositions = planetSkyPositions,
            skyMarkers = skyMarkers,
            cardinalPoints = (0..7).map { localizer.getCardinalName(it) },
            labels = localizer.labels,
            isCalculated = true
        )
    }

    fun calculateSkyOnly(timestamp: Long, location: LocationData, localizer: PanchangLocalizer): SkyViewData {
        val jd = unixTimestampToJd(timestamp)
        return SkyViewData(
            planetSkyPositions = calculatePlanetSkyPositions(jd, location, localizer),
            skyMarkers = calculateSkyMarkers(jd, location, localizer),
            cardinalPoints = (0..7).map { localizer.getCardinalName(it) }
        )
    }

    private fun azElToUnitVector(az: Double, el: Double): FloatArray {
        val radAz = Math.toRadians(az)
        val radEl = Math.toRadians(el)
        val x = cos(radEl) * sin(radAz)
        val y = sin(radEl)
        val z = cos(radEl) * cos(radAz)
        return floatArrayOf(x.toFloat(), y.toFloat(), z.toFloat())
    }

    private fun formatDuration(durationJd: Double): String {
        val totalMinutes = (durationJd * 1440.0).roundToInt()
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        return "%02d:%02d".format(hours, minutes)
    }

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
        // Tropical Ritu Calculation based on Sayana Sun Longitude:
        // Vasanta: 330° - 30°
        // Grishma: 30° - 90°
        // Varsha: 90° - 150°
        // Sharad: 150° - 210°
        // Hemanta: 210° - 270°
        // Shishira: 270° - 330°
        val rituIdx = (floor(((sunLong + 30.0) % 360.0) / 60.0).toInt() % 6) + 1
        return localizer.getRituName(rituIdx)
    }

    private fun calculateSolarMonth(sunLong: Double, localizer: PanchangLocalizer): Pair<String, Int> {
        // Tropical Solar Months mapping according to Sushruta Samhita:
        // Tapas (270-300), Tapasya (300-330) -> Shishira
        // Madhu (330-360), Madhava (0-30) -> Vasanta
        // Shuchi (30-60), Shukra (60-90) -> Grishma
        // Nabhas (90-120), Nabhasya (120-150) -> Varsha
        // Isha (150-180), Urja (180-210) -> Sharad
        // Saha (210-240), Sahasya (240-270) -> Hemanta
        
        // Offset by 90 to align 270° with index 0 (Tapas)
        val solarMonthIdx = (floor(((sunLong + 90.0) % 360.0) / 30.0).toInt() % 12) + 1
        return localizer.getSolarMonthName(solarMonthIdx) to solarMonthIdx
    }

    private fun calculateAyana(sunLong: Double, localizer: PanchangLocalizer): String {
        // Uttarayana: Sun moving North (Winter Solstice to Summer Solstice) -> Sayana 270° to 90°
        val isUttarayana = sunLong in 270.0..360.0 || sunLong in 0.0..90.0
        return localizer.getAyanaName(isUttarayana)
    }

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
            endTimeLocal = "",
            durationMinutes = durationMs / (60.0 * 1000.0)
        )
    }

    private fun getNakVal(tjd: Double): Double {
        val moonPos = DoubleArray(6)
        swe.swe_calc_ut(tjd, SweConst.SE_MOON, SweConst.SEFLG_SWIEPH or SweConst.SEFLG_SIDEREAL, moonPos, StringBuffer(256))
        return (moonPos[0] + 360.0) % 360.0
    }

    private fun calculateNakshatraWithEnding(jd: Double, localizer: PanchangLocalizer): PanchangElement {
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
        repeat(22) {
            val mid = (low + high) / 2.0
            if (planetId == 100) {
                swe.swe_calc_ut(mid, SweConst.SE_TRUE_NODE, SweConst.SEFLG_SWIEPH or SweConst.SEFLG_SIDEREAL, pos, StringBuffer(256))
                pos[0] = (pos[0] + 180.0) % 360.0
            } else {
                swe.swe_calc_ut(mid, planetId, SweConst.SEFLG_SWIEPH or SweConst.SEFLG_SIDEREAL, pos, StringBuffer(256))
            }
            var currentDeg = pos[0]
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
            SweConst.SE_TRUE_NODE, 100
        )

        planetIds.forEach { pid ->
            val posStart = DoubleArray(6)
            val posEnd = DoubleArray(6)

            if (pid == 100) {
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
            SweConst.SE_SATURN, SweConst.SE_TRUE_NODE, 100
        )
        val res = DoubleArray(6)
        val serr = StringBuffer(256)

        return planets.map { pid ->
            if (pid == 100) {
                swe.swe_calc_ut(jd, SweConst.SE_TRUE_NODE, SweConst.SEFLG_SWIEPH or SweConst.SEFLG_SIDEREAL, res, serr)
                res[0] = (res[0] + 180.0) % 360.0
            } else {
                swe.swe_calc_ut(jd, pid, SweConst.SEFLG_SWIEPH or SweConst.SEFLG_SIDEREAL, res, serr)
            }

            val totalLongitude = (res[0] + 360.0) % 360.0

            val rashiNum = (floor(totalLongitude / 30.0).toInt() % 12) + 1
            val degInRashi = totalLongitude % 30.0
            val d = floor(degInRashi).toInt()
            val m = floor((degInRashi - d) * 60.0).toInt()
            val s = floor(((degInRashi - d) * 60.0 - m) * 60.0).roundToInt()

            val nakTotal = totalLongitude / (360.0 / 27.0)
            val nakNum = (floor(nakTotal).toInt() % 27) + 1
            val pada = (floor((nakTotal - floor(nakTotal)) * 4.0).toInt()) + 1

            PlanetPosition(
                planetId = pid,
                planetName = localizer.getPlanetName(pid),
                rashiName = localizer.getRashiName(rashiNum),
                degrees = d,
                minutes = m,
                seconds = s,
                longitude = totalLongitude,
                latitude = res[1],
                distance = res[2],
                longitudeSpeed = res[3],
                isRetrograde = res[3] < 0 && pid != SweConst.SE_TRUE_NODE && pid != 100,
                formattedLongitude = "%02d|%02d|%02d".format(d, m, s),
                degreesInRashi = "%02d° %02d'".format(d, m),
                nakshatraName = localizer.getNakshatraName(nakNum),
                pada = pada
            )
        }
    }

    private fun calculatePlanetSkyPositions(jd: Double, loc: LocationData, localizer: PanchangLocalizer): List<PlanetSkyPosition> {
        val planets = listOf(
            SweConst.SE_SUN, SweConst.SE_MOON, SweConst.SE_MARS,
            SweConst.SE_MERCURY, SweConst.SE_JUPITER, SweConst.SE_VENUS,
            SweConst.SE_SATURN, SweConst.SE_TRUE_NODE, 100
        )
        val pos = DoubleArray(6)
        val serr = StringBuffer(256)
        val xin = DoubleArray(3)
        val xout = DoubleArray(3)

        return planets.map { pid ->
            // Use tropical ecliptic for horizontal conversion
            if (pid == 100) {
                swe.swe_calc_ut(jd, SweConst.SE_TRUE_NODE, SweConst.SEFLG_SWIEPH, pos, serr)
                pos[0] = (pos[0] + 180.0) % 360.0
            } else {
                swe.swe_calc_ut(jd, pid, SweConst.SEFLG_SWIEPH, pos, serr)
            }

            xin[0] = pos[0] // longitude
            xin[1] = pos[1] // latitude
            xin[2] = pos[2] // distance

            // Azimuth/Elevation
            swe.swe_azalt(
                jd,
                SweConst.SE_ECL2HOR,
                doubleArrayOf(loc.longitude, loc.latitude, loc.altitude),
                0.0,
                0.0,
                xin,
                xout
            )

            var phase = 0.5
            var phaseAngle = 0.0
            if (pid == SweConst.SE_MOON) {
                val attr = DoubleArray(20)
                val error = StringBuffer(256)
                swe.swe_pheno_ut(jd, SweConst.SE_MOON, SweConst.SEFLG_SWIEPH, attr, error)
                val illuminatedFraction = attr[1]
                
                // Convert illuminated fraction to 0.0 -> 0.5 -> 1.0 phase cycle using tithi
                val tithiValue = getTithiValueAt(jd)
                phase = if (tithiValue <= 180.0) {
                    illuminatedFraction * 0.5 // Waxing: 0 to 0.5
                } else {
                    1.0 - (illuminatedFraction * 0.5) // Waning: 0.5 to 1.0
                }
                phaseAngle = attr[4] // Position angle of the bright limb
            }

            val az = (xout[0] + 180.0) % 360.0
            val el = xout[1]
            val vec = azElToUnitVector(az, el)

            PlanetSkyPosition(
                id = pid,
                name = localizer.getPlanetName(pid),
                azimuth = az,
                elevation = el,
                phase = phase,
                phaseAngle = phaseAngle,
                x = vec[0], y = vec[1], z = vec[2]
            )
        }
    }

    private fun calculateSkyMarkers(jd: Double, location: LocationData, localizer: PanchangLocalizer): List<SkyMarker> {
        val markers = mutableListOf<SkyMarker>()
        val xin = DoubleArray(3)
        val xout = DoubleArray(3)
        val observer = doubleArrayOf(location.longitude, location.latitude, location.altitude)
        val serr = StringBuffer(256)

        // Calculate current Ayanamsha to shift Nirayana boundaries to Sayana for projection
        val ayanamsa = swe.swe_get_ayanamsa_ut(jd)

        // 1. Rashi Boundaries (Dividers) - Adjusted for Ayanamsha
        for (i in 0 until 12) {
            val lon = (i * 30.0 + ayanamsa) % 360.0
            var prevAz = 0.0; var prevEl = 0.0; var hasPrev = false
            for (lat in -89..89 step 5) {
                xin[0] = lon; xin[1] = lat.toDouble(); xin[2] = 1.0
                swe.swe_azalt(jd, SweConst.SE_ECL2HOR, observer, 0.0, 0.0, xin, xout)
                val az = (xout[0] + 180.0) % 360.0; val el = xout[1]
                if (hasPrev) {
                    val vecS = azElToUnitVector(prevAz, prevEl)
                    val vecE = azElToUnitVector(az, el)
                    markers.add(SkyMarker("", prevAz, prevEl, az, el, MarkerType.RASHI_BOUNDARY, 
                        xStart = vecS[0], yStart = vecS[1], zStart = vecS[2],
                        xEnd = vecE[0], yEnd = vecE[1], zEnd = vecE[2]))
                }
                prevAz = az; prevEl = el; hasPrev = true
            }
        }

        // 2. Rashi Labels - Adjusted for Ayanamsha
        for (i in 0 until 12) {
            val midLon = ((i * 30.0 + 15.0) + ayanamsa) % 360.0
            xin[0] = midLon; xin[1] = 2.5; xin[2] = 1.0
            swe.swe_azalt(jd, SweConst.SE_ECL2HOR, observer, 0.0, 0.0, xin, xout)
            val az = (xout[0] + 180.0) % 360.0; val el = xout[1]
            val vec = azElToUnitVector(az, el)
            markers.add(SkyMarker(localizer.getRashiName(i + 1), az, el, az, el, MarkerType.RASHI_LABEL,
                xStart = vec[0], yStart = vec[1], zStart = vec[2]))
        }

        // 3. Nakshatra Dividers - Adjusted for Ayanamsha
        for (i in 0 until 27) {
            val lon = (i * (360.0 / 27.0) + ayanamsa) % 360.0
            var prevAz = 0.0; var prevEl = 0.0; var hasPrev = false
            for (lat in -81..81 step 9) {
                xin[0] = lon; xin[1] = lat.toDouble(); xin[2] = 1.0
                swe.swe_azalt(jd, SweConst.SE_ECL2HOR, observer, 0.0, 0.0, xin, xout)
                val az = (xout[0] + 180.0) % 360.0; val el = xout[1]
                if (hasPrev) {
                    val vecS = azElToUnitVector(prevAz, prevEl)
                    val vecE = azElToUnitVector(az, el)
                    markers.add(SkyMarker("", prevAz, prevEl, az, el, MarkerType.NAKSHATRA_DIVIDER,
                        xStart = vecS[0], yStart = vecS[1], zStart = vecS[2],
                        xEnd = vecE[0], yEnd = vecE[1], zEnd = vecE[2]))
                }
                prevAz = az; prevEl = el; hasPrev = true
            }
        }

        // 4. Nakshatra Labels - Adjusted for Ayanamsha
        for (i in 0 until 27) {
            val midLon = (((i + 0.5) * (360.0 / 27.0)) + ayanamsa) % 360.0
            xin[0] = midLon; xin[1] = 1.5; xin[2] = 1.0
            swe.swe_azalt(jd, SweConst.SE_ECL2HOR, observer, 0.0, 0.0, xin, xout)
            val az = (xout[0] + 180.0) % 360.0; val el = xout[1]
            val vec = azElToUnitVector(az, el)
            markers.add(SkyMarker(localizer.getNakshatraName(i + 1), az, el, az, el, MarkerType.NAKSHATRA_LABEL,
                xStart = vec[0], yStart = vec[1], zStart = vec[2]))
        }

        // 5. Nakshatra Star Clusters (Yogataras)
        nakshatraStarIds.forEachIndexed { index, starId ->
            val star = starCatalog[starId] ?: return@forEachIndexed
            val localizedName = localizer.getNakshatraName(index + 1)

            if (starId == "Krittika") {
                val offsets = listOf(0.0 to 0.0, -0.10 to 0.05, 0.12 to 0.04, -0.18 to 0.12, 0.05 to -0.10, -0.08 to -0.05, 0.15 to -0.02)
                offsets.forEachIndexed { i, (dRaDeg, dDec) ->
                    val azEl = raDecToAzEl(star.first + (dRaDeg / 15.0), star.second + dDec, jd, location)
                    val vec = azElToUnitVector(azEl.first, azEl.second)
                    markers.add(SkyMarker(if (i == 0) localizedName else "", azEl.first, azEl.second, 0.0, 0.0, MarkerType.STAR_CLUSTER, index + 1,
                        xStart = vec[0], yStart = vec[1], zStart = vec[2]))
                }
            } else {
                val azEl = raDecToAzEl(star.first, star.second, jd, location)
                val vec = azElToUnitVector(azEl.first, azEl.second)
                markers.add(SkyMarker(localizedName, azEl.first, azEl.second, 0.0, 0.0, MarkerType.STAR_CLUSTER, index + 1,
                    xStart = vec[0], yStart = vec[1], zStart = vec[2]))
            }
        }

        // 6. Single Stars
        singleVedicStarIds.forEachIndexed { index, starId ->
            val star = starCatalog[starId] ?: return@forEachIndexed
            val azEl = raDecToAzEl(star.first, star.second, jd, location)
            val vec = azElToUnitVector(azEl.first, azEl.second)
            markers.add(SkyMarker(localizer.getVedicStarName(index), azEl.first, azEl.second, 0.0, 0.0, MarkerType.VEDIC_STAR, index,
                xStart = vec[0], yStart = vec[1], zStart = vec[2]))
        }

        // Shveta-tara (20)
        listOf("Deneb" to 20).forEach { (starId, index) ->
            starCatalog[starId]?.let { star ->
                val azEl = raDecToAzEl(star.first, star.second, jd, location)
                val vec = azElToUnitVector(azEl.first, azEl.second)
                markers.add(SkyMarker(localizer.getVedicStarName(index), azEl.first, azEl.second, 0.0, 0.0, MarkerType.VEDIC_STAR, index,
                    xStart = vec[0], yStart = vec[1], zStart = vec[2]))
            }
        }

        // 7. Figures
        vedicFigures.forEach { figure ->
            figure.lines.forEach { (startName, endName) ->
                val startCoords = starCatalog[startName] ?: return@forEach
                val endCoords = starCatalog[endName] ?: return@forEach
                val startAzEl = raDecToAzEl(startCoords.first, startCoords.second, jd, location)
                val endAzEl = raDecToAzEl(endCoords.first, endCoords.second, jd, location)
                val vecS = azElToUnitVector(startAzEl.first, startAzEl.second)
                val vecE = azElToUnitVector(endAzEl.first, endAzEl.second)
                markers.add(SkyMarker(if (startName == figure.lines[0].first) localizer.getVedicStarName(figure.nameIndex) else "", startAzEl.first, startAzEl.second, endAzEl.first, endAzEl.second, MarkerType.VEDIC_FIGURE, figure.nameIndex,
                    xStart = vecS[0], yStart = vecS[1], zStart = vecS[2],
                    xEnd = vecE[0], yEnd = vecE[1], zEnd = vecE[2]))
            }
        }

        // 8. Vishnu-pada
        val gcAzEl = raDecToAzEl(17.76, -29.01, jd, location)
        val vecGC = azElToUnitVector(gcAzEl.first, gcAzEl.second)
        markers.add(SkyMarker(localizer.getVedicStarName(21), gcAzEl.first, gcAzEl.second, 0.0, 0.0, MarkerType.SPECIAL_MARKER, 22,
            xStart = vecGC[0], yStart = vecGC[1], zStart = vecGC[2]))

        // 9. Ecliptic Line
        for (i in 0 until 360 step 5) {
            xin[0] = i.toDouble(); xin[1] = 0.0; xin[2] = 1.0
            swe.swe_azalt(jd, SweConst.SE_ECL2HOR, observer, 0.0, 0.0, xin, xout)
            val azS = (xout[0] + 180.0) % 360.0; val elS = xout[1]
            xin[0] = (i + 5).toDouble()
            swe.swe_azalt(jd, SweConst.SE_ECL2HOR, observer, 0.0, 0.0, xin, xout)
            val azE = (xout[0] + 180.0) % 360.0; val elE = xout[1]
            val vecS = azElToUnitVector(azS, elS); val vecE = azElToUnitVector(azE, elE)
            markers.add(SkyMarker("", azS, elS, azE, elE, MarkerType.ECLIPTIC_LINE,
                xStart = vecS[0], yStart = vecS[1], zStart = vecS[2],
                xEnd = vecE[0], yEnd = vecE[1], zEnd = vecE[2]))
        }

        // 10. Lunar Orbit
        val nodePos = DoubleArray(6)
        swe.swe_calc_ut(jd, SweConst.SE_TRUE_NODE, SweConst.SEFLG_SWIEPH, nodePos, serr)
        val nodeLon = nodePos[0]; val inc = 5.145
        for (i in 0 until 360 step 5) {
            val u = i.toDouble() - nodeLon
            val lon = (nodeLon + atan2(sin(u * PI / 180.0) * cos(inc * PI / 180.0), cos(u * PI / 180.0)).let { it * 180.0 / PI } + 360.0) % 360.0
            val lat = asin(sin(u * PI / 180.0) * sin(inc * PI / 180.0)) * 180.0 / PI
            xin[0] = lon; xin[1] = lat; xin[2] = 1.0
            swe.swe_azalt(jd, SweConst.SE_ECL2HOR, observer, 0.0, 0.0, xin, xout)
            val azS = (xout[0] + 180.0) % 360.0; val elS = xout[1]
            val uNext = (i + 5.0) - nodeLon
            val lonNext = (nodeLon + atan2(sin(uNext * PI / 180.0) * cos(inc * PI / 180.0), cos(uNext * PI / 180.0)).let { it * 180.0 / PI } + 360.0) % 360.0
            val latNext = asin(sin(uNext * PI / 180.0) * sin(inc * PI / 180.0)) * 180.0 / PI
            xin[0] = lonNext; xin[1] = latNext
            swe.swe_azalt(jd, SweConst.SE_ECL2HOR, observer, 0.0, 0.0, xin, xout)
            val azE = (xout[0] + 180.0) % 360.0; val elE = xout[1]
            val vecS = azElToUnitVector(azS, elS); val vecE = azElToUnitVector(azE, elE)
            markers.add(SkyMarker("", azS, elS, azE, elE, MarkerType.LUNAR_ORBIT,
                xStart = vecS[0], yStart = vecS[1], zStart = vecS[2],
                xEnd = vecE[0], yEnd = vecE[1], zEnd = vecE[2]))
        }

        // 11. Zenith and Nadir
        val vecZ = azElToUnitVector(0.0, 90.0); val vecN = azElToUnitVector(0.0, -90.0)
        markers.add(SkyMarker(localizer.labels.zenith, 0.0, 90.0, 0.0, 90.0, MarkerType.ZENITH,
            xStart = vecZ[0], yStart = vecZ[1], zStart = vecZ[2]))
        markers.add(SkyMarker(localizer.labels.nadir, 0.0, -90.0, 0.0, -90.0, MarkerType.NADIR,
            xStart = vecN[0], yStart = vecN[1], zStart = vecN[2]))

        return markers
    }

    private fun raDecToAzEl(ra: Double, dec: Double, jd: Double, loc: LocationData): Pair<Double, Double> {
        val xin = doubleArrayOf(ra * 15.0, dec, 1.0)
        val xout = DoubleArray(3)
        swe.swe_azalt(jd, SweConst.SE_EQU2HOR, doubleArrayOf(loc.longitude, loc.latitude, loc.altitude), 0.0, 0.0, xin, xout)
        return (xout[0] + 180.0) % 360.0 to xout[1]
    }

    private fun unixTimestampToJd(timestamp: Long): Double = timestamp / 86400000.0 + 2440587.5
    private fun jdToUnixTimestamp(jd: Double): Long = ((jd - 2440587.5) * 86400000.0).toLong()
    private fun getDayStartTimestamp(timestamp: Long, zoneId: ZoneId): Long {
        return LocalDateTime.ofInstant(Instant.ofEpochMilli(timestamp), zoneId).toLocalDate().atStartOfDay(zoneId).toInstant().toEpochMilli()
    }
    private fun formatLocalTime(timestamp: Long, zoneId: ZoneId): String {
        return LocalDateTime.ofInstant(Instant.ofEpochMilli(timestamp), zoneId).format(DateTimeFormatter.ofPattern("HH:mm"))
    }

    private data class MonthInfo(val name: String, val number: Int, val isAdhika: Boolean)
}
