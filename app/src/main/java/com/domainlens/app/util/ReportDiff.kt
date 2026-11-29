package com.domainlens.app.util

import com.domainlens.app.model.DomainReport

/**
 * 与上一次本地快照的差异对比（纯逻辑，便于单测）。
 * 只比较对用户有意义的字段：注册商、IANA ID、注册/到期时间、滥用邮箱、状态与 NS 增删。
 */
object ReportDiff {

    fun compare(previous: DomainReport, current: DomainReport): List<String> {
        val changes = mutableListOf<String>()

        fun addField(label: String, before: String?, after: String?) {
            if (before.orEmpty() != after.orEmpty()) {
                changes += "$label：${before?.takeIf { it.isNotBlank() } ?: "—"} → ${after?.takeIf { it.isNotBlank() } ?: "—"}"
            }
        }

        addField("注册商", previous.registrar?.name, current.registrar?.name)
        addField("IANA ID", previous.registrar?.ianaId, current.registrar?.ianaId)
        addField("注册时间", previous.events.registered, current.events.registered)
        addField("到期时间", previous.events.expires, current.events.expires)
        addField("滥用邮箱", previous.abuse?.email, current.abuse?.email)

        val addedStatuses = current.statuses.toSet() - previous.statuses.toSet()
        val removedStatuses = previous.statuses.toSet() - current.statuses.toSet()
        if (addedStatuses.isNotEmpty()) {
            changes += "新增状态：" + addedStatuses.joinToString("、") { DomainStatus.zhOrRaw(it) }
        }
        if (removedStatuses.isNotEmpty()) {
            changes += "移除状态：" + removedStatuses.joinToString("、") { DomainStatus.zhOrRaw(it) }
        }

        val addedNameServers = current.nameServers.toSet() - previous.nameServers.toSet()
        val removedNameServers = previous.nameServers.toSet() - current.nameServers.toSet()
        if (addedNameServers.isNotEmpty()) {
            changes += "新增 NS：" + addedNameServers.joinToString("、")
        }
        if (removedNameServers.isNotEmpty()) {
            changes += "移除 NS：" + removedNameServers.joinToString("、")
        }

        return changes.take(MAX_CHANGES)
    }

    private const val MAX_CHANGES = 10
}