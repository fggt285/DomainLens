package com.domainlens.app.util

/**
 * 系统分享入口的中转站：MainActivity 在 onCreate/onNewIntent 里把 ACTION_SEND 的文本放进来，
 * ViewModel 初始化时取走，避免把 Intent 逻辑耦合进 ViewModel。
 */
object ShareInbox {

    @Volatile
    private var pending: String? = null

    fun offer(text: String?) {
        val trimmed = text?.trim()
        if (!trimmed.isNullOrEmpty()) pending = trimmed
    }

    fun consume(): String? {
        val current = pending
        pending = null
        return current
    }
}