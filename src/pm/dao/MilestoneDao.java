package pm.dao;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// 里程碑：项目节点/验收标准/完成状态/预警天数
public class MilestoneDao {

    private static final String BASE_SELECT =
            "select m.id,m.project_id,m.name,m.description,m.acceptance,m.due_date,m.actual_date,"
                    + " m.status,m.owner_id,m.warn_days,m.create_time,m.update_time,m.creator,"
                    + " ifnull(p.name,'') as project_name, ifnull(u.user_name,'未指定') as owner_name,"
                    + " datediff(m.due_date,curdate()) as days_left"
                    + " from pm_milestone m join pm_project p on p.id=m.project_id"
                    + " left join pm_user u on u.id=m.owner_id";

    public static String buildWhere(String projectId, String status, String keyword,
                                    String uid, boolean all) {
        List<String> w = new ArrayList<String>();
        w.add("m.del_flag=0 and p.del_flag=0");
        if (Db.isId(projectId)) {
            w.add("m.project_id=" + projectId);
        }
        if (status != null && status.matches("[A-Z]{3,10}")) {
            w.add("m.status='" + Db.esc(status) + "'");
        }
        if (keyword != null && !keyword.trim().isEmpty()) {
            String k = Db.esc(keyword);
            w.add("(m.name like '%" + k + "%' or m.description like '%" + k + "%'"
                    + " or m.acceptance like '%" + k + "%')");
        }
        return " where " + String.join(" and ", w) + ProjectDao.scope(uid, all);
    }

    public static List<Map<String, String>> list(String projectId, String status, String keyword,
                                                 String uid, boolean all) {
        return Db.query(BASE_SELECT + buildWhere(projectId, status, keyword, uid, all)
                + " order by m.due_date is null, m.due_date asc, m.id desc");
    }

    public static long count(String projectId, String status, String keyword,
                             String uid, boolean all) {
        return Db.queryLong("select count(*) from pm_milestone m join pm_project p on p.id=m.project_id"
                + buildWhere(projectId, status, keyword, uid, all));
    }

    public static Map<String, String> get(String id) {
        if (!Db.isId(id)) {
            return null;
        }
        return Db.queryOne(BASE_SELECT + " where m.id=" + id + " and m.del_flag=0");
    }

    public static String save(String id, Map<String, String> p) {
        String projectId = Db.isId(p.get("projectId")) ? p.get("projectId") : "0";
        String name = Db.esc(cut(p.get("name"), 255));
        String description = Db.esc(cut(p.get("description"), 2000));
        String acceptance = Db.esc(cut(p.get("acceptance"), 2000));
        String due = dateOrNull(p.get("dueDate"));
        String owner = Db.isId(p.get("ownerId")) ? p.get("ownerId") : "NULL";
        String status = norm(p.get("status"), "PENDING", "PENDING", "REACHED", "MISSED");
        int warn = parseInt(p.get("warnDays"), 3);
        warn = Math.max(0, Math.min(60, warn));

        String actual = dateOrNull(p.get("actualDate"));
        if ("REACHED".equals(status)) {
            if ("null".equals(actual)) {
                actual = "'" + Db.today() + "'";
            }
        } else {
            actual = "null";
        }

        if (Db.isId(id)) {
            Db.update("update pm_milestone set project_id=" + projectId
                    + ",name='" + name + "'"
                    + ",description='" + description + "'"
                    + ",acceptance='" + acceptance + "'"
                    + ",due_date=" + due
                    + ",actual_date=" + actual
                    + ",status='" + status + "'"
                    + ",owner_id=" + owner
                    + ",warn_days=" + warn
                    + ",update_time='" + Db.now() + "' where id=" + id);
            return id;
        }

        long newId = Db.insert("insert into pm_milestone(project_id,name,description,acceptance,"
                + "due_date,actual_date,status,owner_id,warn_days,create_time,creator,del_flag)"
                + " values(" + projectId + ",'" + name + "','" + description + "','" + acceptance
                + "'," + due + "," + actual + ",'" + status + "'," + owner + "," + warn
                + ",'" + Db.now() + "','" + Db.esc(p.get("creator")) + "',0)");
        return newId > 0 ? String.valueOf(newId) : "";
    }

    public static void setStatus(String id, String status) {
        if (!Db.isId(id) || status == null || !status.matches("[A-Z]{3,10}")) {
            return;
        }
        String actual = "REACHED".equals(status) ? "'" + Db.today() + "'" : "null";
        Db.update("update pm_milestone set status='" + Db.esc(status)
                + "',actual_date=" + actual
                + ",update_time='" + Db.now() + "' where id=" + id + " and del_flag=0");
    }

    public static void delete(String id) {
        if (Db.isId(id)) {
            Db.update("update pm_milestone set del_flag=1,update_time='" + Db.now()
                    + "' where id=" + id);
        }
    }

    public static String statusText(String v) {
        if ("REACHED".equals(v)) return "已达成";
        if ("MISSED".equals(v)) return "未达成";
        return "待达成";
    }

    private static String dateOrNull(String d) {
        return d != null && d.matches("\\d{4}-\\d{2}-\\d{2}") ? "'" + d + "'" : "null";
    }

    private static String norm(String v, String def, String... allowed) {
        if (v != null) {
            for (String a : allowed) {
                if (a.equals(v)) {
                    return v;
                }
            }
        }
        return def;
    }

    private static int parseInt(String v, int def) {
        try {
            return Integer.parseInt(v);
        } catch (Exception e) {
            return def;
        }
    }

    private static String cut(String v, int max) {
        if (v == null) {
            return "";
        }
        return v.length() > max ? v.substring(0, max) : v;
    }
}