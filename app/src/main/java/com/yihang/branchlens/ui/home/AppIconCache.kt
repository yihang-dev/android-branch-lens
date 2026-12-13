package com.yihang.branchlens.ui.home

import android.content.Context
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 应用图标缓存（异步加载）。
 *
 * `PackageManager.getApplicationIcon` 要走 IPC，`toBitmap` 还要解码位图。
 * 放在组合里同步执行时，一屏几十个应用会累积成几百毫秒的主线程阻塞 ——
 * 切换页面时的停顿、滑动掉帧都是它造成的。
 *
 * 现在组合时只读缓存：没有就返回 null 并在后台加载，
 * 通过 [mutableStateMapOf] 让加载完成后对应的行自动重组。
 */
internal object AppIconCache {

    private val cache = mutableStateMapOf<String, ImageBitmap?>()
    private val loading = mutableSetOf<String>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun get(context: Context, packageName: String?): ImageBitmap? {
        if (packageName == null) return null
        val cached = cache[packageName]
        if (cached != null) return cached

        if (loading.add(packageName)) {
            val appContext = context.applicationContext
            scope.launch {
                val bitmap = withContext(Dispatchers.Default) {
                    runCatching {
                        appContext.packageManager.getApplicationIcon(packageName)
                            .toBitmap(width = 96, height = 96)
                            .asImageBitmap()
                    }.getOrNull()
                }
                cache[packageName] = bitmap
            }
        }
        return null
    }
}
