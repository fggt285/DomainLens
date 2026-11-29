package com.domainlens.app.export

import com.domainlens.app.data.report.ReportChannel
import com.domainlens.app.model.DomainReport
import com.domainlens.app.model.ScanStatus
import com.domainlens.app.model.SecurityScan
import com.domainlens.app.util.DomainStatus
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 导出与复制文本的生成逻辑。
 * CSV 采用标准双引号转义；JSON 直接复用缓存同款序列化模型，便于二次处理。
 */
object ReportExporter {

    private val TIMESTAMP = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US)
    private val TIME_FORMAT = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)

    private val HEADERS = listOf(
        "domain", "registrar", "iana_id", "registered", "updated", "expires",
        "statuses", "statuses_zh", "changes", "name_servers", "abuse_email", "abuse_form_url", "abuse_generic_form_url",
        "hosting_provider", "hosting_category",
        "hosting_matched_rule", "hosting_confidence", "ip_addresses",
        "asn", "organization", "source", "fetched_at", "issues"
    )

    fun fileName(prefix: String, extension: String): String =
        "$prefix-${TIMESTAMP.format(Date())}.$extension"

    fun toCsv(reports: List<DomainReport>): String {
        val builder = StringBuilder()
        builder.append(HEADERS.joinToString(",")).append('\n')
        reports.forEach { report ->
            val row = listOf(
                report.domain,
                report.registrar?.name,
                report.registrar?.ianaId,
                report.events.registered,
                report.events.updated,
                report.events.expires,
                report.statuses.joinToString(";"),
                report.statuses.joinToString(";") { DomainStatus.zhOrRaw(it) },
                report.changes.joinToString(";"),
                report.nameServers.joinToString(";"),
                report.abuse?.email,
                report.abuse?.formUrl,
                report.abuse?.genericFormUrl,
                report.hosting?.provider,
                report.hosting?.category,
                report.hosting?.matchedRule,
                report.hosting?.let { "%.0f%%".format(Locale.US, it.confidence * 100) },
                report.addresses.joinToString(";") { it.ip },
                report.addresses.mapNotNull { it.asn }.distinct().joinToString(";"),
                report.addresses.mapNotNull { it.organization }.distinct().joinToString(";"),
                report.source.name,
                TIME_FORMAT.format(Date(report.fetchedAt)),
                report.issues.joinToString(";") { it.message }
            )
            builder.append(row.joinToString(",") { cell(it) }).append('\n')
        }
        return builder.toString()
    }

    fun toJson(reports: List<DomainReport>, json: Json): String =
        json.encodeToString(reports)

    /** 详情页“复制”使用的纯文本格式 */
    fun toPlainText(report: DomainReport, channels: List<ReportChannel> = emptyList()): String = buildString {
        appendLine("域名: ${report.domain}")
        appendLine("注册商: ${report.registrar?.name ?: "未公开"}")
        report.registrar?.ianaId?.let { appendLine("IANA ID: $it") }
        report.registrar?.abuseEmail?.let { appendLine("滥用邮箱: $it") }
        appendLine("注册时间: ${report.events.registered ?: "—"}")
        appendLine("更新时间: ${report.events.updated ?: "—"}")
        appendLine("到期时间: ${report.events.expires ?: "—"}")
        appendLine(
            "域名状态: " + report.statuses.joinToString(", ") { DomainStatus.zhOrRaw(it) }.ifEmpty { "—" }
        )
        appendLine("NS: ${report.nameServers.joinToString(", ").ifEmpty { "—" }}")
        appendLine("滥用投诉邮箱: ${report.abuse?.email ?: "未公开"}")
        report.abuse?.formUrl?.let { url ->
            appendLine(
                "投诉表单: $url" +
                    (report.abuse?.formProvider?.let { "（$it" } ?: "（") +
                    (if (report.abuse?.formIsGeneric == true) " · 通用入口）" else "）")
            )
        }
        report.hosting?.let {
            appendLine("托管推断: ${it.provider}${it.category?.let { c -> "（$c）" } ?: ""}")
            appendLine("推断依据: NS 命中 ${it.matchedRule}，置信度 ${(it.confidence * 100).toInt()}%")
        }
        if (report.addresses.isNotEmpty()) {
            appendLine("A 记录: ${report.addresses.joinToString(", ") { a -> a.ip + (a.asn?.let { " ($it)" } ?: "") }}")
        }
        if (report.changes.isNotEmpty()) {
            appendLine("与上次查询的变化:")
            report.changes.forEach { appendLine("  · $it") }
        }
        report.issues.forEach { appendLine("提示: ${it.message}") }
        report.abuse?.genericFormUrl?.let { url ->
            appendLine("通用投诉入口: $url（通用兜底，非注册商专属）")
        }
        appendLine("数据来源: ${report.source.name} · 查询时间: ${TIME_FORMAT.format(Date(report.fetchedAt))}")
        if (channels.isNotEmpty()) {
            appendLine()
            fun kindLabel(kind: String) = when (kind) {
                "csam" -> "儿童保护"
                "regional" -> "地区"
                "lookup" -> "查询渠道"
                else -> "滥用举报"
            }
            val reportChannels = channels.filter { it.group != ReportChannel.GROUP_LOOKUP }
            val lookupChannels = channels.filter { it.group == ReportChannel.GROUP_LOOKUP }
            if (reportChannels.isNotEmpty()) {
                appendLine("举报与保护通道（应用只提供入口，不代提交）:")
                reportChannels.forEach { channel ->
                    appendLine(
                        "  · ${channel.name}（" + kindLabel(channel.kind) +
                            (channel.scope?.let { " · $it" } ?: "") + "）: ${channel.url}"
                    )
                }
            }
            if (lookupChannels.isNotEmpty()) {
                appendLine("恶意网址查询渠道（人工复核用）:")
                lookupChannels.forEach { channel ->
                    appendLine("  · ${channel.name}: ${channel.url}")
                }
            }
        }
    }

    /** Markdown 报告：适合贴进工单、Wiki 或聊天工具 */
    fun toMarkdown(
        reports: List<DomainReport>,
        scans: Map<String, SecurityScan> = emptyMap(),
        channels: List<ReportChannel> = emptyList()
    ): String {
        val builder = StringBuilder()
        builder.append("# 域名查询报告\n\n")
        builder.append("生成时间：").append(TIME_FORMAT.format(Date())).append("\n\n")
        reports.forEach { report ->
            builder.append("## ").append(report.domain).append("\n\n")
            builder.append("- 注册商：").append(report.registrar?.name ?: "未公开")
            report.registrar?.ianaId?.let { builder.append("（IANA ").append(it).append("）") }
            builder.append("\n")
            builder.append("- 注册时间：").append(report.events.registered ?: "—").append("\n")
            builder.append("- 到期时间：").append(report.events.expires ?: "—").append("\n")
            builder.append("- 更新时间：").append(report.events.updated ?: "—").append("\n")
            if (report.statuses.isNotEmpty()) {
                builder.append("- 域名状态：")
                    .append(report.statuses.joinToString("、") { DomainStatus.zhOrRaw(it) })
                    .append("\n")
            }
            if (report.nameServers.isNotEmpty()) {
                builder.append("- NS：").append(report.nameServers.joinToString("、")).append("\n")
            }
            report.hosting?.let {
                builder.append("- 托管推断：").append(it.provider)
                    .append("（置信度 ").append((it.confidence * 100).toInt()).append("%）")
                    .append("\n")
            }
            report.abuse?.email?.let { builder.append("- 滥用投诉邮箱：").append(it).append("\n") }
            report.abuse?.formUrl?.let { builder.append("- 投诉表单：").append(it).append("\n") }
            if (report.addresses.isNotEmpty()) {
                builder.append("- A 记录：")
                    .append(report.addresses.joinToString("、") { a ->
                        a.ip + (a.asn?.let { " ($it)" } ?: "")
                    })
                    .append("\n")
            }
            report.changes.takeIf { it.isNotEmpty() }?.let { changes ->
                builder.append("- 与上次查询的变化：").append(changes.joinToString("；")).append("\n")
            }
            report.issues.takeIf { it.isNotEmpty() }?.let { issues ->
                builder.append("- 提示：").append(issues.joinToString("；") { it.message }).append("\n")
            }
            scans[report.domain]?.let { scan ->
                builder.append("\n### 安全扫描（总体：").append(overallLabel(scan.overall)).append("）\n\n")
                builder.append("| 厂商 | 结论 | 说明 |\n| --- | --- | --- |\n")
                scan.results.forEach { result ->
                    builder.append("| ").append(result.vendorName)
                        .append(" | ").append(scanStatusText(result.status))
                        .append(" | ").append(result.summary.replace("|", "/"))
                        .append(" |\n")
                }
                builder.append("\n")
            }
            builder.append("\n")
        }
        if (channels.isNotEmpty()) {
            fun kindLabel(kind: String) = when (kind) {
                "csam" -> "儿童保护"
                "regional" -> "地区"
                "lookup" -> "查询渠道"
                else -> "滥用举报"
            }
            val reportChannels = channels.filter { it.group != ReportChannel.GROUP_LOOKUP }
            val lookupChannels = channels.filter { it.group == ReportChannel.GROUP_LOOKUP }
            if (reportChannels.isNotEmpty()) {
                builder.append("## 举报与保护通道\n\n")
                builder.append("应用只提供入口，不代用户提交举报。\n\n")
                reportChannels.forEach { channel ->
                    builder.append("- [").append(channel.name).append("](").append(channel.url).append(")")
                        .append("（").append(kindLabel(channel.kind))
                    channel.scope?.let { builder.append(" · ").append(it) }
                    builder.append("）")
                    channel.note?.let { builder.append("：").append(it) }
                    builder.append("\n")
                }
            }
            if (lookupChannels.isNotEmpty()) {
                builder.append("\n## 恶意网址查询渠道\n\n")
                lookupChannels.forEach { channel ->
                    builder.append("- [").append(channel.name).append("](").append(channel.url).append(")")
                    channel.note?.let { builder.append("：").append(it) }
                    builder.append("\n")
                }
            }
            builder.append("\n")
        }
        return builder.toString()
    }

    /** 安全扫描结论的纯文本形式，用于详情页一键复制 */
    fun toScanText(scan: SecurityScan): String = buildString {
        appendLine("域名: ${scan.domain}")
        appendLine("总体判定: ${overallLabel(scan.overall)}")
        appendLine("扫描时间: ${TIME_FORMAT.format(Date(scan.scannedAt))}" + if (scan.fromCache) "（缓存）" else "")
        scan.results.forEach { result ->
            appendLine("- ${result.vendorName}: ${scanStatusText(result.status)} — ${result.summary}")
            result.detail?.let { appendLine("  $it") }
        }
        appendLine("说明: 结论来自各厂商公开接口，仅供参考；未配置密钥的厂商不参与判定。")
    }

    private fun overallLabel(status: ScanStatus): String = when (status) {
        ScanStatus.CLEAN -> "未发现风险"
        ScanStatus.SUSPICIOUS -> "可疑"
        ScanStatus.MALICIOUS -> "恶意"
        ScanStatus.UNKNOWN -> "无结论"
        ScanStatus.NOT_CONFIGURED -> "未配置"
        ScanStatus.ERROR -> "查询失败"
        ScanStatus.RATE_LIMITED -> "被限流"
    }

    private fun scanStatusText(status: ScanStatus): String = when (status) {
        ScanStatus.CLEAN -> "未发现风险"
        ScanStatus.SUSPICIOUS -> "可疑"
        ScanStatus.MALICIOUS -> "恶意"
        ScanStatus.UNKNOWN -> "无结论"
        ScanStatus.NOT_CONFIGURED -> "未配置密钥"
        ScanStatus.ERROR -> "查询失败"
        ScanStatus.RATE_LIMITED -> "被限流"
    }

    private fun cell(value: String?): String {
        val text = value.orEmpty().replace("\r", " ").replace("\n", " ")
        val needsQuote = text.contains(',') || text.contains('"') || text.contains(';')
        return if (needsQuote) "\"${text.replace("\"", "\"\"")}\"" else text
    }
}