package com.yihang.branchlens.data

import android.app.ActivityManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.SystemClock
import android.util.Log
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.Locale

/**
 * 进程数据源：根据所选模式通过 Root / Shizuku 读取 /proc，
 * 不可用时降级为系统 API 的有限信息。
 */
class ProcessRepository(context: Context) {

    private val appContext = context.applicationContext
    private val rootShell = RootShell()
    private val mutex = Mutex()

    // CPU 采样：保留上一次的 tick 计数以计算增量
    private var lastTicks: Map<Int, Long> = emptyMap()
    private var lastTimeMs = 0L

    // Cache package metadata by package name, not UID: shared UIDs may contain many unrelated apps.
    private val packageCache = HashMap<String, PkgInfo>()

    private var packageLookupNanos = 0L

    suspend fun snapshot(mode: ProcessMode, categories: Set<ProcessCategory>): ProcessSnapshot = mutex.withLock {
        val start = System.currentTimeMillis()
        val result = when (mode) {
            ProcessMode.NORMAL -> snapshotNormal(categories)
            // 直接跑一次脚本，脚本有正常输出就说明 root 可用，避免额外的 su 检测再开一次进程
            ProcessMode.ROOT -> snapshotRoot(categories)
            ProcessMode.SHIZUKU -> snapshotShizuku(categories)
            ProcessMode.AUTO -> {
                val root = snapshotRoot(categories)
                if (root.source == DataSource.ROOT) {
                    root
                } else {
                    val shizuku = snapshotShizuku(categories)
                    if (shizuku.source == DataSource.SHIZUKU) shizuku else root
                }
            }
        }
        result.copy(fetchMs = System.currentTimeMillis() - start)
    }

    fun close() = rootShell.close()

    fun warmUp() = rootShell.warmUp()

    // -------------------------------------------------------------- 进程详情

    /** 按需拉取单个进程的详细信息；普通模式读不到别的进程，返回 null。 */
    suspend fun detail(pid: Int, mode: ProcessMode): ProcessDetail? = mutex.withLock {
        val script = DETAIL_SCRIPT.replace("@PID@", pid.toString())
        val output = when (mode) {
            ProcessMode.ROOT -> rootShell.exec(script)
            ProcessMode.SHIZUKU -> if (ShizukuShell.isAvailable()) ShizukuShell.exec(script) else ""
            ProcessMode.NORMAL -> ""
            ProcessMode.AUTO -> {
                val root = rootShell.exec(script)
                if (root.isNotBlank()) root
                else if (ShizukuShell.isAvailable()) ShizukuShell.exec(script) else ""
            }
        }
        parseDetail(output, pid, System.currentTimeMillis())
    }

    /** 终止进程；Root 可用，Shizuku（shell 权限）通常无法终止其它应用。 */
    suspend fun kill(pid: Int, mode: ProcessMode): Boolean = mutex.withLock {
        val cmd = "kill -9 $pid 2>/dev/null; echo \"__RC__\$?\""
        val output = when (mode) {
            ProcessMode.ROOT, ProcessMode.AUTO -> rootShell.exec(cmd)
            ProcessMode.SHIZUKU -> if (ShizukuShell.isAvailable()) ShizukuShell.exec(cmd) else ""
            ProcessMode.NORMAL -> ""
        }
        output.contains("__RC__0")
    }

    // -------------------------------------------------------------- shell 数据

    private fun snapshotRoot(categories: Set<ProcessCategory>): ProcessSnapshot {
        val rootStart = System.currentTimeMillis()
        val output = rootShell.exec(PROC_SCRIPT)
        val rootMs = System.currentTimeMillis() - rootStart
        return if (containsProcLine(output)) {
            packageLookupNanos = 0L
            val parseStart = SystemClock.elapsedRealtimeNanos()
            val result = parseProcOutput(output, System.currentTimeMillis(), categories)
            logCollectionTimings(output, rootMs, parseStart, "Root")
            ProcessSnapshot(
                source = DataSource.ROOT,
                processes = result,
                rootMs = rootMs,
            )
        } else {
            if (rootMs > 800) logShellBreakdown(output, rootMs, "Root")
            snapshotNormal(categories).copy(rootMs = rootMs)
        }
    }

    /** 解析脚本里的 __T__ 打点，把执行阶段和 Kotlin 阶段分开记录。 */
    private fun logShellBreakdown(output: String, totalMs: Long, source: String) {
        val line = output.lineSequence().firstOrNull { it.startsWith("__T__ ") } ?: return
        val parts = line.trim().split(' ')
        if (parts.size < 5) return
        val t0 = parts[1].toDoubleOrNull() ?: return
        val t1 = parts[2].toDoubleOrNull() ?: return
        val t2 = parts[3].toDoubleOrNull() ?: return
        val t3 = parts[4].toDoubleOrNull() ?: return
        val getconfMs = ((t1 - t0) * 1000).toLong()
        val collectionMs = ((t2 - t1) * 1000).toLong()
        val statMs = ((t3 - t2) * 1000).toLong()
        val scriptMs = ((t3 - t0) * 1000).toLong()
        val suMs = totalMs - scriptMs
        Log.d(
            "BranchLensPerf",
            "$source shell=${totalMs}ms startup≈${suMs}ms pageSize=${getconfMs}ms ps=${collectionMs}ms stat=${statMs}ms script=${scriptMs}ms",
        )
    }

    private fun logCollectionTimings(
        output: String,
        shellMs: Long,
        parseStartNanos: Long,
        source: String,
    ) {
        val elapsedMs = (SystemClock.elapsedRealtimeNanos() - parseStartNanos) / 1_000_000.0
        val scriptMs = scriptDurationMs(output)
        val lookupMs = packageLookupNanos / 1_000_000.0
        packageLookupNanos = 0L
        val parseMs = (elapsedMs - lookupMs).coerceAtLeast(0.0)
        val processCount = lastTicks.size
        val stages = timingValues(output)
        val pageSizeMs = stages?.let { (it[1] - it[0]) * 1000.0 } ?: -1.0
        val psMs = stages?.let { (it[2] - it[1]) * 1000.0 } ?: -1.0
        val statMs = stages?.let { (it[3] - it[2]) * 1000.0 } ?: -1.0
        Log.d(
            "BranchLensPerf",
            String.format(
                Locale.US,
                "%s shell=%.2fms script=%.2fms pageSize=%.2fms ps=%.2fms stat=%.2fms parse=%.2fms packageLookup=%.2fms processes=%d",
                source,
                shellMs.toDouble(),
                scriptMs,
                pageSizeMs,
                psMs,
                statMs,
                parseMs,
                lookupMs,
                processCount,
            ),
        )
    }

    private fun scriptDurationMs(output: String): Double {
        val values = timingValues(output) ?: return -1.0
        return (values[3] - values[0]) * 1000.0
    }

    private fun timingValues(output: String): DoubleArray? {
        val line = output.lineSequence().firstOrNull { it.startsWith("__T__ ") } ?: return null
        val parts = line.trim().split(' ')
        if (parts.size < 5) return null
        return DoubleArray(4) { index -> parts[index + 1].toDoubleOrNull() ?: return null }
    }

    private fun snapshotShizuku(categories: Set<ProcessCategory>): ProcessSnapshot {
        if (!ShizukuShell.isAvailable()) return snapshotNormal(categories)
        val start = System.currentTimeMillis()
        val output = ShizukuShell.exec(PROC_SCRIPT)
        val ms = System.currentTimeMillis() - start
        return if (containsProcLine(output)) {
            packageLookupNanos = 0L
            val parseStart = SystemClock.elapsedRealtimeNanos()
            val result = parseProcOutput(output, System.currentTimeMillis(), categories)
            logCollectionTimings(output, ms, parseStart, "Shizuku")
            ProcessSnapshot(
                source = DataSource.SHIZUKU,
                processes = result,
                rootMs = ms,
            )
        } else {
            snapshotNormal(categories).copy(rootMs = ms)
        }
    }

    private fun snapshotNormal(categories: Set<ProcessCategory>): ProcessSnapshot {
        val processes = snapshotFallback().filter { it.category in categories }
        return ProcessSnapshot(source = DataSource.NORMAL, processes = processes)
    }

    private fun parseProcOutput(
        output: String,
        now: Long,
        categories: Set<ProcessCategory>,
    ): List<ProcessInfo> {
        val elapsedSec = if (lastTimeMs > 0L) (now - lastTimeMs) / 1000.0 else 0.0
        val currentTicks = HashMap<Int, Long>()
        val result = ArrayList<ProcessInfo>()
        val uidByPid = HashMap<Int, Int>()
        val nameByPid = HashMap<Int, String>()
        var pageSize = 4096L
        var section = 0

        for (line in output.lineSequence()) {
            when {
                line.startsWith("__PAGE__ ") ->
                    pageSize = line.substringAfter("__PAGE__ ").trim().toLongOrNull() ?: 4096L
                line == "__NAMES__" -> section = 3
                line == "__PROCS__" -> section = 2
                section == 3 -> {
                    val trimmed = line.trimStart()
                    val fields = trimmed.split(Regex("\\s+"), limit = 3)
                    if (fields.size < 3) continue
                    val uid = fields[0].toIntOrNull() ?: continue
                    val pid = fields[1].toIntOrNull() ?: continue
                    val name = fields[2].trim()
                    uidByPid[pid] = uid
                    if (name.isNotEmpty()) nameByPid[pid] = name
                }
                section == 2 -> {
                    val entry = parseStatLine(line) ?: continue
                    val totalTicks = entry.userTicks + entry.systemTicks
                    currentTicks[entry.pid] = totalTicks
                    val uid = uidByPid[entry.pid] ?: 0
                    val processName = nameByPid[entry.pid] ?: entry.name
                    val info = resolveProcessPackage(uid, processName)
                    val category = categoryOf(info, uid)
                    if (category !in categories) continue

                    val cpu: Float? = if (elapsedSec > 0.0) {
                        lastTicks[entry.pid]?.let { previous ->
                            ((totalTicks - previous) * 100.0 / (HZ * elapsedSec))
                                .toFloat().coerceAtLeast(0f)
                        }
                    } else null

                    result.add(
                        ProcessInfo(
                            pid = entry.pid,
                            // ps has the full command name; /proc/<pid>/stat comm is limited to 15 bytes.
                            name = processName,
                            packageName = info.packageName,
                            appName = info.appName,
                            memKb = entry.rssPages * pageSize / 1024,
                            cpuPercent = cpu,
                            isSystem = info.isSystem,
                            category = category,
                        ),
                    )
                }
            }
        }

        lastTicks = currentTicks
        lastTimeMs = now
        return result
    }

    private data class ProcEntry(
        val pid: Int,
        val name: String,
        val userTicks: Long,
        val systemTicks: Long,
        val rssPages: Long,
    )

    private fun parseStatLine(line: String): ProcEntry? {
        val firstSpace = line.indexOf(' ')
        if (firstSpace <= 0) return null
        val pid = line.substring(0, firstSpace).toIntOrNull() ?: return null
        val open = line.indexOf('(')
        val close = line.lastIndexOf(')')
        if (open < 0 || close <= open) return null
        val name = line.substring(open + 1, close)
        val stat = line.substring(close + 1)
        var index = 0
        var field = 0
        var userTicks = 0L
        var systemTicks = 0L
        var rssPages = 0L
        while (index < stat.length) {
            while (index < stat.length && stat[index].isWhitespace()) index++
            if (index >= stat.length) break
            val start = index
            while (index < stat.length && !stat[index].isWhitespace()) index++
            field++
            when (field) {
                12 -> userTicks = stat.substring(start, index).toLongOrNull() ?: 0L
                13 -> systemTicks = stat.substring(start, index).toLongOrNull() ?: 0L
                22 -> {
                    rssPages = stat.substring(start, index).toLongOrNull() ?: 0L
                    break
                }
            }
        }
        if (field < 22) return null
        return ProcEntry(pid, name, userTicks, systemTicks, rssPages)
    }

    // ------------------------------------------------------------------ fallback

    @Suppress("DEPRECATION")
    private fun snapshotFallback(): List<ProcessInfo> {
        val am = appContext.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val running = runCatching { am.runningAppProcesses }.getOrNull() ?: return emptyList()
        val pids = running.map { it.pid }.toIntArray()
        val mems = if (pids.isNotEmpty()) am.getProcessMemoryInfo(pids) else emptyArray()

        return running.mapIndexed { i, p ->
            val info = resolveProcessPackage(p.uid, p.processName)
            val pkg = info.packageName
            ProcessInfo(
                pid = p.pid,
                name = p.processName,
                packageName = pkg,
                appName = info.appName ?: p.processName,
                memKb = mems.getOrNull(i)?.totalPss?.toLong() ?: 0L,
                cpuPercent = null,
                isSystem = info.isSystem,
                category = categoryOf(info, p.uid),
            )
        }
    }

    // ------------------------------------------------------------------ utils

    private fun resolveProcessPackage(uid: Int, processName: String): PkgInfo {
        val pm = appContext.packageManager
        val candidates = runCatching { pm.getPackagesForUid(uid).orEmpty() }.getOrDefault(emptyArray())
        if (candidates.isEmpty()) return PkgInfo(null, null, uid < 10000)

        // Android app processes are normally named <package> or <package>:<process>.
        // Resolve only when the current process name identifies exactly one package.
        val matching = candidates.filter { packageName ->
            processName == packageName || processName.startsWith("$packageName:")
        }
        val packageName = matching.singleOrNull()
            ?: return PkgInfo(null, null, uid < 10000)

        packageCache[packageName]?.let { return it }
        val info = resolvePackageUncached(packageName, uid)
        packageCache[packageName] = info
        return info
    }

    @Suppress("DEPRECATION")
    private fun resolvePackageUncached(packageName: String, uid: Int): PkgInfo {
        val lookupStart = SystemClock.elapsedRealtimeNanos()
        val pm = appContext.packageManager
        val info = runCatching { pm.getApplicationInfo(packageName, 0) }
            .mapCatching { info -> resolveApplicationInfo(pm, info) }
            .getOrElse { PkgInfo(packageName, packageName, uid < 10000) }
        packageLookupNanos += SystemClock.elapsedRealtimeNanos() - lookupStart
        return info
    }

    private fun resolveApplicationInfo(
        pm: android.content.pm.PackageManager,
        info: ApplicationInfo,
    ): PkgInfo {
        val isSystem = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0 ||
            (info.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
        return PkgInfo(
            packageName = info.packageName,
            appName = runCatching { info.loadLabel(pm).toString() }.getOrDefault(info.packageName),
            isSystem = isSystem,
        )
    }

    private fun categoryOf(info: PkgInfo, uid: Int): ProcessCategory = when {
        // Isolated processes may have an app-range UID but no installed package.
        info.packageName == null -> ProcessCategory.LINUX
        info.isSystem -> ProcessCategory.SYSTEM
        else -> ProcessCategory.USER
    }

    /** 解析详情脚本输出（__PAGE__ / __UID__ / __STAT__ / __EXE__ 四段）。 */
    private fun parseDetail(output: String, pid: Int, now: Long): ProcessDetail? {
        if (output.isBlank() || output.contains("__GONE__")) return null
        var section = 0
        var pageSize = 4096L
        var uid = 0
        var statLine: String? = null
        var exePath: String? = null
        for (line in output.lineSequence()) {
            when {
                line == "__PAGE__" -> section = 4
                line == "__UID__" -> section = 1
                line == "__STAT__" -> section = 2
                line == "__EXE__" -> section = 3
                section == 4 -> pageSize = line.trim().toLongOrNull() ?: pageSize
                section == 1 -> uid = line.trim().toIntOrNull() ?: uid
                section == 2 -> if (line.isNotBlank()) statLine = line
                section == 3 -> if (line.isNotBlank()) exePath = line.trim()
            }
        }
        val stat = statLine ?: return null
        val open = stat.indexOf('(')
        val close = stat.lastIndexOf(')')
        if (open < 0 || close < open) return null
        val rest = stat.substring(close + 1).trim().split(Regex("\\s+"))
        if (rest.size < 22) return null
        val stateChar = rest[0]
        val ppid = rest[1].toIntOrNull() ?: 0
        val priority = rest[15].toIntOrNull() ?: 0
        val threads = rest[17].toIntOrNull() ?: 0
        val startTicks = rest[19].toLongOrNull() ?: 0L
        val rssPages = rest[21].toLongOrNull() ?: 0L
        val bootMs = now - SystemClock.elapsedRealtime()
        val startMs = bootMs + (startTicks * 1000.0 / HZ).toLong()
        return ProcessDetail(
            pid = pid,
            uid = uid,
            user = userName(uid),
            memKb = rssPages * pageSize / 1024,
            state = stateLabel(stateChar),
            priority = priority,
            threads = threads,
            ppid = ppid,
            startTimeMs = startMs,
            uptimeMs = (now - startMs).coerceAtLeast(0L),
            exePath = exePath,
        )
    }

    private fun userName(uid: Int): String = when {
        uid == 0 -> "root"
        uid == 1000 -> "system"
        uid == 2000 -> "shell"
        uid in 10000 until 20000 -> "u0_a${uid - 10000}"
        else -> uid.toString()
    }

    private fun stateLabel(c: String): String = when (c) {
        "R" -> "R (running)"
        "S" -> "S (sleeping)"
        "D" -> "D (uninterruptible)"
        "Z" -> "Z (zombie)"
        "T" -> "T (stopped)"
        "t" -> "t (tracing stop)"
        "I" -> "I (idle)"
        "X" -> "X (dead)"
        "W" -> "W (paging)"
        "P" -> "P (parked)"
        else -> c
    }

    /** 脚本至少返回一条结构正确的进程记录时，才认为 shell 采集成功。 */
    private fun containsProcLine(output: String): Boolean {
        for (line in output.lineSequence()) {
            if (line.startsWith("__PROCS__")) return true
        }
        return false
    }

    private data class PkgInfo(val packageName: String?, val appName: String?, val isSystem: Boolean)

    private companion object {
        const val HZ = 100.0

        // 通过 su / Shizuku shell 执行；'§' 占位符会在运行时替换为 '$'。
        // /proc/uptime 打点用于区分 UID、进程名、stat 读取及 Kotlin 解析耗时。
        val PROC_SCRIPT = """
            read t0 _ < /proc/uptime
            PAGE=§(getconf PAGE_SIZE 2>/dev/null)
            [ -n "§PAGE" ] || PAGE=4096
            read t1 _ < /proc/uptime
            echo "__PAGE__ §PAGE"
            echo __NAMES__
            ps -A -o UID,PID,ARGS 2>/dev/null
            read t2 _ < /proc/uptime
            echo __PROCS__
            cat /proc/[0-9]*/stat 2>/dev/null
            read t3 _ < /proc/uptime
            echo "__T__ §t0 §t1 §t2 §t3"
        """.trimIndent().replace('§', '$')

        /** 单个进程的详情脚本；@PID@ 会在运行时替换为真实 pid。 */
        val DETAIL_SCRIPT = """
            P=/proc/@PID@
            if [ ! -d "§P" ]; then echo __GONE__; exit 0; fi
            echo "__PAGE__"
            getconf PAGE_SIZE 2>/dev/null
            echo "__UID__"
            stat -c '%u' "§P" 2>/dev/null
            echo "__STAT__"
            cat "§P/stat" 2>/dev/null
            echo "__EXE__"
            readlink "§P/exe" 2>/dev/null
            echo
        """.trimIndent().replace('§', '$')
    }
}
