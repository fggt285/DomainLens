# 贡献指南 / Contributing to DomainLens

感谢你愿意参与。本文说明如何报告问题、提交代码与通过 PR 评审。
Thanks for helping out. This guide covers reporting issues, submitting code and getting a PR merged.

参与本项目即表示你同意遵守 [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md)。
By participating you agree to follow our [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md).

## 许可证与贡献归属 / License and contribution terms

- 项目采用 **Apache License 2.0**（见 [LICENSE](LICENSE)）；使用条款见 [TERMS.md](TERMS.md)，隐私说明见 [PRIVACY.md](PRIVACY.md)。
- 你提交的代码按 **inbound = outbound** 原则，以同一许可证授权给本项目与其他使用者。
- 请只提交你有权提交的代码；引用第三方代码时注明来源与许可证。
- Contributions are licensed under Apache-2.0 (inbound = outbound). Only submit code you have the right to contribute, and attribute third-party code with its license.

## 报告问题 / Reporting a bug

提 Issue 前请先搜索现有 Issue，避免重复。新 Issue 请包含：
Search existing issues first. A good bug report includes:

1. **版本**：设置 → 关于 里的 versionName 与 versionCode（例如 1.8.4 / 12）
2. **环境**：Android 版本、机型、是否 root、网络类型（Wi-Fi / 移动数据 / 代理）
3. **复现步骤**：越具体越好，例如「批量输入 3 个域名 → 打开第二个详情 → 点深度扫描」
4. **预期与实际**：分别写清，不要只写「不能用」
5. **证据**：截图、`adb logcat` 片段、导出的 JSON / Markdown
6. **是否可稳定复现**：偶发问题请说明频率

**提交前务必删除 API key、token、注册人邮箱等敏感信息。**
**Remove API keys, tokens and registrant emails before posting.**

安全漏洞不要走公开 Issue，请按 [SECURITY.md](SECURITY.md) 私下报告。
Security issues must go through [SECURITY.md](SECURITY.md), never a public issue.

## 功能建议 / Feature requests

说明使用场景、你期望的输入输出、以及为什么现有功能不够用。涉及第三方接口的建议，请附上公开文档链接；需要密钥的接口请注明鉴权方式。
Describe the use case, expected input/output, and why current behavior falls short. For third-party APIs, link the public docs and note the auth scheme.

## 开发环境 / Development setup

```bash
# 依赖 / requirements: JDK 17, Android SDK Platform 34
git clone https://github.com/fggt285/DomainLens.git
cd DomainLens
echo "sdk.dir=/path/to/Android/sdk" > local.properties

# 构建 / build
./gradlew :app:assembleDebug

# 单测 / unit tests（提交前必须全绿 / must pass before PR）
./gradlew :app:testDebugUnitTest

# 只编译 Kotlin，快速验证 / fast compile check
./gradlew :app:compileDebugKotlin
```

- 不要提交 `local.properties`、`keystore.properties`、任何 `.jks` 或真实密钥。
- 新增/修改 assets 里的 JSON（`abuse_forms.json`、`data_sources.json`、`hosting_map.json`、`intel_vendors.json`、`report_channels.json`、`scan_vendors.json`、`whois_servers.json`）时，必须保证可被 kotlinx.serialization 解析，并同步更新 `version` / `updatedAt`。
- 运行时覆盖文件（`abuse_forms_override.json`、`hosting_map_override.json`）写在应用私有目录 `filesDir`，不是 assets，别放错位置。
- 新增或升级依赖时，同步更新设置页「开源软件声明」（`ui/screens/OssLicensesScreen.kt`）与 `app/src/main/assets/licenses/` 下的许可证全文。
- 新增网络来源时，先在 Issue 或 PR 描述里给出实测证据（HTTP 状态、返回片段），不接受未经验证的端点。

## 分支与提交 / Branches and commits

- 从 `main` 切分支：`feat/<short-desc>`、`fix/<short-desc>`、`docs/<short-desc>`、`chore/<short-desc>`
- 一个 PR 只做一件事，避免顺手重构无关代码。
- 提交信息建议使用 Conventional Commits：

```text
feat(intel): add per-vendor domain/IP endpoint templates
fix(rdap): fall back to rdap.org when a TLD endpoint is missing
docs: add security policy
```

- 允许中文正文，但标题保留英文类型前缀，便于生成变更记录。
- 涉及行为变化、接口变化或用户可见变化时，在 README「更新记录」里补一条。

## PR 规范 / Pull request checklist

提交前请自查：
Before opening a PR, confirm:

- [ ] `./gradlew :app:testDebugUnitTest` 全绿 / tests pass
- [ ] `./gradlew :app:assembleDebug` 能构建 / debug APK builds
- [ ] 没有提交密钥、keystore、`local.properties` / no secrets, keystores or `local.properties`
- [ ] 没有无关的格式化或重排 / no unrelated reformatting
- [ ] 新增逻辑有单测；纯 UI 改动附截图或录屏 / new logic has unit tests; UI changes include screenshots
- [ ] assets 变更后仍能正常解析 / asset JSON still parses
- [ ] 用户可见文案同时考虑中英文（界面翻译表需补条目）/ user-facing strings consider both languages
- [ ] PR 描述写清「为什么改」而不是只写「改了什么」 / describe *why*, not just *what*

PR 描述模板 / template:

```markdown
## 变更内容 / What changed

## 原因 / Why

## 验证方式 / How verified
- [ ] 单测
- [ ] 真机（机型 / Android 版本）

## 影响面 / Impact
- 是否影响既有结论、缓存、导出格式：
- 是否需要用户在设置页重新配置：
```

## 评审与合并 / Review and merge

- 至少一位维护者 approve；维护者可直接对小幅文档改动合并。
- 默认使用 squash merge，保持 `main` 线性历史。
- 评审关注：正确性、失败路径、是否把「查不到」误判成「安全」、密钥与隐私、i18n 一致性。
- 不合规的 PR 会被要求修改或关闭，理由会写明。

## 翻译与文档 / Translations and docs

界面文案以中文原文为 key，英文在 `ui/i18n/Text.kt` 的翻译表里维护。补充英文时：
- 保持术语一致（registrar / hosting / abuse contact / threat intel）
- 不要改变原有语义，不要删掉限定条件（例如「仅供参考」「不等同于安全」）

## 联系 / Contact

- 一般问题：simplelogin-newsletter.buffoon755@simplelogin.com
- 安全问题：见 [SECURITY.md](SECURITY.md)