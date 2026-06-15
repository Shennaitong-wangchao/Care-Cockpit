# 开源仓库首轮优化清单

更新时间：2026-06-15

## 已补齐

- `LICENSE`：MIT 许可证。
- `CONTRIBUTING.md`：贡献流程、双端检查、隐私和医疗边界要求。
- `CODE_OF_CONDUCT.md`：社区行为准则。
- `SECURITY.md`：安全和隐私漏洞报告方式。
- `SUPPORT.md`：支持边界和真实健康数据保护提示。
- `.github/workflows/`：Android 单测与 debug 构建、iOS 模拟器构建。
- `.github/ISSUE_TEMPLATE/`：Bug、功能建议、隐私/安全/医疗边界模板。
- `.github/pull_request_template.md`：PR 自检项。
- `.github/dependabot.yml`：GitHub Actions 与 Gradle 依赖更新提醒。
- `.gitattributes` / `.gitignore`：统一换行，忽略本地配置、构建产物、签名材料和本地代理状态。

## 开源维护红线

- 默认不联网、不登录、不上传、不做统计。
- 健康数据只读、可选、默认关闭，只落本机。
- 公开 issue/PR 不接收真实个人健康数据、备份文件、电话号码或住址。
- 医疗相关内容只做记录、整理、复查沟通和风险提示，不诊断、不处方、不建议加药/减药/停药。
- 危机场景必须优先指向家人、医生、急救或当地危机干预资源。

## 下一轮建议

- 在 GitHub 仓库页面填写 description、topics、homepage。
- 开启 GitHub Security Advisories、Dependabot alerts、secret scanning。
- 配置 branch protection：要求 PR、Android CI、iOS Build 通过后再合并。
- 首次发布时创建 `v1.0.0` tag 和 GitHub Release，引用 `docs/RELEASE_NOTES_v1.0.md`。
