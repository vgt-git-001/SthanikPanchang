package com.example.sthanik_panchang.localization.implementations

import com.example.sthanik_panchang.model.LanguageData
import com.example.sthanik_panchang.model.UiLabels
import com.example.sthanik_panchang.localization.PanchangLocalizer
import swisseph.SweConst

class JsonLocalizer(private val data: LanguageData) : PanchangLocalizer {
    override val labels: UiLabels = data.labels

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
        val key = when (planetId) {
            SweConst.SE_SUN -> "sun"
            SweConst.SE_MOON -> "moon"
            SweConst.SE_MARS -> "mars"
            SweConst.SE_MERCURY -> "mercury"
            SweConst.SE_JUPITER -> "jupiter"
            SweConst.SE_VENUS -> "venus"
            SweConst.SE_SATURN -> "saturn"
            SweConst.SE_MEAN_NODE, SweConst.SE_TRUE_NODE -> "rahu"
            100 -> "ketu" // Custom ID for Ketu as there's no SE_KETU
            else -> return "Planet $planetId"
        }
        return data.planets[key] ?: "Planet $planetId"
    }

    override fun formatNumber(number: Any): String {
        val input = number.toString()
        val localizedDigits = data.digits ?: return input
        
        return input.map { char ->
            if (char.isDigit()) {
                localizedDigits.getOrElse(char.code - 48) { char }
            } else {
                char
            }
        }.joinToString("")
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
