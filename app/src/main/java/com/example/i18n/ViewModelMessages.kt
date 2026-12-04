package com.example.i18n

object ViewModelMessages {

    fun mapsKeySaved(lang: AppLanguage): String = when (AppLanguage.resolve(lang)) {
        AppLanguage.EN -> "Google Maps API Key saved"
        AppLanguage.FR -> "Clé API Google Maps enregistrée"
        AppLanguage.DE -> "Google Maps API-Schlüssel gespeichert"
        AppLanguage.PT -> "Chave API Google Maps guardada"
        else -> "API Key de Google Maps guardada"
    }

    fun mapsKeyRemoved(lang: AppLanguage): String = when (AppLanguage.resolve(lang)) {
        AppLanguage.EN -> "Google Maps API Key removed"
        AppLanguage.FR -> "Clé API Google Maps supprimée"
        AppLanguage.DE -> "Google Maps API-Schlüssel entfernt"
        AppLanguage.PT -> "Chave API Google Maps eliminada"
        else -> "API Key de Google Maps eliminada"
    }

    fun cutApplied(lang: AppLanguage, label: String, wMm: Int, hMm: Int): String = when (AppLanguage.resolve(lang)) {
        AppLanguage.EN -> "Cut applied: $label (${wMm}×${hMm} mm)"
        AppLanguage.FR -> "Découpe appliquée : $label (${wMm}×${hMm} mm)"
        AppLanguage.DE -> "Zuschnitt angewendet: $label (${wMm}×${hMm} mm)"
        AppLanguage.PT -> "Corte aplicado: $label (${wMm}×${hMm} mm)"
        else -> "Corte aplicado: $label (${wMm}×${hMm} mm)"
    }

    fun era5Applied(lang: AppLanguage, pct: Int): String = when (AppLanguage.resolve(lang)) {
        AppLanguage.EN -> "ERA5 cloud cover applied: $pct% avg"
        AppLanguage.FR -> "Nébulosité ERA5 appliquée : $pct% moy."
        AppLanguage.DE -> "ERA5-Bewölkung aktiv: $pct% Ø"
        AppLanguage.PT -> "Nebulosidade ERA5 aplicada: $pct% média"
        else -> "Nubosidad ERA5 aplicada: $pct% media"
    }

    fun era5Downloaded(lang: AppLanguage, startY: Int, endY: Int, pct: Int): String = when (AppLanguage.resolve(lang)) {
        AppLanguage.EN -> "ERA5 climate ($startY–$endY): $pct% clouds"
        AppLanguage.FR -> "Climat ERA5 ($startY–$endY) : $pct% nuages"
        AppLanguage.DE -> "ERA5-Klima ($startY–$endY): $pct% Wolken"
        AppLanguage.PT -> "Clima ERA5 ($startY–$endY): $pct% nuvens"
        else -> "Climatología ERA5 ($startY–$endY): $pct% nubes"
    }

    fun climateError(lang: AppLanguage, rawError: String?): String {
        val r = AppLanguage.resolve(lang)
        val detail = rawError ?: when (r) {
            AppLanguage.EN -> "offline"; AppLanguage.FR -> "hors ligne"; AppLanguage.DE -> "offline"; AppLanguage.PT -> "sem ligação"; else -> "sin conexión"
        }
        return when (r) {
            AppLanguage.EN -> "Could not download weather data ($detail)"
            AppLanguage.FR -> "Impossible de télécharger la météo ($detail)"
            AppLanguage.DE -> "Wetterdaten konnten nicht geladen werden ($detail)"
            AppLanguage.PT -> "Não foi possível transferir dados meteorológicos ($detail)"
            else -> "No se pudieron descargar datos meteorológicos ($detail)"
        }
    }

    fun rayleighApplied(lang: AppLanguage, diamStr: String): String = when (AppLanguage.resolve(lang)) {
        AppLanguage.EN -> "Pinhole set to Rayleigh optimum ($diamStr mm)"
        AppLanguage.FR -> "Sténopé réglé sur l'optimum Rayleigh ($diamStr mm)"
        AppLanguage.DE -> "Loch auf Rayleigh-Optimum gesetzt ($diamStr mm)"
        AppLanguage.PT -> "Estenopo ajustado ao ótimo de Rayleigh ($diamStr mm)"
        else -> "Estenopo ajustado al óptimo de Rayleigh ($diamStr mm)"
    }

    fun optimalFocalApplied(lang: AppLanguage, focalMm: Int, rayleighStr: String): String = when (AppLanguage.resolve(lang)) {
        AppLanguage.EN -> "Optimal focal applied: $focalMm mm (pinhole $rayleighStr mm)"
        AppLanguage.FR -> "Focale optimale appliquée : $focalMm mm (sténopé $rayleighStr mm)"
        AppLanguage.DE -> "Optimale Brennweite aktiv: $focalMm mm (Loch $rayleighStr mm)"
        AppLanguage.PT -> "Focal ótima aplicada: $focalMm mm (estenopo $rayleighStr mm)"
        else -> "Focal óptima aplicada: $focalMm mm (estenopo $rayleighStr mm)"
    }

    fun autoOriented(lang: AppLanguage, isNorth: Boolean, tiltDeg: Int): String = when (AppLanguage.resolve(lang)) {
        AppLanguage.EN -> "Aimed ${if (isNorth) "South (180°)" else "North (0°)"}, tilt $tiltDeg°"
        AppLanguage.FR -> "Orientée ${if (isNorth) "Sud (180°)" else "Nord (0°)"}, inclinaison $tiltDeg°"
        AppLanguage.DE -> "Ausgerichtet nach ${if (isNorth) "Süd (180°)" else "Nord (0°)"}, Neigung $tiltDeg°"
        AppLanguage.PT -> "Orientada para ${if (isNorth) "Sul (180°)" else "Norte (0°)"}, inclinação $tiltDeg°"
        else -> "Orientada hacia ${if (isNorth) "Sur (180°)" else "Norte (0°)"}, inclinación $tiltDeg°"
    }

    fun gpsUpdated(lang: AppLanguage): String = when (AppLanguage.resolve(lang)) {
        AppLanguage.EN -> "GPS updated and camera aimed automatically"
        AppLanguage.FR -> "GPS mis à jour et chambre orientée automatiquement"
        AppLanguage.DE -> "GPS aktualisiert & Kamera automatisch ausgerichtet"
        AppLanguage.PT -> "GPS atualizado e câmara orientada automaticamente"
        else -> "GPS actualizado y cámara orientada automáticamente"
    }

    fun gpsUnavailable(lang: AppLanguage): String = when (AppLanguage.resolve(lang)) {
        AppLanguage.EN -> "No active GPS signal. Tap anywhere on the map or enter coordinates."
        AppLanguage.FR -> "Aucun signal GPS actif. Touchez la carte ou saisissez les coordonnées."
        AppLanguage.DE -> "Kein aktives GPS-Signal. Auf die Karte tippen oder Koordinaten eingeben."
        AppLanguage.PT -> "Sem sinal GPS ativo. Toque em qualquer ponto do mapa ou insira coordenadas."
        else -> "Sin señal GPS activa. Toca cualquier punto del mapa o introduce coordenadas."
    }

    fun gpsDenied(lang: AppLanguage): String = when (AppLanguage.resolve(lang)) {
        AppLanguage.EN -> "Location permission denied. Tap directly on the map."
        AppLanguage.FR -> "Permission de localisation refusée. Touchez directement la carte."
        AppLanguage.DE -> "Standortberechtigung verweigert. Direkt auf die Karte tippen."
        AppLanguage.PT -> "Permissão de localização recusada. Toque diretamente no mapa."
        else -> "Permiso de ubicación denegado. Toca directamente en el mapa."
    }

    fun presetApplied(lang: AppLanguage, title: String): String = when (AppLanguage.resolve(lang)) {
        AppLanguage.EN -> "Applied: $title"
        AppLanguage.FR -> "Appliqué : $title"
        AppLanguage.DE -> "Angewendet: $title"
        AppLanguage.PT -> "Aplicado: $title"
        else -> "Aplicado: $title"
    }

    fun customClimateNote(lang: AppLanguage): String = when (AppLanguage.resolve(lang)) {
        AppLanguage.EN -> "Custom configuration"
        AppLanguage.FR -> "Configuration personnalisée"
        AppLanguage.DE -> "Benutzerdefinierte Vorgabe"
        AppLanguage.PT -> "Configuração personalizada"
        else -> "Configuración personalizada"
    }

    fun customDefaultDesc(lang: AppLanguage): String = when (AppLanguage.resolve(lang)) {
        AppLanguage.EN -> "User-created exposure window."
        AppLanguage.FR -> "Fenêtre d'exposition créée par l'utilisateur."
        AppLanguage.DE -> "Benutzerdefiniertes Belichtungsfenster."
        AppLanguage.PT -> "Janela de exposição criada pelo utilizador."
        else -> "Ventana de exposición creada por el usuario."
    }

    fun exposureSaved(lang: AppLanguage): String = when (AppLanguage.resolve(lang)) {
        AppLanguage.EN -> "Exposure saved"
        AppLanguage.FR -> "Exposition enregistrée"
        AppLanguage.DE -> "Belichtung gespeichert"
        AppLanguage.PT -> "Exposição guardada"
        else -> "Exposición guardada"
    }

    fun recordDeleted(lang: AppLanguage): String = when (AppLanguage.resolve(lang)) {
        AppLanguage.EN -> "Entry deleted"
        AppLanguage.FR -> "Entrée supprimée"
        AppLanguage.DE -> "Eintrag gelöscht"
        AppLanguage.PT -> "Registo eliminado"
        else -> "Registro eliminado"
    }

    fun profileSaved(lang: AppLanguage): String = when (AppLanguage.resolve(lang)) {
        AppLanguage.EN -> "Camera profile saved"
        AppLanguage.FR -> "Profil de chambre enregistré"
        AppLanguage.DE -> "Kameraprofil gespeichert"
        AppLanguage.PT -> "Perfil de câmara guardado"
        else -> "Perfil de cámara guardado"
    }

    fun profileLoaded(lang: AppLanguage, name: String): String = when (AppLanguage.resolve(lang)) {
        AppLanguage.EN -> "Profile loaded: $name"
        AppLanguage.FR -> "Profil chargé : $name"
        AppLanguage.DE -> "Profil geladen: $name"
        AppLanguage.PT -> "Perfil carregado: $name"
        else -> "Perfil cargado: $name"
    }

    fun profileDeleted(lang: AppLanguage): String = when (AppLanguage.resolve(lang)) {
        AppLanguage.EN -> "Profile deleted"
        AppLanguage.FR -> "Profil supprimé"
        AppLanguage.DE -> "Profil gelöscht"
        AppLanguage.PT -> "Perfil eliminado"
        else -> "Perfil eliminado"
    }

    fun deploymentRegistered(lang: AppLanguage, withReminder: Boolean, days: Int): String = when (AppLanguage.resolve(lang)) {
        AppLanguage.EN -> if (withReminder) "Deployment logged with reminder in $days days" else "Field deployment logged"
        AppLanguage.FR -> if (withReminder) "Pose enregistrée avec rappel dans $days jours" else "Pose sur site enregistrée"
        AppLanguage.DE -> if (withReminder) "Einsatz mit Erinnerung in $days Tagen erfasst" else "Feldkamera erfasst"
        AppLanguage.PT -> if (withReminder) "Colocação registada com aviso em $days dias" else "Colocação registada no campo"
        else -> if (withReminder) "Instalación registrada con aviso en $days días" else "Instalación registrada en campo"
    }

    fun deploymentLoaded(lang: AppLanguage, name: String): String = when (AppLanguage.resolve(lang)) {
        AppLanguage.EN -> "Loaded: $name"
        AppLanguage.FR -> "Chargée : $name"
        AppLanguage.DE -> "Geladen: $name"
        AppLanguage.PT -> "Carregada: $name"
        else -> "Cargada: $name"
    }

    fun deploymentCollectedChanged(lang: AppLanguage, collected: Boolean): String = when (AppLanguage.resolve(lang)) {
        AppLanguage.EN -> if (collected) "Camera marked as collected" else "Camera reactivated in field"
        AppLanguage.FR -> if (collected) "Chambre marquée comme récupérée" else "Chambre réactivée sur site"
        AppLanguage.DE -> if (collected) "Kamera als eingeholt markiert" else "Kamera im Feld reaktiviert"
        AppLanguage.PT -> if (collected) "Câmara marcada como recolhida" else "Câmara reativada no campo"
        else -> if (collected) "Cámara marcada como recogida" else "Cámara reactivada en campo"
    }

    fun deploymentDeleted(lang: AppLanguage): String = when (AppLanguage.resolve(lang)) {
        AppLanguage.EN -> "Field record deleted"
        AppLanguage.FR -> "Enregistrement supprimé"
        AppLanguage.DE -> "Feldeintrag gelöscht"
        AppLanguage.PT -> "Registo no campo eliminado"
        else -> "Registro en campo eliminado"
    }

    fun pdfSavedResult(lang: AppLanguage, ok: Boolean): String = when (AppLanguage.resolve(lang)) {
        AppLanguage.EN -> if (ok) "PDF technical sheet saved" else "Could not save PDF"
        AppLanguage.FR -> if (ok) "Fiche technique PDF enregistrée" else "Impossible d'enregistrer le PDF"
        AppLanguage.DE -> if (ok) "PDF-Datenblatt gespeichert" else "PDF konnte nicht gespeichert werden"
        AppLanguage.PT -> if (ok) "Ficha técnica PDF guardada" else "Não foi possível guardar o PDF"
        else -> if (ok) "Ficha técnica PDF guardada" else "No se pudo guardar el PDF"
    }

    fun pdfGenerateError(lang: AppLanguage): String = when (AppLanguage.resolve(lang)) {
        AppLanguage.EN -> "Could not generate PDF"
        AppLanguage.FR -> "Impossible de générer le PDF"
        AppLanguage.DE -> "PDF konnte nicht erstellt werden"
        AppLanguage.PT -> "Não foi possível gerar o PDF"
        else -> "No se pudo generar el PDF"
    }

    fun imageSavedToGallery(lang: AppLanguage): String = when (AppLanguage.resolve(lang)) {
        AppLanguage.EN -> "Image saved to gallery (Pictures/EstenopoSolar)"
        AppLanguage.FR -> "Image enregistrée dans la galerie (Pictures/EstenopoSolar)"
        AppLanguage.DE -> "Bild in der Galerie gespeichert (Pictures/EstenopoSolar)"
        AppLanguage.PT -> "Imagem guardada na galeria (Pictures/EstenopoSolar)"
        else -> "Imagen guardada en la galería (Pictures/EstenopoSolar)"
    }

    fun imageSaveError(lang: AppLanguage): String = when (AppLanguage.resolve(lang)) {
        AppLanguage.EN -> "Could not save image"
        AppLanguage.FR -> "Impossible d'enregistrer l'image"
        AppLanguage.DE -> "Bild konnte nicht gespeichert werden"
        AppLanguage.PT -> "Não foi possível guardar a imagem"
        else -> "No se pudo guardar la imagen"
    }

    fun photoRequiredForDownload(lang: AppLanguage): String = when (AppLanguage.resolve(lang)) {
        AppLanguage.EN -> "Select or take a photo first to download the overlay"
        AppLanguage.FR -> "Sélectionnez ou prenez une photo avant de télécharger"
        AppLanguage.DE -> "Wählen oder nehmen Sie zuerst ein Foto auf"
        AppLanguage.PT -> "Selecione ou tire uma foto primeiro"
        else -> "Elige o haz una foto primero para descargar"
    }

    fun photoLoadedTag(lang: AppLanguage): String = when (AppLanguage.resolve(lang)) {
        AppLanguage.EN -> "Photo loaded"
        AppLanguage.FR -> "Photo chargée"
        AppLanguage.DE -> "Foto geladen"
        AppLanguage.PT -> "Foto carregada"
        else -> "Foto cargada"
    }

    fun photoGpsApplied(lang: AppLanguage): String = when (AppLanguage.resolve(lang)) {
        AppLanguage.EN -> "GPS coordinates applied from photo EXIF"
        AppLanguage.FR -> "Coordonnées GPS appliquées depuis l'EXIF"
        AppLanguage.DE -> "GPS-Koordinaten aus Foto-EXIF übernommen"
        AppLanguage.PT -> "Coordenadas GPS aplicadas do EXIF da foto"
        else -> "Coordenadas GPS aplicadas desde el EXIF de la foto"
    }

    fun photoOrientationSynced(lang: AppLanguage, az: Int, tilt: Int): String = when (AppLanguage.resolve(lang)) {
        AppLanguage.EN -> "Simulator orientation synced with photo ($az°, $tilt°)"
        AppLanguage.FR -> "Orientation synchronisée avec la photo ($az°, $tilt°)"
        AppLanguage.DE -> "Ausrichtung mit Foto synchronisiert ($az°, $tilt°)"
        AppLanguage.PT -> "Orientação sincronizada com a foto ($az°, $tilt°)"
        else -> "Orientación del simulador sincronizada con la foto ($az°, $tilt°)"
    }

    fun deploymentUpdated(lang: AppLanguage): String = when (AppLanguage.resolve(lang)) {
        AppLanguage.EN -> "Field record updated"
        AppLanguage.FR -> "Enregistrement mis à jour"
        AppLanguage.DE -> "Feldeintrag aktualisiert"
        AppLanguage.PT -> "Registo atualizado"
        else -> "Registro en campo actualizado"
    }

    fun horizonCalibratedFromPhoto(lang: AppLanguage): String = when (AppLanguage.resolve(lang)) {
        AppLanguage.EN -> "Horizon calibrated from photo skyline"
        AppLanguage.FR -> "Horizon calibré depuis la photo"
        AppLanguage.DE -> "Horizont anhand des Fotos kalibriert"
        AppLanguage.PT -> "Horizonte calibrado a partir da foto"
        else -> "Horizonte calibrado sobre la foto"
    }

    fun backupExported(lang: AppLanguage, count: Int): String = when (AppLanguage.resolve(lang)) {
        AppLanguage.EN -> "Backup exported ($count items)"
        AppLanguage.FR -> "Sauvegarde exportée ($count éléments)"
        AppLanguage.DE -> "Backup exportiert ($count Einträge)"
        AppLanguage.PT -> "Cópia exportada ($count itens)"
        else -> "Copia de seguridad exportada ($count elementos)"
    }

    fun backupImported(lang: AppLanguage, addedCount: Int): String = when (AppLanguage.resolve(lang)) {
        AppLanguage.EN -> "Backup restored ($addedCount new items)"
        AppLanguage.FR -> "Sauvegarde restaurée ($addedCount ajouts)"
        AppLanguage.DE -> "Backup wiederhergestellt ($addedCount neu)"
        AppLanguage.PT -> "Cópia restaurada ($addedCount novos itens)"
        else -> "Copia restaurada ($addedCount elementos nuevos)"
    }

    fun backupInvalid(lang: AppLanguage): String = when (AppLanguage.resolve(lang)) {
        AppLanguage.EN -> "Invalid or unreadable backup file"
        AppLanguage.FR -> "Fichier de sauvegarde invalide ou illisible"
        AppLanguage.DE -> "Ungültige oder unlesbare Backup-Datei"
        AppLanguage.PT -> "Ficheiro de cópia inválido ou ilegível"
        else -> "Archivo de copia inválido o ilegible"
    }

    fun placeSearchError(lang: AppLanguage): String = when (AppLanguage.resolve(lang)) {
        AppLanguage.EN -> "Place search failed. Check connection or enter coordinates."
        AppLanguage.FR -> "Échec de la recherche. Vérifiez la connexion."
        AppLanguage.DE -> "Ortssuche fehlgeschlagen. Verbindung prüfen."
        AppLanguage.PT -> "Falha na pesquisa. Verifique a ligação."
        else -> "No se pudo buscar el lugar. Revisa tu conexión."
    }
}
