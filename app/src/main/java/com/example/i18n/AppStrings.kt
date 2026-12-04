package com.example.i18n

import androidx.compose.runtime.staticCompositionLocalOf

interface AppStrings {
    // App & Navigation
    val appBrandName: String
    val navSimulator: String
    val navCamera: String
    val navMap: String
    val navExposures: String
    val topTitleCamera: String
    val topTitleMap: String
    val topTitleExposures: String
    val cdExportPdf: String
    val cdToggleTheme: String
    val cdLanguageSelector: String

    // Language dialog
    val langDialogTitle: String
    val langDialogSubtitle: String
    val langSystemTitle: String
    val langSystemCurrentPrefix: String
    val langClose: String

    // PDF sheet
    val pdfSheetTitle: String
    val pdfSheetSubtitle: String
    val pdfLabelPaper: String
    val pdfLabelGps: String
    val pdfLabelWindow: String
    val daysUnit: String
    val dayShortSuffix: String
    val pdfSaveDeviceBtn: String
    val pdfShareBtn: String
    val pdfShareSubjectPrefix: String
    val pdfShareChooserTitle: String
    val pdfVisualizationsTitle: String
    val pdfOptPaperLabel: String
    val pdfOpt3dLabel: String
    val pdfOptPhotoLabel: String
    val pdfOptTrailsLabel: String
    val pdfOptPhotoMissing: String
    val pdfOptNegSuffix: String
    val pdfOptPosSuffix: String

    // Viewer display modes & 3D
    val modePaper: String
    val mode3d: String
    val modePhoto: String
    val modeTrails: String
    val view3dOrbit: String
    val view3dPerspective: String
    val view3dZenith: String
    val paperNegative: String
    val paperPositive: String
    val paperViewPositive: String
    val paperViewNegative: String
    val paperNegativeDirect: String
    val paperPositiveScanned: String
    val strip3dPrefix: String
    val azShort: String
    val tiltShort: String
    val stripPhotoDefault: String
    val mmEqShort: String
    val stripPaperPrefix: String
    val cdExpandViewer: String
    val cdCloseExpandedViewer: String
    val cdDownloadImage: String
    val cloudsLabel: String
    val clearSkyLabel: String
    val legendSummer: String
    val legendEquinox: String
    val legendWinter: String
    val legendSun: String
    val legendPinholeFrame: String
    val legendHorizon: String
    val legendPaperDome: String
    val legendFovAngle: String
    val legendSolarTrails: String
    val sim3dHint: String
    val tapToExpand: String
    val expanded3dSubtitle: String
    val expandedZoomLabel: String
    val expandedZoomHint: String
    val resetBtn: String
    val sunRayOn: String
    val sunRay3d: String
    val cdSimSunRay: String
    val cdAutoRotate3d: String
    val rotatingLabel: String
    val rotateLabel: String
    val cdPlaySunRay: String
    val sunBelowHorizon: String
    val sunHitOk: String
    val sunOutsidePaper: String
    val shortSummer: String
    val shortEquinox: String
    val shortWinter: String
    val compassDirections: List<String> // 4 cardinals: N, E, S, W/O
    val compassEight: List<String>      // 8 sectors: N, NE, E, SE, S, SW/SO, W/O, NW/NO

    // Photo overlay
    val photoEmptyTitle: String
    val photoEmptyDesc: String
    val photoTakeBtn: String
    val photoGalleryBtn: String
    val photoCdOverlay: String
    val photoDragAlignHint: String
    val photoExifTitle: String
    val photoNoMakeModel: String
    val photoRealFocal: String
    val photoEq35: String
    val photoManualTag: String
    val photoEstTag: String
    val photoExifTag: String
    val photoUseGpsBtn: String
    val photoAzimuthLabel: String
    val photoTiltLabel: String
    val photoFocal35Label: String
    val photoOpacityLabel: String
    val photoApplyToCamBtn: String
    val photoNewBtn: String
    val photoCdClear: String

    // Simulator screen
    val readoutAperture: String
    val readoutPinhole: String
    val readoutPaper: String
    val readoutFocal: String
    val orientationTitle: String
    val sensorActiveChip: String
    val liveCompassChip: String
    val autoBtn: String
    val azimuthLabel: String
    val tiltSliderLabel: String
    val liveCompassHint: String
    val atmosphereTitle: String
    val refractionCheck: String
    val cloudyCheck: String
    val climateBtnLoading: String
    val climateBtnActive: String
    val climateBtnEstimate: String
    val cloudHeaderHistorical: String
    val cloudHeaderManual: String
    val cloudDescHistorical: String
    val cloudDescManual: String
    val climateReactivateBtn: String
    val climateCloudsReadout: String
    val climateSunDayReadout: String
    val climateRadReadout: String
    val climateClearDaysReadout: String
    val horizonTitle: String
    val horizonClearStatus: String
    val horizonActivePrefix: String
    val cdExpandHorizon: String
    val horizonPresetClear: String
    val horizonPresetLow: String
    val horizonPresetUrban: String
    val horizonPresetMountain: String
    val capturePeriodTitle: String
    val simPeriodEditBtn: String
    val alignTargetLabel: String
    val alignTurnRight: String
    val alignTurnLeft: String
    val alignTiltUp: String
    val alignTiltDown: String
    val alignOptimalReady: String
    val alignLockStopBtn: String
    val photoModeAlign: String
    val photoModeHorizon: String
    val photoModeZoom: String
    val photoHorizonPaintHint: String
    val horizonCalibratePhotoBtn: String
    val ctaRegisterField: String
    val ctaExportPdf: String

    // Camera setup screen
    val camTabDesign: String
    val camTabFieldPrefix: String
    val camContainerTitle: String
    val camSaveProfileBtn: String
    val camOpticCutPrefix: String
    val camMeasuresTitle: String
    val camGeomCylinderBtn: String
    val camGeomBoxBtn: String
    val camSliderCanDiam: String
    val camSliderCanHeight: String
    val camSliderPaperArc: String
    val camPaperHeightMaxPrefix: String
    val camMaxBtn: String
    val camSliderBoxDepth: String
    val camSliderBoxWidth: String
    val camSliderBoxHeight: String
    val camSliderBoxTargetFov: String
    val camApplyOptimalFocalPrefix: String
    val camSliderPinholeDiam: String
    val camRayleighOptimalPrefix: String
    val camApplyOptimalChip: String
    val camPaperSectionTitle: String
    val camIsoEqPrefix: String
    val camBlueprintTitle: String
    val camSpecActiveCut: String
    val camSpecCommercialFormat: String
    val camSpecOptimalFocal: String
    val camSpecLightCircleFov: String
    val camSpecLightFalloffFlat: String
    val camSpecLightFalloffCyl: String
    val camSpecEdgesSuffix: String
    val camSpecPinholeBlur: String
    val camSpecBlurSuffix: String
    val camCutPresetsTitlePrefix: String
    val camMySheetPrefix: String
    val camPhotosWord: String
    val camUsageWord: String
    val camCutsWord: String
    val camOptimizeZeroWasteBtn: String
    val camSavedProfilesTitle: String
    val camCdDeleteProfile: String
    val camSaveDialogTitle: String
    val camSaveDialogLabel: String
    val btnSave: String
    val btnCancel: String
    val fieldRegisterBtn: String
    val fieldEmptyTitle: String
    val fieldEmptyDesc: String
    val fieldStatusCollected: String
    val fieldStatusReady: String
    val fieldStatusTomorrow: String
    val fieldStatusDaysLeft: (Int) -> String
    val fieldInstalledPrefix: String
    val fieldPickupPrefix: String
    val cdReminderActive: String
    val fieldBtnLoad: String
    val fieldBtnReactivate: String
    val fieldBtnCollected: String
    val fieldBtnEditNotes: String
    val fieldBtnViewMap: String
    val fieldBtnRoute: String
    val fieldEditDialogTitle: String
    val cdDeleteFieldCam: String

    // Backup & Restore
    val backupCardTitle: String
    val backupCardDesc: String
    val backupExportBtn: String
    val backupImportBtn: String

    // Register field deployment dialog
    val deployTitle: String
    val deployLocationPrefix: String
    val deploySpotLabel: String
    val deploySpotPlaceholder: String
    val deployDurationHeader: String
    val deployDaysLabel: String
    val deployNotesLabel: String
    val deployNotesPlaceholder: String
    val deploySpotPhotoLabel: String
    val deploySpotPhotoTake: String
    val deploySpotPhotoGallery: String
    val deploySpotPhotoRemove: String
    val deployReminderCheck: String
    val deployNotifDenied: String
    val deployConfirmBtn: String

    // Map & GPS
    val mapSearchPlaceholder: String
    val mapSearchBtn: String
    val mapSearchNoResults: String
    val mapFieldCamActive: String
    val mapFieldCamCollected: String
    val mapNavigateExternal: String
    val mapOpenInFieldTab: String
    val mapLayerSatellite: String
    val mapLayerGoogleSatellite: String
    val mapLayerStreet: String
    val mapMissingKeyBanner: String
    val mapApiKeyBtn: String
    val mapCdZoomIn: String
    val mapCdZoomOut: String
    val mapCdRecenter: String
    val mapCdApiKey: String
    val mapBottomHint: String
    val mapBtnLocating: String
    val mapBtnAutoGps: String
    val mapBtnAutoOrient: String
    val mapApiKeyCardTitle: String
    val mapBtnInsertApi: String
    val mapBtnChangeApi: String
    val mapManualCoordsTitle: String
    val mapLatLabel: String
    val mapLonLabel: String
    val mapBtnApplyCoords: String
    val mapEphemTitle: String
    val mapEphemOptimalOrient: String
    val mapEphemSummerSolstice: String
    val mapEphemEquinoxes: String
    val mapEphemWinterSolstice: String
    val mapEphemRiseSetSummer: String
    val mapEphemRiseSetWinter: String
    val mapKeyDialogTitle: String
    val mapKeyDialogDesc: String
    val mapKeyDialogLabel: String
    val mapKeyDialogPlaceholder: String
    val mapKeyDialogClearField: String
    val mapKeyDialogHide: String
    val mapKeyDialogShow: String
    val mapKeyDialogDeleteSaved: String
    val mapKeyDialogValidationError: String
    val mapKeyDialogSaveBtn: String

    // Exposure Database screen
    val expWindowTitle: String
    val expSeasonalLabel: String
    val expStartLabel: String
    val expEndLabel: String
    val expDaylightHeaderPrefix: String
    val expSlotSun: String
    val expSlotOvercast: String
    val expSlotGolden: String
    val expDatabaseTitle: String
    val expAddBtn: String
    val expSearchPlaceholder: String
    val expCatAll: String
    val expCatSolstices: String
    val expCatSolargraphy: String
    val expCatDaylight: String
    val expBtnSimulate: String
    val expCdDelete: String
    val expAddDialogTitle: String
    val expAddNameLabel: String
    val expAddFStopLabel: String
    val expAddPaperLabel: String
    val expAddNotesLabel: String

    // Months
    val monthNamesShort: List<String>

    // Notifications
    val notifChannelName: String
    val notifChannelDesc: String
    val notifDefaultCamera: String
    val notifDefaultLocation: String
    val notifTitle: (String) -> String
    val notifShortText: (String) -> String
    val notifBigText: (String, String) -> String
}

val LocalAppLanguage = staticCompositionLocalOf { AppLanguage.ES }
val LocalAppStrings = staticCompositionLocalOf<AppStrings> { StringsEs }

fun stringsFor(language: AppLanguage): AppStrings = when (AppLanguage.resolve(language)) {
    AppLanguage.ES -> StringsEs
    AppLanguage.EN -> StringsEn
    AppLanguage.FR -> StringsFr
    AppLanguage.DE -> StringsDe
    AppLanguage.PT -> StringsPt
    AppLanguage.SYSTEM -> StringsEn
}
