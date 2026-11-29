package com.domainlens.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.domainlens.app.ui.i18n.AppLanguage

private data class OssComponent(
    val name: String,
    val license: String,
    val descZh: String,
    val descEn: String
)

/**
 * 开源软件声明：列出实际打进 APK 的第三方组件与许可证，并可查看许可证全文。
 * 组件清单与 app/build.gradle.kts 的依赖保持一致；新增依赖时同步这里与 assets/licenses。
 */
private val COMPONENTS = listOf(
    OssComponent(
        name = "AndroidX（core-ktx / activity-compose / lifecycle / navigation-compose / datastore-preferences）",
        license = "Apache-2.0",
        descZh = "界面基础库、生命周期、Compose 导航与 DataStore 本机设置存储。",
        descEn = "UI foundation, lifecycle, Compose navigation and DataStore for on-device settings."
    ),
    OssComponent(
        name = "Jetpack Compose（ui / material3 / material-icons-extended）",
        license = "Apache-2.0",
        descZh = "声明式界面运行时、Material 3 组件与图标。",
        descEn = "Declarative UI runtime, Material 3 components and icons."
    ),
    OssComponent(
        name = "Room（runtime / ktx / compiler）",
        license = "Apache-2.0",
        descZh = "本机查询缓存（RDAP / WHOIS 结果，默认 24 小时）。",
        descEn = "On-device query cache for RDAP / WHOIS results (24 hours by default)."
    ),
    OssComponent(
        name = "Kotlin 标准库 / kotlinx.coroutines / kotlinx.serialization",
        license = "Apache-2.0",
        descZh = "语言运行时、协程与 JSON 序列化（解析 RDAP、情报与配置文件）。",
        descEn = "Language runtime, coroutines and JSON serialization for RDAP, intel and config files."
    ),
    OssComponent(
        name = "OkHttp / Okio / okhttp-logging-interceptor",
        license = "Apache-2.0",
        descZh = "HTTP 客户端与 debug 构建的连接日志。",
        descEn = "HTTP client and connection logging in debug builds."
    ),
    OssComponent(
        name = "Retrofit 2",
        license = "Apache-2.0",
        descZh = "RDAP 接口的声明式调用。",
        descEn = "Declarative RDAP API calls."
    ),
    OssComponent(
        name = "dnsjava 2.1.9",
        license = "BSD-2-Clause",
        descZh = "NS / A 记录查询，直接按 DNS 协议解析，不依赖系统隐藏行为。",
        descEn = "NS / A record lookups over the DNS protocol instead of hidden system APIs."
    ),
    OssComponent(
        name = "JUnit 4.13.2",
        license = "EPL-1.0",
        descZh = "仅用于单元测试，不打包进 APK。",
        descEn = "Unit tests only; not bundled into the APK."
    )
)

private data class LicenseDoc(val titleZh: String, val titleEn: String, val asset: String)

private val LICENSE_DOCS = listOf(
    LicenseDoc("Apache License 2.0 全文", "Apache License 2.0 (full text)", "licenses/apache-2.0.txt"),
    LicenseDoc("BSD 2-Clause 全文（dnsjava）", "BSD 2-Clause (dnsjava)", "licenses/bsd-2-clause.txt"),
    LicenseDoc("本项目 LICENSE（Apache-2.0）", "Project LICENSE (Apache-2.0)", "licenses/domainlens-license.txt")
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OssLicensesScreen(
    language: AppLanguage,
    onBack: () -> Unit
) {
    val english = language == AppLanguage.EN
    var openDoc by remember { mutableStateOf<LicenseDoc?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (english) "Open-source notices" else "开源软件声明") },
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (english) {
                    "This app uses the open-source software listed below. Thanks to every author. " +
                        "Full license texts ship with the APK and can be opened here."
                } else {
                    "本应用在开发中使用了以下开源软件，谨向所有作者致谢。完整许可声明随 APK 一起分发，可点此查看全文。"
                },
                style = MaterialTheme.typography.bodyMedium
            )

            Text(
                text = if (english) "1. Open-source software used" else "一、本应用使用的开源软件",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                    COMPONENTS.forEachIndexed { index, component ->
                        if (index > 0) HorizontalDivider()
                        Column(modifier = Modifier.padding(vertical = 10.dp)) {
                            Row(verticalAlignment = Alignment.Top) {
                                Text(
                                    text = component.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.height(0.dp))
                                Text(
                                    text = component.license,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                text = if (english) component.descEn else component.descZh,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Text(
                text = if (english) "2. Full license texts" else "二、完整许可声明全文",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                    LICENSE_DOCS.forEachIndexed { index, doc ->
                        if (index > 0) HorizontalDivider()
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp)
                        ) {
                            Text(
                                text = if (english) doc.titleEn else doc.titleZh,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { openDoc = doc }) {
                                Text(if (english) "View" else "查看")
                                Icon(
                                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = null
                                )
                            }
                        }
                    }
                }
            }

            Text(
                text = if (english) {
                    "Names and trademarks belong to their owners. No component is modified except as noted above; " +
                        "this list is kept in sync with app/build.gradle.kts."
                } else {
                    "名称与商标归各自所有者。除上述说明外，未对组件做修改；本清单与 app/build.gradle.kts 的依赖保持同步。"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    openDoc?.let { doc ->
        LicenseTextDialog(doc = doc, english = english, onDismiss = { openDoc = null })
    }
}

@Composable
private fun LicenseTextDialog(doc: LicenseDoc, english: Boolean, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val text = remember(doc.asset) {
        runCatching {
            context.assets.open(doc.asset).bufferedReader().use { it.readText() }
        }.getOrElse { "无法读取许可证全文：${doc.asset}" }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (english) doc.titleEn else doc.titleZh) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(if (english) "Close" else "关闭") }
        }
    )
}