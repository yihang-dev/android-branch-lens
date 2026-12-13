package com.yihang.branchlens.ui.settings

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.FileProvider
import androidx.core.graphics.drawable.toBitmap
import com.yihang.branchlens.data.AppSettings
import com.yihang.branchlens.util.AppLog
import com.yihang.branchlens.util.ApkInstaller
import com.yihang.branchlens.util.GitHub
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.yihang.branchlens.ui.widgets.AppSnackbar

/**
 * 关于页的状态与动作。
 *
 * 对应 InstallerX 的 AboutViewModel / AboutState / AboutAction / AboutEvent：
 * 应用图标、版本检查结果、文件日志开关、应用内更新流程，以及对应的弹窗状态。
 */
class AboutController(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** 应用图标（取不到时为 null，关于页会退化为只显示文字）。 */
    var appIcon by mutableStateOf<ImageBitmap?>(null)
        private set

    var hasUpdate by mutableStateOf(false)
        private set

    var remoteVersion by mutableStateOf("")
        private set

    var logEnabled by mutableStateOf(AppSettings.logEnabled(appContext))
        private set
    var showUpdateDialog by mutableStateOf(false)

    var showLoadingDialog by mutableStateOf(false)
        private set

    var loadingText by mutableStateOf("正在更新…")
        private set

    var errorMessage by mutableStateOf<String?>(null)
        private set

    private var latestRelease: GitHub.ReleaseInfo? = null

    init {
        loadAppIcon()
        checkUpdate()
    }

    fun dispose() {
        scope.cancel()
    }

    /** 重新检查更新（进入页面、以及点「直接更新」但还没拿到 Release 时）。 */
    fun checkUpdate() = scope.launch {
        if (!GitHub.isConfigured) return@launch
        val release = GitHub.latestRelease() ?: return@launch
        latestRelease = release
        val current = GitHub.appVersion(appContext)
        if (release.version.isNotBlank() && release.version != current) {
            remoteVersion = release.version
            hasUpdate = true
        }
    }

    fun changeLogEnabled(enabled: Boolean) {
        if (enabled == logEnabled) return
        logEnabled = enabled
        AppLog.setEnabled(appContext, enabled)
    }

    fun dismissError() {
        errorMessage = null
    }

    /** 导出最新日志：通过 FileProvider 分享出去。 */
    fun shareLog() = scope.launch {
        val file = AppLog.latestFile(appContext)
        if (file == null) {
            toast("还没有日志，请先开启「保存日志」并稍候")
            return@launch
        }
        runCatching {
            val uri = FileProvider.getUriForFile(
                appContext,
                "${appContext.packageName}.fileprovider",
                file,
            )
            val send = Intent(Intent.ACTION_SEND)
                .setType("text/plain")
                .putExtra(Intent.EXTRA_STREAM, uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            appContext.startActivity(
                Intent.createChooser(send, "导出日志")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }.onFailure { toast("导出失败") }
    }

    /** 应用内更新：下载 Release 里的 APK，然后拉起系统安装器。 */
    fun startDirectUpdate() {
        if (!GitHub.isConfigured) {
            toast("GitHub 仓库地址尚未配置")
            return
        }
        val release = latestRelease
        if (release == null) {
            checkUpdate()
            toast("正在检查更新，请稍后再试")
            return
        }
        if (release.apkUrl == null) {
            toast("该版本没有提供安装包，已打开 Release 页面")
            GitHub.openReleases(appContext)
            return
        }
        if (!ApkInstaller.canInstall(appContext)) {
            ApkInstaller.openInstallPermissionSettings(appContext)
            toast("请先允许本应用安装未知来源应用，然后重试")
            return
        }
        scope.launch {
            showLoadingDialog = true
            loadingText = "正在下载…"
            val file = GitHub.downloadApk(appContext, release) { percent ->
                scope.launch { loadingText = "正在下载 $percent%" }
            }
            if (file == null) {
                showLoadingDialog = false
                errorMessage = "下载安装包失败，请检查网络后重试"
                return@launch
            }
            loadingText = "正在安装…"
            showLoadingDialog = false
            if (!ApkInstaller.install(appContext, file)) {
                errorMessage = "无法调起系统安装器"
            }
        }
    }

    private fun loadAppIcon() = scope.launch {
        val bitmap = withContext(Dispatchers.IO) {
            runCatching {
                appContext.packageManager.getApplicationIcon(appContext.packageName)
                    .toBitmap(width = 192, height = 192)
                    .asImageBitmap()
            }.getOrNull()
        }
        appIcon = bitmap
    }

    private fun toast(message: String) {
        AppSnackbar.show(message)
    }
}
