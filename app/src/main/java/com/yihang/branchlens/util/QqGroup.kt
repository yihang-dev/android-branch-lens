package com.yihang.branchlens.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.yihang.branchlens.R
import com.yihang.branchlens.ui.widgets.AppSnackbar

/** QQ 群入口（关于页「获取更新」的备用渠道）。优先直接跳入 QQ，失败时再打开官方链接。 */
object QqGroup {

    private const val NUMBER = "1135583299"
    private const val JOIN_URL = "https://qm.qq.com/q/wCmaF34TzW"
    private const val QQ_SCHEME =
        "mqqapi://card/show_pslcard?src_type=internal&version=1&uin=$NUMBER&card_type=group&source=qrcode"

    fun open(context: Context) {
        val appContext = context.applicationContext
        val qqIntent = Intent(Intent.ACTION_VIEW, Uri.parse(QQ_SCHEME))
            .setPackage("com.tencent.mobileqq")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        try {
            appContext.startActivity(qqIntent)
            return
        } catch (_: Exception) {
            // QQ 不可用或无法处理 scheme，继续尝试官方加群链接
        }

        try {
            appContext.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(JOIN_URL))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        } catch (_: Exception) {
            val clipboard = appContext.getSystemService(ClipboardManager::class.java)
            clipboard?.setPrimaryClip(ClipData.newPlainText(context.getString(R.string.qq_clipboard_label), NUMBER))
            AppSnackbar.show(context.getString(R.string.qq_join_failed, NUMBER))
        }
    }
}
