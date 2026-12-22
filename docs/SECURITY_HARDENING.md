# 上线版网络安全防御（Live Security Playbook）

面向 **https://smart-campus-secondhand-production.up.railway.app** 的在线系统。按「边缘 → 应用 →
账号 → 监控 → 应急」五层组织：每层写清**已实现什么、还差什么、怎么验证**。

> 结论先说：应用层已有加固（CSP/HSTS、拒绝默认放行、限流、CSRF 兜底、上传配额、封禁与审计）；
> **边缘 WAF / DDoS 清洗、管理员 MFA、集中日志告警** 仍需运维动作，本文给出可直接执行的步骤。

## 0. 威胁模型（这个系统实际会遇到什么）

| 威胁 | 现实场景 | 主要防线 |
| --- | --- | --- |
| 撞库 / 暴力破解 | 用泄露的学号+弱密码批量登录 | 账号锁定（5 次/10 分钟）+ **IP 限流 10 次/分钟** + 登录换新会话 |
| 验证码邮件轰炸 | 脚本刷 `/api/auth/verification-code` 消耗 Brevo 配额 | 每邮箱每日上限 + 冷却 + **IP 限流 5 次/10 分钟** |
| 拖库 / 遍历抓取 | 爬全部商品与卖家信息 | 搜索限流 180/分钟、分页上限 60、公开字段不含学号/邮箱 |
| 刷单 / 垃圾信息 | 批量注册、批量发布、假举报 | 校园邮箱验证、每日上传配额、举报队列、封禁 |
| CSRF | 诱导已登录用户提交表单 | `SameSite=Lax` + **仅接受 JSON** + **Origin 校验** |
| XSS | 商品标题/描述注入脚本 | 前端转义 + 严格 CSP（无 inline script、无外部 CDN） |
| 上传滥用 | 传超大图/非图片/压缩炸弹 | 5 MB、类型白名单、重编码剥离 EXIF、每日 30 张 |
| 管理员账号被接管 | 拿到管理员会话 | 白名单判定、审计日志、不可自封/封管理员、**建议 MFA + IP 白名单** |
| DDoS / 慢连接 | 打满 Railway 实例 | **Cloudflare 代理 + 速率规则 + Bot Fight**、Railway 资源上限 |
| 供应链 | 依赖 CVE | Dependabot 告警、锁定版本、镜像重建 |
| 数据泄露 | 库被导出 / 日志带个人信息 | 库不公网、日志不打码值、最小化字段、删除级联 |

## 1. 应用层（已实现，随代码生效）

| 控制 | 实现 | 验证 |
| --- | --- | --- |
| 安全响应头 | `SecurityHeadersFilter`：CSP、HSTS(1y, includeSubDomains)、X-Frame-Options DENY、nosniff、Referrer-Policy same-origin、Permissions-Policy | `curl -sI $BASE/ \| grep -i 'content-security\|strict-transport'` |
| 会话 | `HttpOnly` + `Secure`(prod) + `SameSite=Lax`；登录/注册**先销毁旧会话再建新会话**（防固定攻击） | 登录后 `Set-Cookie` 带 `HttpOnly; Secure; SameSite=Lax` |
| 授权 | `AuthInterceptor` 默认拒绝，仅显式公共读放行；管理接口 403 | 匿名 `GET /api/admin/audit` → 401；非管理员 → 403 |
| 限流 | `RateLimitFilter`：登录 10/分、验证码 5/10 分、注册 5/10 分、上传 20/时、管理 60/分、搜索 180/分、写 120/分、读 600/分，按 IP | 连续 11 次登录 → 第 11 次 `429` + `Retry-After` |
| CSRF 兜底 | `RequestGuardFilter`：写操作必须 `application/json`（上传例外 multipart），`Origin/Referer` 必须同源 | 表单 POST → `415`；跨站 JSON → `403` |
| 上传 | 类型白名单 + 5 MB + 1200px 重编码（剥离 EXIF/GPS）+ 每人每日 30 张 | 第 31 张 → `429` |
| 登录保护 | BCrypt、5 次失败锁 10 分钟、登录提示不区分「账号不存在/密码错」 | 错 5 次 → 锁定提示含剩余分钟 |
| 审核 | 管理员白名单（`ADMIN_STUDENT_NUMBERS`）、隐藏/恢复、封禁可限时、**审计日志** | 管理后台「审计日志」标签 |
| 错误处理 | prod 不返回堆栈（`include-message: never`） | 触发 500 时不泄露内部信息 |
| 数据库 | Railway 私有网络、无公网 TCP 代理 | Railway 控制台确认无公共数据库端点 |

可调开关（环境变量）：`RATE_LIMIT_ENABLED`、`RATE_LIMIT_LOGIN_MULTIPLIER`、`CSRF_GUARD_ENABLED`、
`TRUST_PROXY`、`ALLOWED_ORIGINS`、`UPLOAD_DAILY_LIMIT`。

> ⚠️ 限流计数在**单实例内存**里，够当前部署用；一旦 Railway 水平扩容或多副本，必须换 Redis/
> 网关级限流，否则每个副本各算一份。

## 2. 边缘层（需要你在控制台做，30–60 分钟）

这是上线版**性价比最高**的一步：让流量先过 Cloudflare，再进 Railway。

1. **接入 Cloudflare（免费版即可起步）**
   - 域名 NS 指向 Cloudflare；`A/CNAME` 指向 Railway 提供的域名；开启橙色云（Proxied）。
   - SSL/TLS 模式 `Full (strict)`，最低 TLS 1.2（建议 1.3），开启 Always Use HTTPS、HSTS。
2. **WAF**
   - 开启 Managed Rules（Cloudflare OWASP Core Ruleset），动作先 `Log` 观察 24h 再切 `Block`。
   - 自定义规则：`/api/auth/*` 与 `/api/images*` 命中即挑战（Managed Challenge）。
3. **速率限制（补应用层之外的兜底）**
   - `http.request.uri.path matches "^/api/"` → 100 次/分钟/IP → Block 1 分钟。
   - `http.request.uri.path eq "/api/auth/login"` → 10 次/分钟/IP → Managed Challenge。
4. **Bot / 爬虫**
   - Bot Fight Mode 开；对 `/api/search` 的异常 UA 或空 UA 直接挑战。
5. **隐藏源站**
   - 自定义域名走 Cloudflare 后，**不要公开 `*.railway.app` 地址**；如需彻底隔离，用
     Cloudflare Tunnel（cloudflared）把 Railway 服务放到隧道后，源站只接受隧道流量。
6. **Railway 侧**
   - 只暴露 Web 端口；数据库仅内网；环境变量保存密钥（不入库、不入 Git）。
   - 设置实例上限与健康检查，避免被打满时拖垮数据库连接池。

> ⚠️ 若源站 `railway.app` 仍可直连，攻击者可绕过 Cloudflare 直打并伪造 `X-Forwarded-For` 规避按 IP
> 限流。要么只通过隧道暴露，要么在 Railway 前置固定 IP 白名单（企业版特性）。

## 3. 账号与管理员

| 项 | 现状 | 建议 |
| --- | --- | --- |
| 密码强度 | 至少 8 位、含字母与数字 | 加常见弱密码黑名单（如 `Password1`） |
| 管理入口 | 学号白名单，菜单可见 | **管理员开 TOTP 二次验证**；或限制 `/api/admin/**` 仅校园/VPN 出口 IP |
| 管理员数量 | 目前 1 个（在 `ADMIN_STUDENT_NUMBERS` 中配置） | 至少 2 个，避免单点；用不同邮箱 |
| 权限回收 | 改环境变量即刻生效 | 定期复核名单；离职/换人即改 |
| 审计 | 隐藏/恢复/删除/封禁/举报处理全记录 | 每月导出审计，保留 ≥6 个月 |

## 4. 监控与检测（做起来只要 1 小时，出事时救命）

1. **可用性**：Cloudflare Health Check 或 UptimeRobot 打 `/api/meta`（200 即健康），1–5 分钟一次，异常发邮件/微信。
2. **错误率**：Railway 日志过滤 `ERROR`/`5xx`；阈值告警（如 5 分钟内 >20 条）。
3. **攻击迹象**：日志里 `429`、`Blocked ... unexpected origin`、`Rate limit hit` 突增 → 说明正被扫。
4. **登录异常**：短时间内同一 IP 多次 `Invalid credential`（限流日志已带 IP）。
5. **依赖漏洞**：开启 GitHub Dependabot alerts（本仓库已加 `dependabot.yml`），每周看一次。
6. **数据量异常**：`listing_images` 体积、`users` 增速突增 → 疑似刷量。

> 日志里不要打印验证码、密码、完整邮箱。当前 prod 用 Brevo 发信，验证码只写进邮件，不写应用日志
> （`LoggingVerificationSender` 仅在非 prod profile 生效）。

## 5. 备份与恢复

- Railway MySQL 每日备份（或 `mysqldump` 定时到对象存储），保留 ≥7 天。
- **每季度做一次恢复演练**：新库导入 → 启动 → 抽查账号能登录、商品能搜到。
- 目标：RPO ≤ 24h，RTO ≤ 2h（课程项目可接受）。

## 6. 事件响应（按顺序执行）

1. **确认**：看 429/401/500 曲线、异常账号、异常商品；截图留证。
2. **止血**
   - Cloudflare：对该 IP/国家/ASN 加 Block；或临时开 Under Attack Mode。
   - 应用：封禁账号（后台，带原因）、隐藏/删除问题商品。
   - 密钥：怀疑泄露时立刻轮换 `DB_PASSWORD`、`BREVO_API_KEY`，并重启服务。
   - 极端情况：关注册（`ALLOWED_ORIGINS`/上线前开关）或整站维护页。
3. **取证**：导出 `moderation_actions`、Railway 访问日志（含 XFF）、受影响账号/商品清单。
4. **修复**：补规则（限流阈值、白名单）、补测试。
5. **通知**：涉及个人数据泄露时按澳门第 8/2005 号法律评估是否需通知 GPDP 与当事人；
   内部记录时间线。
6. **复盘**：24h 内写清「怎么进的、影响多少、改了什么、如何验证」。

## 7. 上线前/例行检查清单

```bash
# 一键检查（响应头 / 限流 / CSRF / 管理接口）
BASE_URL=https://smart-campus-secondhand-production.up.railway.app tools/security/smoke-check.sh
```

- [ ] 响应头含 CSP、HSTS、X-Frame-Options、nosniff、Referrer-Policy、Permissions-Policy
- [ ] 20 次错误登录出现 `429` 且带 `Retry-After`
- [ ] 表单式 POST 返回 `415`；跨站 `Origin` 返回 `403`
- [ ] 匿名访问 `/api/admin/*` 返回 `401`，普通用户返回 `403`
- [ ] `/api/images/{id}` 公开可读且返回 `X-Content-Type-Options: nosniff`
- [ ] 会话 Cookie 含 `HttpOnly`、`Secure`、`SameSite=Lax`
- [ ] Cloudflare WAF 规则为 Block（先 Log 观察过）
- [ ] Uptime 告警与日志告警已配置并测试过一条
- [ ] 数据库备份已开启，且做过一次恢复演练
- [ ] `ADMIN_STUDENT_NUMBERS` 与实际管理员一致，且 ≥2 人
- [ ] Dependabot 告警为 0 或已评估

## 8. 仍然存在的风险（如实列出）

1. **按 IP 限流可被源站直连 + 伪造 XFF 绕过**，除非隐藏源站/加隧道（见 §2.5）。
2. **无 MFA**：管理员账号一旦密码泄露即失守。
3. **单实例内存限流**：扩容后失效，需网关或 Redis。
4. **账号锁定可被用来骚扰**：对已知学号连续错 5 次可锁 10 分钟；限流已降低频率，仍可造成短时不便。
5. **无 WAF 的 0day 语义防护**：CSP 能挡大部分 XSS，但业务逻辑漏洞需代码评审与测试覆盖。
6. **上传内容不做人工审核**：依赖举报队列与管理员处置，图片本身未做 NSFW/恶意内容识别。
7. **无完整 IDS/流量审计**：只有应用日志，Railway 侧访问日志保留期有限。
