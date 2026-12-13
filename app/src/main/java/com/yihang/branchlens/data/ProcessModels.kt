package com.yihang.branchlens.data

/** 进程分类，对应「筛选器」里的三个开关。 */
enum class ProcessCategory { USER, SYSTEM, LINUX }

/** 首页排序方式。 */
enum class SortOrder { RAM, CPU, NAME }

/** 单个进程的信息。 */
data class ProcessInfo(
    val pid: Int,
    val name: String,
    val packageName: String?,
    val appName: String?,
    val memKb: Long,
    val cpuPercent: Float?,
    val isSystem: Boolean,
    val category: ProcessCategory = ProcessCategory.USER,
)

/** 实际使用的数据来源。 */
enum class DataSource { NORMAL, ROOT, SHIZUKU }

/** 一次进程采样结果。 */
data class ProcessSnapshot(
    val source: DataSource,
    val processes: List<ProcessInfo>,
    /** 本次采样总耗时（毫秒）。 */
    val fetchMs: Long = 0L,
    /** Root 脚本执行耗时（毫秒，仅 Root 模式有值）。 */
    val rootMs: Long = 0L,
)

/**
 * 进程详情：点击进程时才按需拉取，不参与每秒轮询，
 * 避免给轮询增加额外开销。
 */
data class ProcessDetail(
    val pid: Int,
    val uid: Int,
    val user: String,
    val memKb: Long,
    /** 例如 "S (sleeping)"。 */
    val state: String,
    val priority: Int,
    val threads: Int,
    val ppid: Int,
    /** 启动时间（epoch 毫秒）。 */
    val startTimeMs: Long,
    /** 运行时长（毫秒）。 */
    val uptimeMs: Long,
    val exePath: String?,
)
