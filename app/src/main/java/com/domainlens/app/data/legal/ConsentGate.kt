package com.domainlens.app.data.legal

/**
 * 首次启动的条款同意闸门（纯逻辑，可单测）。
 *
 * 规则：
 * 1. 还没同意过、或同意的是旧版本条款时，必须重新确认；
 * 2. 界面只有在用户滑到全文底部（或内容短到无需滚动）后才允许同意。
 */
object ConsentGate {

    /** 条款有实质变更时 +1，老用户会被要求重新确认一次 */
    const val CURRENT_VERSION: Int = 1

    fun needsConsent(acceptedVersion: Int): Boolean = acceptedVersion < CURRENT_VERSION

    /**
     * @param scrolledToEnd 是否已滑到内容底部
     * @param maxScroll 可滚动距离；0 表示内容不足一屏，无需滚动
     */
    fun canAccept(scrolledToEnd: Boolean, maxScroll: Int): Boolean =
        maxScroll <= 0 || scrolledToEnd
}
