package com.domainlens.app.data.hosting

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File

/**
 * 映射表加载：内置 assets 为底，设置页可从远端 URL 覆盖。
 * 覆盖文件放在 filesDir，不打包进 APK，因此更新映射表无需重新发版，也不涉及任何硬编码的服务商判断。
 */
class HostingRepository(
    context: Context,
    private val json: Json,
    private val client: OkHttpClient
) {
    private val appContext = context.applicationContext

    @Volatile
    private var cached: HostingMap? = null

    suspend fun load(forceReload: Boolean = false): HostingMap {
        if (!forceReload) cached?.let { return it }
        return withContext(Dispatchers.IO) {
            val builtIn = readAsset()
            val overrideFile = overrideFile()
            val merged = if (overrideFile.exists()) {
                val override = runCatching {
                    json.decodeFromString<HostingMapFile>(overrideFile.readText())
                }.getOrNull()
                merge(builtIn, override, overrideFile)
            } else {
                builtIn
            }
            cached = merged
            merged
        }
    }

    /** 从远端 URL 拉取映射表并落盘，成功后立即生效 */
    suspend fun updateFrom(url: String): Result<HostingMap> = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder().url(url).get().build()
            val body = client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) error("HTTP ${response.code}")
                response.body?.string()?.takeIf { it.isNotBlank() } ?: error("响应体为空")
            }
            val file = json.decodeFromString<HostingMapFile>(body)
            require(file.rules.isNotEmpty()) { "映射表缺少 rules 字段或内容为空" }
            overrideFile().writeText(body)
            load(forceReload = true)
        }
    }

    /** 删除自定义映射表，回到内置版本 */
    suspend fun resetOverride(): HostingMap {
        withContext(Dispatchers.IO) {
            overrideFile().takeIf { it.exists() }?.delete()
        }
        return load(forceReload = true)
    }

    fun overridePath(): String = overrideFile().absolutePath

    fun hasOverride(): Boolean = overrideFile().exists()

    private fun merge(base: HostingMap, override: HostingMapFile?, overrideFile: File): HostingMap {
        if (override == null || override.rules.isEmpty()) return base
        // 自定义规则优先；同一 value+match 的内置规则被覆盖，避免重复投票
        val overrideKeys = override.rules
            .map { it.value.lowercase() to it.match.lowercase() }
            .toSet()
        val mergedRules = override.rules + base.rules.filter {
            (it.value.lowercase() to it.match.lowercase()) !in overrideKeys
        }
        return HostingMap(
            version = "自定义 v${override.version} + 内置",
            rules = mergedRules,
            source = overrideFile.name
        )
    }

    private fun readAsset(): HostingMap {
        val text = appContext.assets.open(ASSET_FILE).bufferedReader().use { it.readText() }
        val file = json.decodeFromString<HostingMapFile>(text)
        return HostingMap(
            version = "内置 v${file.version}",
            rules = file.rules,
            source = "assets/$ASSET_FILE"
        )
    }

    private fun overrideFile(): File = File(appContext.filesDir, OVERRIDE_FILE)

    companion object {
        private const val ASSET_FILE = "hosting_map.json"
        private const val OVERRIDE_FILE = "hosting_map_override.json"
    }
}