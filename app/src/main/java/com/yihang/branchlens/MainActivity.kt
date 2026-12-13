package com.yihang.branchlens

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.yihang.branchlens.ui.BranchLensApp
import com.yihang.branchlens.ui.ProcessViewModel
import com.yihang.branchlens.util.AppLog

class MainActivity : ComponentActivity() {

    private val viewModel: ProcessViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 读取「保存日志」开关，让关于页的设置从启动时生效
        AppLog.init(this)
        enableEdgeToEdge()
        setContent {
            BranchLensApp(viewModel)
        }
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
