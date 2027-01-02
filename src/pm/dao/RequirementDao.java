package pm.dao;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// PM-168~177 需求管理
public class RequirementDao {

    private static final String BASE =
            "select r.*, p.project_no, p.name as project_name"
            + " from pm_requirement r join pm_project p on p.id=r.project_id";

    public static String priorityText(String v) {
        if ("HIGH".equals(v)) return "高";
        if ("LOW".equals(v)) return "低";
        return "中";
    }

    public static String normPriority(String v) {
        if (v == null) return "MID";
        String s = v.trim();
        if ("HIGH".equalsIgnoreCase(s) || "高".equals(s)) return "HIGH";
        if ("LOW".equalsIgnoreCase(s) || "低".equals(s)) return "LOW";
        if ("MID".equalsIgnoreCase(s) || "MEDIUM".equalsIgnoreCase(s) || "中".equals(s)) return "MID";
        return null;
    }

    public static String statusText(String v) {
        if ("REVIEWING".equals(v)) return "评审中";
        if ("APPROVED".equals(v)) return "已批准";
        if ("REJECTED".equals(v)) return "已拒绝";
        if ("IMPLEMENTED".equals(v)) return "已实现";
        if ("REVOKED".equals(v)) return "已撤销";
        return "草稿";
    }

    public static String normStatus(String v) {
        if (v == null || v.trim().isEmpty()) return null;
        String s = v.trim();
        if ("DRAFT".equalsIgnoreCase(s) || "草稿".equals(s)) return "DRAFT";
        if ("REVIEWING".equalsIgnoreCase(s) || "评审中".equals(s)) return "REVIEWING";
        if ("APPROVED".equalsIgnoreCase(s) || "已批准".equals(s)) return "APPROVED";
        if ("REJECTED".equalsIgnoreCase(s) || "已拒绝".equals(s)) return "REJECTED";
        if ("IMPLEMENTED".equalsIgnoreCase(s) || "已实现".equals(s)) return "IMPLEMENTED";
        if ("REVOKED".equalsIgnoreCase(s) || "已撤销".equals(s)) return "REVOKED";
        return null;
    }

    public static String nextNo() {
        String year = String.valueOf(Db.year());
        long n = Db.queryLong("select count(*) from pm_requirement where req_no like 'RQ-" + year + "-%'");
        return String.format("RQ-%s-%04d", year, n + 1);
    }

    public static void recordChange(String requirementId, String action, String field,
                                    String oldValue, String newValue, String operator) {
        if (!Db.isId(requirementId)) {
            return;
        }
        Db.update("insert into pm_requirement_change(requirement_id,action,field_name,old_value,"
                + "new_value,operator,create_time) values(" + requirementId + ",'" + Db.esc(action) + "',"
                + (field == null || field.isEmpty() ? "null" : "'" + Db.esc(field) + "'") + ","
                + (oldValue == null ? "null" : "'" + Db.esc(oldValue) + "'") + ","
                + (newValue == null ? "null" : "'" + Db.esc(newValue) + "'") + ","
                + "'" + Db.esc(operator) + "','" + Db.now() + "')");
    }

    // 新增需求条目（PM-168）
    public static long add(String projectId, String title, String description, String acceptance,
                           String priority, String status, String proposer, String operator) {
        String no = nextNo();
        String p = normPriority(priority);
        if (p == null) p = "MID";
        String s = normStatus(status);
        if (s == null) s = "DRAFT";
        long id = Db.insert("insert into pm_requirement(req_no,project_id,title,description,acceptance,"
                + "priority,status,proposer,propose_date,create_time) values('"
                + Db.esc(no) + "'," + projectId + ",'" + Db.esc(title) + "',"
                + "'" + Db.esc(description) + "','" + Db.esc(acceptance) + "',"
                + "'" + p + "','" + s + "','" + Db.esc(proposer) + "','" + Db.today() + "',"
                + "'" + Db.now() + "')");
        if (id > 0) {
            recordChange(String.valueOf(id), "CREATE", "标题", "", title, operator);
        }
        return id;
    }

    public static Map<String, String> get(String id) {
        if (!Db.isId(id)) {
            return null;
        }
        return Db.queryOne(BASE + " where r.id=" + id + " and r.del_flag=0 and p.del_flag=0");
    }

    public static String buildWhere(String keyword, String projectId, String priority,
                                    String status, String uid, boolean all) {
        List<String> w = new ArrayList<String>();
        w.add("r.del_flag=0");
        w.add("p.del_flag=0");
        if (keyword != null && !keyword.trim().isEmpty()) {
            String k = Db.esc(keyword);
            w.add("(r.title like '%" + k + "%' or r.req_no like '%" + k + "%')");
        }
        if (Db.isId(projectId)) {
            w.add("r.project_id=" + projectId);
        }
        String p = normPriority(priority);
        if (priority != null && !priority.trim().isEmpty() && p != null) {
            w.add("r.priority='" + p + "'");
        }
        String s = normStatus(status);
        if (status != null && !status.trim().isEmpty() && s != null) {
            w.add("r.status='" + s + "'");
        }
        return " where " + String.join(" and ", w) + ProjectDao.scope(uid, all);
    }

    public static List<Map<String, String>> list(String keyword, String projectId, String priority,
                                                 String status, String sort, String uid, boolean all) {
        String order;
        if ("date".equals(sort)) {
            order = " order by r.propose_date desc, r.id desc";
        } else if ("new".equals(sort)) {
            order = " order by r.id desc";
        } else {
            // PM-177 默认：优先级 + 提出日期
            order = " order by field(r.priority,'HIGH','MID','LOW'), r.propose_date desc, r.id desc";
        }
        return Db.query(BASE + buildWhere(keyword, projectId, priority, status, uid, all) + order);
    }

    // 修改需求描述与验收标准（PM-170）
    public static String update(String id, String title, String description, String acceptance,
                                String priority, String status, String operator) {
        Map<String, String> old = get(id);
        if (old == null) {
            return "需求不存在";
        }
        String p = normPriority(priority);
        if (p == null) {
            return "优先级不合法";
        }
        String s = normStatus(status);
        if (s == null) {
            return "状态不合法";
        }
        String newTitle = title == null || title.trim().isEmpty() ? old.get("title") : title.trim();
        Db.update("update pm_requirement set title='" + Db.esc(newTitle) + "',"
                + "description='" + Db.esc(description) + "',"
                + "acceptance='" + Db.esc(acceptance) + "',"
                + "priority='" + p + "',status='" + s + "',update_time='" + Db.now() + "' where id=" + id);
        // 逐字段记录变更
        if (!eq(newTitle, old.get("title"))) {
            recordChange(id, "UPDATE", "标题", old.get("title"), newTitle, operator);
        }
        if (!eq(description, old.get("description"))) {
            recordChange(id, "UPDATE", "需求描述", old.get("description"), description, operator);
        }
        if (!eq(acceptance, old.get("acceptance"))) {
            recordChange(id, "UPDATE", "验收标准", old.get("acceptance"), acceptance, operator);
        }
        if (!eq(p, old.get("priority"))) {
            recordChange(id, "UPDATE", "优先级", priorityText(old.get("priority")), priorityText(p), operator);
        }
        if (!eq(s, old.get("status"))) {
            recordChange(id, "UPDATE", "状态", statusText(old.get("status")), statusText(s), operator);
        }
        return null;
    }

    private static boolean eq(String a, String b) {
        return (a == null ? "" : a).equals(b == null ? "" : b);
    }

    // 撤销需求（PM-169 删除的前提）
    public static String revoke(String id, String operator) {
        Map<String, String> old = get(id);
        if (old == null) {
            return "需求不存在";
        }
        if ("REVOKED".equals(old.get("status"))) {
            return null;
        }
        Db.update("update pm_requirement set status='REVOKED',update_time='" + Db.now() + "' where id=" + id);
        recordChange(id, "REVOKE", "状态", statusText(old.get("status")), "已撤销", operator);
        return null;
    }

    // 删除需求（PM-169：只允许删除已撤销的）
    public static String delete(String id, String operator) {
        Map<String, String> old = get(id);
        if (old == null) {
            return "需求不存在";
        }
        if (!"REVOKED".equals(old.get("status"))) {
            return "只能删除已撤销的需求条目";
        }
        Db.update("update pm_requirement set del_flag=1,update_time='" + Db.now() + "' where id=" + id);
        return null;
    }

    public static List<Map<String, String>> changes(String requirementId) {
        if (!Db.isId(requirementId)) {
            return new ArrayList<Map<String, String>>();
        }
        return Db.query("select * from pm_requirement_change where requirement_id=" + requirementId
                + " order by id desc");
    }

    // PM-175 按状态与优先级统计
    public static List<Map<String, String>> statByStatusPriority(String uid, boolean all) {
        return Db.query("select r.status, r.priority, count(*) as cnt"
                + " from pm_requirement r join pm_project p on p.id=r.project_id"
                + " where r.del_flag=0 and p.del_flag=0" + ProjectDao.scope(uid, all)
                + " group by r.status, r.priority");
    }

    // PM-172 导入一行需求清单
    public static String importRow(String projectNo, String title, String description, String acceptance,
                                   String priorityText, String proposer, String uid, boolean all) {
        if (projectNo == null || projectNo.trim().isEmpty()) {
            return "项目编号为空";
        }
        if (title == null || title.trim().isEmpty()) {
            return "需求标题为空";
        }
        Map<String, String> p = Db.queryOne("select p.id from pm_project p where p.project_no='"
                + Db.esc(projectNo) + "' and p.del_flag=0" + ProjectDao.scope(uid, all));
        if (p == null) {
            return "项目不存在或无权限：" + projectNo;
        }
        if (normPriority(priorityText == null || priorityText.trim().isEmpty() ? "MID" : priorityText) == null) {
            return "优先级不合法：" + priorityText;
        }
        long id = add(p.get("id"), title.trim(), description, acceptance, priorityText, "DRAFT",
                proposer == null || proposer.trim().isEmpty() ? "导入" : proposer.trim(), "导入");
        return id > 0 ? null : "写入失败";
    }
}
