package com.domainlens.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.domainlens.app.ui.DomainLensNavHost
import com.domainlens.app.vm.MainViewModel
import com.domainlens.app.ui.theme.DomainLensTheme
import com.domainlens.app.util.ShareInbox

/**
 * 单 Activity 架构：所有页面由 Compose 导航承载。
 * 同时接收系统分享（ACTION_SEND / text/plain），把文本里的域名带进输入页。
 */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleShareIntent(intent)
        setContent {
            val viewModel: MainViewModel = viewModel()
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            DomainLensTheme(dynamicColor = settings.dynamicColor) {
                DomainLensNavHost(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShareIntent(intent)
    }

    private fun handleShareIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND) return
        if (intent.type?.startsWith("text/") != true) return
        ShareInbox.offer(intent.getStringExtra(Intent.EXTRA_TEXT))
    }
}