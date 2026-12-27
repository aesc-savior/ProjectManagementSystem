package pm.dao;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// PM-232~236 成员与角色
public class MemberDao {

    private static final String BASE_SELECT =
            "select m.id, m.project_id, m.user_id, m.role_code, m.allocation, m.join_date,"
            + " p.project_no, p.name as project_name,"
            + " u.user_name, u.login_id, u.dept_name"
            + " from pm_project_member m"
            + " join pm_project p on p.id=m.project_id"
            + " join pm_user u on u.id=m.user_id";

    public static String roleText(String v) {
        if ("MANAGER".equals(v)) return "负责人";
        if ("VIEWER".equals(v)) return "查看者";
        return "成员";
    }

    public static String normRole(String v) {
        if (v == null) {
            return null;
        }
        String s = v.trim();
        if ("MANAGER".equalsIgnoreCase(s) || "负责人".equals(s) || "项目经理".equals(s)) {
            return "MANAGER";
        }
        if ("MEMBER".equalsIgnoreCase(s) || "成员".equals(s)) {
            return "MEMBER";
        }
        if ("VIEWER".equalsIgnoreCase(s) || "查看者".equals(s)) {
            return "VIEWER";
        }
        return null;
    }

    public static String buildWhere(String projectId, String role, String keyword, String uid, boolean all) {
        List<String> w = new ArrayList<String>();
        w.add("p.del_flag=0");
        if (Db.isId(projectId)) {
            w.add("m.project_id=" + projectId);
        }
        String r = normRole(role);
        if (r != null) {
            w.add("m.role_code='" + r + "'");
        }
        if (keyword != null && !keyword.trim().isEmpty()) {
            String k = Db.esc(keyword);
            w.add("(p.project_no like '%" + k + "%' or p.name like '%" + k + "%'"
                    + " or u.user_name like '%" + k + "%' or u.login_id like '%" + k + "%'"
                    + " or u.dept_name like '%" + k + "%')");
        }
        return " where " + String.join(" and ", w) + ProjectDao.scope(uid, all);
    }

    public static List<Map<String, String>> list(String projectId, String role, String keyword,
                                                 String uid, boolean all) {
        return Db.query(BASE_SELECT + buildWhere(projectId, role, keyword, uid, all)
                + " order by p.id desc, field(m.role_code,'MANAGER','MEMBER','VIEWER'), m.id");
    }

    public static Map<String, String> get(String id) {
        if (!Db.isId(id)) {
            return null;
        }
        return Db.queryOne(BASE_SELECT + " where m.id=" + id);
    }

    // 修改成员角色与投入比例（PM-232）
    public static String update(String id, String role, String allocation) {
        if (!Db.isId(id)) {
            return "成员记录不存在";
        }
        String r = normRole(role);
        if (r == null) {
            return "项目角色不合法";
        }
        String a = allocation == null ? "" : allocation.trim();
        if (!a.matches("\\d{1,3}")) {
            return "投入比例必须是 0-100 的整数";
        }
        int v = Integer.parseInt(a);
        if (v < 0 || v > 100) {
            return "投入比例必须在 0-100 之间";
        }
        int n = Db.update("update pm_project_member set role_code='" + r + "', allocation=" + v
                + " where id=" + id);
        if (n <= 0) {
            return "成员记录不存在";
        }
        return null;
    }

    // 按角色统计人数与投入工时（PM-236）
    public static List<Map<String, String>> statsByRole(String uid, boolean all) {
        return Db.query("select m.role_code, count(*) as cnt, sum(m.allocation) as total_alloc,"
                + " round(sum(m.allocation) * 0.4, 1) as hours"
                + " from pm_project_member m join pm_project p on p.id=m.project_id"
                + " where p.del_flag=0" + ProjectDao.scope(uid, all)
                + " group by m.role_code"
                + " order by field(m.role_code,'MANAGER','MEMBER','VIEWER')");
    }

    // 导入一行成员名单；返回错误提示，成功返回 null
    public static String importRow(String projectNo, String loginId, String roleText,
                                   String allocText, String uid, boolean all) {
        if (projectNo == null || projectNo.trim().isEmpty()) {
            return "项目编号为空";
        }
        if (loginId == null || loginId.trim().isEmpty()) {
            return "账号为空";
        }
        Map<String, String> p = Db.queryOne("select id from pm_project where project_no='"
                + Db.esc(projectNo) + "' and del_flag=0");
        if (p == null) {
            return "项目编号不存在：" + projectNo;
        }
        String pid = p.get("id");
        if (!all) {
            // 非管理员只能导入自己负责或已加入的项目
            List<Map<String, String>> sel = ProjectDao.forSelect(uid, false);
            boolean found = false;
            for (Map<String, String> s : sel) {
                if (pid.equals(s.get("id"))) {
                    found = true;
                    break;
                }
            }
            if (!found) {
                return "无权导入该项目：" + projectNo;
            }
        }
        Map<String, String> u = Db.queryOne("select id from pm_user where login_id='"
                + Db.esc(loginId) + "' and del_flag=0");
        if (u == null) {
            return "账号不存在：" + loginId;
        }
        String role = normRole(roleText == null || roleText.trim().isEmpty() ? "成员" : roleText);
        if (role == null) {
            return "角色不合法：" + roleText;
        }
        String a = allocText == null ? "" : allocText.trim();
        if (a.endsWith("%")) {
            a = a.substring(0, a.length() - 1).trim();
        }
        int alloc = 100;
        if (!a.isEmpty()) {
            if (!a.matches("\\d{1,3}")) {
                return "投入比例不合法：" + allocText;
            }
            alloc = Integer.parseInt(a);
            if (alloc < 0 || alloc > 100) {
                return "投入比例超出 0-100：" + allocText;
            }
        }
        Db.update("insert into pm_project_member(project_id,user_id,role_code,allocation,join_date)"
                + " values(" + pid + "," + u.get("id") + ",'" + role + "'," + alloc + ",curdate())"
                + " on duplicate key update role_code=values(role_code), allocation=values(allocation)");
        return null;
    }
}
