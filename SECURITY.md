# 安全策略 / Security Policy

## 支持版本 / Supported versions

| 版本 / Version | 是否支持 / Supported |
| --- | --- |
| 1.8.5+ | 是 / Yes |
| 1.8.4 及更早 / 1.8.4 and earlier | 否 / No |

只在最新发布版本上修复安全问题。使用旧版本时请先升级再报告。
Security fixes land on the latest release only. Please upgrade before reporting.

## 报告漏洞 / Reporting a vulnerability

**请不要在公开 Issue、讨论区或社交媒体上披露安全问题。**
**Please do not disclose security issues in public issues, discussions or social media.**

### 首选：GitHub 私有漏洞报告 / Preferred: GitHub private vulnerability reporting

1. 打开仓库 <https://github.com/fggt285/DomainLens> → **Security** 标签 / open the repository → **Security** tab
2. 进入 **Advisories** → 点击 **Report a vulnerability** / go to **Advisories** → **Report a vulnerability**
3. 填写受影响的版本、复现步骤与影响判断；内容只在私密 advisory 中可见，维护者会在这里与你沟通、修复并发布公告 / describe affected versions, reproduction and impact; the draft stays private between you and the maintainers until an advisory is published

> 私有报告依赖仓库开启 **Private vulnerability reporting**（Settings → Security）；若该入口在你的账号下不可见，或不便使用 GitHub，请走下面的备用邮箱。
> Private vulnerability reporting must be enabled in repository Settings → Security. If it is not enabled yet, or you cannot use GitHub, use the backup email below.

### 备用：邮箱 / Backup: email

- 邮箱 / Email：**simplelogin-newsletter.buffoon755@simplelogin.com**
- 邮件标题建议 / Suggested subject：`[SECURITY] DomainLens <一句话摘要>`
- 如条件允许，请使用加密邮件或先发一封不含细节的邮件询问交换方式 /
  If possible, encrypt the report or send a detail-free email first to agree on a channel.

### 请附上 / Please include

1. 受影响的版本（设置 → 关于 里的 versionName 与 versionCode）/ affected version (Settings → About)
2. Android 版本、机型、是否 root / Android version, device model, rooted or not
3. 复现步骤与最小样本（可用占位域名替代真实目标）/ reproduction steps and a minimal sample
4. 影响判断（信息泄露、任意文件写入、密钥外泄等）/ impact assessment
5. 相关日志（**务必删除 API key、邮箱、查询记录等敏感信息**）/ logs with secrets removed

### 处理时限 / What to expect

| 阶段 / Stage | 目标 / Target |
| --- | --- |
| 确认收到 / Acknowledgement | 3 个工作日内 / within 3 business days |
| 初步研判 / Triage | 7 个工作日内 / within 7 business days |
| 修复或缓解 / Fix or mitigation | 30 天内，复杂问题会同步进度 / within 30 days, with progress updates |
| 公开说明 / Disclosure | 修复发布后协商公开，默认致谢报告者 / coordinated after release, credit by default |

## 范围 / Scope

**属于安全问题的例子 / In scope**

- API key、token 泄露到日志、导出文件、崩溃信息或网络请求之外的地方 / secrets leaking into logs, exports, crash reports or unintended requests
- 通过导入的映射表、端点模板或自定义 URL 触发任意文件读写、路径穿越 / arbitrary file read/write or path traversal via imported maps, endpoint templates or custom URLs
- 非 http/https scheme 未被拦截，导致本地文件被打开 / missing scheme checks allowing local file access
- 明文传输密钥、证书校验被关闭、可被中间人利用的链路 / plaintext secrets, disabled certificate validation, MITM-prone channels
- 导出的组件、Intent 处理、分享入口可被第三方应用利用 / exported components, intent handling or share entry points exploitable by other apps
- 依赖库中存在已公开的可利用漏洞 / known exploitable vulnerabilities in dependencies

**不属于安全问题的例子 / Out of scope**

- 第三方服务（RDAP、WHOIS、DNSBL、VirusTotal、威胁情报厂商、AI 服务）的可用性、限流与数据准确性 / availability, rate limits or data accuracy of third-party services
- 注册局未公开注册人信息、域名状态翻译与官方口径不一致 / registries withholding registrant data, or status glosses differing from registry wording
- 需要物理接触设备、已 root 设备或恶意系统应用配合的攻击 / attacks requiring physical access, a rooted device or a malicious system app
- 钓鱼站点自身的判定争议（本应用的结论仅供参考，不作为唯一依据）/ disputes about a domain's reputation verdicts
- 拒绝服务、暴力扫描、社会工程 / DoS, brute force, social engineering

## 安全设计说明 / Security design notes

- 所有第三方密钥只保存在本机 DataStore，不写入代码、assets 或导出文件 / keys stay in local DataStore, never in code, assets or exports
- 应用不代用户提交任何举报，举报入口只做浏览器跳转 / the app never submits reports on your behalf; report channels only open the browser
- 端点模板与自定义 URL 只允许 http/https，其他 scheme 一律拒绝 / endpoint templates and custom URLs accept http/https only
- 单个厂商失败、限流或返回异常不会中断整体查询，也不会被当成「安全」/ a failing vendor never blocks the query and never becomes a "safe" verdict

## 致谢 / Acknowledgements

负责任披露的报告者会在修复说明中致谢（除非要求匿名）。
Responsible reporters are credited in the fix notes unless anonymity is requested.