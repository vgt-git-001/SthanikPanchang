package com.example.sthanik_panchang.localization.implementations

import com.example.sthanik_panchang.model.UiLabels
import com.example.sthanik_panchang.localization.PanchangLocalizer
import swisseph.SweConst

open class DefaultLocalizer : PanchangLocalizer {
    override val labels: UiLabels = UiLabels(
        appTitle = "Sthanik Panchang",
        sunrise = "Suryodaya",
        sunset = "Suryasta",
        moonrise = "Candrodaya",
        moonset = "Candrasta",
        dinamana = "Dinamāna",
        ratrimana = "Rātrimāna",
        tithi = "Tithi",
        nakshatra = "Naksatra",
        yoga = "Yoga",
        karana = "Karana",
        vara = "Vara",
        masa = "Masa",
        solarMasa = "Saura Masa",
        paksha = "Paksa",
        ritu = "Ritu",
        ayana = "Ayana",
        sunRashi = "Surya Rashi",
        moonRashi = "Candra Rashi",
        abhijitMuhurta = "Abhijit Muhurta",
        rahuKaalam = "Rahu Kalam",
        yamaganda = "Yamaganda",
        gulikaKaalam = "Gulika Kalam",
        kalaCalculation = "Kala Ganana",
        lunarInfo = "Candra Vivarana",
        currentMuhurta = "Vartamana Muhurta",
        currentPrahara = "Vartamana Prahara",
        shaka = "Shaka",
        vikram = "Vikram",
        samvatsara = "Samvatsara",
        endsAt = "Samapti: %s",
        adhika = "Adhika",
        zenith = "Khamadhya (Zenith)",
        nadir = "Adhaswastik (Nadir)",
        vedicClock = "Vaidika-Kāla-Mānam",
        ghati = "Ghaṭī",
        pala = "Pala",
        vipala = "Vipala"
    )

    protected val tithis = listOf(
        "Pratipada", "Dwitiya", "Tritiya", "Chaturthi", "Panchami", "Shashthi", "Saptami", "Ashtami",
        "Navami", "Dashami", "Ekadashi", "Dwadashi", "Trayodashi", "Chaturdashi", "Purnima",
        "Pratipada", "Dwitiya", "Tritiya", "Chaturthi", "Panchami", "Shashthi", "Saptami", "Ashtami",
        "Navami", "Dashami", "Ekadashi", "Dwadashi", "Trayodashi", "Chaturdashi", "Amavasya"
    )

    protected val nakshatras = listOf(
        "Ashwini", "Bharani", "Krittika", "Rohini", "Mrigashirsha", "Ardra", "Punarvasu", "Pushya", "Ashlesha",
        "Magha", "Purva Phalguni", "Uttara Phalguni", "Hasta", "Chitra", "Swati", "Vishakha", "Anuradha", "Jyeshtha",
        "Mula", "Purva Ashadha", "Uttara Ashadha", "Shravana", "Dhanishta", "Shatabhisha", "Purva Bhadrapada", "Uttara Bhadrapada", "Revati"
    )

    protected val yogas = listOf(
        "Vishkumbha", "Priti", "Ayushman", "Saubhagya", "Shobhana", "Atiganda", "Sukarma", "Dhriti", "Shula",
        "Ganda", "Vriddhi", "Dhruva", "Vyaghata", "Harshana", "Vajra", "Siddhi", "Vyatipata", "Variyan",
        "Parigha", "Shiva", "Siddha", "Sadhya", "Shubha", "Shukla", "Brahma", "Indra", "Vaidhriti"
    )

    protected val karanas = listOf(
        "Kimstughna", "Bava", "Balava", "Kaulava", "Taitila", "Gara", "Vanija", "Vishti",
        "Shakuni", "Chatushpada", "Naga"
    )

    protected val varas = listOf("Ravivara", "Somavara", "Mangalavara", "Budhavara", "Guruvara", "Shukravara", "Shanivara")

    protected val months = listOf("Chaitra", "Vaishakha", "Jyeshtha", "Ashadha", "Shravana", "Bhadrapada", "Ashwin", "Kartika", "Margashirsha", "Pausha", "Magha", "Phalguna")

    protected val solarMonths = listOf(
        "Tapas", "Tapasya", "Madhu", "Madhava", "Shuchi", "Shukra", 
        "Nabhas", "Nabhasya", "Isha", "Urja", "Sahas", "Sahasya"
    )

    protected val rashis = listOf("Mesha", "Vrishabha", "Mithuna", "Karka", "Simha", "Kanya", "Tula", "Vrishchika", "Dhanu", "Makara", "Kumbha", "Meena")

    protected val ritus = listOf("Vasanta", "Grishma", "Varsha", "Sharad", "Hemanta", "Shishira")

    protected val samvatsaras = listOf(
        "Prabhava", "Vibhava", "Shukla", "Pramoda", "Prajapati", "Angira", "Shrimukha", "Bhava", "Yuva", "Dhatri",
        "Ishvara", "Bahudanya", "Pramathi", "Vikrama", "Vrisha", "Chitrabhanu", "Subhanu", "Tarana", "Parthiva", "Vyaya",
        "Sarvajit", "Sarvadhari", "Virodhi", "Vikriti", "Khara", "Nandana", "Vijaya", "Jaya", "Manmatha", "Durmukha",
        "Hemalamba", "Vilamba", "Vikari", "Sharvari", "Plava", "Shubhakrit", "Shobhakrit", "Krodhi", "Vishvavasu", "Parabhava",
        "Plavanga", "Kilaka", "Saumya", "Sadharana", "Virodhakrit", "Paridhavi", "Pramadicha", "Ananda", "Rakshasa", "Nala",
        "Pingala", "Kalayukta", "Siddharthi", "Raudri", "Durmati", "Dundubhi", "Rudhirodgari", "Raktakshi", "Krodhana", "Akshaya"
    )

    protected val muhurtas = listOf(
        "Rudra", "Ahi", "Mitra", "Pitri", "Vasu", "Vara", "Vishwedeva", "Vidhi", "Sutamukhi", "Puruhuta",
        "Wahni", "Naktanchara", "Varuna", "Aryama", "Bhaga", "Girisha", "Ajapada", "Ahirbudhanya", "Pushya", "Ashwini",
        "Yama", "Agni", "Vidhatri", "Kanda", "Aditi", "Jiva", "Vishnu", "Yumigadyuti", "Thyasti", "Samidra"
    )

    protected val praharas = listOf(
        "Pratah", "Sangava", "Madhyahna", "Aparahna",
        "Pradosha", "Nishitha", "Triyama", "Usha"
    )

    protected val vedicStars = listOf(
        "Dhruva", "Agastya", "Mrigavyadha", "Abhijit", "Kratu", "Pulaha", "Pulastya", "Atri", "Angiras", "Vasistha", "Marichi", "Arundhati",
        "Brahma-hridaya", "Sarama", "Mayavati",
        "Śiśumāra", "Hamsa", "Garuḍa", "Prajāpati", "Triśaṅku",
        "Rudra-tara", "Śveta-tara", "Viṣṇupada", "Saptarṣi"
    )

    protected val cardinalPoints = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")

    override fun getTithiName(number: Int): String = tithis.getOrElse(number - 1) { "Tithi $number" }
    override fun getNakshatraName(number: Int): String = nakshatras.getOrElse(number - 1) { "Naksatra $number" }
    override fun getYogaName(number: Int): String = yogas.getOrElse(number - 1) { "Yoga $number" }
    
    override fun getKaranaName(number: Int): String {
        return when (number) {
            1 -> karanas[0]
            in 2..57 -> karanas[((number - 2) % 7) + 1]
            58 -> karanas[8]
            59 -> karanas[9]
            60 -> karanas[10]
            else -> "Karana $number"
        }
    }

    override fun getVaraName(number: Int): String = varas.getOrElse(number - 1) { "Vara $number" }
    
    override fun getMonthName(number: Int, isAdhika: Boolean): String {
        val name = months.getOrElse(number - 1) { "Month $number" }
        return if (isAdhika) "Adhika $name" else name
    }

    override fun getSolarMonthName(number: Int): String = solarMonths.getOrElse(number - 1) { "Solar Month $number" }

    override fun getRashiName(number: Int): String = rashis.getOrElse(number - 1) { "Rashi $number" }
    override fun getRituName(number: Int): String = ritus.getOrElse(number - 1) { "Ritu $number" }
    override fun getAyanaName(isUttarayana: Boolean): String = if (isUttarayana) "Uttarayana" else "Dakshinayana"
    override fun getPakshaName(tithiNumber: Int): String = if (tithiNumber <= 15) "Shukla" else "Krishna"
    override fun getSamvatsaraName(index: Int): String = samvatsaras.getOrElse(index % 60) { "Samvatsara $index" }
    override fun getMuhurtaName(number: Int): String = muhurtas.getOrElse(number - 1) { "Muhurta $number" }
    override fun getPraharaName(number: Int): String = praharas.getOrElse(number - 1) { "Prahara $number" }
    
    override fun getPlanetName(planetId: Int): String {
        return when (planetId) {
            SweConst.SE_SUN -> "Surya"
            SweConst.SE_MOON -> "Candra"
            SweConst.SE_MARS -> "Mangala"
            SweConst.SE_MERCURY -> "Budha"
            SweConst.SE_JUPITER -> "Guru"
            SweConst.SE_VENUS -> "Shukra"
            SweConst.SE_SATURN -> "Shani"
            SweConst.SE_TRUE_NODE -> "Rahu"
            100 -> "Ketu"
            else -> "Planet $planetId"
        }
    }

    override fun getVedicStarName(index: Int): String = vedicStars.getOrElse(index) { "Star $index" }

    override fun getCardinalName(index: Int): String = cardinalPoints.getOrElse(index) { "" }

    override fun formatNumber(number: Any): String = number.toString()

    override fun formatTime(hour: Int, minute: Int): String {
        val h = hour.toString().padStart(2, '0')
        val m = minute.toString().padStart(2, '0')
        return "$h:$m"
    }

    override fun formatDate(day: Int, month: Int, year: Int): String {
        val d = day.toString().padStart(2, '0')
        val m = month.toString().padStart(2, '0')
        val y = year.toString()
        return "$d-$m-$y"
    }
}
