package pm.dao;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

// 任务：创建/分配/编辑/删除/进度/WBS/查询
public class TaskDao {

    private static final String BASE_SELECT =
            "select t.id,t.project_id,t.parent_id,t.title,t.description,t.assignee_id,"
                    + " t.priority,t.status,t.progress,t.progress_mode,t.pause_reason,"
                    + " t.pause_time,t.resume_time,t.pause_status,t.start_date,t.due_date,"
                    + " t.estimate_hours,t.actual_hours,t.required_role,t.required_skill,"
                    + " t.create_time,t.update_time,t.creator,"
                    + " p.project_no,p.name as project_name,"
                    + " ifnull(u.user_name,'未分配') as assignee,"
                    + " ifnull(pt.title,'') as parent_title,"
                    + " (select count(*) from pm_task_member tm where tm.task_id=t.id) as member_count,"
                    + " (select count(*) from pm_task_member tm where tm.task_id=t.id and tm.user_id=%UID%) as my_member"
                    + " from pm_task t join pm_project p on p.id=t.project_id"
                    + " left join pm_user u on u.id=t.assignee_id"
                    + " left join pm_task pt on pt.id=t.parent_id";

    public static String buildWhere(String keyword, String projectId, String assigneeId,
                                    String status, String uid, boolean all) {
        List<String> w = new ArrayList<String>();
        w.add("t.del_flag=0 and p.del_flag=0");
        if (notBlank(keyword)) {
            String k = Db.esc(keyword);
            w.add("(t.title like '%" + k + "%' or t.description like '%" + k + "%')");
        }
        if (Db.isId(projectId)) {
            w.add("t.project_id=" + projectId);
        }
        if (Db.isId(assigneeId)) {
            w.add("t.assignee_id=" + assigneeId);
        }
        if (notBlank(status) && status.matches("[A-Z]{3,10}")) {
            w.add("t.status='" + status + "'");
        }
        return " where " + String.join(" and ", w) + ProjectDao.scope(uid, all);
    }

    private static String orderBy(String sort) {
        if ("due".equals(sort)) {
            return " order by t.due_date is null, t.due_date asc, t.id desc";
        }
        if ("progress".equals(sort)) {
            return " order by t.progress desc, t.id desc";
        }
        return " order by t.project_id desc, t.parent_id, t.id";
    }

    public static List<Map<String, String>> list(String keyword, String projectId, String assigneeId,
                                                 String status, String sort, int page, int size,
                                                 String uid, boolean all) {
        int offset = Math.max(0, (page - 1) * size);
        String base = BASE_SELECT.replace("%UID%", Db.isId(uid) ? uid : "0");
        return Db.query(base + buildWhere(keyword, projectId, assigneeId, status, uid, all)
                + orderBy(sort) + " limit " + offset + "," + size);
    }
    // 导出用：条件与 list 完全一致，只是不分页
    public static List<Map<String, String>> listAll(String keyword, String projectId,
                                                    String assigneeId, String status,
                                                    String sort, String uid, boolean all) {
        String base = BASE_SELECT.replace("%UID%", Db.isId(uid) ? uid : "0");
        return Db.query(base + buildWhere(keyword, projectId, assigneeId, status, uid, all)
                + orderBy(sort));
    }
    public static long count(String keyword, String projectId, String assigneeId, String status,
                             String uid, boolean all) {
        return Db.queryLong("select count(*) from pm_task t join pm_project p on p.id=t.project_id"
                + buildWhere(keyword, projectId, assigneeId, status, uid, all));
    }

    public static Map<String, String> get(String id, String uid) {
        if (!Db.isId(id)) {
            return null;
        }
        String base = BASE_SELECT.replace("%UID%", Db.isId(uid) ? uid : "0");
        return Db.queryOne(base + " where t.id=" + id + " and t.del_flag=0");
    }

    public static Map<String, String> get(String id) {
        return get(id, "0");
    }

    // 新增或修改；返回任务 id
    public static String save(String id, Map<String, String> p) {
        String projectId = Db.isId(p.get("projectId")) ? p.get("projectId") : "0";
        String parentId = Db.isId(p.get("parentId")) ? p.get("parentId") : "0";
        String title = Db.esc(cut(p.get("title"), 255));
        String desc = Db.esc(cut(p.get("description"), 2000));
        String assignee = Db.isId(p.get("assigneeId")) ? p.get("assigneeId") : "NULL";
        String priority = norm(p.get("priority"), "MID", "HIGH", "MID", "LOW");

        String start = Db.esc(p.get("startDate"));
        String due = Db.esc(p.get("dueDate"));
        String estimate = numberOrZero(p.get("estimateHours"));
        String actual = numberOrZero(p.get("actualHours"));

        String reqRole = p.get("requiredRole");
        String roleSql = ("MANAGER".equals(reqRole) || "MEMBER".equals(reqRole))
                ? "'" + reqRole + "'" : "NULL";
        String reqSkill = cut(p.get("requiredSkill"), 50);
        String skillSql = reqSkill.isEmpty() ? "NULL" : "'" + Db.esc(reqSkill) + "'";

        String oldParent = "0";
        if (Db.isId(id)) {
            Map<String, String> old = Db.queryOne("select parent_id from pm_task where id=" + id);
            if (old != null && Db.isId(old.get("parent_id"))) {
                oldParent = old.get("parent_id");
            }

            StringBuilder sql = new StringBuilder("update pm_task set");
            sql.append(" project_id=").append(projectId);
            sql.append(", parent_id=").append(parentId);
            sql.append(", title='").append(title).append("'");
            sql.append(", description='").append(desc).append("'");
            sql.append(", assignee_id=").append(assignee);
            sql.append(", priority='").append(priority).append("'");
            sql.append(", start_date=").append(dateOrNull(start));
            sql.append(", due_date=").append(dateOrNull(due));
            sql.append(", estimate_hours=").append(estimate);
            sql.append(", actual_hours=").append(actual);
            sql.append(", required_role=").append(roleSql);
            sql.append(", required_skill=").append(skillSql);
            sql.append(", update_time='").append(Db.now()).append("'");
            sql.append(" where id=").append(id);
            Db.update(sql.toString());
            rollup(oldParent);
            rollup(parentId);
            return id;
        }

        long newId = Db.insert("insert into pm_task(project_id,parent_id,title,description,assignee_id,"
                + "priority,status,progress,start_date,due_date,estimate_hours,actual_hours,"
                + "required_role,required_skill,create_time,creator,del_flag) values("
                + projectId + "," + parentId + ",'" + title + "','" + desc + "'," + assignee + ",'"
                + priority + "','TODO',0," + dateOrNull(start) + ","
                + dateOrNull(due) + "," + estimate + "," + actual + "," + roleSql + "," + skillSql + ",'"
                + Db.now() + "','" + Db.esc(p.get("creator")) + "',0)");
        rollup(parentId);
        return newId > 0 ? String.valueOf(newId) : "";
    }

    // 甘特图拖拽
    public static int updateDates(String id, String start, String due) {
        if (!Db.isId(id)) {
            return 0;
        }
        start = start == null ? "" : start.trim();
        due = due == null ? "" : due.trim();
        if (!start.matches("\\d{4}-\\d{2}-\\d{2}")
                || !due.matches("\\d{4}-\\d{2}-\\d{2}")
                || due.compareTo(start) < 0) {
            return 0;
        }
        return Db.update("update pm_task set start_date=" + dateOrNull(start)
                + ", due_date=" + dateOrNull(due)
                + ", update_time='" + Db.now() + "' where id=" + id + " and del_flag=0");
    }

    public static String updateProgress(String id, int progress, String actualHours) {
        return updateProgress(id, progress, actualHours, "", "", "");
    }

    public static String updateProgress(String id, int progress, String actualHours,
                                        String reason, String uid, String name) {
        if (!Db.isId(id)) {
            return "任务不存在";
        }
        Map<String, String> t = Db.queryOne("select status,progress,parent_id"
                + " from pm_task where id=" + id + " and del_flag=0");
        if (t == null) {
            return "任务不存在";
        }
        String oldStatus = s(t.get("status"));
        if ("CANCELED".equals(oldStatus)) {
            return "已取消任务不能更新进度";
        }
        progress = Math.max(0, Math.min(100, progress));
        String status;
        if ("PAUSED".equals(oldStatus)) {
            status = "PAUSED";
        } else if (progress >= 100) {
            status = "DONE";
        } else if (progress == 0) {
            status = "TODO";
        } else {
            status = "DOING";
        }
        String actual = numberOrZero(actualHours);
        Db.update("update pm_task set progress=" + progress + ",progress_mode='MANUAL',"
                + "status='" + status + "',actual_hours=" + actual + ","
                + "update_time='" + Db.now() + "' where id=" + id);
        if (!oldStatus.equals(status) || parseInt(t.get("progress"), 0) != progress) {
            TaskStatusLogDao.add(id, "PROGRESS", oldStatus, status, progress,
                    reason, uid, name);
        }
        rollup(t.get("parent_id"));
        return "";
    }
    // 父任务进度 = 子任务平均进度
    public static void rollup(String parentId) {
        if (!Db.isId(parentId) || "0".equals(parentId)) {
            return;
        }
        Map<String, String> parent = Db.queryOne("select status,parent_id"
                + " from pm_task where id=" + parentId + " and del_flag=0");
        if (parent == null) {
            return;
        }
        String pst = s(parent.get("status"));
        if ("CANCELED".equals(pst)) {
            return;
        }
        Map<String, String> agg = Db.queryOne("select count(*) as n,"
                + "ifnull(round(avg(progress)),0) as p,"
                + " sum(case when status='DONE' then 1 else 0 end) as d"
                + " from pm_task where parent_id=" + parentId + " and del_flag=0");
        if (agg == null || "0".equals(agg.get("n"))) {
            return;
        }
        int p = parseInt(agg.get("p"), 0);

        // 暂停中的父任务只同步进度，不改状态
        if ("PAUSED".equals(pst)) {
            Db.update("update pm_task set progress=" + p
                    + ",update_time='" + Db.now() + "' where id=" + parentId);
            return;
        }
        // 父任务已经手工完成，不自动重开
        if ("DONE".equals(pst)) {
            return;
        }

        String status = p >= 100 ? "DONE" : (p > 0 ? "DOING" : "TODO");
        Db.update("update pm_task set progress=" + p + ",status='" + status
                + "',update_time='" + Db.now() + "' where id=" + parentId);
        rollup(parent.get("parent_id"));
    }
    // 暂停：记录原因、暂停前状态和时间
    public static String pause(String id, String reason, String uid, String name) {
        if (!Db.isId(id)) {
            return "任务不存在";
        }
        Map<String, String> t = Db.queryOne("select status,progress,parent_id"
                + " from pm_task where id=" + id + " and del_flag=0");
        if (t == null) {
            return "任务不存在";
        }
        String st = s(t.get("status"));
        if ("PAUSED".equals(st)) {
            return "";
        }
        if ("DONE".equals(st) || "CANCELED".equals(st)) {
            return "已完成或已取消任务不能暂停";
        }
        if (reason == null || reason.trim().isEmpty()) {
            return "暂停原因必填";
        }
        Db.update("update pm_task set pause_status='" + st + "',"
                + "pause_reason='" + Db.esc(cut(reason, 500)) + "',"
                + "pause_time='" + Db.now() + "',status='PAUSED',"
                + "update_time='" + Db.now() + "' where id=" + id);
        TaskStatusLogDao.add(id, "PAUSE", st, "PAUSED",
                parseInt(t.get("progress"), 0), reason, uid, name);
        return "";
    }

    // 恢复：回到暂停前状态；截止日期默认按暂停天数顺延
    public static String resume(String id, String newDue, String reason,
                                String uid, String name) {
        if (!Db.isId(id)) {
            return "任务不存在";
        }
        Map<String, String> t = Db.queryOne("select status,pause_status,pause_time,"
                + "due_date,parent_id,progress from pm_task"
                + " where id=" + id + " and del_flag=0");
        if (t == null) {
            return "任务不存在";
        }
        if (!"PAUSED".equals(s(t.get("status")))) {
            return "只有暂停中的任务才能恢复";
        }
        String back = s(t.get("pause_status"));
        if (back.isEmpty() || "PAUSED".equals(back)) {
            back = "DOING";
        }
        String due = newDue == null ? "" : newDue.trim();
        if (!due.matches("\\d{4}-\\d{2}-\\d{2}")) {
            due = shiftDue(t.get("pause_time"), t.get("due_date"));
        }
        if (due.isEmpty()) {
            due = s(t.get("due_date"));
        }
        Db.update("update pm_task set status='" + back + "',"
                + "pause_status=NULL,pause_reason=NULL,"
                + "resume_time='" + Db.now() + "',"
                + "due_date=" + dateOrNull(due) + ","
                + "update_time='" + Db.now() + "' where id=" + id);
        TaskStatusLogDao.add(id, "RESUME", "PAUSED", back,
                parseInt(t.get("progress"), 0), reason, uid, name);
        rollup(t.get("parent_id"));
        return "";
    }

    // 暂停天数 -> 建议的新截止日期
    public static String proposedResumeDue(String id) {
        if (!Db.isId(id)) {
            return "";
        }
        Map<String, String> t = Db.queryOne("select pause_time,due_date"
                + " from pm_task where id=" + id);
        if (t == null) {
            return "";
        }
        return shiftDue(t.get("pause_time"), t.get("due_date"));
    }

    private static String shiftDue(String pauseTime, String due) {
        if (due == null || due.isEmpty()) {
            return "";
        }
        long days = 1;
        try {
            java.time.LocalDateTime p = java.time.LocalDateTime.parse(
                    s(pauseTime).replace(' ', 'T'));
            long mins = java.time.Duration.between(p, java.time.LocalDateTime.now()).toMinutes();
            days = Math.max(1, (mins + 1439) / 1440);
        } catch (Exception e) {
            days = 1;
        }
        try {
            return java.time.LocalDate.parse(due).plusDays(days).toString();
        } catch (Exception e) {
            return due;
        }
    }

    // 状态机入口：完成走进度 100，暂停走 pause，取消必须填原因
    public static String changeStatus(String id, String to, String reason,
                                      String uid, String name) {
        if (!Db.isId(id)) {
            return "任务不存在";
        }
        Map<String, String> t = Db.queryOne("select status,progress,parent_id"
                + " from pm_task where id=" + id + " and del_flag=0");
        if (t == null) {
            return "任务不存在";
        }
        String from = s(t.get("status"));
        to = s(to);
        if (from.equals(to)) {
            return "";
        }
        if (!canGo(from, to)) {
            return "不能从 " + from + " 变到 " + to;
        }
        if ("PAUSED".equals(to)) {
            return pause(id, reason, uid, name);
        }
        if ("PAUSED".equals(from)) {
            if ("CANCELED".equals(to)) {
                return cancelTask(id, to, reason, from, t, uid, name);
            }
            return resume(id, "", reason, uid, name);
        }
        if ("DONE".equals(to)) {
            return updateProgress(id, 100, s(t.get("progress")), reason, uid, name);
        }
        if ("CANCELED".equals(to)) {
            return cancelTask(id, to, reason, from, t, uid, name);
        }
        int p = parseInt(t.get("progress"), 0);
        if ("TODO".equals(to)) {
            p = 0;
        } else if ("DOING".equals(to) && "DONE".equals(from)) {
            p = Math.min(99, p);
        }
        Db.update("update pm_task set status='" + to + "',progress=" + p
                + ",update_time='" + Db.now() + "' where id=" + id);
        TaskStatusLogDao.add(id, "STATUS", from, to, p, reason, uid, name);
        rollup(t.get("parent_id"));
        return "";
    }

    private static String cancelTask(String id, String to, String reason, String from,
                                     Map<String, String> t, String uid, String name) {
        if (reason == null || reason.trim().isEmpty()) {
            return "取消原因必填";
        }
        Db.update("update pm_task set status='CANCELED',update_time='"
                + Db.now() + "' where id=" + id);
        TaskStatusLogDao.add(id, "STATUS", from, to,
                parseInt(t.get("progress"), 0), reason, uid, name);
        return "";
    }

    private static boolean canGo(String from, String to) {
        if (from.equals(to)) {
            return true;
        }
        if ("TODO".equals(from)) {
            return "DOING".equals(to) || "PAUSED".equals(to) || "CANCELED".equals(to);
        }
        if ("DOING".equals(from)) {
            return "TODO".equals(to) || "PAUSED".equals(to)
                    || "DONE".equals(to) || "CANCELED".equals(to);
        }
        if ("PAUSED".equals(from)) {
            return "DOING".equals(to) || "TODO".equals(to) || "CANCELED".equals(to);
        }
        if ("DONE".equals(from)) {
            return "DOING".equals(to);
        }
        return false;
    }
    public static String delete(String id) {
        if (!Db.isId(id)) {
            return "任务编号不合法";
        }
        long children = Db.queryLong("select count(*) from pm_task where parent_id=" + id + " and del_flag=0");
        if (children > 0) {
            return "该任务还有 " + children + " 个子任务，请先删除子任务";
        }
        Map<String, String> t = Db.queryOne("select parent_id from pm_task where id=" + id);
        Db.update("update pm_task set del_flag=1,update_time='" + Db.now() + "' where id=" + id);
        Db.update("delete from pm_task_dependency where task_id=" + id
                + " or pre_task_id=" + id);
        if (t != null) {
            rollup(t.get("parent_id"));
        }
        return null;
    }

    // 下拉：某项目的顶层任务
    public static List<Map<String, String>> topTasks(String projectId, String excludeId) {
        if (!Db.isId(projectId)) {
            return new ArrayList<Map<String, String>>();
        }
        String ex = Db.isId(excludeId) ? " and id<>" + excludeId : "";
        return Db.query("select id,title from pm_task where project_id=" + projectId
                + " and parent_id=0 and del_flag=0" + ex + " order by id");
    }

    // 父任务合法性：同项目、不是自己、不形成环
    public static boolean validParent(String taskId, String parentId, String projectId) {
        if (!Db.isId(parentId) || "0".equals(parentId)) {
            return true;
        }
        if (!Db.isId(projectId) || parentId.equals(taskId)) {
            return false;
        }
        Map<String, String> p = Db.queryOne("select project_id from pm_task where id=" + parentId
                + " and del_flag=0");
        if (p == null || !projectId.equals(p.get("project_id"))) {
            return false;
        }
        String cur = parentId;
        for (int i = 0; i < 100; i++) {
            Map<String, String> row = Db.queryOne("select parent_id from pm_task where id=" + cur);
            if (row == null) {
                break;
            }
            cur = row.get("parent_id");
            if (taskId != null && taskId.equals(cur)) {
                return false;
            }
            if (!Db.isId(cur) || "0".equals(cur)) {
                break;
            }
        }
        return true;
    }

    // 候选人：项目成员 + 项目角色 + 技能 + 在手任务/工时
    public static List<Map<String, String>> candidates(String projectId, String role,
                                                       String skill, String excludeTaskId) {
        if (!Db.isId(projectId)) {
            return new ArrayList<Map<String, String>>();
        }
        String ex = Db.isId(excludeTaskId) ? " and t.id<>" + excludeTaskId : "";
        StringBuilder sql = new StringBuilder(
                "select u.id,u.user_name,pm.role_code,"
                        + " ifnull(group_concat(distinct s.skill_name order by s.skill_name separator '、'),'') as skills,"
                        + " (select count(*) from pm_task t where t.assignee_id=u.id and t.del_flag=0"
                        + "   and t.status in ('TODO','DOING','PAUSED')" + ex + ") as open_tasks,"
                        + " (select ifnull(sum(t.estimate_hours),0) from pm_task t where t.assignee_id=u.id"
                        + "   and t.del_flag=0 and t.status in ('TODO','DOING','PAUSED')" + ex + ") as load_hours"
                        + " from pm_project_member pm join pm_user u on u.id=pm.user_id"
                        + " left join pm_user_skill s on s.user_id=u.id"
                        + " where pm.project_id=" + projectId
                        + " and pm.role_code in ('MANAGER','MEMBER')"
                        + " and u.status='NORMAL' and u.del_flag=0");
        if ("MANAGER".equals(role) || "MEMBER".equals(role)) {
            sql.append(" and pm.role_code='").append(role).append("'");
        }
        if (skill != null && !skill.trim().isEmpty()) {
            sql.append(" and exists(select 1 from pm_user_skill s2 where s2.user_id=u.id"
                    + " and s2.skill_name='").append(Db.esc(skill)).append("')");
        }
        sql.append(" group by u.id,u.user_name,pm.role_code order by load_hours asc,u.user_name");
        return Db.query(sql.toString());
    }

    public static List<Map<String, String>> skills() {
        return Db.query("select distinct skill_name from pm_user_skill order by skill_name");
    }

    public static List<Map<String, String>> members(String taskId) {
        if (!Db.isId(taskId)) {
            return new ArrayList<Map<String, String>>();
        }
        return Db.query("select user_id,user_name,role_code from pm_task_member"
                + " where task_id=" + taskId + " order by role_code desc,id");
    }

    public static boolean isMember(String taskId, String userId) {
        if (!Db.isId(taskId) || !Db.isId(userId)) {
            return false;
        }
        return Db.queryLong("select count(*) from pm_task_member where task_id="
                + taskId + " and user_id=" + userId) > 0;
    }

    // 同步负责人 + 参与人
    public static void saveMembers(String taskId, String assigneeId, String[] memberIds) {
        if (!Db.isId(taskId)) {
            return;
        }
        Set<String> ids = new LinkedHashSet<String>();
        if (Db.isId(assigneeId)) {
            ids.add(assigneeId);
        }
        if (memberIds != null) {
            for (String id : memberIds) {
                if (Db.isId(id)) {
                    ids.add(id);
                }
            }
        }
        if (ids.isEmpty()) {
            Db.update("delete from pm_task_member where task_id=" + taskId);
            return;
        }
        StringBuilder in = new StringBuilder();
        for (String id : ids) {
            if (in.length() > 0) {
                in.append(',');
            }
            in.append(id);
        }
        Db.update("delete from pm_task_member where task_id=" + taskId
                + " and user_id not in (" + in + ")");
        for (String id : ids) {
            String role = id.equals(assigneeId) ? "OWNER" : "MEMBER";
            Db.update("insert into pm_task_member(task_id,user_id,user_name,role_code)"
                    + " select " + taskId + ",id,user_name,'" + role + "' from pm_user where id=" + id
                    + " on duplicate key update role_code=values(role_code),user_name=values(user_name)");
        }
    }

    // 只改分配：负责人/参与人/要求/预估
    public static void assign(String taskId, String assigneeId, String[] memberIds,
                              String requiredRole, String requiredSkill, String estimateHours) {
        if (!Db.isId(taskId)) {
            return;
        }
        String assignee = Db.isId(assigneeId) ? assigneeId : "NULL";
        String role = ("MANAGER".equals(requiredRole) || "MEMBER".equals(requiredRole))
                ? "'" + requiredRole + "'" : "NULL";
        String skill = (requiredSkill == null || requiredSkill.trim().isEmpty())
                ? "NULL" : "'" + Db.esc(cut(requiredSkill, 50)) + "'";
        String est = numberOrZero(estimateHours);
        Db.update("update pm_task set assignee_id=" + assignee + ",required_role=" + role
                + ",required_skill=" + skill + ",estimate_hours=" + est
                + ",update_time='" + Db.now() + "' where id=" + taskId);
        saveMembers(taskId, assigneeId, memberIds);
    }

    public static long countMine(String uid) {
        return Db.queryLong("select count(*) from pm_task where del_flag=0 and assignee_id=" + Db.esc(uid)
                + " and status in ('TODO','DOING')");
    }

    public static List<Map<String, String>> countByStatus(String uid, boolean all) {
        return Db.query("select t.status,count(*) as cnt from pm_task t"
                + " join pm_project p on p.id=t.project_id"
                + buildWhere("", "", "", "", uid, all) + " group by t.status order by cnt desc");
    }

    private static String numberOrZero(String s) {
        return s != null && s.matches("\\d{1,8}(\\.\\d{1,2})?") ? s : "0";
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

    private static boolean notBlank(String s) {
        return s != null && !s.trim().isEmpty();
    }

    private static int parseInt(String s, int def) {
        try {
            return Integer.parseInt(s);
        } catch (Exception e) {
            return def;
        }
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
}