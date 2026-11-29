package com.domainlens.app.model

/**
 * 单个域名的查询结果。批量任务里每个域名各自持有一个 LookupResult，
 * 因此某个域名失败不会影响其它域名的结果。
 */
sealed interface LookupResult {
    data class Success(
        val report: DomainReport,
        val fromCache: Boolean = false
    ) : LookupResult

    data class Failure(
        val domain: String,
        val issue: QueryIssue
    ) : LookupResult
}