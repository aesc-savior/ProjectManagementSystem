package pm.dao;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

// 任务依赖：前置/后置、环检测、并行判断、分层图
public class TaskDependencyDao {

    private static final String EDGE_SELECT =
            "select d.id,d.project_id,d.task_id,d.pre_task_id,d.dep_type,d.lag_days,"
                    + " d.create_time,d.creator,"
                    + " t.title as task_title,t.status as task_status,t.due_date as task_due,"
                    + " ifnull(u.user_name,'未分配') as assignee,"
                    + " p.title as pre_title,p.status as pre_status"
                    + " from pm_task_dependency d"
                    + " join pm_task t on t.id=d.task_id"
                    + " join pm_task p on p.id=d.pre_task_id"
                    + " left join pm_user u on u.id=t.assignee_id";

    public static List<Map<String, String>> list(String projectId) {
        if (!Db.isId(projectId)) {
            return new ArrayList<Map<String, String>>();
        }
        return Db.query(EDGE_SELECT + " where d.project_id=" + projectId
                + " and t.del_flag=0 and p.del_flag=0"
                + " order by d.pre_task_id,d.task_id");
    }

    public static List<Map<String, String>> predecessors(String taskId) {
        if (!Db.isId(taskId)) {
            return new ArrayList<Map<String, String>>();
        }
        return Db.query(EDGE_SELECT + " where d.task_id=" + taskId
                + " and t.del_flag=0 and p.del_flag=0 order by d.id");
    }

    // 返回 null 表示成功，否则返回中文错误
    public static String add(String projectId, String taskId, String preTaskId,
                             String depType, String lagDays, String creator) {
        if (!Db.isId(projectId) || !Db.isId(taskId) || !Db.isId(preTaskId)) {
            return "请选择项目和前后置任务";
        }
        if (taskId.equals(preTaskId)) {
            return "任务不能依赖自己";
        }

        Map<String, String> t = Db.queryOne(
                "select project_id,title from pm_task where id=" + taskId + " and del_flag=0");
        Map<String, String> p = Db.queryOne(
                "select project_id,title from pm_task where id=" + preTaskId + " and del_flag=0");
        if (t == null || p == null) {
            return "任务不存在";
        }
        if (!projectId.equals(t.get("project_id"))
                || !projectId.equals(p.get("project_id"))) {
            return "只能在同一项目内设置依赖";
        }

        long dup = Db.queryLong("select count(*) from pm_task_dependency"
                + " where task_id=" + taskId + " and pre_task_id=" + preTaskId);
        if (dup > 0) {
            return "该依赖已存在";
        }

        // 加 pre -> task 之前，先看 task 是否已经能走到 pre
        if (hasPath(taskId, preTaskId)) {
            return "会形成循环依赖，不能添加";
        }

        String type = ("SS".equals(depType) || "FF".equals(depType) || "SF".equals(depType))
                ? depType : "FS";
        int lag = parseInt(lagDays, 0);
        if (lag < 0) {
            lag = 0;
        }
        if (lag > 365) {
            lag = 365;
        }

        Db.update("insert into pm_task_dependency(project_id,task_id,pre_task_id,"
                + "dep_type,lag_days,create_time,creator) values("
                + projectId + "," + taskId + "," + preTaskId + ",'" + type + "',"
                + lag + ",'" + Db.now() + "','" + Db.esc(creator) + "')");
        return null;
    }

    public static boolean delete(String id, String projectId) {
        if (!Db.isId(id) || !Db.isId(projectId)) {
            return false;
        }
        return Db.update("delete from pm_task_dependency where id=" + id
                + " and project_id=" + projectId) > 0;
    }

    public static void deleteByTask(String taskId) {
        if (Db.isId(taskId)) {
            Db.update("delete from pm_task_dependency where task_id=" + taskId
                    + " or pre_task_id=" + taskId);
        }
    }

    // from 沿后置方向能否到 to；用于加边前判环
    public static boolean hasPath(String from, String to) {
        if (!Db.isId(from) || !Db.isId(to)) {
            return false;
        }
        Set<String> seen = new HashSet<String>();
        List<String> queue = new ArrayList<String>();
        queue.add(from);
        seen.add(from);

        for (int i = 0; i < queue.size() && i < 2000; i++) {
            String cur = queue.get(i);
            List<Map<String, String>> next = Db.query(
                    "select task_id from pm_task_dependency where pre_task_id=" + cur);
            for (Map<String, String> row : next) {
                String n = row.get("task_id");
                if (to.equals(n)) {
                    return true;
                }
                if (seen.add(n)) {
                    queue.add(n);
                }
            }
        }
        return false;
    }

    // 图节点：任务 + 层级 level
    public static List<Map<String, String>> nodes(String projectId) {
        if (!Db.isId(projectId)) {
            return new ArrayList<Map<String, String>>();
        }
        List<Map<String, String>> tasks = Db.query(
                "select t.id,t.title,t.status,t.progress,t.due_date,"
                        + " ifnull(u.user_name,'未分配') as assignee"
                        + " from pm_task t left join pm_user u on u.id=t.assignee_id"
                        + " where t.project_id=" + projectId + " and t.del_flag=0"
                        + " order by t.id");
        Map<String, Integer> levelMap = levels(tasks, list(projectId));
        for (Map<String, String> t : tasks) {
            Integer lv = levelMap.get(t.get("id"));
            t.put("level", String.valueOf(lv == null ? 0 : lv));
        }
        return tasks;
    }

    // Kahn 拓扑分层；有环的异常数据放最后一层
    private static Map<String, Integer> levels(List<Map<String, String>> tasks,
                                               List<Map<String, String>> edges) {
        Map<String, Integer> indegree = new LinkedHashMap<String, Integer>();
        Map<String, List<String>> next = new HashMap<String, List<String>>();
        for (Map<String, String> t : tasks) {
            indegree.put(t.get("id"), 0);
            next.put(t.get("id"), new ArrayList<String>());
        }
        for (Map<String, String> e : edges) {
            String pre = e.get("pre_task_id");
            String task = e.get("task_id");
            if (!indegree.containsKey(pre) || !indegree.containsKey(task)) {
                continue;
            }
            next.get(pre).add(task);
            indegree.put(task, indegree.get(task) + 1);
        }

        List<String> queue = new ArrayList<String>();
        Map<String, Integer> level = new HashMap<String, Integer>();
        for (Map.Entry<String, Integer> e : indegree.entrySet()) {
            if (e.getValue() == 0) {
                queue.add(e.getKey());
                level.put(e.getKey(), 0);
            }
        }
        for (int i = 0; i < queue.size(); i++) {
            String cur = queue.get(i);
            int lv = level.get(cur);
            for (String n : next.get(cur)) {
                Integer old = level.get(n);
                if (old == null || old < lv + 1) {
                    level.put(n, lv + 1);
                }
                indegree.put(n, indegree.get(n) - 1);
                if (indegree.get(n) == 0) {
                    queue.add(n);
                }
            }
        }

        int max = 0;
        for (Integer v : level.values()) {
            if (v > max) {
                max = v;
            }
        }
        for (Map<String, String> t : tasks) {
            if (!level.containsKey(t.get("id"))) {
                level.put(t.get("id"), max + 1);
            }
        }
        return level;
    }

    // 与 taskId 没有直接/间接依赖的任务，即“可并行”
    public static List<Map<String, String>> parallel(String projectId, String taskId) {
        List<Map<String, String>> result = new ArrayList<Map<String, String>>();
        if (!Db.isId(projectId) || !Db.isId(taskId)) {
            return result;
        }
        List<Map<String, String>> all = nodes(projectId);
        boolean exists = false;
        for (Map<String, String> t : all) {
            if (taskId.equals(t.get("id"))) {
                exists = true;
                break;
            }
        }
        if (!exists) {
            return result;
        }

        Set<String> related = new HashSet<String>();
        related.add(taskId);
        collect(taskId, true, related);
        collect(taskId, false, related);
        for (Map<String, String> t : all) {
            if (!related.contains(t.get("id"))) {
                result.add(t);
            }
        }
        return result;
    }

    private static void collect(String start, boolean forward, Set<String> seen) {
        List<String> queue = new ArrayList<String>();
        queue.add(start);
        for (int i = 0; i < queue.size() && i < 2000; i++) {
            String cur = queue.get(i);
            String sql = forward
                    ? "select task_id from pm_task_dependency where pre_task_id="
                    : "select pre_task_id from pm_task_dependency where task_id=";
            List<Map<String, String>> rows = Db.query(sql + cur);
            for (Map<String, String> r : rows) {
                String n = forward ? r.get("task_id") : r.get("pre_task_id");
                if (seen.add(n)) {
                    queue.add(n);
                }
            }
        }
    }

    private static int parseInt(String s, int def) {
        try {
            return Integer.parseInt(s);
        } catch (Exception e) {
            return def;
        }
    }
}