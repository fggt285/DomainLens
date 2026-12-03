# DomainLens

![version](https://img.shields.io/badge/version-1.9.0-blue)
![license](https://img.shields.io/badge/license-Apache--2.0-green)
![platform](https://img.shields.io/badge/platform-Android%208.0%2B-lightgrey)
![kotlin](https://img.shields.io/badge/Kotlin-1.9.24-purple)

**仓库 / Repository**：https://github.com/fggt285/DomainLens · **Issues / 讨论**：https://github.com/fggt285/DomainLens/issues

简体中文 | [English](#english)

---

## 这是什么 / What is DomainLens

**中文**：DomainLens 是一个 Android 端的域名尽职调查工具。批量输入域名后，一次拿到注册商与 IANA ID、注册/更新/到期时间、域名状态、NS 记录、托管服务商推断、A 记录与 ASN 归属，并对域名做多来源安全扫描、DNS 健康体检、证书日志关联与变更对比。所有结论都标注来源，查不到时明确写「无结论」，不会默认判安全。

**English**: DomainLens is an Android app for domain due diligence. Paste a batch of domains and get registrar and IANA ID, registration/update/expiry dates, EPP statuses, name servers, hosting inference, A records and ASN ownership — plus multi-source security scanning, DNS health checks, certificate-transparency correlation and change diffing. Every verdict is attributed to its source; when nothing conclusive is found it says so instead of pretending the domain is safe.

## 它能做什么 / Features

| 能力 / Capability | 说明 / Details |
| --- | --- |
| 注册信息 / Registration | RDAP 优先，43 端口 WHOIS 文本回退，六个数据源可切换 / RDAP first, WHOIS fallback, six switchable data sources |
| 状态与日期 / Status & dates | 30 项 EPP 状态中文释义、注册与到期日期 / 30 EPP statuses with Chinese glosses, key dates |
| 滥用投诉 / Abuse contact | 投诉邮箱 + 注册商表单映射，未收录可手动补录 / Abuse email, registrar form mapping, manual overrides |
| 网络指纹 / Network | NS、A/AAAA、CNAME、SOA、TXT、SRV、CAA、ASN、托管商推断 / NS, A/AAAA, CNAME, SOA, TXT, SRV, CAA, ASN, hosting inference |
| 安全扫描 / Security scan | DNSBL、公开黑名单订阅源、VirusTotal、五家威胁情报厂商（需自备 key）、可选 AI 复核 / DNSBL, blocklists, VirusTotal, five intel vendors (bring your own key), optional AI review |
| 健康体检 / Health check | DNSSEC、MX、SPF 质量、DMARC、MTA-STS/BIMI/TLS-RPT/DKIM、HTTP 跳转、TLS 证书、HSTS/CSP 等响应头与 Cookie 标记 / DNSSEC, MX, SPF quality, DMARC, MTA-STS/BIMI/TLS-RPT/DKIM, redirects, TLS, security headers and cookie flags |
| 风险与关联 / Risk & links | 0–100 综合风险评分、crt.sh 证书日志、同 NS/邮箱/网段关联 / 0–100 risk score, crt.sh cert log, shared-NS/email/subnet correlation |
| 批量与导出 / Batch & export | 并发限流、本地缓存、CSV / JSON / Markdown 导出与分享 / Throttled batch, local cache, CSV/JSON/Markdown export |
| 界面 / UI | 中英双语，Android 12+ 动态取色 / Chinese & English UI, Material You on Android 12+ |

## 怎么跑起来 / Getting started

**环境要求 / Requirements**：JDK 17、Android SDK Platform 34、Android 8.0（API 26）以上设备；Gradle 由 wrapper 提供（8.7）。

```bash
# 1. 取代码 / clone
git clone https://github.com/fggt285/DomainLens.git
cd DomainLens

# 2. 指向本机 SDK / point to your Android SDK
echo "sdk.dir=/path/to/Android/sdk" > local.properties

# 3. 构建 debug APK / build
./gradlew :app:assembleDebug
#   产物 / output: app/build/outputs/apk/debug/app-debug.apk

# 4. 跑单测 / run unit tests（117 项）
./gradlew :app:testDebugUnitTest

# 5. 安装 / install
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

- 首次启动先选界面语言，再阅读并同意隐私政策与用户协议（滑到底部才能点「我同意」）；之后可在「设置 → 关于」切换语言 / pick a language, then read and accept the privacy policy and terms (scroll to the bottom to enable “I agree”); change the language later in Settings → About.
- 不配置任何 key 也能用：RDAP、WHOIS、DNS、DNSBL、公开黑名单均为免密钥来源；VirusTotal、威胁情报厂商、AI 复核需要你在设置页填自己的 key，密钥只存在本机 DataStore / works without any key; optional keys stay in local DataStore only.
- Release 签名：把 `keystore.properties.example` 复制为 `keystore.properties` 并填入自己的 keystore（不要提交到版本库）/ copy `keystore.properties.example` to `keystore.properties` and fill in your keystore; never commit it.

## 去哪求助 / Where to get help

- **问题与建议 / Questions & ideas**：[GitHub Issues](https://github.com/fggt285/DomainLens/issues)（也可发邮件 / or email）
- **邮件 / Email**：simplelogin-newsletter.buffoon755@simplelogin.com
- **安全漏洞 / Security vulnerabilities**：请勿公开 Issue，按 [SECURITY.md](SECURITY.md) 私下报告 / do **not** open a public issue; report privately per [SECURITY.md](SECURITY.md)
- **参与贡献 / Contributing**：[CONTRIBUTING.md](CONTRIBUTING.md)
- **社区行为 / Community**：[CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md)
- **使用条款与免责 / Terms & disclaimer**：[TERMS.md](TERMS.md)、[PRIVACY.md](PRIVACY.md)

## 文档 / Documentation

- [CONTRIBUTING.md](CONTRIBUTING.md) — 如何提交代码、报告问题与 PR 规范
- [SECURITY.md](SECURITY.md) — 漏洞私下报告流程与支持版本
- [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md) — 社区行为准则（Contributor Covenant 2.1）
- [PRIVACY.md](PRIVACY.md) — 隐私政策（不收集身份信息、密钥仅存本机）
- [TERMS.md](TERMS.md) — 用户协议与免责声明（数据仅供参考）
- [LICENSE](LICENSE) — Apache License 2.0

## 许可证 / License

Apache License 2.0，Copyright 2026 jingboran。详见 [LICENSE](LICENSE)。
Licensed under the Apache License, Version 2.0. See [LICENSE](LICENSE) for the full text.

---

## 技术文档 / Technical reference（保留原有章节 / preserved sections）

## 0. 更新记录

### 1.9.0（versionCode 17）

- **扩展 DNS 记录**：新增 AAAA、CNAME、SOA、TXT、SRV、CAA 查询，详情页独立成卡；每条记录失败只留空，不伪造结果。
- **网页安全审计**：HSTS、CSP、X-Frame-Options、`nosniff`、Referrer-Policy、Permissions-Policy、COOP/COEP/CORP、CORS、NEL，以及 Cookie 的 Secure / HttpOnly / SameSite 标记。
- **邮件安全扩展**：SPF 质量分级（-all / ~all / ?all / +all / 多条记录）、MTA-STS、BIMI、TLS-RPT 与常见 DKIM 选择器探测。
- 单测增至 117 项。

### 1.8.8（versionCode 16）

- **修复条款页底部狂闪**：提示文案与「我同意」按钮组切换时，底部区域高度从自适应改为固定 76dp，不再改变滚动视口；进度不会从 99% 回退到 93%。
- **到达底部锁定**：一旦滑到底部就记住状态，版面轻微变化也不会把按钮再收回去。

### 1.8.7（versionCode 15）

- **首次启动条款确认**：选完语言后进入「隐私政策与用户协议」页，必须滑到两份文件底部，「我同意」按钮才会出现；未读完时底部显示阅读百分比提示。
- **不同意可退出**：点「不同意」会二次确认，确认后退出应用；同意状态记录在本机 DataStore，条款版本升级后再次要求确认。
- **条款版本**：TERMS / PRIVACY 生效版本更新为 1.8.7+，应用内「关于 → 条款与隐私」仍可随时查阅全文。

### 1.8.6（versionCode 14）

- **移除 WhoisX**：删除该数据源、端点设置、解析代码、界面入口与全部文档引用；注册信息回归 RDAP 与 43 端口 WHOIS，不再依赖任何未经验证的第三方接口。
- **举报与保护通道折叠**：默认收起，点「展开举报入口（5）」查看 Abusix、ICANN、IWF、INHOPE、12377；与「恶意网址查询渠道」保持一致的交互。
- **开源软件声明**：设置页新增入口，列出实际依赖（AndroidX / Compose / Room / Kotlin / OkHttp / Retrofit / dnsjava / JUnit）与许可证，可查看 Apache-2.0、BSD-2-Clause 全文。
- **条款与仓库**：TERMS.md / PRIVACY.md 更新生效版本与仓库地址；条款末尾不含生成工具署名。

### 1.8.5（versionCode 13）

- 举报类入口与查询类入口分开：「恶意网址查询渠道」合并为一个默认折叠的合集，点击标题展开（原 11 个站点）
- 应用内「关于」页新增使用条款与隐私说明入口：数据仅供参考、合理使用范围、密钥只存本机 DataStore
- 新增 PRIVACY.md 与 TERMS.md，明确不收集身份信息、密钥仅存本机、数据仅供参考与免责范围
- 文档修订：漏洞报告改走 GitHub Private vulnerability reporting；统一单测数量；修复「已知限制」编号；邮箱更新

### 1.8.4（versionCode 12）

- **英文界面**：首次启动必须选择语言（简体中文 / English），之后可在「关于」或设置页切换；文案通过统一翻译层渲染，未收录的条目回退中文。
- **版本更新页**：设置页底部「版本更新」进入，按版本倒序列出 1.7.0 起的逐条改动，中英文跟随界面语言。
- **关于页**：应用名称、版本号与 versionCode、包名、构建类型、界面语言切换、更新记录入口。
- **动态取色**：设置页底部「外观」新增 Material You 开关（Android 12+），跟随系统壁纸配色。
- **综合风险评分**：0–100 分，汇总安全扫描结论、限流覆盖不足、WHOIS 缺失、DNSSEC/SPF/DMARC，无证据时显示「未知」而不是 0 分。
- **最近查询**：首页展示最近查过的域名，点一下即可回填输入框。

### 1.8.3（versionCode 11）

- **举报入口调整**：移除 APWG 条目；新增 11 个入口置于列表最下方——思科 Talos 信誉查询、Sucuri SiteCheck、Bolster CheckPhish、Filescan.io、FortiGuard 网页过滤、IsItHacked、Norton Safe Web、Desenmascara.me、微软举报不安全网站、ASACP 儿童保护举报、Gridinsoft 网站信誉评测。
- 新增条目全部实测可访问（CheckPhish 有 Cloudflare 人机校验，浏览器可打开、脚本抓取会 403，已在说明里注明）；ASACP 归入儿童保护分类，其余归入滥用举报。
- 详情页卡片与纯文本 / Markdown 导出共用同一份 `report_channels.json`，顺序一致。

### 1.8.2（versionCode 10）

- **手动补录投诉表单**：设置页「滥用投诉表单映射表」下方新增录入区，填注册商名称与表单网址即可保存（可选 IANA ID 与名称关键词），无需先做 URL 导入。
- 保存写入本机覆盖文件 `abuse_forms_override.json`，与已导入的自定义规则合并；同名注册商（不区分大小写）以新网址覆盖，其余规则保留。
- 写盘后立即重载映射表，下一次查询该注册商即命中新表单；「从 URL 更新」「恢复内置」行为不变，「恢复内置」会一并清除手动补充。

### 1.8.0（versionCode 8）

- **威胁情报端点模板**：每家厂商可分别配置「域名模板」与「IP 模板」，模板自带 target 类型；微步内置域名 / IP / 子域名三条已实测模板，缺 IP 模板时不再拿域名接口冒充。
- **首页「只查威胁情报」**：跳过 RDAP/WHOIS，直接跑已配置厂商与可选 AI 解读，结果独立成页。
- **关键字启发式判定**：响应里 tags / tags_classes / judgment 等字段出现 Fake、Phishing、Malware 等词即判恶意并显示命中关键字；否定语义（not malicious）不误判。
- **AI 解读**：OpenAI 兼容端点，可勾选是否让模型复核；AI 判恶意即标恶意，失败/未配置均明确标注，不影响厂商结论。
- **全球举报入口**：报告最下方新增 Abusix 滥用联系人查询、ICANN、IWF、INHOPE、12377，应用只跳转不代提交。
- **安全与交互**：所有密钥改为掩码输入 + 小眼睛；结果页新增「全部 / 有风险 / 无 WHOIS 数据」筛选；设置页高级项折叠、并发数 +/− 微调、恢复默认与清空结果均二次确认；IP 输入支持 IPv4/IPv6 校验；邮件客户端缺失时降级为复制邮箱；长列表默认折叠 5 条；深色模式提亮次级文字。

### 1.7.0

- 域名自动补 https、威胁情报范围（仅 IP / 仅域名 / 两者）、扫描中显示进度。

---

## 1. 快速开始

### 1.1 用 Android Studio 打开

1. Android Studio **Hedgehog 2023.1.1 或更高**（需支持 AGP 8.5、JDK 17）。
2. `File → Open`，选择本工程根目录（含 `settings.gradle.kts` 的那一层），不要只打开 `app/`。
3. 首次同步会按 `gradle/wrapper/gradle-wrapper.properties` 下载 **Gradle 8.7**，并自动安装 SDK Platform 34、Build-Tools。
4. `local.properties` 由 IDE 自动生成（指向本机 Android SDK），仓库里没有也不需要手写。

### 1.2 命令行编译

```bash
# 工程已内置 gradlew / gradlew.bat 与 gradle-wrapper.jar
./gradlew :app:assembleDebug            # 调试包
./gradlew :app:assembleRelease          # 发布包（签名配置见第 3 节）
./gradlew :app:testDebugUnitTest        # 单元测试（解析器与域名归一化）
```

APK 输出：

| 构建类型 | 路径 | applicationId |
| --- | --- | --- |
| debug | `app/build/outputs/apk/debug/app-debug.apk` | `com.domainlens.app.debug` |
| release | `app/build/outputs/apk/release/app-release.apk`（未配签名时为 `app-release-unsigned.apk`） | `com.domainlens.app` |

首次同步需联网下载依赖；依赖坐标均来自 `google()` / `mavenCentral()`，没有私有仓库。

---

## 2. 目录结构

```
DomainLens/
├── settings.gradle.kts              # 仓库与模块声明
├── build.gradle.kts                 # AGP / Kotlin / KSP 插件版本
├── gradle.properties                # AndroidX、JVM 内存
├── gradle/wrapper/                  # Gradle 8.7 wrapper（含 jar，可离线用本地缓存）
├── gradlew / gradlew.bat            # 命令行入口
├── keystore.properties.example      # 签名配置模板（复制为 keystore.properties）
└── app/
    ├── build.gradle.kts             # minSdk 26 / targetSdk 34、Compose、Room、依赖清单
    ├── proguard-rules.pro           # 首版未开混淆，规则已备好
    └── src/
        ├── test/java/.../ParserTest.kt          # WHOIS 文本解析 / 域名归一化单测
        ├── test/java/.../AbuseContactTest.kt    # 滥用邮箱解析 / 投诉表单映射解析单测
        ├── test/java/.../DataSourceAndStatusTest.kt  # 数据源解析与状态翻译单测
        ├── test/java/.../SecurityScanTest.kt    # DNSBL 判定 / 订阅源匹配 / 结论汇总单测
        ├── test/java/.../ExtrasTest.kt          # Markdown 报告 / DNSSEC 判定 / 分享中转单测
        ├── test/java/.../BlocklistParserTest.kt # 黑名单三种格式解析与后缀匹配单测
        ├── test/java/.../EmailAuthAndDiffTest.kt # SPF/DMARC 解析与变更对比单测
        └── main/
            ├── AndroidManifest.xml              # 权限、FileProvider、网络安全配置
            ├── assets/
            │   ├── hosting_map.json             # NS 后缀 → 托管商映射（可远端覆盖更新）
            │   ├── abuse_forms.json             # 注册商 → 滥用投诉表单（含通用兜底入口）
            │   ├── data_sources.json            # RDAP 数据源目录（TLD → 端点，实测收录）
            │   ├── intel_vendors.json          # 威胁情报厂商端点模板（域名 / IP）
            │   ├── report_channels.json        # 举报入口 + 恶意网址查询渠道（查重群组用）
            │   ├── scan_vendors.json           # 安全检测来源清单（免密钥 / 需密钥）
            │   └── whois_servers.json          # TLD → 43 端口 WHOIS 服务器
            ├── res/
            │   ├── drawable/ic_app_logo.xml
            │   ├── values/themes.xml、values-night/themes.xml
            │   └── xml/network_security_config.xml、xml/file_paths.xml
            └── java/com/domainlens/app/
                ├── DomainLensApp.kt             # Application，持有容器
                ├── AppContainer.kt              # 手工依赖容器：OkHttp / Retrofit / Room / Repository
                ├── MainActivity.kt              # 单 Activity，setContent
                ├── model/
                │   ├── Models.kt                # DomainReport、IssueCode、QueryIssue…
                │   ├── Security.kt              # 安全扫描模型（ScanStatus / SecurityScan）
                │   ├── Health.kt                # 健康体检模型
                │   └── LookupResult.kt          # Success / Failure
                ├── util/
                │   ├── DomainUtil.kt            # 域名归一化（URL/punycode/二线后缀）、批量拆分
                │   ├── DomainStatus.kt          # EPP 域名状态中文释义
                │   ├── ShareInbox.kt           # 系统分享文本中转
                │   └── QueryException.kt        # 带结构化原因的异常
                ├── data/
                │   ├── WhoisSnapshot.kt         # RDAP 与 WHOIS 的统一中间快照
                │   ├── remote/RdapApi.kt        # Retrofit 接口（@Url 动态地址）
                │   ├── remote/RdapClient.kt     # RDAP JSON 解析：entities/vcardArray/events
                │   ├── whois/WhoisServerDirectory.kt  # assets 读取 TLD → WHOIS 服务器
                │   ├── whois/WhoisTcpClient.kt  # 43 端口 TCP、socket 超时、跳转注册商
                │   ├── whois/WhoisTextParser.kt # 文本字段别名匹配、限流/未注册识别
                │   ├── dns/DnsResolver.kt       # dnsjava NS / A（显式使用系统 DNS）
                │   ├── abuse/AbuseFormMap.kt    # 投诉表单规则模型 + IANA ID/关键词解析
                │   ├── abuse/AbuseFormRepository.kt  # assets + files 覆盖层
                │   ├── source/DataSource.kt     # 数据源目录与 TLD 覆盖解析（纯逻辑）
                │   ├── source/DataSourceRepository.kt  # assets 读取与缓存
                │   ├── scan/SecurityScanner.kt  # 6 家厂商扫描实现（DNSBL / 订阅源 / 三个 API）
                │   ├── scan/ScanRepository.kt   # 扫描缓存（6 小时）与密钥读取
                │   ├── scan/DnsblClassifier.kt  # DNSBL 返回码解释（纯逻辑）
                │   ├── scan/FeedMatcher.kt      # 钓鱼订阅源域名匹配（纯逻辑）
                │   ├── scan/BlocklistParser.kt  # 黑名单解析 + 域名哈希后缀匹配（纯逻辑）
                │   ├── scan/BlocklistFeed.kt    # 黑名单下载、12h 缓存、后台刷新与预热
                │   ├── scan/ScanVendorCatalog.kt # assets 厂商目录
                │   ├── health/HealthChecker.kt  # DNSSEC / MX / SPF / DMARC / HTTP / TLS 体检
                │   ├── health/EmailAuthParser.kt # SPF / DMARC 记录解析（纯逻辑）
                │   ├── util/ReportDiff.kt       # 与上次快照的字段级差异对比
                │   ├── ip/AsnLookup.kt          # ipinfo（token）→ ip-api 回退
                │   ├── hosting/HostingMap.kt    # 规则模型 + NS 投票推断
                │   ├── hosting/HostingRepository.kt  # assets + files 覆盖层合并
                │   ├── local/AppDatabase.kt     # Room 实体 / DAO / Database
                │   ├── local/SettingsStore.kt   # DataStore：并发数、token、RDAP 入口、ASN 开关
                │   ├── repo/DomainRepository.kt # 查询编排、错误分级、缓存读写
                │   ├── repo/BatchQuerier.kt     # Semaphore 限流 + 10s 预算 + 重试
                │   └── repo/NetworkMonitor.kt   # 联网状态
                ├── export/ReportExporter.kt     # CSV / JSON / 纯文本
                ├── vm/MainViewModel.kt          # UiState、导出、分享、设置动作
                └── ui/
                    ├── DomainLensNavHost.kt     # 4 个页面的导航
                    ├── theme/Theme.kt
                    ├── components/Common.kt     # Pill、KeyValueRow、错误文案与建议
                    └── screens/                 # Input / Results / Detail / Settings
```

---

## 3. 生成 APK 与签名配置

1. 生成 keystore（一次性，妥善保存）：

```bash
mkdir -p release
keytool -genkeypair -v \
  -keystore release/domainlens-release.jks \
  -alias domainlens -keyalg RSA -keysize 2048 -validity 10000
```

2. 复制配置模板并填写（该文件已被 `.gitignore` 忽略，**不要提交**）：

```bash
cp keystore.properties.example keystore.properties
```

```properties
storeFile=release/domainlens-release.jks   # 相对工程根目录
storePassword=你的storePassword
keyAlias=domainlens
keyPassword=你的keyPassword
```

3. 打包：

```bash
./gradlew :app:assembleRelease
```

- 有 `keystore.properties` → 输出已签名 `app-release.apk`。
- 没有该文件 → `signingConfig` 不启用，输出 `app-release-unsigned.apk`，可用 `apksigner` 或 Android Studio `Build → Generate Signed Bundle / APK` 补签。
- 校验签名：`apksigner verify --print-certs app/build/outputs/apk/release/app-release.apk`。
- 上架前建议把 `app/build.gradle.kts` 的 `isMinifyEnabled` 改为 `true`（`proguard-rules.pro` 已包含 kotlinx.serialization、dnsjava、Retrofit 规则）。

---

## 4. 配置 API key 与映射表

### 4.1 ASN 查询用的 ipinfo token（可选）

- 打开 App → 右上角设置 → 「ipinfo Token」→ 粘贴 token → **保存 token**。
- 只写入本机 `DataStore`（`domainlens_settings`），不进入代码、不写日志、不随 APK 分发。
- 留空时使用 **ip-api.com** 免费接口（无需 key，仅 HTTP）。该域名已在 `network_security_config.xml` 中单独放行明文流量，其余域名仍禁止明文。
- 关闭「查询 A 记录的 ASN / 组织」开关可完全不调用第三方 IP 接口。

> 不要把 token 写进 `build.gradle.kts` 或 `strings.xml`；如需 CI 注入，请用环境变量在构建时生成 `local.properties` 级别的私有文件，并确保不提交。

### 4.2 托管商映射表更新（无需发版）

设置页「托管商映射表」填入 JSON 的 URL → **从 URL 更新**，文件落到 `filesDir/hosting_map_override.json`，自定义规则优先于内置规则（同 `value`+`match` 覆盖）。**恢复内置** 可删除覆盖层。

```json
{
  "version": 2,
  "rules": [
    { "value": "cloudflare.com", "provider": "Cloudflare", "category": "CDN / DNS", "website": "https://www.cloudflare.com", "match": "suffix" },
    { "value": "awsdns-", "provider": "Amazon Route 53", "match": "contains" }
  ]
}
```

- `match: suffix`（默认）：NS 等于 `value` 或以 `.value` 结尾。
- `match: contains`：用于 `awsdns-12.org` 这类变长主机名。
- 多条规则同时命中时取**最长命中**；多 NS 按服务商投票，命中比例决定置信度。
- 也可以直接改 `app/src/main/assets/hosting_map.json` 后重新打包。

### 4.3 滥用投诉表单映射表

详情页顶部的「滥用投诉（Abuse）」卡片直接给出两条可用路径：**投诉邮箱**（复制 / 直接写邮件）与**投诉表单入口**（浏览器打开）。

- 邮箱：只来自 RDAP（注册商 `vcardArray` 的 `email`，或 `roles=abuse` 的实体）与 WHOIS 文本（`Registrar Abuse Contact Email`、`abuse-mailbox`、`OrgAbuseEmail` 等）。**拿不到就显示「未获取到滥用投诉邮箱」**，不做任何拼接或猜测。
- 表单：来自 `assets/abuse_forms.json`，按 `ianaId` 精确命中 → 注册商名称关键词 → 通用 `fallback` 三级顺序解析。未收录该注册商时回退到 ICANN 合规投诉页，界面会标注「通用入口」，不会伪装成注册商专属表单。
- 表内只保留人工核对可达（HTTP 200）的官方入口；链接失效时用设置页「投诉表单映射表」填入远端 JSON 覆盖，无需发版：

```json
{
  "version": 1,
  "fallback": { "provider": "ICANN 合规投诉（通用）", "formUrl": "https://www.icann.org/compliance/complaint" },
  "rules": [
    { "provider": "Cloudflare", "formUrl": "https://www.cloudflare.com/abuse/", "nameKeywords": ["cloudflare"] },
    { "provider": "示例注册商", "formUrl": "https://registrar.example/abuse", "ianaId": "376", "nameKeywords": ["example registrar"] }
  ]
}
```

> 提醒：ccTLD（如 `.uk`、`.de`、`.cn`）不在 ICANN 合同管辖范围，通用入口对它们通常无效，应以注册局/注册商自己的 abuse 渠道为准。

### 4.4 查询数据源（RDAP）切换

设置页「查询数据源（RDAP）」提供以下选项，切换后下一次查询生效：

| 数据源 | 覆盖范围 | 说明 |
| --- | --- | --- |
| 自动（rdap.org 引导） | 全部 TLD | 按 IANA bootstrap 跳转到权威 RDAP，默认推荐 |
| Verisign RDAP | `.com` `.net` | 直连注册局，响应最快 |
| PIR RDAP | `.org` | Public Interest Registry |
| Identity Digital RDAP | `.info`（已验证） | 其他 Identity Digital 后缀不保证 |
| Google Registry RDAP | `.app` `.dev` | 均已实测返回 200 |
| 自定义 RDAP 入口 | 自定 | 填 base URL，可用 `{domain}` 占位符 |

- 端点来自 `assets/data_sources.json`，只收录**实测返回 200 且含 `ldhName`** 的地址，未验证的一律不放。
- 若所选数据源不覆盖当前后缀（例如选了 Verisign 却查询 `.org`），会自动回退 rdap.org，并在详情页以「数据源已回退」提示，不会静默给空结果。
- 自定义入口留空同样回退自动入口并提示。
- 43 端口 WHOIS 始终是 RDAP 失败后的回退通道，不随数据源切换关闭。

### 4.5 WHOIS 服务器表

`assets/whois_servers.json` 维护 `TLD → 43 端口服务器`。表里没有的 TLD 且 RDAP 也拿不到数据时，会明确报 **TLD 不支持**，不会伪造结果。各注册局会调整服务器地址，遇到失效可直接改此表重建，或临时用 RDAP 通道。

---

## 5. 安全扫描与健康体检

### 5.1 多厂商安全扫描

查询完成后可对域名做安全检测。详情页「安全扫描」卡片会列出每个来源的结论与总体判定；查询后自动跑**免密钥**来源（设置里可关），点「深度扫描」才带上已配置密钥的来源（当前仅 VirusTotal），避免批量查询消耗配额。

| 厂商 | 是否需要密钥 | 检测内容 | 判定依据 |
| --- | --- | --- | --- |
| Spamhaus DBL | 否 | 域名黑名单（垃圾/钓鱼/恶意站点） | `域名.dbl.spamhaus.org` 返回 127.0.1.x 即命中 |
| SURBL | 否 | URI/域名信誉黑名单 | `域名.multi.surbl.org` 返回 127.0.0.x 即命中 |
| Botvrij.eu | 否 | 开源威胁情报域名黑名单（CSV） | 首列域名哈希匹配 |
| Phishing Army | 否 | 钓鱼域名聚合黑名单（聚合多家公开钓鱼情报源） | 原始列表域名哈希匹配 |
| VirusTotal | 是（`X-Apikey`） | 70+ 引擎信誉 | `last_analysis_stats.malicious/suspicious` |

- 密钥在设置页填写，只存本机 DataStore；未配置时该厂商显示「未配置」，**不参与总体判定**，不会伪装成“安全”。
- 总体判定规则：任一恶意 → 恶意；否则任一可疑 → 可疑；至少一家明确干净且无风险 → 未发现风险；全部无结论/未配置/失败 → 无结论。
- 结果缓存 6 小时（Room `scan_cache`）；订阅源文件缓存 12 小时，过期后先用旧数据出结果、再后台刷新，启动时还会预热，首次扫描通常无需等下载。
- 扫描分两阶段：先跑 DNSBL / 小订阅源 / VirusTotal（并发上限 4），若已判定恶意则**跳过体积较大的订阅源**并在结果里标注「已跳过」，不浪费流量。
- 公开黑名单动辄十几万条，解析后按 64 位哈希排序存放（`LongArray`），内存占用从十几 MB 降到几 MB；匹配时按后缀逐级哈希二分查找。
- DNSBL 若返回 `127.255.255.x`（查询被拒绝/限流），显示「被限流」而不是「安全」；订阅源未命中只代表不在当前公开列表内。

### 5.2 健康体检

详情页「域名健康体检」按需触发，不自动请求：

- **DNSSEC**：本区 DNSKEY + 父区 DS 是否都存在；
- **MX**：是否配置邮件交换记录（无 MX 通常不收信）；
- **SPF / DMARC**：解析本域 TXT 的 `v=spf1` 与 `_dmarc` 的 `v=DMARC1`，展示 all 策略与 `p=` 策略（只做客观提取，不判断配置优劣）；
- **HTTP**：优先 https，失败退回 http，展示状态码、跳转次数与最终地址；
- **TLS**：证书颁发者与剩余有效天数（负数表示已过期）。

### 5.3 变更对比

每次重新查询时，会与本地上一次快照比对注册商、IANA ID、注册/到期时间、滥用邮箱、域名状态与 NS 的增删，差异显示在详情页「与上次查询的变化」区块，并随复制、CSV、Markdown 一起导出。

- 依据是本机 `domain_cache` 的上一条记录，因此首次查询、清空缓存或缓存被系统清理后不会显示差异；
- 只报事实差异，不判断变更原因；到期日变化、NS 迁移这类最常被关心的字段会优先出现在列表中。

### 5.4 Markdown 报告与分享入口

- 结果页菜单新增「导出 Markdown 报告」，含每个域名的注册商、日期、状态、NS、托管、投诉渠道、IP 与安全扫描表格，适合贴进工单或 Wiki。
- 支持系统分享入口（`ACTION_SEND` / `text/plain`）：从浏览器或其它 App 分享文本/链接到本应用，会自动识别其中的域名填入输入框。

### 5.5 威胁情报（需密钥）

- 绿盟、安恒、微步、山石云瞻、启明星辰五家威胁情报：端点模板、API key、鉴权位置（Header / Query）均在设置页填写，工程内不含任何密钥。微步 v3 端点已实测存在（无有效 Key 时返回 Invalid API Key）；其余四家公开路径无法核验，因此**不预设路径**，端点以你拿到的官方文档为准。
- 返回结构各异，客户端只从 JSON 中提取常见风险信号（severity / score / verdict / malicious），命中才给结论，识别不到字段时返回「无结论」并附原始片段，**不默认安全**。
- 注册信息只走 RDAP 与 43 端口 WHOIS 两条通道；不再接入任何来源不明的第三方 Whois JSON 接口，也不再提供注册人姓名/邮箱字段。

### 5.6 IP 扫描、关联发现与历史

- **IP 扫描**：在安全扫描卡片内可直接输入 IPv4（或点选该域名的 A 记录），走 Spamhaus ZEN、OTX IPv4、VirusTotal IP 以及你配置了端点的情报厂商，结果与域名结论分离展示。
- **关联发现**：基于本次结果的共用 NS、同一注册邮箱、同 /24 网段给出提示；证书覆盖的子域见「证书日志（crt.sh）」。
- **历史**：本次会话内记录每个域名的查询时间线，与「与上次查询的变化」配合判断到期日/NS 改动；跨进程持久化历史未实现。
- **探活增强**：健康体检额外展示 Server 头、CDN 标识、完整跳转链与证书链张数。
- **ICANN 投诉口径**：投诉卡片已加粗说明——ICANN 只受理注册商/注册局违反合同义务（不回应滥用报告、续费/转移违规、WHOIS 展示问题），不受理网站内容、垃圾邮件、访问问题与域名所有权争议；ccTLD 需联系对应注册管理机构。

### 5.7 威胁情报鉴权（配置驱动）

厂商鉴权完全由配置决定，代码不按厂商写 if/else：

```json
{
  "vendorId": "nsfocus",
  "endpoint": "https://api.example.com/v1/domain/{domain}",
  "key": "<用户填写，仅存本机>",
  "auth": "header",
  "headerName": "X-Ns-Nti-Key",
  "queryParamName": ""
}
```

- `auth=header`：以 `headerName` 为字段名、API key 为值写入请求头；未填字段名时退回 `Authorization`，不带 Bearer。
- `auth=query`：模板无 `{key}` 时用 `queryParamName` 追加参数；已含 `{key}` 只替换，不重复拼接。
- `auth=bearer`：仅此模式使用标准 `Authorization: Bearer <key>`。
- 模板占位符 `{domain}/{ip}/{target}/{key}` 统一替换后发送。

### 5.8 域名 https 补全与情报范围

- 输入裸域名（如 `example.com`）时自动补全为 `https://example.com/`：详情页顶部展示可点击的 https 地址，HTTP 探测与证书查询优先走 https，失败再退回 http。
- 威胁情报厂商可配置能力范围：**仅域名 / 仅 IP / 两者**。域名扫描只调用允许域名的厂商，IP 扫描只调用允许 IP 的厂商，未配置时默认两者。
- 查询进行中在结果页顶部显示转圈与「查询中 x/y」；安全扫描、健康体检进行中同样显示转圈，结束后自动停止。

## 6. 查询流程与失败原因

```
输入归一化（URL → punycode，识别 com.cn / co.uk 等二线后缀）
   ↓
Room 缓存命中且 < 24h ？→ 直接返回（标记“缓存”，不发网络请求）
   ↓ 否
无网络？→ NO_NETWORK
   ↓
RDAP：GET https://rdap.org/domain/{domain}（可在设置页改前缀）
   ├─ 200 → 解析 entities/events/status/nameservers
   ├─ 404 → 记 DOMAIN_NOT_FOUND，继续尝试 WHOIS 以区分“未注册”与“TLD 无 RDAP”
   └─ 429/403/5xx/超时 → 记对应原因，继续回退
   ↓ 未拿到有效数据
WHOIS：TCP 43，查 assets 中的注册局服务器；解析文本，必要时跳转注册商 WHOIS 补 IANA ID
   ↓
滥用投诉：邮箱取 RDAP/WHOIS 实际返回 → 表单链接查本地 abuse_forms 映射（兜底 ICANN 通用入口）
   ↓
DNS：dnsjava 查 NS / A（失败仅 warning）
   ↓
托管推断：NS → assets 映射表（本地，不联网）
   ↓
ASN：A 记录前 4 个 IP → ipinfo（有 token）/ ip-api（回退）
   ↓
组装 DomainReport → 写缓存 → 返回
```

失败原因（`IssueCode`）与界面提示：

| 代码 | 触发条件 | 界面给出的处置建议 |
| --- | --- | --- |
| `INVALID_DOMAIN` | 归一化后不是合法域名（无点、非法字符） | 检查拼写，示例 `example.com` |
| `DOMAIN_NOT_FOUND` | RDAP 404 且 WHOIS 明确「No match / not found」 | 确认是否已注册，新域名可能有延迟 |
| `TLD_UNSUPPORTED` | 无 RDAP 数据且 WHOIS 表无该 TLD | 更新 WHOIS 服务器表，或换后缀 |
| `RATE_LIMITED` | RDAP 429/403、WHOIS 文本含 limit/too many requests | 降低并发到 2–3、稍后重试；缓存可减少重复查询 |
| `NO_WHOIS_DATA` | 200 但无注册商/日期/状态等关键字段 | 注册局未公开信息，属正常现象 |
| `NO_NETWORK` | 系统无可用网络；或 IOException | 检查 Wi-Fi / 数据 / 代理 |
| `TIMEOUT` | 单域名 10s 预算耗尽 | 移动网络可能封 43 端口，降并发或换 Wi-Fi |
| `SERVER_ERROR` | RDAP 5xx、WHOIS 连接失败 | 注册局暂时异常，稍后重试 |
| `DNS_FAILED` | dnsjava 无返回 | 不影响注册商信息，仅缺 NS/A |
| `ASN_FAILED` | IP 接口失败或预算不足 | 仅影响 IP 归属展示 |
| `DATA_SOURCE_FALLBACK` | 所选数据源不覆盖该 TLD | 本次已改用 rdap.org 引导，可在设置页切回「自动」 |

批量任务里每个域名是一个独立协程：**任何单个域名失败只产生一条 Failure 卡片，其余域名照常完成**，结果页可「重试失败」。

---

## 7. 数据、缓存与隐私

- 缓存表 `domain_cache`：主键为域名，值为整份 `DomainReport` 的 JSON，`fetchedAt` 超过 24h 视为过期；顺带清理 48h 前的旧行。
- 详情页「刷新」按钮 = 强制刷新（绕过缓存），用于核对最新到期时间。
- 导出走 SAF（`ActivityResultContracts.CreateDocument`），**不申请任何存储权限**；分享用 `FileProvider` 把 CSV 写到 `cacheDir/exports/` 再授权给目标应用。
- `AndroidManifest` 仅声明 `INTERNET`、`ACCESS_NETWORK_STATE`。
- 无统计 SDK、无广告、无后台服务。

---

## 8. 已知限制（重要）

1. **WHOIS 限流**：Verisign 等注册局按来源 IP 限速，短时间内大量查询会返回 `LIMIT EXCEEDED` / 429。默认并发 5 已在多数网络可用，被限流时请降到 2–3，并依赖 24h 缓存。
2. **部分 TLD 无 RDAP**：并非所有注册局都提供 RDAP（不少 ccTLD 只有 WHOIS，甚至只有网页查询）。此时只能走 43 端口，或在表内无服务器时明确报「TLD 不支持」。
3. **移动网络可能封锁 43 端口**：运营商常在出口阻断 TCP 43，表现为连接超时/被重置。RDAP 走 HTTPS 不受影响，但需要 WHOIS 才能拿到的注册商 IANA ID 可能缺失，界面会提示 `TIMEOUT`/`SERVER_ERROR`。
4. **WHOIS 文本格式不统一**：解析依赖字段别名（Creation Date / created / Registered on…）。未识别的字段会被忽略而不是猜测；ccTLD 文本差异较大时可能只拿到部分字段。
5. **托管商是推断值**：依据 NS 后缀映射，不等于注册局或官方数据；自建 DNS、白标 NS、停放服务都可能误判或无法识别。
6. **ASN 数据来自第三方**：ip-api 免费版限 45 次/分钟且仅 HTTP；ipinfo 需 token。失败只影响 IP 归属展示。
7. **投诉渠道不一定公开**：部分注册局/注册商不返回 abuse 邮箱，或只提供网页表单；此时界面会明确提示「未获取到」并回退到通用入口，需自行核对注册商官网。ccTLD 不受 ICANN 合同约束，通用入口无效。
8. **隐私保护**：开启 WHOIS 隐私的域名，注册商名称可能仍是代理商，注册人信息不可见属正常。
9. **数据源覆盖有限**：Verisign / PIR / Identity Digital / Google 各自只覆盖部分 TLD，选错后缀会回退 rdap.org 并在详情页提示；`rdap.org` 是公共 bootstrap 服务，偶发不可用时可换自建网关（设置页「自定义 RDAP 入口」）。
10. **域名状态释义基于 ICANN EPP 标准**：注册局自有状态（如 parked、reserved）可能未收录，界面标注「未收录中文释义」而不猜译。
11. **安全扫描的口径有限**：Spamhaus/SURBL 只覆盖黑名单命中的域名（未命中≠安全）；VirusTotal 公共 API 限 4 次/分钟且需自行申请密钥。DNSBL 使用系统解析器，公共 DNS 可能被拒绝（显示「被限流」）。
12. **公开黑名单的时效与体积**：订阅源 12 小时刷新一次，命中存在延迟；Phishing Army 约 3 MB，首次拉取在弱网下可能失败（会显示「查询失败」而不是「安全」）。
13. **外部来源可用性差异**：PhishTank 与 XposedOrNot 实测被 Cloudflare 拦截（403）、ThreatFox 与 MalwareBazaar 无 Auth-Key 返回 401、ContrastAPI 域名无法解析，故均未接入；URLhaus 沿用此前「移除」的决定，不重新接入。
14. **AI 解读需要自备密钥**：模型结论只作辅助，结果里单独标注「AI 解读」，不混入厂商口径；未配置时不调用、不扣配额。
15. **健康体检不缓存**：每次点击都会重新查询与握手；HTTP 探测只取首页响应，TLS 只读首页证书，不覆盖子域与 CDN 边缘节点。
16. **未内置重试队列**：重试是单次即时重试（仅对超时/服务端错误），不做后台排队。

---

## 9. 测试

```bash
./gradlew :app:testDebugUnitTest
```

当前共 117 项单测（含端点协议清洗、模板按域名/IP 拆分、关键字启发式判定、AI 响应解析、IP 校验、综合风险评分、翻译回退、手动补录表单与 IP 解析）。`ParserTest` 覆盖：URL/punycode 归一化、二线后缀识别、WHOIS 文本字段解析、限流与未注册文本识别；`AbuseContactTest` 覆盖：`OrgAbuseEmail` 等多键邮箱解析、专属表单与通用兜底的分离、无命中返回 null；`DataSourceAndStatusTest` 覆盖：数据源按 TLD 命中与回退、自定义入口占位符、状态翻译（含大小写/空格变体与未收录标记）；`SecurityScanTest` 覆盖：DNSBL 命中/拒绝/未命中、订阅源精确与子域匹配、总体结论优先级；`ExtrasTest` 覆盖：Markdown 报告结构、DNSSEC 判定、分享文本中转；`BlocklistParserTest` 覆盖：纯域名 / hosts / CSV 三种格式解析、注释与非法行过滤、子域后缀匹配与条数上限；`EmailAuthAndDiffTest` 覆盖：SPF all 策略、DMARC p 策略、缺失记录、变更字段与状态翻译。网络链路（RDAP/WHOIS/DNS）属于集成行为，建议在真机上用 `adb logcat` 观察 `HttpLoggingInterceptor` 的 BASIC 日志（仅 debug 构建开启）。

---

## 10. 可选扩展建议

1. **WorkManager 后台批量巡检**：把域名列表存 Room，用 `WorkManager` 每日低并发跑一次，到期前 30/7/1 天发通知；配合 `NetworkType.CONNECTED` 约束与指数退避，彻底规避前台限流。
2. **桌面 Widget / 快捷方式**：`Glance` 小组件展示关注域名的到期倒计时与托管商，点击直达详情页；对运维/建站用户比打开 App 更快。
3. **剪贴板与分享入口自动识别**：注册 `ACTION_SEND` / `ACTION_VIEW`（text/plain）与 App Shortcuts，从浏览器「分享网址」直接进入查询；再对剪贴板做域名正则嗅探，一次性把多个链接拆成批量列表。

> 说明：以上为扩展方向，不在当前版本实现范围内。

---

## 11. 常见构建问题

| 现象 | 原因 / 处理 |
| --- | --- |
| `Unsupported class file major version` | Gradle 用了 JDK 8/11；`File → Settings → Build Tools → Gradle → Gradle JDK` 选 17 |
| `Failed to find target with hash string 'android-34'` | SDK Manager 安装 Android 14 (API 34) Platform |
| `Could not resolve androidx.compose...` | 未联网或镜像未同步；确认 `settings.gradle.kts` 里 `google()` 在前 |
| KSP 报版本不匹配 | Kotlin 1.9.24 必须配 KSP `1.9.24-1.0.20`（已在根 `build.gradle.kts` 固定） |
| 43 端口查询始终失败 | 换 Wi-Fi 或代理；RDAP 通道不受影响，属预期降级 |
