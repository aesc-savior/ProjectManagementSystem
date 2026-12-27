package pm.dao;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// PM-124~127 项目立项
public class InitiationDao {

    private static final String BASE =
            "from pm_initiation i where i.del_flag=0";

    public static String typeText(String v) {
        if ("BUILD".equals(v)) return "建设";
        if ("SERVICE".equals(v)) return "服务";
        if ("OTHER".equals(v)) return "其他";
        return "研发";
    }

    public static String statusText(String v) {
        if ("APPROVED".equals(v)) return "已通过";
        if ("REJECTED".equals(v)) return "已驳回";
        return "待审批";
    }

    public static String nextNo() {
        String year = String.valueOf(Db.year());
        long n = Db.queryLong("select count(*) from pm_initiation where init_no like 'LX-" + year + "-%'");
        return String.format("LX-%s-%04d", year, n + 1);
    }

    public static long add(String title, String type, String budget, String dept, String reason,
                           String attachName, String attachPath, String uid, String uname) {
        String no = nextNo();
        String b = budget == null || budget.trim().isEmpty() ? "0" : budget.trim();
        if (!b.matches("\\d{1,12}(\\.\\d{1,2})?")) {
            b = "0";
        }
        String t = ("BUILD".equals(type) || "SERVICE".equals(type) || "OTHER".equals(type)) ? type : "RND";
        long id = Db.insert("insert into pm_initiation(init_no,title,project_type,budget,dept,"
                + "applicant_id,applicant,reason,attach_name,attach_path,status,create_time) values('"
                + Db.esc(no) + "','" + Db.esc(title) + "','" + t + "'," + b + ","
                + "'" + Db.esc(dept) + "',"
                + (Db.isId(uid) ? uid : "null") + ",'" + Db.esc(uname) + "',"
                + "'" + Db.esc(reason) + "',"
                + (attachName == null || attachName.isEmpty() ? "null" : "'" + Db.esc(attachName) + "'") + ","
                + (attachPath == null || attachPath.isEmpty() ? "null" : "'" + Db.esc(attachPath) + "'") + ","
                + "'PENDING','" + Db.now() + "')");
        if (id > 0) {
            addApproval(String.valueOf(id), "SUBMIT", "提交立项申请", uid, uname);
        }
        return id;
    }

    public static void addApproval(String initiationId, String action, String opinion,
                                   String uid, String uname) {
        if (!Db.isId(initiationId)) {
            return;
        }
        Db.update("insert into pm_initiation_approval(initiation_id,action,opinion,operator_id,"
                + "operator,create_time) values(" + initiationId + ",'" + Db.esc(action) + "',"
                + (opinion == null || opinion.isEmpty() ? "null" : "'" + Db.esc(opinion) + "'") + ","
                + (Db.isId(uid) ? uid : "null") + ",'" + Db.esc(uname) + "','" + Db.now() + "')");
    }

    public static List<Map<String, String>> list(String keyword, String type, String status, String year) {
        List<String> w = new ArrayList<String>();
        w.add("i.del_flag=0");
        if (keyword != null && !keyword.trim().isEmpty()) {
            String k = Db.esc(keyword);
            w.add("(i.title like '%" + k + "%' or i.init_no like '%" + k + "%' or i.applicant like '%" + k + "%')");
        }
        if (type != null && ("RND".equals(type) || "BUILD".equals(type)
                || "SERVICE".equals(type) || "OTHER".equals(type))) {
            w.add("i.project_type='" + type + "'");
        }
        if (status != null && ("PENDING".equals(status) || "APPROVED".equals(status)
                || "REJECTED".equals(status))) {
            w.add("i.status='" + status + "'");
        }
        if (year != null && year.matches("\\d{4}")) {
            w.add("year(i.create_time)=" + year);
        }
        return Db.query("select i.*,"
                + " (select count(*) from pm_initiation_approval a where a.initiation_id=i.id) as approval_cnt "
                + "from pm_initiation i where " + String.join(" and ", w) + " order by i.id desc");
    }

    public static Map<String, String> get(String id) {
        if (!Db.isId(id)) {
            return null;
        }
        return Db.queryOne("select i.*,"
                + " (select count(*) from pm_initiation_approval a where a.initiation_id=i.id) as approval_cnt "
                + "from pm_initiation i where i.id=" + id + " and i.del_flag=0");
    }

    public static List<Map<String, String>> approvals(String initiationId) {
        if (!Db.isId(initiationId)) {
            return new ArrayList<Map<String, String>>();
        }
        return Db.query("select * from pm_initiation_approval where initiation_id=" + initiationId
                + " order by id desc");
    }

    // 审批：只允许把待审批改成 已通过 / 已驳回
    public static String approve(String id, String decision, String opinion, String uid, String uname) {
        if (!Db.isId(id)) {
            return "立项申请不存在";
        }
        if (!"APPROVED".equals(decision) && !"REJECTED".equals(decision)) {
            return "审批结论不合法";
        }
        Map<String, String> row = get(id);
        if (row == null) {
            return "立项申请不存在";
        }
        if (!"PENDING".equals(row.get("status"))) {
            return "该申请已审批，不能重复审批";
        }
        Db.update("update pm_initiation set status='" + decision + "',"
                + "approver_id=" + (Db.isId(uid) ? uid : "null") + ","
                + "approver='" + Db.esc(uname) + "',"
                + "opinion='" + Db.esc(opinion) + "',"
                + "approve_time='" + Db.now() + "' where id=" + id);
        addApproval(id, decision, opinion == null || opinion.isEmpty() ? "审批" : opinion, uid, uname);
        return null;
    }

    // 按项目类型 + 年度统计（PM-126）
    public static List<Map<String, String>> statByTypeAndYear() {
        return Db.query("select year(i.create_time) as yr, i.project_type as t, count(*) as cnt"
                + " from pm_initiation i where i.del_flag=0 group by yr, t order by yr desc, t");
    }
}
