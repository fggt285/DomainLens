package com.domainlens.app.data.scan

import com.domainlens.app.data.ai.AiAnalyst
import com.domainlens.app.data.ai.AiConfig
import com.domainlens.app.data.ai.AiOutcome
import com.domainlens.app.data.dns.DnsResolver
import com.domainlens.app.data.intel.IntelClient
import com.domainlens.app.data.intel.IntelConfig
import com.domainlens.app.data.intel.IntelScope
import com.domainlens.app.data.intel.IntelTarget
import com.domainlens.app.data.intel.IntelVendorCatalog
import com.domainlens.app.data.otx.OtxClient
import com.domainlens.app.model.ScanStatus
import com.domainlens.app.model.ScanVendor
import com.domainlens.app.model.ScanVendorResult
import com.domainlens.app.model.SecurityScan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import okhttp3.OkHttpClient
import okhttp3.Request

/** 用户配置的各厂商密钥；空串表示未配置 */
data class ScanKeys(
    val virusTotal: String = "",
    /** vendorId（如 nsfocus/threatbook）→ 端点与密钥配置 */
    val intel: Map<String, IntelConfig> = emptyMap()
)

/**
 * 多厂商安全扫描。
 *
 * 设计约定：
 * 1. 免密钥来源（DNSBL 与公开订阅源）在普通扫描中就执行；
 * 2. 需密钥来源（当前仅 VirusTotal）只有 includeKeyed=true 且已配置密钥才执行，
 *    未配置时明确返回 NOT_CONFIGURED，而不是悄悄跳过；
 * 3. 任何单个厂商失败只影响该厂商条目，不中断整体扫描；
 * 4. 结论来自真实响应字段，无法判定时返回 UNKNOWN，绝不默认“安全”。
 */
class SecurityScanner(
    private val client: OkHttpClient,
    private val json: Json,
    private val dnsResolver: DnsResolver,
    private val blocklistFeed: BlocklistFeed,
    private val intelCatalog: IntelVendorCatalog,
    private val intelClient: IntelClient,
    private val otxClient: OtxClient,
    private val aiAnalyst: AiAnalyst,
    private val vendorLoader: suspend () -> List<ScanVendor>
) {

    /**
     * 扫描分两阶段，兼顾速度与配额：
     * 1. 快速来源（DNSBL / 小订阅源 / VirusTotal）并发执行，并发上限 4；
     * 2. 若任一来源已判定恶意，跳过体积较大的订阅源（短路，不浪费流量）；
     *    否则再跑这些订阅源。
     * 被短路的来源会以「已跳过」标注，不参与总体判定，也不会被误读成“安全”。
     */
    suspend fun scan(
        domain: String,
        keys: ScanKeys,
        includeKeyed: Boolean,
        ai: AiConfig? = null
    ): SecurityScan = coroutineScope {
        val vendors = vendorLoader()
        val baseVendors = vendors.filter { it.keyless || includeKeyed }
        // 需密钥情报厂商只在“深度扫描”时参与，避免批量查询消耗配额
        val intelVendors = if (includeKeyed) {
            intelCatalog.vendors()
                .filter { vendor ->
                    val cfg = keys.intel[vendor.id]
                    IntelScope.allowsDomain(cfg?.scope) &&
                        (cfg?.hasTemplateFor(IntelTarget.DOMAIN) == true || vendor.domainTemplate != null)
                }
                .map { vendor ->
                ScanVendor(
                    id = "intel_${vendor.id}",
                    name = vendor.name,
                    keyless = false,
                    checks = vendor.note ?: "需 API key",
                    site = vendor.site,
                    keySetting = vendor.id
                )
            }
        } else {
            emptyList()
        }
        val applicable = baseVendors + intelVendors
        val fast = applicable.filter { it.feedUrl.isNullOrBlank() }
        val heavy = applicable.filter { !it.feedUrl.isNullOrBlank() }

        val fastResults = runLimited(fast) { vendor -> runVendor(domain, vendor, keys) }
        val hasMalicious = fastResults.any { it.status == ScanStatus.MALICIOUS }

        val heavyResults = when {
            heavy.isEmpty() -> emptyList()
            hasMalicious -> heavy.map { vendor ->
                result(
                    vendor,
                    ScanStatus.UNKNOWN,
                    "已跳过：其他来源已判定恶意（短路）",
                    "未消耗该来源的流量与配额"
                )
            }
            else -> runLimited(heavy) { vendor -> runVendor(domain, vendor, keys) }
        }

        val results = fastResults + heavyResults
        val withAi = runAiIfNeeded(domain, results, ai)
        // 风险优先展示：恶意 → 可疑 → 干净 → 无结论 → 限流 → 未配置 → 失败
        val ordered = withAi.sortedWith(compareBy({ severityRank(it.status) }, { it.vendorName }))
        SecurityScan(
            domain = domain,
            results = ordered,
            overall = SecurityScan.aggregate(withAi),
            scannedAt = System.currentTimeMillis()
        )
    }

    /**
     * AI 解读：把已拿到的厂商结论喂给模型，让模型判断是否为恶意网站。
     * 只有用户显式开启且配置完整时才调用；失败只追加一条“失败”结果，不影响厂商结论。
     */
    private suspend fun runAiIfNeeded(
        domain: String,
        results: List<ScanVendorResult>,
        ai: AiConfig?
    ): List<ScanVendorResult> {
        if (ai == null) return results
        val question = buildAiQuestion(domain, results)
        val outcome = runCatching { aiAnalyst.analyze(ai, question) }
            .getOrElse { AiOutcome.Failure(it.message ?: it.javaClass.simpleName) }
        val aiResult = when (outcome) {
            AiOutcome.NotConfigured -> result(
                AI_VENDOR, ScanStatus.NOT_CONFIGURED, "未配置 AI 端点 / 模型 / 密钥",
                "在设置页「AI 解读」填写后，扫描时勾选「AI 解读」生效"
            )
            is AiOutcome.Failure -> result(
                AI_VENDOR, ScanStatus.ERROR, "AI 解读失败：${outcome.message}"
            )
            is AiOutcome.Verdict -> when {
                outcome.malicious -> result(
                    AI_VENDOR, ScanStatus.MALICIOUS, "AI 判定为恶意网站", outcome.reason
                )
                outcome.suspicious -> result(
                    AI_VENDOR, ScanStatus.SUSPICIOUS, "AI 认为存在可疑特征", outcome.reason
                )
                else -> result(AI_VENDOR, ScanStatus.CLEAN, "AI 未发现恶意特征", outcome.reason)
            }
        }
        return results + aiResult
    }

    /** 只给模型可核验的结论与片段，避免把整段原始 JSON 塞进上下文 */
    private fun buildAiQuestion(domain: String, results: List<ScanVendorResult>): String {
        val lines = results.take(12).joinToString("\n") { item ->
            "- ${item.vendorName}：${item.status} / ${item.summary}" +
                (item.detail?.takeIf { it.isNotBlank() }?.let { " / ${it.take(120)}" } ?: "")
        }
        return "待判定目标：$domain\n各来源结论：\n$lines\n" +
            "请判断该目标是否为恶意网站（钓鱼、恶意软件分发、诈骗、僵尸网络等）。"
    }

    /**
     * IP 维度扫描：Spamhaus ZEN、OTX IPv4、VirusTotal IP，以及用户配置端点中带 {ip}/{target} 的厂商。
     * 结果与域名扫描完全隔离，避免把 IP 的黑名单命中误当成域名结论。
     */
    suspend fun scanIp(ip: String, keys: ScanKeys): SecurityScan = coroutineScope {
        val base = mutableListOf(
            ScanVendor(
                id = "spamhaus_zen",
                name = "Spamhaus ZEN",
                keyless = true,
                checks = "IP 信誉黑名单",
                site = "https://www.spamhaus.org/zen/"
            ),
            ScanVendor(
                id = "alienvault_otx_ip",
                name = "AlienVault OTX",
                keyless = true,
                checks = "公开威胁情报脉冲（IP）",
                site = "https://otx.alienvault.com"
            ),
            ScanVendor(
                id = "virustotal_ip",
                name = "VirusTotal",
                keyless = false,
                checks = "IP 多引擎信誉",
                site = "https://www.virustotal.com"
            )
        )
        val intelVendors = intelCatalog.vendors()
            .filter { vendor ->
                val cfg = keys.intel[vendor.id]
                IntelScope.allowsIp(cfg?.scope) &&
                    (cfg?.hasTemplateFor(IntelTarget.IP) == true || vendor.ipTemplate != null)
            }
            .map { vendor ->
                ScanVendor(
                    id = "intel_${vendor.id}",
                    name = vendor.name,
                    keyless = false,
                    checks = vendor.note ?: "需 API key",
                    site = vendor.site,
                    keySetting = vendor.id
                )
            }

        val results = runLimited(base + intelVendors) { vendor -> runIpVendor(ip, vendor, keys) }
        SecurityScan(
            domain = ip,
            results = results.sortedWith(compareBy({ severityRank(it.status) }, { it.vendorName })),
            overall = SecurityScan.aggregate(results),
            scannedAt = System.currentTimeMillis()
        )
    }

    private suspend fun runIpVendor(
        ip: String,
        vendor: ScanVendor,
        keys: ScanKeys
    ): ScanVendorResult = try {
        withTimeout(if (vendor.id == "alienvault_otx_ip") OTX_TIMEOUT_MS else VENDOR_TIMEOUT_MS) {
            when (vendor.id) {
                "spamhaus_zen" -> {
                    val reversed = ip.split('.').reversed().joinToString(".")
                    val lookup = dnsResolver.lookupAddresses("$reversed.zen.spamhaus.org")
                    when {
                        lookup.error != null -> result(vendor, ScanStatus.ERROR, "DNS 查询失败：${lookup.error}")
                        else -> when (val outcome = DnsblClassifier.classify(lookup.addresses, "127.0.0.")) {
                            is DnsblClassifier.Outcome.Refused -> result(
                                vendor, ScanStatus.RATE_LIMITED, "ZEN 查询被拒绝（公共 DNS 或限流）"
                            )
                            is DnsblClassifier.Outcome.Listed -> result(
                                vendor, ScanStatus.MALICIOUS, "IP 命中 Spamhaus ZEN 黑名单",
                                "返回码：${outcome.codes.joinToString()}"
                            )
                            DnsblClassifier.Outcome.Clean -> result(vendor, ScanStatus.CLEAN, "IP 未命中 Spamhaus ZEN")
                        }
                    }
                }

                "alienvault_otx_ip" -> {
                    val otx = otxClient.ipAddress(ip)
                    val (status, summary) = otxClient.interpret(otx)
                    result(vendor, status, summary, otx.families.takeIf { it.isNotEmpty() }?.joinToString("、"), vendor.site)
                }

                "virustotal_ip" -> checkVirusTotalIp(ip, vendor, keys.virusTotal)
                else -> if (vendor.id.startsWith("intel_")) {
                    checkIntel(ip, vendor, keys, IntelTarget.IP)
                } else {
                    result(vendor, ScanStatus.UNKNOWN, "未实现的 IP 检测来源")
                }
            }
        }
    } catch (e: Exception) {
        result(vendor, ScanStatus.ERROR, "查询失败：${e.message ?: e.javaClass.simpleName}")
    }

    private fun checkVirusTotalIp(ip: String, vendor: ScanVendor, key: String): ScanVendorResult {
        if (key.isBlank()) return notConfigured(vendor, "VirusTotal API key")
        val request = Request.Builder()
            .url("https://www.virustotal.com/api/v3/ip_addresses/$ip")
            .header("x-apikey", key.trim())
            .get()
            .build()
        return client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (response.code == 401 || response.code == 403) {
                return result(vendor, ScanStatus.NOT_CONFIGURED, "API key 无效或无权限")
            }
            if (response.code == 429) return result(vendor, ScanStatus.RATE_LIMITED, "VirusTotal 限流")
            if (!response.isSuccessful) return result(vendor, ScanStatus.ERROR, "VirusTotal HTTP ${response.code}")
            val stats = runCatching {
                json.parseToJsonElement(body).jsonObject["data"]?.jsonObject
                    ?.get("attributes")?.jsonObject?.get("last_analysis_stats")?.jsonObject
            }.getOrNull() ?: return result(vendor, ScanStatus.UNKNOWN, "未解析到分析统计字段")
            val malicious = stats.intOrZero("malicious")
            val suspicious = stats.intOrZero("suspicious")
            when {
                malicious > 0 -> result(vendor, ScanStatus.MALICIOUS, "$malicious 个引擎判定为恶意", "可疑 $suspicious")
                suspicious > 0 -> result(vendor, ScanStatus.SUSPICIOUS, "$suspicious 个引擎标记可疑")
                else -> result(vendor, ScanStatus.CLEAN, "0 个引擎判定恶意")
            }
        }
    }

    /** 并发上限 4：7 个来源同时发请求在移动网络上容易互相拖慢 */
    private suspend fun runLimited(
        vendors: List<ScanVendor>,
        block: suspend (ScanVendor) -> ScanVendorResult
    ): List<ScanVendorResult> = coroutineScope {
        val semaphore = Semaphore(MAX_PARALLEL)
        vendors.map { vendor ->
            async(Dispatchers.IO) { semaphore.withPermit { block(vendor) } }
        }.awaitAll()
    }

    private suspend fun runVendor(
        domain: String,
        vendor: ScanVendor,
        keys: ScanKeys
    ): ScanVendorResult = try {
        // 订阅源首次需要下载几 MB，给更长的预算；DNSBL / API 保持 8s
        val budget = when {
            !vendor.feedUrl.isNullOrBlank() -> FEED_TIMEOUT_MS
            // OTX 域名 general 响应可达数百 KB，单给 20s
            vendor.id == "alienvault_otx" -> OTX_TIMEOUT_MS
            else -> VENDOR_TIMEOUT_MS
        }
        withTimeout(budget) {
            when {
                !vendor.feedUrl.isNullOrBlank() -> checkBlocklist(domain, vendor)
                vendor.id == "spamhaus_dbl" -> checkDnsbl(domain, vendor, "$domain.dbl.spamhaus.org", SPAMHAUS_PREFIX)
                vendor.id == "surbl" -> checkDnsbl(domain, vendor, "$domain.multi.surbl.org", SURBL_PREFIX)
                vendor.id == "virustotal" -> checkVirusTotal(domain, vendor, keys.virusTotal)
                vendor.id.startsWith("intel_") -> checkIntel(domain, vendor, keys, IntelTarget.DOMAIN)
                vendor.id == "alienvault_otx" -> checkOtx(domain, vendor)
                else -> result(vendor, ScanStatus.UNKNOWN, "未实现的检测来源")
            }
        }

    } catch (e: Exception) {
        val message = e.message ?: e.javaClass.simpleName
        result(vendor, ScanStatus.ERROR, "查询失败：$message")
    }

    // ---------- 免密钥来源 ----------

    /**
     * DNSBL 判定：命中时返回 127.0.0.0/8 段内的地址。
     * 127.255.255.x 是“查询被拒绝/被限流”的约定码，不能算命中，也不能算安全。
     */
    private suspend fun checkDnsbl(
        domain: String,
        vendor: ScanVendor,
        lookupName: String,
        listedPrefix: String
    ): ScanVendorResult {
        val lookup = dnsResolver.lookupAddresses(lookupName)
        if (lookup.error != null) {
            return result(vendor, ScanStatus.ERROR, "DNS 查询失败：${lookup.error}")
        }
        return when (val outcome = DnsblClassifier.classify(lookup.addresses, listedPrefix)) {
            is DnsblClassifier.Outcome.Refused -> result(
                vendor,
                ScanStatus.RATE_LIMITED,
                "查询被拒绝（可能使用公共 DNS 或被限流）",
                "返回码：${outcome.codes.joinToString()}"
            )

            is DnsblClassifier.Outcome.Listed -> result(
                vendor,
                ScanStatus.MALICIOUS,
                "命中 ${vendor.name} 黑名单（$domain）",
                "返回码：${outcome.codes.joinToString()}"
            )

            DnsblClassifier.Outcome.Clean -> result(
                vendor,
                ScanStatus.CLEAN,
                "未命中 ${vendor.name} 黑名单"
            )
        }
    }

    /** AlienVault OTX：公开脉冲数量，仅作为“可疑”信号，不下恶意断言 */
    private suspend fun checkOtx(domain: String, vendor: ScanVendor): ScanVendorResult {
        val result = otxClient.domain(domain)
        val (status, summary) = otxClient.interpret(result)
        val detail = buildString {
            if (result.families.isNotEmpty()) append("相关情报：").append(result.families.joinToString("、"))
            if (result.pulses == 0) append("未关联公开情报脉冲（不代表绝对安全）")
        }.ifBlank { null }
        return result(vendor, status, summary, detail, vendor.site)
    }

    /** 需密钥情报厂商：端点与密钥由用户在设置页填写，未配置时明确标注 */
    private suspend fun checkIntel(
        target: String,
        vendor: ScanVendor,
        keys: ScanKeys,
        targetKind: String
    ): ScanVendorResult {
        val vendorId = vendor.keySetting.orEmpty()
        val config = keys.intel[vendorId]
        val meta = intelCatalog.vendors().firstOrNull { it.id == vendorId }
        if (config == null || config.key.isBlank() || meta == null) {
            return result(
                vendor,
                ScanStatus.NOT_CONFIGURED,
                "未配置端点或 API key",
                "在设置页「威胁情报（需密钥）」填写后，点「深度扫描」生效"
            )
        }
        val vendorTemplate = when (IntelTarget.normalize(targetKind)) {
            IntelTarget.IP -> meta.ipTemplate
            else -> meta.domainTemplate
        }
        if (!config.hasTemplateFor(targetKind) && vendorTemplate.isNullOrBlank()) {
            return result(
                vendor,
                ScanStatus.NOT_CONFIGURED,
                "未配置${IntelTarget.label(targetKind)}模板",
                "在设置页填写对应的端点模板后生效"
            )
        }
        val interpretation = intelClient.query(meta, config, target, targetKind)
        return result(
            vendor,
            interpretation.status,
            interpretation.summary,
            interpretation.detail,
            meta.site
        )
    }

    /** 公开订阅源（Botvrij / Phishing Army 等）：域名哈希在列表中即命中 */
    private suspend fun checkBlocklist(domain: String, vendor: ScanVendor): ScanVendorResult {
        val hit = blocklistFeed.contains(vendor, domain)
        return if (hit) {
            result(vendor, ScanStatus.MALICIOUS, "命中 ${vendor.name} 域名黑名单（$domain）")
        } else {
            result(vendor, ScanStatus.CLEAN, "未命中 ${vendor.name} 域名黑名单")
        }
    }

    // ---------- 需密钥来源 ----------

    private suspend fun checkVirusTotal(
        domain: String,
        vendor: ScanVendor,
        key: String
    ): ScanVendorResult {
        if (key.isBlank()) {
            return notConfigured(vendor, "VirusTotal API key")
        }
        val request = Request.Builder()
            .url("https://www.virustotal.com/api/v3/domains/$domain")
            .header("x-apikey", key.trim())
            .get()
            .build()

        return client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            when {
                response.code == 401 || response.code == 403 ->
                    return result(vendor, ScanStatus.NOT_CONFIGURED, "API key 无效或无权限")

                response.code == 404 ->
                    return result(vendor, ScanStatus.UNKNOWN, "VirusTotal 未收录该域名")

                response.code == 429 ->
                    return result(vendor, ScanStatus.RATE_LIMITED, "VirusTotal 公共 API 限流（4 次/分钟）")

                !response.isSuccessful ->
                    return result(vendor, ScanStatus.ERROR, "VirusTotal 返回 HTTP ${response.code}")

                else -> {
                    val attributes = runCatching {
                        json.parseToJsonElement(body).jsonObject["data"]?.jsonObject
                            ?.get("attributes")?.jsonObject
                    }.getOrNull()
                    val stats = attributes?.get("last_analysis_stats")?.let {
                        runCatching { it.jsonObject }.getOrNull()
                    }
                    if (stats == null) {
                        return result(vendor, ScanStatus.UNKNOWN, "未解析到分析统计字段")
                    }
                    val malicious = stats.intOrZero("malicious")
                    val suspicious = stats.intOrZero("suspicious")
                    val harmless = stats.intOrZero("harmless")
                    val undetected = stats.intOrZero("undetected")
                    val total = malicious + suspicious + harmless + undetected
                    when {
                        malicious > 0 -> result(
                            vendor,
                            ScanStatus.MALICIOUS,
                            "$malicious/$total 个引擎判定为恶意",
                            "可疑 $suspicious · 未检出 $undetected",
                            "https://www.virustotal.com/gui/domain/$domain"
                        )

                        suspicious > 0 -> result(
                            vendor,
                            ScanStatus.SUSPICIOUS,
                            "$suspicious/$total 个引擎标记为可疑",
                            "恶意 $malicious · 未检出 $undetected",
                            "https://www.virustotal.com/gui/domain/$domain"
                        )

                        else -> result(
                            vendor,
                            ScanStatus.CLEAN,
                            "0/$total 个引擎判定恶意",
                            "未检出 $undetected",
                            "https://www.virustotal.com/gui/domain/$domain"
                        )
                    }
                }
            }
        }
    }

    // ---------- 工具 ----------

    private fun severityRank(status: ScanStatus): Int = when (status) {
        ScanStatus.MALICIOUS -> 0
        ScanStatus.SUSPICIOUS -> 1
        ScanStatus.CLEAN -> 2
        ScanStatus.UNKNOWN -> 3
        ScanStatus.RATE_LIMITED -> 4
        ScanStatus.NOT_CONFIGURED -> 5
        ScanStatus.ERROR -> 6
    }

    private fun result(
        vendor: ScanVendor,
        status: ScanStatus,
        summary: String,
        detail: String? = null,
        referenceUrl: String? = vendor.site
    ) = ScanVendorResult(
        vendorId = vendor.id,
        vendorName = vendor.name,
        status = status,
        summary = summary,
        detail = detail,
        referenceUrl = referenceUrl,
        keyless = vendor.keyless
    )

    private fun notConfigured(vendor: ScanVendor, keyName: String) = result(
        vendor,
        ScanStatus.NOT_CONFIGURED,
        "未配置 $keyName",
        "在设置页填写后重新扫描；未配置时该来源不参与判定"
    )

    private fun JsonObject.intOrZero(key: String): Int =
        (this[key] as? JsonPrimitive)?.content?.toIntOrNull() ?: 0

    private fun JsonObject.stringOrNull(key: String): String? =
        (this[key] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }

    /** 后台预热订阅源，首次扫描不用等下载 */
    suspend fun warmUpFeeds() {
        blocklistFeed.warmUp(vendorLoader())
    }

    private val AI_VENDOR = ScanVendor(
        id = "ai_analyst",
        name = "AI 解读",
        keyless = false,
        checks = "由 AI 模型综合各来源判断"
    )

    private companion object {
        const val VENDOR_TIMEOUT_MS = 8_000L
        const val FEED_TIMEOUT_MS = 30_000L
        const val OTX_TIMEOUT_MS = 20_000L
        const val MAX_PARALLEL = 4
        const val SPAMHAUS_PREFIX = "127.0.1."
        const val SURBL_PREFIX = "127.0.0."
    }
}