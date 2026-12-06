package com.dayflow.app.update

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

data class DayflowRelease(
    val versionCode: Long,
    val versionName: String,
    val minimumSupportedVersionCode: Long,
    val minSdk: Int,
    val apkName: String,
    val apkUrl: String,
    val sha256: String,
    val notes: String
)

sealed interface DayflowUpdateState {
    data object Idle : DayflowUpdateState
    data object Checking : DayflowUpdateState
    data object UpToDate : DayflowUpdateState
    data class Available(val release: DayflowRelease, val waitingForWifi: Boolean) : DayflowUpdateState
    data class Downloading(val release: DayflowRelease, val percent: Int) : DayflowUpdateState
    data class Ready(val release: DayflowRelease, val apk: File) : DayflowUpdateState
    data class Incompatible(val message: String) : DayflowUpdateState
    data class Failed(val message: String) : DayflowUpdateState
}

/**
 * GitHub Releases updater. APKs are downloaded only on unmetered Wi-Fi,
 * checked against the release SHA-256, then handed to Android's installer.
 */
object DayflowUpdateManager {
    private const val OWNER = "dhruvbhattacharjee009-creator"
    private const val REPO = "Dayflow-android"
    private const val API_LATEST = "https://api.github.com/repos/$OWNER/$REPO/releases/latest"
    private const val META_ASSET = "dayflow-update.json"
    private val mutex = Mutex()
    private val mutableState = MutableStateFlow<DayflowUpdateState>(DayflowUpdateState.Idle)
    val state: StateFlow<DayflowUpdateState> = mutableState

    suspend fun checkAndAutoDownload(context: Context) = mutex.withLock {
        mutableState.value = DayflowUpdateState.Checking
        try {
            val release = withContext(Dispatchers.IO) { fetchLatestRelease() }
            val packageInfo = if (Build.VERSION.SDK_INT >= 33) {
                context.packageManager.getPackageInfo(context.packageName, android.content.pm.PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
            val currentVersion = if (Build.VERSION.SDK_INT >= 28) packageInfo.longVersionCode else {
                @Suppress("DEPRECATION")
                packageInfo.versionCode.toLong()
            }
            if (release.versionCode <= currentVersion) {
                mutableState.value = DayflowUpdateState.UpToDate
                return@withLock
            }
            if (Build.VERSION.SDK_INT < release.minSdk) {
                mutableState.value = DayflowUpdateState.Incompatible(
                    "DAYFLOW ${release.versionName} requires Android API ${release.minSdk} or newer."
                )
                return@withLock
            }
            if (currentVersion < release.minimumSupportedVersionCode) {
                mutableState.value = DayflowUpdateState.Incompatible(
                    "This update requires version ${release.minimumSupportedVersionCode} or newer. Install the latest supported version first."
                )
                return@withLock
            }
            if (isWifiConnected(context)) {
                downloadAndVerify(context, release)
            } else {
                mutableState.value = DayflowUpdateState.Available(release, waitingForWifi = true)
            }
        } catch (error: Exception) {
            mutableState.value = DayflowUpdateState.Failed(
                error.message?.take(180) ?: "Couldn't check for updates. Try again later."
            )
        }
    }

    fun install(context: Context, apk: File) {
        if (!apk.exists() || !apk.isFile) {
            mutableState.value = DayflowUpdateState.Failed("The downloaded update is no longer available. Check for updates again.")
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            val settingsIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(settingsIntent)
            return
        }
        try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apk)
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(installIntent)
        } catch (error: Exception) {
            mutableState.value = DayflowUpdateState.Failed(error.message ?: "Android couldn't open the package installer.")
        }
    }

    private suspend fun downloadAndVerify(context: Context, release: DayflowRelease) = withContext(Dispatchers.IO) {
        mutableState.value = DayflowUpdateState.Downloading(release, 0)
        val folder = File(context.filesDir, "updates").apply { mkdirs() }
        val partial = File(folder, "${release.apkName}.part")
        val target = File(folder, release.apkName)
        try {
            val connection = (URL(release.apkUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 20_000
                readTimeout = 30_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "DAYFLOW-Android-Updater")
                setRequestProperty("Accept", "application/octet-stream")
            }
            connection.connect()
            if (connection.responseCode !in 200..299) throw IllegalStateException("Download server returned HTTP ${connection.responseCode}.")
            val total = connection.contentLengthLong
            connection.inputStream.use { input ->
                FileOutputStream(partial).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var received = 0L
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        output.write(buffer, 0, count)
                        received += count
                        val percent = if (total > 0) ((received * 100) / total).toInt().coerceIn(0, 99) else 0
                        mutableState.value = DayflowUpdateState.Downloading(release, percent)
                    }
                    output.fd.sync()
                }
            }
            connection.disconnect()
            val actualHash = sha256(partial)
            if (!actualHash.equals(release.sha256, ignoreCase = true)) {
                partial.delete()
                throw SecurityException("The update checksum didn't match. The file was discarded.")
            }
            if (target.exists()) target.delete()
            if (!partial.renameTo(target)) throw IllegalStateException("Couldn't save the verified update.")
            mutableState.value = DayflowUpdateState.Ready(release, target)
        } catch (error: Exception) {
            partial.delete()
            throw error
        }
    }

    private fun fetchLatestRelease(): DayflowRelease {
        val api = getJson(API_LATEST)
        if (api.optBoolean("draft", true) || api.optBoolean("prerelease", true)) {
            throw IllegalStateException("No stable DAYFLOW release is available yet.")
        }
        val assets = api.optJSONArray("assets") ?: throw IllegalStateException("The GitHub release has no assets.")
        var metadataUrl: String? = null
        val assetUrls = mutableMapOf<String, String>()
        for (index in 0 until assets.length()) {
            val asset = assets.getJSONObject(index)
            val name = asset.optString("name")
            val url = asset.optString("browser_download_url")
            if (name.isNotBlank() && url.startsWith("https://github.com/")) assetUrls[name] = url
            if (name == META_ASSET && url.startsWith("https://github.com/")) metadataUrl = url
        }
        val metadataLink = metadataUrl ?: throw IllegalStateException("The release is missing $META_ASSET.")
        val meta = getJson(metadataLink)
        val apkName = meta.optString("apkAsset")
        val apkUrl = assetUrls[apkName] ?: throw IllegalStateException("The release APK asset wasn't found.")
        val hash = meta.optString("sha256").lowercase()
        if (!hash.matches(Regex("[a-f0-9]{64}"))) throw IllegalStateException("The release checksum is missing or invalid.")
        val versionCode = meta.getLong("versionCode")
        val versionName = meta.getString("versionName")
        if (versionCode <= 0 || versionName.isBlank() || !apkName.endsWith(".apk", true)) {
            throw IllegalStateException("The release metadata is invalid.")
        }
        return DayflowRelease(
            versionCode = versionCode,
            versionName = versionName,
            minimumSupportedVersionCode = meta.optLong("minimumSupportedVersionCode", 1),
            minSdk = meta.optInt("minSdk", 26),
            apkName = apkName,
            apkUrl = apkUrl,
            sha256 = hash,
            notes = meta.optString("releaseNotes").ifBlank {
                api.optString("body").ifBlank { "A new DAYFLOW version is available." }
            }
        )
    }

    private fun getJson(address: String): JSONObject {
        require(address.startsWith("https://")) { "Only secure HTTPS update sources are allowed." }
        val connection = (URL(address).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 20_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            setRequestProperty("User-Agent", "DAYFLOW-Android-Updater")
        }
        try {
            if (connection.responseCode == 404) throw IllegalStateException("No stable DAYFLOW release has been published yet.")
            if (connection.responseCode !in 200..299) throw IllegalStateException("GitHub returned HTTP ${connection.responseCode}.")
            return JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
        } finally {
            connection.disconnect()
        }
    }

    private fun isWifiConnected(context: Context): Boolean {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = manager.activeNetwork ?: return false
        val capabilities = manager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
