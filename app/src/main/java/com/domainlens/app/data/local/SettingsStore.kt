package com.domainlens.app.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import com.domainlens.app.data.intel.IntelConfig
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "domainlens_settings")

/**
 * 运行期可调参数。API key（ipinfo token）只存在本机 DataStore，不写进代码或 assets。
 */
data class AppSettings(
    val concurrency: Int = DEFAULT_CONCURRENCY,
    val ipinfoToken: String = "",
    val rdapEndpoint: String = DEFAULT_RDAP_ENDPOINT,
    val asnEnabled: Boolean = true,
    /** 数据源 provider id，默认 auto（rdap.org 引导） */
    val dataSourceId: String = DEFAULT_DATA_SOURCE,
    /** 安全扫描：需用户自备的厂商密钥，空串表示未配置 */
    val virustotalKey: String = "",
    /** 查询完成后自动跑免密钥安全扫描 */
    val autoScan: Boolean = true,
    /** 需密钥情报厂商的本机配置：vendorId → 端点/密钥/鉴权位置 */
    val intel: Map<String, IntelConfig> = emptyMap(),
    /** AI 解读：OpenAI 兼容端点 + 模型名 + 密钥，全部由用户填写 */
    val aiEndpoint: String = DEFAULT_AI_ENDPOINT,
    val aiModel: String = DEFAULT_AI_MODEL,
    val aiKey: String = "",
    /** 扫描时是否默认勾选 AI 解读 */
    val aiEnabled: Boolean = false,
    /** 界面语言："" 表示尚未选择（首次启动必须选一次），zh / en */
    val language: String = "",
    /** 安卓动态取色（Material You，Android 12+） */
    val dynamicColor: Boolean = false,
    /** 已同意的条款版本：0 表示尚未同意；低于 ConsentGate.CURRENT_VERSION 时首启会再次要求确认 */
    val consentVersion: Int = 0
) {
    companion object {
        const val DEFAULT_CONCURRENCY = 5
        const val MAX_CONCURRENCY = 10
        const val DEFAULT_RDAP_ENDPOINT = "https://rdap.org/domain"
        const val DEFAULT_DATA_SOURCE = "auto"
        /** 默认给一个可用的 OpenAI 兼容端点，用户可改成任意兼容服务 */
        const val DEFAULT_AI_ENDPOINT = "https://api.deepseek.com/v1/chat/completions"
        const val DEFAULT_AI_MODEL = "deepseek-chat"
    }
}

class SettingsStore(private val context: Context) {

    private val configJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    val settings: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        AppSettings(
            concurrency = (prefs[CONCURRENCY] ?: AppSettings.DEFAULT_CONCURRENCY)
                .coerceIn(1, AppSettings.MAX_CONCURRENCY),
            ipinfoToken = prefs[IPINFO_TOKEN].orEmpty(),
            rdapEndpoint = prefs[RDAP_ENDPOINT]?.takeIf { it.isNotBlank() }
                ?: AppSettings.DEFAULT_RDAP_ENDPOINT,
            asnEnabled = prefs[ASN_ENABLED] ?: true,
            dataSourceId = prefs[DATA_SOURCE_ID] ?: AppSettings.DEFAULT_DATA_SOURCE,
            virustotalKey = prefs[VIRUSTOTAL_KEY].orEmpty(),
            autoScan = prefs[AUTO_SCAN] ?: true,
            intel = prefs[INTEL_CONFIG]?.let { raw ->
                runCatching { configJson.decodeFromString<Map<String, IntelConfig>>(raw) }.getOrNull()
            }.orEmpty(),
            aiEndpoint = prefs[AI_ENDPOINT]?.takeIf { it.isNotBlank() } ?: AppSettings.DEFAULT_AI_ENDPOINT,
            aiModel = prefs[AI_MODEL]?.takeIf { it.isNotBlank() } ?: AppSettings.DEFAULT_AI_MODEL,
            aiKey = prefs[AI_KEY].orEmpty(),
            aiEnabled = prefs[AI_ENABLED] ?: false,
            language = prefs[LANGUAGE].orEmpty(),
            dynamicColor = prefs[DYNAMIC_COLOR] ?: false,
            consentVersion = prefs[CONSENT_VERSION] ?: 0
        )
    }

    suspend fun current(): AppSettings = settings.first()

    suspend fun setConcurrency(value: Int) {
        context.settingsDataStore.edit {
            it[CONCURRENCY] = value.coerceIn(1, AppSettings.MAX_CONCURRENCY)
        }
    }

    suspend fun setIpinfoToken(value: String) {
        context.settingsDataStore.edit { it[IPINFO_TOKEN] = value.trim() }
    }

    suspend fun setRdapEndpoint(value: String) {
        context.settingsDataStore.edit {
            it[RDAP_ENDPOINT] = value.trim().ifBlank { AppSettings.DEFAULT_RDAP_ENDPOINT }
        }
    }

    suspend fun setVirusTotalKey(value: String) {
        context.settingsDataStore.edit { it[VIRUSTOTAL_KEY] = value.trim() }
    }

    suspend fun setIntel(vendorId: String, config: IntelConfig) {
        val merged = current().intel.toMutableMap().apply { put(vendorId, config) }
        context.settingsDataStore.edit {
            it[INTEL_CONFIG] = configJson.encodeToString(merged)
        }
    }

    suspend fun setAutoScan(value: Boolean) {
        context.settingsDataStore.edit { it[AUTO_SCAN] = value }
    }

    suspend fun setDataSourceId(value: String) {
        context.settingsDataStore.edit {
            it[DATA_SOURCE_ID] = value.ifBlank { AppSettings.DEFAULT_DATA_SOURCE }
        }
    }

    suspend fun setAiConfig(endpoint: String, model: String, key: String) {
        context.settingsDataStore.edit {
            it[AI_ENDPOINT] = endpoint.trim().ifBlank { AppSettings.DEFAULT_AI_ENDPOINT }
            it[AI_MODEL] = model.trim().ifBlank { AppSettings.DEFAULT_AI_MODEL }
            it[AI_KEY] = key.trim()
        }
    }

    suspend fun setLanguage(value: String) {
        context.settingsDataStore.edit { it[LANGUAGE] = value.trim() }
    }

    suspend fun setDynamicColor(value: Boolean) {
        context.settingsDataStore.edit { it[DYNAMIC_COLOR] = value }
    }

    suspend fun setConsentVersion(value: Int) {
        context.settingsDataStore.edit { it[CONSENT_VERSION] = value }
    }

    suspend fun setAiEnabled(value: Boolean) {
        context.settingsDataStore.edit { it[AI_ENABLED] = value }
    }

    suspend fun setAsnEnabled(value: Boolean) {
        context.settingsDataStore.edit { it[ASN_ENABLED] = value }
    }

    private companion object {
        val CONCURRENCY = intPreferencesKey("concurrency")
        val IPINFO_TOKEN = stringPreferencesKey("ipinfo_token")
        val RDAP_ENDPOINT = stringPreferencesKey("rdap_endpoint")
        val ASN_ENABLED = booleanPreferencesKey("asn_enabled")
        val DATA_SOURCE_ID = stringPreferencesKey("data_source_id")
        val VIRUSTOTAL_KEY = stringPreferencesKey("virustotal_key")
        val AUTO_SCAN = booleanPreferencesKey("auto_scan")
        val INTEL_CONFIG = stringPreferencesKey("intel_config")
        val AI_ENDPOINT = stringPreferencesKey("ai_endpoint")
        val AI_MODEL = stringPreferencesKey("ai_model")
        val AI_KEY = stringPreferencesKey("ai_key")
        val AI_ENABLED = booleanPreferencesKey("ai_enabled")
        val LANGUAGE = stringPreferencesKey("language")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val CONSENT_VERSION = intPreferencesKey("consent_version")
    }
}