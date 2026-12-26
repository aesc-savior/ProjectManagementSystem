package pm.dao;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// 变更管理（FR-12）：新增申请、删除草稿、修改范围/影响评估、组合查询分页、导入导出、统计、审批链
// 表结构见 sql/upgrade_change.sql（pm_change_request）
public class ChangeDao {

    public static final String STATUS_DRAFT = "DRAFT";
    public static final String STATUS_SUBMITTED = "SUBMITTED";
    public static final String STATUS_APPROVED = "APPROVED";
    public static final String STATUS_REJECTED = "REJECTED";

    // 变更类型：键值固定，前端下拉和统计只用这里的一份
    public static final String[][] TYPES = {
            {"SCOPE", "范围变更"},
            {"SCHEDULE", "进度变更"},
            {"REQUIREMENT", "需求变更"},
            {"COST", "预算变更"},
            {"OTHER", "其他"}
    };

    // 审批状态下拉：PM-201 组合查询与页面标签共用
    public static final String[][] STATUS_OPTIONS = {
            {STATUS_DRAFT, "草稿"},
            {STATUS_SUBMITTED, "已提交"},
            {STATUS_APPROVED, "已通过"},
            {STATUS_REJECTED, "已驳回"}
    };

    private static final String SELECT =
            "select c.id, c.change_no, c.project_id, c.title, c.change_type, c.reason,"
                    + " c.scope_desc, c.impact, c.status, c.ref_count, c.applicant_id,"
                    + " c.applicant_name, c.submit_time, c.create_time, c.update_time, c.del_flag,"
                    + " p.project_no, p.name as project_name, p.owner_id, u.user_name as owner_name"
                    + " from pm_change_request c left join pm_project p on p.id=c.project_id"
                    + " left join pm_user u on u.id=p.owner_id";

    public static boolean validType(String v) {
        if (v == null) {
            return false;
        }
        for (String[] t : TYPES) {
            if (t[0].equals(v)) {
                return true;
            }
        }
        return false;
    }

    public static boolean validStatus(String v) {
        if (v == null) {
            return false;
        }
        for (String[] s : STATUS_OPTIONS) {
            if (s[0].equals(v)) {
                return true;
            }
        }
        return false;
    }

    public static String typeText(String v) {
        for (String[] t : TYPES) {
            if (t[0].equals(v)) {
                return t[1];
            }
        }
        return "其他";
    }

    // 导入用：类型列可填中文名或英文代码，返回空串表示无法识别
    public static String typeCode(String text) {
        if (text == null) {
            return "";
        }
        String v = text.trim();
        for (String[] t : TYPES) {
            if (t[0].equalsIgnoreCase(v) || t[1].equals(v)) {
                return t[0];
            }
        }
        if ("范围".equals(v)) {
            return "SCOPE";
        }
        if ("进度".equals(v)) {
            return "SCHEDULE";
        }
        if ("需求".equals(v)) {
            return "REQUIREMENT";
        }
        if ("预算".equals(v) || "成本".equals(v)) {
            return "COST";
        }
        return "";
    }

    // 导入用：按项目编号或项目名称定位未删除项目
    public static Map<String, String> resolveProject(String key) {
        if (key == null || key.trim().isEmpty()) {
            return null;
        }
        String k = Db.esc(key.trim());
        return Db.queryOne("select id, project_no, name from pm_project where del_flag=0"
                + " and (project_no='" + k + "' or name='" + k + "') order by id limit 1");
    }

    public static String statusText(String v) {
        if (STATUS_SUBMITTED.equals(v)) {
            return "已提交";
        }
        if (STATUS_APPROVED.equals(v)) {
            return "已通过";
        }
        if (STATUS_REJECTED.equals(v)) {
            return "已驳回";
        }
        return "草稿";
    }

    public static String statusBadge(String v) {
        if (STATUS_SUBMITTED.equals(v)) {
            return "badge badge-borrowed";
        }
        if (STATUS_APPROVED.equals(v)) {
            return "badge badge-approved";
        }
        if (STATUS_REJECTED.equals(v)) {
            return "badge badge-rejected";
        }
        return "badge badge-pending";
    }

    // 审批链节点状态：与变更单状态分开表达（DONE/CURRENT/WAITING/REJECTED）
    public static String approvalStatusText(String v) {
        if ("DONE".equals(v)) {
            return "已完成";
        }
        if ("CURRENT".equals(v)) {
            return "待审批";
        }
        if ("REJECTED".equals(v)) {
            return "已驳回";
        }
        return "未开始";
    }

    public static String approvalBadge(String v) {
        if ("DONE".equals(v)) {
            return "badge badge-approved";
        }
        if ("CURRENT".equals(v)) {
            return "badge badge-pending";
        }
        if ("REJECTED".equals(v)) {
            return "badge badge-rejected";
        }
        return "badge badge-disabled";
    }

    // 可见范围：管理员全部；其他人看自己提交的 + 自己能查看的项目下的
    // PM-201 组合条件：项目、变更类型、审批状态三个条件可任意组合，空值表示不限
    private static String buildWhere(String uid, boolean admin, String projectId, String type, String status) {
        StringBuilder sql = new StringBuilder(" where c.del_flag=0");
        if (!admin) {
            String u = Db.isId(uid) ? uid : "0";
            sql.append(" and (c.applicant_id=").append(u)
                    .append(" or exists(select 1 from pm_project p2 where p2.id=c.project_id and p2.del_flag=0")
                    .append(" and (p2.owner_id=").append(u)
                    .append(" or exists(select 1 from pm_project_member m where m.project_id=p2.id and m.user_id=")
                    .append(u).append("))))");
        }
        if (Db.isId(projectId)) {
            sql.append(" and c.project_id=").append(projectId);
        }
        if (validType(type)) {
            sql.append(" and c.change_type='").append(Db.esc(type)).append("'");
        }
        if (validStatus(status)) {
            sql.append(" and c.status='").append(Db.esc(status)).append("'");
        }
        return sql.toString();
    }

    // PM-201 分页查询：按 id 倒序（最新申请在前），offset 由页码换算
    public static List<Map<String, String>> list(String uid, boolean admin, String projectId,
                                                 String type, String status, int page, int size) {
        int safeSize = size < 1 ? 10 : Math.min(size, 100);
        int p = page < 1 ? 1 : page;
        int offset = (p - 1) * safeSize;
        return Db.query(SELECT + buildWhere(uid, admin, projectId, type, status)
                + " order by c.id desc limit " + offset + "," + safeSize);
    }

    // PM-201 分页总数：与列表使用同一套 where，保证页码和总数一致
    public static long count(String uid, boolean admin, String projectId, String type, String status) {
        return Db.queryLong("select count(*) from pm_change_request c"
                + buildWhere(uid, admin, projectId, type, status));
    }

    // PM-203 导出用：与列表同套筛选与可见范围，不分页（上限 5000 行）
    public static List<Map<String, String>> listAll(String uid, boolean admin, String projectId,
                                                    String type, String status) {
        return Db.query(SELECT + buildWhere(uid, admin, projectId, type, status)
                + " order by c.id desc limit 5000");
    }

    // 兼容旧调用：不筛选、取前 200 条
    public static List<Map<String, String>> list(String uid, boolean admin) {
        return Db.query(SELECT + buildWhere(uid, admin, "", "", "") + " order by c.id desc limit 200");
    }

    public static Map<String, String> get(String id) {
        if (!Db.isId(id)) {
            return null;
        }
        return Db.queryOne(SELECT + " where c.id=" + id + " and c.del_flag=0");
    }

    // PM-198 必填校验：项目、标题、类型、申请原因必填；长度按列宽兜底
    public static String validate(String projectId, String title, String type, String reason,
                                  String scopeDesc, String impact) {
        if (!Db.isId(projectId)) {
            return "请选择所属项目";
        }
        String t = title == null ? "" : title.trim();
        if (t.isEmpty()) {
            return "变更标题不能为空";
        }
        if (t.length() > 200) {
            return "变更标题不能超过 200 个字";
        }
        if (!validType(type)) {
            return "请选择有效的变更类型";
        }
        String r = reason == null ? "" : reason.trim();
        if (r.isEmpty()) {
            return "申请原因不能为空";
        }
        if (r.length() > 500) {
            return "申请原因不能超过 500 个字";
        }
        return validateScopeImpact(scopeDesc, impact);
    }

    // PM-200 范围/影响长度校验（可改字段白名单里的两项）
    public static String validateScopeImpact(String scopeDesc, String impact) {
        if (scopeDesc != null && scopeDesc.trim().length() > 1000) {
            return "变更范围说明不能超过 1000 个字";
        }
        if (impact != null && impact.trim().length() > 1000) {
            return "影响评估不能超过 1000 个字";
        }
        return null;
    }

    // 新增变更申请：先以草稿落库，再按「BG-年份-4位流水」回填编号
    public static long create(String projectId, String title, String type, String reason,
                              String scopeDesc, String impact, String uid, String uname) {
        long id = Db.insert("insert into pm_change_request(change_no,project_id,title,change_type,reason,"
                + "scope_desc,impact,status,ref_count,applicant_id,applicant_name,create_time,update_time)"
                + " values(null," + projectId + ",'" + Db.esc(title) + "','" + Db.esc(type) + "',"
                + "'" + Db.esc(reason) + "','" + Db.esc(scopeDesc) + "','" + Db.esc(impact) + "',"
                + "'DRAFT',0," + (Db.isId(uid) ? uid : "0") + ",'" + Db.esc(uname) + "',"
                + "'" + Db.now() + "','" + Db.now() + "')");
        if (id > 0) {
            String no = "BG-" + Db.year() + "-" + String.format("%04d", id);
            Db.update("update pm_change_request set change_no='" + no + "' where id=" + id);
            insertDefaultChain(id, projectId, uname, Db.now());
        }
        return id;
    }

    // 修改变更范围与影响评估：SQL 里只更新这两列，强制未删除且仍为草稿
    public static int updateScopeImpact(String id, String scopeDesc, String impact) {
        if (!Db.isId(id)) {
            return 0;
        }
        return Db.update("update pm_change_request set scope_desc='" + Db.esc(scopeDesc) + "',"
                + "impact='" + Db.esc(impact) + "',update_time='" + Db.now() + "'"
                + " where id=" + id + " and del_flag=0 and status='DRAFT'");
    }

    // PM-199 删除未提交的变更草稿：非草稿、已被引用均拒绝；带状态条件的 UPDATE 防止并发误删
    public static String deleteDraft(String id, String uid) {
        Map<String, String> row = get(id);
        if (row == null) {
            return "变更申请不存在或已删除";
        }
        if (!STATUS_DRAFT.equals(row.get("status"))) {
            return "已提交的变更申请不可删除，只能删除未提交的草稿";
        }
        long refs = parseLong(row.get("ref_count"));
        if (refs > 0) {
            return "该变更草稿已被引用（引用 " + refs + " 次），不可删除";
        }
        int n = Db.update("update pm_change_request set del_flag=1,del_time='" + Db.now()
                + "',del_by='" + Db.esc(uid) + "' where id=" + id
                + " and del_flag=0 and status='DRAFT' and ref_count=0");
        if (n == 0) {
            return "删除失败：草稿状态已变化，请刷新后重试";
        }
        return null;
    }

    // 留痕：把修改前后的差异拼成一句话写进 pm_log
    public static String diff(String oldScope, String oldImpact, String newScope, String newImpact) {
        List<String> parts = new ArrayList<String>();
        if (!safe(oldScope).equals(safe(newScope))) {
            parts.add("变更范围说明：「" + cut(oldScope) + "」→「" + cut(newScope) + "」");
        }
        if (!safe(oldImpact).equals(safe(newImpact))) {
            parts.add("影响评估：「" + cut(oldImpact) + "」→「" + cut(newImpact) + "」");
        }
        return String.join("；", parts);
    }

    // 该变更申请的操作留痕（新增、修改、删除及被拒绝的尝试都在 pm_log）
    public static List<Map<String, String>> auditTrail(String id) {
        if (!Db.isId(id)) {
            return new ArrayList<Map<String, String>>();
        }
        return Db.query("select id,user_name,action,target,detail,result,create_time from pm_log"
                + " where target='change:" + id + "' order by id desc limit 30");
    }

    // PM-205 按变更类型统计：数量、涉及项目、各状态数量、已填写影响评估数、被引用次数
    // 结果按 TYPES 固定顺序返回（没有数据的类型补 0），保证页面口径稳定、合计可勾稽
    public static List<Map<String, String>> statsByType(String uid, boolean admin) {
        String where = buildWhere(uid, admin, "", "", "");
        List<Map<String, String>> raw = Db.query(
                "select c.change_type as name, count(*) as cnt,"
                        + " count(distinct c.project_id) as projects,"
                        + " sum(case when c.status='DRAFT' then 1 else 0 end) as draft_cnt,"
                        + " sum(case when c.status='SUBMITTED' then 1 else 0 end) as submitted_cnt,"
                        + " sum(case when c.status='APPROVED' then 1 else 0 end) as approved_cnt,"
                        + " sum(case when c.status='REJECTED' then 1 else 0 end) as rejected_cnt,"
                        + " sum(case when c.impact is not null and trim(c.impact)<>'' then 1 else 0 end) as impact_cnt,"
                        + " ifnull(sum(c.ref_count),0) as refs"
                        + " from pm_change_request c" + where + " group by c.change_type");
        Map<String, Map<String, String>> byType = new HashMap<String, Map<String, String>>();
        for (Map<String, String> r : raw) {
            byType.put(r.get("name"), r);
        }
        List<Map<String, String>> out = new ArrayList<Map<String, String>>();
        for (String[] t : TYPES) {
            Map<String, String> r = byType.get(t[0]);
            if (r == null) {
                r = new HashMap<String, String>();
                r.put("name", t[0]);
                r.put("cnt", "0");
                r.put("projects", "0");
                r.put("draft_cnt", "0");
                r.put("submitted_cnt", "0");
                r.put("approved_cnt", "0");
                r.put("rejected_cnt", "0");
                r.put("impact_cnt", "0");
                r.put("refs", "0");
            }
            r.put("type_text", t[1]);
            out.add(r);
        }
        return out;
    }

    // PM-206 审批链：变更主表 1 : N 子表 pm_change_approval，按环节序号排序
    public static List<Map<String, String>> chain(String changeId) {
        if (!Db.isId(changeId)) {
            return new ArrayList<Map<String, String>>();
        }
        return Db.query("select id, change_id, step_no, node_name, approver_name, status, opinion, handle_time"
                + " from pm_change_approval where change_id=" + changeId + " order by step_no, id");
    }

    // 新建变更申请时同步生成 3 个审批链节点，保证详情/打印主从关联完整
    private static void insertDefaultChain(long changeId, String projectId, String applicantName, String now) {
        String owner = "";
        Map<String, String> pr = Db.queryOne("select p.owner_id, u.user_name as owner_name"
                + " from pm_project p left join pm_user u on u.id=p.owner_id where p.id=" + projectId);
        if (pr != null && pr.get("owner_name") != null) {
            owner = pr.get("owner_name");
        }
        Db.insert("insert into pm_change_approval(change_id,step_no,node_name,approver_name,status,opinion,handle_time)"
                + " values(" + changeId + ",1,'提交申请','" + Db.esc(applicantName) + "','DONE','发起变更申请','"
                + Db.esc(now) + "')");
        Db.insert("insert into pm_change_approval(change_id,step_no,node_name,approver_name,status,opinion,handle_time)"
                + " values(" + changeId + ",2,'项目经理审核','" + Db.esc(owner) + "','WAITING','',null)");
        Db.insert("insert into pm_change_approval(change_id,step_no,node_name,approver_name,status,opinion,handle_time)"
                + " values(" + changeId + ",3,'归档生效','系统管理员','WAITING','',null)");
    }

    private static long parseLong(String v) {
        try {
            return Long.parseLong(v);
        } catch (Exception e) {
            return 0L;
        }
    }

    private static String safe(String v) {
        return v == null ? "" : v.trim();
    }

    private static String cut(String v) {
        String s = safe(v).replace("\r", " ").replace("\n", " ");
        return s.length() <= 40 ? s : s.substring(0, 40) + "…";
    }
}
