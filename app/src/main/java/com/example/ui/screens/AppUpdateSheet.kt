package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.AutoUpdateSettings
import com.example.data.GitHubApkDownloadStatus
import com.example.data.GITHUB_OWNER
import com.example.data.GITHUB_REPO
import com.example.data.GITHUB_REPO_URL
import com.example.data.GitHubUpdateStatus
import com.example.data.PlayUpdateStatus
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberKinetic
import com.example.ui.theme.CobaltAccent
import com.example.ui.theme.EmeraldPrimary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AppUpdateBanner(
    playStatus: PlayUpdateStatus,
    githubStatus: GitHubUpdateStatus,
    githubApkDownloadStatus: GitHubApkDownloadStatus,
    dismissedVersionCode: Int,
    dismissedReleaseTag: String,
    onCheckOrOpenSheet: () -> Unit,
    onDownloadGitHubUpdate: () -> Unit,
    onInstallGitHubUpdate: () -> Unit,
    onInstallPlayDownloaded: () -> Unit,
    onStartPlayUpdate: (PlayUpdateStatus.Available) -> Unit,
    onDismiss: (Int) -> Unit,
    onDismissGitHub: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    when {
        playStatus is PlayUpdateStatus.Downloaded -> {
            Surface(
                color = EmeraldPrimary.copy(alpha = 0.14f),
                modifier = modifier
                    .fillMaxWidth()
                    .testTag("update_downloaded_banner")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SystemUpdate,
                            contentDescription = null,
                            tint = EmeraldPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Atualização baixada! Será instalada ao sair ou reinicie agora.",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = onInstallPlayDownloaded,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                        modifier = Modifier.testTag("complete_play_update_button")
                    ) {
                        Text("Reiniciar", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        playStatus is PlayUpdateStatus.Downloading -> {
            val pct = (playStatus.progressFraction * 100).toInt().coerceIn(0, 100)
            Surface(
                color = CobaltAccent.copy(alpha = 0.12f),
                modifier = modifier
                    .fillMaxWidth()
                    .testTag("update_downloading_banner")
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Baixando nova atualização automaticamente ($pct%)...",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = CobaltAccent,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        TextButton(
                            onClick = onCheckOrOpenSheet,
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                        ) {
                            Text("Detalhes", maxLines = 1)
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { playStatus.progressFraction },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        playStatus is PlayUpdateStatus.Available &&
            (playStatus.isHighPriority || dismissedVersionCode < playStatus.availableVersionCode) -> {
            Surface(
                color = EmeraldPrimary.copy(alpha = 0.14f),
                modifier = modifier
                    .fillMaxWidth()
                    .testTag("play_update_available_banner")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.NewReleases,
                            contentDescription = null,
                            tint = EmeraldPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Nova atualização detectada automaticamente!",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(
                            onClick = { onStartPlayUpdate(playStatus) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text("Atualizar", maxLines = 1)
                        }
                        if (!playStatus.isHighPriority) {
                            IconButton(
                                onClick = { onDismiss(playStatus.availableVersionCode) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Dispensar aviso",
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
        githubStatus is GitHubUpdateStatus.UpdateAvailable &&
            dismissedReleaseTag != githubStatus.release.tagName -> {
            val release = githubStatus.release
            val targetUrl = release.apkDownloadUrl ?: release.htmlUrl
            val downloadAction = when (githubApkDownloadStatus) {
                is GitHubApkDownloadStatus.Downloaded -> onInstallGitHubUpdate
                is GitHubApkDownloadStatus.Waiting,
                is GitHubApkDownloadStatus.Downloading -> onCheckOrOpenSheet
                else -> if (release.apkDownloadUrl != null) {
                    onDownloadGitHubUpdate
                } else {
                    { openExternalUrl(context, targetUrl) }
                }
            }
            val downloadLabel = when (val status = githubApkDownloadStatus) {
                is GitHubApkDownloadStatus.Waiting -> "Aguardando download"
                is GitHubApkDownloadStatus.Downloading ->
                    "Baixando ${(status.progressFraction * 100).toInt().coerceIn(0, 100)}%"
                is GitHubApkDownloadStatus.Downloaded -> "Instalar"
                is GitHubApkDownloadStatus.Failed -> "Tentar novamente"
                GitHubApkDownloadStatus.Idle ->
                    if (release.apkDownloadUrl != null) "Baixar APK" else "Abrir"
            }
            Surface(
                color = EmeraldPrimary.copy(alpha = 0.14f),
                modifier = modifier
                    .fillMaxWidth()
                    .testTag("github_update_available_banner")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.NewReleases,
                            contentDescription = null,
                            tint = EmeraldPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Nova build ${githubStatus.versionBadge} disponível no GitHub!",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Button(
                            onClick = downloadAction,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                            modifier = Modifier.testTag("banner_download_github_apk_button")
                        ) {
                            Text(
                                text = downloadLabel,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1
                            )
                        }
                        IconButton(
                            onClick = { onDismissGitHub(release.tagName) },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Dispensar aviso",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppUpdateSheet(
    settings: AutoUpdateSettings,
    playStatus: PlayUpdateStatus,
    githubStatus: GitHubUpdateStatus,
    githubApkDownloadStatus: GitHubApkDownloadStatus,
    installedFromPlayStore: Boolean,
    onToggleAutoUpdate: (Boolean) -> Unit,
    onToggleWifiOnly: (Boolean) -> Unit,
    onCheckNow: () -> Unit,
    onStartPlayUpdate: (PlayUpdateStatus.Available) -> Unit,
    onCompletePlayUpdate: () -> Unit,
    onDownloadGitHubUpdate: () -> Unit,
    onInstallGitHubUpdate: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val installedVersionName = BuildConfig.VERSION_NAME
    val installedVersionCode = BuildConfig.VERSION_CODE
    val hasPlayUpdate = playStatus is PlayUpdateStatus.Available ||
        playStatus is PlayUpdateStatus.Downloaded ||
        playStatus is PlayUpdateStatus.Downloading
    val hasGitHubUpdate = !installedFromPlayStore && githubStatus is GitHubUpdateStatus.UpdateAvailable
    val hasAnyUpdate = hasPlayUpdate || hasGitHubUpdate

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = Modifier.testTag("app_update_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(EmeraldPrimary.copy(alpha = 0.14f))
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Autorenew,
                            contentDescription = null,
                            tint = EmeraldPrimary
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Atualização Automática",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Versão instalada: $installedVersionName (build $installedVersionCode)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                StatusPill(
                    label = when {
                        hasAnyUpdate -> "Nova build"
                        installedFromPlayStore -> "Google Play"
                        else -> "GitHub Releases"
                    },
                    containerColor = if (hasAnyUpdate) {
                        AmberKinetic.copy(alpha = 0.16f)
                    } else {
                        EmeraldPrimary.copy(alpha = 0.14f)
                    },
                    contentColor = if (hasAnyUpdate) AmberKinetic else EmeraldPrimary
                )
            }

            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                ),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (installedFromPlayStore) {
                        when (playStatus) {
                            is PlayUpdateStatus.Downloaded -> {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = EmeraldPrimary)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Nova atualização pronta para instalar!",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = "O download automático já foi concluído. Será instalada ao fechar o app ou imediatamente ao reiniciar abaixo.",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Button(
                                    onClick = onCompletePlayUpdate,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("sheet_complete_update_button")
                                ) {
                                    Text("Reiniciar e Aplicar Agora")
                                }
                            }

                            is PlayUpdateStatus.Downloading -> {
                                val pct = (playStatus.progressFraction * 100).toInt().coerceIn(0, 100)
                                Text(
                                    text = "Baixando atualização automática ($pct%)...",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                LinearProgressIndicator(
                                    progress = { playStatus.progressFraction },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            is PlayUpdateStatus.Available -> {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.CloudDownload, contentDescription = null, tint = EmeraldPrimary)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Nova versão detectada (build ${playStatus.availableVersionCode})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Button(
                                    onClick = { onStartPlayUpdate(playStatus) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("sheet_start_play_update_button")
                                ) {
                                    Icon(Icons.Filled.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Baixar e Atualizar Agora")
                                }
                            }

                            else -> {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = if (settings.autoUpdateEnabled) Icons.Filled.Sync else Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = EmeraldPrimary
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = when (playStatus) {
                                            is PlayUpdateStatus.Checking -> "Verificando novas alterações..."
                                            else -> "Seu aplicativo está atualizado!"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                val statusSubtitle = buildString {
                                    append("Sempre que uma nova compilação for publicada na Google Play, o aplicativo verifica, baixa e aplica a atualização automaticamente. ")
                                    if (settings.lastCheckedAtMillis > 0L) {
                                        val fmt = SimpleDateFormat("dd/MM/yyyy 'às' HH:mm", Locale("pt", "BR"))
                                        append("Última verificação: ${fmt.format(Date(settings.lastCheckedAtMillis))}.")
                                    }
                                }
                                Text(
                                    text = statusSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        when (githubStatus) {
                            is GitHubUpdateStatus.UpdateAvailable -> {
                                val release = githubStatus.release
                                val downloadTarget = release.apkDownloadUrl ?: release.htmlUrl
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.CloudDownload, contentDescription = null, tint = EmeraldPrimary)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Nova build disponível: ${release.releaseName}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                if (release.notes.isNotBlank()) {
                                    Text(
                                        text = release.notes.take(260),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                when {
                                    release.apkDownloadUrl == null -> {
                                        Button(
                                            onClick = { openExternalUrl(context, downloadTarget) },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("download_github_apk_button")
                                        ) {
                                            Icon(Icons.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text("Abrir Release no GitHub")
                                        }
                                    }

                                    githubApkDownloadStatus is GitHubApkDownloadStatus.Waiting -> {
                                        Text(
                                            text = githubApkDownloadStatus.message,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    githubApkDownloadStatus is GitHubApkDownloadStatus.Downloading -> {
                                        val pct = (githubApkDownloadStatus.progressFraction * 100).toInt().coerceIn(0, 100)
                                        Text(
                                            text = "Baixando APK automaticamente ($pct%)...",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        LinearProgressIndicator(
                                            progress = { githubApkDownloadStatus.progressFraction },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }

                                    githubApkDownloadStatus is GitHubApkDownloadStatus.Downloaded -> {
                                        Text(
                                            text = "APK baixado. O Android solicitará confirmação para instalar.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Button(
                                            onClick = onInstallGitHubUpdate,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("install_github_apk_button")
                                        ) {
                                            Icon(Icons.Filled.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text("Instalar atualização")
                                        }
                                    }

                                    githubApkDownloadStatus is GitHubApkDownloadStatus.Failed -> {
                                        Text(
                                            text = githubApkDownloadStatus.message,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                        Button(
                                            onClick = onDownloadGitHubUpdate,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("download_github_apk_button")
                                        ) {
                                            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text("Tentar baixar novamente")
                                        }
                                    }

                                    else -> {
                                        Button(
                                            onClick = onDownloadGitHubUpdate,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("download_github_apk_button")
                                        ) {
                                            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text("Baixar APK (${release.tagName})")
                                        }
                                    }
                                }
                                OutlinedButton(
                                    onClick = { openExternalUrl(context, release.htmlUrl) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Ver página da Release")
                                }
                            }

                            is GitHubUpdateStatus.Checking -> {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Sync, contentDescription = null, tint = CobaltAccent)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Verificando novas builds no GitHub...",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Text(
                                    text = "Consultando $GITHUB_OWNER/$GITHUB_REPO para novas compilações APK.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            is GitHubUpdateStatus.Error -> {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Info, contentDescription = null, tint = AmberKinetic)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Falha ao consultar GitHub",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Text(
                                    text = githubStatus.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            else -> {
                                val latestTag = (githubStatus as? GitHubUpdateStatus.UpToDate)?.latestTag
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = EmeraldPrimary
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (latestTag != null) {
                                            "Aplicativo atualizado ($latestTag)"
                                        } else {
                                            "Conectado ao repositório GitHub"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                val statusSubtitle = buildString {
                                    append("O aplicativo verifica novas Releases do GitHub e baixa o APK automaticamente quando a atualização automática está ativa. A instalação depende da confirmação do Android. ")
                                    if (settings.lastCheckedAtMillis > 0L) {
                                        val fmt = SimpleDateFormat("dd/MM/yyyy 'às' HH:mm", Locale("pt", "BR"))
                                        append("Última verificação: ${fmt.format(Date(settings.lastCheckedAtMillis))}.")
                                    }
                                }
                                Text(
                                    text = statusSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedButton(
                                    onClick = { openExternalUrl(context, "$GITHUB_REPO_URL/releases") },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("open_github_releases_button")
                                ) {
                                    Icon(Icons.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Abrir Releases no GitHub")
                                }
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = onCheckNow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("check_updates_now_button")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Verificar agora")
                    }
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Autorenew,
                                contentDescription = null,
                                tint = EmeraldPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Atualizar automaticamente",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Recebe, baixa e instala novas alterações do aplicativo automaticamente em segundo plano.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = settings.autoUpdateEnabled,
                            onCheckedChange = onToggleAutoUpdate,
                            modifier = Modifier.testTag("auto_update_switch")
                        )
                    }

                    HorizontalDivider()

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Wifi,
                                contentDescription = null,
                                tint = CobaltAccent,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Baixar apenas via Wi-Fi",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Evita consumo de dados móveis durante downloads automáticos.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = settings.wifiOnlyUpdates,
                            enabled = settings.autoUpdateEnabled,
                            onCheckedChange = onToggleWifiOnly,
                            modifier = Modifier.testTag("wifi_only_updates_switch")
                        )
                    }
                }
            }
        }
    }
}

private fun openExternalUrl(context: Context, url: String) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
}
