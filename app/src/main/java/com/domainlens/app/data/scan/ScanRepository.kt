package com.domainlens.app.data.scan

import com.domainlens.app.data.ai.AiConfig
import com.domainlens.app.data.local.ScanCacheDao
import com.domainlens.app.data.local.ScanCacheEntity
import com.domainlens.app.data.local.SettingsStore
import com.domainlens.app.model.SecurityScan
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * 安全扫描仓库：负责读取用户密钥、调用 SecurityScanner、写扫描缓存。
 * 缓存 6 小时：既避免重复打免密钥源（DNSBL 有速率限制），也让用户能手动“重新扫描”拿最新结果。
 */
class ScanRepository(
    private val scanner: SecurityScanner,
    private val cacheDao: ScanCacheDao,
    private val settingsStore: SettingsStore,
    private val json: Json,
    private val clock: () -> Long = System::currentTimeMillis
) {

    suspend fun cached(domain: String): SecurityScan? {
        val entity = runCatching { cacheDao.find(domain) }.getOrNull() ?: return null
        if (clock() - entity.scannedAt > CACHE_TTL_MS) return null
        return runCatching { json.decodeFromString<SecurityScan>(entity.payload) }
            .getOrNull()
            ?.copy(fromCache = true)
    }

    /**
     * @param useAi 是否让 AI 解读本次扫描。AI 结论依赖模型与当时的上下文，
     *              因此带 AI 的扫描既不读缓存也不写缓存，避免把模型结论存成“厂商结论”。
     */
    suspend fun scan(
        domain: String,
        includeKeyed: Boolean,
        force: Boolean = false,
        useAi: Boolean = false
    ): SecurityScan {
        if (!force && !useAi) {
            cached(domain)?.let { return it }
        }

        val settings = settingsStore.current()
        val keys = ScanKeys(
            virusTotal = settings.virustotalKey,
            intel = settings.intel
        )
        val ai = if (useAi) {
            AiConfig(settings.aiEndpoint, settings.aiModel, settings.aiKey)
        } else {
            null
        }
        val scan = scanner.scan(domain, keys, includeKeyed, ai)

        if (!useAi) {
            runCatching {
                cacheDao.upsert(
                    ScanCacheEntity(
                        domain = domain,
                        payload = json.encodeToString(scan),
                        scannedAt = scan.scannedAt
                    )
                )
                cacheDao.deleteOlderThan(clock() - CACHE_TTL_MS * 2)
            }
        }
        return scan
    }

    /** 后台预热订阅源（应用启动后调用），避免第一次扫描等下载 */
    suspend fun warmUpFeeds() {
        scanner.warmUpFeeds()
    }

    /** IP 扫描复用同一张缓存表（主键为 IP 字符串） */
    suspend fun scanIp(ip: String, force: Boolean = false): SecurityScan {
        if (!force) cached(ip)?.let { return it }
        val settings = settingsStore.current()
        val keys = ScanKeys(virusTotal = settings.virustotalKey, intel = settings.intel)
        val scan = scanner.scanIp(ip, keys)
        runCatching {
            cacheDao.upsert(
                ScanCacheEntity(domain = ip, payload = json.encodeToString(scan), scannedAt = scan.scannedAt)
            )
        }
        return scan
    }

    suspend fun clearCache() {
        cacheDao.clear()
    }

    companion object {
        const val CACHE_TTL_MS = 6 * 60 * 60 * 1000L
    }
}