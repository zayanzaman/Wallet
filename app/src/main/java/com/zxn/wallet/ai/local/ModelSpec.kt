package com.zxn.wallet.ai.local

import java.io.InputStream
import java.net.URI
import java.security.MessageDigest

/**
 * The one offline model this app accepts. URL, size and SHA-256 are public build constants
 * (gradle.properties → BuildConfig), not secrets. A file is only ever used if its SHA-256 matches [sha256],
 * whether it was downloaded or imported, so a tampered or wrong file can never be loaded.
 */
data class ModelSpec(
    val fileName: String,
    val url: String,
    val sha256: String,
    val bytes: Long,
) {
    /** False in builds where no download URL was configured: then only "Import model file…" is offered. */
    val downloadConfigured: Boolean get() = ModelIntegrity.isAllowedUrl(url) && ModelIntegrity.isSha256(sha256) && bytes > 0
}

/** Pure helpers (no Android), unit-tested. */
object ModelIntegrity {
    private val HEX64 = Regex("^[0-9a-f]{64}$")

    fun isSha256(s: String): Boolean = HEX64.matches(s)

    /** Only absolute https:// URLs with a host are ever contacted (also for redirects). */
    fun isAllowedUrl(url: String): Boolean = try {
        val u = URI(url)
        u.scheme.equals("https", ignoreCase = true) && !u.host.isNullOrBlank() && u.userInfo == null
    } catch (e: Exception) {
        false
    }

    /** Resolves a redirect Location against the current URL; null if the target is not allowed. */
    fun resolveRedirect(current: String, location: String?): String? {
        if (location.isNullOrBlank()) return null
        val next = try { URI(current).resolve(location.trim()).toString() } catch (e: Exception) { return null }
        return next.takeIf { isAllowedUrl(it) }
    }

    fun sha256Hex(input: InputStream, onBytes: (Long) -> Unit = {}): String {
        val md = MessageDigest.getInstance("SHA-256")
        val buf = ByteArray(1 shl 16)
        var total = 0L
        input.use {
            while (true) {
                val n = it.read(buf)
                if (n < 0) break
                md.update(buf, 0, n)
                total += n
                onBytes(total)
            }
        }
        return md.digest().joinToString("") { b -> "%02x".format(b) }
    }

    /** Constant-time comparison of two hex digests (case-insensitive). */
    fun sameDigest(a: String, b: String): Boolean =
        MessageDigest.isEqual(a.lowercase().toByteArray(), b.lowercase().toByteArray())

    /**
     * Decides what to do with a server response when resuming a partial download.
     * @param partBytes bytes already in the .part file (the Range we asked for started there)
     * @param code HTTP status
     * @param contentRangeStart first byte position from the Content-Range header (206 only)
     */
    fun resumeDecision(partBytes: Long, code: Int, contentRangeStart: Long?): Resume = when {
        code == 206 && partBytes > 0 && contentRangeStart == partBytes -> Resume.APPEND
        code == 206 && partBytes == 0L && (contentRangeStart == null || contentRangeStart == 0L) -> Resume.RESTART
        code == 206 -> Resume.FAIL // server sent a range we didn't ask for
        code == 200 -> Resume.RESTART // server ignored Range: start over
        code == 416 -> Resume.RESTART // our partial file is bigger than the server's: discard it
        else -> Resume.FAIL
    }

    enum class Resume { APPEND, RESTART, FAIL }

    /** Parses "bytes 100-199/1000" → 100. */
    fun contentRangeStart(header: String?): Long? =
        header?.trim()?.removePrefix("bytes")?.trim()?.substringBefore('-')?.toLongOrNull()
}
