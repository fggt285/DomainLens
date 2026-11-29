# 隐私政策 / Privacy Policy

生效日期 / Effective: 2026-11-29 · 适用版本 / Applies to: DomainLens 1.8.5+

**一句话：DomainLens 不收集任何个人身份信息，不做统计埋点，你填的 API Key 只存在你自己的手机上。**
**TL;DR: DomainLens collects no personally identifiable information, ships no analytics, and keeps every API key on your own device.**

## 1. 我们不收集什么 / What we do not collect

- 不收集姓名、邮箱、手机号、账号、设备标识符（IMEI / Android ID / 广告 ID）、位置等任何个人身份信息。
- 不集成任何第三方统计、崩溃上报或广告 SDK（没有友盟、Google Analytics、Firebase Analytics、Crashlytics、Sentry 等）。
- 没有作者控制的服务器，也没有任何“回传”“遥测”“心跳”请求。
- No names, emails, phone numbers, accounts, device identifiers (IMEI / Android ID / AD ID) or location are collected.
- No analytics, crash-reporting or advertising SDK is bundled (no Umeng, Google Analytics, Firebase Analytics, Crashlytics, Sentry, etc.).
- There is no author-operated server, and no telemetry, heartbeat or reporting-back requests.

## 2. API Key 与设置 / API keys and settings

- 你填写的 VirusTotal、威胁情报厂商、AI 模型、ipinfo 等密钥，以及并发数、语言、动态取色等设置，全部保存在应用私有目录的 **DataStore**（`/data/data/com.domainlens.app*/datastore/`）。
- 这些数据不会上传到作者控制的任何服务器，也不写入导出文件、日志或崩溃信息。
- 应用卸载后，这些数据随应用私有目录一并删除；你也可以随时在设置页清空。
- Keys for VirusTotal, threat-intel vendors, AI models and ipinfo, plus settings such as concurrency, language and dynamic color, are stored only in the app-private **DataStore**.
- They are never uploaded to any author-controlled server, and never written into exports, logs or crash reports.
- Uninstalling the app removes them together with the private directory; you can also clear them in Settings at any time.

> 关于“加密/明文”：DataStore 受 Android 应用沙箱保护，其他应用无法读取。当前版本未额外做密钥派生加密，因此**已 root 的设备或能物理接触设备的人可能读到这些值**——这属于设备侧风险，不是网络传输风险。
> On encryption: DataStore is protected by the Android app sandbox and is unreadable by other apps. This version does not add key-derivation encryption on top, so **a rooted device or physical access could expose the values** — a device-side risk, not a transport risk.

## 3. 查询请求发往哪里 / Where your queries go

域名、IP 与 URL 查询**直接从你的设备**发往你启用或配置的第三方服务，不经过作者中转：

- RDAP：`rdap.org` 或你选择/自填的注册局 RDAP 端点
- WHOIS：注册局 43 端口（明文 TCP，这是协议本身的限制）
- DNS：系统解析器，以及 Spamhaus / SURBL 等 DNSBL 域名
- 公开黑名单订阅源（Phishing Army 等）
- VirusTotal、五家威胁情报厂商、crt.sh、OTX（仅在你配置密钥或启用后）
- AI 解读（仅在你配置端点与密钥并勾选后，会把**各来源结论摘要**发给该端点）
- 你点击打开的举报/查询入口（浏览器直接访问对应网站）

这些第三方会按其自身隐私政策记录你的 IP 与查询内容，**这部分不在本应用控制范围内**。
Domain, IP and URL lookups go **directly from your device** to the third-party services you enable or configure; nothing is relayed through the author. Those services log your IP and query content under their own privacy policies, which is outside this app's control.

## 4. 本机数据 / Data on your device

- 查询结果缓存：Room 数据库，默认 24 小时，可在设置页清空。
- 自定义映射表、手动补充的投诉表单、扫描结果：应用私有目录，可随时删除。
- 导出文件：由你选择保存位置，应用不会自动外发。
- Query cache lives in a Room database for 24 hours by default and can be cleared in Settings.
- Custom maps, manually added abuse forms and scan results live in the app-private directory and can be deleted at any time.
- Export files are written wherever you choose; the app never sends them anywhere by itself.

## 5. 权限 / Permissions

- `INTERNET`：发起查询。
- 应用不申请通讯录、短信、位置、相机、存储读取等权限；导出走系统文件选择器（SAF），因此不需要存储权限。
- `INTERNET` only, for lookups. No contacts, SMS, location, camera or storage-read permissions; exports use the system file picker (SAF), so no storage permission is required.

## 6. 未成年人 / Children

本应用面向域名与安全运维场景，不面向儿童设计，也不会有意收集儿童信息。
The app targets domain and security operations; it is not directed to children and does not knowingly collect their data.

## 7. 变更与联系 / Changes and contact

- 本政策更新会随版本发布并修改「生效日期」，重大变更会在 README 更新记录里说明。
- 隐私相关问题：**simplelogin-newsletter.buffoon755@simplelogin.com**
- 安全漏洞：请按 [SECURITY.md](SECURITY.md) 私下报告，不要公开 Issue。
- Policy updates ship with releases and bump the effective date; material changes are noted in the README changelog.
- Privacy questions: **simplelogin-newsletter.buffoon755@simplelogin.com**
- Security issues: follow [SECURITY.md](SECURITY.md); never open a public issue.