package com.domainlens.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.domainlens.app.data.abuse.AbuseFormMap
import com.domainlens.app.data.abuse.AbuseRuleEditor
import com.domainlens.app.data.hosting.HostingMap
import androidx.compose.runtime.saveable.rememberSaveable
import com.domainlens.app.data.intel.IntelConfig
import com.domainlens.app.data.intel.IntelEndpoint
import com.domainlens.app.data.intel.IntelScope
import com.domainlens.app.data.intel.IntelTarget
import com.domainlens.app.data.intel.IntelVendor
import com.domainlens.app.data.local.AppSettings
import com.domainlens.app.data.source.DataSourceCatalog
import com.domainlens.app.data.source.DataSourceProvider
import com.domainlens.app.ui.components.SecretField

/**
 * 设置页：并发数、API key、RDAP 入口、映射表更新、缓存清理。
 * token 与映射表都在运行期配置，代码里不含任何密钥或服务商判断硬编码。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    dataSources: List<DataSourceProvider>,
    hostingMap: HostingMap?,
    abuseMap: AbuseFormMap?,
    cacheCount: Int,
    onBack: () -> Unit,
    onConcurrencyChange: (Int) -> Unit,
    onDataSourceChange: (String) -> Unit,
    intelVendors: List<IntelVendor>,
    intelConfig: Map<String, IntelConfig>,
    onIntelSave: (String, String, String, String, String, String, String, String) -> Unit,
    onTokenChange: (String) -> Unit,
    onRdapChange: (String) -> Unit,
    onAsnToggle: (Boolean) -> Unit,
    onUpdateMap: (String) -> Unit,
    onResetMap: () -> Unit,
    onVirusTotalKey: (String) -> Unit,
    onAutoScanChange: (Boolean) -> Unit,
    onUpdateAbuseMap: (String) -> Unit,
    onResetAbuseMap: () -> Unit,
    onClearCache: () -> Unit,
    message: String? = null,
    onAddAbuseRule: (String, String, String, String) -> Unit = { _, _, _, _ -> },
    onAiSave: (String, String, String) -> Unit = { _, _, _ -> },
    onAiEnabledChange: (Boolean) -> Unit = {},
    onTestEndpoint: (String, String) -> Unit = { _, _ -> },
    dynamicColor: Boolean = false,
    onDynamicColorChange: (Boolean) -> Unit = {},
    onLanguageChange: (com.domainlens.app.ui.i18n.AppLanguage) -> Unit = {},
    onOpenAbout: () -> Unit = {},
    onOpenChangelog: () -> Unit = {},
    onOpenOss: () -> Unit = {}
) {
    var token by remember(settings.ipinfoToken) { mutableStateOf(settings.ipinfoToken) }
    var rdapEndpoint by remember(settings.rdapEndpoint) { mutableStateOf(settings.rdapEndpoint) }
    var mapUrl by remember { mutableStateOf("") }
    var abuseMapUrl by remember { mutableStateOf("") }
    var vtKey by remember(settings.virustotalKey) { mutableStateOf(settings.virustotalKey) }
    var aiEndpoint by remember(settings.aiEndpoint) { mutableStateOf(settings.aiEndpoint) }
    var aiModel by remember(settings.aiModel) { mutableStateOf(settings.aiModel) }
    var aiKey by remember(settings.aiKey) { mutableStateOf(settings.aiKey) }
    var manualProvider by remember { mutableStateOf("") }
    var manualFormUrl by remember { mutableStateOf("") }
    var manualIanaId by remember { mutableStateOf("") }
    var manualKeywords by remember { mutableStateOf("") }
    var manualFeedback by remember { mutableStateOf<String?>(null) }
    var showClearDialog by remember { mutableStateOf(false) }
    var advanced by rememberSaveable { mutableStateOf(false) }
    var pendingLabel by remember { mutableStateOf<String?>(null) }
    var pendingAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    /** 会丢配置的操作统一走二次确认 */
    fun askConfirm(label: String, action: () -> Unit) {
        pendingLabel = label
        pendingAction = action
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("设置") },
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
            Text("批量查询并发数：${settings.concurrency}", style = MaterialTheme.typography.titleSmall)
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    onClick = {
                        onConcurrencyChange((settings.concurrency - 1).coerceAtLeast(1))
                    }
                ) { Text("－", style = MaterialTheme.typography.titleMedium) }
                Slider(
                    value = settings.concurrency.toFloat(),
                    onValueChange = {
                        onConcurrencyChange(it.toInt().coerceIn(1, AppSettings.MAX_CONCURRENCY))
                    },
                    valueRange = 1f..AppSettings.MAX_CONCURRENCY.toFloat(),
                    steps = AppSettings.MAX_CONCURRENCY - 2,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = {
                        onConcurrencyChange(
                            (settings.concurrency + 1).coerceAtMost(AppSettings.MAX_CONCURRENCY)
                        )
                    }
                ) { Text("＋", style = MaterialTheme.typography.titleMedium) }
            }
            Text(
                text = "默认 5。被 WHOIS/RDAP 限流时调到 2–3 更稳；并发越高越容易被 429。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            HorizontalDivider()

            Text("ipinfo Token（可选）", style = MaterialTheme.typography.titleSmall)
            SecretField(
                value = token,
                onValueChange = { token = it },
                label = "ipinfo.io token（默认掩码显示）"
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { onTokenChange(token) }) { Text("保存 token") }
                TextButton(onClick = { token = ""; onTokenChange("") }) { Text("清除") }
            }
            Text(
                text = "留空则使用 ip-api.com 免费接口（无需 key，仅支持 HTTP）。token 只保存在本机 DataStore，不会写入代码或日志。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            HorizontalDivider()

            Text("查询数据源（RDAP）", style = MaterialTheme.typography.titleSmall)
            Text(
                text = "切换后下一次查询生效。仅列出实测可用的端点；所选数据源不覆盖该后缀时会自动回退 rdap.org，并在详情页标注「数据源已回退」。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            dataSources.forEach { provider ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(
                        selected = settings.dataSourceId == provider.id,
                        onClick = { onDataSourceChange(provider.id) }
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(provider.name, style = MaterialTheme.typography.bodyMedium)
                        if (provider.description.isNotBlank()) {
                            Text(
                                text = provider.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (settings.dataSourceId == DataSourceCatalog.CUSTOM_ID) {
                OutlinedTextField(
                    value = rdapEndpoint,
                    onValueChange = { rdapEndpoint = it },
                    label = { Text("自定义 RDAP base（可用 {domain} 占位）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { onRdapChange(rdapEndpoint) }) { Text("保存入口") }
                    TextButton(onClick = { onTestEndpoint("RDAP 入口", rdapEndpoint.trim()) }) {
                        Text("测试连接")
                    }
                    TextButton(
                        onClick = {
                            rdapEndpoint = AppSettings.DEFAULT_RDAP_ENDPOINT
                            onRdapChange(AppSettings.DEFAULT_RDAP_ENDPOINT)
                        }
                    ) { Text("恢复默认") }
                }
            } else {
                Text(
                    text = "WHOIS 43 端口仍作为 RDAP 失败后的回退通道；映射表见 assets/whois_servers.json。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider()

            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("查询 A 记录的 ASN / 组织", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "关闭可减少第三方 IP 接口调用",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = settings.asnEnabled, onCheckedChange = onAsnToggle)
            }

            HorizontalDivider()

            HorizontalDivider()

            Text("安全扫描", style = MaterialTheme.typography.titleSmall)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("查询完成后自动扫描（免密钥源）", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = "Spamhaus DBL、SURBL 与多个公开黑名单订阅源均无需密钥；批量查询只跑免密钥来源。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = settings.autoScan, onCheckedChange = onAutoScanChange)
            }

            SecretField(
                value = vtKey,
                onValueChange = { vtKey = it },
                label = "VirusTotal API key（默认掩码显示）"
            )
            Row {
                TextButton(onClick = { onVirusTotalKey(vtKey) }) { Text("保存 VirusTotal key") }
                TextButton(onClick = { vtKey = ""; onVirusTotalKey("") }) { Text("清除") }
            }

            Text(
                text = "仅 VirusTotal 需要密钥（未配置时显示“未配置”且不参与判定）；其余来源均为免密钥公开数据，密钥只保存在本机 DataStore。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            HorizontalDivider()

            TextButton(onClick = { advanced = !advanced }) {
                Text(
                    if (advanced) {
                        "收起高级设置（情报厂商 / AI / 映射表）"
                    } else {
                        "展开高级设置（情报厂商 / AI / 映射表）"
                    }
                )
            }

            if (advanced) {
            Text("威胁情报（需密钥）", style = MaterialTheme.typography.titleSmall)
            Text(
                text = "五家厂商均需自备 API key。每个厂商可分别填「域名模板」与「IP 模板」：厂商的域名接口与 IP 接口往往不是同一路径，" +
                    "分开填才不会把域名接口当成 IP 接口。内置模板可一键填入；模板支持 {domain} / {ip} / {target} / {key} 占位符。" +
                    "未配置对应模板时，该厂商不参与对应维度的扫描。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            intelVendors.forEach { vendor ->
                IntelVendorEditor(
                    vendor = vendor,
                    config = intelConfig[vendor.id] ?: IntelConfig(),
                    onSave = onIntelSave,
                    onTest = onTestEndpoint
                )
            }

            HorizontalDivider()

            Text("AI 解读（可选）", style = MaterialTheme.typography.titleSmall)
            Text(
                text = "走 OpenAI 兼容的 /chat/completions 协议（DeepSeek、智谱、通义等均兼容）。开启后，扫描时会由模型综合各来源结论判断是否为恶意网站；" +
                    "AI 判恶意即直接标恶意，并在结果中单独列出「AI 解读」，与厂商结论区分。密钥只保存在本机 DataStore。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = aiEndpoint,
                onValueChange = { aiEndpoint = it },
                label = { Text("AI 端点（如 https://api.deepseek.com/v1/chat/completions）") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                text = if (IntelEndpoint.normalize(aiEndpoint).isEmpty()) {
                    "端点只支持 http/https（AI 端点不需要目标占位符）"
                } else {
                    "端点可用：${IntelEndpoint.normalize(aiEndpoint)}"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = aiModel,
                onValueChange = { aiModel = it },
                label = { Text("模型名（如 deepseek-chat / glm-4-flash）") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            SecretField(
                value = aiKey,
                onValueChange = { aiKey = it },
                label = "AI API key（默认掩码显示）"
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { onAiSave(aiEndpoint, aiModel, aiKey) }) { Text("保存 AI 配置") }
                TextButton(onClick = { onTestEndpoint("AI 端点", aiEndpoint) }) { Text("测试连接") }
                TextButton(
                    onClick = {
                        aiEndpoint = AppSettings.DEFAULT_AI_ENDPOINT
                        aiModel = AppSettings.DEFAULT_AI_MODEL
                        aiKey = ""
                        onAiSave(aiEndpoint, aiModel, aiKey)
                    }
                ) { Text("恢复默认端点") }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("扫描时默认勾选 AI 解读", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = "关闭后仍可在详情页 / 情报页临时勾选。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = settings.aiEnabled, onCheckedChange = onAiEnabledChange)
            }

            HorizontalDivider()

            Text("托管商映射表", style = MaterialTheme.typography.titleSmall)
            Text(
                text = "当前：${hostingMap?.version ?: "加载中"} · ${hostingMap?.rules?.size ?: 0} 条规则\n来源：${hostingMap?.source ?: "—"}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = mapUrl,
                onValueChange = { mapUrl = it },
                label = { Text("映射表 JSON 的 URL") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(onClick = { onUpdateMap(mapUrl) }) { Text("从 URL 更新") }
                Spacer(Modifier.width(8.dp))
                OutlinedButton(
                    onClick = {
                        askConfirm("恢复内置托管商映射表？") { onResetMap() }
                    }
                ) { Text("恢复内置") }
            }
            Text(
                text = "JSON 结构：{\"version\":2,\"rules\":[{\"value\":\"cloudflare.com\",\"provider\":\"Cloudflare\",\"match\":\"suffix\"}]}；match 支持 suffix / contains。",
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            HorizontalDivider()

            Text("滥用投诉表单映射表", style = MaterialTheme.typography.titleSmall)
            Text(
                text = "当前：${abuseMap?.version ?: "加载中"} · ${abuseMap?.rules?.size ?: 0} 条规则 · 来源：${abuseMap?.source ?: "—"}\n" +
                    "通用兜底：${abuseMap?.fallback?.provider ?: "未配置"}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = abuseMapUrl,
                onValueChange = { abuseMapUrl = it },
                label = { Text("投诉表单映射表 JSON 的 URL") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(onClick = { onUpdateAbuseMap(abuseMapUrl) }) { Text("从 URL 更新") }
                Spacer(Modifier.width(8.dp))
                OutlinedButton(
                    onClick = {
                        askConfirm("恢复内置投诉表单映射表？") { onResetAbuseMap() }
                    }
                ) { Text("恢复内置") }
            }
            Text(
                text = "只收录人工核对过的官方入口；未收录的注册商会回退到通用合规投诉入口，并在详情页标注「通用入口」。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(8.dp))
            Text("手动补充一条投诉表单", style = MaterialTheme.typography.labelLarge)
            Text(
                text = "遇到未收录的注册商，直接把它的投诉表单网址填在这里保存；下一次查询该注册商时就会直接命中，不用先做 URL 导入。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = manualProvider,
                onValueChange = { manualProvider = it; manualFeedback = null },
                label = { Text("注册商名称（必填，如 Acme Hosting）") },
                singleLine = true,
                isError = manualFeedback != null && manualProvider.isBlank(),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = manualFormUrl,
                onValueChange = { manualFormUrl = it; manualFeedback = null },
                label = { Text("投诉表单网址（必填，https://…）") },
                singleLine = true,
                isError = manualFeedback != null &&
                    !manualFormUrl.trim().startsWith("http"),
                modifier = Modifier.fillMaxWidth()
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = manualIanaId,
                    onValueChange = { manualIanaId = it; manualFeedback = null },
                    label = { Text("IANA ID（可选）") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                OutlinedTextField(
                    value = manualKeywords,
                    onValueChange = { manualKeywords = it; manualFeedback = null },
                    label = { Text("名称关键词（可选，逗号分隔）") },
                    singleLine = true,
                    modifier = Modifier.weight(1.4f)
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = {
                        val problem = AbuseRuleEditor.problem(
                            manualProvider,
                            manualFormUrl,
                            manualIanaId
                        )
                        if (problem != null) {
                            manualFeedback = problem
                        } else {
                            onAddAbuseRule(
                                manualProvider,
                                manualFormUrl,
                                manualIanaId,
                                manualKeywords
                            )
                            manualFeedback = "已保存到本机，下一次查询生效"
                            manualProvider = ""
                            manualFormUrl = ""
                            manualIanaId = ""
                            manualKeywords = ""
                        }
                    }
                ) { Text("保存这条投诉表单") }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "保存在本机，只覆盖同名的自定义规则",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            (manualFeedback ?: message)?.let { tip ->
                Text(
                    text = tip,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            }

            HorizontalDivider()

            Text("缓存", style = MaterialTheme.typography.titleSmall)
            Text(
                text = "本地缓存 $cacheCount 个域名，有效期 24 小时；缓存命中不会发起网络请求。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(onClick = { showClearDialog = true }) { Text("清空缓存") }

            HorizontalDivider()

            Text("外观", style = MaterialTheme.typography.titleSmall)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("动态取色（Material You）", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = "跟随系统壁纸配色（Android 12+）",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = dynamicColor, onCheckedChange = onDynamicColorChange)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("界面语言", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                listOf(
                    com.domainlens.app.ui.i18n.AppLanguage.ZH to "简体中文",
                    com.domainlens.app.ui.i18n.AppLanguage.EN to "English"
                ).forEach { (lang, label) ->
                    TextButton(onClick = { onLanguageChange(lang) }) { Text(label) }
                }
            }

            HorizontalDivider()

            Text("应用信息", style = MaterialTheme.typography.titleSmall)
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = onOpenChangelog) { Text("版本更新") }
                Spacer(Modifier.width(8.dp))
                OutlinedButton(onClick = onOpenAbout) { Text("关于本应用") }
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = onOpenOss) { Text("开源软件声明") }
            }

            HorizontalDivider()

            Text("已知限制", style = MaterialTheme.typography.titleSmall)
            Text(
                text = "· WHOIS 43 端口在部分移动网络被封锁，此时只能依靠 RDAP，失败会提示 SERVER_ERROR/TIMEOUT\n" +
                    "· 部分 TLD 没有公开 RDAP，也没有内置 WHOIS 服务器时会明确提示 TLD 不支持\n" +
                    "· RDAP/WHOIS 都有频率限制，批量查询建议并发不超过 5\n" +
                    "· 托管商是 NS 推断结果，不是注册局官方数据；私有化 DNS 无法识别",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text(
                text = "版本 ${com.domainlens.app.BuildConfig.VERSION_NAME} · minSdk 26 · targetSdk 34",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    pendingLabel?.let { label ->
        AlertDialog(
            onDismissRequest = { pendingLabel = null; pendingAction = null },
            title = { Text(label) },
            text = { Text("该操作会覆盖当前配置，且无法撤销。确认继续？") },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingAction?.invoke()
                        pendingLabel = null
                        pendingAction = null
                    }
                ) { Text("确认") }
            },
            dismissButton = {
                TextButton(onClick = { pendingLabel = null; pendingAction = null }) { Text("取消") }
            }
        )
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("清空本地缓存？") },
            text = { Text("将删除全部缓存结果，下次查询会重新请求 RDAP / WHOIS。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearDialog = false
                        onClearCache()
                    }
                ) { Text("清空") }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) { Text("取消") }
            }
        )
    }
}

/**
 * 单个威胁情报厂商的配置行：端点模板、API key、鉴权方式与自定义字段名。
 * 鉴权字段名/参数名完全由用户填写，用于适配不同厂商的 Header 与 Query 约定。
 */
@Composable
private fun IntelVendorEditor(
    vendor: IntelVendor,
    config: IntelConfig,
    onSave: (String, String, String, String, String, String, String, String) -> Unit,
    onTest: (String, String) -> Unit = { _, _ -> }
) {
    var endpoint by remember(vendor.id, config.endpoint) { mutableStateOf(config.endpoint) }
    var ipEndpoint by remember(vendor.id, config.ipEndpoint) { mutableStateOf(config.ipEndpoint) }
    var key by remember(vendor.id, config.key) { mutableStateOf(config.key) }
    var auth by remember(vendor.id, config.auth) { mutableStateOf(IntelConfig.normalizeAuth(config.auth)) }
    var headerName by remember(vendor.id, config.headerName) { mutableStateOf(config.headerName) }
    var paramName by remember(vendor.id, config.queryParamName) { mutableStateOf(config.queryParamName) }
    var scope by remember(vendor.id, config.scope) { mutableStateOf(IntelScope.normalize(config.scope)) }

    Column(modifier = Modifier.padding(vertical = 6.dp)) {
        Text(vendor.name, style = MaterialTheme.typography.bodyMedium)
        vendor.note?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        // 内置模板一键填入：按 target 分别写进域名模板或 IP 模板
        if (vendor.templates.isNotEmpty()) {
            Text(
                "内置模板：",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            vendor.templates.forEach { preset ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(
                        onClick = {
                            if (IntelTarget.normalize(preset.target) == IntelTarget.IP) {
                                ipEndpoint = preset.endpoint
                            } else {
                                endpoint = preset.endpoint
                            }
                            preset.auth?.let { auth = IntelConfig.normalizeAuth(it) }
                            preset.headerName?.let { if (it.isNotBlank()) headerName = it }
                            preset.queryParamName?.let { if (it.isNotBlank()) paramName = it }
                        }
                    ) {
                        Text("${preset.label}（${IntelTarget.label(preset.target)}）")
                    }
                }
            }
        }
        OutlinedTextField(
            value = endpoint,
            onValueChange = { endpoint = it },
            label = { Text("域名查询模板（支持 {domain}/{target}/{key}）") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        IntelEndpoint.problem(endpoint, IntelTarget.DOMAIN)?.let { problem ->
            Text(
                text = problem,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }
        OutlinedTextField(
            value = ipEndpoint,
            onValueChange = { ipEndpoint = it },
            label = { Text("IP 查询模板（支持 {ip}/{target}/{key}）") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        IntelEndpoint.problem(ipEndpoint, IntelTarget.IP)?.let { problem ->
            Text(
                text = problem,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }
        SecretField(
            value = key,
            onValueChange = { key = it },
            label = "API key（默认掩码显示）"
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            listOf(
                IntelConfig.AUTH_HEADER to "Header",
                IntelConfig.AUTH_QUERY to "Query",
                IntelConfig.AUTH_BEARER to "Bearer"
            ).forEach { (value, label) ->
                RadioButton(selected = auth == value, onClick = { auth = value })
                Text(label, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.width(4.dp))
            }
        }
        if (auth == IntelConfig.AUTH_HEADER) {
            OutlinedTextField(
                value = headerName,
                onValueChange = { headerName = it },
                label = { Text("Header 字段名（如 X-Ns-Nti-Key / X-API-Key）") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (auth == IntelConfig.AUTH_QUERY) {
            OutlinedTextField(
                value = paramName,
                onValueChange = { paramName = it },
                label = { Text("Query 参数名（如 apikey / key）") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            listOf(
                IntelScope.DOMAIN to "仅域名",
                IntelScope.IP to "仅 IP",
                IntelScope.BOTH to "两者"
            ).forEach { (value, label) ->
                RadioButton(selected = scope == value, onClick = { scope = value })
                Text(label, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.width(4.dp))
            }
        }
        TextButton(
            onClick = {
                onSave(
                    vendor.id,
                    IntelEndpoint.normalize(endpoint),
                    IntelEndpoint.normalize(ipEndpoint),
                    key,
                    auth,
                    headerName,
                    paramName,
                    scope
                )
            }
        ) { Text("保存该厂商配置") }
        Row {
            TextButton(onClick = { onTest("${vendor.name} 域名模板", endpoint) }) {
                Text("测试域名模板")
            }
            TextButton(onClick = { onTest("${vendor.name} IP 模板", ipEndpoint) }) {
                Text("测试 IP 模板")
            }
        }
    }
}
