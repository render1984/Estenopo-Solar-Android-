package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.domain.AstronomicalWindowType
import com.example.domain.SolarAstronomyEngine

@Database(
    entities = [ExposurePresetEntity::class, SavedCameraEntity::class, DeployedCameraEntity::class],
    version = 2,
    exportSchema = false
)
abstract class EstenopoDatabase : RoomDatabase() {
    abstract fun exposurePresetDao(): ExposurePresetDao
    abstract fun savedCameraDao(): SavedCameraDao
    abstract fun deployedCameraDao(): DeployedCameraDao

    companion object {
        @Volatile
        private var INSTANCE: EstenopoDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `deployed_cameras` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `geometryName` TEXT NOT NULL,
                        `diameterOrDepthMm` REAL NOT NULL,
                        `widthMm` REAL NOT NULL,
                        `heightMm` REAL NOT NULL,
                        `paperArcDegrees` REAL NOT NULL,
                        `pinholeDiameterMm` REAL NOT NULL,
                        `azimuthDeg` REAL NOT NULL,
                        `tiltDeg` REAL NOT NULL,
                        `paperTypeName` TEXT NOT NULL,
                        `latitude` REAL NOT NULL,
                        `longitude` REAL NOT NULL,
                        `locationLabel` TEXT NOT NULL,
                        `installedAtMillis` INTEGER NOT NULL,
                        `pickupAtMillis` INTEGER NOT NULL,
                        `reminderEnabled` INTEGER NOT NULL,
                        `isCollected` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): EstenopoDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    EstenopoDatabase::class.java,
                    "estenopo_solar_db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }

        fun defaultExposureSeeds(): List<ExposurePresetEntity> = listOf(
            ExposurePresetEntity(
                title = "Solsticio a Solsticio (Clásica 6 meses)",
                category = "Solsticios y Equinoccios",
                windowTypeName = AstronomicalWindowType.SOLSTICE_TO_SOLSTICE.name,
                startDayOfYear = SolarAstronomyEngine.DAY_JUNE_SOLSTICE,
                endDayOfYear = SolarAstronomyEngine.DAY_DEC_SOLSTICE,
                durationLabel = "182 días (21 Jun – 21 Dic)",
                idealFStopRange = "f/180 – f/280",
                recommendedPaper = "Ilford Multigrade V RC",
                climateNote = "Todo tipo de clima · Ideal lata 330/500 ml",
                description = "La solarigrafía definitiva: registra toda la banda vertical del recorrido anual del sol desde la altura máxima hasta la mínima sin repetir trazas."
            ),
            ExposurePresetEntity(
                title = "Equinoccio a Solsticio (Estacional 3 meses)",
                category = "Solsticios y Equinoccios",
                windowTypeName = AstronomicalWindowType.EQUINOX_TO_SOLSTICE.name,
                startDayOfYear = SolarAstronomyEngine.DAY_MARCH_EQUINOX,
                endDayOfYear = SolarAstronomyEngine.DAY_JUNE_SOLSTICE,
                durationLabel = "91 días (20 Mar – 21 Jun)",
                idealFStopRange = "f/150 – f/240",
                recommendedPaper = "Fomaspeed Variant III",
                climateNote = "Clima soleado o mixto",
                description = "Equilibrio sobresaliente entre densidad de arcos y nitidez de nubes. Evita la sobreexposición en latitudes de alta insolación."
            ),
            ExposurePresetEntity(
                title = "Solsticio de Verano (Arcos cenitales)",
                category = "Solsticios y Equinoccios",
                windowTypeName = AstronomicalWindowType.SUMMER_SOLSTICE.name,
                startDayOfYear = SolarAstronomyEngine.DAY_JUNE_SOLSTICE - 14,
                endDayOfYear = SolarAstronomyEngine.DAY_JUNE_SOLSTICE + 14,
                durationLabel = "29 días centrados en Solsticio",
                idealFStopRange = "f/160 – f/250",
                recommendedPaper = "Ilford Multigrade V RC",
                climateNote = "Alta insolación · Inclinar cámara +15° a +25°",
                description = "El sol alcanza su máxima altitud y se mueve lentamente en declinación, creando una banda superior luminosa muy densa y dramática."
            ),
            ExposurePresetEntity(
                title = "Solsticio de Invierno (Arcos rasantes)",
                category = "Solsticios y Equinoccios",
                windowTypeName = AstronomicalWindowType.WINTER_SOLSTICE.name,
                startDayOfYear = SolarAstronomyEngine.DAY_DEC_SOLSTICE - 15,
                endDayOfYear = (SolarAstronomyEngine.DAY_DEC_SOLSTICE + 15) % 365,
                durationLabel = "31 días centrados en Solsticio",
                idealFStopRange = "f/130 – f/200",
                recommendedPaper = "Kentmere VC Select RC",
                climateNote = "Baja insolación · Inclinación 0° a +10°",
                description = "Trazas solares bajas que rozan edificios y montañas. Admite estenopos ligeramente más abiertos para capturar el paisaje invernal."
            ),
            ExposurePresetEntity(
                title = "Equinoccio de Primavera (Máxima separación)",
                category = "Solsticios y Equinoccios",
                windowTypeName = AstronomicalWindowType.SPRING_EQUINOX.name,
                startDayOfYear = SolarAstronomyEngine.DAY_MARCH_EQUINOX - 14,
                endDayOfYear = SolarAstronomyEngine.DAY_MARCH_EQUINOX + 14,
                durationLabel = "29 días (6 Mar – 3 Abr)",
                idealFStopRange = "f/150 – f/220",
                recommendedPaper = "Fomaspeed Variant III",
                climateNote = "Cambio rápido de declinación (~0.4°/día)",
                description = "Alrededor del equinoccio el sol cambia de altura a máxima velocidad diaria, produciendo arcos nítidamente separados e individuales."
            ),
            ExposurePresetEntity(
                title = "Equinoccio de Otoño (Descenso dorado)",
                category = "Solsticios y Equinoccios",
                windowTypeName = AstronomicalWindowType.AUTUMN_EQUINOX.name,
                startDayOfYear = SolarAstronomyEngine.DAY_SEPT_EQUINOX - 14,
                endDayOfYear = SolarAstronomyEngine.DAY_SEPT_EQUINOX + 14,
                durationLabel = "29 días (8 Sep – 6 Oct)",
                idealFStopRange = "f/150 – f/220",
                recommendedPaper = "Ilford Multigrade V RC",
                climateNote = "Días despejados y tormentas fotogénicas",
                description = "Las interrupciones por nubes otoñales generan trazos discontinuos estilo código Morse sobre un paisaje bien equilibrado."
            ),
            ExposurePresetEntity(
                title = "Solarigrafía Express (Prueba de 7 días)",
                category = "Solarigrafía",
                windowTypeName = AstronomicalWindowType.EXPRESS_WEEK.name,
                startDayOfYear = SolarAstronomyEngine.DAY_MARCH_EQUINOX,
                endDayOfYear = SolarAstronomyEngine.DAY_MARCH_EQUINOX + 7,
                durationLabel = "7 días",
                idealFStopRange = "f/120 – f/180",
                recommendedPaper = "Kentmere VC Select RC",
                climateNote = "Ideal con 4+ días soleados",
                description = "Perfecta para validar estanqueidad a la luz, orientación de la lata y recorte del papel antes de comprometer una exposición de 6 meses."
            ),
            ExposurePresetEntity(
                title = "Solarigrafía Urbana de 1 Mes",
                category = "Solarigrafía",
                windowTypeName = AstronomicalWindowType.CUSTOM.name,
                startDayOfYear = 120,
                endDayOfYear = 150,
                durationLabel = "30 días",
                idealFStopRange = "f/160 – f/220",
                recommendedPaper = "Ilford Multigrade V RC",
                climateNote = "Bajo riesgo de vandalismo en ciudad",
                description = "Ventana equilibrada para entornos urbanos donde una lata no puede permanecer medio año. Combina arquitectura detallada con ~30 arcos."
            ),
            ExposurePresetEntity(
                title = "Solarigrafía Anual Completa (365 días)",
                category = "Solarigrafía",
                windowTypeName = AstronomicalWindowType.FULL_YEAR.name,
                startDayOfYear = 1,
                endDayOfYear = 365,
                durationLabel = "365 días (Año completo)",
                idealFStopRange = "f/260 – f/360",
                recommendedPaper = "Adox MCC / Baritado",
                climateNote = "Sellar contra humedad con cinta de aluminio",
                description = "Requiere estenopo muy fino (0.25–0.30 mm) y lata impermeable para evitar moho en la emulsión durante todo el ciclo solar."
            ),
            ExposurePresetEntity(
                title = "Papel Fomaspeed Pan N 312 (RC Mate) — Referencia",
                category = "Papel Fotográfico",
                windowTypeName = AstronomicalWindowType.SOLSTICE_TO_SOLSTICE.name,
                startDayOfYear = SolarAstronomyEngine.DAY_JUNE_SOLSTICE,
                endDayOfYear = SolarAstronomyEngine.DAY_DEC_SOLSTICE,
                durationLabel = "1 a 6 meses (sin revelado)",
                idealFStopRange = "f/170 – f/250",
                recommendedPaper = "Fomaspeed Pan N 312 (Papel RC)",
                climateNote = "ISO eq. ~5 · Acabado mate RC sin reflejos",
                description = "Papel fotográfico RC mate de contraste normal (N 312). Excelente estabilidad dimensional en lata, tonos azul-petróleo y cobre cálido al invertir."
            ),
            ExposurePresetEntity(
                title = "Papel Ilford Multigrade V RC — Referencia",
                category = "Papel Fotográfico",
                windowTypeName = AstronomicalWindowType.SOLSTICE_TO_SOLSTICE.name,
                startDayOfYear = SolarAstronomyEngine.DAY_JUNE_SOLSTICE,
                endDayOfYear = SolarAstronomyEngine.DAY_DEC_SOLSTICE,
                durationLabel = "2 a 6 meses (sin revelado)",
                idealFStopRange = "f/180 – f/260",
                recommendedPaper = "Ilford Multigrade V RC",
                climateNote = "ISO equivalente ~6 · Escanear e invertir",
                description = "Papel plastificado (RC) resistente a la humedad. Produce negativos directos visibles al abrir la lata; no fijar químicamente, escanear directamente."
            ),
            ExposurePresetEntity(
                title = "Papel Fomaspeed Variant III — Tonos Cálidos",
                category = "Papel Fotográfico",
                windowTypeName = AstronomicalWindowType.EQUINOX_TO_SOLSTICE.name,
                startDayOfYear = SolarAstronomyEngine.DAY_MARCH_EQUINOX,
                endDayOfYear = SolarAstronomyEngine.DAY_JUNE_SOLSTICE,
                durationLabel = "1 a 4 meses (sin revelado)",
                idealFStopRange = "f/160 – f/240",
                recommendedPaper = "Fomaspeed Variant III",
                climateNote = "ISO equivalente ~5 · Alta sensibilidad UV",
                description = "Muy apreciado por sus degradados cian, violeta y cobre tras la inversión digital. Excelente en latas de 330 ml y 500 ml."
            ),
            ExposurePresetEntity(
                title = "Estenopeica Diurna — Sol Directo (Sunny 16)",
                category = "Larga Exposición Diurna",
                windowTypeName = AstronomicalWindowType.EXPRESS_WEEK.name,
                startDayOfYear = SolarAstronomyEngine.DAY_MARCH_EQUINOX,
                endDayOfYear = SolarAstronomyEngine.DAY_MARCH_EQUINOX,
                durationLabel = "20 s – 4 min (según f-stop)",
                idealFStopRange = "f/150 – f/240",
                recommendedPaper = "Ilford Multigrade V RC (Revelado)",
                climateNote = "EV 15 · Aplicar corrección de reciprocidad",
                description = "Para fotografía estenopeica tradicional con revelado químico en cuarto oscuro. Usa el calculador diurno superior para tu f-stop exacto."
            ),
            ExposurePresetEntity(
                title = "Estenopeica Diurna — Nublado / Sombra",
                category = "Larga Exposición Diurna",
                windowTypeName = AstronomicalWindowType.EXPRESS_WEEK.name,
                startDayOfYear = SolarAstronomyEngine.DAY_MARCH_EQUINOX,
                endDayOfYear = SolarAstronomyEngine.DAY_MARCH_EQUINOX,
                durationLabel = "3 min – 35 min (según f-stop)",
                idealFStopRange = "f/130 – f/220",
                recommendedPaper = "Película B&N (ISO 100) o Papel RC",
                climateNote = "EV 12 (+3 pasos sobre Sunny 16)",
                description = "Luz difusa ideal para arquitectura y paisajes con agua sedosa. El fallo de reciprocidad alarga notablemente los tiempos en papel fotográfico."
            ),
            ExposurePresetEntity(
                title = "Hora Dorada / Crepúsculo Estenopeico",
                category = "Larga Exposición Diurna",
                windowTypeName = AstronomicalWindowType.EXPRESS_WEEK.name,
                startDayOfYear = SolarAstronomyEngine.DAY_SEPT_EQUINOX,
                endDayOfYear = SolarAstronomyEngine.DAY_SEPT_EQUINOX,
                durationLabel = "15 min – 2 h (con película)",
                idealFStopRange = "f/120 – f/200",
                recommendedPaper = "Película B&N (ISO 100)",
                climateNote = "EV 10 (+5 pasos) · Usar trípode firme",
                description = "Tiempos largos que borran peatones y tráfico urbano dejando estelas luminosas y cielos suaves."
            )
        )
    }
}
