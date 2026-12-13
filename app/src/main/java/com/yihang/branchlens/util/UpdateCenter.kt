package com.yihang.branchlens.util

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * 全局的版本检查状态。
 *
 * 设置页的「关于」行和关于页都要展示「发现新版本」，这里做单一数据源，
 * 避免两处各自请求一次 GitHub。仓库地址未配置时 [refresh] 直接返回。
 */
object UpdateCenter {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    var hasUpdate by mutableStateOf(false)
        private set

    var remoteVersion by mutableStateOf("")
        private set

    var release by mutableStateOf<GitHub.ReleaseInfo?>(null)
        private set

    private var checking = false

    fun refresh(context: Context) {
        if (checking || !GitHub.isConfigured) return
        checking = true
        val app = context.applicationContext
        scope.launch {
            try {
                val info = GitHub.latestRelease() ?: return@launch
                release = info
                val current = GitHub.appVersion(app)
                val newer = info.version.isNotBlank() && info.version != current
                hasUpdate = newer
                remoteVersion = if (newer) info.version else ""
            } finally {
                checking = false
            }
        }
    }
}
