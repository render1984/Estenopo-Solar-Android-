package com.example.i18n

data class PdfStrings(
    val headerTitle: String,
    val headerSubtitlePrefix: String,
    val locationPrefix: String,
    val generatedPrefix: String,
    val sec1Title: String,
    val rowGeometry: String,
    val rowRealFocal: String,
    val rowOptimalFocal: String,
    val rowPinhole: String,
    val rowRayleigh: String,
    val rowTool: String,
    val rowOptimalCut: String,
    val rowCommercial: String,
    val rowFov: String,
    val rowEdgeLight: String,
    val sec2Title: String,
    val rowWindow: String,
    val rowDatesPrefix: String,
    val rowDuration: String,
    val rowAzimuth: String,
    val rowTilt: String,
    val rowRecShort: String,
    val rowSummerAlt: String,
    val rowEquinoxAlt: String,
    val rowWinterAlt: String,
    val rowDaylightSun: String,
    val rowDaylightOvercast: String,
    val lightHoursSuffix: String,
    val sec3Title: String,
    val plotPaperPrefix: String,
    val plotAzShort: String,
    val plotTiltShort: String,
    val plotFovShort: String,
    val framingPrefix: String,
    val sec4Title: String,
    val guideCutBullet: (paperName: String, wMm: Int, hMm: Int, wCm: String, hCm: String) -> String,
    val guideMountCylBullet: (arcDeg: Int, diamMm: Int) -> String,
    val guideMountBoxBullet: (focalMm: Int, optFocalMm: Int) -> String,
    val guideDrillBullet: (rayleighStr: String, needle: String) -> String,
    val ruler1Label: String,
    val footerText: String,
    val page2Title: String,
    val page2SubtitlePrefix: String,
    val page2SecATitlePrefix: String,
    val scaleTrueLabel: (w: Int, h: Int) -> String,
    val scaleReducedLabel: (pct: Int, w: Int, h: Int) -> String,
    val page2CutNote: (rayleighStr: String) -> String,
    val towardSkyNote: String,
    val page2SecBTitlePrefix: String,
    val page2WedgeNote: String,
    val tabLabel: String,
    val baseHeightLabel: (baseMm: Int, heightMm: Int) -> String,
    val restCameraHere: String,
    val ruler2Label: String,
    val pageVisTitle: String,
    val pageVisSubtitle: String,
    val visPaperTitle: String,
    val vis3dTitle: String,
    val visPhotoTitle: String,
    val visTrailsTitle: String,
    val visPaperCaption: (paperName: String, isNegative: Boolean, durationDays: Int) -> String,
    val vis3dCaption: (azDeg: Int, tiltDeg: Int, fovH: Int, fovV: Int) -> String,
    val visPhotoCaption: (camModel: String?, focal35Mm: Int, azDeg: Int, tiltDeg: Int) -> String,
    val visTrailsCaption: (pctInside: Int, azDeg: Int, tiltDeg: Int) -> String,
    val pageNumberLabel: (page: Int, total: Int) -> String
)

fun pdfStringsFor(language: AppLanguage): PdfStrings = when (AppLanguage.resolve(language)) {
    AppLanguage.ES -> PdfStringsEs
    AppLanguage.EN -> PdfStringsEn
    AppLanguage.FR -> PdfStringsFr
    AppLanguage.DE -> PdfStringsDe
    AppLanguage.PT -> PdfStringsPt
    AppLanguage.SYSTEM -> PdfStringsEn
}

private val PdfStringsEs = PdfStrings(
    headerTitle = "ESTENOPO SOLAR · FICHA TÉCNICA",
    headerSubtitlePrefix = "Planificación de Cámara Estenopeica y Solarigrafía",
    locationPrefix = "Ubicación",
    generatedPrefix = "Generado",
    sec1Title = "1. PARÁMETROS ÓPTICOS Y PAPEL",
    rowGeometry = "Geometría",
    rowRealFocal = "Distancia focal real",
    rowOptimalFocal = "Focal óptima sugerida",
    rowPinhole = "Estenopo configurado",
    rowRayleigh = "Óptimo Rayleigh",
    rowTool = "Herramienta sugerida",
    rowOptimalCut = "Papel óptimo (corte)",
    rowCommercial = "Formato comercial",
    rowFov = "Campo de visión (FOV)",
    rowEdgeLight = "Iluminación bordes",
    sec2Title = "2. ASTRONOMÍA Y EXPOSICIÓN",
    rowWindow = "Ventana elegida",
    rowDatesPrefix = "Fechas",
    rowDuration = "Duración total",
    rowAzimuth = "Acimut configurado",
    rowTilt = "Inclinación vertical",
    rowRecShort = "Rec",
    rowSummerAlt = "Alt. Solst. Verano",
    rowEquinoxAlt = "Alt. Equinoccios",
    rowWinterAlt = "Alt. Solst. Invierno",
    rowDaylightSun = "Diurna Sol (Recip.)",
    rowDaylightOvercast = "Diurna Nublado",
    lightHoursSuffix = "h luz",
    sec3Title = "3. SIMULACIÓN DE TRAZAS SOLARES SOBRE EL PAPEL",
    plotPaperPrefix = "Papel",
    plotAzShort = "Az",
    plotTiltShort = "Incl",
    plotFovShort = "FOV",
    framingPrefix = "Encuadre estimado",
    sec4Title = "4. GUÍA DE CORTE DE PAPEL Y ESCALA DE VERIFICACIÓN 1:1",
    guideCutBullet = { paper, w, h, wc, hc ->
        "• Cortar papel fotográfico ($paper) a exactamente $w mm × $h mm ($wc × $hc cm)."
    },
    guideMountCylBullet = { arc, diam ->
        "• Envolvente cilíndrico de $arc° dentro de diámetro $diam mm (dejar espacio libre alrededor del estenopo)."
    },
    guideMountBoxBullet = { focal, opt ->
        "• Montar plano en el fondo de la caja a $focal mm del estenopo (óptimo gran angular: $opt mm)."
    },
    guideDrillBullet = { ray, needle ->
        "• Perforar lámina de latón/aluminio a $ray mm ($needle), lijar rebabas y ennegrecer interior."
    },
    ruler1Label = "Regla de verificación 1:1 (50 mm = 5 cm) · Imprimir al 100% sin escalar",
    footerText = "Estenopo Solar · Calculadora Astronómica y Simulador de Cámaras Estenopeicas",
    page2Title = "PLANTILLA DE CORTE 1:1 Y CUÑA DE INCLINACIÓN",
    page2SubtitlePrefix = "Imprimir al 100% (Sin ajustar a página)",
    page2SecATitlePrefix = "A. PLANTILLA DE PAPEL FOTOGRÁFICO",
    scaleTrueLabel = { w, h -> "ESCALA REAL 1:1 ($w × $h mm)" },
    scaleReducedLabel = { pct, w, h -> "ESCALA $pct% (Tamaño real $w × $h mm excede A4)" },
    page2CutNote = { ray -> "Recorta por la línea discontinua. La cruz central marca el eje opuesto al estenopo (Ø óptimo $ray mm)." },
    towardSkyNote = "hacia el cielo",
    page2SecBTitlePrefix = "B. CUÑA PLEGABLE DE INCLINACIÓN 1:1 · ÁNGULO",
    page2WedgeNote = "Transfiere este triángulo a cartón rígido o aluminio, recorta y apóyalo bajo la lata/caja para fijar la inclinación exacta.",
    tabLabel = "PESTAÑA",
    baseHeightLabel = { b, h -> "Base: $b mm · Alzada: $h mm" },
    restCameraHere = "APOYAR CÁMARA AQUÍ",
    ruler2Label = "Control de escala 1:1 (100 mm = 10 cm)",
    pageVisTitle = "VISUALIZACIONES DE LA SIMULACIÓN",
    pageVisSubtitle = "Vistas exportadas de papel, bóveda 3D, foto real y trazas técnicas",
    visPaperTitle = "SIMULACIÓN EN PAPEL FOTOGRÁFICO",
    vis3dTitle = "BÓVEDA CELESTE Y ENCUADRE 3D",
    visPhotoTitle = "SUPERPOSICIÓN EN FOTO REAL",
    visTrailsTitle = "DIAGRAMA TÉCNICO DE TRAZAS SOLARES",
    visPaperCaption = { paper, isNeg, days ->
        "$paper · ${if (isNeg) "Negativo directo" else "Positivo invertido"} · Exposición estimada de $days días"
    },
    vis3dCaption = { az, tilt, fh, fv ->
        "Bóveda 3D orientada a Acimut $az° e Inclinación ${if (tilt >= 0) "+$tilt" else "$tilt"}° · FOV $fh° × $fv°"
    },
    visPhotoCaption = { model, f35, az, tilt ->
        "${model ?: "Foto de referencia"} · ${f35} mm eq. · Acimut $az°, Inclinación ${if (tilt >= 0) "+$tilt" else "$tilt"}°"
    },
    visTrailsCaption = { pct, az, tilt ->
        "Trazas analíticas · Encuadre en papel: $pct% · Acimut $az°, Inclinación ${if (tilt >= 0) "+$tilt" else "$tilt"}°"
    },
    pageNumberLabel = { page, total -> "Pág. $page / $total" }
)

private val PdfStringsEn = PdfStrings(
    headerTitle = "ESTENOPO SOLAR · TECHNICAL SHEET",
    headerSubtitlePrefix = "Pinhole Camera & Solargraphy Planning",
    locationPrefix = "Location",
    generatedPrefix = "Generated",
    sec1Title = "1. OPTICS & PAPER PARAMETERS",
    rowGeometry = "Geometry",
    rowRealFocal = "Actual focal length",
    rowOptimalFocal = "Suggested focal",
    rowPinhole = "Configured pinhole",
    rowRayleigh = "Rayleigh optimum",
    rowTool = "Suggested tool",
    rowOptimalCut = "Optimal paper cut",
    rowCommercial = "Commercial format",
    rowFov = "Field of view (FOV)",
    rowEdgeLight = "Edge illumination",
    sec2Title = "2. ASTRONOMY & EXPOSURE",
    rowWindow = "Selected window",
    rowDatesPrefix = "Dates",
    rowDuration = "Total duration",
    rowAzimuth = "Configured azimuth",
    rowTilt = "Vertical tilt",
    rowRecShort = "Rec",
    rowSummerAlt = "Summer Solst. Alt.",
    rowEquinoxAlt = "Equinox Altitude",
    rowWinterAlt = "Winter Solst. Alt.",
    rowDaylightSun = "Daylight Sun (Recip.)",
    rowDaylightOvercast = "Daylight Overcast",
    lightHoursSuffix = "h light",
    sec3Title = "3. SIMULATED SOLAR TRAILS ON PAPER",
    plotPaperPrefix = "Paper",
    plotAzShort = "Az",
    plotTiltShort = "Tilt",
    plotFovShort = "FOV",
    framingPrefix = "Estimated framing",
    sec4Title = "4. PAPER CUTTING GUIDE & 1:1 SCALE RULER",
    guideCutBullet = { paper, w, h, wc, hc ->
        "• Cut photo paper ($paper) to exactly $w mm × $h mm ($wc × $hc cm)."
    },
    guideMountCylBullet = { arc, diam ->
        "• Wrap cylinder arc of $arc° inside $diam mm diameter (leave clearance around the pinhole)."
    },
    guideMountBoxBullet = { focal, opt ->
        "• Mount flat at rear wall $focal mm from pinhole (wide-angle optimum: $opt mm)."
    },
    guideDrillBullet = { ray, needle ->
        "• Pierce brass/aluminum shim to $ray mm ($needle), sand burrs smooth, and blacken interior."
    },
    ruler1Label = "1:1 verification ruler (50 mm = 5 cm) · Print at 100% scale (no scaling)",
    footerText = "Estenopo Solar · Astronomical Calculator & Pinhole Camera Simulator",
    page2Title = "1:1 CUTTING TEMPLATE & TILT WEDGE",
    page2SubtitlePrefix = "Print at 100% (Do not fit to page)",
    page2SecATitlePrefix = "A. PHOTO PAPER CUTTING TEMPLATE",
    scaleTrueLabel = { w, h -> "TRUE 1:1 SCALE ($w × $h mm)" },
    scaleReducedLabel = { pct, w, h -> "SCALE $pct% (True size $w × $h mm exceeds A4)" },
    page2CutNote = { ray -> "Cut along the dashed line. Center crosshair marks the axis opposite the pinhole (optimal Ø $ray mm)." },
    towardSkyNote = "toward sky",
    page2SecBTitlePrefix = "B. FOLDABLE 1:1 TILT WEDGE · ANGLE",
    page2WedgeNote = "Transfer this triangle to rigid cardboard or aluminum, cut out, and rest the can/box on top to lock the exact tilt.",
    tabLabel = "TAB",
    baseHeightLabel = { b, h -> "Base: $b mm · Rise: $h mm" },
    restCameraHere = "REST CAMERA HERE",
    ruler2Label = "1:1 scale check (100 mm = 10 cm)",
    pageVisTitle = "SIMULATION VISUALIZATIONS",
    pageVisSubtitle = "Exported views of paper, 3D dome, real photo, and technical trails",
    visPaperTitle = "PHOTOGRAPHIC PAPER SIMULATION",
    vis3dTitle = "3D CELESTIAL DOME & FRAMING",
    visPhotoTitle = "REAL PHOTO OVERLAY",
    visTrailsTitle = "TECHNICAL SOLAR TRAILS DIAGRAM",
    visPaperCaption = { paper, isNeg, days ->
        "$paper · ${if (isNeg) "Direct negative" else "Inverted positive"} · $days-day exposure simulation"
    },
    vis3dCaption = { az, tilt, fh, fv ->
        "3D dome aimed at Azimuth $az°, Tilt ${if (tilt >= 0) "+$tilt" else "$tilt"}° · FOV $fh° × $fv°"
    },
    visPhotoCaption = { model, f35, az, tilt ->
        "${model ?: "Reference photo"} · ${f35} mm eq. · Azimuth $az°, Tilt ${if (tilt >= 0) "+$tilt" else "$tilt"}°"
    },
    visTrailsCaption = { pct, az, tilt ->
        "Analytical trails · Inside paper frame: $pct% · Azimuth $az°, Tilt ${if (tilt >= 0) "+$tilt" else "$tilt"}°"
    },
    pageNumberLabel = { page, total -> "Page $page / $total" }
)

private val PdfStringsFr = PdfStrings(
    headerTitle = "ESTENOPO SOLAR · FICHE TECHNIQUE",
    headerSubtitlePrefix = "Planification Sténopé et Solarigraphie",
    locationPrefix = "Lieu",
    generatedPrefix = "Généré",
    sec1Title = "1. PARAMÈTRES OPTIQUES ET PAPIER",
    rowGeometry = "Géométrie",
    rowRealFocal = "Focale réelle",
    rowOptimalFocal = "Focale conseillée",
    rowPinhole = "Sténopé configuré",
    rowRayleigh = "Optimum Rayleigh",
    rowTool = "Outil conseillé",
    rowOptimalCut = "Découpe papier",
    rowCommercial = "Format commercial",
    rowFov = "Champ (FOV)",
    rowEdgeLight = "Lumière aux bords",
    sec2Title = "2. ASTRONOMIE ET EXPOSITION",
    rowWindow = "Fenêtre choisie",
    rowDatesPrefix = "Dates",
    rowDuration = "Durée totale",
    rowAzimuth = "Azimut configuré",
    rowTilt = "Inclinaison",
    rowRecShort = "Rec",
    rowSummerAlt = "Alt. Solst. Été",
    rowEquinoxAlt = "Alt. Équinoxes",
    rowWinterAlt = "Alt. Solst. Hiver",
    rowDaylightSun = "Diurne Soleil (Récip.)",
    rowDaylightOvercast = "Diurne Couvert",
    lightHoursSuffix = "h jour",
    sec3Title = "3. SIMULATION DES TRACES SOLAIRES SUR PAPIER",
    plotPaperPrefix = "Papier",
    plotAzShort = "Az",
    plotTiltShort = "Incl",
    plotFovShort = "FOV",
    framingPrefix = "Cadrage estimé",
    sec4Title = "4. GUIDE DE DÉCOUPE ET RÈGLE D'ÉCHELLE 1:1",
    guideCutBullet = { paper, w, h, wc, hc ->
        "• Couper le papier ($paper) à exactement $w mm × $h mm ($wc × $hc cm)."
    },
    guideMountCylBullet = { arc, diam ->
        "• Enrouler sur $arc° dans un diamètre de $diam mm (laisser un espace libre autour du sténopé)."
    },
    guideMountBoxBullet = { focal, opt ->
        "• Fixer à plat au fond à $focal mm du sténopé (optimum grand-angle : $opt mm)."
    },
    guideDrillBullet = { ray, needle ->
        "• Percer la lame laiton/alu à $ray mm ($needle), poncer les bavures et noircir l'intérieur."
    },
    ruler1Label = "Règle de contrôle 1:1 (50 mm = 5 cm) · Imprimer à 100% sans mise à l'échelle",
    footerText = "Estenopo Solar · Calculateur Astronomique et Simulateur Sténopé",
    page2Title = "GABARIT DE COUPE 1:1 ET CALE D'INCLINAISON",
    page2SubtitlePrefix = "Imprimer à 100% (Sans ajuster à la page)",
    page2SecATitlePrefix = "A. GABARIT PAPIER PHOTO",
    scaleTrueLabel = { w, h -> "ÉCHELLE RÉELLE 1:1 ($w × $h mm)" },
    scaleReducedLabel = { pct, w, h -> "ÉCHELLE $pct% (Taille réelle $w × $h mm > A4)" },
    page2CutNote = { ray -> "Couper sur les pointillés. La croix centrale marque l'axe opposé au sténopé (Ø optimal $ray mm)." },
    towardSkyNote = "vers le ciel",
    page2SecBTitlePrefix = "B. CALE PLIABLE D'INCLINAISON 1:1 · ANGLE",
    page2WedgeNote = "Reportez ce triangle sur du carton rigide ou de l'alu, découpez et posez la boîte dessus pour fixer l'angle exact.",
    tabLabel = "LANGUETTE",
    baseHeightLabel = { b, h -> "Base : $b mm · Hauteur : $h mm" },
    restCameraHere = "POSER LA BOÎTE ICI",
    ruler2Label = "Contrôle d'échelle 1:1 (100 mm = 10 cm)",
    pageVisTitle = "VISUALISATIONS DE LA SIMULATION",
    pageVisSubtitle = "Vues exportées papier, voûte 3D, photo réelle et tracés techniques",
    visPaperTitle = "SIMULATION SUR PAPIER PHOTOGRAPHIQUE",
    vis3dTitle = "VOÛTE CÉLESTE ET CADRAGE 3D",
    visPhotoTitle = "SUPERPOSITION SUR PHOTO RÉELLE",
    visTrailsTitle = "DIAGRAMME TECHNIQUE DES TRACES SOLAIRES",
    visPaperCaption = { paper, isNeg, days ->
        "$paper · ${if (isNeg) "Négatif direct" else "Positif inversé"} · Exposition simulée de $days jours"
    },
    vis3dCaption = { az, tilt, fh, fv ->
        "Voûte 3D orientée Azimut $az°, Inclinaison ${if (tilt >= 0) "+$tilt" else "$tilt"}° · FOV $fh° × $fv°"
    },
    visPhotoCaption = { model, f35, az, tilt ->
        "${model ?: "Photo de référence"} · ${f35} mm éq. · Azimut $az°, Inclinaison ${if (tilt >= 0) "+$tilt" else "$tilt"}°"
    },
    visTrailsCaption = { pct, az, tilt ->
        "Traces analytiques · Dans le cadre : $pct% · Azimut $az°, Inclinaison ${if (tilt >= 0) "+$tilt" else "$tilt"}°"
    },
    pageNumberLabel = { page, total -> "Page $page / $total" }
)

private val PdfStringsDe = PdfStrings(
    headerTitle = "ESTENOPO SOLAR · DATENBLATT",
    headerSubtitlePrefix = "Lochkamera- & Solarigrafie-Planung",
    locationPrefix = "Standort",
    generatedPrefix = "Erstellt",
    sec1Title = "1. OPTIK & PAPIERPARAMETER",
    rowGeometry = "Geometrie",
    rowRealFocal = "Echte Brennweite",
    rowOptimalFocal = "Empf. Brennweite",
    rowPinhole = "Lochdurchmesser",
    rowRayleigh = "Rayleigh-Optimum",
    rowTool = "Empf. Werkzeug",
    rowOptimalCut = "Papierzuschnitt",
    rowCommercial = "Handelsformat",
    rowFov = "Bildwinkel (FOV)",
    rowEdgeLight = "Randausleuchtung",
    sec2Title = "2. ASTRONOMIE & BELICHTUNG",
    rowWindow = "Zeitfenster",
    rowDatesPrefix = "Daten",
    rowDuration = "Gesamtdauer",
    rowAzimuth = "Azimut",
    rowTilt = "Neigung",
    rowRecShort = "Empf",
    rowSummerAlt = "Höhe Sommersolst.",
    rowEquinoxAlt = "Höhe Äquinoktien",
    rowWinterAlt = "Höhe Wintersolst.",
    rowDaylightSun = "Tag Sonne (Rezip.)",
    rowDaylightOvercast = "Tag Bewölkt",
    lightHoursSuffix = "h Licht",
    sec3Title = "3. SIMULIERTE SONNENBAHNEN AUF PAPIER",
    plotPaperPrefix = "Papier",
    plotAzShort = "Az",
    plotTiltShort = "Neig",
    plotFovShort = "FOV",
    framingPrefix = "Geschätzter Ausschnitt",
    sec4Title = "4. SCHNITTANLEITUNG & 1:1-KONTROLLLINEAL",
    guideCutBullet = { paper, w, h, wc, hc ->
        "• Fotopapier ($paper) exakt auf $w mm × $h mm ($wc × $hc cm) zuschneiden."
    },
    guideMountCylBullet = { arc, diam ->
        "• Zylindrisch mit $arc° Bogen in $diam mm Durchmesser einlegen (Lochbereich frei lassen)."
    },
    guideMountBoxBullet = { focal, opt ->
        "• Flach an der Rückwand in $focal mm Abstand zum Loch montieren (Weitwinkel-Optimum: $opt mm)."
    },
    guideDrillBullet = { ray, needle ->
        "• Messing-/Alufolie auf $ray mm bohren ($needle), entgraten und innen mattschwarz färben."
    },
    ruler1Label = "1:1-Kontrolllineal (50 mm = 5 cm) · Mit 100 % drucken (nicht skalieren)",
    footerText = "Estenopo Solar · Astronomischer Rechner & Lochkamera-Simulator",
    page2Title = "1:1-SCHNITTSCHABLONE & NEIGUNGSKEIL",
    page2SubtitlePrefix = "Mit 100 % drucken (Nicht an Seite anpassen)",
    page2SecATitlePrefix = "A. FOTOPAPIER-SCHABLONE",
    scaleTrueLabel = { w, h -> "ECHTER MASSSTAB 1:1 ($w × $h mm)" },
    scaleReducedLabel = { pct, w, h -> "MASSSTAB $pct% ($w × $h mm größer als A4)" },
    page2CutNote = { ray -> "Entlang der gestrichelten Linie schneiden. Fadenkreuz markiert die Achse gegenüber dem Loch (Ø opt. $ray mm)." },
    towardSkyNote = "zum Himmel",
    page2SecBTitlePrefix = "B. FALTBARER 1:1-NEIGUNGSKEIL · WINKEL",
    page2WedgeNote = "Dreieck auf Karton oder Alu übertragen, ausschneiden und Dose/Box darauf abstützen für exakte Neigung.",
    tabLabel = "LASCHE",
    baseHeightLabel = { b, h -> "Basis: $b mm · Höhe: $h mm" },
    restCameraHere = "KAMERA HIER AUFLEGEN",
    ruler2Label = "Maßstabskontrolle 1:1 (100 mm = 10 cm)",
    pageVisTitle = "SIMULATIONS-VISUALISIERUNGEN",
    pageVisSubtitle = "Exportierte Ansichten: Papier, 3D-Kuppel, Echtfoto & technische Bahnen",
    visPaperTitle = "FOTOPAPIER-SIMULATION",
    vis3dTitle = "3D-HIMMELSKUPPEL & BILDAUSSCHNITT",
    visPhotoTitle = "ECHTFOTO-ÜBERLAGERUNG",
    visTrailsTitle = "TECHNISCHES SONNENBAHNEN-DIAGRAMM",
    visPaperCaption = { paper, isNeg, days ->
        "$paper · ${if (isNeg) "Direktes Negativ" else "Invertiertes Positiv"} · $days Tage Belichtung"
    },
    vis3dCaption = { az, tilt, fh, fv ->
        "3D-Kuppel auf Azimut $az°, Neigung ${if (tilt >= 0) "+$tilt" else "$tilt"}° · FOV $fh° × $fv°"
    },
    visPhotoCaption = { model, f35, az, tilt ->
        "${model ?: "Referenzfoto"} · ${f35} mm KB · Azimut $az°, Neigung ${if (tilt >= 0) "+$tilt" else "$tilt"}°"
    },
    visTrailsCaption = { pct, az, tilt ->
        "Analytische Bahnen · Im Papierrahmen: $pct% · Azimut $az°, Neigung ${if (tilt >= 0) "+$tilt" else "$tilt"}°"
    },
    pageNumberLabel = { page, total -> "Seite $page / $total" }
)

private val PdfStringsPt = PdfStrings(
    headerTitle = "ESTENOPO SOLAR · FICHA TÉCNICA",
    headerSubtitlePrefix = "Planeamento de Câmara Estenopeica e Solarigrafia",
    locationPrefix = "Localização",
    generatedPrefix = "Gerado",
    sec1Title = "1. PARÂMETROS ÓPTICOS E PAPEL",
    rowGeometry = "Geometria",
    rowRealFocal = "Distância focal real",
    rowOptimalFocal = "Focal ótima sugerida",
    rowPinhole = "Estenopo configurado",
    rowRayleigh = "Ótimo Rayleigh",
    rowTool = "Ferramenta sugerida",
    rowOptimalCut = "Papel ótimo (corte)",
    rowCommercial = "Formato comercial",
    rowFov = "Campo de visão (FOV)",
    rowEdgeLight = "Iluminação bordas",
    sec2Title = "2. ASTRONOMIA E EXPOSIÇÃO",
    rowWindow = "Janela escolhida",
    rowDatesPrefix = "Datas",
    rowDuration = "Duração total",
    rowAzimuth = "Azimute configurado",
    rowTilt = "Inclinação vertical",
    rowRecShort = "Rec",
    rowSummerAlt = "Alt. Solst. Verão",
    rowEquinoxAlt = "Alt. Equinócios",
    rowWinterAlt = "Alt. Solst. Inverno",
    rowDaylightSun = "Diurna Sol (Recip.)",
    rowDaylightOvercast = "Diurna Nublado",
    lightHoursSuffix = "h luz",
    sec3Title = "3. SIMULAÇÃO DE RASTOS SOLARES NO PAPEL",
    plotPaperPrefix = "Papel",
    plotAzShort = "Az",
    plotTiltShort = "Incl",
    plotFovShort = "FOV",
    framingPrefix = "Enquadramento estimado",
    sec4Title = "4. GUIA DE CORTE E RÉGUA DE VERIFICAÇÃO 1:1",
    guideCutBullet = { paper, w, h, wc, hc ->
        "• Cortar papel fotográfico ($paper) exatamente a $w mm × $h mm ($wc × $hc cm)."
    },
    guideMountCylBullet = { arc, diam ->
        "• Envolver em cilindro de $arc° dentro de diâmetro $diam mm (deixar espaço livre junto ao estenopo)."
    },
    guideMountBoxBullet = { focal, opt ->
        "• Montar plano no fundo da caixa a $focal mm do estenopo (ótimo grande-angular: $opt mm)."
    },
    guideDrillBullet = { ray, needle ->
        "• Perfurar lâmina de latão/alumínio a $ray mm ($needle), lixar rebarbas e escurecer interior."
    },
    ruler1Label = "Régua de verificação 1:1 (50 mm = 5 cm) · Imprimir a 100% sem escalar",
    footerText = "Estenopo Solar · Calculadora Astronómica e Simulador Estenopeico",
    page2Title = "MOLDE DE CORTE 1:1 E CUNHA DE INCLINAÇÃO",
    page2SubtitlePrefix = "Imprimir a 100% (Sem ajustar à página)",
    page2SecATitlePrefix = "A. MOLDE DE PAPEL FOTOGRÁFICO",
    scaleTrueLabel = { w, h -> "ESCALA REAL 1:1 ($w × $h mm)" },
    scaleReducedLabel = { pct, w, h -> "ESCALA $pct% (Tamanho real $w × $h mm excede A4)" },
    page2CutNote = { ray -> "Recorte pela linha tracejada. A cruz central marca o eixo oposto ao estenopo (Ø ótimo $ray mm)." },
    towardSkyNote = "para o céu",
    page2SecBTitlePrefix = "B. CUNHA DOBRÁVEL DE INCLINAÇÃO 1:1 · ÂNGULO",
    page2WedgeNote = "Transfira este triângulo para cartão rígido ou alumínio, recorte e apoie sob a lata/caixa para fixar a inclinação.",
    tabLabel = "ABA",
    baseHeightLabel = { b, h -> "Base: $b mm · Altura: $h mm" },
    restCameraHere = "APOIAR CÂMARA AQUI",
    ruler2Label = "Controlo de escala 1:1 (100 mm = 10 cm)",
    pageVisTitle = "VISUALIZAÇÕES DA SIMULAÇÃO",
    pageVisSubtitle = "Vistas exportadas de papel, abóbada 3D, foto real e rastos técnicos",
    visPaperTitle = "SIMULAÇÃO EM PAPEL FOTOGRÁFICO",
    vis3dTitle = "ABÓBADA CELESTE E ENQUADRAMENTO 3D",
    visPhotoTitle = "SOBREPOSIÇÃO EM FOTO REAL",
    visTrailsTitle = "DIAGRAMA TÉCNICO DE RASTOS SOLARES",
    visPaperCaption = { paper, isNeg, days ->
        "$paper · ${if (isNeg) "Negativo direto" else "Positivo invertido"} · Exposição de $days dias"
    },
    vis3dCaption = { az, tilt, fh, fv ->
        "Abóbada 3D em Azimute $az°, Inclinação ${if (tilt >= 0) "+$tilt" else "$tilt"}° · FOV $fh° × $fv°"
    },
    visPhotoCaption = { model, f35, az, tilt ->
        "${model ?: "Foto de referência"} · ${f35} mm eq. · Azimute $az°, Inclinação ${if (tilt >= 0) "+$tilt" else "$tilt"}°"
    },
    visTrailsCaption = { pct, az, tilt ->
        "Rastos analíticos · No enquadramento: $pct% · Azimute $az°, Inclinação ${if (tilt >= 0) "+$tilt" else "$tilt"}°"
    },
    pageNumberLabel = { page, total -> "Pág. $page / $total" }
)
