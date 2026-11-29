package com.domainlens.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import com.domainlens.app.ui.i18n.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.domainlens.app.data.report.ReportChannel
import com.domainlens.app.model.IssueCode
import com.domainlens.app.model.ScanVendorResult
import com.domainlens.app.model.ScanStatus
import com.domainlens.app.model.QueryIssue
import com.domainlens.app.model.WhoisSource
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 小标签（来源、托管商、NS 数量等） */
@Composable
fun Pill(
    text: String,
    background: Color = MaterialTheme.colorScheme.secondaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onSecondaryContainer
) {
    Box(
        modifier = Modifier
            .background(background, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = contentColor,
            maxLines = 1
        )
    }
}

/** 详情页的“字段名 + 值”一行 */
@Composable
fun KeyValueRow(label: String, value: String?) {
    if (value.isNullOrBlank()) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(92.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
fun MonoLine(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace)
    )
}

@Composable
fun ReportSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}

fun scanStatusLabel(status: ScanStatus): String = when (status) {
    ScanStatus.CLEAN -> "未发现风险"
    ScanStatus.SUSPICIOUS -> "可疑"
    ScanStatus.MALICIOUS -> "恶意"
    ScanStatus.UNKNOWN -> "无结论"
    ScanStatus.NOT_CONFIGURED -> "未配置"
    ScanStatus.ERROR -> "查询失败"
    ScanStatus.RATE_LIMITED -> "被限流"
}

@Composable
fun ScanStatusPill(status: ScanStatus) {
    val (bg, fg) = when (status) {
        ScanStatus.MALICIOUS -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        ScanStatus.SUSPICIOUS -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        ScanStatus.CLEAN -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        else -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Pill(text = scanStatusLabel(status), background = bg, contentColor = fg)
}

private val TIME_FORMAT = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)

fun formatTimestamp(timestamp: Long): String =
    if (timestamp <= 0L) "—" else TIME_FORMAT.format(Date(timestamp))

fun sourceLabel(source: WhoisSource): String = when (source) {
    WhoisSource.RDAP -> "RDAP"
    WhoisSource.WHOIS_TCP -> "WHOIS 43"
    WhoisSource.NONE -> "未知来源"
}

fun issueTitle(issue: QueryIssue): String = when (issue.code) {
    IssueCode.INVALID_DOMAIN -> "域名格式无效"
    IssueCode.NO_WHOIS_DATA -> "无 WHOIS 数据"
    IssueCode.RATE_LIMITED -> "被限流"
    IssueCode.DOMAIN_NOT_FOUND -> "域名未注册"
    IssueCode.TLD_UNSUPPORTED -> "TLD 不支持"
    IssueCode.NO_NETWORK -> "无网络"
    IssueCode.TIMEOUT -> "查询超时"
    IssueCode.SERVER_ERROR -> "服务器错误"
    IssueCode.DNS_FAILED -> "DNS 失败"
    IssueCode.ASN_FAILED -> "ASN 查询失败"
    IssueCode.DATA_SOURCE_FALLBACK -> "数据源已回退"
}

fun issueAdvice(code: IssueCode): String = when (code) {
    IssueCode.INVALID_DOMAIN -> "检查拼写，示例：example.com；支持中文域名（自动转 punycode）"
    IssueCode.NO_WHOIS_DATA -> "注册局未公开注册信息，属正常现象，可换 TLD 再试"
    IssueCode.RATE_LIMITED -> "请求过于频繁：请等待 5–10 秒后重试，并把设置页并发数降到 2–3"
    IssueCode.DOMAIN_NOT_FOUND -> "确认域名是否已注册；新注册域名可能有延迟"
    IssueCode.TLD_UNSUPPORTED -> "该后缀缺少公开 RDAP/WHOIS，可在设置页更新 WHOIS 服务器表"
    IssueCode.NO_NETWORK -> "检查 Wi-Fi / 移动数据与代理设置后重试"
    IssueCode.TIMEOUT -> "移动网络可能封锁 43 端口；可降低并发后重试，或换用 Wi-Fi"
    IssueCode.SERVER_ERROR -> "注册局服务暂时异常，稍后重试"
    IssueCode.DNS_FAILED -> "DNS 可能被拦截或无解析记录，不影响注册商信息"
    IssueCode.ASN_FAILED -> "免费 ASN 接口可能被限流，仅影响 IP 归属展示"
    IssueCode.DATA_SOURCE_FALLBACK -> "所选 RDAP 数据源不覆盖该后缀，本次已自动改用 rdap.org 引导；可在设置页切回「自动」"
}
/**
 * 报告最下方的全球举报入口：普通滥用、儿童性虐待内容、地区性举报分开列。
 * 应用只做跳转，不代用户提交任何内容。
 */
@Composable
fun ReportChannelsCard(
    channels: List<ReportChannel>,
    onOpenUrl: (String) -> Unit
) {
    if (channels.isEmpty()) return
    val reportChannels = channels.filter { it.group != ReportChannel.GROUP_LOOKUP }
    val lookupChannels = channels.filter { it.group == ReportChannel.GROUP_LOOKUP }
    var reportsExpanded by rememberSaveable { mutableStateOf(false) }
    var lookupsExpanded by rememberSaveable { mutableStateOf(false) }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = "举报与保护通道",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "只有确实构成滥用或儿童性虐待内容时才需要提交报告；应用只提供入口，不会代你提交。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            if (reportChannels.isNotEmpty()) {
                Text(
                    text = "共 ${reportChannels.size} 个入口，默认收起。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(onClick = { reportsExpanded = !reportsExpanded }) {
                    Text(
                        if (reportsExpanded) {
                            "收起举报入口"
                        } else {
                            "展开举报入口（${reportChannels.size}）"
                        }
                    )
                }
                if (reportsExpanded) {
                    reportChannels.forEach { channel ->
                        ChannelRow(channel = channel, onOpenUrl = onOpenUrl, actionLabel = "打开举报入口")
                    }
                }
            }

            if (lookupChannels.isNotEmpty()) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
                Text(
                    text = "恶意网址查询渠道",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "共 ${lookupChannels.size} 个站点：查域名 / 网址信誉、是否被挂马、是否被钓鱼或恶意库收录。" +
                        "默认收起，点下面按钮展开。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(onClick = { lookupsExpanded = !lookupsExpanded }) {
                    Text(
                        if (lookupsExpanded) {
                            "收起查询渠道"
                        } else {
                            "展开查询渠道（${lookupChannels.size}）"
                        }
                    )
                }
                if (lookupsExpanded) {
                    lookupChannels.forEach { channel ->
                        ChannelRow(channel = channel, onOpenUrl = onOpenUrl, actionLabel = "打开查询渠道")
                    }
                }
            }
        }
    }
}

/** 单条通道：名称 + 分类标签 + 说明 + 跳转按钮 */
@Composable
private fun ChannelRow(
    channel: ReportChannel,
    onOpenUrl: (String) -> Unit,
    actionLabel: String
) {
    val kindLabel = when (channel.kind) {
        "csam" -> "儿童保护"
        "regional" -> "地区"
        "lookup" -> "查询渠道"
        else -> "滥用举报"
    }
    val isSensitive = channel.kind == "csam"
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = channel.name,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f)
            )
            Pill(
                text = listOfNotNull(kindLabel, channel.scope).joinToString(" · "),
                background = if (isSensitive) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    MaterialTheme.colorScheme.secondaryContainer
                },
                contentColor = if (isSensitive) {
                    MaterialTheme.colorScheme.onErrorContainer
                } else {
                    MaterialTheme.colorScheme.onSecondaryContainer
                }
            )
        }
        channel.note?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        OutlinedButton(onClick = { onOpenUrl(channel.url) }) { Text(actionLabel) }
    }
}

/**
 * 密钥输入框：默认掩码显示，点右侧小眼睛才临时显示明文。
 * 所有第三方 API key / Token 都走这里，避免设置页截屏就泄露密钥。
 */
@Composable
fun SecretField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier.fillMaxWidth(),
    placeholder: String? = null
) {
    var visible by rememberSaveable(value) { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it) } },
        singleLine = true,
        visualTransformation = if (visible) {
            VisualTransformation.None
        } else {
            PasswordVisualTransformation()
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        trailingIcon = {
            IconButton(onClick = { visible = !visible }) {
                Icon(
                    imageVector = if (visible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                    contentDescription = if (visible) "隐藏密钥" else "显示密钥"
                )
            }
        },
        modifier = modifier
    )
}
