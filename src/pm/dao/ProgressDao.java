package pm.dao;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

// 进度：项目/阶段/任务三级统计
public class ProgressDao {

    // 一次取项目下所有任务，Java 里建树，避免递归 SQL
    public static List<Map<String, String>> tasks(String projectId) {
        return Db.query(
                "select t.id,t.parent_id,t.title,t.status,t.progress,"
                        + " t.start_date,t.due_date,t.actual_end_date,"
                        + " t.estimate_hours,t.actual_hours,"
                        + " ifnull(u.user_name,'未分配') as assignee"
                        + " from pm_task t"
                        + " left join pm_user u on u.id=t.assignee_id"
                        + " where t.project_id=" + projectId + " and t.del_flag=0"
                        + " order by t.parent_id,t.id");
    }

    public static Map<String, Object> overview(String projectId, String todayText) {
        List<Map<String, String>> tasks = tasks(projectId);

        Map<String, Map<String, String>> byId =
                new LinkedHashMap<String, Map<String, String>>();
        for (Map<String, String> t : tasks) {
            byId.put(t.get("id"), t);
        }

        List<Map<String, String>> roots = new ArrayList<Map<String, String>>();
        Map<String, List<Map<String, String>>> children =
                new LinkedHashMap<String, List<Map<String, String>>>();

        for (Map<String, String> t : tasks) {
            String pid = s(t.get("parent_id"));
            if (pid.isEmpty() || "0".equals(pid) || !byId.containsKey(pid)) {
                roots.add(t);
            } else {
                List<Map<String, String>> list = children.get(pid);
                if (list == null) {
                    list = new ArrayList<Map<String, String>>();
                    children.put(pid, list);
                }
                list.add(t);
            }
        }

        LocalDate today = LocalDate.parse(todayText);
        List<Map<String, Object>> rows = new ArrayList<Map<String, Object>>();
        List<Map<String, String>> allLeaves = new ArrayList<Map<String, String>>();

        for (Map<String, String> root : roots) {
            allLeaves.addAll(leavesOf(root, children));
            appendTree(root, children, today, 0, rows);
        }

        double[] agg = aggregate(allLeaves, today);
        int done = 0;
        int delayed = 0;
        for (Map<String, String> t : allLeaves) {
            if ("DONE".equals(t.get("status"))) {
                done++;
            }
            if (overdueDays(t, today) > 0) {
                delayed++;
            }
        }
        double totalHours = 0;
        double doneHours = 0;
        for (Map<String, String> t : allLeaves) {
            double h = Math.max(0, number(t.get("estimate_hours")));
            totalHours += h;
            doneHours += h * progress(t) / 100.0;
        }

        List<Map<String, Object>> alerts = new ArrayList<Map<String, Object>>();
        for (Map<String, Object> r : rows) {
            if (!Boolean.TRUE.equals(r.get("leaf"))) {
                continue;
            }
            int od = ((Integer) r.get("overdue")).intValue();
            String st = String.valueOf(r.get("status"));
            Object dv = r.get("due_date");
            String due = dv == null ? "" : String.valueOf(dv);
            boolean soon = false;
            if (!"DONE".equals(st) && !"CANCELED".equals(st) && !due.isEmpty()) {
                try {
                    LocalDate d = LocalDate.parse(due);
                    long days = ChronoUnit.DAYS.between(today, d);
                    soon = days >= 0 && days <= 3;
                } catch (Exception e) {
                    // 日期格式不对不算预警
                }
            }
            if (od > 0 || soon) {
                alerts.add(r);
            }
        }
        Map<String, Object> out = new LinkedHashMap<String, Object>();
        out.put("actual", Double.valueOf(round1(agg[0])));
        out.put("planned", Double.valueOf(round1(agg[1])));
        out.put("deviation", Double.valueOf(round1(agg[0] - agg[1])));
        out.put("total", Integer.valueOf(allLeaves.size()));
        out.put("done", Integer.valueOf(done));
        out.put("delayed", Integer.valueOf(delayed));
        out.put("totalHours", Double.valueOf(round1(totalHours)));
        out.put("doneHours", Double.valueOf(round1(doneHours)));
        out.put("remainingHours", Double.valueOf(round1(totalHours - doneHours)));
        out.put("alerts", alerts);
        out.put("rows", rows);
        out.put("today", todayText);
        return out;
    }
    public static void saveSnapshot(String projectId, String dateText) {
        if (!Db.isId(projectId)) {
            return;
        }
        String date = dateText == null || dateText.isEmpty() ? Db.today() : dateText;
        if (!date.matches("\\d{4}-\\d{2}-\\d{2}")) {
            return;
        }
        Map<String, Object> o = overview(projectId, date);
        Db.update("insert into pm_progress_snapshot(project_id,snap_date,"
                + "actual_progress,planned_progress,deviation,"
                + "total_tasks,done_tasks,delayed_tasks,"
                + "total_hours,done_hours,remaining_hours,create_time) values("
                + projectId + ",'" + Db.esc(date) + "',"
                + o.get("actual") + "," + o.get("planned") + "," + o.get("deviation") + ","
                + o.get("total") + "," + o.get("done") + "," + o.get("delayed") + ","
                + o.get("totalHours") + "," + o.get("doneHours") + "," + o.get("remainingHours")
                + ",'" + Db.now() + "') on duplicate key update "
                + "actual_progress=values(actual_progress),"
                + "planned_progress=values(planned_progress),"
                + "deviation=values(deviation),"
                + "total_tasks=values(total_tasks),"
                + "done_tasks=values(done_tasks),"
                + "delayed_tasks=values(delayed_tasks),"
                + "total_hours=values(total_hours),"
                + "done_hours=values(done_hours),"
                + "remaining_hours=values(remaining_hours),"
                + "create_time=values(create_time)");
    }

    public static List<Map<String, String>> snapshots(String projectId, String from, String to) {
        if (!Db.isId(projectId)) {
            return new ArrayList<Map<String, String>>();
        }
        StringBuilder w = new StringBuilder(" where project_id=" + projectId);
        if (from != null && from.matches("\\d{4}-\\d{2}-\\d{2}")) {
            w.append(" and snap_date >= '").append(Db.esc(from)).append("'");
        }
        if (to != null && to.matches("\\d{4}-\\d{2}-\\d{2}")) {
            w.append(" and snap_date <= '").append(Db.esc(to)).append("'");
        }
        return Db.query("select id,project_id,snap_date,actual_progress,planned_progress,deviation,"
                + "total_tasks,done_tasks,delayed_tasks,total_hours,done_hours,remaining_hours,"
                + "create_time from pm_progress_snapshot" + w
                + " order by snap_date asc, id asc");
    }

    public static int snapshotAll(String dateText) {
        List<Map<String, String>> ps = Db.query(
                "select id from pm_project where del_flag=0");
        int n = 0;
        for (Map<String, String> p : ps) {
            saveSnapshot(p.get("id"), dateText);
            n++;
        }
        return n;
    }
    private static void appendTree(Map<String, String> t,
                                   Map<String, List<Map<String, String>>> children,
                                   LocalDate today, int level,
                                   List<Map<String, Object>> rows) {
        List<Map<String, String>> leaves = leavesOf(t, children);
        rows.add(row(t, leaves, today, level));

        List<Map<String, String>> kids = children.get(t.get("id"));
        if (kids != null) {
            for (Map<String, String> kid : kids) {
                appendTree(kid, children, today, level + 1, rows);
            }
        }
    }

    private static Map<String, Object> row(Map<String, String> t,
                                           List<Map<String, String>> leaves,
                                           LocalDate today, int level) {
        double[] agg = aggregate(leaves, today);
        boolean leaf = leaves.size() == 1
                && leaves.get(0).get("id").equals(t.get("id"));

        Map<String, Object> r = new LinkedHashMap<String, Object>();
        r.put("id", t.get("id"));
        r.put("parent_id", t.get("parent_id"));
        r.put("title", t.get("title"));
        r.put("assignee", t.get("assignee"));
        r.put("status", t.get("status"));
        r.put("start_date", t.get("start_date"));
        r.put("due_date", t.get("due_date"));
        r.put("actual_end_date", t.get("actual_end_date"));
        r.put("level", Integer.valueOf(level));
        r.put("leaf", Boolean.valueOf(leaf));
        r.put("actual", Double.valueOf(round1(agg[0])));
        r.put("planned", Double.valueOf(round1(agg[1])));
        r.put("deviation", Double.valueOf(round1(agg[0] - agg[1])));
        r.put("overdue", Integer.valueOf(leaf ? overdueDays(t, today) : 0));
        return r;
    }

    private static double[] aggregate(List<Map<String, String>> leaves, LocalDate today) {
        double actualWeight = 0;
        double plannedWeight = 0;
        double weightSum = 0;

        for (Map<String, String> t : leaves) {
            double w = weight(t);
            actualWeight += progress(t) / 100.0 * w;
            plannedWeight += plannedFraction(t, today) * w;
            weightSum += w;
        }

        if (weightSum <= 0) {
            return new double[]{0, 0};
        }
        return new double[]{
                actualWeight / weightSum * 100,
                plannedWeight / weightSum * 100
        };
    }

    // 只算叶子，父子不重复计数
    private static List<Map<String, String>> leavesOf(
            Map<String, String> t,
            Map<String, List<Map<String, String>>> children) {
        List<Map<String, String>> out = new ArrayList<Map<String, String>>();
        collect(t, children, out, new LinkedHashSet<String>());
        return out;
    }

    private static void collect(Map<String, String> t,
                                Map<String, List<Map<String, String>>> children,
                                List<Map<String, String>> out,
                                Set<String> seen) {
        if (!seen.add(t.get("id"))) {
            return;
        }
        List<Map<String, String>> kids = children.get(t.get("id"));
        if (kids == null || kids.isEmpty()) {
            out.add(t);
        } else {
            for (Map<String, String> kid : kids) {
                collect(kid, children, out, seen);
            }
        }
    }

    private static double plannedFraction(Map<String, String> t, LocalDate today) {
        String startText = s(t.get("start_date"));
        String dueText = s(t.get("due_date"));
        if (startText.isEmpty() || dueText.isEmpty()) {
            return 0;
        }
        try {
            LocalDate start = LocalDate.parse(startText);
            LocalDate due = LocalDate.parse(dueText);
            if (today.isBefore(start)) {
                return 0;
            }
            if (!today.isBefore(due)) {
                return 1;
            }
            long total = ChronoUnit.DAYS.between(start, due) + 1;
            long elapsed = ChronoUnit.DAYS.between(start, today) + 1;
            if (total <= 0) {
                return 0;
            }
            return Math.max(0, Math.min(1, elapsed * 1.0 / total));
        } catch (Exception e) {
            return 0;
        }
    }

    private static int overdueDays(Map<String, String> t, LocalDate today) {
        if ("DONE".equals(t.get("status")) || "CANCELED".equals(t.get("status"))) {
            return 0;
        }
        String dueText = s(t.get("due_date"));
        if (dueText.isEmpty()) {
            return 0;
        }
        try {
            LocalDate due = LocalDate.parse(dueText);
            if (!due.isBefore(today)) {
                return 0;
            }
            return (int) ChronoUnit.DAYS.between(due, today);
        } catch (Exception e) {
            return 0;
        }
    }

    private static double weight(Map<String, String> t) {
        double hours = number(t.get("estimate_hours"));
        return hours > 0 ? hours : 1;
    }

    private static int progress(Map<String, String> t) {
        int p = (int) number(t.get("progress"));
        return Math.max(0, Math.min(100, p));
    }

    private static double number(String v) {
        if (v == null || v.isEmpty()) {
            return 0;
        }
        try {
            return Double.parseDouble(v);
        } catch (Exception e) {
            return 0;
        }
    }

    private static String s(String v) {
        return v == null ? "" : v;
    }

    private static double round1(double v) {
        return Math.round(v * 10.0) / 10.0;
    }
}