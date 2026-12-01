package com.zxn.wallet.ai.local

import android.content.Context
import android.net.Uri
import com.zxn.wallet.BuildConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

sealed interface ModelState {
    data object NotInstalled : ModelState
    /** [done] of [total] bytes; total is the pinned size of the model. */
    data class Downloading(val done: Long, val total: Long) : ModelState
    data class Verifying(val done: Long, val total: Long) : ModelState
    data class Installed(val bytes: Long) : ModelState
    data class Failed(val reason: ModelError) : ModelState
}

enum class ModelError { NOT_CONFIGURED, NETWORK, SERVER, NO_SPACE, HASH_MISMATCH, IMPORT_FAILED }

/**
 * Owns the offline model file: download (HTTPS only, resumable), import from a file the user picks,
 * SHA-256 verification against the pinned hash, and deletion.
 *
 * Files live in app-private storage (filesDir/models), which other apps can't read and which is excluded
 * from Android backups. The final file only appears after the hash matched; until then it's a ".part" file.
 */
@Singleton
class ModelManager @Inject constructor(@ApplicationContext private val context: Context) {
    val spec = ModelSpec(
        fileName = BuildConfig.MODEL_FILE,
        url = BuildConfig.MODEL_URL,
        sha256 = BuildConfig.MODEL_SHA256.lowercase(),
        bytes = BuildConfig.MODEL_BYTES,
    )

    private val dir get() = File(context.filesDir, "models").apply { mkdirs() }
    val modelFile: File get() = File(dir, spec.fileName)
    private val partFile get() = File(dir, spec.fileName + ".part")

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null
    private val _state = MutableStateFlow(initialState())
    val state: StateFlow<ModelState> = _state

    /** Called when the model file is removed so the runtime can release it. */
    var onDeleted: (() -> Unit)? = null

    private fun initialState(): ModelState =
        if (modelFile.isFile && modelFile.length() == spec.bytes) ModelState.Installed(modelFile.length()) else ModelState.NotInstalled

    val isInstalled: Boolean get() = _state.value is ModelState.Installed

    fun download() {
        if (job?.isActive == true || isInstalled) return
        if (!spec.downloadConfigured) { _state.value = ModelState.Failed(ModelError.NOT_CONFIGURED); return }
        job = scope.launch {
            _state.value = try {
                fetch()
                verifyAndInstall(partFile)
            } catch (e: kotlinx.coroutines.CancellationException) {
                ModelState.NotInstalled // keep the .part file so the next attempt resumes
            } catch (e: DownloadException) {
                ModelState.Failed(e.error)
            } catch (e: IOException) {
                ModelState.Failed(ModelError.NETWORK)
            } catch (e: Exception) {
                ModelState.Failed(ModelError.SERVER)
            }
        }
    }

    fun cancel() {
        job?.cancel()
        job = null
        _state.value = ModelState.NotInstalled
    }

    /** Copies a user-picked file into private storage and installs it only if its SHA-256 matches. */
    fun import(uri: Uri) {
        if (job?.isActive == true) return
        job = scope.launch {
            _state.value = try {
                val target = partFile
                target.delete()
                if (dir.usableSpace < spec.bytes + SPACE_MARGIN) throw DownloadException(ModelError.NO_SPACE)
                val input = context.contentResolver.openInputStream(uri) ?: throw DownloadException(ModelError.IMPORT_FAILED)
                input.use { inp ->
                    FileOutputStream(target).use { out ->
                        val buf = ByteArray(1 shl 16)
                        var total = 0L
                        while (true) {
                            coroutineContext.ensureActive()
                            val n = inp.read(buf)
                            if (n < 0) break
                            total += n
                            // Never copy more than the pinned size: anything bigger is the wrong file.
                            if (total > spec.bytes) throw DownloadException(ModelError.HASH_MISMATCH)
                            out.write(buf, 0, n)
                            if (total % PROGRESS_STEP < n) _state.value = ModelState.Downloading(total, spec.bytes)
                        }
                    }
                }
                verifyAndInstall(target)
            } catch (e: kotlinx.coroutines.CancellationException) {
                partFile.delete(); ModelState.NotInstalled
            } catch (e: DownloadException) {
                partFile.delete(); ModelState.Failed(e.error)
            } catch (e: Exception) {
                partFile.delete(); ModelState.Failed(ModelError.IMPORT_FAILED)
            }
        }
    }

    fun delete() {
        job?.cancel()
        job = null
        onDeleted?.invoke()
        modelFile.delete()
        partFile.delete()
        _state.value = ModelState.NotInstalled
    }

    fun storageUsed(): Long = (dir.listFiles() ?: emptyArray()).sumOf { it.length() }

    private suspend fun fetch() = withContext(Dispatchers.IO) {
        if (dir.usableSpace + partFile.length() < spec.bytes + SPACE_MARGIN) throw DownloadException(ModelError.NO_SPACE)
        var url = spec.url
        var redirects = 0
        while (true) {
            coroutineContext.ensureActive()
            val have = partFile.length().takeIf { partFile.isFile } ?: 0L
            if (have > spec.bytes) partFile.delete()
            val conn = URL(url).openConnection() as? HttpsURLConnection ?: throw DownloadException(ModelError.SERVER)
            try {
                conn.instanceFollowRedirects = false
                conn.connectTimeout = 20_000
                conn.readTimeout = 30_000
                conn.useCaches = false
                conn.setRequestProperty("Accept-Encoding", "identity")
                if (have in 1 until spec.bytes) conn.setRequestProperty("Range", "bytes=$have-")
                val code = conn.responseCode
                if (code in 300..399) {
                    // Follow manually so every hop is checked to be https.
                    url = ModelIntegrity.resolveRedirect(url, conn.getHeaderField("Location")) ?: throw DownloadException(ModelError.SERVER)
                    if (++redirects > MAX_REDIRECTS) throw DownloadException(ModelError.SERVER)
                    continue
                }
                if (have == spec.bytes && (code == 416 || code == 200 || code == 206)) return@withContext // already complete
                val append = when (ModelIntegrity.resumeDecision(if (have in 1 until spec.bytes) have else 0, code, ModelIntegrity.contentRangeStart(conn.getHeaderField("Content-Range")))) {
                    ModelIntegrity.Resume.APPEND -> true
                    ModelIntegrity.Resume.RESTART -> if (code == 416) { partFile.delete(); continue } else false
                    ModelIntegrity.Resume.FAIL -> throw DownloadException(if (code >= 500) ModelError.SERVER else ModelError.NETWORK)
                }
                var done = if (append) have else 0L
                _state.value = ModelState.Downloading(done, spec.bytes)
                conn.inputStream.use { inp ->
                    FileOutputStream(partFile, append).use { out ->
                        val buf = ByteArray(1 shl 16)
                        while (true) {
                            coroutineContext.ensureActive()
                            val n = inp.read(buf)
                            if (n < 0) break
                            done += n
                            if (done > spec.bytes) throw DownloadException(ModelError.HASH_MISMATCH)
                            out.write(buf, 0, n)
                            if (done % PROGRESS_STEP < n) _state.value = ModelState.Downloading(done, spec.bytes)
                        }
                    }
                }
                if (done != spec.bytes) throw DownloadException(ModelError.NETWORK) // connection ended early; retry resumes
                return@withContext
            } finally {
                conn.disconnect()
            }
        }
    }

    private suspend fun verifyAndInstall(part: File): ModelState = withContext(Dispatchers.IO) {
        if (part.length() != spec.bytes) { part.delete(); return@withContext ModelState.Failed(ModelError.HASH_MISMATCH) }
        _state.value = ModelState.Verifying(0, spec.bytes)
        var last = 0L
        val digest = ModelIntegrity.sha256Hex(part.inputStream()) { n ->
            if (n - last >= PROGRESS_STEP) { last = n; _state.value = ModelState.Verifying(n, spec.bytes) }
        }
        if (!ModelIntegrity.sameDigest(digest, spec.sha256)) {
            part.delete()
            return@withContext ModelState.Failed(ModelError.HASH_MISMATCH)
        }
        modelFile.delete()
        if (!part.renameTo(modelFile)) { part.delete(); return@withContext ModelState.Failed(ModelError.IMPORT_FAILED) }
        ModelState.Installed(modelFile.length())
    }

    private class DownloadException(val error: ModelError) : Exception()

    private companion object {
        const val MAX_REDIRECTS = 5
        const val SPACE_MARGIN = 100L * 1024 * 1024
        const val PROGRESS_STEP = 4L * 1024 * 1024
    }
}
