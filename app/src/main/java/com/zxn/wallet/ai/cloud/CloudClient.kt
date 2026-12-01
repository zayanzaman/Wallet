package com.zxn.wallet.ai.cloud

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Minimal HTTPS client for the cloud providers (no third-party networking library).
 * HTTPS only (also enforced by network_security_config: no cleartext), no redirects, bounded response size,
 * timeouts, and the API key never appears in logs, URLs or exceptions shown to the user.
 */
@Singleton
class CloudClient @Inject constructor() {

    suspend fun complete(provider: AiProvider, key: String, system: String, user: String, maxTokens: Int): CloudResult =
        withContext(Dispatchers.IO) {
            val conn = try {
                URL(CloudApi.url(provider)).openConnection() as HttpsURLConnection
            } catch (e: Exception) {
                return@withContext CloudResult.Failed(CloudError.NETWORK)
            }
            try {
                conn.requestMethod = "POST"
                conn.connectTimeout = 15_000
                conn.readTimeout = 60_000
                conn.instanceFollowRedirects = false
                conn.useCaches = false
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                conn.setRequestProperty("Accept", "application/json")
                CloudApi.headers(provider, key).forEach { (k, v) -> conn.setRequestProperty(k, v) }
                conn.outputStream.use { it.write(CloudApi.body(provider, system, user, maxTokens).toByteArray(Charsets.UTF_8)) }

                val code = conn.responseCode
                if (code in 200..299) {
                    val text = CloudApi.parse(provider, readCapped(conn.inputStream))
                    if (text == null) CloudResult.Failed(CloudError.BLOCKED) else CloudResult.Ok(text)
                } else {
                    val err = runCatching { conn.errorStream?.let(::readCapped) ?: "" }.getOrDefault("")
                    CloudResult.Failed(CloudApi.errorFor(code, err))
                }
            } catch (e: IOException) {
                CloudResult.Failed(CloudError.NETWORK)
            } catch (e: Exception) {
                CloudResult.Failed(CloudError.SERVER)
            } finally {
                conn.disconnect()
            }
        }

    private fun readCapped(stream: InputStream): String = stream.use {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0
        while (true) {
            val n = it.read(buf)
            if (n < 0) break
            total += n
            if (total > MAX_RESPONSE_BYTES) throw IOException("response too large")
            out.write(buf, 0, n)
        }
        out.toString("UTF-8")
    }

    private companion object { const val MAX_RESPONSE_BYTES = 512 * 1024 }
}
