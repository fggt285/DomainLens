package com.domainlens.app.data.intel

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json

/**
 * 厂商内置端点模板：可一键填入设置页，避免用户手抄路径时把协议头写错。
 * target 标明这个模板是查域名、查 IP，还是两者都查。
 */
@Serializable
data class IntelTemplatePreset(
    val id: String = "",
    val label: String = "",
    val endpoint: String = "",
    /** domain / ip / both */
    val target: String = IntelTarget.BOTH,
    /** 可选：预设鉴权位置（header/query/bearer），空表示沿用当前配置 */
    val auth: String? = null,
    val headerName: String? = null,
    val queryParamName: String? = null,
    val note: String? = null
)

@Serializable
data class IntelVendor(
    val id: String,
    val name: String,
    val site: String? = null,
    val docs: String? = null,
    val note: String? = null,
    /** 兼容旧字段：等价于 templates 里 target=domain 的第一条 */
    val defaultEndpoint: String? = null,
    /** 内置端点模板（可多条，分别查域名 / IP） */
    val templates: List<IntelTemplatePreset> = emptyList()
) {
    /** 域名模板：优先 templates 中 target=domain 的第一条，其次 defaultEndpoint */
    val domainTemplate: String?
        get() = templates.firstOrNull {
            IntelTarget.normalize(it.target) == IntelTarget.DOMAIN && it.endpoint.isNotBlank()
        }?.endpoint ?: defaultEndpoint

    /** IP 模板：只取 templates 中明确 target=ip 的条目，不把域名模板冒充 IP 模板 */
    val ipTemplate: String?
        get() = templates.firstOrNull {
            IntelTarget.normalize(it.target) == IntelTarget.IP && it.endpoint.isNotBlank()
        }?.endpoint

    /** 是否至少有一个可用模板 */
    fun hasTemplate(): Boolean = !domainTemplate.isNullOrBlank() || !ipTemplate.isNullOrBlank()
}

@Serializable
data class IntelVendorFile(
    val version: Int = 1,
    val updatedAt: String? = null,
    val vendors: List<IntelVendor> = emptyList()
)

/**
 * 单个厂商的本机配置（配置驱动，不按厂商写死分支）：
 * - endpoint：域名查询模板；ipEndpoint：IP 查询模板。两者互相独立，因为不少厂商的域名与 IP 接口路径不同；
 * - auth：header（自定义字段名）/ query（自定义参数名）/ bearer（标准 Bearer Token）；
 * - headerName / queryParamName：由用户填写，例如 X-Ns-Nti-Key、X-API-Key、apikey、key；
 * - scope：该厂商整体是否允许查域名 / 查 IP。
 * 模板支持 {domain}/{ip}/{target}/{key} 占位符。
 */
@Serializable
data class IntelConfig(
    val endpoint: String = "",
    val ipEndpoint: String = "",
    val key: String = "",
    val auth: String = AUTH_HEADER,
    val headerName: String = "",
    val queryParamName: String = "",
    /** 能力范围：domain（只能查域名）/ ip（只能查 IP）/ both（两者都查） */
    val scope: String = IntelScope.BOTH
) {
    /** 按目标类型取模板：IP 模板留空时不再悄悄复用域名模板，避免把域名接口当成 IP 接口 */
    fun templateFor(target: String): String = when (IntelTarget.normalize(target)) {
        IntelTarget.IP -> ipEndpoint
        IntelTarget.DOMAIN -> endpoint
        else -> endpoint.ifBlank { ipEndpoint }
    }

    /** 该目标类型是否配置了模板 */
    fun hasTemplateFor(target: String): Boolean = templateFor(target).isNotBlank()

    companion object {
        const val AUTH_HEADER = "header"
        const val AUTH_QUERY = "query"
        const val AUTH_BEARER = "bearer"

        fun normalizeAuth(raw: String): String = when (raw.lowercase()) {
            AUTH_QUERY -> AUTH_QUERY
            AUTH_BEARER -> AUTH_BEARER
            else -> AUTH_HEADER
        }
    }
}

/**
 * 厂商能力范围判断（纯逻辑，便于单测）。
 * 域名扫描只保留 domain/both，IP 扫描只保留 ip/both。
 */
object IntelScope {
    const val DOMAIN = "domain"
    const val IP = "ip"
    const val BOTH = "both"

    fun normalize(raw: String?): String = when (raw?.lowercase()) {
        DOMAIN -> DOMAIN
        IP -> IP
        else -> BOTH
    }

    fun allowsDomain(scope: String?): Boolean = normalize(scope) != IP

    fun allowsIp(scope: String?): Boolean = normalize(scope) != DOMAIN
}

class IntelVendorCatalog(context: Context, private val json: Json) {
    private val appContext = context.applicationContext
    private val mutex = Mutex()

    @Volatile
    private var cached: List<IntelVendor>? = null

    suspend fun vendors(): List<IntelVendor> {
        cached?.let { return it }
        return mutex.withLock {
            cached ?: withContext(Dispatchers.IO) { read() }.also { cached = it }
        }
    }

    private fun read(): List<IntelVendor> = runCatching {
        val text = appContext.assets.open(ASSET).bufferedReader().use { it.readText() }
        json.decodeFromString<IntelVendorFile>(text).vendors
    }.getOrElse { emptyList() }

    private companion object {
        const val ASSET = "intel_vendors.json"
    }
}