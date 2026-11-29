package com.domainlens.app.data.ip

/**
 * ASN 组织名中文化：把常见的云厂商 / 运营商英文名映射成中文，未命中的保留原文。
 * 只做展示层映射，不改变 ASN 号码本身。
 */
object AsnLabel {

    private val RULES = listOf(
        "ALIBABA" to "阿里云",
        "ALICLOUD" to "阿里云",
        "TENCENT" to "腾讯云",
        "HUAWEI" to "华为云",
        "HUAWEI CLOUDS" to "华为云",
        "BAIDU" to "百度云",
        "JD CLOUD" to "京东云",
        "UCLOUD" to "UCloud",
        "QINGCLOUD" to "青云",
        "KINGSOFT" to "金山云",
        "CHINANET" to "中国电信",
        "CHINA TELECOM" to "中国电信",
        "CHINA UNICOM" to "中国联通",
        "UNICOM" to "中国联通",
        "CHINA MOBILE" to "中国移动",
        "CMNET" to "中国移动",
        "AMAZON" to "亚马逊 AWS",
        "AWS" to "亚马逊 AWS",
        "MICROSOFT" to "微软 Azure",
        "AZURE" to "微软 Azure",
        "GOOGLE" to "谷歌云",
        "CLOUDFLARE" to "Cloudflare",
        "DIGITALOCEAN" to "DigitalOcean",
        "LINODE" to "Akamai / Linode",
        "AKAMAI" to "Akamai",
        "ORACLE" to "甲骨文云",
        "OVH" to "OVHcloud",
        "HETZNER" to "Hetzner",
        "VULTR" to "Vultr"
    )

    /** 中文名（原名）；命不中时返回原名 */
    fun label(organization: String?): String? {
        val org = organization?.trim().orEmpty()
        if (org.isEmpty()) return null
        val upper = org.uppercase()
        val hit = RULES.firstOrNull { (key, _) -> upper.contains(key) } ?: return org
        return if (hit.second == org) org else "${hit.second}（$org）"
    }

    /** 把「ASN 组织 国家」拼成一行可读文本 */
    fun describe(asn: String?, organization: String?, country: String?): String = listOfNotNull(
        label(organization),
        country?.takeIf { it.isNotBlank() }
    ).joinToString(" · ")
}
