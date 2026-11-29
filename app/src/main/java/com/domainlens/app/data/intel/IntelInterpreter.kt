package com.domainlens.app.data.intel

import com.domainlens.app.model.ScanStatus
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

data class IntelInterpretation(
    val status: ScanStatus,
    val summary: String,
    val detail: String? = null,
    /** 命中的关键字（厂商原文），便于用户判断结论是怎么来的 */
    val hits: List<String> = emptyList()
)

/**
 * 关键字启发式判定（纯逻辑，便于单测）。
 *
 * 背景：厂商的风险字段各不相同，很多厂商把结论放在标签里而不是 verdict/score 里。
 * 例如微步对某个域名返回 severity=info、judgments=[]，但在 tags_classes[].tags 里写着
 * "FakeSoftwareDownloader" —— 只认 verdict 字段就会误判成“无结论”。
 *
 * 规则：
 * 1. 只在“标签/分类/判定”这类字段上匹配，避免把网址、域名、说明文字里的词当成标签；
 * 2. 对未被否定的字符串值做子串匹配（FakeSoftwareDownloader 里的 fake 也要算），
 *    但含 not/no/非/无 等否定语义的值跳过；
 * 3. 命中的关键字原样回传，界面显示“命中关键字「Fake」”，不做二次编造。
 */
object IntelHeuristics {

    /** 命中即判恶意的高置信关键字 */
    val MALICIOUS_TOKENS = listOf(
        "fake", "phishing", "phish", "malware", "trojan", "ransomware", "spyware",
        "adware", "botnet", "backdoor", "exploit", "scam", "cryptominer",
        "miner", "stealer", "keylogger", "worm", "virus", "hijack", "defaced",
        "c2", "malicious",
        "钓鱼", "木马", "病毒", "恶意", "仿冒", "欺诈", "勒索"
    )

    /** 只判可疑，不直接判恶意 */
    val SUSPICIOUS_TOKENS = listOf(
        "suspicious", "sinkhole", "dga", "spam", "bruteforce", "scanner",
        "可疑", "垃圾邮件"
    )

    /** 这些字段的值参与匹配：标签、分类、判定、家族名、规则名 */
    private val FIELD_HINTS = listOf(
        "tag", "class", "judg", "verdict", "categor", "family", "families",
        "threat", "malware", "signature", "rule", "label", "behavior",
        "risk", "severity", "type"
    )

    /** 明显是地址/域名的字段，即使值里带关键字也不参与匹配 */
    private val ADDRESS_FIELDS = listOf("url", "domain", "host", "ip", "href", "link")

    private val NEGATIONS = listOf("not ", "no ", "non-", "none", "false", "无", "非", "未发现", "没有")

    fun isLabelField(key: String): Boolean {
        val name = key.lowercase()
        if (ADDRESS_FIELDS.any { name == it || name.endsWith("_$it") || name.endsWith("$it") }) return false
        return FIELD_HINTS.any { name.contains(it) }
    }

    fun isNegated(text: String): Boolean {
        val lower = text.lowercase()
        return NEGATIONS.any { lower.contains(it) }
    }

    /** 返回命中的恶意关键字（原样片段） */
    fun maliciousHits(text: String): List<String> {
        if (text.isBlank() || isNegated(text)) return emptyList()
        val lower = text.lowercase()
        return MALICIOUS_TOKENS.filter { lower.contains(it) }
    }

    fun suspiciousHits(text: String): List<String> {
        if (text.isBlank() || isNegated(text)) return emptyList()
        val lower = text.lowercase()
        return SUSPICIOUS_TOKENS.filter { lower.contains(it) }
    }

    /** 关键字在原文中的可读形式：FakeSoftwareDownloader 命中 fake，展示「Fake」 */
    fun displayToken(token: String, text: String): String {
        val index = text.lowercase().indexOf(token)
        if (index < 0) return token
        val raw = text.substring(index, index + token.length)
        return raw.replaceFirstChar { it.uppercase() }
    }
}

/**
 * 威胁情报响应的通用解释器。
 *
 * 五家厂商的返回结构各不相同且无法逐一核验，因此不做字段级断言，只从 JSON 中提取
 * 常见的风险信号（score / severity / verdict / tags 等），命中规则才给出结论；
 * 什么都识别不到时返回 UNKNOWN 并保留原始片段，绝不默认“安全”。
 */
object IntelInterpreter {

    fun interpret(body: String, json: Json): IntelInterpretation {
        val root = runCatching { json.parseToJsonElement(body) }.getOrNull()
        if (root == null) {
            return IntelInterpretation(
                ScanStatus.UNKNOWN,
                "未返回可解析的 JSON",
                body.take(160)
            )
        }

        val signals = mutableListOf<String>()
        val keywordHits = mutableListOf<String>()
        var malicious = false
        var suspicious = false
        var clean = false

        fun recordHits(text: String, key: String) {
            val hits = IntelHeuristics.maliciousHits(text)
            if (hits.isNotEmpty()) {
                malicious = true
                hits.forEach { token ->
                    val shown = IntelHeuristics.displayToken(token, text)
                    keywordHits += "$shown（$key）"
                }
                signals += "$key=$text"
                return
            }
            val softHits = IntelHeuristics.suspiciousHits(text)
            if (softHits.isNotEmpty()) {
                suspicious = true
                signals += "$key=$text"
            }
        }

        fun walk(element: JsonElement, depth: Int, parentKey: String) {
            if (depth > 12) return
            when (element) {
                is JsonObject -> element.forEach { (key, value) ->
                    val name = key.lowercase()
                    when (value) {
                        is JsonPrimitive -> {
                            val text = value.content.trim()
                            if (value.isString && text.length <= 120 && IntelHeuristics.isLabelField(name)) {
                                recordHits(text, key)
                            }
                            val number = text.toDoubleOrNull()
                            when {
                                name.contains("malicious") && (text == "true" || number == 1.0) -> {
                                    malicious = true; signals += "$key=$text"
                                }
                                name.contains("severity") -> {
                                    when {
                                        number != null && number >= 3 -> {
                                            malicious = true; signals += "$key=$text"
                                        }
                                        number != null && number >= 2 -> {
                                            suspicious = true; signals += "$key=$text"
                                        }
                                        number != null -> clean = true
                                        else -> when (text.lowercase()) {
                                            "critical", "high", "severe", "严重", "高危" -> {
                                                malicious = true; signals += "$key=$text"
                                            }
                                            "medium", "moderate", "中危" -> {
                                                suspicious = true; signals += "$key=$text"
                                            }
                                            else -> signals += "$key=$text"
                                        }
                                    }
                                }
                                name.contains("score") && number != null -> {
                                    if (number >= 70) malicious = true
                                    else if (number >= 40) suspicious = true
                                    else clean = true
                                    signals += "$key=$text"
                                }
                                name.contains("verdict") || name.contains("judgement") ||
                                    name.contains("judgment") || name.contains("risk_level") -> {
                                    val lower = text.lowercase()
                                    if (lower.contains("malicious") || lower.contains("phishing") ||
                                        lower.contains("malware") || lower.contains("高危")
                                    ) {
                                        malicious = true
                                    } else if (lower.contains("suspicious") || lower.contains("可疑")) {
                                        suspicious = true
                                    } else if (lower.contains("clean") || lower.contains("benign") ||
                                        lower.contains("safe") || lower.contains("正常")
                                    ) {
                                        clean = true
                                    }
                                    signals += "$key=$text"
                                }
                            }
                        }

                        else -> walk(value, depth + 1, key)
                    }
                }

                is JsonArray -> element.forEach { walk(it, depth + 1, parentKey) }

                // 数组里的字符串元素（如 tags: ["FakeSoftwareDownloader"]）也要参与关键字判定
                is JsonPrimitive -> {
                    val text = element.content.trim()
                    if (element.isString && text.length <= 120 &&
                        parentKey.isNotBlank() && IntelHeuristics.isLabelField(parentKey)
                    ) {
                        recordHits(text, parentKey)
                    }
                }

                else -> Unit
            }
        }

        walk(root, 0, "")

        val status = when {
            malicious -> ScanStatus.MALICIOUS
            suspicious -> ScanStatus.SUSPICIOUS
            clean -> ScanStatus.CLEAN
            else -> ScanStatus.UNKNOWN
        }
        val summary = when (status) {
            ScanStatus.MALICIOUS -> if (keywordHits.isNotEmpty()) {
                "命中恶意关键字「${keywordHits.first().substringBefore("（")}」"
            } else {
                "厂商返回命中恶意/高危信号"
            }
            ScanStatus.SUSPICIOUS -> "厂商返回可疑信号"
            ScanStatus.CLEAN -> "厂商返回低风险或无风险信号"
            else -> "厂商已返回响应，但未识别到可判定的风险字段"
        }
        val detail = when {
            keywordHits.isNotEmpty() -> "命中关键字：" + keywordHits.distinct().take(4).joinToString("，")
            signals.isNotEmpty() -> "识别字段：" + signals.distinct().take(6).joinToString("，")
            else -> "原始片段：" + body.take(160)
        }
        return IntelInterpretation(
            status = status,
            summary = summary,
            detail = detail,
            hits = keywordHits.distinct()
        )
    }
}