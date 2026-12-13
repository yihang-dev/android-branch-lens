package com.yihang.branchlens.util

import android.content.Context
import com.yihang.branchlens.data.AppSettings
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 极简文件日志。
 *
 * 关于页「调试」卡片里的「保存日志」开关控制它：打开后把运行日志追加到
 * `filesDir/logs/branchlens.log`，「导出日志」再通过 FileProvider 分享出去。
 * 写入失败一律静默，日志本身绝不能影响主流程。
 */
object AppLog {

    private const val FILE_NAME = "branchlens.log"
    private const val MAX_BYTES = 512L * 1024

    @Volatile
    var enabled: Boolean = false
        private set

    private var logDir: File? = null
    private val timeFormat = SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US)

    fun init(context: Context) {
        val app = context.applicationContext
        logDir = File(app.filesDir, "logs").also { dir ->
            try {
                dir.mkdirs()
            } catch (_: Throwable) {
                // 目录创建失败时静默
            }
        }
        enabled = AppSettings.logEnabled(app)
    }

    fun setEnabled(context: Context, on: Boolean) {
        val app = context.applicationContext
        enabled = on
        AppSettings.setLogEnabled(app, on)
        if (on) {
            init(app)
            d("AppLog", "文件日志已开启 · 版本 ${GitHub.appVersion(app)}")
        }
    }

    fun d(tag: String, message: String) = write("D", tag, message)

    fun e(tag: String, message: String) = write("E", tag, message)

    /** 最新日志文件；没有产生过日志时返回 null。 */
    fun latestFile(context: Context): File? {
        val dir = logDir ?: File(context.applicationContext.filesDir, "logs")
        val file = File(dir, FILE_NAME)
        return file.takeIf { it.isFile && it.length() > 0 }
    }

    private fun write(level: String, tag: String, message: String) {
        if (!enabled) return
        synchronized(this) {
            val dir = logDir ?: return
            try {
                val file = File(dir, FILE_NAME)
                rotateIfNeeded(file)
                val line = "${timeFormat.format(Date())} $level/$tag: $message\n"
                file.appendText(line)
            } catch (_: Throwable) {
                // 写入失败静默
            }
        }
    }

    private fun rotateIfNeeded(file: File) {
        if (!file.isFile || file.length() < MAX_BYTES) return
        val backup = File(file.parentFile, "$FILE_NAME.1")
        try {
            if (backup.exists()) backup.delete()
            file.renameTo(backup)
        } catch (_: Throwable) {
            // 轮转失败静默
        }
    }
}
