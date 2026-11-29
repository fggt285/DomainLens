package com.domainlens.app.data.health

import com.domainlens.app.data.dns.DnsResolver
import com.domainlens.app.model.HealthCheck
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.security.cert.X509Certificate

/**
 * 域名健康体检。
 *
 * 包含四项互相独立的检查：
 * 1. DNSSEC：本区 DNSKEY + 父区 DS 是否都存在；
 * 2. MX：是否配置邮件交换记录；
 * 3. HTTP：跟随跳转后的状态码与最终地址（优先 https，失败再退回 http）；
 * 4. TLS：证书颁发者与剩余有效天数。
 *
 * 任一项失败都不抛出到上层，统一写入 HealthCheck.error，避免“体检”把查询页打断。
 */
class HealthChecker(
    private val client: OkHttpClient,
    private val dnsResolver: DnsResolver,
    private val clock: () -> Long = System::currentTimeMillis
) {

    suspend fun check(domain: String): HealthCheck = withContext(Dispatchers.IO) {
        var error: String? = null

        val mx = runCatching { dnsResolver.mxRecords(domain) }
            .getOrElse {
                error = "MX 记录查询失败：${it.message ?: it.javaClass.simpleName}"
                emptyList()
            }

        val dnssec = runCatching { dnsResolver.dnssecPresent(domain) }
            .getOrElse {
                error = listOfNotNull(error, "DNSSEC 查询失败：${it.message ?: it.javaClass.simpleName}")
                    .joinToString("；")
                false to false
            }

        // 邮件认证失败只影响这两项，不覆盖其它体检结果
        val emailAuth = runCatching {
            val domainTxt = dnsResolver.txtRecords(domain)
            val dmarcTxt = dnsResolver.txtRecords("_dmarc.$domain")
            EmailAuthParser.parse(domainTxt, dmarcTxt)
        }.getOrElse { EmailAuth() }

        val http = runCatching { probeHttp(domain) }
            .getOrElse {
                error = listOfNotNull(error, "HTTP 探测失败：${it.message ?: it.javaClass.simpleName}")
                    .joinToString("；")
                null
            }

        HealthCheck(
            domain = domain,
            dnskeyFound = dnssec.first,
            dsFound = dnssec.second,
            mx = mx,
            spfRecord = emailAuth.spfRecord,
            spfPolicy = emailAuth.spfPolicy,
            dmarcRecord = emailAuth.dmarcRecord,
            dmarcPolicy = emailAuth.dmarcPolicy,
            serverHeader = http?.serverHeader,
            cdn = http?.cdn,
            redirectChain = http?.redirectChain.orEmpty(),
            certChainLength = http?.certChainLength ?: 0,
            httpStatus = http?.statusCode,
            finalUrl = http?.finalUrl,
            redirects = http?.redirects ?: 0,
            tlsIssuer = http?.tlsIssuer,
            tlsExpiresAt = http?.tlsExpiresAt,
            tlsDaysLeft = http?.tlsDaysLeft,
            error = error,
            checkedAt = clock()
        )
    }

    private data class HttpProbe(
        val statusCode: Int,
        val finalUrl: String,
        val redirects: Int,
        val tlsIssuer: String?,
        val tlsExpiresAt: Long?,
        val tlsDaysLeft: Long?,
        val serverHeader: String?,
        val cdn: String?,
        val redirectChain: List<String>,
        val certChainLength: Int
    )

    private fun probeHttp(domain: String): HttpProbe? {
        // 先用 https，失败再退回 http：不少站点未启用 TLS，但 HTTP 仍可访问
        val attempts = listOf("https://$domain/", "http://$domain/")
        var lastError: Exception? = null
        for (url in attempts) {
            try {
                return probe(url)
            } catch (e: Exception) {
                lastError = e
            }
        }
        throw lastError ?: IllegalStateException("HTTP 探测失败")
    }

    private fun probe(url: String): HttpProbe {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "DomainLens/1.3 (Android)")
            .get()
            .build()

        return client.newCall(request).execute().use { response ->
            val redirects = generateSequence(response) { it.priorResponse }.count() - 1
            val certificate = response.handshake?.peerCertificates?.firstOrNull() as? X509Certificate
            val expiresAt = certificate?.notAfter?.time
            val daysLeft = expiresAt?.let { (it - clock()) / DAY_MS }
            val chain = generateSequence(response) { it.priorResponse }
                .map { it.request.url.toString() }
                .toList()
                .reversed()
            val server = response.header("Server")
            val cdn = when {
                response.header("cf-ray") != null -> "Cloudflare"
                response.header("x-vercel-id") != null -> "Vercel"
                response.header("x-amz-cf-id") != null -> "Amazon CloudFront"
                response.header("x-cache") != null -> "CDN（x-cache）"
                response.header("via") != null -> "代理/CDN（via）"
                else -> null
            }
            HttpProbe(
                statusCode = response.code,
                finalUrl = response.request.url.toString(),
                redirects = redirects,
                tlsIssuer = certificate?.issuerDN?.name,
                tlsExpiresAt = expiresAt,
                tlsDaysLeft = daysLeft,
                serverHeader = server,
                cdn = cdn,
                redirectChain = chain,
                certChainLength = response.handshake?.peerCertificates?.size ?: 0
            )
        }
    }

    private companion object {
        const val DAY_MS = 24 * 60 * 60 * 1000L
    }
}