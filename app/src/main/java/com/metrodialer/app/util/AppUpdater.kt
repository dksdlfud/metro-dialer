package com.metrodialer.app.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.coroutineContext

data class UpdateReleaseInfo(
    val versionName: String,
    val tagName: String,
    val title: String,
    val releaseNotes: String,
    val apkName: String,
    val apkDownloadUrl: String,
    val apkSizeBytes: Long,
    val htmlUrl: String
)

sealed interface UpdateCheckResult {
    data class UpdateAvailable(val release: UpdateReleaseInfo) : UpdateCheckResult
    data class UpToDate(val currentVersion: String, val latestVersion: String) : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

object AppUpdater {

    private const val LATEST_RELEASE_API = "https://api.github.com/repos/dksdlfud/metro-dialer/releases/latest"
    const val RELEASES_PAGE_URL = "https://github.com/dksdlfud/metro-dialer/releases/latest"
    private const val CONNECT_TIMEOUT_MS = 12_000
    private const val READ_TIMEOUT_MS = 20_000
    private const val MAX_REDIRECTS = 6

    fun getCurrentVersionName(context: Context): String {
        return try {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            info.versionName?.trim().orEmpty().ifEmpty { "1.0.0" }
        } catch (_: Throwable) {
            "1.0.0"
        }
    }

    /**
     * Compares semantic versions like "v1.3.0" vs "1.2.2".
     * Returns true strictly when [latest] is newer than [current].
     */
    fun isNewerVersion(latest: String, current: String): Boolean {
        val a = parseVersionParts(latest)
        val b = parseVersionParts(current)
        val maxLen = maxOf(a.size, b.size)
        for (i in 0 until maxLen) {
            val va = a.getOrElse(i) { 0 }
            val vb = b.getOrElse(i) { 0 }
            if (va != vb) return va > vb
        }
        return false
    }

    internal fun parseVersionParts(raw: String): List<Int> {
        val cleaned = raw.trim().removePrefix("v").removePrefix("V")
            .substringBefore('-')
            .substringBefore('+')
        if (cleaned.isEmpty()) return listOf(0)
        return cleaned.split('.').map { part ->
            part.filter { it.isDigit() }.toIntOrNull() ?: 0
        }
    }

    suspend fun checkForUpdate(context: Context): UpdateCheckResult = withContext(Dispatchers.IO) {
        val currentVersion = getCurrentVersionName(context)
        try {
            val conn = openWithRedirects(
                urlString = LATEST_RELEASE_API,
                acceptHeader = "application/vnd.github+json",
                userAgent = "MetroDialer/$currentVersion"
            )
            try {
                val code = conn.responseCode
                if (code !in 200..299) {
                    return@withContext UpdateCheckResult.Error("GitHub 서버 응답 오류 (HTTP $code)")
                }
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val json = JSONObject(body)
                val tagName = json.optString("tag_name", "").trim()
                val latestVersion = tagName.removePrefix("v").removePrefix("V")
                if (latestVersion.isEmpty()) {
                    return@withContext UpdateCheckResult.Error("최신 버전 정보를 읽을 수 없습니다.")
                }

                if (!isNewerVersion(latestVersion, currentVersion)) {
                    return@withContext UpdateCheckResult.UpToDate(
                        currentVersion = currentVersion,
                        latestVersion = latestVersion
                    )
                }

                val assets = json.optJSONArray("assets")
                var apkUrl = ""
                var apkName = "MetroDialer-$tagName.apk"
                var apkSize = 0L
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val asset = assets.optJSONObject(i) ?: continue
                        val name = asset.optString("name", "")
                        if (name.endsWith(".apk", ignoreCase = true)) {
                            apkName = name
                            apkUrl = asset.optString("browser_download_url", "")
                            apkSize = asset.optLong("size", 0L)
                            break
                        }
                    }
                }
                if (apkUrl.isBlank()) {
                    return@withContext UpdateCheckResult.Error("릴리스에 APK 파일이 아직 업로드되지 않았습니다.")
                }

                val release = UpdateReleaseInfo(
                    versionName = latestVersion,
                    tagName = tagName,
                    title = json.optString("name", "MetroDialer $tagName").ifBlank { "MetroDialer $tagName" },
                    releaseNotes = json.optString("body", "").trim(),
                    apkName = apkName,
                    apkDownloadUrl = apkUrl,
                    apkSizeBytes = apkSize,
                    htmlUrl = json.optString("html_url", RELEASES_PAGE_URL).ifBlank { RELEASES_PAGE_URL }
                )
                UpdateCheckResult.UpdateAvailable(release)
            } finally {
                conn.disconnect()
            }
        } catch (t: Throwable) {
            UpdateCheckResult.Error("네트워크 연결을 확인해 주세요.")
        }
    }

    /**
     * Downloads the release APK into app cache/updates/ and streams progress updates.
     */
    suspend fun downloadApk(
        context: Context,
        release: UpdateReleaseInfo,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val updateDir = File(context.cacheDir, "updates").apply { mkdirs() }
            // Clear stale APKs before downloading
            updateDir.listFiles()?.forEach { it.delete() }

            val safeFileName = release.apkName.replace(Regex("[^A-Za-z0-9._-]"), "_")
                .ifBlank { "MetroDialer-update.apk" }
            val tempFile = File(updateDir, "$safeFileName.tmp")
            val finalFile = File(updateDir, safeFileName)

            val conn = openWithRedirects(
                urlString = release.apkDownloadUrl,
                acceptHeader = "application/octet-stream",
                userAgent = "MetroDialer/${getCurrentVersionName(context)}"
            )
            try {
                val code = conn.responseCode
                if (code !in 200..299) {
                    return@withContext Result.failure(IllegalStateException("APK 다운로드 실패 (HTTP $code)"))
                }
                val headerLen = conn.getHeaderField("Content-Length")?.trim()?.toLongOrNull()
                    ?: conn.contentLength.toLong()
                val contentLength = headerLen.takeIf { it > 0L } ?: release.apkSizeBytes
                var downloaded = 0L
                val buffer = ByteArray(16 * 1024)
                var lastReportMs = 0L

                conn.inputStream.use { input ->
                    FileOutputStream(tempFile).use { output ->
                        while (true) {
                            coroutineContext.ensureActive()
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            downloaded += read

                            val now = System.currentTimeMillis()
                            if (now - lastReportMs >= 80L || (contentLength > 0 && downloaded >= contentLength)) {
                                lastReportMs = now
                                onProgress(downloaded, contentLength)
                            }
                        }
                        output.flush()
                    }
                }

                if (downloaded < 100_000L) {
                    tempFile.delete()
                    return@withContext Result.failure(IllegalStateException("다운로드된 파일이 올바르지 않습니다."))
                }
                if (finalFile.exists()) finalFile.delete()
                if (!tempFile.renameTo(finalFile)) {
                    tempFile.copyTo(finalFile, overwrite = true)
                    tempFile.delete()
                }
                onProgress(downloaded, contentLength.coerceAtLeast(downloaded))
                Result.success(finalFile)
            } finally {
                conn.disconnect()
            }
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    fun canRequestPackageInstalls(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun createUnknownSourcesIntent(context: Context): Intent? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                data = Uri.parse("package:${context.packageName}")
            }
        } else {
            null
        }
    }

    fun launchApkInstaller(context: Context, apkFile: File): Boolean {
        return try {
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(installIntent)
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 MB"
        val mb = bytes.toDouble() / (1024.0 * 1024.0)
        return String.format("%.2f MB", mb)
    }

    private fun openWithRedirects(
        urlString: String,
        acceptHeader: String,
        userAgent: String
    ): HttpURLConnection {
        var currentUrl = urlString
        for (hop in 0..MAX_REDIRECTS) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                requestMethod = "GET"
                setRequestProperty("Accept", acceptHeader)
                setRequestProperty("User-Agent", userAgent)
            }
            val code = conn.responseCode
            if (code == HttpURLConnection.HTTP_MOVED_PERM ||
                code == HttpURLConnection.HTTP_MOVED_TEMP ||
                code == HttpURLConnection.HTTP_SEE_OTHER ||
                code == 307 ||
                code == 308
            ) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) {
                    throw IllegalStateException("잘못된 리다이렉트 응답입니다.")
                }
                currentUrl = URL(URL(currentUrl), location).toString()
            } else {
                return conn
            }
        }
        throw IllegalStateException("리다이렉트 횟수를 초과했습니다.")
    }
}
