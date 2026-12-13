package com.yihang.branchlens

import android.content.Context
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.yihang.branchlens.data.AppLanguage
import com.yihang.branchlens.ui.BranchLensApp
import com.yihang.branchlens.ui.ProcessViewModel
import com.yihang.branchlens.util.AppLog

class MainActivity : ComponentActivity() {

    private val viewModel: ProcessViewModel by viewModels()
    private var languageTag by mutableStateOf("")

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLanguage.localizedContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 读取「保存日志」开关，让关于页的设置从启动时生效
        AppLog.init(this)
        enableEdgeToEdge()
        languageTag = AppLanguage.selectedTag(this)
        setContent {
            BranchLensApp(
                viewModel = viewModel,
                languageTag = languageTag,
                onLanguageChange = { tag ->
                    if (tag != languageTag) {
                        AppLanguage.select(this, tag)
                        languageTag = tag
                        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) recreate()
                    }
                },
            )
        }
    }

    override fun onResume() {
        super.onResume()
        languageTag = AppLanguage.selectedTag(this)
    }

    override fun onStart() {
        super.onStart()
        // 回到前台才开始每秒轮询
        viewModel.startPolling()
    }

    override fun onStop() {
        super.onStop()
        // 进入后台停止轮询，省内存/CPU
        viewModel.stopPolling()
    }
}
