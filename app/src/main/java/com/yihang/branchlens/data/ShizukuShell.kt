package com.yihang.branchlens.data

import android.content.pm.PackageManager
import rikka.shizuku.Shizuku

/**
 * 通过 Shizuku 以 shell(ADB) 权限执行命令。
 *
 * 说明：Shizuku API 13.x 中 `Shizuku.newProcess` 已标记废弃并转为私有方法
 * （计划在 API 14 移除），因此这里用反射调用，保证在 13.1.5 上可用。
 */
object ShizukuShell {

    /** Shizuku / Sui 服务是否正在运行。 */
    fun serviceRunning(): Boolean = runCatching { Shizuku.pingBinder() }.getOrDefault(false)

    /** 服务已运行且已获得授权。 */
    fun isAvailable(): Boolean = runCatching {
        Shizuku.pingBinder() &&
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    }.getOrDefault(false)

    /** 请求 Shizuku 授权，结果通过 OnRequestPermissionResultListener 回调。 */
    fun requestPermission(requestCode: Int) {
        try {
            Shizuku.requestPermission(requestCode)
        } catch (_: Throwable) {
            // 服务异常时忽略
        }
    }

    /** 一次性执行命令并返回 stdout。 */
    fun exec(command: String): String = runCatching {
        val process = newProcess(arrayOf("sh", "-c", command)) ?: return ""
        // 后台排空 stderr，避免缓冲区写满导致死锁
        val errDrain = Thread {
            try {
                // 逐块排空 stderr，避免缓冲区写满导致死锁；内容本身不需要
                val buffer = ByteArray(4096)
                while (process.errorStream.read(buffer) != -1) {
                    // 丢弃
                }
            } catch (_: Throwable) {
                // 管道已关闭时忽略
            }
        }.apply { isDaemon = true; start() }
        val stdout = process.inputStream.bufferedReader().use { it.readText() }
        try {
            process.waitFor()
        } catch (_: Throwable) {
            // 进程已被回收时忽略
        }
        try {
            errDrain.join(1000)
        } catch (_: Throwable) {
            // 线程中断时忽略
        }
        stdout
    }.getOrDefault("")

    private fun newProcess(cmd: Array<String>): Process? = runCatching {
        val method = Shizuku::class.java.getDeclaredMethod(
            "newProcess",
            Array<String>::class.java,
            Array<String>::class.java,
            String::class.java,
        )
        method.isAccessible = true
        method.invoke(null, cmd, null, null) as? Process
    }.getOrNull()
}
