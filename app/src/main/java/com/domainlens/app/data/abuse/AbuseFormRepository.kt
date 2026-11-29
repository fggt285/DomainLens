package com.domainlens.app.data.abuse

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File

/**
 * 投诉表单映射表仓库：内置 assets/abuse_forms.json 为底，设置页可从远端 URL 覆盖。
 * 覆盖文件保存在 filesDir，便于不发版修正失效链接。
 */
class AbuseFormRepository(
    context: Context,
    private val json: Json,
    private val client: OkHttpClient
) {
    private val appContext = context.applicationContext

    @Volatile
    private var cached: AbuseFormMap? = null

    suspend fun load(forceReload: Boolean = false): AbuseFormMap {
        if (!forceReload) cached?.let { return it }
        return withContext(Dispatchers.IO) {
            val builtIn = readAsset()
            val overrideFile = overrideFile()
            val merged = if (overrideFile.exists()) {
                val override = runCatching {
                    json.decodeFromString<AbuseFormFile>(overrideFile.readText())
                }.getOrNull()
                merge(builtIn, override, overrideFile)
            } else {
                builtIn
            }
            cached = merged
            merged
        }
    }

    /**
     * 手动补录一条注册商投诉表单：写入 override 文件后立即重载，下一次查询即可命中。
     *
     * - 厂商名必填；表单网址必须是 http/https；
     * - 同一厂商（不区分大小写）已存在时用新网址覆盖，不产生重复规则；
     * - 只改动 override 文件，内置 assets 不变，「恢复内置」仍可一键回到兜底状态；
     * - 若已经有从 URL 导入的内容，会在其基础上追加，不覆盖其余规则。
     */
    suspend fun addRule(
        provider: String,
        formUrl: String,
        ianaId: String? = null,
        nameKeywords: List<String> = emptyList()
    ): Result<AbuseFormMap> = withContext(Dispatchers.IO) {
        runCatching {
            AbuseRuleEditor.problem(provider, formUrl, ianaId.orEmpty())?.let { error(it) }
            val rule = AbuseFormRule(
                provider = provider.trim(),
                formUrl = formUrl.trim(),
                ianaId = ianaId?.trim()?.takeIf { it.isNotEmpty() },
                nameKeywords = nameKeywords.map { it.trim() }.filter { it.isNotEmpty() }
            )
            val next = AbuseRuleEditor.upsert(
                existing = readOverrideFile(),
                rule = rule,
                today = java.time.LocalDate.now().toString()
            )
            overrideFile().writeText(json.encodeToString(next))
            load(forceReload = true)
        }
    }

    /** 读取现有 override 文件；不存在或损坏时返回空壳，保证手动新增不会因为坏文件失败 */
    private fun readOverrideFile(): AbuseFormFile {
        val file = overrideFile()
        if (!file.exists()) return AbuseFormFile()
        return runCatching { json.decodeFromString<AbuseFormFile>(file.readText()) }
            .getOrElse { AbuseFormFile() }
    }

    suspend fun updateFrom(url: String): Result<AbuseFormMap> = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder().url(url).get().build()
            val body = client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) error("HTTP ${response.code}")
                response.body?.string()?.takeIf { it.isNotBlank() } ?: error("响应体为空")
            }
            val file = json.decodeFromString<AbuseFormFile>(body)
            require(file.rules.isNotEmpty() || file.fallback != null) {
                "映射表既没有 rules 也没有 fallback"
            }
            file.rules.forEach { rule ->
                require(rule.formUrl.startsWith("http")) { "非法的表单链接：${rule.formUrl}" }
            }
            overrideFile().writeText(body)
            load(forceReload = true)
        }
    }

    suspend fun resetOverride(): AbuseFormMap {
        withContext(Dispatchers.IO) {
            overrideFile().takeIf { it.exists() }?.delete()
        }
        return load(forceReload = true)
    }

    fun hasOverride(): Boolean = overrideFile().exists()

    private fun merge(
        base: AbuseFormMap,
        override: AbuseFormFile?,
        overrideFile: File
    ): AbuseFormMap {
        if (override == null || (override.rules.isEmpty() && override.fallback == null)) return base
        // 自定义优先：同 provider 的规则覆盖内置规则
        val overrideProviders = override.rules.map { it.provider.lowercase() }.toSet()
        val mergedRules = override.rules + base.rules.filter { it.provider.lowercase() !in overrideProviders }
        return AbuseFormMap(
            version = "自定义 v${override.version}",
            rules = mergedRules,
            fallback = override.fallback ?: base.fallback,
            source = overrideFile.name
        )
    }

    private fun readAsset(): AbuseFormMap {
        val text = appContext.assets.open(ASSET_FILE).bufferedReader().use { it.readText() }
        val file = json.decodeFromString<AbuseFormFile>(text)
        return AbuseFormMap(
            version = "内置 v${file.version}",
            rules = file.rules,
            fallback = file.fallback,
            source = "assets/$ASSET_FILE"
        )
    }

    private fun overrideFile(): File = File(appContext.filesDir, OVERRIDE_FILE)

    companion object {
        private const val ASSET_FILE = "abuse_forms.json"
        private const val OVERRIDE_FILE = "abuse_forms_override.json"
    }
}