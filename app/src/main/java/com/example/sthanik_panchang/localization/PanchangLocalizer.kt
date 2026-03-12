package com.example.sthanik_panchang.localization

import com.example.sthanik_panchang.model.UiLabels

interface PanchangLocalizer {
    val labels: UiLabels
    fun getTithiName(number: Int): String
    fun getNakshatraName(number: Int): String
    fun getYogaName(number: Int): String
    fun getKaranaName(number: Int): String
    fun getVaraName(number: Int): String
    fun getMonthName(number: Int, isAdhika: Boolean): String
    fun getSolarMonthName(number: Int): String
    fun getRashiName(number: Int): String
    fun getRituName(number: Int): String
    fun getAyanaName(isUttarayana: Boolean): String
    fun getSamvatsaraName(index: Int): String
    fun getPakshaName(tithiNumber: Int): String
    fun getMuhurtaName(number: Int): String
    fun getPraharaName(number: Int): String
    fun getPlanetName(planetId: Int): String
    fun getVedicStarName(index: Int): String
    fun getCardinalName(index: Int): String
    fun formatNumber(number: Any): String
    fun formatTime(hour: Int, minute: Int): String
    fun formatDate(day: Int, month: Int, year: Int): String
}
