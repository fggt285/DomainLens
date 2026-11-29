package com.domainlens.app.ui.screens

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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import com.domainlens.app.ui.i18n.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.domainlens.app.model.ScanStatus
import com.domainlens.app.model.SecurityScan
import com.domainlens.app.ui.components.ScanStatusPill
import com.domainlens.app.ui.components.formatTimestamp

/**
 * 威胁情报专查页：跳过 RDAP / WHOIS 注册信息，直接对输入的域名跑深度威胁情报。
 * 适合“只想知道这个域名是不是恶意”的场景，省掉一次注册信息查询与可能的限流。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IntelOnlyScreen(
    targets: List<String>,
    scans: Map<String, SecurityScan>,
    scanRunning: Set<String>,
    running: Boolean,
    aiEnabled: Boolean,
    onAiChange: (Boolean) -> Unit,
    onRun: () -> Unit,
    onBack: () -> Unit,
    onOpenUrl: (String) -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("威胁情报查询") },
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
                .padding(16.dp)
        ) {
            Text(
                text = "只查威胁情报，不查询注册商与注册日期。会调用你已配置的需密钥厂商，并可选 AI 复核。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("AI 解读", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = "AI 判恶意时直接标为恶意；未配置 AI 模型则跳过这一步。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = aiEnabled, onCheckedChange = onAiChange, enabled = !running)
            }

            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(onClick = onRun, enabled = !running && targets.isNotEmpty()) {
                    if (running) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(if (scans.isEmpty()) "开始情报查询" else "重新查询")
                }
                Spacer(Modifier.width(8.dp))
                Text("${targets.size} 个域名", style = MaterialTheme.typography.bodySmall)
            }

            if (targets.isEmpty()) {
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "请先在首页输入域名，再点「只查威胁情报」。",
                    style = MaterialTheme.typography.bodyMedium
                )
                return@Column
            }

            Spacer(Modifier.height(12.dp))
            targets.forEach { domain ->
                val scan = scans[domain]
                val isRunning = scanRunning.contains(domain) || (running && scan == null)
                Card(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = domain,
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.weight(1f)
                            )
                            when {
                                isRunning -> CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp), strokeWidth = 2.dp
                                )
                                scan != null -> ScanStatusPill(scan.overall)
                            }
                        }

                        when {
                            isRunning -> {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "正在查询各情报来源…",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            scan == null -> {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "尚未查询。点上方按钮开始。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            else -> {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "已检查 ${scan.results.size} 个来源，命中 ${scan.hitCount} 个；" +
                                        "${scan.checkedCount} 个给出了明确结论。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                scan.results.forEach { item ->
                                    Column(modifier = Modifier.padding(vertical = 5.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = item.vendorName,
                                                style = MaterialTheme.typography.bodyMedium,
                                                modifier = Modifier.weight(1f)
                                            )
                                            ScanStatusPill(item.status)
                                        }
                                        Text(text = item.summary, style = MaterialTheme.typography.bodySmall)
                                        item.detail?.let { detail ->
                                            Text(
                                                text = detail,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        item.referenceUrl?.let { url ->
                                            TextButton(onClick = { onOpenUrl(url) }) {
                                                Text("查看厂商页面")
                                            }
                                        }
                                    }
                                }
                                Text(
                                    text = "查询于 ${formatTimestamp(scan.scannedAt)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = "提示：情报来源均为第三方结论，未配置密钥的厂商不会参与判定；" +
                    "没有任何来源给出结论时显示「无结论」，不等同于安全。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (scans.values.any { it.overall == ScanStatus.MALICIOUS }) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "存在被判恶意的域名，建议先在首页做完整查询拿到注册商信息，再按举报入口提交报告。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}