<div align="center">

# ☀️ Estenopo Solar

**Simulador solarigráfico, asistente de orientación en campo y calculadora óptica estenopeica para Android**

[![Generar APK](https://github.com/render1984/estenopo-solar-android-/actions/workflows/build-apk.yml/badge.svg)](https://github.com/render1984/estenopo-solar-android-/actions/workflows/build-apk.yml)
[![Descargar APK](https://img.shields.io/badge/APK-Descargar%20%C3%BAltimo%20build-F59E0B?style=flat&logo=android&logoColor=white)](https://github.com/render1984/estenopo-solar-android-/releases/tag/latest-apk)
![Kotlin](https://img.shields.io/badge/Kotlin-Compose%20M3-7F52FF?style=flat&logo=kotlin&logoColor=white)
![Android](https://img.shields.io/badge/Android-API%2024%2B-3DDC84?style=flat&logo=android&logoColor=white)
![Idiomas](https://img.shields.io/badge/Idiomas-ES%20%C2%B7%20EN%20%C2%B7%20FR%20%C2%B7%20DE%20%C2%B7%20PT-0EA5E9?style=flat)

📐 *Planifica la orientación exacta de tu lata o cámara estenopeica, dibuja las obstrucciones del horizonte directamente sobre una foto real, consulta la nubosidad histórica, rastrea tus cámaras instaladas en el mapa y aprovecha al 100 % tu papel fotográfico.*

</div>

---

## 📲 Descarga directa (APK)

> [!TIP]
> Cada actualización del repositorio compila automáticamente la última versión instalable sin necesidad de abrir Android Studio.
>
> 👉 **[Descargar `EstenopoSolar.apk` en Releases](https://github.com/render1984/estenopo-solar-android-/releases/tag/latest-apk)**

---

## ✨ Características principales

| Área | Funcionalidad |
| :--- | :--- |
| 🌞 **Simulador Solar 2D, 3D y Trazas** | Calcula trayectorias solares entre solsticios, equinoccios o fechas personalizadas (2020–2040) con **4 modos de vista** (*Papel*, *3D*, *Foto* y *Trazas*), refracción atmosférica, trazado del rayo solar 3D y **vistas inmersivas a pantalla completa**. |
| 🧭 **Asistente Visual de Brújula e Inclinación** | Orientación en vivo usando los sensores del dispositivo con arco de rumbo y nivel de inclinación comparados frente al objetivo óptimo, indicaciones direccionales y botón rápido para **fijar y parar**. |
| 📷 **Foto Real (EXIF) y Calibración de Horizonte** | Importa o toma una foto del emplazamiento; lee automáticamente los metadatos **EXIF** (focal equivalente 35 mm, dimensiones y GPS/rumbo), permite **alinear por arrastre** y **dibujar la silueta del horizonte** directamente sobre la foto (tanto en vista normal como a pantalla completa). |
| ☁️ **Nubosidad Histórica Real (ERA5)** | Consulta los últimos **5 años de datos meteorológicos reales** (Open-Meteo ERA5) para tu ubicación y rango de fechas, ajustando el nivel de nubosidad esperado en la simulación. |
| 🗺️ **Mapa Satélite, Buscador Mundial y Pines en Campo** | Vista satélite gratuita con **Esri World Imagery**, capa opcional con **Google Map Tiles API**, **buscador mundial de lugares** (ciudades, cumbres o direcciones), **GPS automático**, pines interactivos de tus **cámaras instaladas** con botón de **ruta / cómo llegar** y mapa a pantalla completa. |
| ✂️ **Óptica y Optimizador de Papel** | Calcula el diámetro óptimo de estenopo (**Rayleigh**), apertura `f/`, cobertura angular y aprovecha al máximo hojas fotográficas comerciales con cortes personalizables, diagrama de corte óptico y vista 2D de distribución sobre el pliego. |
| 📍 **Cámaras en Campo, Fotos del Spot y Ficha PDF** | Registra cámaras instaladas con **foto del lugar**, notas editables y **recordatorios de recogida persistentes tras reiniciar el dispositivo**. Exporta **fichas técnicas PDF A4** de 2 páginas con plantilla 1:1 y cuña plegable. |
| 💾 **Persistencia, Copia JSON y Multilenguaje** | Guarda automáticamente tu sesión activa al instante, permite **exportar e importar copias de seguridad locales en `.json`** (sesión, cámaras, despliegues y exposiciones) y está disponible en **Español, English, Français, Deutsch y Português** con diseño adaptable a **vertical y horizontal**. |

---

## 🛠️ Arquitectura y Tecnologías

- **Lenguaje e UI:** `Kotlin` · `Jetpack Compose` · `Material Design 3` · Diseño adaptativo (`NavigationBar` / `NavigationRail` y vistas a doble panel en horizontal) · Tipografía `Roboto`
- **Arquitectura:** `MVVM` con `StateFlow` y motores físicos/astronómicos puros (`SolarAstronomyEngine`, `PinholeOpticsEngine`)
- **Persistencia local:** `Room Database` (esquema v3 con perfiles, exposiciones y cámaras en campo) + `DataStore` (sesión activa, tema, idioma y clave opcional) + respaldo `JSON` vía `Storage Access Framework (SAF)`
- **Sensores y Alertas:** Sensor magnético/acelerómetro en vivo + `AlarmManager` con `BroadcastReceiver` (`BOOT_COMPLETED`) para reprogramar avisos tras reinicio
- **Red y Mapas:** `OkHttp` · `Open-Meteo Archive API` · `Esri World Imagery` · `Android Geocoder` + `OSM Nominatim` · `Google Map Tiles API` (opcional con clave del usuario)
- **Multimedia y Documentos:** `Android Photo Picker` (sin permisos amplios de almacenamiento) · `FileProvider` · Generador nativo de `PDF`
- **Automatización:** `GitHub Actions` (`build-apk.yml`) con compilación, pruebas unitarias y publicación automática de `EstenopoSolar.apk` en **Releases** y **Artifacts**

---

## 🔒 Privacidad y Claves API

- La aplicación **no incluye claves privadas ni datos personales** en el código fuente.
- Todas las funciones principales (simulador solar, asistente de brújula, foto EXIF, calibración de horizonte, búsqueda de lugares, climatología ERA5, mapa satélite y copias de seguridad JSON) funcionan **sin API key**.
- Si deseas activar la capa opcional de calles de Google Maps dentro de *Mapa y GPS*, la app te pedirá tu propia **Google Maps API Key** (con *Map Tiles API* habilitada) y la almacenará únicamente en tu dispositivo.

---

## ⚙️ Compilación manual

```bash
gradle :app:testDebugUnitTest --tests "com.example.ExampleUnitTest"
gradle :app:assembleDebug
```

El APK generado por Gradle se guarda en `app/build/outputs/apk/debug/` (y GitHub Actions lo publica directamente como `EstenopoSolar.apk`).
