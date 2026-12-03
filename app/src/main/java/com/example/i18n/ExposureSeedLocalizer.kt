package com.example.i18n

import com.example.data.ExposurePresetEntity

data class LocalizedExposureContent(
    val title: String,
    val categoryLabel: String,
    val durationLabel: String,
    val recommendedPaper: String,
    val climateNote: String,
    val description: String
)

enum class ExposureCategoryKey(val spanishDbValue: String) {
    ALL("Todos"),
    SOLSTICES("Solsticios y Equinoccios"),
    SOLARGRAPHY("Solarigrafía"),
    DAYLIGHT("Larga Exposición Diurna");

    fun label(strings: AppStrings): String = when (this) {
        ALL -> strings.expCatAll
        SOLSTICES -> strings.expCatSolstices
        SOLARGRAPHY -> strings.expCatSolargraphy
        DAYLIGHT -> strings.expCatDaylight
    }

    companion object {
        fun fromStoredCategory(category: String): ExposureCategoryKey = when {
            category == "Solsticios y Equinoccios" || category.contains("Solstic", true) || category.contains("Sonnenw", true) -> SOLSTICES
            category == "Solarigrafía" || category.contains("Solar", true) -> SOLARGRAPHY
            category == "Larga Exposición Diurna" || category.contains("Diurn", true) || category.contains("Daylight", true) || category.contains("Tages", true) -> DAYLIGHT
            else -> ALL
        }
    }
}

private data class SeedTranslationPack(
    val en: Triple<String, String, Triple<String, String, String>>, // title, duration, (paper, note, desc)
    val fr: Triple<String, String, Triple<String, String, String>>,
    val de: Triple<String, String, Triple<String, String, String>>,
    val pt: Triple<String, String, Triple<String, String, String>>
)

object ExposureSeedLocalizer {

    fun localize(preset: ExposurePresetEntity, language: AppLanguage, strings: AppStrings): LocalizedExposureContent {
        val catKey = ExposureCategoryKey.fromStoredCategory(preset.category)
        val catLabel = if (catKey == ExposureCategoryKey.ALL) preset.category else catKey.label(strings)
        val resolved = AppLanguage.resolve(language)
        if (resolved == AppLanguage.ES) {
            return LocalizedExposureContent(
                title = preset.title,
                categoryLabel = catLabel,
                durationLabel = preset.durationLabel,
                recommendedPaper = preset.recommendedPaper,
                climateNote = preset.climateNote,
                description = preset.description
            )
        }

        val pack = seedTranslations[preset.title]
        if (pack != null) {
            val chosen = when (resolved) {
                AppLanguage.FR -> pack.fr
                AppLanguage.DE -> pack.de
                AppLanguage.PT -> pack.pt
                else -> pack.en
            }
            return LocalizedExposureContent(
                title = chosen.first,
                categoryLabel = catLabel,
                durationLabel = chosen.second,
                recommendedPaper = chosen.third.first,
                climateNote = chosen.third.second,
                description = chosen.third.third
            )
        }

        // Custom user presets: localize date range format if applicable
        val daysCount = if (preset.endDayOfYear >= preset.startDayOfYear) {
            (preset.endDayOfYear - preset.startDayOfYear) + 1
        } else {
            (365 - preset.startDayOfYear) + preset.endDayOfYear + 1
        }
        val durationLocalized = if (preset.isCustom) {
            "$daysCount ${strings.daysUnit} (${DomainLocalizer.formatDayOfYear(preset.startDayOfYear, resolved)} – ${DomainLocalizer.formatDayOfYear(preset.endDayOfYear, resolved)})"
        } else {
            preset.durationLabel
        }
        return LocalizedExposureContent(
            title = preset.title,
            categoryLabel = catLabel,
            durationLabel = durationLocalized,
            recommendedPaper = preset.recommendedPaper,
            climateNote = preset.climateNote,
            description = preset.description
        )
    }

    private fun pack(
        title: String, dur: String, paper: String, note: String, desc: String
    ) = Triple(title, dur, Triple(paper, note, desc))

    private val seedTranslations: Map<String, SeedTranslationPack> = mapOf(
        "Solsticio a Solsticio (Clásica 6 meses)" to SeedTranslationPack(
            en = pack("Solstice to Solstice (Classic 6 months)", "182 days (21 Jun – 21 Dec)", "Ilford Multigrade V RC", "All climates · Ideal 330/500 ml can", "The definitive solargraphy: records the full vertical band of the sun's annual path from highest to lowest altitude without repeating trails."),
            fr = pack("Solstice à Solstice (Classique 6 mois)", "182 jours (21 Jun – 21 Déc)", "Ilford Multigrade V RC", "Tous climats · Idéal canette 330/500 ml", "La solarigraphie ultime : capture toute la bande verticale de la course solaire annuelle sans superposer les arcs."),
            de = pack("Sonnenwende zu Sonnenwende (6 Monate)", "182 Tage (21 Jun – 21 Dez)", "Ilford Multigrade V RC", "Jedes Klima · Ideal 330/500 ml Dose", "Der Klassiker der Solarigrafie: erfasst das gesamte vertikale Band des jährlichen Sonnenlaufs ohne doppelte Spuren."),
            pt = pack("Solstício a Solstício (Clássica 6 meses)", "182 dias (21 Jun – 21 Dez)", "Ilford Multigrade V RC", "Todo o clima · Ideal lata 330/500 ml", "A solarigrafia definitiva: regista toda a faixa vertical do percurso anual do sol da altura máxima à mínima sem repetir rastos.")
        ),
        "Equinoccio a Solsticio (Estacional 3 meses)" to SeedTranslationPack(
            en = pack("Equinox to Solstice (Seasonal 3 months)", "91 days (20 Mar – 21 Jun)", "Fomaspeed Variant III", "Sunny or mixed climate", "Outstanding balance between arc density and cloud crispness. Prevents overexposure in high-insolation latitudes."),
            fr = pack("Équinoxe à Solstice (Saisonnière 3 mois)", "91 jours (20 Mar – 21 Jun)", "Fomaspeed Variant III", "Climat ensoleillé ou mixte", "Équilibre remarquable entre densité des arcs et netteté des nuages, tout en évitant la surexposition."),
            de = pack("Tagundnachtgleiche zu Sonnenwende (3 Monate)", "91 Tage (20 Mär – 21 Jun)", "Fomaspeed Variant III", "Sonnig oder gemischt", "Hervorragende Balance aus Bogendichte und Wolkenzeichnung. Verhindert Überbelichtung in sonnenreichen Regionen."),
            pt = pack("Equinócio a Solstício (Sazonal 3 meses)", "91 dias (20 Mar – 21 Jun)", "Fomaspeed Variant III", "Clima soalheiro ou misto", "Excelente equilíbrio entre densidade dos arcos e nitidez das nuvens. Evita sobre-exposição em latitudes de alta insolação.")
        ),
        "Solsticio de Verano (Arcos cenitales)" to SeedTranslationPack(
            en = pack("Summer Solstice (Zenithal arcs)", "29 days centered on Solstice", "Ilford Multigrade V RC", "High sun · Tilt camera +15° to +25°", "The sun reaches its highest altitude and moves slowly in declination, creating a very dense, dramatic upper light band."),
            fr = pack("Solstice d'Été (Arcs zénithaux)", "29 jours centrés sur le Solstice", "Ilford Multigrade V RC", "Forte insolation · Incliner +15° à +25°", "Le soleil atteint sa hauteur maximale et varie peu en déclinaison, créant une bande lumineuse supérieure très dense."),
            de = pack("Sommersonnenwende (Zenitbögen)", "29 Tage um die Sonnenwende", "Ilford Multigrade V RC", "Hohe Sonne · Neigung +15° bis +25°", "Die Sonne erreicht ihre maximale Höhe und ändert die Deklination langsam, was ein sehr dichtes oberes Lichtband erzeugt."),
            pt = pack("Solstício de Verão (Arcos zenitais)", "29 dias centrados no Solstício", "Ilford Multigrade V RC", "Alta insolação · Inclinar +15° a +25°", "O sol atinge a máxima altitude e desloca-se lentamente em declinação, criando uma faixa superior muito densa.")
        ),
        "Solsticio de Invierno (Arcos rasantes)" to SeedTranslationPack(
            en = pack("Winter Solstice (Low grazing arcs)", "31 days centered on Solstice", "Kentmere VC Select RC", "Low sun · Tilt 0° to +10°", "Low solar trails grazing buildings and ridges. Tolerates slightly larger pinholes to capture the winter landscape."),
            fr = pack("Solstice d'Hiver (Arcs rasants)", "31 jours centrés sur le Solstice", "Kentmere VC Select RC", "Faible insolation · Inclinaison 0° à +10°", "Traces basses rasant bâtiments et montagnes. Accepte un sténopé un peu plus ouvert pour détailler le paysage hivernal."),
            de = pack("Wintersonnenwende (Flache Bögen)", "31 Tage um die Sonnenwende", "Kentmere VC Select RC", "Tiefe Sonne · Neigung 0° bis +10°", "Flache Sonnenbahnen über Gebäuden und Bergen. Erlaubt etwas größere Lochblenden für die Winterlandschaft."),
            pt = pack("Solstício de Inverno (Arcos rasantes)", "31 dias centrados no Solstício", "Kentmere VC Select RC", "Baixa insolação · Inclinação 0° a +10°", "Rastos solares baixos que roçam edifícios e montanhas. Admite estenopos ligeiramente maiores para captar a paisagem.")
        ),
        "Equinoccio de Primavera (Máxima separación)" to SeedTranslationPack(
            en = pack("Spring Equinox (Max arc separation)", "29 days (6 Mar – 3 Apr)", "Fomaspeed Variant III", "Rapid declination shift (~0.4°/day)", "Around the equinox the sun changes height at peak daily speed, producing crisp, cleanly separated individual arcs."),
            fr = pack("Équinoxe de Printemps (Séparation max)", "29 jours (6 Mar – 3 Avr)", "Fomaspeed Variant III", "Déclinaison rapide (~0.4°/jour)", "Autour de l'équinoxe la hauteur du soleil change le plus vite chaque jour, donnant des arcs bien séparés."),
            de = pack("Frühlings-Äquinoktium (Max. Abstand)", "29 Tage (6 Mär – 3 Apr)", "Fomaspeed Variant III", "Schnelle Deklination (~0.4°/Tag)", "Rund um die Tagundnachtgleiche ändert sich die Sonnenhöhe am schnellsten und erzeugt sauber getrennte Einzelbögen."),
            pt = pack("Equinócio da Primavera (Máxima separação)", "29 dias (6 Mar – 3 Abr)", "Fomaspeed Variant III", "Mudança rápida de declinação (~0.4°/dia)", "Em torno do equinócio o sol muda de altura à velocidade diária máxima, produzindo arcos individuais bem separados.")
        ),
        "Equinoccio de Otoño (Descenso dorado)" to SeedTranslationPack(
            en = pack("Autumn Equinox (Golden descent)", "29 days (8 Sep – 6 Oct)", "Ilford Multigrade V RC", "Clear skies & photogenic storms", "Autumn cloud breaks carve Morse-code-like dashed trails over a well-balanced landscape."),
            fr = pack("Équinoxe d'Automne (Descente dorée)", "29 jours (8 Sep – 6 Oct)", "Ilford Multigrade V RC", "Jours clairs et orages photogéniques", "Les passages nuageux d'automne dessinent des pointillés façon morse au-dessus d'un paysage équilibré."),
            de = pack("Herbst-Äquinoktium (Goldener Abstieg)", "29 Tage (8 Sep – 6 Okt)", "Ilford Multigrade V RC", "Klare Tage & fotogene Schauer", "Herbstliche Wolkenlücken erzeugen unterbrochene Morsezeichen-Bahnen über einer ausgewogenen Landschaft."),
            pt = pack("Equinócio de Outono (Descida dourada)", "29 dias (8 Set – 6 Out)", "Ilford Multigrade V RC", "Dias limpos e trovoadas fotogénicas", "As interrupções por nuvens outonais geram traços descontínuos estilo código Morse sobre uma paisagem equilibrada.")
        ),
        "Solarigrafía Express (Prueba de 7 días)" to SeedTranslationPack(
            en = pack("Express Solargraphy (7-day test)", "7 days", "Kentmere VC Select RC", "Ideal with 4+ sunny days", "Ideal for verifying light-tightness, can aim, and paper trim before committing to a 6-month exposure."),
            fr = pack("Solarigraphie Express (Test 7 jours)", "7 jours", "Kentmere VC Select RC", "Idéal avec 4+ jours ensoleillés", "Parfait pour valider l'étanchéité à la lumière, l'orientation et la découpe avant une pose de 6 mois."),
            de = pack("Express-Solarigrafie (7-Tage-Test)", "7 Tage", "Kentmere VC Select RC", "Ideal bei 4+ Sonnentagen", "Perfekt zum Prüfen von Lichtdichtheit, Ausrichtung und Papierzuschnitt vor einer 6-Monats-Belichtung."),
            pt = pack("Solarigrafia Express (Teste de 7 dias)", "7 dias", "Kentmere VC Select RC", "Ideal com 4+ dias de sol", "Perfeita para validar estanquidade à luz, orientação da lata e recorte antes de arriscar uma exposição de 6 meses.")
        ),
        "Solarigrafía Urbana de 1 Mes" to SeedTranslationPack(
            en = pack("1-Month Urban Solargraphy", "30 days", "Ilford Multigrade V RC", "Lower vandalism risk in cities", "Balanced window for city spots where a can cannot stay out half a year. Combines sharp architecture with ~30 arcs."),
            fr = pack("Solarigraphie Urbaine de 1 Mois", "30 jours", "Ilford Multigrade V RC", "Risque réduit en milieu urbain", "Fenêtre idéale en ville quand un boîtier ne peut rester 6 mois : architecture nette et ~30 arcs solaires."),
            de = pack("Städtische 1-Monats-Solarigrafie", "30 Tage", "Ilford Multigrade V RC", "Geringeres Risiko in der Stadt", "Ausgewogener Zeitraum für urbane Orte. Kombiniert detailreiche Architektur mit rund 30 Sonnenbögen."),
            pt = pack("Solarigrafia Urbana de 1 Mês", "30 dias", "Ilford Multigrade V RC", "Menor risco de vandalismo na cidade", "Janela equilibrada para ambientes urbanos onde a lata não pode ficar meio ano. Combina arquitetura com ~30 arcos.")
        ),
        "Solarigrafía Anual Completa (365 días)" to SeedTranslationPack(
            en = pack("Full Annual Solargraphy (365 days)", "365 days (Full year)", "Adox MCC / Fiber Base FB", "Seal against moisture with foil tape", "Requires a very fine pinhole (0.25–0.30 mm) and waterproof housing to avoid emulsion mold across the full year."),
            fr = pack("Solarigraphie Annuelle (365 jours)", "365 jours (Année complète)", "Adox MCC / Baryté FB", "Étanchéifier avec ruban alu", "Exige un sténopé très fin (0.25–0.30 mm) et une boîte étanche pour éviter les moisissures sur l'émulsion."),
            de = pack("Ganzjahres-Solarigrafie (365 Tage)", "365 Tage (Ganzes Jahr)", "Adox MCC / Baryt FB", "Mit Aluklebeband abdichten", "Erfordert sehr feines Loch (0.25–0.30 mm) und wasserdichtes Gehäuse gegen Schimmel auf der Emulsion."),
            pt = pack("Solarigrafia Anual Completa (365 dias)", "365 dias (Ano completo)", "Adox MCC / Baritado FB", "Selar humidade com fita de alumínio", "Requer estenopo muito fino (0.25–0.30 mm) e lata estanque para evitar bolor na emulsão ao longo do ano.")
        ),
        "Estenopeica Diurna — Sol Directo (Sunny 16)" to SeedTranslationPack(
            en = pack("Daylight Pinhole — Direct Sun (Sunny 16)", "20 s – 4 min (by f-stop)", "Ilford Multigrade V RC (Developed)", "EV 15 · Apply reciprocity factor", "For traditional pinhole photography with darkroom chemical development. Use the daylight calculator above for your exact f-stop."),
            fr = pack("Sténopé Diurne — Plein Soleil (Sunny 16)", "20 s – 4 min (selon f/stop)", "Ilford Multigrade V RC (Développé)", "EV 15 · Corriger la réciprocité", "Pour sténopé traditionnel avec développement en chambre noire. Utilisez le calculateur diurne ci-dessus."),
            de = pack("Tageslicht-Lochkamera — Sonne (Sunny 16)", "20 s – 4 min (je nach Blende)", "Ilford Multigrade V RC (Entwickelt)", "EV 15 · Schwarzschild-Effekt beachten", "Für klassische Lochfotografie mit chemischer Entwicklung in der Dunkelkammer."),
            pt = pack("Estenopeica Diurna — Sol Direto (Sunny 16)", "20 s – 4 min (consoante f-stop)", "Ilford Multigrade V RC (Revelado)", "EV 15 · Aplicar correção reciprocidade", "Para fotografia estenopeica tradicional com revelação química. Use o calculador diurno superior para o seu f-stop exato.")
        ),
        "Estenopeica Diurna — Nublado / Sombra" to SeedTranslationPack(
            en = pack("Daylight Pinhole — Overcast / Shade", "3 min – 35 min (by f-stop)", "B&W Film (ISO 100) or RC Paper", "EV 12 (+3 stops over Sunny 16)", "Soft diffused light ideal for architecture and silky water. Reciprocity failure markedly extends times on photo paper."),
            fr = pack("Sténopé Diurne — Couvert / Ombre", "3 min – 35 min (selon f/stop)", "Film N&B (ISO 100) ou Papier RC", "EV 12 (+3 IL sur Sunny 16)", "Lumière diffuse idéale pour l'architecture et l'eau soyeuse. L'effet Schwarzschild allonge nettement la pose sur papier."),
            de = pack("Tageslicht-Lochkamera — Bewölkt / Schatten", "3 min – 35 min (je nach Blende)", "S/W-Film (ISO 100) oder RC-Papier", "EV 12 (+3 Blenden über Sunny 16)", "Diffuses Licht ideal für Architektur und weiches Wasser. Der Schwarzschildeffekt verlängert Papierzeiten deutlich."),
            pt = pack("Estenopeica Diurna — Nublado / Sombra", "3 min – 35 min (consoante f-stop)", "Película P&B (ISO 100) ou Papel RC", "EV 12 (+3 passos sobre Sunny 16)", "Luz difusa ideal para arquitetura e água sedosa. A falha de reciprocidade prolonga bastante os tempos em papel fotográfico.")
        ),
        "Hora Dorada / Crepúsculo Estenopeico" to SeedTranslationPack(
            en = pack("Golden Hour / Twilight Pinhole", "15 min – 2 h (with film)", "B&W Film (ISO 100)", "EV 10 (+5 stops) · Sturdy tripod", "Long exposures erase pedestrians and traffic while leaving light trails and smooth skies."),
            fr = pack("Heure Dorée / Crépuscule Sténopé", "15 min – 2 h (avec film)", "Film N&B (ISO 100)", "EV 10 (+5 IL) · Trépied stable", "Les poses longues effacent piétons et trafic en ne gardant que les traînées lumineuses et des ciels doux."),
            de = pack("Goldene Stunde / Dämmerung", "15 min – 2 h (mit Film)", "S/W-Film (ISO 100)", "EV 10 (+5 Blenden) · Stabiles Stativ", "Lange Belichtungen lassen Passanten und Verkehr verschwinden und zeichnen weiche Lichtspuren."),
            pt = pack("Hora Dourada / Crepúsculo Estenopeico", "15 min – 2 h (com película)", "Película P&B (ISO 100)", "EV 10 (+5 passos) · Tripé firme", "Tempos longos que apagam peões e trânsito urbano deixando rastos luminosos e céus suaves.")
        )
    )
}
