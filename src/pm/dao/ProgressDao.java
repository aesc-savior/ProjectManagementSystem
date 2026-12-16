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

        Map<String, Object> out = new LinkedHashMap<String, Object>();
        out.put("actual", Double.valueOf(round1(agg[0])));
        out.put("planned", Double.valueOf(round1(agg[1])));
        out.put("deviation", Double.valueOf(round1(agg[0] - agg[1])));
        out.put("total", Integer.valueOf(allLeaves.size()));
        out.put("done", Integer.valueOf(done));
        out.put("delayed", Integer.valueOf(delayed));
        out.put("rows", rows);
        out.put("today", todayText);
        return out;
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