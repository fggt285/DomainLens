package com.domainlens.app.ui.about

/**
 * 更新历史：版本号、日期与逐条变更。
 * 与 README 的更新记录保持同步；英文条目用于英文界面。
 */
data class ReleaseNote(
    val version: String,
    val date: String,
    val itemsZh: List<String>,
    val itemsEn: List<String>
) {
    fun items(english: Boolean): List<String> = if (english) itemsEn else itemsZh
}

object Changelog {

    val releases: List<ReleaseNote> = listOf(
        ReleaseNote(
            version = "1.8.8",
            date = "2026-11-29",
            itemsZh = listOf(
                "修复首启条款页滑到底部时的狂闪：底部提示与按钮组改为固定高度，不再改变滚动视口",
                "到达底部后锁定「已读完」状态，进度不再从 99% 回退到 93%，按钮不会反复出现/消失"
            ),
            itemsEn = listOf(
                "Fixed flicker at the bottom of the first-launch consent page: the hint/button area now has a fixed height and no longer resizes the scroll viewport",
                "Once the end is reached the state is latched, so progress no longer drops from 99% to 93% and the button stops appearing/disappearing"
            )
        ),
        ReleaseNote(
            version = "1.8.7",
            date = "2026-11-29",
            itemsZh = listOf(
                "首次启动新增隐私政策与用户协议确认：必须滑到两份文件底部，「我同意」按钮才会出现",
                "阅读过程中显示百分比提示，未读完时不显示同意按钮；选择「不同意」会二次确认后退出应用",
                "同意状态保存在本机 DataStore；条款版本升级后会再次要求确认，关于页仍可随时查看全文"
            ),
            itemsEn = listOf(
                "First launch now requires confirming the privacy policy and terms: the \"I agree\" button appears only after scrolling to the end of both documents",
                "A reading-percentage hint is shown while scrolling; declining asks for confirmation and then exits the app",
                "Consent is stored in the on-device DataStore; a terms-version bump asks again, and the full texts stay available in About"
            )
        ),
        ReleaseNote(
            version = "1.8.6",
            date = "2026-11-29",
            itemsZh = listOf(
                "移除 WhoisX：删除该数据源、端点设置、解析代码与界面入口，注册信息回归 RDAP / WHOIS 43 端口",
                "「举报与保护通道」增加折叠：默认收起，点按钮展开 5 个入口",
                "设置页新增「开源软件声明」：列出实际依赖与许可证，可查看 Apache-2.0 / BSD-2-Clause 全文",
                "更新用户协议与隐私政策，补齐仓库地址；条款不再附生成工具署名"
            ),
            itemsEn = listOf(
                "Removed WhoisX entirely: data source, endpoint settings, parser, UI entry and doc references are gone",
                "Report/protection channels are now collapsible with a 5-entry list behind one button",
                "New Open-source notices in Settings with component list and full Apache-2.0 / BSD-2-Clause texts",
                "Terms and privacy updated with the repository address; no generator credit at the end"
            )
        ),
        ReleaseNote(
            version = "1.8.5",
            date = "2026-11-29",
            itemsZh = listOf(
                "「恶意网址查询渠道」合并为一个默认折叠的合集，点按钮展开（Talos、Sucuri、CheckPhish、Filescan、FortiGuard、IsItHacked、Norton、Desenmascara、微软举报、ASACP、Gridinsoft，共 11 个）",
                "关于页新增「条款与隐私」入口：结论仅供参考、合理使用范围、密钥只存本机 DataStore",
                "README / CONTRIBUTING 补全 assets 文件名，统一单测数量与章节编号；漏洞报告改走 GitHub 私有漏洞报告"
            ),
            itemsEn = listOf(
                "The 11 later-added entries are grouped into one collapsed \"Malicious URL lookup channels\" section, expanded on tap",
                "New Terms & privacy screen in About: reference-only data, acceptable use, keys stay in local DataStore",
                "Docs: asset filenames aligned, test count and section numbering fixed, vulnerability reporting moved to GitHub private advisories"
            )
        ),
        ReleaseNote(
            version = "1.8.4",
            date = "2026-11-20",
            itemsZh = listOf(
                "新增英文界面，首次启动必须先选择语言，之后可在「关于」或设置页切换",
                "新增「版本更新」页，按版本列出每一版的具体改动",
                "新增「关于」页：应用名称、版本号、包名、构建类型与语言切换",
                "设置页底部新增「动态取色（Material You）」，Android 12+ 跟随壁纸配色",
                "新增综合风险评分（0-100），汇总安全扫描、域名健康与注册信息",
                "首页新增「最近查询」快捷回填"
            ),
            itemsEn = listOf(
                "English UI with a mandatory first-launch language picker; switch later in About or Settings",
                "New Release notes screen listing every version's changes",
                "New About screen with app name, version, package, build type and language switch",
                "New Dynamic color (Material You) toggle at the bottom of Settings for Android 12+",
                "New 0-100 risk score combining security scan, DNS health and registration data",
                "Recent lookups shortcuts on the home screen"
            )
        ),
        ReleaseNote(
            version = "1.8.3",
            date = "2026-11-17",
            itemsZh = listOf(
                "移除 APWG 举报入口",
                "新增 11 个全球举报/核查入口并置于列表最下方：Talos、Sucuri、CheckPhish、Filescan.io、FortiGuard、IsItHacked、Norton Safe Web、Desenmascara.me、微软举报、ASACP、Gridinsoft"
            ),
            itemsEn = listOf(
                "Removed the APWG reporting entry",
                "Added 11 global reporting/lookup entries at the bottom: Talos, Sucuri, CheckPhish, Filescan.io, FortiGuard, IsItHacked, Norton Safe Web, Desenmascara.me, Microsoft report, ASACP, Gridinsoft"
            )
        ),
        ReleaseNote(
            version = "1.8.2",
            date = "2026-11-18",
            itemsZh = listOf(
                "设置页新增手动补录投诉表单：填注册商名称与表单网址即可保存，无需 URL 导入",
                "同名注册商以新网址覆盖，写盘后立即生效"
            ),
            itemsEn = listOf(
                "Manually add an abuse form in Settings (registrar name + form URL), no URL import needed",
                "Same-name registrar is overridden and takes effect immediately"
            )
        ),
        ReleaseNote(
            version = "1.8.0",
            date = "2026-11-16",
            itemsZh = listOf(
                "威胁情报按「域名模板 / IP 模板」分开配置，微步内置 3 条实测模板",
                "首页「只查威胁情报」跳过 WHOIS",
                "Fake/Phishing 等关键字命中即判恶意",
                "接入 OpenAI 兼容的 AI 恶意解读",
                "报告底部新增全球举报入口",
                "密钥掩码显示、结果筛选、设置折叠、二次确认、IPv4/IPv6 校验等体验改进"
            ),
            itemsEn = listOf(
                "Separate domain/IP endpoint templates for intel vendors; 3 verified ThreatBook templates",
                "Threat-intel-only lookup on the home screen (skips WHOIS)",
                "Keyword heuristics (Fake/Phishing…) mark results malicious",
                "Optional OpenAI-compatible AI review",
                "Global reporting channels at the bottom of reports",
                "Masked keys, result filters, collapsible settings, confirmations, IPv4/IPv6 validation"
            )
        ),
        ReleaseNote(
            version = "1.7.0",
            date = "2026-11-14",
            itemsZh = listOf(
                "域名自动补 https",
                "威胁情报查询范围可选：仅 IP / 仅域名 / 两者",
                "查询与扫描过程显示进度"
            ),
            itemsEn = listOf(
                "Auto-prefix https for domains",
                "Intel scope: IP only / domain only / both",
                "Progress indicators during lookup and scanning"
            )
        )
    )

    fun current(): ReleaseNote = releases.first()
}
