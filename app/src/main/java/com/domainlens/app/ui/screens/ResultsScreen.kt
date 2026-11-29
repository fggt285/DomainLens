package com.domainlens.app.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import com.domainlens.app.ui.i18n.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.domainlens.app.data.repo.BatchEntry
import com.domainlens.app.export.ReportExporter
import com.domainlens.app.model.IssueCode
import com.domainlens.app.model.LookupResult
import com.domainlens.app.model.ScanStatus
import com.domainlens.app.model.SecurityScan
import com.domainlens.app.ui.components.Pill
import com.domainlens.app.ui.components.ScanStatusPill
import com.domainlens.app.ui.components.issueAdvice
import com.domainlens.app.ui.components.issueTitle
import com.domainlens.app.ui.components.sourceLabel
import com.domainlens.app.vm.UiState

/**
 * 结果列表页：一个域名一张卡片，失败条目直接给出原因与处置建议。
 * 导出走 SAF（CreateDocument），不申请存储权限。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResultsScreen(
    state: UiState,
    scans: Map<String, SecurityScan>,
    onBack: () -> Unit,
    onOpenDetail: (String) -> Unit,
    onExportCsv: (Uri) -> Unit,
    onExportJson: (Uri) -> Unit,
    onExportMarkdown: (Uri) -> Unit,
    onShare: () -> Unit,
    onCopyAll: () -> Unit,
    onOpenForm: (String) -> Unit,
    onRetryFailed: () -> Unit,
    onClearResults: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val csvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri -> uri?.let(onExportCsv) }

    val jsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> uri?.let(onExportJson) }

    val markdownLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/markdown")
    ) { uri -> uri?.let(onExportMarkdown) }

    var menuExpanded by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var filter by remember { mutableStateOf(ResultFilter.ALL) }
    val failedCount = state.entries.count { it.result is LookupResult.Failure }
    val visibleEntries = remember(state.entries, scans, filter) {
        state.entries.filter { filter.matches(it, scans) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("查询结果") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = "更多")
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("导出 CSV") },
                            onClick = {
                                menuExpanded = false
                                csvLauncher.launch(ReportExporter.fileName("domainlens", "csv"))
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("导出 JSON") },
                            onClick = {
                                menuExpanded = false
                                jsonLauncher.launch(ReportExporter.fileName("domainlens", "json"))
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("导出 Markdown 报告") },
                            onClick = {
                                menuExpanded = false
                                markdownLauncher.launch(ReportExporter.fileName("domainlens", "md"))
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("分享（CSV 附件）") },
                            onClick = { menuExpanded = false; onShare() }
                        )
                        DropdownMenuItem(
                            text = { Text("复制全部文本") },
                            onClick = { menuExpanded = false; onCopyAll() }
                        )
                        if (failedCount > 0) {
                            DropdownMenuItem(
                                text = { Text("重试失败（$failedCount）") },
                                onClick = { menuExpanded = false; onRetryFailed() }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("清空结果") },
                            onClick = { menuExpanded = false; showClearConfirm = true }
                        )
                        DropdownMenuItem(
                            text = { Text("设置") },
                            onClick = { menuExpanded = false; onOpenSettings() }
                        )
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            if (state.total > 0) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (state.running) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(
                            text = if (state.running) {
                                "查询中 ${state.completed}/${state.total}"
                            } else {
                                "已完成 ${state.completed}/${state.total}"
                            },
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    // 使用确定性进度：查询中随完成数增长，结束后定格在 100%，不再循环动画
                    val fraction = if (state.total == 0) {
                        0f
                    } else {
                        (state.completed.toFloat() / state.total).coerceIn(0f, 1f)
                    }
                    LinearProgressIndicator(
                        progress = { fraction },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            if (state.entries.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "还没有结果，返回输入页开始查询",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                // 批量结果本地筛选：不用导出也能快速定位异常
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ResultFilter.values().forEach { option ->
                        FilterChip(
                            selected = filter == option,
                            onClick = { filter = option },
                            label = {
                                Text(
                                    "${option.label} ${state.entries.count { option.matches(it, scans) }}"
                                )
                            }
                        )
                    }
                }
                if (visibleEntries.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "当前筛选下没有结果，可切回「全部」",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(items = visibleEntries, key = { it.domain }) { entry ->
                        ResultCard(
                            entry = entry,
                            scan = (entry.result as? LookupResult.Success)
                                ?.report?.domain?.let { scans[it] },
                            onOpenForm = onOpenForm,
                            onClick = {
                                if (entry.result is LookupResult.Success) onOpenDetail(entry.domain)
                            }
                        )
                    }
                }
                }
            }

            state.message?.let { message ->
                Text(
                    text = message,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("清空全部结果？") },
            text = { Text("会移除当前列表与页面上的扫描结论，缓存不受影响。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearConfirm = false
                        onClearResults()
                    }
                ) { Text("清空") }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text("取消") }
            }
        )
    }
}

/** 结果页筛选口径：只做内存过滤，不改动查询结果本身 */
private enum class ResultFilter(val label: String) {
    ALL("全部"),
    RISKY("有风险"),
    NO_WHOIS("无 WHOIS 数据");

    fun matches(entry: BatchEntry, scans: Map<String, SecurityScan>): Boolean = when (this) {
        ALL -> true
        RISKY -> {
            val scan = (entry.result as? LookupResult.Success)?.report?.domain
                ?.let { scans[it] }?.overall
            scan == ScanStatus.MALICIOUS || scan == ScanStatus.SUSPICIOUS ||
                (entry.result as? LookupResult.Failure)?.issue?.code == IssueCode.RATE_LIMITED
        }

        NO_WHOIS -> when (val result = entry.result) {
            is LookupResult.Failure -> result.issue.code in setOf(
                IssueCode.NO_WHOIS_DATA, IssueCode.DOMAIN_NOT_FOUND,
                IssueCode.TLD_UNSUPPORTED, IssueCode.SERVER_ERROR,
                IssueCode.RATE_LIMITED, IssueCode.NO_NETWORK, IssueCode.TIMEOUT
            )

            is LookupResult.Success -> result.report.issues.any {
                it.code == IssueCode.NO_WHOIS_DATA || it.code == IssueCode.DOMAIN_NOT_FOUND
            }
        }
    }
}

@Composable
private fun ResultCard(
    entry: BatchEntry,
    scan: SecurityScan?,
    onOpenForm: (String) -> Unit,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = entry.result is LookupResult.Success, onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = entry.domain,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                when (val result = entry.result) {
                    is LookupResult.Success -> Pill(
                        text = sourceLabel(result.report.source) + if (result.fromCache) " · 缓存" else ""
                    )

                    is LookupResult.Failure -> Pill(
                        text = issueTitle(result.issue),
                        background = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }

            when (val result = entry.result) {
                is LookupResult.Success -> {
                    val report = result.report
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = report.registrar?.name ?: "注册商未公开",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    report.registrar?.ianaId?.let { iana ->
                        Text(
                            text = "IANA ID $iana",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        report.hosting?.let { Pill("托管：${it.provider}") }
                        if (report.nameServers.isNotEmpty()) {
                            Pill("NS ${report.nameServers.size}")
                        }
                        if (report.addresses.isNotEmpty()) {
                            Pill("IP ${report.addresses.size}")
                        }
                        scan?.let { ScanStatusPill(it.overall) }
                    }
                    // 列表里也给出投诉入口：邮箱可读，表单可一键打开
                    report.abuse?.let { abuse ->
                        Spacer(Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "投诉邮箱：${abuse.email ?: "未公开"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            val url = abuse.formUrl
                            if (url != null) {
                                TextButton(onClick = { onOpenForm(url) }) { Text("投诉表单") }
                            } else {
                                Text(
                                    text = "表单未收录",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "到期：${report.events.expires ?: "—"}",
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Default
                    )
                    if (report.issues.isNotEmpty()) {
                        Text(
                            text = "提示：" + report.issues.joinToString("；") { issueTitle(it) },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }

                is LookupResult.Failure -> {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = result.issue.message,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = issueAdvice(result.issue.code),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}