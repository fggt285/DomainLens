package com.domainlens.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.domainlens.app.data.cert.CertShResult
import com.domainlens.app.data.RiskAssessment
import com.domainlens.app.data.RiskScorer
import com.domainlens.app.data.ip.AsnLabel
import com.domainlens.app.data.report.ReportChannel
import com.domainlens.app.model.AbuseContact
import com.domainlens.app.model.DomainReport
import com.domainlens.app.model.HealthCheck
import com.domainlens.app.model.ScanStatus
import com.domainlens.app.model.SecurityScan
import com.domainlens.app.util.Correlation
import com.domainlens.app.util.DomainStatus
import com.domainlens.app.ui.components.KeyValueRow
import com.domainlens.app.ui.components.MonoLine
import com.domainlens.app.ui.components.ReportChannelsCard
import com.domainlens.app.ui.components.ReportSection
import com.domainlens.app.util.IpUtil
import com.domainlens.app.ui.components.ScanStatusPill
import com.domainlens.app.ui.components.formatTimestamp
import com.domainlens.app.ui.components.issueAdvice
import com.domainlens.app.ui.components.issueTitle
import com.domainlens.app.ui.components.sourceLabel

/**
 * 详情页：把注册商、日期、状态、NS、托管推断、IP/ASN 与降级提示分区展示。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    report: DomainReport?,
    onBack: () -> Unit,
    onCopy: () -> Unit,
    onRefresh: () -> Unit,
    onCopyEmail: (String) -> Unit,
    onComposeEmail: (String) -> Unit,
    onOpenForm: (String) -> Unit,
    scan: SecurityScan?,
    scanRunning: Boolean,
    aiEnabled: Boolean,
    onAiChange: (Boolean) -> Unit,
    onScan: (Boolean, Boolean) -> Unit,
    onCopyScan: () -> Unit,
    onOpenUrl: (String) -> Unit,
    health: HealthCheck?,
    healthRunning: Boolean,
    onHealthCheck: () -> Unit,
    cert: CertShResult?,
    certLoading: Boolean,
    onLoadCert: () -> Unit,
    ipOptions: List<String>,
    ipScan: SecurityScan?,
    ipScanRunning: Boolean,
    onScanIp: (String) -> Unit,
    onCopyIpScan: () -> Unit,
    peers: List<Correlation.Peer>,
    historyCount: Int,
    reportChannels: List<ReportChannel> = emptyList()
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(report?.domain ?: "域名详情") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(onClick = onCopy, enabled = report != null) {
                        Icon(Icons.Default.ContentCopy, contentDescription = "复制")
                    }
                    IconButton(onClick = onRefresh, enabled = report != null) {
                        Icon(Icons.Default.Refresh, contentDescription = "刷新")
                    }
                }
            )
        }
    ) { padding ->
        if (report == null) {
            Box(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text("结果已被清空，请重新查询")
            }
        } else {
            Column(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 域名自动补全为 https 地址，可直接用浏览器打开核对
                TextButton(onClick = { onOpenUrl(report.httpsUrl) }) {
                    Text(
                        text = report.httpsUrl,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                // 醒目位置：滥用投诉入口放在详情页最上方，便于第一时间复制邮箱或提交表单
                AbuseCard(
                    abuse = report.abuse,
                    onCopyEmail = onCopyEmail,
                    onComposeEmail = onComposeEmail,
                    onOpenForm = onOpenForm
                )

                SecurityCard(
                    domain = report.domain,
                    scan = scan,
                    risk = RiskScorer.assess(
                        scan = scan,
                        whoisMissing = report.registrar == null,
                        dnssecSigned = health?.dnssecSigned,
                        spfMissing = health?.let { it.spfPolicy == null },
                        dmarcMissing = health?.let { it.dmarcPolicy == null }
                    ),
                    running = scanRunning,
                    aiEnabled = aiEnabled,
                    onAiChange = onAiChange,
                    onScan = onScan,
                    onCopyScan = onCopyScan,
                    onOpenUrl = onOpenUrl,
                    ipOptions = report.addresses.map { it.ip },
                    ipScan = ipScan,
                    ipScanRunning = ipScanRunning,
                    onScanIp = onScanIp,
                    onCopyIpScan = onCopyIpScan
                )

                HealthCard(
                    health = health,
                    running = healthRunning,
                    onCheck = onHealthCheck
                )

                ReportSection("注册商") {
                    KeyValueRow("名称", report.registrar?.name ?: "未公开")
                    KeyValueRow("IANA ID", report.registrar?.ianaId)
                    KeyValueRow("WHOIS 服务", report.registrar?.whoisServer)
                    KeyValueRow("滥用邮箱", report.registrar?.abuseEmail)
                }

                ReportSection("关键日期") {
                    KeyValueRow("注册时间", report.events.registered)
                    KeyValueRow("更新时间", report.events.updated)
                    KeyValueRow("到期时间", report.events.expires)
                    if (report.events.registered == null && report.events.expires == null) {
                        Text(
                            text = "注册局未返回日期字段",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (report.changes.isNotEmpty()) {
                    ReportSection("与上次查询的变化（${report.changes.size}）") {
                        report.changes.forEach { change -> MonoLine(change) }
                        Text(
                            text = "基于本地上一次缓存快照对比；首次查询或缓存被清空时不会显示。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                ReportSection("域名状态") {
                    if (report.statuses.isEmpty()) {
                        Text(
                            text = "未返回域名状态",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        report.statuses.forEach { status ->
                            val zh = DomainStatus.zh(status)
                            Column(modifier = Modifier.padding(vertical = 3.dp)) {
                                MonoLine(status)
                                Text(
                                    text = zh ?: "未收录中文释义",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (zh != null) {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    } else {
                                        MaterialTheme.colorScheme.error
                                    }
                                )
                            }
                        }
                    }
                }

                ReportSection("NS 记录（${report.nameServers.size}）") {
                    if (report.nameServers.isEmpty()) {
                        Text(
                            text = "未查询到 NS 记录",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        report.nameServers.forEach { ns -> MonoLine(ns) }
                    }
                }

                ReportSection("托管服务商推断") {
                    val hosting = report.hosting
                    if (hosting == null) {
                        Text(
                            text = "NS 未命中本地映射表，无法推断托管商",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        KeyValueRow("服务商", hosting.provider)
                        KeyValueRow("类型", hosting.category)
                        KeyValueRow("官网", hosting.website)
                        KeyValueRow("命中规则", hosting.matchedRule)
                        KeyValueRow("置信度", "${(hosting.confidence * 100).toInt()}%")
                        Text(
                            text = "依据 NS 后缀规则推断，仅供参考；托管服务商与注册商可能不是同一家。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                ReportSection("A 记录与 ASN（${report.addresses.size}）") {
                    if (report.addresses.isEmpty()) {
                        Text(
                            text = "未查询到 A 记录",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        report.addresses.forEach { address ->
                            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                MonoLine(address.ip)
                                val detail = listOfNotNull(
                                    address.asn,
                                    AsnLabel.label(address.organization),
                                    address.country
                                ).joinToString(" · ")
                                if (detail.isNotBlank()) {
                                    Text(
                                        text = detail,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                if (peers.isNotEmpty() || historyCount > 1) {
                    ReportSection("关联发现与历史") {
                        if (historyCount > 1) {
                            Text(
                                text = "本次会话已查询该域名 $historyCount 次（历史快照按会话记录）。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        peers.forEach { peer ->
                            KeyValueRow(peer.domain, peer.reason)
                        }
                        Text(
                            text = "关联仅基于本次结果的共用 NS、注册邮箱与 /24 网段；证书覆盖的子域见下方「证书日志」。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                CertCard(
                    cert = cert,
                    loading = certLoading,
                    onLoad = onLoadCert
                )

                if (report.issues.isNotEmpty()) {
                    ReportSection("提示与降级说明") {
                        report.issues.forEach { issue ->
                            Text(
                                text = "${issueTitle(issue)}：${issue.message}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                text = issueAdvice(issue.code),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Text(
                    text = "数据来源 ${sourceLabel(report.source)} · 查询于 ${formatTimestamp(report.fetchedAt)}（缓存 24 小时）",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // 报告的最下面：全球滥用举报与儿童保护通道
                ReportChannelsCard(channels = reportChannels, onOpenUrl = onOpenForm)
            }
        }
    }
}

/**
 * 滥用投诉卡片。展示顺序固定为：
 * 1) 投诉邮箱（RDAP/WHOIS 实际返回）；
 * 2) 注册商专属投诉表单，未收录时明确写“未收录”；
 * 3) 通用合规投诉入口，永远排在最后，仅作兜底。
 */
@Composable
private fun AbuseCard(
    abuse: AbuseContact?,
    onCopyEmail: (String) -> Unit,
    onComposeEmail: (String) -> Unit,
    onOpenForm: (String) -> Unit
) {
    val email = abuse?.email
    val formUrl = abuse?.formUrl
    val genericUrl = abuse?.genericFormUrl

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = "滥用投诉（Abuse）",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(8.dp))

            // 1) 投诉邮箱
            if (email != null) {
                Text("投诉邮箱", style = MaterialTheme.typography.labelMedium)
                Text(
                    text = email,
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace)
                )
                abuse?.emailSource?.let { source ->
                    Text(
                        text = "来源：$source" + (abuse?.formSource?.let { " · 表单映射：$it" } ?: ""),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Row {
                    TextButton(onClick = { onCopyEmail(email) }) { Text("复制邮箱") }
                    TextButton(onClick = { onComposeEmail(email) }) { Text("写邮件投诉") }
                }
            } else {
                Text("未获取到滥用投诉邮箱", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    text = "RDAP 与 WHOIS 都没有返回滥用联系人邮箱，可能是注册局未公开，或该 TLD 的响应字段不同。",
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Spacer(Modifier.height(10.dp))

            // 2) 注册商专属表单
            Text("注册商投诉表单", style = MaterialTheme.typography.labelMedium)
            if (formUrl != null) {
                Button(
                    onClick = { onOpenForm(formUrl) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("打开表单" + (abuse?.formProvider?.let { " · $it" } ?: ""))
                }
                abuse?.formBasis?.let { basis ->
                    Text(text = "匹配依据：$basis", style = MaterialTheme.typography.bodySmall)
                }
            } else {
                Text(
                    text = "未收录",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "该注册商的专属投诉表单未收录，可复制上方邮箱直接投诉；下方通用入口仅作兜底。",
                    style = MaterialTheme.typography.bodySmall
                )
            }

            // 3) 通用合规入口：固定最后
            if (genericUrl != null) {
                Spacer(Modifier.height(10.dp))
                Text("通用合规投诉入口（最后兜底）", style = MaterialTheme.typography.labelMedium)
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                            append("ICANN 只受理注册商/注册局违反合同义务的投诉\n")
                        }
                        append("可受理：不回应滥用（恶意软件、钓鱼）报告、续费与转移违规、WHOIS 展示问题。\n")
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                            append("不受理：网站内容纠纷、垃圾邮件、访问问题、域名所有权（抢注）争议")
                        }
                        append("；ccTLD 不归 ICANN 管辖，需联系对应注册管理机构。")
                    },
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedButton(
                    onClick = { onOpenForm(genericUrl) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(abuse?.genericProvider ?: "通用投诉入口")
                }
                abuse?.genericNote?.let { note ->
                    Text(text = note, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

/**
 * 安全扫描卡片：展示各厂商结论与总体判定。
 * 未配置密钥的厂商会显示“未配置”，不参与总体判定；不做任何静态兜底的“安全”结论。
 */
@Composable
private fun SecurityCard(
    domain: String,
    scan: SecurityScan?,
    risk: RiskAssessment,
    running: Boolean,
    aiEnabled: Boolean,
    onAiChange: (Boolean) -> Unit,
    onScan: (Boolean, Boolean) -> Unit,
    onCopyScan: () -> Unit,
    onOpenUrl: (String) -> Unit,
    ipOptions: List<String>,
    ipScan: SecurityScan?,
    ipScanRunning: Boolean,
    onScanIp: (String) -> Unit,
    onCopyIpScan: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "安全扫描",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                if (scan != null) ScanStatusPill(scan.overall)
            }
            if (!risk.isUnknown) {
                val levelText = when (risk.level) {
                    RiskAssessment.LEVEL_HIGH -> "高风险"
                    RiskAssessment.LEVEL_MEDIUM -> "中风险"
                    else -> "低风险"
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "风险评分 ${risk.score} / 100 · $levelText",
                        style = MaterialTheme.typography.bodyMedium,
                        color = when (risk.level) {
                            RiskAssessment.LEVEL_HIGH -> MaterialTheme.colorScheme.error
                            RiskAssessment.LEVEL_MEDIUM -> MaterialTheme.colorScheme.tertiary
                            else -> MaterialTheme.colorScheme.primary
                        }
                    )
                }
                if (risk.reasons.isNotEmpty()) {
                    Text(
                        text = "评分依据：" + risk.reasons.joinToString("；"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            var showAllResults by remember(scan?.scannedAt) { mutableStateOf(false) }
            Spacer(Modifier.height(8.dp))

            when {
                running && scan == null -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "正在扫描 $domain …",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                scan == null -> {
                    Text(
                        text = "尚未扫描。免密钥来源（DNSBL + 多个公开黑名单订阅源）可直接检查；配置密钥后可加入 VirusTotal 多引擎判定。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                else -> {
                    Text(
                        text = "已检查 ${scan.results.size} 个来源，命中 ${scan.hitCount} 个；其中 ${scan.checkedCount} 个给出了明确结论。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (scan.overall == ScanStatus.SUSPICIOUS) {
                        Text(
                            text = "「可疑」多为历史关联或弱信号（例如曾被用于跳转、标签含可疑家族），" +
                                "仅供人工复核，不代表该域名当前一定存在恶意行为。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    val shownResults = if (showAllResults) scan.results else scan.results.take(5)
                    shownResults.forEach { result ->
                        Column(modifier = Modifier.padding(vertical = 6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = result.vendorName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                ScanStatusPill(result.status)
                            }
                            Text(
                                text = result.summary,
                                style = MaterialTheme.typography.bodySmall
                            )
                            result.detail?.let { detail ->
                                Text(
                                    text = detail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            result.referenceUrl?.let { url ->
                                TextButton(onClick = { onOpenUrl(url) }) { Text("查看厂商页面") }
                            }
                        }
                    }
                    Text(
                        text = "扫描于 ${formatTimestamp(scan.scannedAt)}" +
                            (if (scan.fromCache) "（缓存，6 小时内）" else ""),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "结论来自各厂商公开接口，仅供参考；未配置密钥的厂商不参与判定。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("AI 解读是否为恶意网站", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = if (aiEnabled) {
                            "深度扫描时会把各来源结论交给 AI 复核；AI 判恶意即标恶意。"
                        } else {
                            "开启后扫描会调用设置页配置的 AI 模型（不配置则不调用）。"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = aiEnabled, onCheckedChange = onAiChange, enabled = !running)
            }

            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = { onScan(false, aiEnabled) }, enabled = !running) {
                    Text(if (scan == null) "开始扫描" else "重新扫描")
                }
                Spacer(Modifier.width(8.dp))
                Button(onClick = { onScan(true, aiEnabled) }, enabled = !running) {
                    Text("深度扫描")
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onCopyScan, enabled = scan != null) { Text("复制") }
            }

            if (scan != null && scan.results.size > 5) {
                TextButton(onClick = { showAllResults = !showAllResults }) {
                    Text(
                        if (showAllResults) "收起来源" else
                            "展开全部 ${scan.results.size} 个来源（当前显示 5 个）"
                    )
                }
            }
            TextButton(onClick = onCopyIpScan, enabled = ipScan != null) { Text("复制 IP 扫描结论") }

            Spacer(Modifier.height(10.dp))
            Text("扫描 IP", style = MaterialTheme.typography.labelMedium)
            var ipInput by remember { mutableStateOf(ipOptions.firstOrNull().orEmpty()) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = ipInput,
                    onValueChange = { ipInput = it },
                    label = { Text("IPv4 / IPv6 地址") },
                    singleLine = true,
                    isError = ipInput.isNotBlank() && !IpUtil.isValid(ipInput),
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = { onScanIp(ipInput.trim()) },
                    enabled = !ipScanRunning && IpUtil.isValid(ipInput)
                ) {
                    Text("扫描")
                }
            }
            IpUtil.problem(ipInput)?.takeIf { ipInput.isNotBlank() }?.let { problem ->
                Text(
                    text = problem,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            if (ipOptions.isNotEmpty()) {
                Row {
                    ipOptions.take(3).forEach { ip ->
                        TextButton(onClick = { ipInput = ip; onScanIp(ip) }) { Text(ip) }
                    }
                }
            }
            ipScan?.let { result ->
                Text(
                    text = "IP 扫描结果（${result.domain}）：命中 ${result.hitCount} / 已检查 ${result.checkedCount}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                result.results.forEach { item ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = item.vendorName,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        ScanStatusPill(item.status)
                    }
                    Text(
                        text = item.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    item.referenceUrl?.let { url ->
                        TextButton(onClick = { onOpenUrl(url) }) { Text("查看厂商页面") }
                    }
                }
            }
        }
    }
}

/**
 * 健康体检卡片：DNSSEC / MX / HTTP / TLS。
 * 未体检时不自动发请求，避免打开详情就产生额外的网络与证书握手开销。
 */
@Composable
private fun HealthCard(
    health: HealthCheck?,
    running: Boolean,
    onCheck: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = "域名健康体检",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(8.dp))

            when {
                running -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "正在检查 DNSSEC / MX / SPF / DMARC / HTTP / TLS …",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                health == null -> {
                    Text(
                        text = "点击下方按钮检查：DNSSEC 签名、MX 收信能力、HTTP 跳转链路、TLS 证书剩余天数。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                else -> {
                    KeyValueRow(
                        "DNSSEC",
                        if (health.dnssecSigned) {
                            "已签名（DNSKEY + DS 均在）"
                        } else {
                            "未签名（DNSKEY ${if (health.dnskeyFound) "有" else "无"}，DS ${if (health.dsFound) "有" else "无"}）"
                        }
                    )
                    KeyValueRow(
                        "MX",
                        health.mx.joinToString("、").ifBlank { "无 MX 记录（该域名通常不收邮件）" }
                    )
                    KeyValueRow(
                        "SPF",
                        health.spfPolicy?.let { "已配置，all 策略 $it" } ?: "未发现 SPF 记录"
                    )
                    KeyValueRow(
                        "DMARC",
                        health.dmarcPolicy?.let { "已配置，p=$it" } ?: "未发现 DMARC 记录"
                    )
                    KeyValueRow(
                        "HTTP",
                        health.httpStatus?.let { code ->
                            "HTTP $code" + if (health.redirects > 0) "，跳转 ${health.redirects} 次" else ""
                        } ?: "不可达"
                    )
                    KeyValueRow("最终地址", health.finalUrl)
                    KeyValueRow("Server", health.serverHeader)
                    KeyValueRow("CDN 标识", health.cdn)
                    if (health.redirectChain.size > 1) {
                        KeyValueRow(
                            "跳转链",
                            health.redirectChain.joinToString(" → ")
                        )
                    }
                    if (health.certChainLength > 0) {
                        KeyValueRow("证书链", "${health.certChainLength} 张（含中间证书）")
                    }
                    KeyValueRow("TLS 颁发者", health.tlsIssuer)
                    KeyValueRow(
                        "证书剩余",
                        health.tlsDaysLeft?.let { days ->
                            if (days < 0) "已过期 ${-days} 天" else "$days 天"
                        }
                    )
                    health.error?.let { error ->
                        Text(
                            text = "部分检查失败：$error",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    Text(
                        text = "检查于 ${formatTimestamp(health.checkedAt)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            Button(onClick = onCheck, enabled = !running) {
                Text(if (health == null) "开始体检" else "重新体检")
            }
        }
    }
}

/**
 * 证书透明日志卡片：crt.sh 免费、无认证，偶发 502，客户端已做重试与 24h 缓存。
 * 只展示可核验的 CN / 签发者 / SAN / 有效期，不做“证书是否可信”的推断。
 */
@Composable
private fun CertCard(
    cert: CertShResult?,
    loading: Boolean,
    onLoad: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = "证书日志（crt.sh）",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(8.dp))

            when {
                loading -> Text(
                    text = "正在查询证书透明日志…",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                cert == null -> Text(
                    text = "通过 crt.sh 查询历史证书，可看到签发者、覆盖的子域（SAN）与有效期，用于关联子域排查。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                cert.entries.isEmpty() -> Text(
                    text = "未查到该域名的证书记录。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                else -> {
                    KeyValueRow("证书数", "${cert.entries.size} 张")
                    KeyValueRow("覆盖名称", "${cert.uniqueNames.size} 个")
                    val issuers = cert.entries.mapNotNull { it.issuer }.distinct().take(3)
                    if (issuers.isNotEmpty()) {
                        KeyValueRow("签发者", issuers.joinToString("； "))
                    }
                    cert.entries.mapNotNull { it.notAfter }.maxOrNull()?.let { latest ->
                        KeyValueRow("最近到期", latest)
                    }
                    if (cert.uniqueNames.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        cert.uniqueNames.take(12).forEach { name -> MonoLine(name) }
                        if (cert.uniqueNames.size > 12) {
                            Text(
                                text = "…… 其余 ${cert.uniqueNames.size - 12} 个名称未展示",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Text(
                        text = "数据来源 crt.sh" + if (cert.fromCache) "（24 小时缓存）" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = onLoad, enabled = !loading) {
                Text(if (cert == null) "查询证书日志" else "刷新证书日志")
            }
        }
    }
}
