package com.example.data

import android.content.Context
import android.os.Build
import android.util.Log
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface PlayUpdateStatus {
    data object Idle : PlayUpdateStatus
    data object Checking : PlayUpdateStatus
    data object UpToDate : PlayUpdateStatus
    data class Available(
        val availableVersionCode: Int,
        val immediateAllowed: Boolean,
        val flexibleAllowed: Boolean,
        val isHighPriority: Boolean,
        val updateInfo: AppUpdateInfo
    ) : PlayUpdateStatus
    data class Downloading(val progressFraction: Float) : PlayUpdateStatus
    data object Downloaded : PlayUpdateStatus
    data class StoreUnavailable(val reason: String, val installedViaPlayStore: Boolean) : PlayUpdateStatus
}

class AppUpdateManagerHelper(context: Context) {

    private val appContext = context.applicationContext

    val installedFromPlayStore: Boolean = detectPlayStoreInstall(appContext)

    private val appUpdateManager: AppUpdateManager? = runCatching {
        AppUpdateManagerFactory.create(appContext)
    }.getOrNull()

    private val _status = MutableStateFlow<PlayUpdateStatus>(PlayUpdateStatus.Idle)
    val status: StateFlow<PlayUpdateStatus> = _status.asStateFlow()

    private var listenerRegistered = false
    private var lastAutoAttemptVersionCode = -1

    private val installStateListener = InstallStateUpdatedListener { state ->
        when (state.installStatus()) {
            InstallStatus.DOWNLOADING -> {
                val total = state.totalBytesToDownload().coerceAtLeast(1L)
                val downloaded = state.bytesDownloaded().coerceAtLeast(0L)
                val progress = (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                _status.value = PlayUpdateStatus.Downloading(progress)
            }

            InstallStatus.DOWNLOADED -> {
                _status.value = PlayUpdateStatus.Downloaded
            }

            InstallStatus.INSTALLED -> {
                _status.value = PlayUpdateStatus.UpToDate
            }

            InstallStatus.FAILED,
            InstallStatus.CANCELED -> {
                _status.value = PlayUpdateStatus.Idle
            }

            else -> Unit
        }
    }

    fun registerListener() {
        val manager = appUpdateManager ?: return
        if (!listenerRegistered) {
            runCatching {
                manager.registerListener(installStateListener)
                listenerRegistered = true
            }
        }
    }

    fun unregisterListener() {
        val manager = appUpdateManager ?: return
        if (listenerRegistered) {
            runCatching {
                manager.unregisterListener(installStateListener)
                listenerRegistered = false
            }
        }
    }

    fun checkForPlayUpdate(
        autoTriggerIfAvailable: Boolean = false,
        forceRestartAutoAttempt: Boolean = false,
        launcher: ActivityResultLauncher<IntentSenderRequest>? = null
    ) {
        val manager = appUpdateManager
        if (manager == null) {
            _status.value = PlayUpdateStatus.StoreUnavailable(
                reason = unavailableReasonMessage(),
                installedViaPlayStore = installedFromPlayStore
            )
            return
        }

        _status.value = PlayUpdateStatus.Checking
        manager.appUpdateInfo
            .addOnSuccessListener { appUpdateInfo ->
                when {
                    appUpdateInfo.installStatus() == InstallStatus.DOWNLOADED -> {
                        _status.value = PlayUpdateStatus.Downloaded
                    }

                    appUpdateInfo.installStatus() == InstallStatus.DOWNLOADING -> {
                        val total = appUpdateInfo.totalBytesToDownload().coerceAtLeast(1L)
                        val downloaded = appUpdateInfo.bytesDownloaded().coerceAtLeast(0L)
                        _status.value = PlayUpdateStatus.Downloading(
                            (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                        )
                    }

                    appUpdateInfo.updateAvailability() == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS -> {
                        if (launcher != null && appUpdateInfo.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE)) {
                            startUpdateFlow(launcher, appUpdateInfo, isImmediate = true)
                        } else {
                            _status.value = PlayUpdateStatus.Available(
                                availableVersionCode = appUpdateInfo.availableVersionCode(),
                                immediateAllowed = appUpdateInfo.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE),
                                flexibleAllowed = appUpdateInfo.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE),
                                isHighPriority = appUpdateInfo.updatePriority() >= 4,
                                updateInfo = appUpdateInfo
                            )
                        }
                    }

                    appUpdateInfo.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE -> {
                        val versionCode = appUpdateInfo.availableVersionCode()
                        val immediateAllowed = appUpdateInfo.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE)
                        val flexibleAllowed = appUpdateInfo.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE)
                        val highPriority = appUpdateInfo.updatePriority() >= 4
                        _status.value = PlayUpdateStatus.Available(
                            availableVersionCode = versionCode,
                            immediateAllowed = immediateAllowed,
                            flexibleAllowed = flexibleAllowed,
                            isHighPriority = highPriority,
                            updateInfo = appUpdateInfo
                        )

                        val shouldAttempt = forceRestartAutoAttempt || lastAutoAttemptVersionCode != versionCode
                        if (autoTriggerIfAvailable && launcher != null && shouldAttempt) {
                            lastAutoAttemptVersionCode = versionCode
                            val useImmediate = (highPriority && immediateAllowed) || (!flexibleAllowed && immediateAllowed)
                            if (useImmediate || flexibleAllowed) {
                                startUpdateFlow(launcher, appUpdateInfo, isImmediate = useImmediate)
                            }
                        }
                    }

                    else -> {
                        _status.value = PlayUpdateStatus.UpToDate
                    }
                }
            }
            .addOnFailureListener { err ->
                Log.i(TAG, "Play in-app update check unavailable: ${err.message}")
                _status.value = PlayUpdateStatus.StoreUnavailable(
                    reason = unavailableReasonMessage(),
                    installedViaPlayStore = installedFromPlayStore
                )
            }
    }

    private fun unavailableReasonMessage(): String {
        return if (installedFromPlayStore) {
            "Nenhuma nova versão publicada no Google Play Console para este canal no momento."
        } else {
            "Este app foi instalado fora da Google Play (APK direto). Aparelhos com APK direto não recebem atualizações automáticas — instale a nova compilação manualmente ou distribua pela Google Play (teste interno/produção)."
        }
    }

    fun startUpdateFlow(
        launcher: ActivityResultLauncher<IntentSenderRequest>,
        appUpdateInfo: AppUpdateInfo,
        isImmediate: Boolean
    ): Boolean {
        val manager = appUpdateManager ?: return false
        val updateType = if (isImmediate && appUpdateInfo.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE)) {
            AppUpdateType.IMMEDIATE
        } else if (appUpdateInfo.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE)) {
            AppUpdateType.FLEXIBLE
        } else if (appUpdateInfo.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE)) {
            AppUpdateType.IMMEDIATE
        } else {
            return false
        }

        return runCatching {
            manager.startUpdateFlowForResult(
                appUpdateInfo,
                launcher,
                AppUpdateOptions.newBuilder(updateType).build()
            )
        }.onFailure { err ->
            Log.w(TAG, "Could not launch Play update flow", err)
        }.getOrDefault(false)
    }

    fun completeFlexibleUpdate() {
        val manager = appUpdateManager ?: return
        runCatching {
            manager.completeUpdate()
        }.onFailure { err ->
            Log.w(TAG, "Failed to complete update", err)
        }
    }

    private companion object {
        const val TAG = "AppUpdateHelper"
        const val PLAY_STORE_PACKAGE = "com.android.vending"

        fun detectPlayStoreInstall(context: Context): Boolean = runCatching {
            val pm = context.packageManager
            val installer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                pm.getInstallSourceInfo(context.packageName).installingPackageName
            } else {
                @Suppress("DEPRECATION")
                pm.getInstallerPackageName(context.packageName)
            }
            installer == PLAY_STORE_PACKAGE
        }.getOrDefault(false)
    }
}
