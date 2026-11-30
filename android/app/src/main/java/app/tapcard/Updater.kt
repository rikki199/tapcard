package app.tapcard

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Updates the app from its GitHub releases. Each release publishes version.json next to the .apk:
 * {"versionCode": 11, "versionName": "2.0", "apk": "https://…/tapcard.apk"}
 * Call these from a background thread.
 */
object Updater {
    private const val INFO_URL = "https://github.com/rikki199/tapcard/releases/latest/download/version.json"

    class Info(val code: Long, val name: String, val apk: String)

    fun currentCode(ctx: Context): Long {
        val info = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
        return if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else @Suppress("DEPRECATION") info.versionCode.toLong()
    }

    /** The newest published version, or null if it can't be read (offline, GitHub down…). */
    fun latest(): Info? = runCatching {
        val j = JSONObject(open(INFO_URL).inputStream.use { it.readBytes() }.toString(Charsets.UTF_8))
        Info(j.getLong("versionCode"), j.optString("versionName"), j.getString("apk"))
    }.getOrNull()

    /** Downloads the .apk into the app's cache. onProgress gets 0–100. */
    fun download(ctx: Context, url: String, onProgress: (Int) -> Unit): File {
        val file = File(ctx.cacheDir, "tapcard-update.apk")
        val conn = open(url)
        val total = conn.contentLengthLong
        conn.inputStream.use { input ->
            file.outputStream().use { out ->
                val buf = ByteArray(64 * 1024)
                var done = 0L; var last = -1
                while (true) {
                    val n = input.read(buf); if (n < 0) break
                    out.write(buf, 0, n); done += n
                    if (total > 0) { val pct = (done * 100 / total).toInt(); if (pct != last) { last = pct; onProgress(pct) } }
                }
            }
        }
        return file
    }

    /**
     * Installs the downloaded .apk over this app. Android asks the person to confirm unless the app
     * itself installed the current version (Android 12+), in which case it can update quietly.
     * The result arrives in UpdateReceiver.
     */
    fun install(ctx: Context, file: File) {
        val installer = ctx.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(ctx.packageName)
            setSize(file.length())
            if (Build.VERSION.SDK_INT >= 31) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            session.openWrite("tapcard.apk", 0, file.length()).use { out ->
                file.inputStream().use { it.copyTo(out) }
                session.fsync(out)
            }
            val intent = Intent(ctx, UpdateReceiver::class.java).setPackage(ctx.packageName)
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
            session.commit(PendingIntent.getBroadcast(ctx, id, intent, flags).intentSender)
        }
    }

    private fun open(url: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = true
            connectTimeout = 15_000; readTimeout = 60_000
            setRequestProperty("User-Agent", "TapCard-Android")
            if (responseCode !in 200..299) throw IllegalStateException("HTTP $responseCode")
        }
}
