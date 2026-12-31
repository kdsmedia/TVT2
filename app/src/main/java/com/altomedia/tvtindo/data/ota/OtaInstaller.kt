package com.altomedia.tvtindo.data.ota

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File

/**
 * Mengunduh APK pembaruan ke penyimpanan aplikasi (tanpa izin storage) lalu
 * membuka pemasang sistem. Pemasangan senyap hanya tersedia untuk device owner,
 * jadi pengguna tetap mengonfirmasi lewat dialog bawaan Android.
 */
object OtaInstaller {

    private const val APK_NAME = "tvt-update.apk"
    private const val APK_MIME = "application/vnd.android.package-archive"

    fun enqueueDownload(context: Context, apkUrl: String): Long {
        downloadedApk(context)?.delete()
        val request = DownloadManager.Request(Uri.parse(apkUrl))
            .setTitle("TVT Launcher")
            .setDescription("Mengunduh pembaruan")
            .setMimeType(APK_MIME)
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, APK_NAME)

        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        return manager.enqueue(request)
    }

    fun downloadedApk(context: Context): File? =
        context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?.let { File(it, APK_NAME) }
            ?.takeIf { it.exists() }

    /** Versi APK yang sudah terunduh, dibaca dari manifes APK itu sendiri. */
    fun downloadedApkVersion(context: Context): String? {
        val apk = downloadedApk(context) ?: return null
        @Suppress("DEPRECATION")
        return context.packageManager.getPackageArchiveInfo(apk.absolutePath, 0)?.versionName
    }

    fun clearDownload(context: Context) {
        downloadedApk(context)?.delete()
    }

    fun canInstallPackages(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            context.packageManager.canRequestPackageInstalls()

    fun unknownSourcesSettingsIntent(context: Context): Intent =
        Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        )

    fun install(context: Context, apk: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apk)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, APK_MIME)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
