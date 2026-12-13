package com.yihang.branchlens.data

import android.util.Log
import java.util.concurrent.TimeUnit

/**
 * root 命令执行器：通过 `su -c "命令"` 一次性执行。
 * 兼容 Magisk / KernelSU / APatch / SuperSU。
 */
class RootShell {

    private var suBinary: String? = null

    private companion object {
        const val TAG = "BranchLensRoot"
        const val SU_TIMEOUT_SECONDS = 20L
        val SU_CANDIDATES = arrayOf(
            "/system/bin/su",
            "/system/xbin/su",
            "/sbin/su",
            "/su/bin/su",
            "/data/adb/ksu/bin/su",   // KernelSU
            "/data/adb/ap/bin/su",    // APatch
            "su",                      // 兜底：PATH 里的 su
        )
    }

    /** 是否可用（root 且 uid 为 0）。 */
    fun isAvailable(): Boolean = exec("id").contains("uid=0")

    fun exec(command: String): String {
        val su = suBinary ?: findSu() ?: return ""
        return try {
            val process = ProcessBuilder(su, "-c", command)
                .redirectErrorStream(true)
                .start()
            process.outputStream.close()
            // su 在等待授权弹窗时可能永久挂起；后台线程负责排空输出，主线程只等有限时间，
            // 超时就强杀子进程，避免整个进程列表轮询被一个卡死的 su 拖住。
            val output = StringBuilder()
            val reader = Thread {
                try {
                    output.append(process.inputStream.bufferedReader().readText())
                } catch (_: Throwable) {
                    // 进程被强杀时管道会断开，忽略
                }
            }.apply { isDaemon = true; start() }
            val finished = runCatching { process.waitFor(SU_TIMEOUT_SECONDS, TimeUnit.SECONDS) }
                .getOrDefault(false)
            if (!finished) {
                Log.w(TAG, "su timeout after ${SU_TIMEOUT_SECONDS}s, killing process")
                process.destroyForcibly()
            }
            reader.join(500)
            output.toString()
        } catch (e: Exception) {
            Log.w(TAG, "exec failed: ${e.message}")
            ""
        }
    }

    private fun findSu(): String? {
        for (candidate in SU_CANDIDATES) {
            try {
                val process = ProcessBuilder(candidate, "-c", "id")
                    .redirectErrorStream(true)
                    .start()
                process.outputStream.close()
                val output = process.inputStream.bufferedReader().use { it.readText() }
                process.waitFor()
                Log.d(TAG, "try su=$candidate output=$output")
                if (output.contains("uid=0")) {
                    suBinary = candidate
                    return candidate
                }
            } catch (e: Exception) {
                Log.d(TAG, "try su=$candidate failed: ${e.message}")
            }
        }
        return null
    }

    fun close() {
        suBinary = null
    }

    /** 启动时后台预热：提前探测可用的 su 路径，避免首次切 Root 模式时才检测。 */
    fun warmUp() {
        findSu()
    }
}
