package com.yihang.branchlens.data

import android.app.ActivityManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.SystemClock
import android.util.Log
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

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

    // 包名信息缓存：一次性从 getInstalledPackages 构建 uid -> PkgInfo，
    // 避免对每个进程都做一次 PackageManager IPC（这是之前慢的主要原因）。
    private var packageMap: Map<Int, PkgInfo> = emptyMap()
    private var packageMapTime = 0L
    private val packageCache = HashMap<Int, PkgInfo>()

    private fun ensurePackageMap() {
        if (packageMap.isNotEmpty() && System.currentTimeMillis() - packageMapTime < 60_000L) return
        val pm = appContext.packageManager
        val infos = runCatching { pm.getInstalledPackages(0) }.getOrNull() ?: return
        val map = HashMap<Int, PkgInfo>(infos.size * 2)
        for (pkg in infos) {
            val ai = pkg.applicationInfo ?: continue
            val isSystem = (ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0 ||
                (ai.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
            val label = runCatching { ai.loadLabel(pm).toString() }.getOrDefault(pkg.packageName)
            map[ai.uid] = PkgInfo(pkg.packageName, label, isSystem)
        }
        packageMap = map
        packageCache.clear()
        packageMapTime = System.currentTimeMillis()
    }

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
        ensurePackageMap()
        val rootStart = System.currentTimeMillis()
        val output = rootShell.exec(PROC_SCRIPT)
        val rootMs = System.currentTimeMillis() - rootStart
        if (rootMs > 800) logBreakdown(output, rootMs)
        return if (containsProcLine(output)) {
            ProcessSnapshot(
                source = DataSource.ROOT,
                processes = parseProcOutput(output, System.currentTimeMillis(), categories),
                rootMs = rootMs,
            )
        } else {
            snapshotNormal(categories).copy(rootMs = rootMs)
        }
    }

    /** 解析脚本里的 __T__ 打点，把耗时拆成 su 启动 / getconf / stat / 循环 四部分，输出到 Logcat。 */
    private fun logBreakdown(output: String, totalMs: Long) {
        val line = output.lineSequence().firstOrNull { it.startsWith("__T__ ") } ?: return
        val parts = line.trim().split(' ')
        if (parts.size < 6) return
        val t0 = parts[1].toDoubleOrNull() ?: return
        val t1 = parts[2].toDoubleOrNull() ?: return
        val t2 = parts[3].toDoubleOrNull() ?: return
        val t3 = parts[4].toDoubleOrNull() ?: return
        val t4 = parts[5].toDoubleOrNull() ?: return
        val getconfMs = ((t1 - t0) * 1000).toLong()
        val statMs = ((t2 - t1) * 1000).toLong()
        val namesMs = ((t3 - t2) * 1000).toLong()
        val procsMs = ((t4 - t3) * 1000).toLong()
        val scriptMs = ((t4 - t0) * 1000).toLong()
        val suMs = totalMs - scriptMs
        Log.d(
            "BranchLensPerf",
            "总=${totalMs}ms su启动≈${suMs}ms | getconf=${getconfMs}ms stat=${statMs}ms 名称=${namesMs}ms 进程=${procsMs}ms 脚本内=${scriptMs}ms",
        )
    }

    private fun snapshotShizuku(categories: Set<ProcessCategory>): ProcessSnapshot {
        if (!ShizukuShell.isAvailable()) return snapshotNormal(categories)
        ensurePackageMap()
        val start = System.currentTimeMillis()
        val output = ShizukuShell.exec(PROC_SCRIPT)
        val ms = System.currentTimeMillis() - start
        return if (containsProcLine(output)) {
            ProcessSnapshot(
                source = DataSource.SHIZUKU,
                processes = parseProcOutput(output, System.currentTimeMillis(), categories),
                rootMs = ms,
            )
        } else {
            snapshotNormal(categories).copy(rootMs = ms)
        }
    }

    private fun snapshotNormal(categories: Set<ProcessCategory>): ProcessSnapshot {
        ensurePackageMap()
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
                line == "__UIDS__" -> section = 1
                line == "__NAMES__" -> section = 3
                line == "__PROCS__" -> section = 2
                section == 1 -> {
                    // "uid /proc/<pid>"
                    val sp = line.indexOf(' ')
                    if (sp <= 0) continue
                    val uid = line.substring(0, sp).toIntOrNull() ?: continue
                    val pid = line.substring(sp + 1).substringAfterLast('/').toIntOrNull() ?: continue
                    uidByPid[pid] = uid
                }
                section == 3 -> {
                    // ps 输出："  PID ARGS"（ARGS 为完整命令行；comm 被内核截断到 15 字符）
                    val t = line.trimStart()
                    val sp = t.indexOf(' ')
                    if (sp <= 0) continue
                    val pid = t.substring(0, sp).toIntOrNull() ?: continue
                    val name = t.substring(sp + 1).trim()
                    if (name.isNotEmpty()) nameByPid[pid] = name
                }
                section == 2 -> {
                    // 原始 stat 行："pid (comm) state ppid ... utime stime ... rss ..."
                    val firstSp = line.indexOf(' ')
                    if (firstSp <= 0) continue
                    val pid = line.substring(0, firstSp).toIntOrNull() ?: continue
                    val open = line.indexOf('(')
                    val close = line.lastIndexOf(')')
                    if (open < 0 || close < open) continue

                    // 只逐 token 扫描需要的三个字段，避免 split 每行产生几十个字符串（降低 GC 压力）
                    var idx = close + 1
                    var count = 0
                    var utime = 0L
                    var stime = 0L
                    var rssPages = 0L
                    val len = line.length
                    while (idx < len) {
                        while (idx < len && line[idx].isWhitespace()) idx++
                        if (idx >= len) break
                        val start = idx
                        while (idx < len && !line[idx].isWhitespace()) idx++
                        count++
                        when (count) {
                            12 -> utime = line.substring(start, idx).toLongOrNull() ?: 0L
                            13 -> stime = line.substring(start, idx).toLongOrNull() ?: 0L
                            22 -> {
                                rssPages = line.substring(start, idx).toLongOrNull() ?: 0L
                                break
                            }
                        }
                    }
                    if (count < 22) continue

                    val totalTicks = utime + stime
                    currentTicks[pid] = totalTicks

                    val uid = uidByPid[pid] ?: 0
                    val info = resolvePackage(uid)
                    val category = categoryOf(info)
                    if (category !in categories) continue

                    // 名字优先用 cmdline 里的完整进程名，取不到再回退到 stat 的 comm
                    val name = nameByPid[pid] ?: line.substring(open + 1, close)

                    val cpu: Float? = if (elapsedSec > 0.0) {
                        val prev = lastTicks[pid]
                        if (prev != null) {
                            ((totalTicks - prev) * 100.0 / (HZ * elapsedSec)).toFloat().coerceAtLeast(0f)
                        } else null
                    } else null

                    val rssKb = rssPages * pageSize / 1024
                    result.add(
                        ProcessInfo(
                            pid = pid,
                            name = name,
                            packageName = info.packageName,
                            appName = info.appName,
                            memKb = rssKb,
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

    // ------------------------------------------------------------------ fallback

    @Suppress("DEPRECATION")
    private fun snapshotFallback(): List<ProcessInfo> {
        val am = appContext.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val running = runCatching { am.runningAppProcesses }.getOrNull() ?: return emptyList()
        val pids = running.map { it.pid }.toIntArray()
        val mems = if (pids.isNotEmpty()) am.getProcessMemoryInfo(pids) else emptyArray()

        return running.mapIndexed { i, p ->
            val info = resolvePackage(p.uid)
            val pkg = info.packageName ?: p.processName.substringBefore(':')
            ProcessInfo(
                pid = p.pid,
                name = p.processName,
                packageName = pkg,
                appName = info.appName ?: pkg,
                memKb = mems.getOrNull(i)?.totalPss?.toLong() ?: 0L,
                cpuPercent = null,
                isSystem = if (info.packageName != null) info.isSystem else true,
                category = categoryOf(info),
            )
        }
    }

    // ------------------------------------------------------------------ utils

    private fun resolvePackage(uid: Int): PkgInfo {
        packageMap[uid]?.let { return it }
        return packageCache.getOrPut(uid) { resolvePackageUncached(uid) }
    }

    private fun resolvePackageUncached(uid: Int): PkgInfo {
        val pm = appContext.packageManager
        val pkgs = runCatching { pm.getPackagesForUid(uid) }.getOrNull()
        if (pkgs.isNullOrEmpty()) return PkgInfo(null, null, uid < 10000)
        val pkg = pkgs[0]
        return runCatching {
            val info = pm.getApplicationInfo(pkg, 0)
            val system = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0 ||
                (info.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
            PkgInfo(pkg, info.loadLabel(pm).toString(), system)
        }.getOrDefault(PkgInfo(pkg, pkg, uid < 10000))
    }

    private fun categoryOf(info: PkgInfo): ProcessCategory = when {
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

    /** 只要输出了形如 "pid (comm) ..." 的原始 stat 行，就说明 root/Shizuku 命令执行成功。 */
    private fun containsProcLine(output: String): Boolean {
        for (line in output.lineSequence()) {
            if (line.length > 1 && line[0].isDigit() && line.contains(" (")) return true
        }
        return false
    }

    private data class PkgInfo(val packageName: String?, val appName: String?, val isSystem: Boolean)

    private companion object {
        const val HZ = 100.0

        // 通过 su / Shizuku shell 执行；'§' 占位符会在运行时替换为 '$'。
        // 性能要点：
        //  - uid 用 `stat -c '%u %n' /proc/[0-9]*` 一次性取目录属主；
        //  - 进程数据用 `cat /proc/[0-9]*/stat` 一次性读出（cat 带缓冲，比 shell 逐字节 read 快百倍）；
        //  - 完整进程名用 `ps -A -o PID,ARGS`（C 程序一次读完，比 shell 循环快得多）；
        //    stat 里的 comm 被内核截断到 15 字符，cmdline 才是完整名；
        //  - 解析工作放到 Kotlin 里做。
        // 另外用 /proc/uptime 打点，输出到 Logcat（tag BranchLensPerf）定位耗时。
        val PROC_SCRIPT = """
            read t0 _ < /proc/uptime
            PAGE=§(getconf PAGE_SIZE 2>/dev/null)
            [ -n "§PAGE" ] || PAGE=4096
            read t1 _ < /proc/uptime
            echo "__PAGE__ §PAGE"
            echo __UIDS__
            stat -c '%u %n' /proc/[0-9]* 2>/dev/null
            read t2 _ < /proc/uptime
            echo __NAMES__
            ps -A -o PID,ARGS 2>/dev/null
            read t3 _ < /proc/uptime
            echo __PROCS__
            cat /proc/[0-9]*/stat 2>/dev/null
            read t4 _ < /proc/uptime
            echo "__T__ §t0 §t1 §t2 §t3 §t4"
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
