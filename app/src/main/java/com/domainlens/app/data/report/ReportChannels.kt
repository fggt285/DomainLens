package com.domainlens.app.data.report

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json

/**
 * 报告底部的通道清单，分两组：
 * - group=report（默认）：滥用/儿童保护举报类入口，只把用户导到官方页面，不代提交；
 * - group=lookup：恶意网址查询渠道（信誉、挂马、钓鱼库等），界面上收进一个默认折叠的合集。
 * kind 只用于展示标签：abuse / csam / regional / lookup。
 */
@Serializable
data class ReportChannel(
    val id: String,
    val name: String,
    val url: String,
    /** abuse / csam / regional / lookup */
    val kind: String = "abuse",
    /** report：举报与保护通道；lookup：恶意网址查询渠道（折叠合集） */
    val group: String = "report",
    val scope: String? = null,
    val note: String? = null
) {
    companion object {
        const val GROUP_REPORT = "report"
        const val GROUP_LOOKUP = "lookup"
    }
}

@Serializable
data class ReportChannelFile(
    val version: Int = 1,
    val updatedAt: String? = null,
    val description: String? = null,
    val channels: List<ReportChannel> = emptyList()
)

class ReportChannelCatalog(context: Context, private val json: Json) {

    private val appContext = context.applicationContext

    @Volatile
    private var cached: ReportChannelFile? = null

    suspend fun load(): ReportChannelFile {
        cached?.let { return it }
        return withContext(Dispatchers.IO) {
            runCatching {
                val text = appContext.assets.open(ASSET).bufferedReader().use { it.readText() }
                json.decodeFromString<ReportChannelFile>(text)
            }.getOrElse {
                ReportChannelFile()
            }
        }.also { cached = it }
    }

    companion object {
        private const val ASSET = "report_channels.json"
    }
}