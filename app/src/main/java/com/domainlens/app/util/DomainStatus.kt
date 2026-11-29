package com.domainlens.app.util

/**
 * EPP 域名状态中文释义。
 *
 * 状态来自 RDAP 的 `status[]` 或 WHOIS 的 `Domain Status:` 字段，取值遵循 ICANN EPP 标准
 * （如 clientTransferProhibited），部分注册局还会返回自有状态（如 parked / reserved）。
 * 未收录的状态返回 null，界面如实显示“未收录释义”，不猜译。
 */
object DomainStatus {

    private val TRANSLATIONS = mapOf(
        // 正常与不可用
        "ok" to "正常",
        "active" to "正常（已激活）",
        "inactive" to "未激活（无 NS 记录，无法解析）",
        "linked" to "已关联",
        "associated" to "已关联",

        // 客户端（注册商侧）锁定
        "clientdeleteprohibited" to "客户端禁止删除",
        "clienthold" to "客户端暂停解析（网站/邮箱可能不可用）",
        "clientrenewprohibited" to "客户端禁止续费",
        "clienttransferprohibited" to "客户端禁止转移（防未授权转出）",
        "clientupdateprohibited" to "客户端禁止修改注册信息",

        // 注册局侧锁定
        "serverdeleteprohibited" to "注册局禁止删除",
        "serverhold" to "注册局暂停解析",
        "serverrenewprohibited" to "注册局禁止续费",
        "servertransferprohibited" to "注册局禁止转移",
        "serverupdateprohibited" to "注册局禁止修改注册信息",

        // 处理中
        "pendingcreate" to "新增处理中",
        "pendingdelete" to "删除处理中",
        "pendingrenew" to "续费处理中",
        "pendingrestore" to "恢复处理中",
        "pendingtransfer" to "转移处理中",
        "pendingupdate" to "修改处理中",

        // 宽限期
        "addperiod" to "新注册宽限期",
        "autorenewperiod" to "自动续费宽限期",
        "renewperiod" to "续费宽限期",
        "transferperiod" to "转移宽限期",
        "redemptionperiod" to "赎回宽限期（域名已过期，可付费赎回）",

        // 其他/注册局自有状态
        "reserved" to "保留",
        "blocked" to "被封锁",
        "suspended" to "已暂停",
        "parked" to "停放中",
        "unpublished" to "注册信息未公开",
        "locked" to "已锁定"
    )

    /** 归一化：去掉多余空格、连字符，统一小写，兼容 "clientTransferProhibited" / "client transfer prohibited" */
    private fun normalize(raw: String): String =
        raw.trim().lowercase().replace(" ", "").replace("-", "").replace("_", "")

    /** 返回中文释义；未收录返回 null */
    fun zh(raw: String): String? {
        if (raw.isBlank()) return null
        val token = raw.trim().substringBefore(' ')
        return TRANSLATIONS[normalize(token)] ?: TRANSLATIONS[normalize(raw)]
    }

    /** 批量翻译，未收录的保留原文并标注，便于导出与复制 */
    fun zhOrRaw(raw: String): String = zh(raw) ?: "$raw（未收录释义）"
}