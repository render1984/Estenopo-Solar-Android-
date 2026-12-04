package com.example.service

import com.example.i18n.AppLanguage
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

data class GoogleMapSession(
    val apiKey: String,
    val sessionToken: String,
    val expiresAtMillis: Long,
    val languageTag: String = "es-ES",
    val mapType: String = "roadmap"
)

sealed class GoogleSessionResult {
    data class Success(val session: GoogleMapSession) : GoogleSessionResult()
    data class Error(val message: String, val httpCode: Int? = null) : GoogleSessionResult()
}

object GoogleMapTilesHelper {

    private val sessionMutex = Mutex()
    private val cachedSessions = mutableMapOf<String, GoogleMapSession>()
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val sessionFieldRegex = Regex(""""session"\s*:\s*"([^"]+)"""")
    private val expiryStringOrNumRegex = Regex(""""expiry"\s*:\s*"?(\d+)"?""")
    private val errorMessageRegex = Regex(""""message"\s*:\s*"((?:\\.|[^"\\])*)"""")

    private fun escapeJson(value: String): String {
        return buildString(value.length + 4) {
            for (ch in value) {
                when (ch) {
                    '\\' -> append("\\\\")
                    '"' -> append("\\\"")
                    '\n' -> append("\\n")
                    '\r' -> append("\\r")
                    '\t' -> append("\\t")
                    else -> append(ch)
                }
            }
        }
    }

    fun buildCreateSessionPayload(
        mapType: String = "roadmap",
        language: String = "es-ES",
        region: String = "ES"
    ): String {
        return """{"mapType":"${escapeJson(mapType)}","language":"${escapeJson(language)}","region":"${escapeJson(region)}"}"""
    }

    fun buildCreateSessionUrl(apiKey: String): String {
        val encodedKey = URLEncoder.encode(apiKey.trim(), StandardCharsets.UTF_8.name())
        return "https://tile.googleapis.com/v1/createSession?key=$encodedKey"
    }

    fun build2dTileUrl(
        z: Int,
        x: Int,
        y: Int,
        sessionToken: String,
        apiKey: String
    ): String {
        val encodedSession = URLEncoder.encode(sessionToken, StandardCharsets.UTF_8.name())
        val encodedKey = URLEncoder.encode(apiKey.trim(), StandardCharsets.UTF_8.name())
        return "https://tile.googleapis.com/v1/2dtiles/$z/$x/$y?session=$encodedSession&key=$encodedKey"
    }

    fun parseSessionResponse(body: String, nowMillis: Long = System.currentTimeMillis()): String? {
        return parseSession(body, apiKey = "", nowMillis = nowMillis)?.sessionToken
    }

    fun parseSession(
        body: String,
        apiKey: String,
        nowMillis: Long = System.currentTimeMillis(),
        languageTag: String = "es-ES",
        mapType: String = "roadmap"
    ): GoogleMapSession? {
        val token = sessionFieldRegex.find(body)?.groupValues?.getOrNull(1)?.trim().orEmpty()
        if (token.isEmpty()) return null
        val expiryEpochSeconds = expiryStringOrNumRegex.find(body)?.groupValues?.getOrNull(1)?.toLongOrNull()
        val expiresAtMillis = if (expiryEpochSeconds != null && expiryEpochSeconds > 0L) {
            (expiryEpochSeconds * 1000L - 60_000L).coerceAtLeast(nowMillis + 60_000L)
        } else {
            nowMillis + 30 * 60_000L
        }
        return GoogleMapSession(
            apiKey = apiKey,
            sessionToken = token,
            expiresAtMillis = expiresAtMillis,
            languageTag = languageTag,
            mapType = mapType
        )
    }

    fun parseApiErrorMessage(
        body: String?,
        statusCode: Int,
        appLanguage: AppLanguage = AppLanguage.ES
    ): String {
        val rawApiMsg = if (!body.isNullOrBlank()) {
            errorMessageRegex.find(body)?.groupValues?.getOrNull(1)
                ?.replace("\\\"", "\"")
                ?.replace("\\n", " ")
                ?.trim()
        } else null
        if (!rawApiMsg.isNullOrBlank()) return "Google Maps ($statusCode): $rawApiMsg"

        val lang = AppLanguage.resolve(appLanguage)
        return when (statusCode) {
            400 -> when (lang) {
                AppLanguage.EN -> "Google Maps (400): Invalid API Key or bad request."
                AppLanguage.FR -> "Google Maps (400) : Clé API invalide ou requête incorrecte."
                AppLanguage.DE -> "Google Maps (400): Ungültiger API-Schlüssel oder Anfragefehler."
                AppLanguage.PT -> "Google Maps (400): Chave API inválida ou pedido incorreto."
                else -> "Google Maps (400): API Key no válida o petición incorrecta."
            }
            403 -> when (lang) {
                AppLanguage.EN -> "Google Maps (403): Key denied or 'Map Tiles API' is not enabled in Google Cloud."
                AppLanguage.FR -> "Google Maps (403) : Clé refusée ou 'Map Tiles API' désactivée dans Google Cloud."
                AppLanguage.DE -> "Google Maps (403): Schlüssel abgelehnt oder 'Map Tiles API' nicht aktiviert."
                AppLanguage.PT -> "Google Maps (403): Chave recusada ou falta ativar 'Map Tiles API' no Google Cloud."
                else -> "Google Maps (403): Clave denegada o falta activar 'Map Tiles API' en Google Cloud."
            }
            429 -> when (lang) {
                AppLanguage.EN -> "Google Maps (429): Request quota exceeded."
                AppLanguage.FR -> "Google Maps (429) : Quota de requêtes dépassé."
                AppLanguage.DE -> "Google Maps (429): Anfragekontingent überschritten."
                AppLanguage.PT -> "Google Maps (429): Limite de pedidos excedido."
                else -> "Google Maps (429): Cuota de peticiones superada."
            }
            else -> when (lang) {
                AppLanguage.EN -> "Google Maps returned HTTP error $statusCode."
                AppLanguage.FR -> "Google Maps a renvoyé l'erreur HTTP $statusCode."
                AppLanguage.DE -> "Google Maps gab HTTP-Fehler $statusCode zurück."
                AppLanguage.PT -> "Google Maps devolveu erro HTTP $statusCode."
                else -> "Google Maps devolvió error HTTP $statusCode."
            }
        }
    }

    fun maskApiKey(apiKey: String, appLanguage: AppLanguage = AppLanguage.ES): String {
        val trimmed = apiKey.trim()
        val lang = AppLanguage.resolve(appLanguage)
        return when {
            trimmed.isEmpty() -> when (lang) {
                AppLanguage.EN -> "No API key"
                AppLanguage.FR -> "Aucune clé API"
                AppLanguage.DE -> "Kein API-Key"
                AppLanguage.PT -> "Sem chave API"
                else -> "Sin API key"
            }
            trimmed.length <= 10 -> when (lang) {
                AppLanguage.EN -> "Saved key (${trimmed.length} chars)"
                AppLanguage.FR -> "Clé enregistrée (${trimmed.length} car.)"
                AppLanguage.DE -> "Gespeichert (${trimmed.length} Z.)"
                AppLanguage.PT -> "Chave guardada (${trimmed.length} car.)"
                else -> "Clave guardada (${trimmed.length} car.)"
            }
            else -> "${trimmed.take(6)}…${trimmed.takeLast(4)}"
        }
    }

    suspend fun invalidateSession(apiKey: String? = null, mapType: String? = null) {
        sessionMutex.withLock {
            if (apiKey == null && mapType == null) {
                cachedSessions.clear()
            } else {
                val cleaned = apiKey?.trim()
                val iterator = cachedSessions.entries.iterator()
                while (iterator.hasNext()) {
                    val entry = iterator.next().value
                    val keyMatches = cleaned == null || entry.apiKey == cleaned
                    val typeMatches = mapType == null || entry.mapType == mapType
                    if (keyMatches && typeMatches) {
                        iterator.remove()
                    }
                }
            }
        }
    }

    suspend fun getOrCreateSession(
        client: OkHttpClient,
        apiKey: String,
        appLanguage: AppLanguage = AppLanguage.ES,
        mapType: String = "roadmap"
    ): GoogleSessionResult {
        val lang = AppLanguage.resolve(appLanguage)
        val cleanedKey = apiKey.trim()
        val normalizedMapType = mapType.trim().ifEmpty { "roadmap" }
        if (cleanedKey.isEmpty()) {
            val missingMsg = when (lang) {
                AppLanguage.EN -> "Google Maps API Key is missing."
                AppLanguage.FR -> "La clé API Google Maps est manquante."
                AppLanguage.DE -> "Google Maps API-Schlüssel fehlt."
                AppLanguage.PT -> "Falta inserir a chave API do Google Maps."
                else -> "Falta insertar la API Key de Google Maps."
            }
            return GoogleSessionResult.Error(missingMsg)
        }

        val bcp47 = lang.bcp47Tag.ifBlank { "en-US" }
        val region = lang.mapsRegion
        val cacheKey = "$cleanedKey|$normalizedMapType|$bcp47"

        return sessionMutex.withLock {
            val now = System.currentTimeMillis()
            val current = cachedSessions[cacheKey]
            if (current != null && now < current.expiresAtMillis) {
                return@withLock GoogleSessionResult.Success(current)
            }

            try {
                val payload = buildCreateSessionPayload(
                    mapType = normalizedMapType,
                    language = bcp47,
                    region = region
                )
                val requestBody = payload.toRequestBody(jsonMediaType)
                val request = Request.Builder()
                    .url(buildCreateSessionUrl(cleanedKey))
                    .post(requestBody)
                    .header("Accept", "application/json")
                    .header("User-Agent", "EstenopoSolarAndroid/1.0")
                    .build()

                client.newCall(request).execute().use { response ->
                    val bodyStr = response.body?.string()
                    if (!response.isSuccessful || bodyStr.isNullOrBlank()) {
                        cachedSessions.remove(cacheKey)
                        return@withLock GoogleSessionResult.Error(
                            message = parseApiErrorMessage(bodyStr, response.code, lang),
                            httpCode = response.code
                        )
                    }

                    val parsed = parseSession(
                        body = bodyStr,
                        apiKey = cleanedKey,
                        nowMillis = now,
                        languageTag = bcp47,
                        mapType = normalizedMapType
                    )
                    if (parsed == null) {
                        cachedSessions.remove(cacheKey)
                        val unexpectedMsg = when (lang) {
                            AppLanguage.EN -> "Unexpected response while creating Google Maps session."
                            AppLanguage.FR -> "Réponse inattendue lors de la création de session Google Maps."
                            AppLanguage.DE -> "Unerwartete Antwort beim Erstellen der Google-Maps-Sitzung."
                            AppLanguage.PT -> "Resposta inesperada ao criar sessão do Google Maps."
                            else -> "Respuesta inesperada al crear sesión de Google Maps."
                        }
                        return@withLock GoogleSessionResult.Error(
                            message = unexpectedMsg,
                            httpCode = response.code
                        )
                    }
                    cachedSessions[cacheKey] = parsed
                    GoogleSessionResult.Success(parsed)
                }
            } catch (e: Exception) {
                val netErr = e.message ?: when (lang) {
                    AppLanguage.EN -> "network error"
                    AppLanguage.FR -> "erreur réseau"
                    AppLanguage.DE -> "Netzwerkfehler"
                    AppLanguage.PT -> "erro de rede"
                    else -> "error de red"
                }
                val offlineMsg = when (lang) {
                    AppLanguage.EN -> "Unable to reach Google Maps ($netErr)."
                    AppLanguage.FR -> "Connexion impossible à Google Maps ($netErr)."
                    AppLanguage.DE -> "Keine Verbindung zu Google Maps ($netErr)."
                    AppLanguage.PT -> "Sem ligação ao Google Maps ($netErr)."
                    else -> "Sin conexión con Google Maps ($netErr)."
                }
                GoogleSessionResult.Error(message = offlineMsg)
            }
        }
    }
}
