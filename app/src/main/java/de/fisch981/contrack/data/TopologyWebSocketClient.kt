package de.fisch981.contrack.data

import android.annotation.SuppressLint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.net.URLEncoder
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

sealed interface WsStreamEvent {
    data object Connecting : WsStreamEvent
    data class Connected(val snapshot: TopologySnapshot) : WsStreamEvent
    data class Disconnected(val reason: String) : WsStreamEvent
}

object TopologyWebSocketClient {
    val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    private val defaultClient: OkHttpClient by lazy { buildClient(trustLocalTls = false) }
    private val trustLocalClient: OkHttpClient by lazy { buildClient(trustLocalTls = true) }

    private fun getClient(trustLocalTls: Boolean): OkHttpClient =
        if (trustLocalTls) trustLocalClient else defaultClient

    fun isValidServerUrl(baseUrl: String): Boolean {
        val cleaned = baseUrl.trim()
        if (cleaned.isBlank()) return false
        if ("://" in cleaned) {
            val scheme = cleaned.substringBefore("://").lowercase()
            if (scheme !in setOf("http", "https", "ws", "wss")) return false
        }
        return runCatching { toHealthUrl(cleaned).toHttpUrlOrNull() != null }.getOrDefault(false)
    }

    @SuppressLint("CustomX509TrustManager", "TrustAllX509TrustManager")
    private fun buildClient(trustLocalTls: Boolean): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(0, TimeUnit.SECONDS)
            .pingInterval(20, TimeUnit.SECONDS)

        if (trustLocalTls) {
            val trustAll = arrayOf<TrustManager>(
                object : X509TrustManager {
                    override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
                    override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
                    override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
                }
            )
            val sslContext = SSLContext.getInstance("TLS")
            sslContext.init(null, trustAll, SecureRandom())
            builder.sslSocketFactory(sslContext.socketFactory, trustAll[0] as X509TrustManager)
            builder.hostnameVerifier { _, _ -> true }
        }
        return builder.build()
    }

    fun toWebSocketUrl(baseUrl: String): String {
        val cleaned = baseUrl.trim().trimEnd('/')
        val wsBase = when {
            cleaned.startsWith("https://", ignoreCase = true) -> "wss://" + cleaned.removePrefix("https://")
            cleaned.startsWith("http://", ignoreCase = true) -> "ws://" + cleaned.removePrefix("http://")
            cleaned.startsWith("wss://", ignoreCase = true) || cleaned.startsWith("ws://", ignoreCase = true) -> cleaned
            else -> "wss://$cleaned"
        }
        return "$wsBase/ws/topology"
    }

    private fun toHttpBaseUrl(baseUrl: String): String {
        val cleaned = baseUrl.trim().trimEnd('/')
        return when {
            cleaned.startsWith("wss://", ignoreCase = true) -> "https://" + cleaned.removePrefix("wss://")
            cleaned.startsWith("ws://", ignoreCase = true) -> "http://" + cleaned.removePrefix("ws://")
            cleaned.startsWith("https://", ignoreCase = true) || cleaned.startsWith("http://", ignoreCase = true) -> cleaned
            else -> "https://$cleaned"
        }
    }

    fun toHealthUrl(baseUrl: String): String = "${toHttpBaseUrl(baseUrl)}/api/health"

    fun toAliasesUrl(baseUrl: String): String = "${toHttpBaseUrl(baseUrl)}/api/aliases"

    fun toDeleteAliasUrl(baseUrl: String, ip: String): String {
        val encoded = URLEncoder.encode(ip, "UTF-8").replace("+", "%20")
        return "${toAliasesUrl(baseUrl)}/$encoded"
    }

    fun streamTopology(baseUrl: String, trustLocalTls: Boolean): Flow<WsStreamEvent> = flow {
        var backoffMs = 1000L
        while (true) {
            emit(WsStreamEvent.Connecting)
            var receivedData = false
            openSingleSocket(baseUrl, trustLocalTls).collect { event ->
                if (event is WsStreamEvent.Connected) {
                    receivedData = true
                    backoffMs = 1000L
                }
                emit(event)
            }
            if (!receivedData) {
                delay(backoffMs)
                backoffMs = (backoffMs * 3L / 2L).coerceAtMost(5000L)
            } else {
                delay(1000L)
            }
        }
    }

    private fun openSingleSocket(baseUrl: String, trustLocalTls: Boolean): Flow<WsStreamEvent> = callbackFlow {
        val request = runCatching {
            Request.Builder().url(toWebSocketUrl(baseUrl)).build()
        }.getOrElse { err ->
            trySend(WsStreamEvent.Disconnected(err.message ?: "Ungültige Server-URL"))
            close()
            awaitClose { }
            return@callbackFlow
        }
        val client = getClient(trustLocalTls)

        val ws = client.newWebSocket(request, object : WebSocketListener() {
            override fun onMessage(webSocket: WebSocket, text: String) {
                runCatching {
                    json.decodeFromString<TopologySnapshot>(text)
                }.onSuccess { snapshot ->
                    trySend(WsStreamEvent.Connected(snapshot))
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                trySend(WsStreamEvent.Disconnected(t.message ?: "Verbindungsfehler"))
                close()
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                trySend(WsStreamEvent.Disconnected(reason.ifBlank { "Verbindung geschlossen" }))
                close()
            }
        })

        awaitClose {
            ws.cancel()
        }
    }.conflate()

    suspend fun checkHealth(baseUrl: String, trustLocalTls: Boolean): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val client = getClient(trustLocalTls)
            val request = Request.Builder().url(toHealthUrl(baseUrl)).get().build()
            client.newCall(request).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    error("HTTP ${resp.code}: $body")
                }
                body.ifBlank { "HTTP ${resp.code} OK" }
            }
        }
    }

    @Serializable
    private data class IpAliasesResponse(
        val aliases: Map<String, String> = emptyMap(),
        val detail: String? = null,
    )

    @Serializable
    private data class IpAliasRequest(
        val ip: String,
        val name: String,
    )

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun fetchIpAliases(baseUrl: String, trustLocalTls: Boolean): Result<Map<String, String>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val client = getClient(trustLocalTls)
                val request = Request.Builder().url(toAliasesUrl(baseUrl)).get().build()
                client.newCall(request).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    val parsed = runCatching { json.decodeFromString<IpAliasesResponse>(body) }.getOrNull()
                    if (!resp.isSuccessful) {
                        error(parsed?.detail ?: "HTTP ${resp.code}")
                    }
                    parsed?.aliases ?: emptyMap()
                }
            }
        }

    suspend fun saveIpAlias(
        baseUrl: String,
        trustLocalTls: Boolean,
        ip: String,
        name: String,
    ): Result<Map<String, String>> = withContext(Dispatchers.IO) {
        runCatching {
            val client = getClient(trustLocalTls)
            val payload = json.encodeToString(IpAliasRequest(ip = ip.trim(), name = name.trim()))
            val request = Request.Builder()
                .url(toAliasesUrl(baseUrl))
                .put(payload.toRequestBody(jsonMediaType))
                .build()
            client.newCall(request).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                val parsed = runCatching { json.decodeFromString<IpAliasesResponse>(body) }.getOrNull()
                if (!resp.isSuccessful) {
                    error(parsed?.detail ?: "Speichern fehlgeschlagen (HTTP ${resp.code})")
                }
                parsed?.aliases ?: emptyMap()
            }
        }
    }

    suspend fun deleteIpAlias(
        baseUrl: String,
        trustLocalTls: Boolean,
        ip: String,
    ): Result<Map<String, String>> = withContext(Dispatchers.IO) {
        runCatching {
            val client = getClient(trustLocalTls)
            val request = Request.Builder()
                .url(toDeleteAliasUrl(baseUrl, ip))
                .delete()
                .build()
            client.newCall(request).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                val parsed = runCatching { json.decodeFromString<IpAliasesResponse>(body) }.getOrNull()
                if (!resp.isSuccessful) {
                    error(parsed?.detail ?: "Löschen fehlgeschlagen (HTTP ${resp.code})")
                }
                parsed?.aliases ?: emptyMap()
            }
        }
    }
}
