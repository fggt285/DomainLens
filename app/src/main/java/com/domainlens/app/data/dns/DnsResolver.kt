package com.domainlens.app.data.dns

import android.content.Context
import android.net.ConnectivityManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xbill.DNS.ARecord
import org.xbill.DNS.DClass
import org.xbill.DNS.Lookup
import org.xbill.DNS.MXRecord
import org.xbill.DNS.Message
import org.xbill.DNS.NSRecord
import org.xbill.DNS.Name
import org.xbill.DNS.Rcode
import org.xbill.DNS.Record
import org.xbill.DNS.Section
import org.xbill.DNS.SimpleResolver
import org.xbill.DNS.TXTRecord
import org.xbill.DNS.Type
import java.net.InetAddress

data class AddressLookup(
    val addresses: List<String> = emptyList(),
    /** null 表示查询成功（无论是否命中），非 null 表示 DNS 查询本身失败 */
    val error: String? = null
)

data class DnsAnswer(
    val nameServers: List<String> = emptyList(),
    val addresses: List<String> = emptyList(),
    val error: String? = null
)

/**
 * dnsjava 查询 NS / A。
 * Android 上没有 /etc/resolv.conf，dnsjava 的默认 resolver 常常取不到系统 DNS，
 * 所以这里显式用 ConnectivityManager 拿当前网络的 DNS 服务器构造 SimpleResolver。
 */
class DnsResolver(context: Context) {

    private val appContext = context.applicationContext

    private val resolver: SimpleResolver by lazy { buildResolver() }

    suspend fun resolve(domain: String): DnsAnswer = withContext(Dispatchers.IO) {
        // dnsjava 2.x 通过静态默认 resolver 生效
        Lookup.setDefaultResolver(resolver)

        val nameServers = query(domain, Type.NS)
            .mapNotNull { (it as? NSRecord)?.target?.toString() }
            .map { it.trimEnd('.').lowercase() }
            .distinct()

        val addresses = query(domain, Type.A)
            .mapNotNull { (it as? ARecord)?.address?.hostAddress }
            .distinct()

        DnsAnswer(
            nameServers = nameServers,
            addresses = addresses,
            error = if (nameServers.isEmpty() && addresses.isEmpty()) "DNS 查询无返回（可能域名无解析记录或 DNS 被拦截）" else null
        )
    }

    /**
     * 通用 A 记录查询（供 DNSBL 判断黑名单命中）。
     * 用 RCODE 区分 NXDOMAIN（未收录，属于“未命中”）与其他错误，避免把查询失败当成“安全”。
     */
    suspend fun lookupAddresses(name: String): AddressLookup = withContext(Dispatchers.IO) {
        try {
            val query = Message.newQuery(Record.newRecord(Name.fromString("$name."), Type.A, DClass.IN))
            val response = resolver.send(query)
            when (response.rcode) {
                Rcode.NOERROR -> AddressLookup(
                    response.getSectionArray(Section.ANSWER)
                        .mapNotNull { (it as? ARecord)?.address?.hostAddress }
                )
                Rcode.NXDOMAIN -> AddressLookup(emptyList(), null)
                else -> AddressLookup(emptyList(), "DNS RCODE ${Rcode.string(response.rcode)}")
            }
        } catch (e: Exception) {
            AddressLookup(emptyList(), e.message ?: e.javaClass.simpleName)
        }
    }

    /** MX 记录：用于体检“是否具备收信能力” */
    suspend fun mxRecords(domain: String): List<String> = withContext(Dispatchers.IO) {
        Lookup.setDefaultResolver(resolver)
        query(domain, Type.MX)
            .mapNotNull { (it as? MXRecord)?.target?.toString()?.trimEnd('.')?.lowercase() }
            .distinct()
    }

    /** TXT 记录：SPF（本域）与 DMARC（_dmarc 子域）都从这里取 */
    suspend fun txtRecords(name: String): List<String> = withContext(Dispatchers.IO) {
        Lookup.setDefaultResolver(resolver)
        query(name, Type.TXT)
            .mapNotNull { (it as? TXTRecord)?.strings?.joinToString("") }
            .map { it.trim() }
            .filter { it.isNotEmpty() }
    }

    /** DNSSEC 基础判断：本区是否有 DNSKEY、父区是否有 DS */
    suspend fun dnssecPresent(domain: String): Pair<Boolean, Boolean> = withContext(Dispatchers.IO) {
        Lookup.setDefaultResolver(resolver)
        val dnskey = query(domain, Type.DNSKEY).isNotEmpty()
        val ds = query(domain, Type.DS).isNotEmpty()
        dnskey to ds
    }

    private fun query(domain: String, type: Int): List<Record> = try {
        Lookup(domain, type).run()?.toList().orEmpty()
    } catch (e: Exception) {
        // 单个记录类型失败不应该让整次查询失败，交由上层作为部分失败处理
        emptyList()
    }

    private fun buildResolver(): SimpleResolver {
        val dnsServer = systemDnsServers().firstOrNull()
        // 说明：dnsjava 2.x 的 SimpleResolver 未开放 timeout 的公开 setter，
        // 这里沿用其默认超时；整体超时由 Repository 的 10s 预算兜底。
        return try {
            if (dnsServer != null) {
                SimpleResolver(dnsServer.hostAddress)
            } else {
                SimpleResolver()
            }
        } catch (e: Exception) {
            SimpleResolver()
        }
    }

    private fun systemDnsServers(): List<InetAddress> {
        val manager = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return emptyList()
        val network = manager.activeNetwork ?: return emptyList()
        val linkProperties = manager.getLinkProperties(network) ?: return emptyList()
        return linkProperties.dnsServers
    }
}