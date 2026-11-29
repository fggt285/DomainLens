package com.domainlens.app.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import java.util.Locale
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.domainlens.app.model.DomainReport
import com.domainlens.app.model.LookupResult
import com.domainlens.app.model.ScanStatus
import com.domainlens.app.BuildConfig
import com.domainlens.app.util.Correlation
import com.domainlens.app.ui.screens.AboutScreen
import com.domainlens.app.data.legal.ConsentGate
import com.domainlens.app.ui.screens.ChangelogScreen
import com.domainlens.app.ui.screens.ConsentScreen
import com.domainlens.app.ui.screens.DetailScreen
import com.domainlens.app.ui.screens.LanguageScreen
import com.domainlens.app.ui.screens.LegalScreen
import com.domainlens.app.ui.screens.OssLicensesScreen
import com.domainlens.app.ui.screens.InputScreen
import com.domainlens.app.ui.screens.IntelOnlyScreen
import com.domainlens.app.ui.screens.ResultsScreen
import com.domainlens.app.ui.screens.SettingsScreen
import com.domainlens.app.ui.i18n.AppLanguage
import com.domainlens.app.ui.i18n.LocalTr
import com.domainlens.app.ui.i18n.Tr
import com.domainlens.app.vm.MainViewModel
import com.domainlens.app.vm.UiState

private object Routes {
    const val INPUT = "input"
    const val RESULTS = "results"
    const val DETAIL = "detail"
    const val SETTINGS = "settings"
    const val INTEL = "intel"
    const val ABOUT = "about"
    const val CHANGELOG = "changelog"
    const val LEGAL = "legal"
    const val OSS = "oss"
}

/**
 * 单 Activity + Compose 导航：输入 → 结果列表 → 详情，设置页可从两处进入。
 */
@Composable
fun DomainLensNavHost(viewModel: MainViewModel = viewModel()) {
    val navController = rememberNavController()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val hostingMap by viewModel.hostingMap.collectAsStateWithLifecycle()
    val abuseMap by viewModel.abuseMap.collectAsStateWithLifecycle()
    val dataSources by viewModel.dataSources.collectAsStateWithLifecycle()
    val intelVendors by viewModel.intelVendors.collectAsStateWithLifecycle()
    val scans by viewModel.scans.collectAsStateWithLifecycle()
    val scanRunning by viewModel.scanRunning.collectAsStateWithLifecycle()
    val health by viewModel.health.collectAsStateWithLifecycle()
    val healthRunning by viewModel.healthRunning.collectAsStateWithLifecycle()
    val certs by viewModel.certs.collectAsStateWithLifecycle()
    val certLoading by viewModel.certLoading.collectAsStateWithLifecycle()
    val ipScans by viewModel.ipScans.collectAsStateWithLifecycle()
    val ipScanRunning by viewModel.ipScanRunning.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val cacheCount by viewModel.cacheCount.collectAsStateWithLifecycle()
    val selectedDomain by viewModel.selectedDomain.collectAsStateWithLifecycle()
    val reportChannels by viewModel.reportChannels.collectAsStateWithLifecycle()
    val intelTargets by viewModel.intelTargets.collectAsStateWithLifecycle()
    val intelRunning by viewModel.intelRunning.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val selectedReport: DomainReport? = state.entries
        .firstOrNull { it.domain.equals(selectedDomain, ignoreCase = true) }
        ?.result
        ?.let { it as? LookupResult.Success }
        ?.report

    val language = AppLanguage.fromCode(settings.language)

    // 首次启动必须先选语言，未选择时只显示选择页
    if (settings.language.isBlank()) {
        LanguageScreen(
            firstRun = true,
            current = language,
            onSelect = { viewModel.setLanguage(it.code) }
        )
        return
    }

    // 首次使用（或条款版本升级后）必须先同意隐私政策与用户协议
    if (ConsentGate.needsConsent(settings.consentVersion)) {
        ConsentScreen(
            language = language,
            onAgree = viewModel::acceptConsent,
            onDecline = { (context as? Activity)?.finish() }
        )
        return
    }

    // 语言变化时同步默认 Locale，让日期/数字格式跟随（系统弹窗不受影响）
    LaunchedEffect(language) {
        Locale.setDefault(Locale.forLanguageTag(language.code))
    }

    CompositionLocalProvider(LocalTr provides Tr(language)) {
    NavHost(navController = navController, startDestination = Routes.INPUT) {
        composable(Routes.INPUT) {
            InputScreen(
                state = state,
                onInputChange = viewModel::onInputChange,
                onPaste = viewModel::pasteFromClipboard,
                onStart = {
                    viewModel.startQuery()
                    if (state.input.isNotBlank()) navController.navigate(Routes.RESULTS)
                },
                onIntelOnly = {
                    // 只有确实解析出域名并开始查询时才跳页，避免落到空的情报页
                    if (viewModel.startIntelOnly(useAi = settings.aiEnabled)) {
                        navController.navigate(Routes.INTEL)
                    }
                },
                recent = history.entries
                    .sortedByDescending { (_, times) -> times.lastOrNull() ?: 0L }
                    .map { it.key }
                    .take(6),
                onPickRecent = { domain -> viewModel.onInputChange(domain) },
                onOpenResults = { navController.navigate(Routes.RESULTS) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                onClear = viewModel::clearInput
            )
        }

        composable(Routes.INTEL) {
            IntelOnlyScreen(
                targets = intelTargets,
                scans = scans,
                scanRunning = scanRunning,
                running = intelRunning,
                aiEnabled = settings.aiEnabled,
                onAiChange = viewModel::setAiEnabled,
                onRun = { viewModel.startIntelOnly(useAi = settings.aiEnabled) },
                onBack = { navController.popBackStack() },
                onOpenUrl = { url -> openUrl(context, url) }
            )
        }

        composable(Routes.RESULTS) {
            ResultsScreen(
                state = state,
                scans = scans,
                onBack = { navController.popBackStack() },
                onOpenDetail = { domain ->
                    viewModel.selectDomain(domain)
                    navController.navigate(Routes.DETAIL)
                },
                onExportCsv = viewModel::exportCsv,
                onExportJson = viewModel::exportJson,
                onExportMarkdown = viewModel::exportMarkdown,
                onShare = {
                    viewModel.buildShareIntent()?.let { intent ->
                        context.startActivity(Intent.createChooser(intent, "分享查询结果"))
                    }
                },
                onCopyAll = viewModel::copyAllReports,
                onOpenForm = { url -> openUrl(context, url) },
                onRetryFailed = viewModel::retryFailed,
                onClearResults = viewModel::clearResults,
                onOpenSettings = { navController.navigate(Routes.SETTINGS) }
            )
        }

        composable(Routes.DETAIL) {
            val detailDomain = selectedReport?.domain ?: selectedDomain.orEmpty()
            // 打开详情时先读 6 小时缓存，没有则跑一遍免密钥扫描；深度扫描需用户手动点
            LaunchedEffect(detailDomain) {
                if (detailDomain.isNotBlank()) {
                    viewModel.loadCachedScan(detailDomain)
                    viewModel.scanDomain(
                        detailDomain,
                        includeKeyed = settings.virustotalKey.isNotBlank()
                    )
                }
            }
            DetailScreen(
                report = selectedReport,
                onBack = { navController.popBackStack() },
                onCopy = { selectedReport?.let(viewModel::copyReport) },
                onRefresh = { selectedDomain?.let(viewModel::refreshDomain) },
                onCopyEmail = { email -> viewModel.copyText(email, "已复制投诉邮箱") },
                onComposeEmail = { email ->
                    // 没有邮件客户端时不弹系统错误，直接降级为复制邮箱
                    if (!composeEmail(context, email)) {
                        viewModel.copyText(email, "未找到邮件应用，已复制邮箱")
                    }
                },
                onOpenForm = { url -> openUrl(context, url) },
                scan = scans[detailDomain]?.let { domainScan ->
                    val ipHit = selectedReport?.addresses
                        ?.any { ip -> ipScans[ip.ip]?.overall == ScanStatus.MALICIOUS } == true
                    if (ipHit && domainScan.overall != ScanStatus.MALICIOUS) {
                        domainScan.copy(overall = ScanStatus.MALICIOUS)
                    } else {
                        domainScan
                    }
                },
                scanRunning = scanRunning.contains(detailDomain),
                aiEnabled = settings.aiEnabled,
                onAiChange = viewModel::setAiEnabled,
                onScan = { includeKeyed, useAi ->
                    if (detailDomain.isNotBlank()) {
                        viewModel.scanDomain(
                            detailDomain,
                            includeKeyed = includeKeyed,
                            force = true,
                            useAi = useAi
                        )
                    }
                },
                onCopyScan = { scans[detailDomain]?.let(viewModel::copyScanSummary) },
                onOpenUrl = { url -> openUrl(context, url) },
                health = health[detailDomain],
                healthRunning = healthRunning.contains(detailDomain),
                onHealthCheck = {
                    if (detailDomain.isNotBlank()) viewModel.checkHealth(detailDomain)
                },
                cert = certs[detailDomain],
                certLoading = certLoading.contains(detailDomain),
                onLoadCert = {
                    if (detailDomain.isNotBlank()) viewModel.loadCertificates(detailDomain, force = true)
                },
                ipOptions = selectedReport?.addresses?.map { it.ip }.orEmpty(),
                ipScan = selectedReport?.addresses
                    ?.firstNotNullOfOrNull { ipScans[it.ip] },
                ipScanRunning = ipScanRunning.any { ip -> selectedReport?.addresses?.any { it.ip == ip } == true },
                onScanIp = viewModel::scanIp,
                onCopyIpScan = {
                    selectedReport?.addresses?.firstNotNullOfOrNull { ipScans[it.ip] }
                        ?.let(viewModel::copyScanSummary)
                },
                peers = selectedReport?.let { target ->
                    val allReports = state.entries.mapNotNull { (it.result as? LookupResult.Success)?.report }
                    (Correlation.find(target, allReports) + Correlation.cSegmentPeers(target, allReports))
                        .distinctBy { it.domain }
                }.orEmpty(),
                historyCount = history[detailDomain].orEmpty().size,
                reportChannels = reportChannels
            )
        }

        composable(Routes.SETTINGS) {
            SettingsScreen(
                settings = settings,
                dataSources = dataSources,
                hostingMap = hostingMap,
                abuseMap = abuseMap,
                cacheCount = cacheCount,
                onBack = { navController.popBackStack() },
                onConcurrencyChange = viewModel::saveConcurrency,
                onVirusTotalKey = viewModel::saveVirusTotalKey,
                onAutoScanChange = viewModel::setAutoScan,
                onDataSourceChange = viewModel::saveDataSource,
                intelVendors = intelVendors,
                intelConfig = settings.intel,
                onIntelSave = viewModel::saveIntelConfig,
                onTokenChange = viewModel::saveIpinfoToken,
                onRdapChange = viewModel::saveRdapEndpoint,
                onAsnToggle = viewModel::setAsnEnabled,
                onUpdateMap = viewModel::updateHostingMap,
                onResetMap = viewModel::resetHostingMap,
                onUpdateAbuseMap = viewModel::updateAbuseMap,
                onResetAbuseMap = viewModel::resetAbuseMap,
                onClearCache = viewModel::clearCache,
                message = state.message,
                onAddAbuseRule = viewModel::addAbuseRule,
                onAiSave = viewModel::saveAiConfig,
                onAiEnabledChange = viewModel::setAiEnabled,
                onTestEndpoint = viewModel::testEndpoint,
                dynamicColor = settings.dynamicColor,
                onDynamicColorChange = viewModel::setDynamicColor,
                onLanguageChange = { viewModel.setLanguage(it.code) },
                onOpenAbout = { navController.navigate(Routes.ABOUT) },
                onOpenChangelog = { navController.navigate(Routes.CHANGELOG) },
                onOpenOss = { navController.navigate(Routes.OSS) }
            )
        }

        composable(Routes.ABOUT) {
            AboutScreen(
                language = language,
                appName = "DomainLens",
                versionName = BuildConfig.VERSION_NAME,
                versionCode = BuildConfig.VERSION_CODE,
                packageName = context.packageName,
                buildType = BuildConfig.BUILD_TYPE,
                onLanguageChange = { viewModel.setLanguage(it.code) },
                onOpenChangelog = { navController.navigate(Routes.CHANGELOG) },
                onOpenLegal = { navController.navigate(Routes.LEGAL) },
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.OSS) {
            OssLicensesScreen(
                language = language,
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.LEGAL) {
            LegalScreen(
                language = language,
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.CHANGELOG) {
            ChangelogScreen(
                language = language,
                currentVersion = BuildConfig.VERSION_NAME,
                onBack = { navController.popBackStack() }
            )
        }
    }
    }
}

/** 只允许 http/https，避免映射表里被塞进 file:// 之类的链接 */
private fun openUrl(context: Context, url: String) {
    val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return
    if (uri.scheme != "http" && uri.scheme != "https") return
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
}

/** 邮件客户端不可用时不崩溃，交由用户复制邮箱 */
private fun composeEmail(context: Context, email: String): Boolean {
    return runCatching {
        context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$email")))
        true
    }.getOrDefault(false)
}
