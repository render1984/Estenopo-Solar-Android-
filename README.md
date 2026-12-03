<div align="center">

# ☀️ Estenopo Solar

**Simulador solarigráfico y calculadora astronómica de cámaras estenopeicas para Android**

[![Generar APK](https://github.com/render1984/estenopo-solar-android-/actions/workflows/build-apk.yml/badge.svg)](https://github.com/render1984/estenopo-solar-android-/actions/workflows/build-apk.yml)
[![Descargar APK](https://img.shields.io/badge/APK-Descargar%20%C3%BAltimo%20build-F59E0B?style=flat&logo=android&logoColor=white)](https://github.com/render1984/estenopo-solar-android-/releases/tag/latest-apk)
![Kotlin](https://img.shields.io/badge/Kotlin-Compose%20M3-7F52FF?style=flat&logo=kotlin&logoColor=white)
![Android](https://img.shields.io/badge/Android-API%2024%2B-3DDC84?style=flat&logo=android&logoColor=white)

📐 *Planifica la orientación exacta de tu lata o cámara estenopeica, visualiza los arcos solares sobre una foto real, estima la nubosidad histórica y aprovecha al 100 % tu papel fotográfico.*

</div>

---

## 📲 Descarga directa (APK)

> [!TIP]
> Cada actualización del repositorio compila automáticamente la última versión instalable sin necesidad de abrir Android Studio.
>
> 👉 **[Descargar `EstenopoSolar-debug.apk` en Releases](https://github.com/render1984/estenopo-solar-android-/releases/tag/latest-apk)**

---

## ✨ Características principales

| Área | Funcionalidad |
| :--- | :--- |
| 🌞 **Simulador Solar 2D y 3D** | Calcula las trayectorias solares entre solsticios, equinoccios o fechas personalizadas con **refracción atmosférica**, **obstrucción del horizonte** y trazado interactivo del rayo solar dentro del contenedor. |
| 📷 **Superposición sobre Foto Real (EXIF)** | Haz o importa una fotografía del emplazamiento; lee automáticamente los metadatos **EXIF** (focal equivalente 35 mm, dimensiones y GPS/rumbo) para proyectar las trazas solares y el encuadre exacto de tu estenopo sobre la escena. |
| ☁️ **Nubosidad Histórica Real (ERA5)** | Consulta los últimos **5 años de datos meteorológicos reales** (Open-Meteo ERA5) para tu ubicación y rango de fechas, ajustando el nivel de nubosidad esperado en la simulación. |
| 🛰️ **Mapa Satélite Gratuito + GPS** | Vista satélite gratuita con **Esri World Imagery** (sin clave ni registro), capa opcional de calles con **Google Map Tiles API** (introduciendo tu propia API Key en la app), cono de campo visual (FOV), **GPS automático** y cálculo de efemérides solares. |
| ✂️ **Óptica y Optimizador de Papel 13×18 cm** | Calcula el diámetro óptimo de estenopo (**Rayleigh**), apertura `f/`, cobertura angular y aprovecha tus hojas **13×18 cm (130×180 mm)** con cortes sin desperdicio (**2 fotos de 9×13 cm al 100 %**, **2 tiras panorámicas**, **9×14 cm** o máximo de lata). |
| 📚 **Catálogo, Campo y Ficha PDF A4** | Base de datos local con **Room**, registro de cámaras instaladas con **recordatorios de recogida** y exportación de **ficha técnica PDF de 2 páginas** (datos astronómicos + plantilla 1:1 y cuña plegable). |

---

## 🛠️ Arquitectura y Tecnologías

- **Lenguaje e UI:** `Kotlin` · `Jetpack Compose` · `Material Design 3` · Tipografía `Roboto`
- **Arquitectura:** `MVVM` con `StateFlow` y motores físicos/astronómicos puros (`SolarAstronomyEngine`, `PinholeOpticsEngine`)
- **Persistencia local:** `Room Database` (perfiles de cámara, exposiciones e instalaciones en campo) + `DataStore` (preferencias y tema)
- **Red y Servicios:** `OkHttp` · `Open-Meteo Archive API` · `Esri World Imagery` · `Google Map Tiles API` (opcional con clave del usuario)
- **Automatización:** `GitHub Actions` (`build-apk.yml`) con compilación y publicación automática en **Releases** y **Artifacts**

---

## 🔒 Privacidad y Claves API

- La aplicación **no incluye claves privadas ni datos personales** en el código fuente.
- Las funciones principales (simulador solar, foto EXIF, climatología ERA5 y mapa satélite) funcionan **sin API key**.
- Si deseas activar la capa **Mapa** de Google Maps dentro de la pantalla *Mapa y GPS*, la app te pedirá tu propia **Google Maps API Key** (con *Map Tiles API* habilitada) y la guardará únicamente en tu dispositivo.

---

## ⚙️ Compilación manual

```bash
gradle :app:testDebugUnitTest --tests "com.example.ExampleUnitTest"
gradle :app:assembleDebug
```

El APK generado se guarda en `app/build/outputs/apk/debug/app-debug.apk`.
