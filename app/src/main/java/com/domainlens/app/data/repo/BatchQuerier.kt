package com.domainlens.app.data.repo

import com.domainlens.app.model.IssueCode
import com.domainlens.app.model.LookupResult
import com.domainlens.app.model.QueryIssue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeout
import java.util.concurrent.atomic.AtomicInteger

data class BatchEntry(
    val domain: String,
    val result: LookupResult
)

data class BatchTick(
    val entry: BatchEntry,
    val completed: Int,
    val total: Int
)

/**
 * 批量查询：Semaphore 控并发（默认 5），每个域名独立协程，
 * 单域名超时 10s、可重试一次；任一域名失败只产生一条 Failure，不影响其它域名。
 */
class BatchQuerier(
    private val repository: DomainRepository,
    private val settingsConcurrency: suspend () -> Int = { 5 }
) {

    fun run(
        domains: List<String>,
        concurrency: Int? = null,
        forceRefresh: Boolean = false
    ): Flow<BatchTick> = channelFlow {
        val unique = LinkedHashSet<String>()
        domains.forEach { raw ->
            val trimmed = raw.trim()
            if (trimmed.isNotEmpty()) unique += trimmed
        }
        if (unique.isEmpty()) return@channelFlow

        val total = unique.size
        val permits = (concurrency ?: settingsConcurrency()).coerceIn(1, MAX_CONCURRENCY)
        val semaphore = Semaphore(permits)
        val completed = AtomicInteger(0)

        unique.forEach { domain ->
            launch(Dispatchers.IO) {
                semaphore.withPermit {
                    val result = queryWithRetry(domain, forceRefresh)
                    val done = completed.incrementAndGet()
                    send(BatchTick(BatchEntry(domain, result), done, total))
                }
            }
        }
    }

    private suspend fun queryWithRetry(domain: String, forceRefresh: Boolean): LookupResult {
        var attempt = 0
        while (true) {
            val result = try {
                withTimeout(PER_DOMAIN_TIMEOUT_MS) { repository.query(domain, forceRefresh) }
            } catch (e: TimeoutCancellationException) {
                LookupResult.Failure(
                    domain,
                    QueryIssue(
                        IssueCode.TIMEOUT,
                        "查询超时（${PER_DOMAIN_TIMEOUT_MS / 1000}s），请稍后重试或降低并发数"
                    )
                )
            }

            if (result is LookupResult.Success) return result

            val issue = (result as LookupResult.Failure).issue
            // 只重试“可能是瞬时”的错误；域名不存在、TLD 不支持重试也没有意义
            if (issue.code !in RETRYABLE_CODES || attempt >= MAX_RETRIES) return result

            attempt++
            delay(RETRY_BASE_DELAY_MS * attempt)
        }
    }

    companion object {
        const val DEFAULT_CONCURRENCY = 5
        const val MAX_CONCURRENCY = 10
        const val PER_DOMAIN_TIMEOUT_MS = 10_000L
        private const val MAX_RETRIES = 1
        private const val RETRY_BASE_DELAY_MS = 600L

        private val RETRYABLE_CODES = setOf(
            IssueCode.TIMEOUT,
            IssueCode.SERVER_ERROR
        )
    }
}