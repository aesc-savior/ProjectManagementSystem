# 资产与合同管理 · 增量接入说明

> 归属：第三章「资产与合同管理」（PM-063～PM-072）
> 本轮完成：**资产台账 + 领用归还 + 库存预警 + 合同台账 + 付款计划 + 变更归档 + 到期提醒 + 导出打印**。
> 接入方式：业务代码全部以新增文件接入，不改动既有业务逻辑；仅在 `head.jspf` 的「工作区」增加一行「资产与合同」菜单入口，并在资产台账页提供切换至合同台账的链接。

---

## 一、新增文件清单

| 层 | 文件 | 说明 |
|---|---|---|
| DAO | `src/pm/dao/AssetDao.java` | 资产台账、领用流水、库存统计与预警（PM-063～067） |
| DAO | `src/pm/dao/ContractDao.java` | 合同台账、付款计划、变更与到期统计（PM-068～072） |
| Servlet | `src/pm/web/AssetServlet.java` | `/asset`，列表 / 表单 / 详情 / 领用审批 / 归还 / 提醒 / 导出 / 打印 |
| Servlet | `src/pm/web/ContractServlet.java` | `/contract`，列表 / 表单 / 付款 / 变更 / 归档 / 提醒 / 导出 / 打印 |
| JSP | `web/asset/list.jsp`、`form.jsp`、`view.jsp`、`records.jsp`、`print.jsp` | 资产台账页面 |
| JSP | `web/contract/list.jsp`、`form.jsp`、`view.jsp`、`print.jsp` | 合同台账页面 |
| 公共片段 | `web/WEB-INF/inc/asset-contract.jspf` | 资产/合同专用文案助手，供上述列表与详情页静态引入 |
| SQL | `sql/upgrade_asset_contract.sql` | 增量建表 + 幂等演示数据，可重复执行 |
| 文档 | `docs/asset-contract.md` | 本说明 |

---

## 二、启用步骤

```bash
# 已有库执行增量脚本（不删除既有业务数据）
mysql -uroot -p --default-character-set=utf8mb4 < sql/upgrade_asset_contract.sql
```

新建库无需单独执行：先跑 `sql/pm.sql`，再跑本脚本即可。

访问入口（需登录）：

```
/pm/asset?action=list       资产台账
/pm/contract?action=list    合同台账
```

侧边栏「工作区」已加入单个「资产与合同」入口：

```jsp
<a class="<%= "asset".equals(active) ? "active" : "" %>" href="<%= ctx %>/asset?action=list">资产与合同</a>
```

资产与合同页面统一使用 `active = "asset"`，因此进入任一页面时该菜单项均高亮；
资产台账页顶部提供「合同台账」链接用于切换。

---

## 三、功能与入口对应

### 1. 资产台账（PM-063～067）

| 功能 | 入口 | 说明 |
|---|---|---|
| 登记 / 编辑 | `asset?action=form` | 编号 `AST-年份-4 位流水`，自动生成 |
| 状态变更 | `asset?action=view` | 闲置 / 在用 / 维修 / 报废，变更写流水 |
| 领用申请 | `asset?action=view` | 校验在库数量，提交后状态为 `PENDING` |
| 领用审批 | `asset?action=records` | 通过后在库扣减、借出累加，状态转为在用 |
| 归还登记 | `asset?action=view` | 在库回补、借出冲减，无借出时还原闲置 |
| 库存预警 | `asset?action=list&low=1` | 在库 ≤ 阈值且非报废，可一键生成站内提醒 |
| 导出 / 打印 | `asset?action=export` / `print` | 带 BOM 的 CSV 与打印视图 |

### 2. 合同台账（PM-068～072）

| 功能 | 入口 | 说明 |
|---|---|---|
| 建档 / 编辑 | `contract?action=form` | 编号 `CT-年份-4 位流水`，自动生成 |
| 付款计划 | `contract?action=view` | 计划 + 已付合计不得超过合同金额 |
| 登记付款 | `contract?action=view` | 累加已付金额，已付计划不可删除 |
| 合同变更 | `contract?action=view` | 记录版本，变更金额不得低于已付与已排计划 |
| 归档 / 作废 | `contract?action=view` | 归档或作废后只读；有已付记录的合同只能作废 |
| 到期提醒 | `contract?action=list&expiring=1` | 30 天内到期，提醒负责人与管理员 |
| 导出 / 打印 | `contract?action=export` / `print` | 带 BOM 的 CSV 与打印视图 |

---

## 四、设计约定

- **数据权限**：沿用 `Web.isAdmin` / `Web.isPm` / `Web.isViewer`；仅管理员与项目经理可维护资产与合同，查看者不可申请领用。
- **库存守恒**：总量 = 在库 + 借出；报废资产不计入预警。逻辑删除只置 `del_flag`，历史领用流水保留。
- **合同只读**：`ARCHIVED` / `VOID` 状态禁止修改、付款与变更；已发生付款的合同禁止删除，只能作废。
- **提醒通道**：复用 `pm_remind` 表与 `RemindDao.add`，类型分别为 `STOCK` 与 `CONTRACT`，不额外建表。
- **Servlet 注册**：使用 `@WebServlet("/asset")` 与 `@WebServlet("/contract")` 注解，Servlet 6 自动扫描，避免修改 `web.xml`。
- **页面助手**：资产/合同的状态与类型文案放在独立片段 `asset-contract.jspf`，由相关页面静态引入，避免改动公共头。
- **SQL 风格**：字符串拼接 SQL 与既有 DAO 保持一致（课程项目）；生产环境应改为 `PreparedStatement`。

---

## 五、已知限制

- 侧边栏「工作区」已接入单个「资产与合同」入口，页内可切换资产台账与合同台账。
- 领用审批未接入审批中心（PM-080～087），使用资产模块自身的记录页处理。
- 演示数据按业务编号去重，可重复执行；若编号已存在则保留现有记录，不覆盖。
