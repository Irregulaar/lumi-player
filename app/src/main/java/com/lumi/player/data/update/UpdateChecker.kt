package com.lumi.player.data.update

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Una versión publicada de Lumi tal como aparece en `latest.json` del
 * repositorio. `versionCode` decide si hay actualización; las URL de los APK
 * se eligen según la ABI del teléfono y se verifican con su SHA-256.
 */
data class UpdateInfo(
    val versionCode: Long,
    val versionName: String,
    val notes: String,
    val apkArm64Url: String,
    val apkArmv7Url: String,
    val sha256Arm64: String,
    val sha256Armv7: String,
    val minVersionCode: Long = 0,
)

/**
 * Consulta el manifiesto de actualizaciones publicado en GitHub.
 * Cualquier fallo (sin red, JSON roto, campos vacíos) devuelve null: nunca
 * lanza y nunca interrumpe el arranque de la app.
 */
object UpdateChecker {
    const val LATEST_URL =
        "https://raw.githubusercontent.com/Irregulaar/lumi-player/main/latest.json"

    suspend fun fetchLatest(): UpdateInfo? = withContext(Dispatchers.IO) {
        runCatching {
            val conn = (URL(LATEST_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 15_000
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Cache-Control", "no-cache")
            }
            try {
                if (conn.responseCode !in 200..299) return@runCatching null
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                if (body.isBlank()) return@runCatching null
                val json = JSONObject(body)
                val code = json.optLong("versionCode", 0L)
                val name = json.optString("versionName", "").trim()
                if (code <= 0L || name.isBlank()) return@runCatching null
                UpdateInfo(
                    versionCode = code,
                    versionName = name,
                    notes = json.optString("notes", ""),
                    apkArm64Url = json.optString("apkArm64Url", "").trim(),
                    apkArmv7Url = json.optString("apkArmv7Url", "").trim(),
                    sha256Arm64 = json.optString("sha256Arm64", "").trim(),
                    sha256Armv7 = json.optString("sha256Armv7", "").trim(),
                    minVersionCode = json.optLong("minVersionCode", 0L),
                )
            } finally {
                runCatching { conn.disconnect() }
            }
        }.getOrNull()
    }

    /**
     * URL del APK + SHA-256 esperado para la ABI principal del teléfono.
     * ARM64 si la primera ABI soportada lo es; si no, ARMv7.
     */
    fun pickApk(info: UpdateInfo): Pair<String, String>? {
        val abi = Build.SUPPORTED_ABIS.firstOrNull().orEmpty()
        return if (abi.startsWith("arm64")) {
            info.apkArm64Url.takeIf { it.isNotBlank() }?.let { it to info.sha256Arm64 }
        } else {
            info.apkArmv7Url.takeIf { it.isNotBlank() }?.let { it to info.sha256Armv7 }
        }
    }

    fun isNewer(info: UpdateInfo, currentCode: Long): Boolean =
        info.versionCode > currentCode
}

/**
 * Descarga del APK con el DownloadManager del sistema: progreso en la barra de
 * notificaciones y descarga que sobrevive a cerrar Lumi.
 */
object UpdateDownloader {
    const val FILE_NAME = "Lumi-update.apk"

    fun enqueue(context: Context, url: String): Long {
        val request = DownloadManager.Request(Uri.parse(url))
            .setTitle("Lumi update")
            .setMimeType("application/vnd.android.package-archive")
            .setDestinationInExternalPublicDir(
                Environment.DIRECTORY_DOWNLOADS,
                FILE_NAME,
            )
            .setNotificationVisibility(
                DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED,
            )
        val manager =
            context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        return manager.enqueue(request)
    }

    /** SHA-256 hex en minúsculas, leyendo el archivo por bloques. */
    fun sha256Of(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { byte ->
            (byte.toInt() and 0xFF).toString(16).padStart(2, '0')
        }
    }
}

/**
 * Lanza el instalador del sistema. El APK viene de DownloadManager (un
 * `content://` de su proveedor), de ahí el permiso de lectura en el Intent.
 */
object UpdateInstaller {
    fun installIntent(context: Context, uri: Uri): Intent =
        Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)

    /** Android 8+ exige permiso explícito por app para instalar APK. */
    fun canInstall(context: Context): Boolean = runCatching {
        if (Build.VERSION.SDK_INT < 26) {
            true
        } else {
            context.packageManager.canRequestPackageInstalls()
        }
    }.getOrDefault(false)

    fun installPermissionIntent(context: Context): Intent =
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES)
            .setData(Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}
