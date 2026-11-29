package com.domainlens.app.data.whois

import com.domainlens.app.model.IssueCode
import com.domainlens.app.model.QueryIssue
import com.domainlens.app.util.QueryException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException

/** 一次 WHOIS 往返的原始文本：注册局 +（尽力而为的）注册商 */
data class WhoisFetch(
    val registryText: String,
    val registrarText: String?,
    val server: String
)

/**
 * 43 端口原始 TCP WHOIS：仅作为 RDAP 不可用时的回退通道。
 * 注意移动网络常封 43 端口，此时会以 SERVER_ERROR / TIMEOUT 失败，上层会明确提示原因。
 */
class WhoisTcpClient(
    private val directory: WhoisServerDirectory,
    private val timeoutMs: Int = 10_000
) {

    suspend fun query(domain: String, tld: String): WhoisFetch = withContext(Dispatchers.IO) {
        val server = directory.serverFor(tld) ?: throw QueryException(
            QueryIssue(
                IssueCode.TLD_UNSUPPORTED,
                "TLD .$tld 既没有内置 WHOIS 服务器，RDAP 也未返回数据"
            )
        )

        val registryText = try {
            fetch(server, domain)
        } catch (e: SocketTimeoutException) {
            throw QueryException(
                QueryIssue(IssueCode.TIMEOUT, "WHOIS 服务器 $server 响应超时（${timeoutMs / 1000}s）")
            )
        } catch (e: IOException) {
            throw QueryException(
                QueryIssue(IssueCode.SERVER_ERROR, "连接 WHOIS 服务器 $server 失败：${e.message ?: "网络异常"}")
            )
        }

        if (WhoisTextParser.isRateLimited(registryText)) {
            throw QueryException(QueryIssue(IssueCode.RATE_LIMITED, "WHOIS 服务器 $server 触发查询频率限制"))
        }
        if (WhoisTextParser.isNotFound(registryText)) {
            throw QueryException(QueryIssue(IssueCode.DOMAIN_NOT_FOUND, "WHOIS 无该域名记录（未注册或已过期删除）"))
        }

        // 注册局文本一般只有注册商名称；再问一次注册商 WHOIS 才能拿到 IANA ID / 滥用邮箱。
        // 这一步失败不影响主结果，按“可选补充”处理。
        val referral = WhoisTextParser.extractReferral(registryText)
            ?.takeIf { !it.equals(server, ignoreCase = true) }
        val registrarText = referral?.let { host ->
            runCatching { fetch(host, domain) }
                .getOrNull()
                ?.takeUnless { WhoisTextParser.isRateLimited(it) || WhoisTextParser.isNotFound(it) }
        }

        WhoisFetch(registryText, registrarText, server)
    }

    private fun fetch(server: String, domain: String): String {
        Socket().use { socket ->
            socket.connect(InetSocketAddress(server, WHOIS_PORT), timeoutMs)
            socket.soTimeout = timeoutMs
            socket.getOutputStream().apply {
                write("$domain\r\n".toByteArray(Charsets.US_ASCII))
                flush()
            }

            val buffer = ByteArray(BUFFER_SIZE)
            val out = ByteArrayOutputStream()
            socket.getInputStream().use { input ->
                while (out.size() < MAX_RESPONSE_BYTES) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    out.write(buffer, 0, read)
                }
            }
            return decode(out.toByteArray())
        }
    }

    /** 少数注册局仍返回 Latin-1：UTF-8 解码出现替换字符时回退 */
    private fun decode(bytes: ByteArray): String {
        val utf8 = bytes.toString(Charsets.UTF_8)
        return if (utf8.contains('\uFFFD')) bytes.toString(Charsets.ISO_8859_1) else utf8
    }

    companion object {
        private const val WHOIS_PORT = 43
        private const val BUFFER_SIZE = 4096
        private const val MAX_RESPONSE_BYTES = 512 * 1024
    }
}