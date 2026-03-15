package com.example.sthanik_panchang.localization.implementations

import com.example.sthanik_panchang.model.LanguageData
import com.example.sthanik_panchang.model.UiLabels
import com.example.sthanik_panchang.localization.PanchangLocalizer
import swisseph.SweConst

class JsonLocalizer(private val data: LanguageData) : PanchangLocalizer {
    override val labels: UiLabels = data.labels

    // Pre-calculate the digit mapping to avoid logic inside the loop
    private val digitMap: CharArray? = data.digits?.toCharArray()

    override fun getTithiName(number: Int): String = data.tithis.getOrElse(number - 1) { "Tithi $number" }
    
    override fun getNakshatraName(number: Int): String = data.nakshatras.getOrElse(number - 1) { "Naksatra $number" }
    
    override fun getYogaName(number: Int): String = data.yogas.getOrElse(number - 1) { "Yoga $number" }
    
    override fun getKaranaName(number: Int): String {
        return when (number) {
            1 -> data.karanas.getOrNull(0) ?: "Kimstughna"
            in 2..57 -> data.karanas.getOrNull(((number - 2) % 7) + 1) ?: "Karana $number"
            58 -> data.karanas.getOrNull(8) ?: "Shakuni"
            59 -> data.karanas.getOrNull(9) ?: "Chatushpada"
            60 -> data.karanas.getOrNull(10) ?: "Naga"
            else -> "Karana $number"
        }
    }

    override fun getVaraName(number: Int): String = data.varas.getOrElse(number - 1) { "Vara $number" }
    
    override fun getMonthName(number: Int, isAdhika: Boolean): String {
        val name = data.months.getOrElse(number - 1) { "Month $number" }
        return if (isAdhika) "${data.labels.adhika} $name" else name
    }

    override fun getSolarMonthName(number: Int): String = data.solarMonths.getOrElse(number - 1) { "Solar Month $number" }

    override fun getRashiName(number: Int): String = data.rashis.getOrElse(number - 1) { "Rashi $number" }
    
    override fun getRituName(number: Int): String = data.ritus.getOrElse(number - 1) { "Ritu $number" }
    
    override fun getAyanaName(isUttarayana: Boolean): String = 
        if (isUttarayana) data.ayanaNames["uttarayana"] ?: "Uttarayana" 
        else data.ayanaNames["dakshinayana"] ?: "Dakshinayana"
    
    override fun getPakshaName(tithiNumber: Int): String = 
        if (tithiNumber <= 15) data.pakshaNames["shukla"] ?: "Shukla" 
        else data.pakshaNames["krishna"] ?: "Krishna"

    override fun getSamvatsaraName(index: Int): String = data.samvatsaras.getOrElse(index % 60) { "Samvatsara $index" }
    
    override fun getMuhurtaName(number: Int): String = data.muhurtas.getOrElse(number - 1) { "Muhurta $number" }
    
    override fun getPraharaName(number: Int): String = data.praharas.getOrElse(number - 1) { "Prahara $number" }

    override fun getPlanetName(planetId: Int): String {
        val index = when (planetId) {
            SweConst.SE_SUN -> 0
            SweConst.SE_MOON -> 1
            SweConst.SE_MARS -> 2
            SweConst.SE_MERCURY -> 3
            SweConst.SE_JUPITER -> 4
            SweConst.SE_VENUS -> 5
            SweConst.SE_SATURN -> 6
            SweConst.SE_MEAN_NODE, SweConst.SE_TRUE_NODE -> 7
            100 -> 8 // Ketu
            else -> return "Planet $planetId"
        }
        return data.planets.getOrElse(index) { "Planet $planetId" }
    }

    override fun getVedicStarName(index: Int): String = data.vedicStars.getOrElse(index) { "Star $index" }

    override fun getCardinalName(index: Int): String {
        return data.cardinalPoints.getOrElse(index) {
            when (index) {
                0 -> "N"
                1 -> "NE"
                2 -> "E"
                3 -> "SE"
                4 -> "S"
                5 -> "SW"
                6 -> "W"
                7 -> "NW"
                else -> ""
            }
        }
    }

    override fun formatNumber(number: Any): String {
        val input = number.toString()
        val mapping = digitMap ?: return input
        if (mapping.size < 10) return input

        val result = CharArray(input.length)
        for (i in input.indices) {
            val char = input[i]
            result[i] = if (char in '0'..'9') {
                mapping[char.code - 48]
            } else {
                char
            }
        }
        return String(result)
    }

    override fun formatTime(hour: Int, minute: Int): String {
        val rawTime = "%02d:%02d".format(hour, minute)
        return formatNumber(rawTime)
    }

    override fun formatDate(day: Int, month: Int, year: Int): String {
        val rawDate = "%02d-%02d-%04d".format(day, month, year)
        return formatNumber(rawDate)
    }
}
