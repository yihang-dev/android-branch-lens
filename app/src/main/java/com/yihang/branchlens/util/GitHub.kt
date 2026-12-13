package com.yihang.branchlens.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.yihang.branchlens.R
import com.yihang.branchlens.ui.widgets.AppSnackbar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * GitHub 交互：源码 / 版本页跳转、Release 检查与安装包下载。
 */
object GitHub {

    const val REPO = "yihang-dev/android-branch-lens"

    val isConfigured: Boolean get() = REPO.isNotBlank()

    val repoUrl: String get() = "https://github.com/$REPO"

    val releasesUrl: String get() = "$repoUrl/releases"

    /** 一条 Release 的关键信息。 */
    data class ReleaseInfo(
        val version: String,
        val notes: String,
        val pageUrl: String,
        val apkUrl: String?,
        val apkName: String,
    )

    fun appVersion(context: Context): String = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0"
    }.getOrDefault("1.0")

    fun appVersionCode(context: Context): Long = runCatching {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
            info.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            info.versionCode.toLong()
        }
    }.getOrDefault(0L)

    /** 版本信息文案：「稳定版 · 1.0 (1)」/「预览版 · 1.0 (1)」。 */
    fun versionInfo(context: Context): String {
        val format = if (isDebuggable(context)) {
            R.string.settings_version_info_preview
        } else {
            R.string.settings_version_info_stable
        }
        return context.getString(format, appVersion(context), appVersionCode(context))
    }

    /** 应用是否可调试（决定版本信息里显示「稳定版」还是「预览版」）。 */
    fun isDebuggable(context: Context): Boolean = runCatching {
        (context.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0
    }.getOrDefault(false)

    fun openSource(context: Context) {
        if (!isConfigured) {
            AppSnackbar.show(context.getString(R.string.about_repository_unconfigured))
            return
        }
        openUrl(context, repoUrl)
    }

    fun openReleases(context: Context) {
        if (!isConfigured) {
            AppSnackbar.show(context.getString(R.string.about_repository_unconfigured))
            return
        }
        openUrl(context, releasesUrl)
    }

    fun openUrl(context: Context, url: String) {
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }.onFailure { AppSnackbar.show(context.getString(R.string.link_open_failed)) }
    }

    /** 拉取最新 Release；未配置仓库、无网络或解析失败都返回 null。 */
    suspend fun latestRelease(): ReleaseInfo? = withContext(Dispatchers.IO) {
        if (!isConfigured) return@withContext null
        runCatching {
            val body = httpGet("https://api.github.com/repos/$REPO/releases/latest")
            val json = JSONObject(body)
            val tag = json.optString("tag_name").trim().trimStart('v', 'V')
            if (tag.isBlank()) return@runCatching null

            var apkUrl: String? = null
            var apkName = "BranchLens-$tag.apk"
            val assets = json.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name")
                    if (name.endsWith(".apk", ignoreCase = true)) {
                        apkUrl = asset.optString("browser_download_url").ifBlank { null }
                        if (apkUrl != null) apkName = name
                        break
                    }
                }
            }
            ReleaseInfo(
                version = tag,
                notes = json.optString("body"),
                pageUrl = json.optString("html_url").ifBlank { releasesUrl },
                apkUrl = apkUrl,
                apkName = apkName,
            )
        }.getOrNull()
    }

    /** 下载安装包到 `cacheDir/update/`，[onProgress] 回传 0-100 的进度。 */
    suspend fun downloadApk(
        context: Context,
        release: ReleaseInfo,
        onProgress: (Int) -> Unit,
    ): File? = withContext(Dispatchers.IO) {
        val url = release.apkUrl ?: return@withContext null
        runCatching {
            val dir = File(context.cacheDir, "update").apply { mkdirs() }
            dir.listFiles()?.forEach { it.delete() }
            val target = File(dir, release.apkName)

            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                instanceFollowRedirects = true
                requestMethod = "GET"
                setRequestProperty("Accept", "application/octet-stream")
            }
            conn.connect()
            val total = conn.contentLengthLong
            conn.inputStream.use { input ->
                target.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var written = 0L
                    var lastPercent = -1
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        written += read
                        if (total > 0) {
                            val percent = (written * 100 / total).toInt()
                            if (percent != lastPercent) {
                                lastPercent = percent
                                onProgress(percent)
                            }
                        }
                    }
                    output.flush()
                }
            }
            conn.disconnect()
            if (total > 0 && target.length() != total) {
                target.delete()
                null
            } else {
                onProgress(100)
                target
            }
        }.getOrNull()
    }

    private fun httpGet(url: String): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            setRequestProperty("Accept", "application/vnd.github+json")
            connectTimeout = 10_000
            readTimeout = 15_000
        }
        return try {
            conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}
