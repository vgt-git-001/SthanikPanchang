package com.example.sthanik_panchang.localization.implementations

import com.example.sthanik_panchang.model.UiLabels
import swisseph.SweConst

class SanskritLocalizer(val useDevanagari: Boolean = true) : DefaultLocalizer() {
    override val labels: UiLabels = if (useDevanagari) {
        UiLabels(
            appTitle = "स्थानिक पंचांग",
            sunrise = "सूर्योदय",
            sunset = "सूर्यास्त",
            moonrise = "चन्द्रोदय",
            moonset = "चन्द्रास्त",
            tithi = "तिथि",
            nakshatra = "नक्षत्र",
            yoga = "योग",
            karana = "करण",
            vara = "वार",
            masa = "मास",
            paksha = "पक्ष",
            ritu = "ऋतु",
            ayana = "अयन",
            sunRashi = "सूर्य राशि",
            moonRashi = "चन्द्र राशि",
            abhijitMuhurta = "अभिजित मुहूर्त",
            rahuKaalam = "राहु काल",
            yamaganda = "यमगण्ड",
            gulikaKaalam = "गुलिका काल",
            kalaCalculation = "काल गणना",
            lunarInfo = "चान्द्र विवरण",
            currentMuhurta = "वर्तमान मुहूर्त",
            currentPrahara = "वर्तमान प्रहर",
            shaka = "शक",
            samvatsara = "संवत्सर",
            endsAt = "समाप्ति: %s",
            adhika = "अधिक",
            rashiPravesha = "राशि प्रवेश"
        )
    } else {
        super.labels
    }

    private val tithisDev = listOf(
        "प्रतिपदा", "द्वितीया", "तृतीया", "चतुर्थी", "पञ्चमी", "षष्ठी", "सप्तमी", "अष्टमी",
        "नवमी", "दशमी", "एकादशी", "द्वादशी", "त्रयोदशी", "चतुर्दशी", "पूर्णिमा",
        "प्रतिपदा", "द्वितीया", "तृतीया", "चतुर्थी", "पञ्चमी", "षष्ठी", "सप्तमी", "अष्टमी",
        "नवमी", "दशमी", "एकादशी", "द्वादशी", "त्रयोर्दशी", "चतुर्दशी", "अमावस्या"
    )

    private val nakshatrasDev = listOf(
        "अश्विनी", "भरणी", "कृत्तिका", "रोहिणी", "मृगशिरा", "आर्द्रा", "पुनर्वसु", "पुष्य", "आश्लेषा",
        "मघा", "पूर्वा फाल्गुनी", "उत्तरा फाल्गुनी", "हस्त", "चित्रा", "स्वाती", "विशाखा", "अनुराधा", "ज्येष्ठा",
        "मूल", "पूर्वाषाढ़ा", "उत्तराषाढ़ा", "श्रवण", "धनिष्ठा", "शतभिषा", "पूर्वाभाद्रपद", "उत्तराभाद्रपद", "रेवती"
    )

    private val yogasDev = listOf(
        "विष्कुम्भ", "प्रीति", "आयुष्मान", "सौभाग्य", "शोभन", "अतिगण्ड", "सुकर्मा", "धृति", "शूल",
        "गण्ड", "वृद्धि", "ध्रुव", "व्याघात", "हर्षण", "वज्र", "सिद्धि", "व्यतिपात", "वरीयान",
        "परिघ", "शिव", "सिद्ध", "साध्य", "शुभ", "शुक्ल", "ब्रह्म", "इन्द्र", "वैधृति"
    )

    private val karanasDev = listOf(
        "किंस्तुघ्न", "बव", "बालव", "कौलव", "तैतिल", "गर", "वणिज", "विष्टि",
        "शकुनि", "चतुष्पद", "नाग"
    )

    private val varasDev = listOf("रविवार", "सोमवार", "मंगलवार", "बुधवार", "गुरुवार", "शुक्रवार", "शनिवार")
    private val monthsDev = listOf("चैत्र", "वैशाख", "ज्येष्ठ", "आषाढ़", "श्रावण", "भाद्रपद", "आश्विन", "कार्तिक", "मार्गशीर्ष", "पौष", "माघ", "फाल्गुन")
    private val rashisDev = listOf("मेष", "वृषभ", "मिथुन", "कर्क", "सिंह", "कन्या", "तुला", "वृश्चिक", "धनु", "मकर", "कुंभ", "मीन")
    private val ritusDev = listOf("वसन्त", "ग्रीष्म", "वर्षा", "शरद", "हेमन्त", "शिशिर")

    private val samvatsarasDev = listOf(
        "प्रभव", "विभव", "शुक्ल", "प्रमोद", "प्रजापति", "अंगिरा", "श्रीमुख", "भाव", "युवा", "धाता",
        "ईश्वर", "बहुधान्य", "प्रमाथी", "विक्रम", "वृष", "चित्रभानु", "स्वभानु", "तारण", "पार्थिव", "व्यय",
        "सर्वजित", "सर्वधारी", "विरोधी", "विकृति", "खर", "नन्दन", "विजय", "जय", "मन्मथ", "दुर्मुख",
        "हेमलम्बी", "विलम्बी", "विकारी", "शार्वरी", "प्लव", "शुभकृत", "शोभकृत", "क्रोधी", "विश्वावसु", "पराभव",
        "प्लवंग", "कीलक", "सौम्य", "साधारण", "विरोधकृत", "परिधावी", "प्रमादिचा", "नल", "राक्षस", "अनल",
        "पिंगल", "कालयुक्त", "सिद्धार्थ", "रौद्र", "दुर्मति", "दुन्दुभी", "रुधिरोद्गारी", "रक्ताक्षी", "क्रोधन", "अक्षय"
    )

    private val muhurtasDev = listOf(
        "रुद्र", "अहि", "मित्र", "पितृ", "वसु", "वाराह", "विश्वेदेवा", "विधि", "सतमुखी", "पुरुहूत",
        "वाहिनी", "नक्तंचर", "वरूण", "अर्यमा", "भग", "गिरीश", "अजपाद", "अहिर्बुध्न्य", "पुष्य", "अश्विनी",
        "यम", "अग्नि", "विधातृ", "कण्ड", "अदिति", "जीव", "विष्णु", "युमिगद्युति", "त्वाष्ट्र", "समिद्र"
    )

    private val praharasDev = listOf(
        "प्रातः", "संगव", "मध्याह्न", "अपराह्न",
        "प्रदोष", "निशीथ", "त्रियामा", "उषः"
    )

    private val planetsDev = mapOf(
        SweConst.SE_SUN to "सूर्य",
        SweConst.SE_MOON to "चन्द्र",
        SweConst.SE_MARS to "मंगल",
        SweConst.SE_MERCURY to "बुध",
        SweConst.SE_JUPITER to "गुरु",
        SweConst.SE_VENUS to "शुक्र",
        SweConst.SE_SATURN to "शनि",
        SweConst.SE_TRUE_NODE to "राहु",
        100 to "केतु"
    )

    private val digitsDev = "०१२३४५६७८९"

    override fun getTithiName(number: Int): String = if (useDevanagari) tithisDev.getOrElse(number - 1) { super.getTithiName(number) } else super.getTithiName(number)
    override fun getNakshatraName(number: Int): String = if (useDevanagari) nakshatrasDev.getOrElse(number - 1) { super.getNakshatraName(number) } else super.getNakshatraName(number)
    override fun getYogaName(number: Int): String = if (useDevanagari) yogasDev.getOrElse(number - 1) { super.getYogaName(number) } else super.getYogaName(number)
    
    override fun getKaranaName(number: Int): String {
        if (!useDevanagari) return super.getKaranaName(number)
        return when (number) {
            1 -> karanasDev[0]
            in 2..57 -> karanasDev[((number - 2) % 7) + 1]
            58 -> karanasDev[8]
            59 -> karanasDev[9]
            60 -> karanasDev[10]
            else -> super.getKaranaName(number)
        }
    }

    override fun getVaraName(number: Int): String = if (useDevanagari) varasDev.getOrElse(number - 1) { super.getVaraName(number) } else super.getVaraName(number)
    
    override fun getMonthName(number: Int, isAdhika: Boolean): String {
        if (!useDevanagari) return super.getMonthName(number, isAdhika)
        val name = monthsDev.getOrElse(number - 1) { super.getMonthName(number, isAdhika) }
        return if (isAdhika) "अधिक $name" else name
    }

    override fun getRashiName(number: Int): String = if (useDevanagari) rashisDev.getOrElse(number - 1) { super.getRashiName(number) } else super.getRashiName(number)
    override fun getRituName(number: Int): String = if (useDevanagari) ritusDev.getOrElse(number - 1) { super.getRituName(number) } else super.getRituName(number)
    override fun getAyanaName(isUttarayana: Boolean): String = if (useDevanagari) (if (isUttarayana) "उत्तरायण" else "दक्षिणायण") else super.getAyanaName(isUttarayana)
    override fun getPakshaName(tithiNumber: Int): String = if (useDevanagari) (if (tithiNumber <= 15) "शुक्ल" else "कृष्ण") else super.getPakshaName(tithiNumber)
    override fun getSamvatsaraName(index: Int): String = if (useDevanagari) samvatsarasDev.getOrElse(index % 60) { super.getSamvatsaraName(index) } else super.getSamvatsaraName(index)
    override fun getMuhurtaName(number: Int): String = if (useDevanagari) muhurtasDev.getOrElse(number - 1) { super.getMuhurtaName(number) } else super.getMuhurtaName(number)
    override fun getPraharaName(number: Int): String = if (useDevanagari) praharasDev.getOrElse(number - 1) { super.getPraharaName(number) } else super.getPraharaName(number)
    
    override fun getPlanetName(planetId: Int): String = if (useDevanagari) planetsDev[planetId] ?: super.getPlanetName(planetId) else super.getPlanetName(planetId)

    override fun formatNumber(number: Any): String {
        if (!useDevanagari) return super.formatNumber(number)
        val input = number.toString()
        return input.map { char ->
            if (char.isDigit()) {
                digitsDev.getOrElse(char.code - 48) { char }
            } else {
                char
            }
        }.joinToString("")
    }

    override fun formatTime(hour: Int, minute: Int): String {
        if (!useDevanagari) return super.formatTime(hour, minute)
        val h = formatNumber(hour.toString().padStart(2, '0'))
        val m = formatNumber(minute.toString().padStart(2, '0'))
        return "$h:$m"
    }

    override fun formatDate(day: Int, month: Int, year: Int): String {
        if (!useDevanagari) return super.formatDate(day, month, year)
        val d = formatNumber(day.toString().padStart(2, '0'))
        val m = formatNumber(month.toString().padStart(2, '0'))
        val y = formatNumber(year)
        return "$d-$m-$y"
    }
}
