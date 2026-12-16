package pm.dao;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

// 工时：任务工时记录与任务实际工时回写
public class WorklogDao {

    private static final String BASE_SELECT =
            "select w.id,w.project_id,w.task_id,w.user_id,w.user_name,w.work_date,w.hours,w.content,"
                    + " w.create_time,w.update_time,ifnull(p.name,'') as project_name,"
                    + " ifnull(t.title,'') as task_title,"
                    + " ifnull(u.user_name,w.user_name) as user_display"
                    + " from pm_worklog w join pm_project p on p.id=w.project_id"
                    + " join pm_task t on t.id=w.task_id"
                    + " left join pm_user u on u.id=w.user_id";

    public static String buildWhere(String projectId, String taskId, String userId,
                                    String from, String to, String uid, boolean all) {
        List<String> w = new ArrayList<String>();
        w.add("w.del_flag=0 and p.del_flag=0");
        if (Db.isId(projectId)) {
            w.add("w.project_id=" + projectId);
        }
        if (Db.isId(taskId)) {
            w.add("w.task_id=" + taskId);
        }
        if (Db.isId(userId)) {
            w.add("w.user_id=" + userId);
        }
        if (from != null && from.matches("\\d{4}-\\d{2}-\\d{2}")) {
            w.add("w.work_date >= '" + from + "'");
        }
        if (to != null && to.matches("\\d{4}-\\d{2}-\\d{2}")) {
            w.add("w.work_date <= '" + to + "'");
        }
        return " where " + String.join(" and ", w) + ProjectDao.scope(uid, all);
    }

    public static List<Map<String, String>> list(String projectId, String taskId, String userId,
                                                 String from, String to, String uid, boolean all) {
        return Db.query(BASE_SELECT + buildWhere(projectId, taskId, userId, from, to, uid, all)
                + " order by w.work_date desc, w.id desc limit 500");
    }

    public static long count(String projectId, String taskId, String userId,
                             String from, String to, String uid, boolean all) {
        return Db.queryLong("select count(*) from pm_worklog w join pm_project p on p.id=w.project_id"
                + buildWhere(projectId, taskId, userId, from, to, uid, all));
    }

    public static Map<String, String> summary(String projectId, String taskId, String userId,
                                              String from, String to, String uid, boolean all) {
        return Db.queryOne("select ifnull(sum(w.hours),0) as total_hours,count(*) as cnt"
                + " from pm_worklog w join pm_project p on p.id=w.project_id"
                + buildWhere(projectId, taskId, userId, from, to, uid, all));
    }

    public static List<Map<String, String>> tasks(String projectId) {
        if (!Db.isId(projectId)) {
            return new ArrayList<Map<String, String>>();
        }
        return Db.query("select t.id,t.title,t.status,t.estimate_hours,t.actual_hours,"
                + " t.deviation_reason,"
                + " ifnull(t.actual_hours - t.estimate_hours,0) as deviation_hours"
                + " from pm_task t where t.project_id=" + projectId
                + " and t.del_flag=0 order by t.parent_id,t.id");
    }

    public static Map<String, String> get(String id) {
        if (!Db.isId(id)) {
            return null;
        }
        return Db.queryOne(BASE_SELECT + " where w.id=" + id + " and w.del_flag=0");
    }

    public static String save(String id, Map<String, String> p, String userId, String userName) {
        String taskId = Db.isId(p.get("taskId")) ? p.get("taskId") : "0";
        String projectId = Db.isId(p.get("projectId")) ? p.get("projectId") : "0";
        String workDate = dateOrNull(p.get("workDate"));
        String hours = hoursText(p.get("hours"));
        String content = Db.esc(cut(p.get("content"), 1000));

        String oldTask = "";
        if (Db.isId(id)) {
            Map<String, String> old = Db.queryOne(
                    "select task_id from pm_worklog where id=" + id);
            if (old != null) {
                oldTask = old.get("task_id");
            }
            Db.update("update pm_worklog set project_id=" + projectId
                    + ",task_id=" + taskId
                    + ",work_date=" + workDate
                    + ",hours=" + hours
                    + ",content='" + content + "'"
                    + ",update_time='" + Db.now() + "' where id=" + id);
            if (Db.isId(oldTask) && !oldTask.equals(taskId)) {
                syncTaskHours(oldTask);
            }
            syncTaskHours(taskId);
            return id;
        }

        String uid = Db.isId(userId) ? userId : "NULL";
        long newId = Db.insert("insert into pm_worklog(project_id,task_id,user_id,user_name,"
                + "work_date,hours,content,create_time,del_flag) values("
                + projectId + "," + taskId + "," + uid + ",'" + Db.esc(userName)
                + "'," + workDate + "," + hours + ",'" + content + "','" + Db.now() + "',0)");
        syncTaskHours(taskId);
        return newId > 0 ? String.valueOf(newId) : "";
    }

    public static void delete(String id) {
        if (!Db.isId(id)) {
            return;
        }
        Map<String, String> old = Db.queryOne(
                "select task_id from pm_worklog where id=" + id);
        Db.update("update pm_worklog set del_flag=1,update_time='" + Db.now()
                + "' where id=" + id);
        if (old != null) {
            syncTaskHours(old.get("task_id"));
        }
    }

    // 回写 pm_task.actual_hours = 该任务未删除工时之和
    public static void syncTaskHours(String taskId) {
        if (!Db.isId(taskId)) {
            return;
        }
        Map<String, String> row = Db.queryOne("select ifnull(sum(hours),0) as total"
                + " from pm_worklog where task_id=" + taskId + " and del_flag=0");
        double total = 0;
        if (row != null) {
            try {
                total = Double.parseDouble(row.get("total"));
            } catch (Exception ignore) {
            }
        }
        Db.update("update pm_task set actual_hours="
                + String.format(Locale.US, "%.1f", total)
                + ",update_time='" + Db.now() + "' where id=" + taskId);
    }

    private static String dateOrNull(String d) {
        return d != null && d.matches("\\d{4}-\\d{2}-\\d{2}") ? "'" + d + "'" : "null";
    }

    private static String hoursText(String v) {
        try {
            double d = Double.parseDouble(v);
            d = Math.max(0.1, Math.min(24.0, d));
            return String.format(Locale.US, "%.1f", d);
        } catch (Exception e) {
            return "1.0";
        }
    }

    private static String cut(String v, int max) {
        if (v == null) {
            return "";
        }
        return v.length() > max ? v.substring(0, max) : v;
    }
}