package com.github.deadknight.aaproxycompanion.ui

import androidx.compose.runtime.MutableState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.concurrent.atomic.AtomicBoolean

class BinaryDownloader(
    private val client: OkHttpClient = OkHttpClient(),
    var isDownloading: MutableStateFlow<MutableState<Boolean>>,
    private val maxBytes: Long = 1024L * 1024L * 1024L,
    private val verifyBeforePublish: (File) -> Unit,
) {
    private val lock = Any()
    private var active: Transfer? = null

    private class Transfer(val call: Call) {
        val cancelled = AtomicBoolean(false)
        fun cancel() {
            cancelled.set(true)
            call.cancel()
        }
        fun checkCancelled() {
            if (cancelled.get() || call.isCanceled()) throw IOException("Cancelled")
        }
    }

    suspend fun downloadToTempFileSuspend(
        url: String,
        outputDir: File,
        finalFileName: String,
        onProgress: ((downloadedBytes: Long, totalBytes: Long?) -> Unit)? = null
    ): Result<File> = withContext(Dispatchers.IO) {
        suspendCancellableCoroutine<Result<File>> { continuation ->
            val result = performDownload(url, outputDir, finalFileName, onProgress) { transfer ->
                // Cancels a blocked network read as well as a normal transfer.
                continuation.invokeOnCancellation { transfer.cancel() }
            }
            continuation.resumeWith(Result.success(result))
        }
    }

    fun downloadToTempFile(
        url: String,
        outputDir: File,
        finalFileName: String,
        onProgress: ((downloadedBytes: Long, totalBytes: Long?) -> Unit)? = null
    ): Result<File> = performDownload(url, outputDir, finalFileName, onProgress) { }

    private fun performDownload(
        url: String,
        outputDir: File,
        finalFileName: String,
        onProgress: ((Long, Long?) -> Unit)?,
        onStart: (Transfer) -> Unit,
    ): Result<File> {
        val transfer = try {
            Transfer(client.newCall(Request.Builder().url(url).get().build()))
        } catch (e: Exception) {
            return Result.failure(e)
        }
        synchronized(lock) {
            if (active != null) return Result.failure(IOException("Download already active"))
            active = transfer
            isDownloading.value.value = true
        }
        var tempFile: File? = null
        return try {
            onStart(transfer)
            transfer.checkCancelled()
            if (maxBytes <= 0) throw IOException("Invalid download size limit")
            if (finalFileName.isBlank() || finalFileName != File(finalFileName).name ||
                finalFileName == "." || finalFileName == "..") throw IOException("Invalid file name")
            if (!outputDir.isDirectory && !outputDir.mkdirs()) throw IOException("Cannot create download directory")
            val finalFile = File(outputDir, finalFileName)
            val temporary = File.createTempFile("download-", ".part", outputDir)
            tempFile = temporary
            transfer.call.execute().use { response ->
                if (!response.isSuccessful) throw IOException("Download failed: HTTP ${response.code}")
                val body = response.body ?: throw IOException("Empty response body")
                val total = body.contentLength().takeIf { it >= 0 }
                if (total != null && total > maxBytes) throw IOException("Download exceeds size limit")
                var downloaded = 0L
                temporary.outputStream().use { output ->
                    body.byteStream().use { input ->
                        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                        while (true) {
                            transfer.checkCancelled()
                            val read = input.read(buffer)
                            if (read == -1) break
                            transfer.checkCancelled()
                            if (read.toLong() > maxBytes - downloaded) throw IOException("Download exceeds size limit")
                            output.write(buffer, 0, read)
                            downloaded += read
                            onProgress?.invoke(downloaded, total)
                        }
                    }
                }
                if (downloaded == 0L) throw IOException("Downloaded file is empty")
                if (total != null && downloaded != total) throw IOException("Incomplete download")
            }
            transfer.checkCancelled()
            verifyBeforePublish(temporary)
            synchronized(lock) {
                transfer.checkCancelled()
                // Same-directory atomic replacement. Never delete the old file first.
                // If atomic move is unsupported, fail rather than expose partial content.
                Files.move(temporary.toPath(), finalFile.toPath(),
                    StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            }
            Result.success(finalFile)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            tempFile?.delete()
            synchronized(lock) {
                active = null
                isDownloading.value.value = false
            }
        }
    }

    fun cancel() = synchronized(lock) {
        active?.cancel()
        Unit
    }
}
