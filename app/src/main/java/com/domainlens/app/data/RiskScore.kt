package com.domainlens.app.data

import com.domainlens.app.model.ScanStatus
import com.domainlens.app.model.SecurityScan

/**
 * 综合风险评分（0-100，越高越危险）。
 *
 * 口径说明：
 * - 只做“加权汇总”，不引入新数据源：安全扫描结论、域名健康（DNSSEC/SPF/DMARC）、WHOIS 可用性；
 * - 没有任何可用证据时返回 unknown，不给 0 分，避免把“没查到”说成“安全”；
 * - 各项权重固定且可测，界面同时展示等级与依据，便于人工复核。
 */
data class RiskAssessment(
    val score: Int,
    val level: String,
    val reasons: List<String>
) {
    val isUnknown: Boolean get() = level == LEVEL_UNKNOWN

    companion object {
        const val LEVEL_LOW = "low"
        const val LEVEL_MEDIUM = "medium"
        const val LEVEL_HIGH = "high"
        const val LEVEL_UNKNOWN = "unknown"
    }
}

object RiskScorer {

    fun assess(
        scan: SecurityScan?,
        whoisMissing: Boolean = false,
        dnssecSigned: Boolean? = null,
        spfMissing: Boolean? = null,
        dmarcMissing: Boolean? = null
    ): RiskAssessment {
        if (scan == null && dnssecSigned == null && !whoisMissing) {
            return RiskAssessment(0, RiskAssessment.LEVEL_UNKNOWN, emptyList())
        }
        var score = 0
        val reasons = mutableListOf<String>()

        when {
            scan == null -> Unit
            scan.overall == ScanStatus.MALICIOUS -> {
                score += 70
                reasons += "安全扫描判恶意"
            }
            scan.overall == ScanStatus.SUSPICIOUS -> {
                score += 35
                reasons += "安全扫描存在可疑信号"
            }
            scan.overall == ScanStatus.CLEAN -> reasons += "安全扫描未见命中"
        }
        if (scan != null && scan.results.any { it.status == ScanStatus.RATE_LIMITED }) {
            score += 8
            reasons += "部分来源被限流，覆盖不足"
        }
        if (whoisMissing) {
            score += 20
            reasons += "未取得 WHOIS/RDAP 注册信息"
        }
        if (dnssecSigned == false) {
            score += 8
            reasons += "DNSSEC 未签名"
        }
        if (spfMissing == true) {
            score += 6
            reasons += "未配置 SPF"
        }
        if (dmarcMissing == true) {
            score += 10
            reasons += "未配置 DMARC"
        }

        score = score.coerceIn(0, 100)
        val level = when {
            score >= 60 -> RiskAssessment.LEVEL_HIGH
            score >= 30 -> RiskAssessment.LEVEL_MEDIUM
            else -> RiskAssessment.LEVEL_LOW
        }
        return RiskAssessment(score, level, reasons)
    }
}
