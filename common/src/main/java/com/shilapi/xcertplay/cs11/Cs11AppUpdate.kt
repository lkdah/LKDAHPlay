package com.shilapi.xcertplay.cs11

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.util.Log
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext

/**
 * Online update for the CS11 head unit.
 *
 * The car downloads an APK that was uploaded to this GitHub repository, either as a Release asset
 * or as `update/latest.json` plus an APK URL. The check runs only when the driver taps 检查更新.
 * Installation still goes through the system installer.
 */
internal object Cs11AppUpdate {
    const val OWNER = "lkdah"
    const val REPO = "LKDAHPlay"
    const val LATEST_RELEASE = "https://api.github.com/repos/$OWNER/$REPO/releases/latest"
    const val LATEST_JSON = "https://raw.githubusercontent.com/$OWNER/$REPO/main/update/latest.json"

    data class Release(
        val versionCode: Int,
        val versionName: String,
        val notes: String,
        val apkUrl: String,
        val apkName: String,
    )

    fun currentVersionCode(context: Context): Int =
        context.packageManager.getPackageInfo(context.packageName, 0).versionCode

    fun check(): Release {
        val releaseJson = runCatching { getText(LATEST_RELEASE) }.getOrNull()
        if (releaseJson != null) {
            parseGithubRelease(releaseJson)?.let { return it }
            val manifestUrl = githubManifestUrl(releaseJson)
            val apkUrl = githubApkUrl(releaseJson)
            if (manifestUrl != null) {
                parseLatestJson(getText(manifestUrl), requireApkUrl = false)?.let { manifest ->
                    val resolved = manifest.apkUrl.ifBlank { apkUrl.orEmpty() }
                    if (resolved.isNotBlank() && allowedUrl(resolved)) {
                        return manifest.copy(apkUrl = resolved, apkName = resolved.substringAfterLast('/'))
                    }
                }
            }
        }
        val latestJson = runCatching { getText(LATEST_JSON) }.getOrNull()
        parseLatestJson(latestJson.orEmpty(), requireApkUrl = true)?.let { return it }
        throw IOException("GitHub 上还没有可用的更新包。请先发布 Release，或上传 update/latest.json。")
    }

    fun download(context: Context, release: Release, onProgress: (Int) -> Unit): File {
        requireAllowed(release.apkUrl)
        val file = apkFile(context)
        file.parentFile?.mkdirs()
        if (file.exists()) file.delete()
        val connection = open(release.apkUrl, readTimeoutMillis = 60_000)
        try {
            val code = connection.responseCode
            if (code !in 200..299) throw IOException("下载失败：HTTP $code")
            val total = connection.contentLength
            if (total > MAXIMUM_APK_BYTES) throw IOException("安装包太大")
            connection.inputStream.use { input ->
                file.outputStream().use { output ->
                    val buffer = ByteArray(16_384)
                    var copied = 0
                    var lastPercent = -1
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        copied += count
                        if (copied > MAXIMUM_APK_BYTES) throw IOException("安装包太大")
                        output.write(buffer, 0, count)
                        if (total > 0) {
                            val percent = (copied * 100L / total).toInt().coerceIn(0, 100)
                            if (percent != lastPercent) {
                                lastPercent = percent
                                onProgress(percent)
                            }
                        }
                    }
                }
            }
        } catch (error: Exception) {
            file.delete()
            throw error
        } finally {
            connection.disconnect()
        }
        file.setReadable(true, false)
        file.parentFile?.setReadable(true, false)
        file.parentFile?.setExecutable(true, false)
        verifyApk(context, file, release.versionCode)?.let { reason ->
            file.delete()
            throw IOException(reason)
        }
        return file
    }

    fun installIntent(file: File): Intent =
        Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(Uri.fromFile(file), "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    fun parseGithubRelease(json: String): Release? {
        if (json.isBlank()) return null
        val root = runCatching { JSONObject(json) }.getOrNull() ?: return null
        val assets = root.optJSONArray("assets") ?: return null
        var apkUrl = ""
        var apkName = ""
        var manifestUrl = ""
        for (index in 0 until assets.length()) {
            val asset = assets.optJSONObject(index) ?: continue
            val name = asset.optString("name")
            val url = asset.optString("browser_download_url")
            if (!allowedUrl(url)) continue
            if (name.equals("update.json", ignoreCase = true)) manifestUrl = url
            if (name.endsWith(".apk", ignoreCase = true) && apkUrl.isEmpty()) {
                apkUrl = url
                apkName = name
            }
        }
        if (apkUrl.isEmpty()) return null
        val tag = root.optString("tag_name")
        val versionCode = versionCodeFromTag(tag)
        if (versionCode <= 0 && manifestUrl.isEmpty()) return null
        if (versionCode <= 0) return null
        return Release(
            versionCode = versionCode,
            versionName = root.optString("name").ifBlank { tag },
            notes = root.optString("body").trim(),
            apkUrl = apkUrl,
            apkName = apkName,
        )
    }

    fun githubManifestUrl(json: String): String? = githubAssetUrl(json, "update.json")

    fun githubApkUrl(json: String): String? {
        if (json.isBlank()) return null
        val root = runCatching { JSONObject(json) }.getOrNull() ?: return null
        val assets = root.optJSONArray("assets") ?: return null
        for (index in 0 until assets.length()) {
            val asset = assets.optJSONObject(index) ?: continue
            val name = asset.optString("name")
            val url = asset.optString("browser_download_url")
            if (name.endsWith(".apk", ignoreCase = true) && allowedUrl(url)) return url
        }
        return null
    }

    private fun githubAssetUrl(json: String, fileName: String): String? {
        if (json.isBlank()) return null
        val root = runCatching { JSONObject(json) }.getOrNull() ?: return null
        val assets = root.optJSONArray("assets") ?: return null
        for (index in 0 until assets.length()) {
            val asset = assets.optJSONObject(index) ?: continue
            val name = asset.optString("name")
            val url = asset.optString("browser_download_url")
            if (name.equals(fileName, ignoreCase = true) && allowedUrl(url)) return url
        }
        return null
    }

    fun parseLatestJson(json: String, requireApkUrl: Boolean = true): Release? {
        if (json.isBlank()) return null
        val root = runCatching { JSONObject(json) }.getOrNull() ?: return null
        val versionCode = root.optInt("versionCode", 0)
        val apkUrl = root.optString("apkUrl")
        if (versionCode <= 0) return null
        if (requireApkUrl && !allowedUrl(apkUrl)) return null
        if (apkUrl.isNotBlank() && !allowedUrl(apkUrl)) return null
        return Release(
            versionCode = versionCode,
            versionName = root.optString("versionName").ifBlank { versionCode.toString() },
            notes = root.optString("notes").trim(),
            apkUrl = apkUrl,
            apkName = apkUrl.substringAfterLast('/'),
        )
    }

    fun versionCodeFromTag(tag: String): Int {
        val trimmed = tag.trim().removePrefix("v").removePrefix("V")
        trimmed.toIntOrNull()?.let { return it }
        val head = trimmed.substringBefore('-').substringBefore('.')
        return head.toIntOrNull() ?: 0
    }

    fun allowedUrl(url: String): Boolean {
        val parsed = runCatching { URL(url) }.getOrNull() ?: return false
        if (!parsed.protocol.equals("https", ignoreCase = true)) return false
        val host = parsed.host.lowercase()
        return host == "github.com" ||
            host == "api.github.com" ||
            host == "raw.githubusercontent.com" ||
            host == "objects.githubusercontent.com" ||
            host.endsWith(".githubusercontent.com")
    }

    private fun verifyApk(context: Context, file: File, expectedVersionCode: Int): String? {
        val flags = PackageManager.GET_SIGNATURES
        val archive = context.packageManager.getPackageArchiveInfo(file.absolutePath, flags)
            ?: return "安装包无法识别"
        if (archive.packageName != context.packageName) return "安装包不是 LKDAHPlay"
        val installed = context.packageManager.getPackageInfo(context.packageName, flags)
        if (archive.versionCode <= installed.versionCode) return "安装包版本不高于当前版本"
        if (expectedVersionCode > 0 && archive.versionCode != expectedVersionCode) {
            return "安装包版本和 GitHub 说明不一致"
        }
        val remote = archive.signatures
        val local = installed.signatures
        if (remote == null || local == null || remote.size != local.size) return "安装包签名不一致"
        for (index in remote.indices) {
            if (!remote[index].toByteArray().contentEquals(local[index].toByteArray())) {
                return "安装包签名不一致"
            }
        }
        return null
    }

    private fun apkFile(context: Context): File {
        val directory = context.getExternalFilesDir("updates") ?: File(context.filesDir, "updates")
        return File(directory, "LKDAHPlay-update.apk")
    }

    private fun getText(url: String): String {
        val connection = open(url, readTimeoutMillis = 20_000)
        try {
            val code = connection.responseCode
            if (code == 404) throw IOException("GitHub 上还没有这个更新文件")
            if (code !in 200..299) throw IOException("GitHub 返回 HTTP $code")
            val stream = connection.inputStream
            val output = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(8_192)
            var total = 0
            while (true) {
                val count = stream.read(buffer)
                if (count < 0) break
                total += count
                if (total > MAXIMUM_JSON_BYTES) throw IOException("更新说明太大")
                output.write(buffer, 0, count)
            }
            return output.toString("UTF-8")
        } finally {
            connection.disconnect()
        }
    }

    private fun open(url: String, readTimeoutMillis: Int): HttpURLConnection {
        var current = url
        repeat(6) {
            requireAllowed(current)
            val connection = URL(current).openConnection() as HttpURLConnection
            if (connection is HttpsURLConnection) {
                connection.sslSocketFactory = sslFactory()
            }
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 15_000
            connection.readTimeout = readTimeoutMillis
            connection.useCaches = false
            connection.setRequestProperty("User-Agent", "LKDAHPlay")
            connection.setRequestProperty("Accept", "application/vnd.github+json, application/octet-stream, application/json")
            val code = connection.responseCode
            if (code in 300..399) {
                val location = connection.getHeaderField("Location")
                    ?: throw IOException("GitHub 跳转缺少地址")
                connection.disconnect()
                current = URL(URL(current), location).toString()
            } else {
                return connection
            }
        }
        throw IOException("GitHub 跳转次数太多")
    }

    private fun requireAllowed(url: String) {
        if (!allowedUrl(url)) throw IOException("更新地址不是 GitHub")
    }

    private fun sslFactory() = sslContext.socketFactory

    private val sslContext: SSLContext by lazy {
        val context = try {
            val provider = Class.forName("org.conscrypt.Conscrypt")
                .getMethod("newProvider")
                .invoke(null) as java.security.Provider
            SSLContext.getInstance("TLS", provider)
        } catch (error: Throwable) {
            Log.w(TAG, "conscrypt unavailable for GitHub TLS", error)
            SSLContext.getInstance("TLS")
        }
        context.apply { init(null, null, null) }
    }

    private const val TAG = "LKDAHPlay-Update"
    private const val MAXIMUM_JSON_BYTES = 256 * 1024
    private const val MAXIMUM_APK_BYTES = 80 * 1024 * 1024
}
