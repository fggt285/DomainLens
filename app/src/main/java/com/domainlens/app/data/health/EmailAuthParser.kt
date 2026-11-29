package com.domainlens.app.data.health

/**
 * SPF / DMARC 记录解析（纯逻辑，便于单测）。
 * 只做客观提取：是否存在记录、SPF 的 all 策略、DMARC 的 p 策略；不判断配置是否“正确”。
 */
data class EmailAuth(
    val spfRecord: String? = null,
    val spfPolicy: String? = null,
    val dmarcRecord: String? = null,
    val dmarcPolicy: String? = null
)

object EmailAuthParser {

    fun parse(domainTxt: List<String>, dmarcTxt: List<String>): EmailAuth {
        val spf = domainTxt.firstOrNull { it.trim().startsWith("v=spf1", ignoreCase = true) }?.trim()
        val dmarc = dmarcTxt.firstOrNull { it.trim().startsWith("v=DMARC1", ignoreCase = true) }?.trim()
        return EmailAuth(
            spfRecord = spf,
            spfPolicy = spfPolicy(spf),
            dmarcRecord = dmarc,
            dmarcPolicy = dmarcPolicy(dmarc)
        )
    }

    /** 取最后一条以 all 结尾的机制，例如 -all / ~all / ?all / +all */
    fun spfPolicy(record: String?): String? = record
        ?.split(Regex("\\s+"))
        ?.lastOrNull { token -> token.length <= 5 && token.endsWith("all", ignoreCase = true) }
        ?.lowercase()

    /** 取 p= 标签，返回 NONE / QUARANTINE / REJECT（大写便于展示） */
    fun dmarcPolicy(record: String?): String? = record
        ?.split(';')
        ?.map { it.trim() }
        ?.firstOrNull { it.startsWith("p=", ignoreCase = true) }
        ?.substringAfter('=')
        ?.trim()
        ?.uppercase()
        ?.takeIf { it.isNotEmpty() }
}