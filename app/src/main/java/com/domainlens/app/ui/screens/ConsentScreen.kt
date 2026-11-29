package com.domainlens.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.domainlens.app.data.legal.ConsentGate
import com.domainlens.app.ui.i18n.AppLanguage
import kotlinx.coroutines.delay

private data class ConsentSection(val titleZh: String, val titleEn: String, val linesZh: List<String>, val linesEn: List<String>)

private val PRIVACY_SECTIONS = listOf(
    ConsentSection(
        titleZh = "一、我们不收集什么",
        titleEn = "1. What we do not collect",
        linesZh = listOf(
            "不收集姓名、邮箱、手机号、账号、设备标识符（IMEI / Android ID / 广告 ID）或位置。",
            "没有统计、崩溃上报或广告 SDK；没有作者控制的服务器，也没有任何回传或遥测请求。"
        ),
        linesEn = listOf(
            "No names, emails, phone numbers, accounts, device identifiers (IMEI / Android ID / AD ID) or location.",
            "No analytics, crash-reporting or ad SDK; no author-operated server, no telemetry or reporting-back requests."
        )
    ),
    ConsentSection(
        titleZh = "二、密钥与设置只在本机",
        titleEn = "2. Keys and settings stay on device",
        linesZh = listOf(
            "VirusTotal、威胁情报厂商、AI、ipinfo 等密钥与并发数、语言、动态取色等设置，只保存在应用私有目录的 DataStore。",
            "不会上传到作者控制的服务器，也不会写入导出文件、日志或崩溃信息；卸载应用即删除。"
        ),
        linesEn = listOf(
            "Keys for VirusTotal, threat-intel vendors, AI and ipinfo, plus settings, live only in the app-private DataStore.",
            "They are never uploaded to the author, never written into exports, logs or crash reports, and are removed on uninstall."
        )
    ),
    ConsentSection(
        titleZh = "三、查询直接发往第三方",
        titleEn = "3. Queries go straight to third parties",
        linesZh = listOf(
            "域名 / IP 查询由你的设备直接发往你启用的 RDAP、WHOIS 43 端口、DNSBL、VirusTotal、威胁情报厂商、crt.sh 与 AI 端点，不经过作者中转。",
            "这些服务会按其自身隐私政策记录 IP 与查询内容；它们的可用性、限流与条款由各自决定。"
        ),
        linesEn = listOf(
            "Queries go from your device directly to the RDAP, WHOIS:43, DNSBL, VirusTotal, intel vendors, crt.sh and AI endpoints you enable — never through the author.",
            "Those services log IP and query content under their own privacy policies and set their own quotas and terms."
        )
    ),
    ConsentSection(
        titleZh = "四、本地缓存与清理",
        titleEn = "4. Local cache and cleanup",
        linesZh = listOf(
            "查询结果缓存在本机 Room 数据库（默认 24 小时），可在设置页清空。",
            "举报与查询入口只打开浏览器，应用不会代你提交任何内容。"
        ),
        linesEn = listOf(
            "Results are cached in a local Room database (24 hours by default) and can be cleared in Settings.",
            "Report/lookup entries only open your browser; the app never submits anything for you."
        )
    )
)

private val TERMS_SECTIONS = listOf(
    ConsentSection(
        titleZh = "一、数据仅供参考",
        titleEn = "1. Reference only",
        linesZh = listOf(
            "安全扫描结论、风险评分、托管商推断、注册信息、举报/查询入口都仅供参考，不构成专业安全审计、法律意见或商业决策依据。",
            "因使用本应用产生的一切直接或间接损失，作者不承担责任，包括因域名被判恶意或安全而采取的封禁、下架、索赔等行动。"
        ),
        linesEn = listOf(
            "Scan verdicts, risk scores, hosting inference, registration data and report/lookup entries are reference only — not an audit, legal advice or business decision basis.",
            "The author is not liable for any direct or indirect loss, including blocking, takedown or claims made because a domain was judged malicious or safe."
        )
    ),
    ConsentSection(
        titleZh = "二、合理使用",
        titleEn = "2. Acceptable use",
        linesZh = listOf(
            "仅用于合法目的：自有域名与资产核查、经授权的安全评估、公开信息查询与比对。",
            "不得对第三方高频或自动化探测、绕过鉴权/付费墙/速率限制，或用于骚扰、人肉搜索、诽谤、欺诈等侵害他人权益的行为。"
        ),
        linesEn = listOf(
            "Use only for lawful purposes: your own domains and assets, authorized assessments, and lookups of public information.",
            "Do not use it for high-volume or automated probing, to bypass authentication/paywalls/rate limits, or for harassment, doxxing, defamation or fraud."
        )
    ),
    ConsentSection(
        titleZh = "三、第三方服务与配额",
        titleEn = "3. Third-party services and quotas",
        linesZh = listOf(
            "RDAP、WHOIS、DNSBL、VirusTotal、威胁情报厂商、crt.sh、AI 端点各有自己的条款与额度，需你自行确认并遵守（例如 VirusTotal 免费额度的非商业限制）。",
            "作者不控制这些服务，也不对其行为或数据准确性负责。"
        ),
        linesEn = listOf(
            "RDAP, WHOIS, DNSBL, VirusTotal, intel vendors, crt.sh and AI endpoints have their own terms and quotas; you must comply with them.",
            "The author does not control these services and is not responsible for their behaviour or accuracy."
        )
    ),
    ConsentSection(
        titleZh = "四、许可与变更",
        titleEn = "4. License and changes",
        linesZh = listOf(
            "源代码以 Apache License 2.0 发布，按「现状」提供、不附带任何担保；本提示不改变也不额外限制该许可证授予你的权利。",
            "条款更新会随版本发布并记录在仓库更新记录中；同意后继续使用即视为接受新版本。完整文本见仓库 TERMS.md 与 PRIVACY.md。"
        ),
        linesEn = listOf(
            "Source code is released under Apache-2.0, provided \"AS IS\" without warranties; this notice does not alter or restrict those rights.",
            "Updated terms ship with releases and are noted in the repository changelog; continued use means acceptance. Full texts: TERMS.md and PRIVACY.md."
        )
    )
)

/**
 * 首次启动的隐私政策 + 用户协议确认页。
 * 「我同意」只有在滑到全文底部后才出现；未读完时给出进度提示，避免用户盲点。
 */
@Composable
fun ConsentScreen(
    language: AppLanguage,
    onAgree: () -> Unit,
    onDecline: () -> Unit
) {
    val english = language == AppLanguage.EN
    val scrollState = rememberScrollState()
    val atEnd by remember {
        derivedStateOf {
            scrollState.maxValue > 0 && scrollState.value >= scrollState.maxValue - 8
        }
    }
    // 首帧 maxValue 还没测量出来，先压住按钮，避免出现「瞬间可点」的窗口
    var measured by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(300)
        measured = true
    }
    // 到达底部后锁定：即使版面轻微变化导致 atEnd 短暂回退，也不会把按钮再收回去
    var reachedEnd by remember { mutableStateOf(false) }
    LaunchedEffect(atEnd) {
        if (atEnd) reachedEnd = true
    }
    val canAccept = measured && ConsentGate.canAccept(reachedEnd, scrollState.maxValue)
    val progress = if (scrollState.maxValue <= 0) {
        0f
    } else {
        (scrollState.value.toFloat() / scrollState.maxValue).coerceIn(0f, 1f)
    }

    var showIntro by remember { mutableStateOf(true) }
    var showDecline by remember { mutableStateOf(false) }

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(horizontal = 20.dp)
        ) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = if (english) "Privacy Policy & Terms" else "隐私政策与用户协议",
                style = MaterialTheme.typography.headlineSmall
            )
            Text(
                text = if (english) {
                    "Effective 2026-11-29 · DomainLens 1.8.7+ · read both documents before continuing"
                } else {
                    "生效日期 2026-11-29 · 适用 DomainLens 1.8.7+ · 请完整阅读后再继续"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            Card(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (english) {
                        "DomainLens keeps no account and uploads nothing to the author. " +
                            "All verdicts are reference only. Scroll to the very bottom — the \u201CI agree\u201D button appears only after that."
                    } else {
                        "DomainLens 不需要账号，也不向作者上传任何数据；所有结论仅供参考。" +
                            "请一直滑到页面底部——「我同意」按钮只有在读完后才会出现。"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(12.dp)
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .padding(vertical = 10.dp)
            ) {
                Text(
                    text = if (english) "Privacy Policy" else "隐私政策",
                    style = MaterialTheme.typography.titleMedium
                )
                PRIVACY_SECTIONS.forEach { section ->
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = if (english) section.titleEn else section.titleZh,
                        style = MaterialTheme.typography.titleSmall
                    )
                    (if (english) section.linesEn else section.linesZh).forEach { line ->
                        Text(
                            text = "· $line",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp))

                Text(
                    text = if (english) "Terms of Use" else "用户协议",
                    style = MaterialTheme.typography.titleMedium
                )
                TERMS_SECTIONS.forEach { section ->
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = if (english) section.titleEn else section.titleZh,
                        style = MaterialTheme.typography.titleSmall
                    )
                    (if (english) section.linesEn else section.linesZh).forEach { line ->
                        Text(
                            text = "· $line",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                    }
                }

                Spacer(Modifier.height(20.dp))
                Text(
                    text = if (english) {
                        "— End of documents. Full texts: TERMS.md / PRIVACY.md in the repository."
                    } else {
                        "— 以上为两份文件全文。完整文本见仓库 TERMS.md / PRIVACY.md。"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(24.dp))
            }

            HorizontalDivider()
            Spacer(Modifier.height(10.dp))

            // 固定高度：提示文案与按钮组切换时不能改变滚动视口，
            // 否则 maxValue 会跟着变，出现「到底 → 按钮出现 → 视口变矮 → 又没到底」的狂闪。
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(76.dp),
                contentAlignment = Alignment.Center
            ) {
                if (!canAccept) {
                    Text(
                        text = if (english) {
                            "Read ${(progress * 100).toInt()}% — keep scrolling; \u201CI agree\u201D will appear at the bottom."
                        } else {
                            "已阅读 ${(progress * 100).toInt()}% · 继续向下滑动，读到底部后「我同意」才会出现"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                } else {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        TextButton(onClick = { showDecline = true }) {
                            Text(if (english) "Decline" else "不同意")
                        }
                        Button(
                            onClick = onAgree,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text(if (english) "I agree" else "我同意")
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }

    if (showIntro) {
        AlertDialog(
            onDismissRequest = { showIntro = false },
            title = { Text(if (english) "Please read before using" else "使用前请阅读") },
            text = {
                Text(
                    if (english) {
                        "DomainLens asks you to read the privacy policy and terms once. " +
                            "The \u201CI agree\u201D button is hidden until you reach the bottom of both documents; " +
                            "you can review them again later in About → Terms & privacy."
                    } else {
                        "DomainLens 只在你第一次使用时请你阅读隐私政策与用户协议。" +
                            "在滑到两份文件的底部之前，「我同意」按钮不会出现；之后也可以在「关于 → 条款与隐私」里再次查看。"
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = { showIntro = false }) {
                    Text(if (english) "Start reading" else "开始阅读")
                }
            }
        )
    }

    if (showDecline) {
        AlertDialog(
            onDismissRequest = { showDecline = false },
            title = { Text(if (english) "Decline the terms?" else "不同意条款？") },
            text = {
                Text(
                    if (english) {
                        "Without agreeing you cannot use DomainLens and the app will close. " +
                            "You can reopen it and read the documents again at any time."
                    } else {
                        "不勾选同意将无法使用 DomainLens，应用会退出。你随时可以重新打开并再次阅读。"
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { showDecline = false }) {
                    Text(if (english) "Keep reading" else "继续阅读")
                }
            },
            confirmButton = {
                TextButton(onClick = { showDecline = false; onDecline() }) {
                    Text(if (english) "Exit app" else "退出应用")
                }
            }
        )
    }
}