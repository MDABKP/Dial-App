package com.mydialer.app.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class UpdateInfo(
    val version: String,
    val notes: String,
    val assetName: String,
    val downloadUrl: String,
    val apiUrl: String,
    val size: Long,
)

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data class UpToDate(val manual: Boolean) : UpdateState
    data class Available(val info: UpdateInfo, val manual: Boolean) : UpdateState
    data class Downloading(val info: UpdateInfo, val progress: Float) : UpdateState
    data class Ready(val info: UpdateInfo, val file: File) : UpdateState
    data class Failed(val message: String, val show: Boolean) : UpdateState
}

/** Looks at the latest GitHub Release of the app's repository and installs its APK. */
object UpdateChecker {

    /** Blocking. Returns null if the latest release has no APK attached. */
    fun fetchLatest(repo: String, token: String): UpdateInfo? {
        if (!repo.matches(Regex("[\\w.-]+/[\\w.-]+"))) {
            throw IOException("Repository must look like owner/name")
        }
        val conn = open("https://api.github.com/repos/$repo/releases/latest", token, "application/vnd.github+json")
        val text = try {
            conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
        val json = JSONObject(text)
        val tag = json.optString("tag_name")
        val assets = json.optJSONArray("assets") ?: return null
        for (i in 0 until assets.length()) {
            val a = assets.getJSONObject(i)
            val name = a.optString("name")
            if (name.endsWith(".apk", ignoreCase = true)) {
                return UpdateInfo(
                    version = tag.removePrefix("v"),
                    notes = json.optString("body"),
                    assetName = name,
                    downloadUrl = a.optString("browser_download_url"),
                    apiUrl = a.optString("url"),
                    size = a.optLong("size"),
                )
            }
        }
        return null
    }

    fun isNewer(remote: String, local: String): Boolean {
        val r = parts(remote)
        val l = parts(local)
        for (i in 0 until maxOf(r.size, l.size)) {
            val a = r.getOrElse(i) { 0 }
            val b = l.getOrElse(i) { 0 }
            if (a != b) return a > b
        }
        return false
    }

    private fun parts(v: String): List<Int> =
        v.removePrefix("v").split('.', '-', '_').map { it.toIntOrNull() ?: 0 }

    suspend fun download(
        context: Context,
        info: UpdateInfo,
        token: String,
        onProgress: (Float) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val file = File(dir, "Dialer-${info.version}.apk")

        // Private repositories need the API asset URL plus the token; public ones use the plain link.
        val url = if (token.isNotBlank() && info.apiUrl.isNotBlank()) info.apiUrl else info.downloadUrl
        val conn = open(url, token, "application/octet-stream")
        try {
            val total = conn.contentLengthLong.takeIf { it > 0 } ?: info.size
            conn.inputStream.use { input ->
                file.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    var done = 0L
                    var reported = 0f
                    while (true) {
                        ensureActive()
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        done += n
                        if (total > 0) {
                            val p = (done.toFloat() / total).coerceAtMost(1f)
                            if (p - reported >= 0.01f) {
                                reported = p
                                onProgress(p)
                            }
                        }
                    }
                }
            }
        } finally {
            conn.disconnect()
        }
        if (file.length() < 100_000) throw IOException("Downloaded file is too small")
        file
    }

    /** Returns false if the user first has to allow "Install unknown apps" for this app. */
    fun install(context: Context, file: File): Boolean {
        if (!context.packageManager.canRequestPackageInstalls()) {
            val settings = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(settings) }
            return false
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        return true
    }

    /** Follows redirects by hand so the token is only ever sent to api.github.com. */
    private fun open(url: String, token: String, accept: String): HttpURLConnection {
        var current = URL(url)
        repeat(6) {
            val c = current.openConnection() as HttpURLConnection
            c.instanceFollowRedirects = false
            c.connectTimeout = 15_000
            c.readTimeout = 30_000
            c.setRequestProperty("Accept", accept)
            c.setRequestProperty("User-Agent", "Dialer-App")
            if (token.isNotBlank() && current.host == "api.github.com") {
                c.setRequestProperty("Authorization", "Bearer $token")
            }
            val code = c.responseCode
            if (code in 300..399) {
                val location = c.getHeaderField("Location")
                c.disconnect()
                if (location.isNullOrBlank()) throw IOException("Bad redirect from server")
                current = URL(current, location)
            } else if (code in 200..299) {
                return c
            } else {
                c.disconnect()
                if ((code == 404 || code == 401 || code == 403) && token.isBlank()) {
                    throw IOException(
                        "Release not found (HTTP $code). If the repository is private, add an access token in Settings > Updates.",
                    )
                }
                throw IOException("GitHub answered HTTP $code")
            }
        }
        throw IOException("Too many redirects")
    }
}
