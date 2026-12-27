# 项目管理系统（ProjectManagementSystem）· 可运行骨架

由原 **档案管理系统** 代码框架重构而来：同样的 **Servlet 6 + JSP + 原生 JDBC + session/filter 登录**，业务换成项目管理。
配套文档：`项目管理系统-需求规格说明书（V1.0）.docx`、`项目管理系统-功能清单台账.xlsx`（PM-001～PM-123）。

> 定位：**可运行骨架**。把“登录 → 项目 → 任务 → 周报 → 审批 → 统计”的主线跑通，其余模块可按同一模式复制。

---

## 一、技术栈

| 项 | 版本 / 说明 |
|---|---|
| JDK | 17 |
| Web 容器 | Tomcat 10.1（Servlet 6，`jakarta.servlet.*`） |
| 页面 | JSP + 手写 CSS（`web/assets/css/app.css`），无前端构建；统计图表由服务端生成内联 SVG，不引入图表库 |
| 数据访问 | 原生 JDBC + 拼接 SQL（课程框架风格） |
| 数据库 | MySQL 8.0，库名 `pm`，表前缀 `pm_`，utf8mb4 |
| 密码 | 随机盐 + MD5(盐+密码)，`pm.util.PasswordUtil` |
| 上传 | `Part` API，单文件 ≤200MB，落盘目录可配置 |

## 二、已实现模块（对应 SRS 条目）

| 模块 | 功能 | 主要条目 |
|---|---|---|
| 登录 / 角色 | 登录、退出、4 角色（ADMIN/PM/MEMBER/VIEWER）、按角色菜单 | PM-098～PM-111 |
| 首页概览 | 可见项目数、我的待办、待我审批、未缴罚款、项目状态图、逾期任务 | PM-096 等 |
| 项目 | 建档（编号自动）、编辑、状态流转、归档、删除、成员管理、组合查询 + 自定义排序 + 分页、详情 | PM-001～PM-013 |
| 任务 | 创建、WBS 父子任务、负责人、优先级、状态/进度、父任务进度自动汇总、组合查询、进度快更 | PM-014～PM-029 |
| 周报 | 填写（含附件）、文件名规范化 `项目编号-YYYYWW-姓名-周报`、附件下载自动命名 `{日期}-{第X周周报}-{汇报人}`、提交/撤回/退回后重提、评语评分（退回必填理由）、四种条件查询 + 六维排序、工时合计、未交名单标识、清单/未交名单/单份 Excel 导出（单份另含 Word 版）、打印视图、本周累计完成度填报（0~100，提交时必填）、提交统计与近 6 周趋势、项目完成度（期中评估）+ 完成度周次趋势图、一键催交 + 每周五 18:00 定时提醒（站内 + 企业微信双通道） | PM-030～PM-038 |
| 站内提醒 | 周报催交提醒汇总，支持未读计数、标记已读、一键跳转处理 | 支撑 PM-038 |
| 文档 | 上传（类型白名单）、下载、删除、按项目/关键词查询、同名自动版本号 | PM-039～PM-048 |
| 公告 | 发布（全员/项目）、签收、签收人数、删除、查询 | PM-049～PM-055 |
| 会议 | 会议建档/编辑/详情、回执（参加/请假）、附件、取消、纪要编写、打印与打印列表、Excel 导出、会后待办同步 | PM-056～PM-062 |
| 讨论区 | 按项目发帖、回复、查看 | — |
| 待办 | 个人待办增改查、标记完成 | — |
| 审批 | 任务延期申请（新截止日 + 原因）、待我审批、通过/驳回（通过后自动改任务截止日） | PM-080～PM-087 |
| 罚款 | 按超期天数 ×100 元生成罚款单、模拟微信支付、台账 | PM-084～PM-087 |
| 资产 | 台账登记/编辑、状态变更、领用申请与审批、归还登记、库存预警、CSV 导出与打印 | PM-063～PM-067 |
| 合同 | 台账建档/编辑、付款计划、登记付款、变更（版本递增）、归档/作废、到期提醒、CSV 导出与打印 | PM-068～PM-072 |
| 统计 | 项目/任务/周报状态分布、任务完成率、预算、未缴罚款、近 6 个月新增项目 | PM-088～PM-097 |
| 用户 | 增删改查、启停、重置密码（ADMIN） | PM-098～PM-099 |
| 账号与登录安全 | 密码策略/账号有效期/登录白名单（可改字段白名单 + 留痕）、登录明细（设备、IP、地点、失败原因、历史会话）、登录统计（活跃账号数、登录失败率、异地登录次数）、账号开通回执单（含初始密码信封栏）、本人修改密码与密码过期强制改密 | PM-243～PM-246 |
| 数据权限 | 角色×维度行级规则（部门/区域/本人/自定义项目）、可见/脱敏字段、生效时段、授权矩阵导入（冲突行标红）、权限清单导出、权限授予通知书打印、角色平均可见项目/越权拦截统计、用户可见数据试算 | PM-247～PM-253 |
| 日志 | 登录、增删改、提交、审批、上传下载、支付留痕，可按动作/关键词筛 | PM-104 |
| 第三方接口 | `GET /api/projects?status=&type=`、`GET /api/projects/{id}`、`DELETE /api/projects/{id}`，Bearer Token | PM-109 |

**尚未实现（下一步按 SRS 补）**：甘特图（PM-024）、个人/团队驾驶舱（PM-096/097 的图形化版本）、真实微信支付（当前为模拟）、气象采集、备份恢复、字典配置。

小程序端已具备登录、项目、任务、周报、审批、罚款、公告、消息与个人中心页面，接口说明见 `docs/mp-api.md`。

## 三、目录结构

```
ProjectManagementSystem
├─ sql/
│  ├─ pm.sql                       建库建表 + 演示数据（4 账号、5 项目、10 任务、5 周报）
│  ├─ pm_v2_weekly.sql             增量：周报附件与审核字段、站内提醒表
│  ├─ upgrade_weekly_progress.sql  增量：周报「本周累计完成度」列 + 联合索引（幂等）
│  ├─ upgrade_asset_contract.sql   增量：资产与合同建表 + 幂等演示数据
│  ├─ upgrade_module19.sql         增量：模块 19 安全策略/登录明细/安全留痕表 + 用户安全字段
│  ├─ upgrade_module20.sql         增量：模块 20 数据权限规则/字段/留痕/拦截表 + 项目区域字段
│  └─ upgrade_*.sql                其余按模块的增量脚本，均可重复执行
├─ src/pm/
│  ├─ dao/                        Db / UserDao / ProjectDao / TaskDao / TaskCommentDao / TaskDependencyDao /
│  │                              WeeklyDao / DocDao / NoticeDao / MeetingDao / MeetingMinuteDao / DiscussionDao /
│  │                              TodoDao / ApprovalDao / FineDao / AssetDao / ContractDao / StatDao / LogDao / RemindDao /
│  │                              DataScopeDao
│  ├─ filter/LoginFilter.java     未登录跳登录页；/api/* 交 ApiServlet 校验 Token
│  ├─ util/PasswordUtil.java      盐 + MD5
│  ├─ util/DataScopeUtil.java     数据权限维度/字段/日期/脱敏辅助
│  ├─ util/WeeklyRemindJob.java   周报催交定时任务（每周五 18:00，-Dpm.remind.enabled=false 可关）
│  └─ web/                        Auth / Project / Task / Weekly / Doc / Notice / Meeting / Discussion / Todo /
│                                 Approval / Fine / Asset / Contract / Stat / User / Log / Remind / Api / Attachment / DataScope
├─ web/
│  ├─ login.jsp  index.jsp  home/index.jsp
│  ├─ WEB-INF/security/            模块 19 页面（策略、登录明细、统计、账号回执、修改密码）
│  ├─ WEB-INF/datascope/           模块 20 页面（规则、导入、统计、试算、项目区域、授予通知书）
│  ├─ project/  task/  weekly/  doc/  notice/  meeting/  discussion/  todo/
│  ├─ approval/  fine/  asset/  contract/  stat/  user/  log/  remind/
│  ├─ WEB-INF/web.xml             过滤器 + 17 个 Servlet 映射 + listener + multipart
│  ├─ WEB-INF/inc/head.jspf       公共头（菜单按角色 + 标签辅助方法 + 未读提醒计数）
│  ├─ WEB-INF/inc/asset-contract.jspf  资产与合同页面专用文案助手（独立增量，不改公共头）
│  ├─ WEB-INF/inc/foot.jspf       公共尾
│  ├─ WEB-INF/classes/pm/         已编译 class（手工部署用；IDEA 会覆盖）
│  └─ assets/css/app.css
├─ miniprogram/                   微信小程序端（登录/项目/任务/周报/审批/罚款/公告/消息/我的）
├─ docs/
│  ├─ asset-contract.md           资产与合同模块增量接入说明
│  ├─ security-login.md           账号与登录安全模块（模块 19）说明
│  ├─ data-scope.md               数据权限与行级过滤模块（模块 20）说明
│  └─ mp-api.md                   小程序接口说明
└─ 项目管理系统-需求规格说明书（V1.0）.docx
   项目管理系统-功能清单台账.xlsx
   项目管理系统-功能清单.docx
```

## 四、跑起来（三步）

### 1. 建库

```sql
-- 用 Navicat / 命令行都行
create database pm default charset utf8mb4 collate utf8mb4_general_ci;
```

然后执行 `sql/pm.sql`（会重建 `pm_*` 表并写入演示数据）。

**已有库升级**：若库里已有业务数据，不要重跑 `pm.sql`，改执行增量脚本：

```bash
mysql -uroot -p --default-character-set=utf8mb4 < sql/pm_v2_weekly.sql
```

它只做两件事：给 `pm_weekly` 补附件与审核字段、新建站内提醒表；不删除任何既有记录。

**启用项目完成度（期中评估）**：再执行（幂等，可重复执行）：

```bash
mysql -uroot -p --default-character-set=utf8mb4 < sql/upgrade_weekly_progress.sql
```

给 `pm_weekly` 增加 `progress DECIMAL(5,2)`（本周累计完成度，0~100）与 `idx_weekly_progress` 联合索引。
该脚本首行是 `USE pm;`，若库名不同（例如本地演示库 `pm_local`）请先改这一行，否则会加到另一个库上。

**启用资产与合同模块**：再执行增量脚本（建表 + 幂等演示数据，可重复执行）：

```bash
mysql -uroot -p --default-character-set=utf8mb4 < sql/upgrade_asset_contract.sql
```

两个 Servlet 用 `@WebServlet` 注解注册（`/asset`、`/contract`），无需改 `web.xml`；
侧边栏「工作区」已加入「资产与合同」入口（复用 `head.jspf` 的 `active` 高亮），进入后为资产台账，页内可切换至合同台账；也可直接访问 `/asset?action=list` 与 `/contract?action=list`，
详见 `docs/asset-contract.md`。

**启用账号与登录安全（模块 19，PM-243～PM-246）**：再执行增量脚本（幂等，可重复执行）：

```bash
mysql -uroot -p --default-character-set=utf8mb4 < sql/upgrade_module19.sql
```

它给 `pm_user` 增加账号有效期、最近改密时间、最近登录信息列，新建 `pm_security_policy`（安全策略单例）、
`pm_login_log`（登录明细与会话）、`pm_security_audit`（变更留痕）三张表，并把默认策略初始化为与升级前兼容
（最小长度 6、无复杂度要求、密码/账号默认不自动过期、登录白名单为空）。已有数据不删除；若库名不是 `pm`，先改脚本首行 `USE`。
`SecurityServlet` 用 `@WebServlet("/security")` 注册，无需改 `web.xml`；管理员侧边栏「系统」下出现「账号与登录安全」，
其他角色显示「账号安全」。登录入口、用户新增/改密/导入会把密码策略与账号有效期真正落到校验上，
策略、白名单、账号有效期、改密与回执打印都会写入安全留痕。详见 `docs/security-login.md`。

**启用数据权限与行级过滤（模块 20，PM-247～PM-253）**：再执行增量脚本（幂等，可重复执行）：

```bash
mysql -uroot -p --default-character-set=utf8mb4 < sql/upgrade_module20.sql
```

它给 `pm_project` 增加项目区域 `region_name` 列和索引，新建 `pm_data_scope`（角色×维度规则）、
`pm_data_scope_field`（可见/脱敏字段）、`pm_data_scope_log`（变更留痕）、`pm_data_scope_intercept`（越权拦截记录）。
默认不写入任何授权规则，未配置规则的角色继续沿用原有口径（管理员看全部，其他角色看负责人/成员项目）。
`DataScopeServlet` 用 `@WebServlet("/datascope")` 注册，无需改 `web.xml`；管理员侧边栏「系统」下出现「数据权限」。
行级过滤通过 `ProjectDao.scope` 统一生效，项目、任务、周报、文档、公告等使用该范围的查询会一起过滤；
直接访问不可见项目会在 `ProjectDao.canView/canManage` 被拒绝并写入越权拦截记录。详见 `docs/data-scope.md`。

### 2. 数据库连接（推荐用配置文件，别用 -D 参数）

配置写在 **`src/pm-local.properties`**（构建后进 `WEB-INF/classes`，随应用一起加载），无需改代码：

```properties
pm.db.url=jdbc:mysql://localhost:3306/pm?useUnicode=true&characterEncoding=UTF-8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true
pm.db.user=root
pm.db.password=你的密码
pm.upload.dir=D:/pm-upload
pm.api.token=pm-demo-token
#pm.wechat.webhook=https://qyapi.weixin.qq.com/cgi-bin/webhook/send?key=你的key
# 只有部署在可信反向代理后面才开启；开启后采信 X-Forwarded-For / X-Real-IP / X-Geo-Location
#pm.trust.proxy=true
```

取值优先级：`-D` 参数 ＞ 环境变量（`PM_DB_PASSWORD` 等）＞ `pm-local.properties` ＞ 代码默认值。

其他存放位置也会被自动找到（前面找不到才看后面）：
`-Dpm.config=路径` → `${catalina.base}/conf/` → 用户主目录 → 运行目录。

注意：连接串里有 `&`，不要写进 Windows 命令行、`.bat` 或 IDEA 的 VM options，
cmd 会把 `&` 当命令分隔符拆开，报一堆 `'characterEncoding' 不是内部或外部命令`。
命令行只留 `-Dfile.encoding=UTF-8`，其他参数都写进这个文件。

微信通道（企业微信群机器人）不配也能用，只是提醒列表里会标「未配置」，不会假装发送成功。

### 3. IDEA 配置

1. `Project Structure → SDK` 选 JDK 17；
2. `web/WEB-INF/lib/*.jar` 全部 `Add as Library`；
3. `Run → Edit Configurations → Tomcat Server → Local`，Deployment 加 **Artifact: war exploded**，
   **Application context 填 `/pm`**；
4. **VM options 只留** `-Dfile.encoding=UTF-8`（数据库账号密码交给 `pm-local.properties`，
   不要往这里粘带 `&` 的连接串）；
5. 启动后访问 `http://localhost:9999/pm/`（端口以本机 Tomcat `server.xml` 为准）。

> 手工部署：把 `web` 目录作为 docBase，在 `Tomcat/conf/Catalina/localhost/` 下建 `pm.xml`：
> ```xml
> <Context docBase="D:/apps/pm" path="/pm" reloadable="false" />
> ```
> 并带上 `web/WEB-INF/classes` 与 `web/WEB-INF/lib`。

## 五、演示账号（密码都是 `123456`）

| 账号 | 角色 | 能做什么 |
|---|---|---|
| `admin` | 系统管理员 | 全部数据、用户管理、日志、生成罚款 |
| `pm` | 项目经理 | 本人负责的项目、任务分配、审批、周报审核、罚款 |
| `member` | 项目成员 | 本人参与项目、任务进度、周报提交、文档上传、公告签收 |
| `viewer` | 查看者 | 只读可见项目（无新增/编辑/审批按钮） |

## 六、第三方接口示例

```bash
# 查询（≥2 个组合条件）
curl -H "Authorization: Bearer pm-demo-token" \
     "http://localhost:9999/pm/api/projects?status=RUNNING&type=RND"

# 删除（逻辑删除）
curl -X DELETE -H "Authorization: Bearer pm-demo-token" \
     "http://localhost:9999/pm/api/projects/1"
```

未带 Token 或 Token 错误返回 `401`；返回体统一为 `{code,message,data}`。

## 七、设计约定

- **数据权限**：管理员看全部；其他角色看“自己负责 + 自己参与”的项目，任务/周报/文档/公告按项目联动。
- **项目状态**：`PENDING → RUNNING → PAUSED/DONE/CANCELED → ARCHIVED`，归档后只读。
- **任务进度**：父任务进度 = 子任务平均进度；任务 100% 自动置 `DONE`。
- **周报**：同一人同一项目同一周唯一；提交后锁定，可被项目经理退回重写。
- **项目完成度**：唯一数据源是周报里的「本周累计完成度」，由填报人手工填写（0~100 的累计值，不是周增量），系统不做任何文本推断。汇总时只认已提交/已审核记录，同周同项目只取一条（负责人填报优先、其次较晚提交）；未填报的项目不按 0 计入平均。任务完成率由任务台账统计，仅作偏差对照，不参与完成度计算。
- **完成度趋势图**：服务端生成内联 SVG，不依赖任何前端图表库；缺填报的周保留 X 轴刻度但曲线断开，跨缺口用虚线连接，不做插值。
- **文档版本**：同项目同名文件重复上传，版本号自动 +1。
- **罚款**：超期天数 × 100 元；同一项目只允许一张未缴罚款单；支付为模拟回调（`trade_no=MOCK...`）。
- **日志**：写日志失败不影响主流程（`LogDao` 内部捕获）。

## 八、已知限制

- 甘特图、个人/团队驾驶舱尚未实现；
- 资产与合同模块已从侧边栏「工作区」进入，页内可切换资产台账与合同台账（详见 `docs/asset-contract.md`）；
- 微信支付、订阅消息为模拟，未接入真实商户号/AppID；
- 登录地点默认只区分本机/内网/公网（未解析），未接入外部 IP 地理库；只有在反向代理透传且配置 `pm.trust.proxy=true` 时才采信 `X-Geo-Location`；
- 账号开通回执的初始密码信封栏由经办人现场填写后密封，系统只保存加盐摘要、不回显明文；
- 小程序账号密码绑定会执行账号/密码有效期校验，但小程序登录不计入 PC 端登录明细与统计；
- 数据权限按项目维度生效；规则的可见/脱敏字段在“可见性试算”中应用，业务列表/详情页面的字段级脱敏尚未全站统一实施；
- 项目区域需在“数据权限 → 项目区域”维护，新项目默认未设置区域，因此不会命中区域规则；
- 项目完成度依赖人工填报，系统只能校验取值范围与提交完整性，不能验证真实性，需结合任务完成率偏差判断；
- SQL 为字符串拼接（课程项目风格），生产应改 PreparedStatement；
- 上传目录默认在系统临时目录，正式部署请设置 `-Dpm.upload.dir`；
- 旧档案系统的表 `archive` 未被删除，如需清理请自行 `drop database archive`。
