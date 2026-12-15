package com.example.data

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import java.net.URI

sealed interface GitHubApkDownloadStatus {
    val downloadId: Long?

    data object Idle : GitHubApkDownloadStatus {
        override val downloadId: Long? = null
    }

    data class Waiting(
        override val downloadId: Long,
        val message: String
    ) : GitHubApkDownloadStatus

    data class Downloading(
        override val downloadId: Long,
        val progressFraction: Float
    ) : GitHubApkDownloadStatus

    data class Downloaded(override val downloadId: Long) : GitHubApkDownloadStatus

    data class Failed(
        override val downloadId: Long?,
        val message: String
    ) : GitHubApkDownloadStatus
}

sealed interface GitHubApkInstallResult {
    data object Started : GitHubApkInstallResult
    data object PermissionRequired : GitHubApkInstallResult
    data class Failed(val message: String) : GitHubApkInstallResult
}

class GitHubApkDownloader(context: Context) {
    private val appContext = context.applicationContext
    private val downloadManager =
        appContext.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
    private val preferences = appContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    fun currentStatus(): GitHubApkDownloadStatus {
        val downloadId = preferences.getLong(KEY_DOWNLOAD_ID, INVALID_DOWNLOAD_ID)
        return if (downloadId == INVALID_DOWNLOAD_ID) {
            GitHubApkDownloadStatus.Idle
        } else {
            queryStatus(downloadId)
        }
    }

    fun statusForRelease(tagName: String): GitHubApkDownloadStatus {
        return if (preferences.getString(KEY_RELEASE_TAG, null) == tagName) {
            currentStatus()
        } else {
            GitHubApkDownloadStatus.Idle
        }
    }

    fun startDownload(
        release: GitHubReleaseInfo,
        wifiOnly: Boolean
    ): GitHubApkDownloadStatus {
        val downloadUrl = release.apkDownloadUrl
            ?: return GitHubApkDownloadStatus.Failed(null, "Esta release não contém um APK.")
        if (!isTrustedGitHubApkUrl(downloadUrl)) {
            return GitHubApkDownloadStatus.Failed(null, "O link do APK da release não é válido.")
        }
        val manager = downloadManager
            ?: return GitHubApkDownloadStatus.Failed(null, "O serviço de download do Android está indisponível.")

        val existingTag = preferences.getString(KEY_RELEASE_TAG, null)
        val existingId = preferences.getLong(KEY_DOWNLOAD_ID, INVALID_DOWNLOAD_ID)
        if (existingTag == release.tagName && existingId != INVALID_DOWNLOAD_ID) {
            val existingStatus = queryStatus(existingId)
            val settingsUnchanged = preferences.getBoolean(KEY_WIFI_ONLY, wifiOnly) == wifiOnly
            if (existingStatus is GitHubApkDownloadStatus.Downloaded) {
                return existingStatus
            }
            if (existingStatus !is GitHubApkDownloadStatus.Failed && settingsUnchanged) {
                return existingStatus
            }
            manager.remove(existingId)
        }

        val fileName = safeApkFileName(release.apkFileName, release.tagName)
        val request = DownloadManager.Request(Uri.parse(downloadUrl))
            .setTitle(release.releaseName)
            .setDescription("Baixando atualização do Treinando Bem")
            .setMimeType(APK_MIME_TYPE)
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setAllowedOverMetered(!wifiOnly)
            .setAllowedOverRoaming(false)
            .setDestinationInExternalFilesDir(
                appContext,
                Environment.DIRECTORY_DOWNLOADS,
                fileName
            )

        val downloadId = manager.enqueue(request)
        preferences.edit()
            .putString(KEY_RELEASE_TAG, release.tagName)
            .putLong(KEY_DOWNLOAD_ID, downloadId)
            .putBoolean(KEY_WIFI_ONLY, wifiOnly)
            .apply()
        return queryStatus(downloadId)
    }

    fun queryStatus(downloadId: Long): GitHubApkDownloadStatus {
        val manager = downloadManager
            ?: return GitHubApkDownloadStatus.Failed(downloadId, "O serviço de download do Android está indisponível.")
        val cursor = manager.query(DownloadManager.Query().setFilterById(downloadId))
            ?: return GitHubApkDownloadStatus.Failed(downloadId, "Não foi possível consultar o download do APK.")

        cursor.use {
            if (!it.moveToFirst()) {
                return GitHubApkDownloadStatus.Failed(downloadId, "O download do APK não foi encontrado.")
            }

            return when (it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))) {
                DownloadManager.STATUS_PENDING -> GitHubApkDownloadStatus.Waiting(downloadId, "Download na fila...")
                DownloadManager.STATUS_PAUSED -> GitHubApkDownloadStatus.Waiting(
                    downloadId,
                    pausedDownloadMessage(it)
                )
                DownloadManager.STATUS_RUNNING -> {
                    val downloaded = it.getLong(it.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                    val total = it.getLong(it.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                    GitHubApkDownloadStatus.Downloading(
                        downloadId,
                        if (total > 0L) (downloaded.toFloat() / total).coerceIn(0f, 1f) else 0f
                    )
                }
                DownloadManager.STATUS_SUCCESSFUL -> GitHubApkDownloadStatus.Downloaded(downloadId)
                DownloadManager.STATUS_FAILED -> {
                    val reason = it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON))
                    GitHubApkDownloadStatus.Failed(downloadId, "Falha ao baixar o APK (código $reason).")
                }
                else -> GitHubApkDownloadStatus.Failed(downloadId, "O download do APK retornou um estado desconhecido.")
            }
        }
    }

    fun install(downloadId: Long): GitHubApkInstallResult {
        val manager = downloadManager
            ?: return GitHubApkInstallResult.Failed("O serviço de download do Android está indisponível.")
        if (queryStatus(downloadId) !is GitHubApkDownloadStatus.Downloaded) {
            return GitHubApkInstallResult.Failed("O APK ainda não terminou de baixar.")
        }
        val apkUri = manager.getUriForDownloadedFile(downloadId)
            ?: return GitHubApkInstallResult.Failed("Não foi possível abrir o APK baixado.")

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !appContext.packageManager.canRequestPackageInstalls()
        ) {
            val permissionIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${appContext.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return try {
                appContext.startActivity(permissionIntent)
                GitHubApkInstallResult.PermissionRequired
            } catch (_: android.content.ActivityNotFoundException) {
                GitHubApkInstallResult.Failed("Não foi possível abrir as configurações de instalação de APKs.")
            }
        }

        val installIntent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(apkUri, APK_MIME_TYPE)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            appContext.startActivity(installIntent)
            GitHubApkInstallResult.Started
        } catch (_: android.content.ActivityNotFoundException) {
            GitHubApkInstallResult.Failed("Nenhum instalador de pacotes está disponível neste dispositivo.")
        } catch (_: SecurityException) {
            GitHubApkInstallResult.Failed("O Android não permitiu abrir o instalador do APK.")
        }
    }

    private fun pausedDownloadMessage(cursor: Cursor): String {
        val reason = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON))
        return when (reason) {
            DownloadManager.PAUSED_QUEUED_FOR_WIFI -> "Aguardando conexão Wi-Fi..."
            DownloadManager.PAUSED_WAITING_FOR_NETWORK -> "Aguardando conexão com a internet..."
            else -> "Download pausado pelo Android..."
        }
    }

    private fun safeApkFileName(assetName: String?, tagName: String): String {
        val fallbackTag = tagName.replace(Regex("[^A-Za-z0-9._-]"), "_").take(80)
        val candidate = (assetName ?: "treinando-bem-$fallbackTag.apk")
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .take(120)
        return candidate.takeIf { it.length > 4 && it.endsWith(".apk", ignoreCase = true) }
            ?: "treinando-bem-$fallbackTag.apk"
    }

    private companion object {
        const val PREFERENCES_NAME = "github_apk_download"
        const val KEY_RELEASE_TAG = "release_tag"
        const val KEY_DOWNLOAD_ID = "download_id"
        const val KEY_WIFI_ONLY = "wifi_only"
        const val INVALID_DOWNLOAD_ID = -1L
        const val APK_MIME_TYPE = "application/vnd.android.package-archive"
    }
}

internal fun isTrustedGitHubApkUrl(url: String): Boolean {
    val uri = try {
        URI(url)
    } catch (_: java.net.URISyntaxException) {
        return false
    }
    val path = uri.path ?: return false
    return uri.scheme.equals("https", ignoreCase = true) &&
        uri.host.equals("github.com", ignoreCase = true) &&
        uri.userInfo == null &&
        (uri.port == -1 || uri.port == 443) &&
        uri.fragment == null &&
        uri.query == null &&
        path.startsWith("/rafaelkamp/CI-Treinando-Bem-/releases/download/") &&
        path.endsWith(".apk", ignoreCase = true)
}
