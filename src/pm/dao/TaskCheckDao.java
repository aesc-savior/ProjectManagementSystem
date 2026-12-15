package pm.dao;

import java.util.List;
import java.util.Map;

// 任务检查项：勾选后自动重算任务进度
public class TaskCheckDao {

    public static List<Map<String, String>> list(String taskId) {
        if (!Db.isId(taskId)) {
            return java.util.Collections.emptyList();
        }
        return Db.query("select id,task_id,item,done_flag,sort_no,create_time"
                + " from pm_task_check where task_id=" + taskId
                + " order by sort_no,id");
    }

    public static int[] stats(String taskId) {
        Map<String, String> r = Db.queryOne("select count(*) as n,"
                + " sum(case when done_flag=1 then 1 else 0 end) as d"
                + " from pm_task_check where task_id=" + taskId);
        int total = r == null ? 0 : parseInt(r.get("n"));
        int done = r == null ? 0 : parseInt(r.get("d"));
        return new int[]{total, done};
    }

    public static long add(String taskId, String item) {
        if (!Db.isId(taskId) || item == null || item.trim().isEmpty()) {
            return 0;
        }
        Map<String, String> max = Db.queryOne("select ifnull(max(sort_no),0)+1 as n"
                + " from pm_task_check where task_id=" + taskId);
        int sort = max == null ? 1 : parseInt(max.get("n"));
        long id = Db.insert("insert into pm_task_check(task_id,item,done_flag,sort_no,create_time)"
                + " values(" + taskId + ",'" + Db.esc(cut(item, 255)) + "',0," + sort
                + ",'" + Db.now() + "')");
        recalc(taskId);
        return id;
    }

    public static void toggle(String taskId, String checkId, boolean checked) {
        if (!Db.isId(taskId) || !Db.isId(checkId)) {
            return;
        }
        Db.update("update pm_task_check set done_flag=" + (checked ? 1 : 0)
                + ",update_time='" + Db.now() + "'"
                + " where id=" + checkId + " and task_id=" + taskId);
        recalc(taskId);
    }

    public static void remove(String taskId, String checkId) {
        if (!Db.isId(taskId) || !Db.isId(checkId)) {
            return;
        }
        Db.update("delete from pm_task_check where id=" + checkId + " and task_id=" + taskId);
        recalc(taskId);
    }

    // 检查项百分比 -> 任务进度
    public static void recalc(String taskId) {
        if (!Db.isId(taskId)) {
            return;
        }
        Map<String, String> t = TaskDao.get(taskId);
        if (t == null) {
            return;
        }
        String st = s(t.get("status"));
        if ("CANCELED".equals(st)) {
            return;
        }
        int[] c = stats(taskId);
        if (c[0] == 0) {
            return;
        }
        int p = (int) Math.round(c[1] * 100.0 / c[0]);
        String next = st;
        if (p >= 100) {
            next = "DONE";
        } else if ("DONE".equals(st) || "DOING".equals(st)) {
            next = "DOING";
        } else if ("TODO".equals(st) && p > 0) {
            next = "DOING";
        }
        // PAUSED 保持 PAUSED，只改进度
        Db.update("update pm_task set progress=" + p + ",progress_mode='CHECKLIST',"
                + "status='" + next + "',update_time='" + Db.now() + "' where id=" + taskId);
        if (!st.equals(next)) {
            TaskStatusLogDao.add(taskId, "CHECK", st, next, p, "检查项自动计算", "", "系统");
        }
        TaskDao.rollup(t.get("parent_id"));
    }

    private static int parseInt(String s) {
        try {
            return Integer.parseInt(s);
        } catch (Exception e) {
            return 0;
        }
    }

    private static String s(String v) {
        return v == null ? "" : v;
    }

    private static String cut(String s, int max) {
        if (s == null) {
            return "";
        }
        s = s.trim();
        return s.length() > max ? s.substring(0, max) : s;
    }
}