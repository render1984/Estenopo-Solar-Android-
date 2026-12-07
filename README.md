<div align="center">

# ☀️ Estenopo Solar

**Simulador solarigráfico, asistente de orientación en campo y calculadora óptica estenopeica para Android**

![Kotlin](https://img.shields.io/badge/Kotlin-Compose%20M3-7F52FF?style=flat&logo=kotlin&logoColor=white)
![Android](https://img.shields.io/badge/Android-API%2024%2B-3DDC84?style=flat&logo=android&logoColor=white)
![Idiomas](https://img.shields.io/badge/Idiomas-ES%20%C2%B7%20EN%20%C2%B7%20FR%20%C2%B7%20DE%20%C2%B7%20PT-0EA5E9?style=flat)

📐 *Planifica la orientación exacta de tu lata o cámara estenopeica, dibuja las obstrucciones del horizonte directamente sobre una foto real, consulta la nubosidad histórica, rastrea tus cámaras instaladas en el mapa satélite, descarga tus gráficos en PNG y exporta fichas técnicas PDF configurables.*

</div>

---

## 📸 Capturas de la aplicación

<div align="center">
<table>
  <tr>
    <td align="center">
      <img src="docs/screenshots/simulador_3d.png" alt="Simulador Solar 3D y Orientación Automática" width="210"/><br/>
      <sub><b>Simulador 3D y Orientación</b></sub>
    </td>
    <td align="center">
      <img src="docs/screenshots/papel_solarigrafico.png" alt="Simulación sobre Papel Fotográfico" width="210"/><br/>
      <sub><b>Papel Solarigráfico</b></sub>
    </td>
    <td align="center">
      <img src="docs/screenshots/mapa_gps.png" alt="Mapa Satélite Dual y GPS" width="210"/><br/>
      <sub><b>Mapa Satélite y GPS</b></sub>
    </td>
  </tr>
</table>
<table>
  <tr>
    <td align="center">
      <img src="docs/screenshots/camara_optica.png" alt="Plano de Recorte, Óptica y Respaldo JSON" width="210"/><br/>
      <sub><b>Cámara, Óptica y Papel</b></sub>
    </td>
    <td align="center">
      <img src="docs/screenshots/exposiciones.png" alt="Ventana de Captura y Base de Exposiciones" width="210"/><br/>
      <sub><b>Ventana y Exposiciones</b></sub>
    </td>
  </tr>
</table>
</div>

---

## ✨ Características principales

| Área | Funcionalidad |
| :--- | :--- |
| 🌞 **Simulador Solar 2D, 3D, Foto y Descarga PNG** | Calcula trayectorias solares entre solsticios, equinoccios o fechas personalizadas (2020–2040) con **4 modos de vista** (*Papel* positivo/negativo, *3D* OpenGL, *Foto* y *Trazas*), refracción atmosférica, rayo solar 3D, **vistas inmersivas a pantalla completa** y **descarga directa de imágenes PNG** en la galería (`Pictures/EstenopoSolar`) desde cualquiera de las 4 visualizaciones (incluyendo captura en vivo de la bóveda 3D). |
| 🧭 **Encuadre Automático Óptimo y Brújula en Vivo** | El botón **Auto** calcula la inclinación óptima centrada para captar las trazas solares superiores e inferiores máximas del periodo elegido (descartando las obstrucciones del horizonte). Además, incluye brújula y nivel en tiempo real mediante los sensores del dispositivo con botón rápido para **fijar y parar**. |
| 📷 **Foto Real (EXIF) y Calibración de Horizonte** | Importa o toma una foto del emplazamiento; lee automáticamente los metadatos **EXIF** (focal equivalente 35 mm, dimensiones y GPS/rumbo), permite **alinear por arrastre**, **dibujar la silueta del horizonte** directamente sobre la foto (en vista normal o pantalla completa) y **descargar la foto resultante con las trazas superpuestas**. |
| ☁️ **Nubosidad Histórica Real (ERA5)** | Consulta los últimos **5 años de datos meteorológicos reales** (Open-Meteo ERA5) para tu ubicación y rango de fechas, ajustando el nivel de nubosidad esperado en la simulación. |
| 🗺️ **Doble Vista Satélite, Buscador y Zoom Gestual** | Vista **satélite gratuita por defecto** (*Esri World Imagery*), cambio directo a **Google Maps Satélite** y **Google Maps Callejero** opcionales (con tu API key), **zoom fluido con los dedos** (*pinch-to-zoom*), **buscador mundial de lugares**, **GPS automático** y pines interactivos de tus **cámaras instaladas** con botón de **ruta / cómo llegar**. |
| ✂️ **Óptica y Optimizador de Papel** | Calcula el diámetro óptimo de estenopo (**Rayleigh**), apertura `f/`, cobertura angular y aprovecha al máximo hojas fotográficas comerciales con cortes personalizables, diagrama de corte óptico y vista 2D de distribución sobre el pliego. |
| 📍 **Cámaras en Campo y Ficha PDF Configurable** | Registra cámaras instaladas con **foto del lugar**, notas editables y **recordatorios de recogida persistentes tras reiniciar el dispositivo**. Exporta **fichas técnicas PDF A4 con maquetación dinámica multilenguaje** (sin cortes ni solapamientos), donde puedes **elegir qué visualizaciones incluir** (*Papel*, *Bóveda 3D*, *Foto real* y *Trazas técnicas*) junto a la **plantilla 1:1 y cuña plegable**. |
| 💾 **Persistencia, Copia JSON y Multilenguaje** | Guarda automáticamente tu sesión activa al instante, permite **exportar e importar copias de seguridad locales en `.json`** (sesión, cámaras, despliegues y exposiciones) y está disponible en **Español, English, Français, Deutsch y Português** con diseño adaptable a **vertical y horizontal**. |

---

## 🛠️ Arquitectura y Tecnologías

- **Lenguaje e UI:** `Kotlin` · `Jetpack Compose` · `Material Design 3` · Diseño adaptativo (`NavigationBar` / `NavigationRail` y vistas a doble panel en horizontal) · Tipografía `Roboto`
- **Gráficos y Captura:** `OpenGL ES 2.0` (`GLSurfaceView` con captura de *framebuffer* `glReadPixels`) · Renderizado *off-screen* `Canvas`/`Bitmap` · Guardado en galería sin permisos vía `MediaStore` (API 29+) y `SAF` (API 24–28)
- **Arquitectura:** `MVVM` con `StateFlow` y motores físicos/astronómicos puros (`SolarAstronomyEngine`, `PinholeOpticsEngine`)
- **Persistencia local:** `Room Database` (esquema v3 con perfiles, exposiciones y cámaras en campo) + `DataStore` (sesión activa, tema, idioma y clave opcional) + respaldo `JSON` vía `Storage Access Framework (SAF)`
- **Sensores y Alertas:** Sensor magnético/acelerómetro en vivo + `AlarmManager` con `BroadcastReceiver` (`BOOT_COMPLETED`) para reprogramar avisos tras reinicio
- **Red y Mapas:** `OkHttp` · `Open-Meteo Archive API` · `Esri World Imagery` · `Android Geocoder` + `OSM Nominatim` · `Google Map Tiles API` (satélite y callejero opcional con clave del usuario)
- **Multimedia y Documentos:** `Android Photo Picker` (sin permisos amplios de almacenamiento) · `FileProvider` · Generador nativo de `PDF` (`PdfDocument` + `StaticLayout`)

---

## 🔒 Privacidad y Claves API

- La aplicación **no incluye claves privadas ni datos personales** en el código fuente.
- Todas las funciones principales (simulador solar, descarga de imágenes, asistente de brújula, foto EXIF, calibración de horizonte, búsqueda de lugares, climatología ERA5, mapa satélite gratuito, PDF y copias JSON) funcionan **sin API key**.
- Si deseas activar las capas opcionales **Google Satélite** y **Calles** dentro de *Mapa y GPS*, la app te pedirá tu propia **Google Maps API Key** (con *Map Tiles API* habilitada) y la almacenará únicamente en tu dispositivo.

---

## ⚙️ Pruebas y desarrollo

Abre el proyecto en **Android Studio** para sincronizar dependencias o ejecuta la suite de pruebas unitarias desde la terminal:

```bash
gradle :app:testDebugUnitTest --tests "com.example.ExampleUnitTest"
```
