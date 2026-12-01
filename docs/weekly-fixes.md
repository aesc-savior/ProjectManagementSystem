# 周报模块缺陷修复记录

本文件记录本轮针对「项目周报」（PM-030～PM-038）的缺陷修复与验证结果。
改动集中在 `WeeklyServlet` / `WeeklyDao` / `weekly/*.jsp` / `pm_v2_weekly.sql` / `web.xml`，
不涉及其他业务模块的接口与表结构。

## 一、修复清单

### 1. 越权与数据安全

| 问题 | 修复 |
| --- | --- |
| 同项目成员可通过改 `id` 覆盖他人草稿（`editForm`/`save` 只校验 `canView`） | `editForm` 与 `save` 均增加“作者本人”校验；他人周报只能打印/导出，要改须由项目经理退回 |
| VIEWER 角色可直接访问 `addForm`/`save` 写入周报 | 两处入口均拦截 `isViewer`，与侧边栏隐藏按钮保持一致 |
| 列表页 `qs`/`expQs` 直接拼接请求参数导致反射型 XSS | 统一用 `Web.enc()` 做 URL 编码后再进 `href` |
| `Db.esc` 只转义单引号，正文以 `\` 结尾会破坏 SQL 闭合 | 改为先转义 `\` 再转义 `'`，MySQL 默认模式下正确还原 |

### 2. 状态机与业务规则

| 问题 | 修复 |
| --- | --- |
| `review` 不校验状态，可审草稿、可反复覆盖已审核记录 | `WeeklyDao.review` 的 update 增加 `and status='SUBMITTED'`，返回受影响行数 |
| 项目经理可审核自己提交的周报 | 增加“不能审核自己的周报”判断 |
| `save` 的 update 影响 0 行仍提示“保存成功” | `save` 返回 `null` 表示未写入，页面改为“状态已变更，请刷新后重试” |
| 并发新建触发 `uk_week` 唯一键冲突直接 500 | 捕获 `Duplicate entry` 转为“同周已有记录”提示 |
| 周次可填 `W00`/`W99`、工时无上限、`本周完成` 标必填却不校验 | 周次限 `01~53`、工时限 `0~168`、正文非空校验（保存与提交各一道） |
| 撤回后 `submit_time` 残留，列表出现“草稿 + 提交时间” | 撤回时同时清空 `submit_time` |
| 草稿无法删除，误建后永久占用唯一键 | 新增 `action=delete`（仅作者、仅草稿/退回态），同时删除磁盘附件 |

### 3. 统计与催交

| 问题 | 修复 |
| --- | --- |
| `done_cnt` 不限成员，成员移出项目后出现“已交 > 应交”，进度条溢出 | 已交只统计当前应交集合，`pct` 封顶 100 |
| “近 6 周趋势”分母是记录数（含草稿），与提交率口径冲突；且只画有数据的周 | 分母改为应交人数，按自然周倒推补 0，固定 6 行 |
| 催交 `sent++` 不受 `rid>0` 约束，提示条数虚高 | 只在真正新建提醒时计数，去重命中返回“今日已催交过” |
| 同一人多项目未交只收到一条提醒（按标题去重） | 提醒标题带上项目编号，按项目分别去重 |
| 催交只判全局角色 `isPm`，可对不负责的项目催交 | 指定 `projectId` 时额外校验 `canManage` |
| 应交名单未排除“项目内 VIEWER 成员” | `MEMBER_UNION` 带上 `role_code`，按项目角色过滤 |
| `pm_v2_weekly.sql` 的 `pm_remind` 缺 `wechat_status`/`wechat_detail`，升级库上催交必 500 | 建表补齐两列；脚本改为存储过程幂等加列，可重复执行 |

### 4. 健壮性与体验

| 问题 | 修复 |
| --- | --- |
| 附件上传失败（类型/目录/写入）静默 `return`，页面仍报“保存成功” | 返回具体原因，提示“周报已保存，但附件未上传：…” |
| 覆盖上传、删除附件只改库不删盘 | 新增 `deleteStoredFile`，三处（覆盖/删附件/删周报）统一清理 |
| `/weekly` 在 `web.xml` 未配 `multipart-config`，仅靠注解 | 补 `<multipart-config>`，与 `doc`/`meeting` 保持一致 |
| Word 导出 `<td>` 用 `</th>` 闭合 | 修正标签 |
| 未评分被写成 0 分并展示为“0 分” | 评分留空时写 `NULL`，展示端按“未评分”处理 |
| 列表每行一次 `canManage`（一页约 25 次查询） | `ProjectDao.managedIds` 一次查出，JSP 用集合判断 |
| 导出静默截断 2000 行 | 上限提到 10000，触顶时在日志中标注 |

清理：删除未使用的 `WeeklyDao.submission()`、`stat.jsp` 中从未赋值的 `fProjectId`。

## 二、本地验证

环境：JDK 17 + Tomcat 10.1.62（端口 9999）+ MySQL 8.0.46（独立实例，端口 3307，`sql/pm.sql` 演示数据）。

| 用例 | 期望 | 结果 |
| --- | --- | --- |
| viewer / pm 打开他人草稿 `editForm` | 跳回列表并提示“只能编辑自己的周报” | 通过 |
| pm 直接 POST `save&id=他人草稿` | 拒绝，库中正文不变 | 通过 |
| 列表 `status="><script>alert(1)</script>` | 页面输出中无原样脚本 | 通过（0 处） |
| pm 审核自己的周报 | 拒绝 | 通过 |
| pm 审核 DRAFT 周报 | 拒绝 | 通过 |
| pm 审核他人 SUBMITTED 周报且不打分 | 成功，`score` 为 `NULL` | 通过 |
| `hours=500`、空白 `done` | 拒绝并提示 | 通过 |
| 带附件保存（multipart） | 落盘 + `attach_path` 入库 | 通过 |
| 正文以 `\` 结尾保存 | 不报 500，入库为单个 `\` | 通过（请求 `443a5c` → 库 `443A5C`） |
| 提交 → 撤回 | `submit_time` 被清空 | 通过 |
| 删除附件 | 记录清空且磁盘文件消失 | 通过 |
| 删除草稿 | 记录删除 | 通过 |
| 一键催交两次 | 第一次新建 N 条，第二次提示已催交、条数不变 | 通过 |
| 单份 xlsx / doc 导出、打印视图 | HTTP 200 | 通过 |
| 升级脚本连续执行两次 | 两次均无错误，列齐全 | 通过 |

## 三、部署要点

1. 编译（仓库不跟踪 `web/WEB-INF/classes`，需自行编译）：

```
javac -encoding UTF-8 -d web/WEB-INF/classes -cp "web/WEB-INF/lib/*" $(find src -name "*.java")
```

2. 数据库：新建库执行 `sql/pm.sql`；已有库执行 `sql/pm_v2_weekly.sql`（可重复执行）。
3. 配置：`conf/pm-local.properties` 或 `src/pm-local.properties`，至少配置 `pm.db.url/user/password`。
4. `/weekly` 需要 `multipart-config`，已在 `web.xml` 补齐，无需额外设置。
5. 附件默认落在系统临时目录，正式部署请设置 `pm.upload.dir`。

## 四、未纳入本轮

- SQL 仍为字符串拼接：`Db.esc` 已补反斜杠转义，但彻底解决应迁移到 `PreparedStatement`（影响面覆盖全部 DAO，超出周报模块范围）。
- 周报正文没有长度上限校验，超长内容依赖数据库列宽（`done_text` 2000 字符）截断，建议后续在服务端补长度检查并给出提示。
