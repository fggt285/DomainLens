package com.domainlens.app.vm

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.domainlens.app.DomainLensApp
import com.domainlens.app.data.abuse.AbuseFormMap
import com.domainlens.app.data.abuse.AbuseRuleEditor
import com.domainlens.app.data.hosting.HostingMap
import com.domainlens.app.data.cert.CertShResult
import com.domainlens.app.data.intel.IntelConfig
import com.domainlens.app.data.intel.IntelVendor
import com.domainlens.app.data.report.ReportChannel
import com.domainlens.app.data.local.AppSettings
import com.domainlens.app.data.source.DataSourceProvider
import com.domainlens.app.data.repo.BatchEntry
import com.domainlens.app.export.ReportExporter
import com.domainlens.app.model.DomainReport
import com.domainlens.app.model.HealthCheck
import com.domainlens.app.model.LookupResult
import com.domainlens.app.model.SecurityScan
import com.domainlens.app.util.DomainUtil
import com.domainlens.app.util.IpUtil
import com.domainlens.app.util.ShareInbox
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class UiState(
    val input: String = "",
    val entries: List<BatchEntry> = emptyList(),
    val running: Boolean = false,
    val completed: Int = 0,
    val total: Int = 0,
    val message: String? = null
)

/**
 * 单例 ViewModel：承载输入、结果列表、进度与设置操作。
 * 批量查询的并发控制、超时与重试都在 BatchQuerier 里，VM 只负责状态与 UI 动作。
 */
class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as DomainLensApp).container
    private val settingsStore = container.settingsStore

    private val _input = MutableStateFlow("")
    private val _entries = MutableStateFlow<List<BatchEntry>>(emptyList())
    private val _running = MutableStateFlow(false)
    private val _progress = MutableStateFlow(0 to 0)
    private val _message = MutableStateFlow<String?>(null)
    private val _hostingMap = MutableStateFlow<HostingMap?>(null)
    private val _abuseMap = MutableStateFlow<AbuseFormMap?>(null)
    private val _dataSources = MutableStateFlow<List<DataSourceProvider>>(emptyList())
    private val _intelVendors = MutableStateFlow<List<IntelVendor>>(emptyList())
    private val _scans = MutableStateFlow<Map<String, SecurityScan>>(emptyMap())
    private val _scanRunning = MutableStateFlow<Set<String>>(emptySet())
    private val _health = MutableStateFlow<Map<String, HealthCheck>>(emptyMap())
    private val _healthRunning = MutableStateFlow<Set<String>>(emptySet())
    private val _certs = MutableStateFlow<Map<String, CertShResult>>(emptyMap())
    private val _certLoading = MutableStateFlow<Set<String>>(emptySet())
    private val _ipScans = MutableStateFlow<Map<String, SecurityScan>>(emptyMap())
    private val _ipScanRunning = MutableStateFlow<Set<String>>(emptySet())
    private val _history = MutableStateFlow<Map<String, List<Long>>>(emptyMap())
    private val _cacheCount = MutableStateFlow(0)
    private val _selectedDomain = MutableStateFlow<String?>(null)
    private val _reportChannels = MutableStateFlow<List<ReportChannel>>(emptyList())
    private val _intelTargets = MutableStateFlow<List<String>>(emptyList())
    private val _intelRunning = MutableStateFlow(false)

    val uiState: StateFlow<UiState> = combine(
        _input,
        _entries,
        _running,
        _progress,
        _message
    ) { input, entries, running, progress, message ->
        UiState(
            input = input,
            entries = entries,
            running = running,
            completed = progress.first,
            total = progress.second,
            message = message
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState())

    val settings: StateFlow<AppSettings> = settingsStore.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    val hostingMap: StateFlow<HostingMap?> = _hostingMap.asStateFlow()
    val abuseMap: StateFlow<AbuseFormMap?> = _abuseMap.asStateFlow()
    val dataSources: StateFlow<List<DataSourceProvider>> = _dataSources.asStateFlow()
    val intelVendors: StateFlow<List<IntelVendor>> = _intelVendors.asStateFlow()
    /** 域名 → 最近一次安全扫描结果（内存，持久缓存由 ScanRepository 负责） */
    val scans: StateFlow<Map<String, SecurityScan>> = _scans.asStateFlow()
    val scanRunning: StateFlow<Set<String>> = _scanRunning.asStateFlow()
    val health: StateFlow<Map<String, HealthCheck>> = _health.asStateFlow()
    val healthRunning: StateFlow<Set<String>> = _healthRunning.asStateFlow()
    val certs: StateFlow<Map<String, CertShResult>> = _certs.asStateFlow()
    val certLoading: StateFlow<Set<String>> = _certLoading.asStateFlow()
    val ipScans: StateFlow<Map<String, SecurityScan>> = _ipScans.asStateFlow()
    val ipScanRunning: StateFlow<Set<String>> = _ipScanRunning.asStateFlow()
    /** 本次会话内每个域名的查询时间线（用于历史提示，不落库） */
    val history: StateFlow<Map<String, List<Long>>> = _history.asStateFlow()
    val cacheCount: StateFlow<Int> = _cacheCount.asStateFlow()
    val selectedDomain: StateFlow<String?> = _selectedDomain.asStateFlow()
    /** 报告最下方的全球举报入口 */
    val reportChannels: StateFlow<List<ReportChannel>> = _reportChannels.asStateFlow()
    /** “仅威胁情报”查询的目标列表与运行状态 */
    val intelTargets: StateFlow<List<String>> = _intelTargets.asStateFlow()
    val intelRunning: StateFlow<Boolean> = _intelRunning.asStateFlow()

    init {
        refreshHostingMap()
        refreshAbuseMap()
        refreshDataSources()
        refreshIntelVendors()
        refreshReportChannels()
        // 安全扫描开启时，后台预热订阅源（不阻塞启动）
        viewModelScope.launch {
            runCatching {
                if (settingsStore.current().autoScan) container.scanRepository.warmUpFeeds()
            }
        }
        // 从系统分享进入时，把文本里的域名填进输入框
        ShareInbox.consume()?.let { shared ->
            val domains = DomainUtil.splitBatch(shared).filter { DomainUtil.normalize(it) != null }
            if (domains.isNotEmpty()) {
                val text = domains.joinToString("\n")
                _input.value = if (_input.value.isBlank()) text else _input.value.trimEnd() + "\n" + text
                _message.value = "已从分享内容识别 ${domains.size} 个域名"
            }
        }
        refreshCacheCount()
    }

    // ---------- 输入 ----------

    fun onInputChange(value: String) {
        _input.value = value
    }

    fun clearInput() {
        _input.value = ""
    }

    fun pasteFromClipboard() {
        val context = getApplication<Application>()
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            ?: return
        val text = clipboard.primaryClip
            ?.takeIf { it.itemCount > 0 }
            ?.getItemAt(0)
            ?.coerceToText(context)
            ?.toString()
        if (text.isNullOrBlank()) {
            _message.value = "剪贴板没有可粘贴的文本"
            return
        }
        val existing = _input.value
        _input.value = if (existing.isBlank()) text else existing.trimEnd() + "\n" + text
        _message.value = "已粘贴剪贴板内容"
    }

    // ---------- 查询 ----------

    fun startQuery(forceRefresh: Boolean = false, onlyDomains: List<String>? = null) {
        if (_running.value) return

        val domains = onlyDomains ?: DomainUtil.splitBatch(_input.value)
        if (domains.isEmpty()) {
            _message.value = "请输入至少一个域名，每行一个"
            return
        }

        _entries.value = if (onlyDomains == null) {
            emptyList()
        } else {
            // 重试时先移除待重试的条目，避免旧失败结果与新结果并存
            _entries.value.filterNot { entry -> onlyDomains.any { it.equals(entry.domain, true) } }
        }
        _running.value = true
        _progress.value = 0 to domains.size
        _message.value = null

        viewModelScope.launch {
            try {
                val currentSettings = settingsStore.current()
                val concurrency = currentSettings.concurrency
                val autoScan = currentSettings.autoScan
                container.batchQuerier.run(domains, concurrency, forceRefresh).collect { tick ->
                    _entries.update { current ->
                        current.filterNot { it.domain.equals(tick.entry.domain, ignoreCase = true) } +
                            tick.entry
                    }
                    _progress.value = tick.completed to tick.total
                    (tick.entry.result as? LookupResult.Success)?.report?.let { report ->
                        _history.update { current ->
                            val times = (current[report.domain].orEmpty() + report.fetchedAt).takeLast(10)
                            current + (report.domain to times)
                        }
                    }
                    // 查询成功后按设置自动跑一遍“免密钥”安全扫描，不消耗需密钥厂商的配额
                    if (autoScan && tick.entry.result is LookupResult.Success) {
                        scanDomain(tick.entry.domain, includeKeyed = false)
                    }
                }
            } catch (e: Exception) {
                _message.value = "批量查询中断：${e.message ?: e.javaClass.simpleName}"
            } finally {
                _running.value = false
                refreshCacheCount()
                val failed = _entries.value.count { it.result is LookupResult.Failure }
                _message.value = if (failed == 0) {
                    "完成：${_entries.value.size} 个域名全部成功"
                } else {
                    "完成：${_entries.value.size - failed} 个成功，$failed 个失败（可在结果页重试）"
                }
            }
        }
    }

    fun retryFailed() {
        val domains = _entries.value.mapNotNull { (it.result as? LookupResult.Failure)?.domain }
        if (domains.isEmpty()) {
            _message.value = "没有需要重试的域名"
            return
        }
        startQuery(forceRefresh = true, onlyDomains = domains)
    }

    fun refreshDomain(domain: String) {
        startQuery(forceRefresh = true, onlyDomains = listOf(domain))
    }

    fun selectDomain(domain: String) {
        _selectedDomain.value = domain
    }

    fun clearResults() {
        _entries.value = emptyList()
        _progress.value = 0 to 0
        _selectedDomain.value = null
    }

    // ---------- 复制 / 导出 / 分享 ----------

    private fun successfulReports(): List<DomainReport> =
        _entries.value.mapNotNull { (it.result as? LookupResult.Success)?.report }

    fun copyText(text: String, hint: String = "已复制") {
        val context = getApplication<Application>()
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            ?: return
        clipboard.setPrimaryClip(ClipData.newPlainText("domain-lens", text))
        _message.value = hint
    }

    fun copyScanSummary(scan: SecurityScan) {
        copyText(ReportExporter.toScanText(scan), "已复制安全扫描结论")
    }

    fun copyReport(report: DomainReport) {
        copyText(
            ReportExporter.toPlainText(report, _reportChannels.value),
            "已复制该域名信息"
        )
    }

    fun copyAllReports() {
        val reports = successfulReports()
        if (reports.isEmpty()) {
            _message.value = "暂无成功结果可复制"
            return
        }
        copyText(
            reports.joinToString("\n\n") { ReportExporter.toPlainText(it, _reportChannels.value) },
            "已复制全部结果"
        )
    }

    fun exportCsv(uri: Uri) = export(uri, "CSV") { reports -> ReportExporter.toCsv(reports) }

    fun exportJson(uri: Uri) = export(uri, "JSON") { reports ->
        ReportExporter.toJson(reports, container.json)
    }

    fun exportMarkdown(uri: Uri) = export(uri, "Markdown") { reports ->
        ReportExporter.toMarkdown(reports, _scans.value, _reportChannels.value)
    }

    private fun export(uri: Uri, label: String, content: (List<DomainReport>) -> String) {
        val reports = successfulReports()
        if (reports.isEmpty()) {
            _message.value = "暂无成功结果可导出"
            return
        }
        viewModelScope.launch {
            val outcome = withContext(Dispatchers.IO) {
                runCatching {
                    val stream = getApplication<Application>().contentResolver
                        .openOutputStream(uri)
                        ?: error("无法打开目标文件")
                    stream.use { it.write(content(reports).toByteArray(Charsets.UTF_8)) }
                }
            }
            _message.value = outcome.fold(
                onSuccess = { "已导出 ${reports.size} 条结果（$label）" },
                onFailure = { "导出失败：${it.message ?: it.javaClass.simpleName}" }
            )
        }
    }

    /** 生成分享 Intent：把 CSV 写到 cache/exports，通过 FileProvider 授权给目标应用 */
    fun buildShareIntent(): Intent? {
        val reports = successfulReports()
        if (reports.isEmpty()) {
            _message.value = "暂无成功结果可分享"
            return null
        }
        val context = getApplication<Application>()
        return try {
            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            val file = File(dir, ReportExporter.fileName("domainlens", "csv"))
            file.writeText(ReportExporter.toCsv(reports), Charsets.UTF_8)
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "域名查询结果")
                putExtra(Intent.EXTRA_TEXT, "共 ${reports.size} 个域名的查询结果（CSV 附件）")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } catch (e: Exception) {
            _message.value = "生成分享文件失败：${e.message ?: e.javaClass.simpleName}"
            null
        }
    }

    // ---------- 设置 ----------

    fun saveConcurrency(value: Int) {
        viewModelScope.launch { settingsStore.setConcurrency(value) }
    }

    fun saveIpinfoToken(value: String) {
        viewModelScope.launch {
            settingsStore.setIpinfoToken(value)
            _message.value = "token 已保存在本机"
        }
    }

    fun saveRdapEndpoint(value: String) {
        viewModelScope.launch {
            settingsStore.setRdapEndpoint(value)
            _message.value = "RDAP 入口已保存"
        }
    }

    fun setAsnEnabled(value: Boolean) {
        viewModelScope.launch { settingsStore.setAsnEnabled(value) }
    }

    fun updateHostingMap(url: String) {
        if (url.isBlank()) {
            _message.value = "请填写映射表 JSON 的 URL"
            return
        }
        viewModelScope.launch {
            container.hostingRepository.updateFrom(url).fold(
                onSuccess = { map ->
                    _hostingMap.value = map
                    _message.value = "映射表已更新：${map.rules.size} 条规则"
                },
                onFailure = { error ->
                    _message.value = "映射表更新失败：${error.message ?: error.javaClass.simpleName}"
                }
            )
        }
    }

    fun resetHostingMap() {
        viewModelScope.launch {
            _hostingMap.value = container.hostingRepository.resetOverride()
            _message.value = "已恢复内置映射表"
        }
    }

    fun refreshHostingMap() {
        viewModelScope.launch {
            _hostingMap.value = runCatching { container.hostingRepository.load() }.getOrNull()
        }
    }

    // ---------- 安全扫描 ----------

    /**
     * @param includeKeyed true 时连同已配置密钥的厂商一起扫描（深度扫描）；
     *                     false 只跑免密钥来源，避免批量查询时消耗 VirusTotal 等配额。
     */
    fun scanDomain(
        domain: String,
        includeKeyed: Boolean = false,
        force: Boolean = false,
        useAi: Boolean = false
    ) {
        val normalized = DomainUtil.normalize(domain)?.domain ?: return
        if (_scanRunning.value.contains(normalized)) return
        if (!force && _scans.value.containsKey(normalized)) return

        _scanRunning.update { it + normalized }
        viewModelScope.launch {
            runCatching { container.scanRepository.scan(normalized, includeKeyed, force, useAi) }
                .onSuccess { scan -> _scans.update { it + (normalized to scan) } }
                .onFailure { error ->
                    _message.value = "安全扫描失败：${error.message ?: error.javaClass.simpleName}"
                }
            _scanRunning.update { it - normalized }
        }
    }

    fun scanIp(ip: String) {
        val problem = IpUtil.problem(ip)
        if (problem != null) {
            _message.value = problem
            return
        }
        val target = IpUtil.normalize(ip)
        if (_ipScanRunning.value.contains(target)) return
        _ipScanRunning.update { it + target }
        viewModelScope.launch {
            runCatching { container.scanRepository.scanIp(target) }
                .onSuccess { scan -> _ipScans.update { it + (target to scan) } }
                .onFailure { _message.value = "IP 扫描失败：${it.message ?: it.javaClass.simpleName}" }
            _ipScanRunning.update { it - target }
        }
    }

    /**
     * 首页“只查威胁情报”：跳过 RDAP/WHOIS 注册信息，直接跑深度威胁情报（含已配置厂商与可选 AI 解读）。
     * 结果复用 scans 状态，由独立的情报页展示，不进批量结果列表。
     */
    fun startIntelOnly(useAi: Boolean = false): Boolean {
        if (_intelRunning.value) return false
        val domains = DomainUtil.splitBatch(_input.value)
            .mapNotNull { DomainUtil.normalize(it)?.domain }
            .distinct()
        if (domains.isEmpty()) {
            _message.value = "请输入至少一个域名，每行一个"
            return false
        }
        _intelTargets.value = domains
        _intelRunning.value = true
        _message.value = null
        viewModelScope.launch {
            domains.forEach { domain ->
                _scanRunning.update { it + domain }
                runCatching {
                    container.scanRepository.scan(domain, includeKeyed = true, force = true, useAi = useAi)
                }.onSuccess { scan ->
                    _scans.update { it + (domain to scan) }
                }.onFailure { error ->
                    _message.value = "情报查询失败：${error.message ?: error.javaClass.simpleName}"
                }
                _scanRunning.update { it - domain }
            }
            _intelRunning.value = false
        }
        return true
    }

    fun refreshReportChannels() {
        viewModelScope.launch {
            _reportChannels.value = runCatching {
                container.reportChannelCatalog.load().channels
            }.getOrDefault(emptyList())
        }
    }

    fun loadCachedScan(domain: String) {
        val normalized = DomainUtil.normalize(domain)?.domain ?: return
        if (_scans.value.containsKey(normalized)) return
        viewModelScope.launch {
            container.scanRepository.cached(normalized)?.let { scan ->
                _scans.update { it + (normalized to scan) }
            }
        }
    }

    fun saveVirusTotalKey(value: String) {
        viewModelScope.launch {
            settingsStore.setVirusTotalKey(value)
            _message.value = "VirusTotal key 已保存"
        }
    }

    /** 设置页「测试连接」：只发一次无状态 GET，结果写进提示条 */
    fun testEndpoint(label: String, url: String) {
        viewModelScope.launch {
            _message.value = "$label 测试中…"
            val result = container.endpointTester.probe(url)
            _message.value = "$label：$result"
        }
    }

    fun setAutoScan(value: Boolean) {
        viewModelScope.launch { settingsStore.setAutoScan(value) }
    }

    // ---------- 健康体检 ----------

    fun checkHealth(domain: String) {
        val normalized = DomainUtil.normalize(domain)?.domain ?: return
        if (_healthRunning.value.contains(normalized)) return
        _healthRunning.update { it + normalized }
        viewModelScope.launch {
            runCatching { container.healthChecker.check(normalized) }
                .onSuccess { result -> _health.update { it + (normalized to result) } }
                .onFailure { error ->
                    _message.value = "健康体检失败：${error.message ?: error.javaClass.simpleName}"
                }
            _healthRunning.update { it - normalized }
        }
    }

    // ---------- 证书透明日志 ----------

    fun loadCertificates(domain: String, force: Boolean = false) {
        val normalized = DomainUtil.normalize(domain)?.domain ?: return
        if (_certLoading.value.contains(normalized)) return
        if (!force && _certs.value.containsKey(normalized)) return
        _certLoading.update { it + normalized }
        viewModelScope.launch {
            runCatching { container.crtShClient.lookup(normalized, force) }
                .onSuccess { cert -> _certs.update { it + (normalized to cert) } }
                .onFailure { error ->
                    _message.value = "证书日志查询失败：${error.message ?: error.javaClass.simpleName}"
                }
            _certLoading.update { it - normalized }
        }
    }

    // ---------- 数据源 ----------

    fun refreshDataSources() {
        viewModelScope.launch {
            _dataSources.value = runCatching {
                container.dataSourceRepository.load().providers
            }.getOrDefault(emptyList())
        }
    }

    fun refreshIntelVendors() {
        viewModelScope.launch {
            _intelVendors.value = runCatching {
                container.intelCatalog.vendors()
            }.getOrDefault(emptyList())
        }
    }

    fun saveIntelConfig(
        vendorId: String,
        endpoint: String,
        ipEndpoint: String,
        key: String,
        auth: String,
        headerName: String,
        queryParamName: String,
        scope: String
    ) {
        viewModelScope.launch {
            settingsStore.setIntel(
                vendorId,
                IntelConfig(
                    endpoint = endpoint.trim(),
                    ipEndpoint = ipEndpoint.trim(),
                    key = key.trim(),
                    auth = auth,
                    headerName = headerName.trim(),
                    queryParamName = queryParamName.trim(),
                    scope = scope
                )
            )
            _message.value = "情报厂商配置已保存（$vendorId）"
        }
    }

    fun saveAiConfig(endpoint: String, model: String, key: String) {
        viewModelScope.launch {
            settingsStore.setAiConfig(endpoint, model, key)
            _message.value = "AI 解读配置已保存"
        }
    }

    fun setAiEnabled(value: Boolean) {
        viewModelScope.launch { settingsStore.setAiEnabled(value) }
    }

    /** 切换界面语言：写入 DataStore 后整个 UI 立即按新语言重组 */
    fun setLanguage(code: String) {
        viewModelScope.launch {
            settingsStore.setLanguage(code)
            _message.value = null
        }
    }

    fun setDynamicColor(value: Boolean) {
        viewModelScope.launch { settingsStore.setDynamicColor(value) }
    }

    /** 首次启动同意条款：写入当前条款版本，之后不再重复弹 */
    fun acceptConsent() {
        viewModelScope.launch {
            settingsStore.setConsentVersion(com.domainlens.app.data.legal.ConsentGate.CURRENT_VERSION)
        }
    }

    fun saveDataSource(providerId: String) {
        viewModelScope.launch {
            settingsStore.setDataSourceId(providerId)
            _message.value = "数据源已切换，下一次查询生效"
        }
    }

    // ---------- 滥用投诉表单映射表 ----------

    fun updateAbuseMap(url: String) {
        if (url.isBlank()) {
            _message.value = "请填写投诉表单映射表的 URL"
            return
        }
        viewModelScope.launch {
            container.abuseFormRepository.updateFrom(url).fold(
                onSuccess = { map ->
                    _abuseMap.value = map
                    _message.value = "投诉表单映射表已更新：${map.rules.size} 条规则"
                },
                onFailure = { error ->
                    _message.value = "投诉表单映射表更新失败：${error.message ?: error.javaClass.simpleName}"
                }
            )
        }
    }

    /**
     * 手动补录一条投诉表单：保存到本机覆盖文件后立即重载，下一次查询即可命中。
     * 不做 URL 导入的前置要求，空表也能直接加。
     */
    fun addAbuseRule(provider: String, formUrl: String, ianaId: String, keywords: String) {
        val problem = AbuseRuleEditor.problem(provider, formUrl, ianaId)
        if (problem != null) {
            _message.value = problem
            return
        }
        viewModelScope.launch {
            container.abuseFormRepository.addRule(
                provider = provider,
                formUrl = formUrl,
                ianaId = ianaId,
                nameKeywords = AbuseRuleEditor.parseKeywords(keywords)
            ).fold(
                onSuccess = { map ->
                    _abuseMap.value = map
                    _message.value = "已添加「${provider.trim()}」的投诉表单，共 ${map.rules.size} 条规则，下次查询直接命中"
                },
                onFailure = { error ->
                    _message.value = "添加投诉表单失败：${error.message ?: error.javaClass.simpleName}"
                }
            )
        }
    }

    fun resetAbuseMap() {
        viewModelScope.launch {
            _abuseMap.value = container.abuseFormRepository.resetOverride()
            _message.value = "已恢复内置投诉表单映射表"
        }
    }

    fun refreshAbuseMap() {
        viewModelScope.launch {
            _abuseMap.value = runCatching { container.abuseFormRepository.load() }.getOrNull()
        }
    }

    fun clearCache() {
        viewModelScope.launch {
            container.repository.clearCache()
            container.scanRepository.clearCache()
            _scans.value = emptyMap()
            refreshCacheCount()
            _message.value = "本地缓存与扫描结果已清空"
        }
    }

    fun refreshCacheCount() {
        viewModelScope.launch { _cacheCount.value = container.repository.cacheCount() }
    }

    fun consumeMessage() {
        _message.value = null
    }
}