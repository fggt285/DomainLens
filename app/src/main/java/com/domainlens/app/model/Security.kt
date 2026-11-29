package com.domainlens.app.model

import kotlinx.serialization.Serializable

/** 单个厂商的扫描结论 */
@Serializable
enum class ScanStatus {
    /** 未发现风险 */
    CLEAN,
    /** 可疑，需要人工复核 */
    SUSPICIOUS,
    /** 明确判定为恶意 */
    MALICIOUS,
    /** 厂商未收录 / 无结论 */
    UNKNOWN,
    /** 需要 API key 但用户未配置 */
    NOT_CONFIGURED,
    /** 网络错误、超时或响应异常 */
    ERROR,
    /** 被厂商限流 */
    RATE_LIMITED
}

@Serializable
data class ScanVendorResult(
    val vendorId: String,
    val vendorName: String,
    val status: ScanStatus,
    /** 一行结论，直接展示 */
    val summary: String,
    /** 细节，例如命中条目数、黑名单返回码 */
    val detail: String? = null,
    /** 厂商查询页/说明页，便于人工复核 */
    val referenceUrl: String? = null,
    /** 该厂商是否无需密钥即可查询 */
    val keyless: Boolean = true
)

@Serializable
data class SecurityScan(
    val domain: String,
    val results: List<ScanVendorResult> = emptyList(),
    val overall: ScanStatus = ScanStatus.UNKNOWN,
    val scannedAt: Long = 0L,
    val fromCache: Boolean = false
) {
    /** 明确命中恶意/钓鱼的来源数量 */
    val hitCount: Int get() = results.count { it.status == ScanStatus.MALICIOUS }

    /** 真正给出了结论（干净或命中）的来源数量，未配置/失败不计入 */
    val checkedCount: Int get() = results.count {
        it.status == ScanStatus.CLEAN || it.status == ScanStatus.MALICIOUS || it.status == ScanStatus.SUSPICIOUS
    }

    companion object {
        /**
         * 汇总规则：任一厂商判恶意 → 恶意；否则任一可疑 → 可疑；
         * 只有全部“无结论/未配置/错误”时才是未知，避免把“没查成”说成“安全”。
         */
        fun aggregate(results: List<ScanVendorResult>): ScanStatus {
            if (results.any { it.status == ScanStatus.MALICIOUS }) return ScanStatus.MALICIOUS
            if (results.any { it.status == ScanStatus.SUSPICIOUS }) return ScanStatus.SUSPICIOUS
            if (results.any { it.status == ScanStatus.CLEAN }) return ScanStatus.CLEAN
            if (results.any { it.status == ScanStatus.RATE_LIMITED }) return ScanStatus.RATE_LIMITED
            return ScanStatus.UNKNOWN
        }
    }
}

/** 厂商元数据，来自 assets/scan_vendors.json，仅收录实测可用的来源 */
@Serializable
data class ScanVendor(
    val id: String,
    val name: String,
    val keyless: Boolean = true,
    val checks: String = "",
    val site: String? = null,
    val docs: String? = null,
    /** 需要密钥时对应的设置项标识 */
    val keySetting: String? = null,
    /** 免密钥订阅源地址；非空时由 BlocklistFeed 统一拉取与匹配 */
    val feedUrl: String? = null
)

@Serializable
data class ScanVendorFile(
    val version: Int = 1,
    val updatedAt: String? = null,
    val vendors: List<ScanVendor> = emptyList()
)