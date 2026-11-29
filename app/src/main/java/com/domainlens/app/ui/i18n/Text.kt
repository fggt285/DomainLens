package com.domainlens.app.ui.i18n

import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text as MaterialText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit

/**
 * 应用内语言。默认未设置（首次启动必须选），选中后写入 DataStore。
 * 只做应用内文案切换，不改变系统语言与系统弹窗。
 */
enum class AppLanguage(val code: String, val displayName: String) {
    ZH("zh", "简体中文"),
    EN("en", "English");

    companion object {
        fun fromCode(code: String?): AppLanguage = when (code?.lowercase()) {
            "en" -> EN
            else -> ZH
        }
    }
}

/**
 * 文案翻译：以中文原文为 key 查英文表，查不到就回退中文。
 * 这样既有代码里的中文文案不用改结构就能英文化，也保证漏译时界面不会出现空白。
 */
class Tr(val language: AppLanguage) {

    fun of(zh: String): String {
        if (language != AppLanguage.EN) return zh
        EN[zh]?.let { return it }
        PATTERNS.forEach { (regex, build) ->
            val match = regex.matchEntire(zh)
            if (match != null) return build(match)
        }
        return zh
    }

    private companion object {
        val EN: Map<String, String> = mapOf(
            // 通用
            "返回" to "Back",
            "设置" to "Settings",
            "取消" to "Cancel",
            "确认" to "Confirm",
            "清空" to "Clear",
            "清除" to "Clear",
            "复制" to "Copy",
            "保存" to "Save",
            "关闭" to "Close",
            "更多" to "More",
            "关于" to "About",
            "版本更新" to "Release notes",
            "语言" to "Language",
            "简体中文" to "简体中文",
            "English" to "English",

            // 首页
            "域名注册商 & 托管查询" to "Domain registrar & hosting lookup",
            "每行一个域名，也可直接粘贴 URL、空格或逗号分隔的批量列表" to
                "One domain per line; URLs, spaces or commas are split automatically",
            "域名列表" to "Domains",
            "截图粘贴" to "Paste",
            "粘贴" to "Paste",
            "开始查询" to "Look up",
            "只查威胁情报（跳过 WHOIS）" to "Threat intel only (skip WHOIS)",
            "威胁情报查询会直接调用已配置的情报厂商与 AI 解读，不查询注册商信息。" to
                "Threat intel lookup calls the configured vendors and optional AI review, without registrar data.",
            "最近查询" to "Recent lookups",
            "清空输入" to "Clear input",
            "已粘贴剪贴板内容" to "Pasted from clipboard",
            "剪贴板没有可粘贴的文本" to "Clipboard has no text",
            "请输入至少一个域名，每行一个" to "Enter at least one domain, one per line",

            // 结果页
            "查询结果" to "Results",
            "搜索中" to "Searching",
            "已完成" to "Done",
            "导出 CSV" to "Export CSV",
            "导出 JSON" to "Export JSON",
            "导出 Markdown 报告" to "Export Markdown report",
            "分享（CSV 附件）" to "Share (CSV attachment)",
            "复制全部文本" to "Copy all text",
            "清空结果" to "Clear results",
            "还没有结果，返回输入页开始查询" to "No results yet — go back and start a lookup",
            "全部" to "All",
            "有风险" to "At risk",
            "无 WHOIS 数据" to "No WHOIS data",
            "当前筛选下没有结果，可切回「全部」" to "Nothing matches this filter — switch back to All",
            "清空全部结果？" to "Clear all results?",
            "会移除当前列表与页面上的扫描结论，缓存不受影响。" to
                "Removes the current list and scan conclusions; cache is untouched.",
            "域名未注册" to "Domain not registered",
            "被限流" to "Rate limited",
            "无网络" to "No network",
            "查询超时" to "Timed out",
            "服务器错误" to "Server error",
            "TLD 不支持" to "TLD unsupported",
            "DNS 失败" to "DNS failed",
            "数据源已回退" to "Data source fell back",
            "写邮件投诉" to "Compose complaint",

            // 详情页
            "域名详情" to "Domain detail",
            "结果已被清空，请重新查询" to "Results were cleared — please look up again",
            "安全扫描" to "Security scan",
            "开始扫描" to "Scan",
            "重新扫描" to "Rescan",
            "深度扫描" to "Deep scan",
            "复制 IP 扫描结论" to "Copy IP verdict",
            "扫描 IP" to "Scan IP",
            "扫描" to "Scan",
            "AI 解读是否为恶意网站" to "Let AI judge whether this site is malicious",
            "域名健康体检" to "Domain health check",
            "证书日志（crt.sh）" to "Certificate log (crt.sh)",
            "注册商" to "Registrar",
            "关键日期" to "Key dates",
            "注册人信息" to "Registrant",
            "域名状态" to "Domain status",
            "托管服务商推断" to "Hosting inference",
            "关联发现与历史" to "Related domains & history",
            "提示与降级说明" to "Notes & fallbacks",
            "投诉邮箱" to "Abuse email",
            "复制邮箱" to "Copy email",
            "注册商投诉表单" to "Registrar abuse form",
            "打开表单" to "Open form",
            "未收录" to "Not listed",
            "通用合规投诉入口（最后兜底）" to "Generic compliance form (last resort)",
            "全球举报入口" to "Global reporting channels",
            "打开举报入口" to "Open channel",
            "扫描于" to "Scanned at",
            "检查于" to "Checked at",
            "数据来源" to "Data source",
            "查询于" to "Queried at",
            "风险评分" to "Risk score",
            "低风险" to "Low risk",
            "中风险" to "Medium risk",
            "高风险" to "High risk",
            "未知风险" to "Unknown",

            // 威胁情报页
            "威胁情报查询" to "Threat intel lookup",
            "只查威胁情报，不查询注册商与注册日期。会调用你已配置的需密钥厂商，并可选 AI 复核。" to
                "Skips registrar data and registration dates; calls your keyed vendors with optional AI review.",
            "AI 解读" to "AI review",
            "AI 判恶意时直接标为恶意；未配置 AI 模型则跳过这一步。" to
                "A malicious verdict is marked directly; skipped when no AI model is configured.",
            "请先在首页输入域名，再点「只查威胁情报」。" to "Enter domains on the home screen first.",
            "正在查询各情报来源…" to "Querying intelligence sources…",
            "尚未查询。点上方按钮开始。" to "Not queried yet — use the button above.",
            "查看厂商页面" to "Open vendor page",

            // 设置页
            "批量查询并发数" to "Batch concurrency",
            "查询数据源（RDAP）" to "Data source (RDAP)",
            "自定义 RDAP base（可用 {domain} 占位）" to "Custom RDAP base ({domain} supported)",
            "保存入口" to "Save endpoint",
            "恢复默认" to "Restore default",
            "测试连接" to "Test connection",
            "查询 A 记录的 ASN / 组织" to "Look up ASN / org for A records",
            "关闭可减少第三方 IP 接口调用" to "Disable to skip third-party IP lookups",
            "保存端点" to "Save endpoint",
            "安全扫描" to "Security scan",
            "查询完成后自动扫描（免密钥源）" to "Auto-scan after lookup (keyless sources)",
            "威胁情报（需密钥）" to "Threat intelligence (key required)",
            "展开高级设置（情报厂商 / AI / 映射表）" to "Show advanced settings (vendors / AI / maps)",
            "收起高级设置（情报厂商 / AI / 映射表）" to "Hide advanced settings",
            "AI 解读（可选）" to "AI review (optional)",
            "保存 AI 配置" to "Save AI settings",
            "恢复默认端点" to "Restore default endpoint",
            "扫描时默认勾选 AI 解读" to "Enable AI review by default",
            "关闭后仍可在详情页 / 情报页临时勾选。" to "Can still be toggled per scan on detail / intel pages.",
            "托管商映射表" to "Hosting map",
            "滥用投诉表单映射表" to "Abuse form map",
            "从 URL 更新" to "Update from URL",
            "恢复内置" to "Restore built-in",
            "手动补充一条投诉表单" to "Add an abuse form manually",
            "注册商名称（必填，如 Acme Hosting）" to "Registrar name (required)",
            "投诉表单网址（必填，https://…）" to "Abuse form URL (required, https://…)",
            "IANA ID（可选）" to "IANA ID (optional)",
            "名称关键词（可选，逗号分隔）" to "Name keywords (optional, comma separated)",
            "保存这条投诉表单" to "Save this abuse form",
            "保存在本机，只覆盖同名的自定义规则" to "Stored locally; overrides same-name custom rules",
            "缓存" to "Cache",
            "清空缓存" to "Clear cache",
            "清空本地缓存？" to "Clear local cache?",
            "将删除全部缓存结果，下次查询会重新请求 RDAP / WHOIS。" to
                "Deletes cached results; next lookup hits RDAP / WHOIS again.",
            "已知限制" to "Known limitations",
            "版本更新" to "Release notes",
            "关于本应用" to "About",
            "动态取色（Material You）" to "Dynamic color (Material You)",
            "跟随系统壁纸配色（Android 12+）" to "Follow system wallpaper colors (Android 12+)",
            "外观" to "Appearance",
            "应用信息" to "App info",
            "版本" to "Version",
            "包名" to "Package",
            "构建类型" to "Build type",
            "查看更新历史" to "View release history",
            "界面语言" to "Interface language",
            "切换后立即生效，只影响应用内文案。" to "Applies immediately to in-app text only.",

            // 通用提示
            "该操作会覆盖当前配置，且无法撤销。确认继续？" to
                "This overwrites current settings and cannot be undone. Continue?",
            "只收录人工核对过的官方入口；未收录的注册商会回退到通用合规投诉入口，并在详情页标注「通用入口」。" to
                "Only verified official channels are listed; unlisted registrars fall back to the generic compliance form.",
            "内置模板：" to "Built-in templates:",
            "域名查询模板（支持 {domain}/{target}/{key}）" to "Domain template ({domain}/{target}/{key})",
            "IP 查询模板（支持 {ip}/{target}/{key}）" to "IP template ({ip}/{target}/{key})",
            "保存该厂商配置" to "Save vendor settings",
            "测试域名模板" to "Test domain template",
            "测试 IP 模板" to "Test IP template",
            "Header 字段名（如 X-Ns-Nti-Key / X-API-Key）" to "Header name (e.g. X-API-Key)",
            "Query 参数名（如 apikey / key）" to "Query param (e.g. apikey / key)",
            "留空则使用 ip-api.com 免费接口（无需 key，仅支持 HTTP）。token 只保存在本机 DataStore，不会写入代码或日志。" to
                "Leave empty to use the free ip-api.com endpoint (HTTP only). Tokens stay in local DataStore.",
            "仅 VirusTotal 需要密钥（未配置时显示“未配置”且不参与判定）；其余来源均为免密钥公开数据，密钥只保存在本机 DataStore。" to
                "Only VirusTotal needs a key; other sources are keyless. Keys stay in local DataStore.",
            "只收录人工核对过的官方入口；未收录的注册商会回退到通用合规投诉入口。" to
                "Only verified official channels are listed; others fall back to the generic form."
        )

        /** 带数字的句子用正则套模板，避免为每种组合都写死一条 */
        val PATTERNS: List<Pair<Regex, (MatchResult) -> String>> = listOf(
            Regex("""^查询中 (\d+)/(\d+)$""") to { m -> "Searching ${m.groupValues[1]}/${m.groupValues[2]}" },
            Regex("""^已完成 (\d+)/(\d+)$""") to { m -> "Done ${m.groupValues[1]}/${m.groupValues[2]}" },
            Regex("""^(\d+) 个域名$""") to { m -> "${m.groupValues[1]} domain(s)" },
            Regex("""^批量查询并发数：(\d+)$""") to { m -> "Batch concurrency: ${m.groupValues[1]}" },
            Regex("""^版本 ([\d.]+) · minSdk (\d+) · targetSdk (\d+)$""") to { m ->
                "Version ${m.groupValues[1]} · minSdk ${m.groupValues[2]} · targetSdk ${m.groupValues[3]}"
            },
            Regex("""^本地缓存 (\d+) 个域名，有效期 24 小时；缓存命中不会发起网络请求。$""") to { m ->
                "${m.groupValues[1]} domains cached for 24h; cache hits skip network requests."
            },
            Regex("""^已检查 (\d+) 个来源，命中 (\d+) 个；其中 (\d+) 个给出了明确结论。$""") to { m ->
                "Checked ${m.groupValues[1]} sources, ${m.groupValues[2]} hits, ${m.groupValues[3]} with a verdict."
            },
            Regex("""^开始查询$""") to { _ -> "Look up" }
        )
    }
}

val LocalTr = staticCompositionLocalOf { Tr(AppLanguage.ZH) }

/** 在非 Text 场景（如 contentDescription）取当前语言文案 */
@Composable
fun tr(zh: String): String = LocalTr.current.of(zh)

/**
 * 与 Material3 Text 同签名的包装：中文文案自动按当前语言翻译，未收录则原样显示。
 * 这样界面代码里继续写中文，也能在英文模式下显示英文。
 */
@Composable
fun Text(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1,
    onTextLayout: ((TextLayoutResult) -> Unit)? = null,
    style: TextStyle = LocalTextStyle.current
) {
    MaterialText(
        text = LocalTr.current.of(text),
        modifier = modifier,
        color = color,
        fontSize = fontSize,
        fontStyle = fontStyle,
        fontWeight = fontWeight,
        fontFamily = fontFamily,
        letterSpacing = letterSpacing,
        textDecoration = textDecoration,
        textAlign = textAlign,
        lineHeight = lineHeight,
        overflow = overflow,
        softWrap = softWrap,
        maxLines = maxLines,
        minLines = minLines,
        onTextLayout = onTextLayout,
        style = style
    )
}

/** AnnotatedString 版本原样透传（富文本里的文案不做替换） */
@Composable
fun Text(
    text: AnnotatedString,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1,
    inlineContent: Map<String, InlineTextContent> = mapOf(),
    onTextLayout: (TextLayoutResult) -> Unit = {},
    style: TextStyle = LocalTextStyle.current
) {
    MaterialText(
        text = text,
        modifier = modifier,
        color = color,
        fontSize = fontSize,
        fontStyle = fontStyle,
        fontWeight = fontWeight,
        fontFamily = fontFamily,
        letterSpacing = letterSpacing,
        textDecoration = textDecoration,
        textAlign = textAlign,
        lineHeight = lineHeight,
        overflow = overflow,
        softWrap = softWrap,
        maxLines = maxLines,
        minLines = minLines,
        inlineContent = inlineContent,
        onTextLayout = onTextLayout,
        style = style
    )
}