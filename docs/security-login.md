# 账号与登录安全（模块 19）

增量台账对应条目：

| 编号 | 功能 | 本次落地 |
|---|---|---|
| PM-243 | 修改密码策略、账号有效期与登录白名单 | `/security?action=policy`：策略表单只读取白名单字段；改前/改后写 `pm_security_audit`；密码策略在新增/重置/导入/改密时校验；账号有效期与白名单在登录入口校验 |
| PM-244 | 打印账号开通回执单（含初始密码信封栏） | `/security?action=receipts` 列表、`/security?action=receipt&id=` 打印页；A4 竖版，含初始密码信封栏、经办/复核/领用人签字与盖章位；打印动作留痕 |
| PM-245 | 统计活跃账号数、登录失败率、异地登录次数 | `/security?action=stats`；可按日期范围筛选 |
| PM-246 | 查看登录详情：设备、IP、地点、失败原因与历史会话 | `/security?action=logins` 列表与 `/security?action=loginDetail&id=` 详情；历史会话来自同一账号的成功登录记录 |

## 一、升级

已有库执行一次（可重复执行）：

```bash
mysql -uroot -p --default-character-set=utf8mb4 < sql/upgrade_module19.sql
```

脚本只做加法：

- `pm_user` 增加：`expire_time`、`pwd_update_time`、`last_login_time`、`last_login_ip`、`last_login_location`、`last_login_device`；
  历史账号的 `pwd_update_time` 用 `create_time` 回填，避免密码有效期从空值起算。
- 新建 `pm_security_policy`（单例 `id=1`），默认值与升级前兼容：最小长度 6、无复杂度要求、密码/账号默认不自动过期、白名单为空。
- 新建 `pm_login_log`（登录尝试与会话）、`pm_security_audit`（变更留痕）。

全新安装：`sql/pm.sql` 与 `sql/pm_all.sql` 也已同步包含上述字段和表。`sql/pm_all.sql` 会先删除 `pm` 库，执行前务必确认。

## 二、策略与生效点

### 1. 可改字段白名单

`/security?action=savePolicy` 只读取以下参数，其它参数忽略：

- `passwordMinLength`（6~64）
- `requireUpper` / `requireLower` / `requireDigit` / `requireSpecial`
- `passwordExpireDays`（0~3650，0=永不过期）
- `accountValidDays`（0~3650，0=永久）
- `loginWhitelist`

保存时把旧策略和新策略整体写入 `pm_security_audit`，同时写一条 `pm_log` 操作日志。

### 2. 密码策略

- 复杂度在设置密码时校验：用户管理新增/重置密码、Excel 导入、本人修改密码。历史密码不会被追溯判定非法。
- 密码超过有效期后仍可凭正确密码登录，但会话被标记 `pwdExpired`，`LoginFilter` 只放行 `/security`（改密页）和退出，改密后回到首页。
- 本人改密入口：`/security?action=password`，所有登录角色可用；需要当前密码、两次新密码一致、且新密码不能与当前密码相同。

### 3. 账号有效期

- 账号上单独指定的 `expire_time` 优先，按“当天 23:59:59”到期。
- 未单独指定时，使用“创建时间 + `accountValidDays`”；为 0 表示长期有效。
- 保存策略时如果新策略会让当前登录管理员立即过期，或非空白名单不包含当前管理端 IP，会拦截保存，避免自锁。
- 管理员在“账号有效期”表格中可为单个账号设置/清除到期日；当前管理员不能把自己设到过去。

### 4. 登录白名单

- 空白名单 = 不限制。
- 条目支持：精确 IPv4/IPv6、IPv4 通配（`192.168.1.*`）、IPv4/IPv6 CIDR（`192.168.0.0/24`、`2001:db8::/32`）。
- 每行一个条目，也可用逗号/空格分隔；`#` 之后按注释忽略；最多 200 条。
- 默认只使用 `remoteAddr` 校验，避免伪造 `X-Forwarded-For` 绕过。部署在可信反向代理后面时，可配置：

```properties
pm.trust.proxy=true
```

此时才采信 `X-Forwarded-For`、`X-Real-IP`（取登录 IP）与 `X-Geo-Location`（取登录地点）。

## 三、登录明细与历史会话

- 每次登录尝试（成功/失败）写一条 `pm_login_log`：账号、姓名、时间、IP、地点、设备摘要、浏览器、操作系统、UA、会话 ID、结果、失败原因、是否异地。
- 成功登录后更新 `pm_user` 的最近登录时间/IP/地点/设备；退出时按会话 ID 回填 `logout_time`。
- “异地登录”定义：本次成功登录 IP 与上一次成功登录 IP 不同（首次登录不算）。失败尝试也会按同一口径标记，但统计中的“异地登录次数”只计成功登录。
- 设备摘要由 UA 解析为 `PC/移动端/平板 · 浏览器 · 操作系统`，原始 UA 在详情页保留。
- 地点默认分为：本机、内网、公网（未解析）。未接入外部 IP 地理库；需要真实省市时由可信反向代理通过 `X-Geo-Location` 透传。

## 四、统计口径

- 活跃账号数：统计期内登录成功过的去重 `user_id`（不含不存在的账号）。
- 登录失败率：失败次数 ÷（成功次数 + 失败次数）；页面同时展示“总数 = 成功 + 失败”的勾稽。
- 异地登录次数：统计期内成功登录且 `remote_login=1` 的次数。
- 另展示正常/停用账号数、按当前策略已过期账号数。
- 按天趋势最多展示最近 14 天；按地点、设备 Top10、账号排行和异地登录事件均来自同一张登录明细表。

## 五、账号开通回执

- 路径：管理员侧边栏「账号与登录安全」→「账号回执」→「打印开通回执单」，或安全策略页账号表格中的「打印回执」。
- 内容包括账号基本信息、角色/部门、开通时间、账号有效期、回执编号，以及“初始密码信封栏”。
- 系统只保存 `MD5(盐+密码)` 摘要，无法查看或打印初始密码明文；信封栏由经办人现场填写初始密码后密封。
- 打印动作写入 `pm_security_audit`（`RECEIPT_PRINT`）。

## 六、权限与入口

| 路径 | 权限 | 说明 |
|---|---|---|
| `/security?action=policy` | ADMIN | 安全策略、账号有效期、变更留痕 |
| `/security?action=logins` | ADMIN | 登录明细 |
| `/security?action=loginDetail&id=` | ADMIN | 登录详情与历史会话 |
| `/security?action=stats` | ADMIN | 登录统计 |
| `/security?action=receipts` / `receipt&id=` | ADMIN | 账号回执列表与打印 |
| `/security?action=password` | 所有登录用户 | 本人信息与修改密码 |

菜单：管理员侧边栏「系统 → 账号与登录安全」，其他角色「系统 → 账号安全」。密码过期的用户会被过滤器限制在改密页与退出入口。

## 七、代码位置

- `src/pm/dao/SecurityDao.java`：策略、登录明细/会话、统计、安全留痕、账号有效期。
- `src/pm/util/SecurityUtil.java`：密码策略校验、IP/白名单匹配、UA 设备解析、地点判定。
- `src/pm/web/SecurityServlet.java`：`/security` 全部页面与 POST 动作。
- `web/WEB-INF/security/`：`policy.jsp`、`logins.jsp`、`login_detail.jsp`、`stats.jsp`、`receipts.jsp`、`receipt.jsp`、`password.jsp`、`tabs.jspf`。
- 为接入模块而改动：`AuthServlet`（登录校验与登录明细/退出回填）、`UserDao`（密码策略与有效期校验、记录改密时间）、`LoginFilter`（密码过期强制改密）、`head.jspf`（菜单）、`login.jsp`（错误提示）。

## 八、已知边界

- 小程序账号密码绑定复用 `UserDao.login`，会执行账号/密码有效期校验；但小程序登录记录不写入 `pm_login_log`，不进入 PC 端登录统计。
- 会话超时由容器回收，系统没有监听器回填超时退出时间；详情页对未注销会话显示“未注销”，时长按当前时间估算。
- 未实现登录失败锁定、验证码、会话互斥踢下线、外部 IP 地理库。
- 密码策略与账号有效期不追溯已有密码；如需立即强制全量改密，可把 `passwordExpireDays` 设为较小值并让账号重新登录。
