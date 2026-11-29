package com.domainlens.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.domainlens.app.ui.components.KeyValueRow
import com.domainlens.app.ui.i18n.AppLanguage

/**
 * 关于页：应用名称、版本、包名、构建类型与界面语言切换。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(
    language: AppLanguage,
    appName: String,
    versionName: String,
    versionCode: Int,
    packageName: String,
    buildType: String,
    onLanguageChange: (AppLanguage) -> Unit,
    onOpenChangelog: () -> Unit,
    onOpenLegal: () -> Unit,
    onBack: () -> Unit
) {
    val english = language == AppLanguage.EN
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (english) "About" else "关于") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(text = appName, style = MaterialTheme.typography.headlineSmall)
                    Text(
                        text = if (english) {
                            "Domain registrar, hosting and threat-intel lookup"
                        } else {
                            "域名注册商、托管与威胁情报查询工具"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    KeyValueRow(if (english) "Version" else "版本", "$versionName ($versionCode)")
                    KeyValueRow(if (english) "Package" else "包名", packageName)
                    KeyValueRow(if (english) "Build type" else "构建类型", buildType)
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = if (english) "Interface language" else "界面语言",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        FilterChip(
                            selected = language == AppLanguage.ZH,
                            onClick = { onLanguageChange(AppLanguage.ZH) },
                            label = { Text("简体中文") }
                        )
                        Spacer(Modifier.width(8.dp))
                        FilterChip(
                            selected = language == AppLanguage.EN,
                            onClick = { onLanguageChange(AppLanguage.EN) },
                            label = { Text("English") }
                        )
                    }
                    Text(
                        text = if (english) {
                            "Applies immediately; only in-app text is affected."
                        } else {
                            "切换后立即生效，只影响应用内文案。"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = if (english) "Release history" else "更新记录",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = if (english) {
                            "See what changed in each version."
                        } else {
                            "查看每个版本具体改了什么。"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(onClick = onOpenChangelog) {
                        Text(if (english) "View release notes" else "查看更新历史")
                    }
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = if (english) "Terms & privacy" else "条款与隐私",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = if (english) {
                            "Reference-only data, acceptable use and what stays on your device."
                        } else {
                            "结论仅供参考、合理使用范围，以及哪些数据只留在本机。"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(onClick = onOpenLegal) {
                        Text(if (english) "Read terms & privacy" else "查看条款与隐私")
                    }
                }
            }

            Text(
                text = if (english) {
                    "Data comes from public RDAP / WHOIS, DNS and third-party threat-intel APIs. " +
                        "Verdicts are reference only and never substitute for your own verification; " +
                        "use the app only for lawful purposes and respect each service's terms. " +
                        "No keys or queries leave your device except to those services."
                } else {
                    "数据来自公开 RDAP / WHOIS、DNS 与第三方威胁情报接口；结论仅供参考，不能替代你自己的核实。" +
                        "请仅用于合法目的并遵守各服务条款。除上述服务外，密钥与查询内容都只留在本机。"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
        }
    }
}
