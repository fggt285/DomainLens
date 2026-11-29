package com.domainlens.app.data.scan

/**
 * 公开黑名单列表的解析与匹配（纯逻辑，便于单测）。
 *
 * 这些订阅源动辄十几万条域名，直接用 Set<String> 常驻会占十几 MB 内存；
 * 这里改为对域名做 64 位 FNV-1a 哈希，排序后存 LongArray，百万级也只占几 MB，
 * 匹配时按后缀逐级哈希 + 二分查找即可。
 */
object BlocklistParser {

    private val DOMAIN_REGEX =
        Regex("^(?=.{4,253}$)(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.)+[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?$")

    /**
     * 支持三种真实格式：
     * - 纯域名列表；
     * - 带表头的 CSV，域名在第一列（Botvrij）；
     * - hosts 风格 `0.0.0.0 domain` 或纯域名加 `#` 注释（Phishing Army）。
     */
    fun parse(text: String, maxEntries: Int = 250_000): LongArray {
        val hashes = ArrayList<Long>(minOf(maxEntries, 8192))
        for (raw in text.lineSequence()) {
            if (hashes.size >= maxEntries) break
            var line = raw.trim()
            if (line.isEmpty() || line.startsWith("#") || line.startsWith("//")) continue
            if (line.startsWith("0.0.0.0 ") || line.startsWith("127.0.0.1 ")) {
                line = line.substringAfterLast(' ').trim()
            }
            line = line.substringBefore(',').trim().trimEnd('.').lowercase()
            if (!DOMAIN_REGEX.matches(line)) continue
            hashes.add(hash(line))
        }
        val array = LongArray(hashes.size)
        hashes.forEachIndexed { index, value -> array[index] = value }
        array.sort()
        return dedupe(array)
    }

    /** 生成待匹配的后缀序列：www.a.example.com → www.a.example.com、a.example.com、example.com */
    fun candidates(domain: String): List<String> {
        val normalized = domain.trim().trimEnd('.').lowercase()
        if (normalized.isEmpty()) return emptyList()
        val labels = normalized.split('.')
        if (labels.size < 2) return listOf(normalized)
        val result = ArrayList<String>(labels.size - 1)
        for (start in 0..labels.size - 2) {
            result.add(labels.subList(start, labels.size).joinToString("."))
        }
        return result
    }

    fun match(sortedHashes: LongArray, domain: String): Boolean {
        if (sortedHashes.isEmpty()) return false
        for (candidate in candidates(domain)) {
            if (contains(sortedHashes, hash(candidate))) return true
        }
        return false
    }

    fun contains(sortedHashes: LongArray, target: Long): Boolean {
        var low = 0
        var high = sortedHashes.size - 1
        while (low <= high) {
            val mid = (low + high) ushr 1
            val value = sortedHashes[mid]
            when {
                value < target -> low = mid + 1
                value > target -> high = mid - 1
                else -> return true
            }
        }
        return false
    }

    /** FNV-1a 64 位，实现简单且分布稳定，无需额外依赖 */
    fun hash(value: String): Long {
        var hash = -0x340d631b7bdddcdbL // 0xcbf29ce484222325
        for (byte in value.toByteArray(Charsets.UTF_8)) {
            hash = hash xor (byte.toLong() and 0xffL)
            hash *= 0x100000001b3L
        }
        return hash
    }

    private fun dedupe(sorted: LongArray): LongArray {
        if (sorted.size < 2) return sorted
        var write = 1
        for (read in 1 until sorted.size) {
            if (sorted[read] != sorted[write - 1]) {
                sorted[write] = sorted[read]
                write++
            }
        }
        return sorted.copyOf(write)
    }
}