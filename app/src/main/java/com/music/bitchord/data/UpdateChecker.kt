package com.music.bitchord.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Request
import java.io.File

/**
 * Echo's own update check, against the official releases of its public repo.
 *
 * `releases/latest` is GitHub's newest non-prerelease, non-draft release, so
 * prereleases are never offered. No token: the repo is public and the check
 * is one anonymous request, at most once a day unless the user asks by hand.
 * Every failure is silent — an update check must never interrupt listening.
 */
object UpdateChecker {

    data class Update(val version: String, val apkUrl: String)

    sealed interface Result {
        data class Available(val update: Update) : Result
        data object UpToDate : Result
        data object Failed : Result
        /** The automatic check ran recently enough; nothing was asked. */
        data object Skipped : Result
    }

    private const val LATEST_URL =
        "https://api.github.com/repos/andrian219/Echo/releases/latest"
    // Release assets are named echo-<version>.apk; the old benchmark name is
    // still accepted so older releases remain updatable.
    private const val OLD_APK_ASSET = "app-dev-arm64-v8a-benchmark.apk"
    private const val PREFS = "echo_update"
    private const val KEY_LAST_CHECK = "last_check_ms"
    private const val DAY_MS = 24L * 60 * 60 * 1000

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun check(context: Context, force: Boolean = false): Result =
        withContext(Dispatchers.IO) {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val now = System.currentTimeMillis()
            if (!force && now - prefs.getLong(KEY_LAST_CHECK, 0L) < DAY_MS) {
                return@withContext Result.Skipped
            }
            // Recorded before the request, so a failing network is also
            // asked at most once a day.
            prefs.edit().putLong(KEY_LAST_CHECK, now).apply()
            runCatching {
                val request = Request.Builder()
                    .url(LATEST_URL)
                    .header("Accept", "application/vnd.github+json")
                    .build()
                Http.transportClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use Result.Failed
                    val body = response.body?.string() ?: return@use Result.Failed
                    val release = json.parseToJsonElement(body).jsonObject
                    if (release["prerelease"]?.jsonPrimitive?.content == "true" ||
                        release["draft"]?.jsonPrimitive?.content == "true"
                    ) {
                        return@use Result.UpToDate
                    }
                    val tag = release["tag_name"]?.jsonPrimitive?.content
                        ?: return@use Result.Failed
                    val latest = versionOf(tag) ?: return@use Result.Failed
                    val installed = installedVersion(context)
                    if (!isNewer(latest, installed)) return@use Result.UpToDate
                    val apkUrl = release["assets"]?.jsonArray
                        ?.map { it.jsonObject }
                        ?.firstOrNull { isApkAsset(it["name"]?.jsonPrimitive?.content, latest) }
                        ?.get("browser_download_url")?.jsonPrimitive?.content
                        ?: return@use Result.Failed
                    Result.Available(Update(latest, apkUrl))
                }
            }.getOrElse { Result.Failed }
        }

    /** Downloads [update]'s APK into the cache folder the FileProvider serves. */
    suspend fun download(
        context: Context,
        update: Update,
        onProgress: (Int) -> Unit,
    ): File? = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.cacheDir, "updates").apply { mkdirs() }
            val target = File(dir, "echo-${update.version}.apk")
            val request = Request.Builder().url(update.apkUrl).build()
            Http.transportClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val body = response.body ?: return@use null
                val total = body.contentLength()
                var done = 0L
                target.outputStream().use { out ->
                    body.byteStream().use { input ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            out.write(buffer, 0, read)
                            done += read
                            if (total > 0) onProgress((done * 100 / total).toInt())
                        }
                    }
                }
                if (total > 0 && done != total) null else target
            }
        }.getOrNull()
    }

    /** Whether Android will let Echo hand an APK to the installer. */
    fun canInstall(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            context.packageManager.canRequestPackageInstalls()

    /** The system screen where the user allows Echo to install updates. */
    fun installPermissionIntent(context: Context): Intent =
        Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}"),
        )

    /** Hands a downloaded APK to the Android installer. */
    fun install(context: Context, apk: File) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apk,
        )
        context.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    private fun installedVersion(context: Context): String =
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: "0"

    /** "echo-v1.41-beta.1" / "v1.3.5" / "1.41" → "1.41.0" style, else null. */
    internal fun versionOf(tag: String): String? {
        val match = Regex("""(\d+)\.(\d+)(?:\.(\d+))?""").find(tag) ?: return null
        val (major, minor, patch) = match.destructured
        return "$major.$minor.${patch.ifEmpty { "0" }}"
    }

    /** echo-1.41.apk and echo-1.41.0.apk both name the 1.41.0 release. */
    internal fun isApkAsset(name: String?, latest: String): Boolean =
        name == OLD_APK_ASSET ||
            (name != null && name.startsWith("echo-") && name.endsWith(".apk") &&
                versionOf(name) == latest)

    internal fun isNewer(latest: String, installed: String): Boolean {
        fun parts(version: String) =
            versionOf(version)?.split(".")?.map { it.toInt() } ?: listOf(0, 0, 0)
        val a = parts(latest)
        val b = parts(installed)
        for (i in 0..2) {
            if (a[i] != b[i]) return a[i] > b[i]
        }
        // Same numbers: the clean release supersedes its own beta, never the
        // other way round.
        return "-beta" in installed && "-beta" !in latest
    }
}
