package com.example.service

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
    val expiresAtMillis: Long
)

sealed class GoogleSessionResult {
    data class Success(val session: GoogleMapSession) : GoogleSessionResult()
    data class Error(val message: String, val httpCode: Int? = null) : GoogleSessionResult()
}

object GoogleMapTilesHelper {

    private val sessionMutex = Mutex()
    private var cachedSession: GoogleMapSession? = null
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
        nowMillis: Long = System.currentTimeMillis()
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
            expiresAtMillis = expiresAtMillis
        )
    }

    fun parseApiErrorMessage(body: String?, statusCode: Int): String {
        val rawApiMsg = if (!body.isNullOrBlank()) {
            errorMessageRegex.find(body)?.groupValues?.getOrNull(1)
                ?.replace("\\\"", "\"")
                ?.replace("\\n", " ")
                ?.trim()
        } else null

        return when {
            !rawApiMsg.isNullOrBlank() -> "Google Maps ($statusCode): $rawApiMsg"
            statusCode == 400 -> "Google Maps (400): API Key no válida o petición incorrecta."
            statusCode == 403 -> "Google Maps (403): Clave denegada o falta activar 'Map Tiles API' en Google Cloud."
            statusCode == 429 -> "Google Maps (429): Cuota de peticiones superada."
            else -> "Google Maps devolvió error HTTP $statusCode."
        }
    }

    fun maskApiKey(apiKey: String): String {
        val trimmed = apiKey.trim()
        return when {
            trimmed.isEmpty() -> "Sin API key"
            trimmed.length <= 10 -> "Clave guardada (${trimmed.length} car.)"
            else -> "${trimmed.take(6)}…${trimmed.takeLast(4)}"
        }
    }

    suspend fun invalidateSession(apiKey: String? = null) {
        sessionMutex.withLock {
            if (apiKey == null || cachedSession?.apiKey == apiKey.trim()) {
                cachedSession = null
            }
        }
    }

    suspend fun getOrCreateSession(
        client: OkHttpClient,
        apiKey: String
    ): GoogleSessionResult {
        val cleanedKey = apiKey.trim()
        if (cleanedKey.isEmpty()) {
            return GoogleSessionResult.Error("Falta insertar la API Key de Google Maps.")
        }

        return sessionMutex.withLock {
            val now = System.currentTimeMillis()
            val current = cachedSession
            if (current != null && current.apiKey == cleanedKey && now < current.expiresAtMillis) {
                return@withLock GoogleSessionResult.Success(current)
            }

            try {
                val requestBody = buildCreateSessionPayload().toRequestBody(jsonMediaType)
                val request = Request.Builder()
                    .url(buildCreateSessionUrl(cleanedKey))
                    .post(requestBody)
                    .header("Accept", "application/json")
                    .header("User-Agent", "EstenopoSolarAndroid/1.0")
                    .build()

                client.newCall(request).execute().use { response ->
                    val bodyStr = response.body?.string()
                    if (!response.isSuccessful || bodyStr.isNullOrBlank()) {
                        cachedSession = null
                        return@withLock GoogleSessionResult.Error(
                            message = parseApiErrorMessage(bodyStr, response.code),
                            httpCode = response.code
                        )
                    }

                    val parsed = parseSession(bodyStr, cleanedKey, now)
                    if (parsed == null) {
                        cachedSession = null
                        return@withLock GoogleSessionResult.Error(
                            message = "Respuesta inesperada al crear sesión de Google Maps.",
                            httpCode = response.code
                        )
                    }
                    cachedSession = parsed
                    GoogleSessionResult.Success(parsed)
                }
            } catch (e: Exception) {
                GoogleSessionResult.Error(
                    message = "Sin conexión con Google Maps (${e.message ?: "error de red"})."
                )
            }
        }
    }
}
