package com.domainlens.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.domainlens.app.ui.i18n.AppLanguage

/**
 * 应用内使用条款与隐私说明。
 * 这里是 TERMS.md / PRIVACY.md 的精简版，完整文本随仓库发布；
 * 目的只有一个：装机即能看到「结论仅供参考」和「密钥不出本机」。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LegalScreen(
    language: AppLanguage,
    onBack: () -> Unit
) {
    val english = language == AppLanguage.EN

    val sections: List<Pair<String, List<String>>> = if (english) {
        listOf(
            "Reference only — no warranty" to listOf(
                "All data this app produces — security scan verdicts, risk scores, hosting inference, registration data and report/lookup channels — is for reference only.",
                "It is not a professional security audit, legal advice or a business decision basis. The author is not liable for any direct or indirect loss arising from use of this app, including actions taken because a domain was judged malicious or safe."
            ),
            "Acceptable use" to listOf(
                "Use the app only for lawful purposes: your own domains and assets, authorized security assessments, and lookups of public information.",
                "Do not use it for high-volume or automated probing against third parties, to bypass authentication, paywalls or rate limits, or for harassment, doxxing, defamation or fraud.",
                "Third-party services (RDAP, WHOIS, DNSBL, VirusTotal, threat-intel vendors, crt.sh, AI endpoints) have their own terms and quotas. You are responsible for complying with them."
            ),
            "Privacy — keys stay on your device" to listOf(
                "No account, no analytics SDK, no crash reporting, no author-operated server. The app collects no names, emails, phone numbers, device identifiers or location.",
                "VirusTotal, threat-intel, AI and ipinfo keys are stored in the app-private DataStore only. They are never uploaded to the author, never written to exports, logs or crash reports.",
                "Queries go directly from your device to the third-party services you enable. Those services log your IP and query content under their own privacy policies. Report/lookup channels only open your browser; the app never submits anything for you.",
                "Query results are cached locally (Room, 24 hours by default) and can be cleared in Settings. Uninstalling removes all local data."
            ),
            "Third-party names and links" to listOf(
                "Vendor and service names are trademarks of their respective owners. Links do not imply partnership, sponsorship or endorsement.",
                "The app ships no vendor SDK, no bundled sample and no scraped database; every source is queried live from your device."
            )
        )
    } else {
        listOf(
            "仅供参考，不提供任何担保" to listOf(
                "本应用输出的一切数据——安全扫描结论、风险评分、托管商推断、注册信息、举报/查询入口——都仅供参考。",
                "它不构成专业安全审计、法律意见或商业决策依据。因使用本应用产生的一切直接或间接损失，作者不承担责任，包括因域名被判恶意或安全而采取的封禁、下架、索赔等行动。"
            ),
            "合理使用" to listOf(
                "仅用于合法目的：自有域名与资产核查、经授权的安全评估、公开信息查询与比对。",
                "不得用于对第三方高频或自动化探测、绕过鉴权/付费墙/速率限制，或骚扰、人肉搜索、诽谤、欺诈等侵害他人权益的行为。",
                "RDAP、WHOIS、DNSBL、VirusTotal、威胁情报厂商、crt.sh、AI 端点等第三方服务各有自己的条款与配额，需你自行确认并遵守。"
            ),
            "隐私——密钥只留在本机" to listOf(
                "无账号、无统计 SDK、无崩溃上报、无作者控制的服务器；不收集姓名、邮箱、手机号、设备标识或位置。",
                "VirusTotal、威胁情报、AI、ipinfo 等密钥只保存在应用私有 DataStore，不会上传给作者，也不会写入导出文件、日志或崩溃信息。",
                "查询由你的设备直接发往你启用的第三方服务，对方按其隐私政策记录 IP 与查询内容。举报/查询入口只打开浏览器，应用不会代你提交任何内容。",
                "查询结果缓存在本机 Room 数据库（默认 24 小时），可在设置页清空；卸载即删除全部本地数据。"
            ),
            "第三方名称与链接" to listOf(
                "厂商与服务名称归各自所有者所有；应用内链接不代表合作、赞助或背书关系。",
                "应用不内置厂商 SDK、不附带样本库或抓取数据库，所有来源都在你的设备上实时查询。"
            )
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (english) "Terms & privacy" else "条款与隐私") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            sections.forEach { (title, lines) ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(text = title, style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(6.dp))
                        lines.forEach { line ->
                            Text(
                                text = "· $line",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(4.dp))
                        }
                    }
                }
            }
            Text(
                text = if (english) {
                    "Full text: TERMS.md and PRIVACY.md in the repository (Apache-2.0 for the code)."
                } else {
                    "完整文本见仓库中的 TERMS.md 与 PRIVACY.md；代码以 Apache-2.0 许可发布。"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
        }
    }
}