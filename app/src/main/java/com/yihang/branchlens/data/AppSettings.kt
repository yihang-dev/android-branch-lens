package com.yihang.branchlens.data

import android.content.Context
import android.content.SharedPreferences

/** 进程数据源模式：自动 / 普通 / Root / Shizuku。 */
enum class ProcessMode { AUTO, NORMAL, ROOT, SHIZUKU }

/** 轻量设置持久化（SharedPreferences）。 */
object AppSettings {

    private const val PREFS = "branchlens_settings"
    private const val KEY_MODE = "process_mode"
    private const val KEY_MODE_CHOSEN = "mode_chosen"
    private const val KEY_CATEGORIES = "process_categories"
    private const val KEY_SORT = "sort_order"
    private const val KEY_DEVELOPER = "developer_mode"
    private const val KEY_REFRESH_SECONDS = "refresh_seconds"
    private const val KEY_LOG_ENABLED = "file_logging"

    /** 列表刷新间隔（秒）默认值与允许范围。 */
    const val DEFAULT_REFRESH_SECONDS = 3
    const val MIN_REFRESH_SECONDS = 1
    const val MAX_REFRESH_SECONDS = 60

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun mode(context: Context): ProcessMode = runCatching {
        ProcessMode.valueOf(prefs(context).getString(KEY_MODE, null).orEmpty())
    }.getOrDefault(ProcessMode.AUTO)

    fun setMode(context: Context, mode: ProcessMode) {
        // 用 commit 同步落盘，避免进程被强杀时丢配置
        prefs(context).edit().putString(KEY_MODE, mode.name).commit()
    }

    /** 用户是否已显式选择过模式（用于首次启动引导）。 */
    fun hasChosenMode(context: Context): Boolean =
        prefs(context).getBoolean(KEY_MODE_CHOSEN, false)

    fun markModeChosen(context: Context) {
        prefs(context).edit().putBoolean(KEY_MODE_CHOSEN, true).commit()
    }

    /** 首页筛选：显示哪些分类的进程，默认只显示用户应用。 */
    fun categories(context: Context): Set<ProcessCategory> {
        val raw = prefs(context).getStringSet(KEY_CATEGORIES, null)
            ?: return setOf(ProcessCategory.USER)
        val set = raw.mapNotNull { runCatching { ProcessCategory.valueOf(it) }.getOrNull() }.toSet()
        return if (set.isEmpty()) setOf(ProcessCategory.USER) else set
    }

    fun setCategories(context: Context, categories: Set<ProcessCategory>) {
        prefs(context).edit().putStringSet(KEY_CATEGORIES, categories.map { it.name }.toSet()).commit()
    }

    /** 首页排序方式，默认按内存降序。 */
    fun sortOrder(context: Context): SortOrder = runCatching {
        SortOrder.valueOf(prefs(context).getString(KEY_SORT, null).orEmpty())
    }.getOrDefault(SortOrder.RAM)

    fun setSortOrder(context: Context, order: SortOrder) {
        prefs(context).edit().putString(KEY_SORT, order.name).commit()
    }

    /** 开发者模式：显示 Root 检测 / 进程获取耗时。 */
    fun developerMode(context: Context): Boolean =
        prefs(context).getBoolean(KEY_DEVELOPER, false)

    fun setDeveloperMode(context: Context, on: Boolean) {
        prefs(context).edit().putBoolean(KEY_DEVELOPER, on).commit()
    }

    /** 列表刷新间隔（秒），默认 3 秒。 */
    fun refreshSeconds(context: Context): Int =
        prefs(context).getInt(KEY_REFRESH_SECONDS, DEFAULT_REFRESH_SECONDS)
            .coerceIn(MIN_REFRESH_SECONDS, MAX_REFRESH_SECONDS)

    fun setRefreshSeconds(context: Context, seconds: Int) {
        prefs(context).edit()
            .putInt(KEY_REFRESH_SECONDS, seconds.coerceIn(MIN_REFRESH_SECONDS, MAX_REFRESH_SECONDS))
            .commit()
    }

    /** 保存运行日志到应用私有目录（关于页「调试」卡片里的开关）。 */
    fun logEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_LOG_ENABLED, false)

    fun setLogEnabled(context: Context, on: Boolean) {
        prefs(context).edit().putBoolean(KEY_LOG_ENABLED, on).commit()
    }
}
