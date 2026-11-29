package com.domainlens.app.data.repo

import com.domainlens.app.data.WhoisSnapshot
import com.domainlens.app.data.abuse.AbuseFormRepository
import com.domainlens.app.data.dns.DnsAnswer
import com.domainlens.app.data.dns.DnsResolver
import com.domainlens.app.data.hosting.HostingRepository
import com.domainlens.app.data.ip.AsnLookup
import com.domainlens.app.data.local.DomainCacheDao
import com.domainlens.app.data.local.AppSettings
import com.domainlens.app.data.local.DomainCacheEntity
import com.domainlens.app.data.local.SettingsStore
import com.domainlens.app.data.remote.RdapClient
import com.domainlens.app.data.source.DataSourceRepository
import com.domainlens.app.data.whois.WhoisTcpClient
import com.domainlens.app.data.whois.WhoisTextParser
import com.domainlens.app.model.AbuseContact
import com.domainlens.app.model.AddressInfo
import com.domainlens.app.model.DomainEvents
import com.domainlens.app.model.DomainReport
import com.domainlens.app.model.IssueCode
import com.domainlens.app.model.LookupResult
import com.domainlens.app.model.QueryIssue
import com.domainlens.app.model.RegisteredDomain
import com.domainlens.app.model.RegistrarInfo
import com.domainlens.app.model.WhoisSource
import com.domainlens.app.util.DomainUtil
import com.domainlens.app.util.ReportDiff
import com.domainlens.app.util.QueryException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * 查询编排：缓存 → 网络判断 → RDAP → WHOIS 回退 → DNS → 托管商推断 → ASN 补全 → 回写缓存。
 *
 * 设计要点：
 * 1. RDAP 与 WHOIS 是“主数据”的互斥来源，一个成功即可；两者都失败时按优先级归类失败原因。
 * 2. DNS / 托管商 / ASN 属于“附加信息”，失败只记 warning，不影响域名是否查询成功。
 * 3. 任何失败都以 LookupResult.Failure 返回，不抛异常给批量任务，保证单个域名失败不中断整批。
 */
class DomainRepository(
    private val rdapClient: RdapClient,
    private val dataSourceRepository: DataSourceRepository,
    private val whoisClient: WhoisTcpClient,
    private val dnsResolver: DnsResolver,
    private val asnLookup: AsnLookup,
    private val hostingRepository: HostingRepository,
    private val abuseFormRepository: AbuseFormRepository,
    private val cacheDao: DomainCacheDao,
    private val settingsStore: SettingsStore,
    private val networkMonitor: NetworkMonitor,
    private val json: Json,
    private val clock: () -> Long = System::currentTimeMillis
) {

    private data class AcquiredWhois(val snapshot: WhoisSnapshot, val source: WhoisSource)

    suspend fun query(rawDomain: String, forceRefresh: Boolean = false): LookupResult {
        val parsed = DomainUtil.normalize(rawDomain)
            ?: return LookupResult.Failure(
                rawDomain.trim(),
                QueryIssue(IssueCode.INVALID_DOMAIN, "不是有效域名：${rawDomain.trim()}")
            )

        // 1) 缓存：TTL 内直接返回，避免重复打 WHOIS 触发限流
        if (!forceRefresh) {
            readCache(parsed.domain)?.let { return LookupResult.Success(it, fromCache = true) }
        }

        if (!networkMonitor.isOnline()) {
            return LookupResult.Failure(
                parsed.domain,
                QueryIssue(IssueCode.NO_NETWORK, "当前无可用网络，请检查网络连接后重试")
            )
        }

        val settings = settingsStore.current()
        val issues = mutableListOf<QueryIssue>()
        // 整条链路共享一个截止时间：单域名总耗时不超过 10s，失败换通道不叠加超时
        val deadline = clock() + TOTAL_BUDGET_MS

        // 2) WHOIS 主数据（RDAP 优先，失败回退 43 端口）
        val acquired = acquireWhois(parsed, issues, deadline, settings)
            ?: return LookupResult.Failure(parsed.domain, issues.last())

        // 3) DNS：失败降级为空结果，并给出原因
        val dnsBudget = remainingMs(deadline)
        val dns: DnsAnswer = if (dnsBudget < MIN_STAGE_MS) {
            DnsAnswer(error = "时间预算不足，未能完成 DNS 查询")
        } else {
            try {
                withTimeoutOrNull(dnsBudget) { dnsResolver.resolve(parsed.domain) }
                    ?: DnsAnswer(error = "DNS 查询超时，未拿到 NS / A 记录")
            } catch (e: Exception) {
                DnsAnswer(error = "DNS 查询异常：${e.message ?: e.javaClass.simpleName}")
            }
        }
        dns.error?.let { issues += QueryIssue(IssueCode.DNS_FAILED, it) }

        // 4) NS 列表：DNS 实时结果优先，缺失时用 WHOIS 里的 NS 兜底（部分注册局 NS 已迁移但仍留在 WHOIS）
        val nameServers = dns.nameServers.ifEmpty { acquired.snapshot.nameServers }
            .map { it.lowercase().trimEnd('.') }
            .distinct()

        // 5) 托管商推断：纯本地映射表，不联网
        val hosting = try {
            hostingRepository.load().infer(nameServers)
        } catch (e: Exception) {
            null
        }

        // 6) A 记录 → ASN / 组织（可选，失败只提示）
        val addresses = resolveAddresses(
            ips = dns.addresses,
            asnEnabled = settings.asnEnabled,
            ipinfoToken = settings.ipinfoToken,
            issues = issues,
            deadline = deadline
        )

        val now = clock()
        val report = DomainReport(
            domain = parsed.domain,
            registrar = acquired.snapshot.registrarName?.let {
                RegistrarInfo(
                    name = it,
                    ianaId = acquired.snapshot.registrarIanaId,
                    abuseEmail = acquired.snapshot.abuseEmail,
                    whoisServer = acquired.snapshot.registrarWhoisServer
                )
            },
            abuse = buildAbuseContact(acquired.snapshot, acquired.source),
            events = DomainEvents(
                registered = acquired.snapshot.registered,
                updated = acquired.snapshot.updated,
                expires = acquired.snapshot.expires
            ),
            statuses = acquired.snapshot.statuses,
            nameServers = nameServers,
            hosting = hosting,
            addresses = addresses,
            source = acquired.source,
            fetchedAt = now,
            issues = issues.distinctBy { it.code }
        )

        // 与上一次本地快照对比（含过期缓存），把变化写进本次报告，便于发现到期日/NS 被改动
        val changes = readPrevious(parsed.domain)?.let { previous ->
            ReportDiff.compare(previous, report)
        }.orEmpty()
        val finalReport = if (changes.isEmpty()) report else report.copy(changes = changes)

        // 7) 回写缓存：失败不影响本次返回
        runCatching {
            cacheDao.upsert(
                DomainCacheEntity(
                    domain = parsed.domain,
                    payload = json.encodeToString(finalReport),
                    fetchedAt = now
                )
            )
            // 顺带清理两倍 TTL 以外的旧记录，避免表无限增长
            cacheDao.deleteOlderThan(now - CACHE_TTL_MS * 2)
        }

        return LookupResult.Success(finalReport)
    }

    private suspend fun acquireWhois(
        parsed: RegisteredDomain,
        issues: MutableList<QueryIssue>,
        deadline: Long,
        settings: AppSettings
    ): AcquiredWhois? {
        var rdapIssue: QueryIssue? = null
        // 先跑 RDAP，但为 WHOIS 回退预留 WHOIS_RESERVE_MS，避免第一条通道把预算吃光
        val rdapBudget = minOf(RDAP_BUDGET_MS, remainingMs(deadline) - WHOIS_RESERVE_MS)
            .coerceAtLeast(MIN_STAGE_MS)
        try {
            val catalog = dataSourceRepository.load()
            val endpoint = catalog.resolve(
                providerId = settings.dataSourceId,
                customEndpoint = settings.rdapEndpoint,
                domain = parsed.domain,
                tld = parsed.tld
            )
            if (endpoint.fellBack) {
                issues += QueryIssue(
                    IssueCode.DATA_SOURCE_FALLBACK,
                    endpoint.note ?: "所选数据源不覆盖该后缀，已回退自动 RDAP"
                )
            }
            val snapshot = withTimeout(rdapBudget) { rdapClient.lookup(endpoint.url) }
            if (snapshot.hasCoreData()) {
                return AcquiredWhois(snapshot, WhoisSource.RDAP)
            }
            rdapIssue = QueryIssue(IssueCode.NO_WHOIS_DATA, "RDAP 未返回注册商 / 日期 / 状态等关键字段")
        } catch (e: QueryException) {
            rdapIssue = e.issue
        } catch (e: TimeoutCancellationException) {
            rdapIssue = QueryIssue(IssueCode.TIMEOUT, "RDAP 查询超时（${rdapBudget / 1000}s）")
        }

        var whoisIssue: QueryIssue? = null
        val whoisBudget = minOf(WHOIS_BUDGET_MS, remainingMs(deadline)).coerceAtLeast(MIN_STAGE_MS)
        try {
            val fetch = withTimeout(whoisBudget) { whoisClient.query(parsed.domain, parsed.tld) }
            val snapshot = WhoisTextParser.parse(fetch.registryText, fetch.registrarText)
            if (snapshot.hasCoreData()) {
                return AcquiredWhois(snapshot, WhoisSource.WHOIS_TCP)
            }
            whoisIssue = QueryIssue(IssueCode.NO_WHOIS_DATA, "WHOIS 文本未解析到注册商 / 日期 / 状态")
        } catch (e: QueryException) {
            whoisIssue = e.issue
        } catch (e: TimeoutCancellationException) {
            whoisIssue = QueryIssue(IssueCode.TIMEOUT, "WHOIS 查询超时（${whoisBudget / 1000}s）")
        }

        issues += classify(rdapIssue, whoisIssue, parsed.tld)
        return null
    }

    /**
     * 失败原因归类。优先级：域名不存在 > TLD 不支持 > 限流 > 无网络 > 超时 > 无数据。
     * 之所以把“不存在”放最前：RDAP 404 + WHOIS 查无记录是最确定的结论，比网络类错误更能指导用户。
     */
    private fun classify(rdapIssue: QueryIssue?, whoisIssue: QueryIssue?, tld: String): QueryIssue {
        val rdapCode = rdapIssue?.code
        val whoisCode = whoisIssue?.code

        val tldUnsupported = QueryIssue(
            IssueCode.TLD_UNSUPPORTED,
            "TLD .$tld 没有可用的 RDAP 服务，也没有内置 WHOIS 服务器，无法查询该后缀"
        )

        if (whoisCode == IssueCode.TLD_UNSUPPORTED) return tldUnsupported
        if (whoisCode == IssueCode.DOMAIN_NOT_FOUND || rdapCode == IssueCode.DOMAIN_NOT_FOUND) {
            return QueryIssue(
                IssueCode.DOMAIN_NOT_FOUND,
                "域名未注册，或注册局未公开该域名的 WHOIS / RDAP 记录"
            )
        }
        if (rdapCode == IssueCode.RATE_LIMITED || whoisCode == IssueCode.RATE_LIMITED) {
            return QueryIssue(
                IssueCode.RATE_LIMITED,
                "查询被限流，请降低并发数或稍后重试（已缓存域名不受影响）"
            )
        }
        if (rdapCode == IssueCode.NO_NETWORK || whoisCode == IssueCode.NO_NETWORK) {
            return QueryIssue(IssueCode.NO_NETWORK, "网络请求失败，请检查网络或代理设置")
        }
        if (rdapCode == IssueCode.TIMEOUT || whoisCode == IssueCode.TIMEOUT) {
            return QueryIssue(IssueCode.TIMEOUT, "查询超时（RDAP 与 WHOIS 均未在 10s 预算内返回）")
        }
        if (rdapCode == IssueCode.NO_WHOIS_DATA && whoisCode == null) {
            return rdapIssue ?: QueryIssue(IssueCode.NO_WHOIS_DATA, "未获取到 WHOIS / RDAP 数据")
        }
        if (rdapCode == IssueCode.NO_WHOIS_DATA && whoisCode == IssueCode.NO_WHOIS_DATA) {
            return QueryIssue(
                IssueCode.NO_WHOIS_DATA,
                "该域名没有公开的 WHOIS / RDAP 数据（可能启用了隐私保护，或注册局不提供公开查询）"
            )
        }
        return whoisIssue ?: rdapIssue
            ?: QueryIssue(IssueCode.NO_WHOIS_DATA, "未获取到 WHOIS / RDAP 数据")
    }

    private suspend fun resolveAddresses(
        ips: List<String>,
        asnEnabled: Boolean,
        ipinfoToken: String,
        issues: MutableList<QueryIssue>,
        deadline: Long
    ): List<AddressInfo> {
        if (ips.isEmpty()) return emptyList()
        if (!asnEnabled) return ips.map { AddressInfo(it) }

        // ASN 只是附加信息：剩余预算不足时跳过，不拖垮主结果
        if (remainingMs(deadline) < ASN_MIN_REMAINING_MS) {
            issues += QueryIssue(IssueCode.ASN_FAILED, "时间预算不足，未查询 ASN 归属，仅展示 IP")
            return ips.map { AddressInfo(it) }
        }

        val results = ips.take(MAX_ASN_LOOKUPS).map { ip ->
            try {
                withTimeoutOrNull(minOf(ASN_TIMEOUT_MS, remainingMs(deadline))) {
                    asnLookup.enrich(ip, ipinfoToken)
                } ?: AddressInfo(ip)
            } catch (e: Exception) {
                AddressInfo(ip)
            }
        }
        if (results.all { it.asn == null && it.organization == null }) {
            issues += QueryIssue(IssueCode.ASN_FAILED, "ASN 归属查询失败（接口限流或网络受限），仅展示 IP")
        }
        return results
    }

    /**
     * 组装滥用投诉信息：
     * 邮箱只取 RDAP/WHOIS 真实返回（不做任何猜测或拼接）；表单链接来自本地映射表，
     * 未收录该注册商时回退到通用入口并标记 formIsGeneric，界面会明确说明。
     */
    private suspend fun buildAbuseContact(
        snapshot: WhoisSnapshot,
        source: WhoisSource
    ): AbuseContact? {
        val email = snapshot.abuseEmails.firstOrNull { it.contains('@') }
            ?: snapshot.abuseEmail?.takeIf { it.contains('@') }

        val formMap = runCatching { abuseFormRepository.load() }.getOrNull()
        // 专属表单与通用兜底分开保存：界面先展示专属，未收录时明确提示，通用入口固定放最后
        val specific = formMap?.matchRegistrar(snapshot.registrarIanaId, snapshot.registrarName)
        val generic = formMap?.genericMatch()

        if (email == null && specific == null && generic == null) return null

        return AbuseContact(
            email = email,
            emailSource = if (email != null) {
                when (source) {
                    WhoisSource.RDAP -> "RDAP"
                    WhoisSource.WHOIS_TCP -> "WHOIS"
                    WhoisSource.NONE -> null
                }
            } else {
                null
            },
            formUrl = specific?.formUrl,
            formProvider = specific?.provider,
            formIsGeneric = false,
            formBasis = specific?.matchedBy,
            formSource = formMap?.source,
            genericProvider = formMap?.fallback?.provider,
            genericFormUrl = formMap?.fallback?.formUrl,
            genericNote = formMap?.fallback?.note
        )
    }

    private suspend fun readPrevious(domain: String): DomainReport? {
        val entity = runCatching { cacheDao.find(domain) }.getOrNull() ?: return null
        return runCatching { json.decodeFromString<DomainReport>(entity.payload) }.getOrNull()
    }

    private suspend fun readCache(domain: String): DomainReport? {
        val entity = runCatching { cacheDao.find(domain) }.getOrNull() ?: return null
        if (clock() - entity.fetchedAt > CACHE_TTL_MS) return null
        return runCatching { json.decodeFromString<DomainReport>(entity.payload) }.getOrNull()
    }

    suspend fun clearCache() {
        cacheDao.clear()
    }

    suspend fun cacheCount(): Int = runCatching { cacheDao.count() }.getOrDefault(0)

    /** 距离截止时间还剩多少毫秒，用于各阶段分配预算 */
    private fun remainingMs(deadline: Long): Long = (deadline - clock()).coerceAtLeast(0L)

    companion object {
        /** 缓存有效期：24 小时，兼顾“数据不太旧”和“不反复触发 WHOIS 限流” */
        const val CACHE_TTL_MS = 24 * 60 * 60 * 1000L

        /** 单域名整条链路总预算：10s（对应“查询超时 10s”） */
        const val TOTAL_BUDGET_MS = 10_000L

        /** RDAP 单次请求预算 */
        private const val RDAP_BUDGET_MS = 6_000L

        /** 为 WHOIS 回退预留的时间，保证 RDAP 超时后仍有通道可试 */
        private const val WHOIS_RESERVE_MS = 3_000L

        /** WHOIS 单次请求预算 */
        private const val WHOIS_BUDGET_MS = 6_000L

        /** 单个阶段的最低预算，低于此值直接跳过并如实说明 */
        private const val MIN_STAGE_MS = 1_000L

        /** ASN 查询单次预算与最低剩余预算 */
        private const val ASN_TIMEOUT_MS = 3_000L
        private const val ASN_MIN_REMAINING_MS = 1_500L

        /** 单域名最多补全几个 A 记录，避免免费 ASN 接口被打爆 */
        private const val MAX_ASN_LOOKUPS = 4
    }
}