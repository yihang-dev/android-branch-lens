package com.yihang.branchlens.ui

import android.app.Application
import android.content.pm.PackageManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import com.yihang.branchlens.R
import com.yihang.branchlens.data.AppLanguage
import com.yihang.branchlens.data.AppSettings
import com.yihang.branchlens.data.DataSource
import com.yihang.branchlens.data.ProcessCategory
import com.yihang.branchlens.data.ProcessDetail
import com.yihang.branchlens.data.ProcessInfo
import com.yihang.branchlens.data.ProcessMode
import com.yihang.branchlens.data.ProcessRepository
import com.yihang.branchlens.data.ProcessSnapshot
import com.yihang.branchlens.data.ShizukuShell
import com.yihang.branchlens.data.SortOrder
import com.yihang.branchlens.util.AppLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku
import com.yihang.branchlens.ui.widgets.AppSnackbar

class ProcessViewModel(app: Application) : AndroidViewModel(app) {

    private val appContext = app
    private val repository = ProcessRepository(app)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    var snapshot by mutableStateOf(ProcessSnapshot(DataSource.NORMAL, emptyList()))
        private set

    var isRefreshing by mutableStateOf(false)
        private set

    var mode by mutableStateOf(AppSettings.mode(app))
        private set

    var categories by mutableStateOf(AppSettings.categories(app))
        private set

    var sortOrder by mutableStateOf(AppSettings.sortOrder(app))
        private set

    var developerMode by mutableStateOf(AppSettings.developerMode(app))
        private set

    /** 列表刷新间隔（秒），默认 3。 */
    var refreshSeconds by mutableStateOf(AppSettings.refreshSeconds(app))
        private set

    var hasSnapshot by mutableStateOf(false)
        private set

    var modeChosen by mutableStateOf(AppSettings.hasChosenMode(app))
        private set

    var shizukuServiceRunning by mutableStateOf(false)
        private set

    var shizukuPermissionGranted by mutableStateOf(false)
        private set

    // 进程详情页状态（点击进程时按需拉取）
    var selectedProcess by mutableStateOf<ProcessInfo?>(null)
        private set
    var detail by mutableStateOf<ProcessDetail?>(null)
        private set
    var detailLoading by mutableStateOf(false)
        private set
    var detailFailed by mutableStateOf(false)
        private set

    private val permissionListener = Shizuku.OnRequestPermissionResultListener { _, grantResult ->
        shizukuPermissionGranted = grantResult == PackageManager.PERMISSION_GRANTED
        if (grantResult == PackageManager.PERMISSION_GRANTED) refresh()
    }

    private var pollingJob: Job? = null

    init {
        try {
            Shizuku.addRequestPermissionResultListener(permissionListener)
        } catch (_: Throwable) {
            // Shizuku 未安装/未启动时忽略
        }
        updateShizukuState()
        scope.launch { repository.warmUp() }
        startPolling()
    }

    /** 前台时开始每秒轮询；重复调用无副作用。 */
    fun startPolling() {
        if (pollingJob?.isActive == true) return
        pollingJob = scope.launch {
            while (isActive) {
                updateShizukuState()
                snapshot = repository.snapshot(mode, categories)
                hasSnapshot = true
                AppLog.d(
                    "Poll",
                    "source=${snapshot.source} count=${snapshot.processes.size} " +
                        "fetch=${snapshot.fetchMs}ms root=${snapshot.rootMs}ms",
                )
                delay(refreshSeconds * 1000L)
            }
        }
    }

    /** 后台时停止轮询，省内存与 CPU。 */
    fun stopPolling() {
        pollingJob?.cancel()
        pollingJob = null
    }

    /** 切换某个分类的显示开关（至少保留一个分类）。 */
    fun toggleCategory(category: ProcessCategory) {
        val next = if (category in categories) categories - category else categories + category
        if (next.isEmpty()) return
        categories = next
        AppSettings.setCategories(appContext, next)
        refresh()
    }

    fun changeSortOrder(order: SortOrder) {
        if (order == sortOrder) return
        sortOrder = order
        AppSettings.setSortOrder(appContext, order)
    }

    fun changeDeveloperMode(on: Boolean) {
        developerMode = on
        AppSettings.setDeveloperMode(appContext, on)
    }

    /** 修改列表刷新间隔（秒）。重启轮询让新间隔立即生效。 */
    fun changeRefreshSeconds(seconds: Int) {
        val clamped = seconds.coerceIn(
            AppSettings.MIN_REFRESH_SECONDS,
            AppSettings.MAX_REFRESH_SECONDS,
        )
        if (clamped == refreshSeconds) return
        refreshSeconds = clamped
        AppSettings.setRefreshSeconds(appContext, clamped)
        // 当前 delay 还是旧间隔，重启一次轮询
        if (pollingJob?.isActive == true) {
            stopPolling()
            startPolling()
        }
    }

    /**
     * 切换数据模式：先校验目标模式是否可用，可用才生效；
     * Root / Shizuku 不可用时给出提示并保持原模式不变。
     */
    fun changeMode(newMode: ProcessMode) {
        scope.launch {
            when (newMode) {
                ProcessMode.AUTO, ProcessMode.NORMAL -> {
                    withContext(Dispatchers.Main) {
                        mode = newMode
                        AppSettings.setMode(appContext, newMode)
                        AppSettings.markModeChosen(appContext)
                        modeChosen = true
                    }
                    refresh()
                }
                ProcessMode.ROOT, ProcessMode.SHIZUKU -> {
                    // 直接跑一次该模式的快照：能取到数据说明可用，降级为 NORMAL 说明不可用。
                    // 这样只需一次 su/Shizuku 调用，不再额外检测一次。
                    val snap = repository.snapshot(newMode, categories)
                    withContext(Dispatchers.Main) {
                        if (snap.source == DataSource.NORMAL) {
                            val message = if (newMode == ProcessMode.ROOT) {
                                R.string.mode_root_unavailable
                            } else if (ShizukuShell.serviceRunning()) {
                                ensureShizukuPermission()
                                R.string.mode_grant_shizuku
                            } else {
                                R.string.mode_start_shizuku
                            }
                            showModeResult(message, snap)
                        } else {
                            if (developerMode) {
                                showModeResult(R.string.mode_probe_success, snap)
                            }
                            mode = newMode
                            AppSettings.setMode(appContext, newMode)
                            AppSettings.markModeChosen(appContext)
                            modeChosen = true
                            snapshot = snap
                            hasSnapshot = true
                        }
                    }
                }
            }
        }
    }

    fun requestShizukuPermission() = ensureShizukuPermission()

    /**
     * 首启页用：探测某个模式实际能拿到的数据源，不写入任何设置。
     * AUTO 返回 NORMAL 代表既没有 root 也没有 Shizuku。
     */
    suspend fun probeMode(targetMode: ProcessMode): DataSource =
        withContext(Dispatchers.IO) {
            repository.snapshot(targetMode, categories).source
        }

    /** 首启页「继续」：探测通过后直接提交模式并标记已完成选择。 */
    fun commitMode(targetMode: ProcessMode) {
        scope.launch {
            withContext(Dispatchers.Main) {
                mode = targetMode
                AppSettings.setMode(appContext, targetMode)
                AppSettings.markModeChosen(appContext)
                modeChosen = true
            }
            refresh()
        }
    }

    private fun showModeResult(messageId: Int, snapshot: ProcessSnapshot) {
        val context = AppLanguage.localizedContext(appContext)
        val message = context.getString(messageId)
        AppSnackbar.show(
            if (developerMode) {
                context.getString(
                    R.string.mode_probe_timing,
                    message,
                    snapshot.rootMs / 1000.0,
                    snapshot.fetchMs / 1000.0,
                )
            } else {
                message
            },
        )
    }

    fun refresh() {
        scope.launch {
            isRefreshing = true
            updateShizukuState()
            snapshot = repository.snapshot(mode, categories)
            hasSnapshot = true
            isRefreshing = false
        }
    }

    /** 打开进程详情：记录选中进程并拉取详细信息。 */
    fun openDetail(info: ProcessInfo) {
        selectedProcess = info
        detail = null
        detailFailed = false
        detailLoading = true
        scope.launch {
            val d = repository.detail(info.pid, mode)
            withContext(Dispatchers.Main) {
                detail = d
                detailLoading = false
                detailFailed = d == null
            }
        }
    }

    /** 终止当前选中的进程。 */
    fun killSelected() {
        val info = selectedProcess ?: return
        scope.launch {
            val ok = repository.kill(info.pid, mode)
            withContext(Dispatchers.Main) {
                val context = AppLanguage.localizedContext(appContext)
                AppSnackbar.show(
                    if (ok) context.getString(R.string.process_terminated, info.name)
                    else context.getString(R.string.process_termination_failed),
                )
            }
        }
    }

    private fun ensureShizukuPermission() {
        try {
            if (Shizuku.pingBinder() &&
                Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED
            ) {
                Shizuku.requestPermission(REQUEST_CODE)
            }
        } catch (_: Throwable) {
            // 服务异常时忽略
        }
    }

    private fun updateShizukuState() {
        shizukuServiceRunning = ShizukuShell.serviceRunning()
        shizukuPermissionGranted = ShizukuShell.isAvailable()
    }

    override fun onCleared() {
        try {
            Shizuku.removeRequestPermissionResultListener(permissionListener)
        } catch (_: Throwable) {
            // 服务已退出时忽略
        }
        scope.cancel()
        repository.close()
        super.onCleared()
    }

    private companion object {
        const val REQUEST_CODE = 1024
    }
}
