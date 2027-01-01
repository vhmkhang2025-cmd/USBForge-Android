package com.usbforge.bootmaker.core

import android.content.Context
import android.os.StatFs
import com.usbforge.bootmaker.model.DownloadStatus
import com.usbforge.bootmaker.model.DownloadTaskState
import com.usbforge.bootmaker.model.HashStatus
import com.usbforge.bootmaker.model.OsCatalogConfig
import com.usbforge.bootmaker.model.OsCatalogItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.cancellation.CancellationException

/**
 * Manages OS ISO catalog loading (remote JSON with local assets fallback),
 * free-space checks, resumable HTTP Range downloads, and post-download SHA-256 verification.
 */
class IsoDownloadManager(
    private val context: Context,
    private val logStore: LogStore
) {
    private val json = Json { ignoreUnknownKeys = true }

    val downloadsDir: File = File(context.getExternalFilesDir(null) ?: context.filesDir, "isos").apply {
        if (!exists()) mkdirs()
    }

    private val _catalog = MutableStateFlow<List<OsCatalogItem>>(emptyList())
    val catalog: StateFlow<List<OsCatalogItem>> = _catalog.asStateFlow()

    private val _catalogSource = MutableStateFlow("loading")
    val catalogSource: StateFlow<String> = _catalogSource.asStateFlow()

    private val _tasks = MutableStateFlow<Map<String, DownloadTaskState>>(emptyMap())
    val tasks: StateFlow<Map<String, DownloadTaskState>> = _tasks.asStateFlow()

    private val activeJobs = mutableMapOf<String, Job>()

    suspend fun loadCatalog(tryRemote: Boolean = false) = withContext(Dispatchers.IO) {
        if (tryRemote) {
            val remote = runCatching { fetchRemoteCatalog() }.getOrNull()
            if (remote != null && remote.items.isNotEmpty()) {
                _catalog.value = remote.items
                _catalogSource.value = "remote"
                logStore.info("OSStore", "Loaded ${remote.items.size} OS entries from remote catalog.")
                return@withContext
            }
        }

        runCatching {
            val text = context.assets.open(AppConfig.ASSETS_CATALOG_FILE).bufferedReader().use { it.readText() }
            val parsed = json.decodeFromString<OsCatalogConfig>(text)
            _catalog.value = parsed.items
            _catalogSource.value = parsed.source
            logStore.info("OSStore", "Loaded ${parsed.items.size} OS entries from bundled fallback catalog.")
        }.onFailure { err ->
            logStore.error("OSStore", "Failed to load OS catalog: ${err.message}")
        }
    }

    fun getAvailableBytes(): Long {
        return runCatching {
            val stat = StatFs(downloadsDir.absolutePath)
            stat.availableBlocksLong * stat.blockSizeLong
        }.getOrDefault(0L)
    }

    fun getUsedDownloadsBytes(): Long {
        return downloadsDir.listFiles().orEmpty()
            .filter { it.isFile }
            .sumOf { it.length() }
    }

    fun listDownloadedFiles(): List<File> {
        return downloadsDir.listFiles().orEmpty()
            .filter { it.isFile && !it.name.endsWith(".part") }
            .sortedByDescending { it.lastModified() }
    }

    fun hasEnoughSpace(requiredBytes: Long): Boolean {
        val available = getAvailableBytes()
        return available >= (requiredBytes + AppConfig.DOWNLOAD_FREE_SPACE_HEADROOM_BYTES)
    }

    suspend fun startOrResumeDownload(item: OsCatalogItem) = coroutineScope {
        val url = item.downloadUrl
        if (url.isNullOrBlank() || !item.isDirectDownloadAllowed) {
            logStore.warn("OSStore", "'${item.name}' must be downloaded from the official portal.")
            return@coroutineScope
        }

        if (!hasEnoughSpace(item.sizeBytes)) {
            val msg = "Insufficient free space to download ${item.name}."
            logStore.error("OSStore", msg)
            updateTask(item.id) {
                it.copy(status = DownloadStatus.FAILED, errorMessage = msg)
            }
            return@coroutineScope
        }

        activeJobs[item.id]?.cancel()
        val fileName = url.substringAfterLast('/').ifBlank { "${item.id}.iso" }
        val partFile = File(downloadsDir, "$fileName.part")
        val finalFile = File(downloadsDir, fileName)

        val job = launch(Dispatchers.IO) {
            try {
                val existingBytes = if (partFile.exists()) partFile.length() else 0L
                updateTask(item.id, fileName) {
                    it.copy(
                        downloadedBytes = existingBytes,
                        totalBytes = item.sizeBytes,
                        status = DownloadStatus.DOWNLOADING,
                        errorMessage = null
                    )
                }
                logStore.info(
                    "OSStore",
                    if (existingBytes > 0) "Resuming '$fileName' from $existingBytes bytes"
                    else "Starting download '$fileName'"
                )

                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15_000
                    readTimeout = 20_000
                    if (existingBytes > 0L) {
                        setRequestProperty("Range", "bytes=$existingBytes-")
                    }
                }
                conn.connect()

                val code = conn.responseCode
                val isResume = code == HttpURLConnection.HTTP_PARTIAL
                if (code != HttpURLConnection.HTTP_OK && !isResume) {
                    error("HTTP $code from mirror")
                }

                val contentLength = conn.contentLengthLong.coerceAtLeast(0L)
                val totalExpected = if (isResume) existingBytes + contentLength
                else if (contentLength > 0L) contentLength else item.sizeBytes

                var downloaded = if (isResume) existingBytes else 0L
                val raf = RandomAccessFile(partFile, "rw")
                raf.use { out ->
                    if (isResume) out.seek(existingBytes) else out.setLength(0L)
                    conn.inputStream.use { input ->
                        val buffer = ByteArray(128 * 1024)
                        var lastTick = System.currentTimeMillis()
                        var bytesSinceTick = 0L

                        while (isActive) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            out.write(buffer, 0, read)
                            downloaded += read
                            bytesSinceTick += read

                            val now = System.currentTimeMillis()
                            val elapsed = now - lastTick
                            if (elapsed >= 350L) {
                                val speed = (bytesSinceTick * 1000L) / elapsed.coerceAtLeast(1L)
                                updateTask(item.id, fileName) {
                                    it.copy(
                                        downloadedBytes = downloaded,
                                        totalBytes = totalExpected,
                                        speedBytesPerSec = speed
                                    )
                                }
                                lastTick = now
                                bytesSinceTick = 0L
                            }
                        }
                    }
                }
                conn.disconnect()

                if (!isActive) {
                    updateTask(item.id, fileName) { it.copy(status = DownloadStatus.PAUSED, speedBytesPerSec = 0L) }
                    return@launch
                }

                if (finalFile.exists()) finalFile.delete()
                partFile.renameTo(finalFile)

                updateTask(item.id, fileName) {
                    it.copy(
                        downloadedBytes = finalFile.length(),
                        totalBytes = finalFile.length(),
                        status = DownloadStatus.VERIFYING,
                        speedBytesPerSec = 0L,
                        localFilePath = finalFile.absolutePath,
                        hashStatus = HashStatus.VERIFYING
                    )
                }

                val expected = item.sha256?.takeIf { it.length == 64 }
                val actualSha = NativeBridge.computeSha256Hex(finalFile)
                val hashStatus = when {
                    expected == null -> HashStatus.SKIPPED
                    actualSha.equals(expected, ignoreCase = true) -> HashStatus.VERIFIED
                    else -> HashStatus.MISMATCH
                }

                updateTask(item.id, fileName) {
                    it.copy(
                        status = if (hashStatus == HashStatus.MISMATCH) DownloadStatus.FAILED else DownloadStatus.COMPLETED,
                        hashStatus = hashStatus,
                        errorMessage = if (hashStatus == HashStatus.MISMATCH) "SHA-256 mismatch after download!" else null
                    )
                }
                logStore.info("OSStore", "Download finished: '$fileName' (hash=${hashStatus.label})")
            } catch (_: CancellationException) {
                updateTask(item.id, fileName) {
                    it.copy(status = DownloadStatus.PAUSED, speedBytesPerSec = 0L)
                }
                logStore.warn("OSStore", "Download paused for '$fileName'. Partial file kept for resume.")
            } catch (t: Throwable) {
                updateTask(item.id, fileName) {
                    it.copy(
                        status = DownloadStatus.FAILED,
                        speedBytesPerSec = 0L,
                        errorMessage = t.message ?: "Download error"
                    )
                }
                logStore.error("OSStore", "Download failed for '$fileName': ${t.message}")
            } finally {
                activeJobs.remove(item.id)
            }
        }
        activeJobs[item.id] = job
    }

    fun pauseDownload(itemId: String) {
        activeJobs[itemId]?.cancel()
    }

    fun cleanupTempFiles() {
        val parts = downloadsDir.listFiles().orEmpty().filter { it.name.endsWith(".part") }
        parts.forEach { it.delete() }
        if (parts.isNotEmpty()) {
            logStore.info("OSStore", "Cleaned up ${parts.size} temporary .part download file(s).")
        }
    }

    private fun fetchRemoteCatalog(): OsCatalogConfig {
        val conn = (URL(AppConfig.REMOTE_CATALOG_URL).openConnection() as HttpURLConnection).apply {
            connectTimeout = 6_000
            readTimeout = 6_000
        }
        return conn.inputStream.bufferedReader().use { reader ->
            json.decodeFromString<OsCatalogConfig>(reader.readText())
        }.also { conn.disconnect() }
    }

    private fun updateTask(
        itemId: String,
        fileName: String = "",
        transform: (DownloadTaskState) -> DownloadTaskState
    ) {
        _tasks.update { map ->
            val current = map[itemId] ?: DownloadTaskState(itemId = itemId, fileName = fileName)
            map + (itemId to transform(current))
        }
    }
}
