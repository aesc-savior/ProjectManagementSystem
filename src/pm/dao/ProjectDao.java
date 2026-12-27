package pm.dao;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

// 项目数据访问：列表/查询/增删改/状态/成员/统计
// 表结构见 sql/pm.sql，全部使用 pm_ 前缀
public class ProjectDao {

    private static final String BASE_SELECT =
            "select p.id, p.project_no, p.name, p.project_type, p.priority, p.status,"
                    + " p.start_date, p.end_date, p.owner_id, p.budget, p.dept_name, p.description,"
                    + " p.create_time, p.creator, p.del_flag, p.del_time, p.del_by,"
                    + " p.status_before_archive, ifnull(u.user_name,'未指定') as owner_name,"
                    + " (select count(*) from pm_task t where t.project_id=p.id and t.del_flag=0) as task_count,"
                    + " (select count(*) from pm_task t where t.project_id=p.id and t.del_flag=0 and t.status='DONE') as done_count,"
                    + " (select ifnull(round(avg(t.progress)),0) from pm_task t where t.project_id=p.id and t.del_flag=0) as progress"
                    + " from pm_project p left join pm_user u on u.id=p.owner_id";

    // 数据权限：模块 20 的行级规则优先；未配置规则的角色沿用旧口径
    // （管理员看全部，其余看“自己负责 + 自己参与”）
    public static String scope(String uid, boolean all) {
        return DataScopeDao.scope(uid, all);
    }

    public static String buildWhere(String keyword, String status, String type, String priority,
                                    String uid, boolean all) {
        return buildWhere(keyword, status, type, priority, "", uid, all);
    }

    public static String buildWhere(String keyword, String status, String type, String priority,
                                    String tag, String uid, boolean all) {
        List<String> w = new ArrayList<String>();
        w.add("p.del_flag = 0");
        if (notBlank(keyword)) {
            String k = Db.esc(keyword);
            w.add("(p.name like '%" + k + "%' or p.project_no like '%" + k + "%')");
        }
        if (notBlank(status) && status.matches("[A-Z]{3,10}")) {
            w.add("p.status = '" + status + "'");
        }
        if (notBlank(type) && type.matches("[A-Z]{3,10}")) {
            w.add("p.project_type = '" + type + "'");
        }
        if (notBlank(priority) && priority.matches("[A-Z]{3,6}")) {
            w.add("p.priority = '" + priority + "'");
        }
        // PM-007 按标签筛选
        if (notBlank(tag)) {
            String t = Db.esc(tag);
            w.add("exists(select 1 from pm_project_tag pt join pm_tag tg on tg.id=pt.tag_id"
                    + " where pt.project_id=p.id and tg.name='" + t + "')");
        }
        return " where " + String.join(" and ", w) + scope(uid, all);
    }

    private static String orderBy(String sort) {
        if ("end".equals(sort)) {
            return " order by p.end_date is null, p.end_date asc, p.id desc";
        }
        if ("budget".equals(sort)) {
            return " order by p.budget desc, p.id desc";
        }
        if ("name".equals(sort)) {
            return " order by p.name asc";
        }
        if ("new".equals(sort)) {
            return " order by p.id desc";
        }
        // 默认：优先级 + 截止时间（教学要求：排序不能只靠表头点击）
        return " order by field(p.priority,'HIGH','MID','LOW'), p.end_date is null, p.end_date asc, p.id desc";
    }

    public static List<Map<String, String>> list(String keyword, String status, String type,
                                                 String priority, String sort,
                                                 int page, int size, String uid, boolean all) {
        return list(keyword, status, type, priority, "", sort, page, size, uid, all);
    }

    public static List<Map<String, String>> list(String keyword, String status, String type,
                                                 String priority, String tag, String sort,
                                                 int page, int size, String uid, boolean all) {
        int offset = Math.max(0, (page - 1) * size);
        String sql = BASE_SELECT + buildWhere(keyword, status, type, priority, tag, uid, all)
                + orderBy(sort) + " limit " + offset + "," + size;
        return Db.query(sql);
    }

    public static long count(String keyword, String status, String type, String priority,
                             String uid, boolean all) {
        return count(keyword, status, type, priority, "", uid, all);
    }

    public static long count(String keyword, String status, String type, String priority,
                             String tag, String uid, boolean all) {
        return Db.queryLong("select count(*) from pm_project p"
                + buildWhere(keyword, status, type, priority, tag, uid, all));
    }

    public static Map<String, String> get(String id) {
        if (!Db.isId(id)) {
            return null;
        }
        return Db.queryOne(BASE_SELECT + " where p.id=" + id + " and p.del_flag=0");
    }

    // 新增或修改；返回项目 id
    public static String save(String id, Map<String, String> p) {
        String name = Db.esc(p.get("name"));
        String type = norm(p.get("projectType"), "RND", "RND", "BUILD", "SERVICE", "OTHER");
        String priority = norm(p.get("priority"), "MID", "HIGH", "MID", "LOW");
        String status = norm(p.get("status"), "PENDING", "PENDING", "RUNNING", "PAUSED", "DONE", "CANCELED", "ARCHIVED");
        String start = Db.esc(p.get("startDate"));
        String end = Db.esc(p.get("endDate"));
        String ownerId = Db.isId(p.get("ownerId")) ? p.get("ownerId") : "NULL";
        String budget = p.get("budget") == null || p.get("budget").trim().isEmpty() ? "0" : Db.esc(p.get("budget"));
        if (!budget.matches("\\d{1,10}(\\.\\d{1,2})?")) {
            budget = "0";
        }
        String dept = Db.esc(p.get("deptName"));
        String desc = Db.esc(p.get("description"));

        if (Db.isId(id)) {
            StringBuilder sql = new StringBuilder("update pm_project set");
            sql.append(" name='").append(name).append("'");
            sql.append(", project_type='").append(type).append("'");
            sql.append(", priority='").append(priority).append("'");
            sql.append(", status='").append(status).append("'");
            sql.append(", start_date=").append(dateOrNull(start));
            sql.append(", end_date=").append(dateOrNull(end));
            sql.append(", owner_id=").append(ownerId);
            sql.append(", budget=").append(budget);
            sql.append(", dept_name='").append(dept).append("'");
            sql.append(", description='").append(desc).append("'");
            sql.append(" where id=").append(id);
            Db.update(sql.toString());
            return id;
        }

        String no = nextNo();
        Db.update("insert into pm_project(project_no,name,project_type,priority,status,start_date,end_date,"
                + "owner_id,budget,dept_name,description,create_time,creator,del_flag) values('"
                + no + "','" + name + "','" + type + "','" + priority + "','" + status + "',"
                + dateOrNull(start) + "," + dateOrNull(end) + "," + ownerId + "," + budget + ",'"
                + dept + "','" + desc + "','" + Db.now() + "','" + Db.esc(p.get("creator")) + "',0)");
        Map<String, String> row = Db.queryOne("select id from pm_project where project_no='" + no + "'");
        return row == null ? "" : row.get("id");
    }

    // PM-005 状态流转与变更记录

    public static String statusText(String v) {
        if ("RUNNING".equals(v)) return "进行中";
        if ("PAUSED".equals(v)) return "暂停";
        if ("DONE".equals(v)) return "已完成";
        if ("CANCELED".equals(v)) return "已取消";
        if ("ARCHIVED".equals(v)) return "已归档";
        if ("DELETED".equals(v)) return "已删除";
        return "待启动";
    }

    public static String typeText(String v) {
        if ("BUILD".equals(v)) return "建设";
        if ("SERVICE".equals(v)) return "服务";
        if ("OTHER".equals(v)) return "其他";
        return "研发";
    }

    public static String priorityText(String v) {
        if ("HIGH".equals(v)) return "高";
        if ("LOW".equals(v)) return "低";
        return "中";
    }

    // PM-012 详情页首条/上一条/下一条/末条
    public static Map<String, String> neighbors(String id, String uid, boolean all) {
        Map<String, String> nav = new HashMap<String, String>();
        nav.put("firstId", "");
        nav.put("lastId", "");
        nav.put("prevId", "");
        nav.put("nextId", "");
        if (!Db.isId(id)) {
            return nav;
        }
        String where = " where p.del_flag=0" + scope(uid, all);
        Map<String, String> range = Db.queryOne(
                "select min(p.id) as first_id, max(p.id) as last_id from pm_project p" + where);
        if (range != null) {
            nav.put("firstId", range.get("first_id"));
            nav.put("lastId", range.get("last_id"));
        }
        Map<String, String> prev = Db.queryOne("select p.id from pm_project p" + where
                + " and p.id < " + id + " order by p.id desc limit 1");
        Map<String, String> next = Db.queryOne("select p.id from pm_project p" + where
                + " and p.id > " + id + " order by p.id asc limit 1");
        nav.put("prevId", prev == null ? "" : prev.get("id"));
        nav.put("nextId", next == null ? "" : next.get("id"));
        return nav;
    }

    // 状态流转白名单
    public static boolean canTransit(String from, String to) {
        if (from == null || from.isEmpty() || from.equals(to)) {
            return true;
        }
        if ("PENDING".equals(from)) {
            return "RUNNING".equals(to) || "CANCELED".equals(to);
        }
        if ("RUNNING".equals(from)) {
            return "PAUSED".equals(to) || "DONE".equals(to) || "CANCELED".equals(to);
        }
        if ("PAUSED".equals(from)) {
            return "RUNNING".equals(to) || "CANCELED".equals(to);
        }
        if ("DONE".equals(from)) {
            return "ARCHIVED".equals(to);
        }
        if ("CANCELED".equals(from)) {
            return "ARCHIVED".equals(to);
        }
        return false;
    }

    public static void logStatus(String projectId, String fromStatus, String toStatus,
                                 String reason, String operatorId, String operator) {
        if (!Db.isId(projectId) || toStatus == null || toStatus.isEmpty()) {
            return;
        }
        Db.update("insert into pm_project_status_log(project_id,from_status,to_status,reason,"
                + "operator_id,operator,create_time) values(" + projectId + ","
                + (fromStatus == null || fromStatus.isEmpty() ? "null" : "'" + Db.esc(fromStatus) + "'") + ","
                + "'" + Db.esc(toStatus) + "',"
                + (reason == null || reason.isEmpty() ? "null" : "'" + Db.esc(reason) + "'") + ","
                + (Db.isId(operatorId) ? operatorId : "null") + ",'"
                + Db.esc(operator) + "','" + Db.now() + "')");
    }

    public static List<Map<String, String>> statusLogs(String projectId) {
        if (!Db.isId(projectId)) {
            return new ArrayList<Map<String, String>>();
        }
        return Db.query("select id,from_status,to_status,reason,operator,create_time"
                + " from pm_project_status_log where project_id=" + projectId + " order by id desc");
    }

    // 带校验与留痕的状态变更；返回错误提示，成功返回 null
    public static String changeStatus(String id, String status, String reason,
                                      String operatorId, String operator) {
        if (!Db.isId(id) || status == null || !status.matches("[A-Z]{3,10}")) {
            return "状态值不合法";
        }
        Map<String, String> row = get(id);
        if (row == null) {
            return "项目不存在";
        }
        String old = row.get("status");
        if (old.equals(status)) {
            return null;
        }
        if (!canTransit(old, status)) {
            return "不允许从「" + statusText(old) + "」改为「" + statusText(status) + "」";
        }
        if ("ARCHIVED".equals(status)) {
            Db.update("update pm_project set status_before_archive='" + Db.esc(old)
                    + "' where id=" + id);
        }
        Db.update("update pm_project set status='" + status + "' where id=" + id + " and del_flag=0");
        logStatus(id, old, status, reason, operatorId, operator);
        return null;
    }

    public static void changeStatus(String id, String status) {
        changeStatus(id, status, "接口调用", null, null);
    }

    // PM-004 归档与归档恢复

    public static String archive(String id, String operatorId, String operator) {
        Map<String, String> row = get(id);
        if (row == null) {
            return "项目不存在";
        }
        if ("ARCHIVED".equals(row.get("status"))) {
            return "该项目已归档";
        }
        String old = row.get("status");
        Db.update("update pm_project set status_before_archive='" + Db.esc(old)
                + "', status='ARCHIVED' where id=" + id + " and del_flag=0");
        logStatus(id, old, "ARCHIVED", "归档", operatorId, operator);
        return null;
    }

    public static void archive(String id) {
        archive(id, null, null);
    }

    public static String unarchive(String id, String operatorId, String operator) {
        Map<String, String> row = get(id);
        if (row == null) {
            return "项目不存在";
        }
        if (!"ARCHIVED".equals(row.get("status"))) {
            return "该项目未归档，无需恢复";
        }
        String back = row.get("status_before_archive");
        if (back == null || back.isEmpty()) {
            back = "RUNNING";
        }
        Db.update("update pm_project set status='" + Db.esc(back) + "' where id=" + id);
        logStatus(id, "ARCHIVED", back, "归档恢复", operatorId, operator);
        return null;
    }

    // 逻辑删除与回收站

    public static void delete(String id) {
        delete(id, null);
    }

    public static void delete(String id, String operatorId) {
        if (!Db.isId(id)) {
            return;
        }
        Db.update("update pm_project set del_flag=1, del_time='" + Db.now() + "'"
                + (Db.isId(operatorId) ? ", del_by=" + operatorId : "") + " where id=" + id);
    }

    public static String restore(String id, String operatorId, String operator) {
        Map<String, String> row = getAny(id);
        if (row == null) {
            return "项目不存在";
        }
        if (!"1".equals(row.get("del_flag"))) {
            return "该项目不在回收站";
        }
        Db.update("update pm_project set del_flag=0, del_time=null, del_by=null where id=" + id);
        logStatus(id, "DELETED", row.get("status"), "从回收站恢复", operatorId, operator);
        return null;
    }

    // 不按 del_flag 过滤，回收站要查已删除的项目
    public static Map<String, String> getAny(String id) {
        if (!Db.isId(id)) {
            return null;
        }
        return Db.queryOne(BASE_SELECT + " where p.id=" + id);
    }

    private static String deletedWhere(String keyword, String uid, boolean all) {
        List<String> w = new ArrayList<String>();
        w.add("p.del_flag = 1");
        if (notBlank(keyword)) {
            String k = Db.esc(keyword);
            w.add("(p.name like '%" + k + "%' or p.project_no like '%" + k + "%')");
        }
        return " where " + String.join(" and ", w) + scope(uid, all);
    }

    public static List<Map<String, String>> listDeleted(String keyword, String uid, boolean all) {
        return Db.query(BASE_SELECT + deletedWhere(keyword, uid, all)
                + " order by p.del_time desc, p.id desc limit 200");
    }

    public static long countDeleted(String keyword, String uid, boolean all) {
        return Db.queryLong("select count(*) from pm_project p" + deletedWhere(keyword, uid, all));
    }

    // 编号：PM-年份-4 位流水，冲突时顺延
    public static String nextNo() {
        String prefix = "PM-" + Db.year() + "-";
        long n = Db.queryLong("select count(*) from pm_project where project_no like '" + prefix + "%'");
        for (int i = 0; i < 1000; i++) {
            String no = prefix + String.format("%04d", n + 1 + i);
            if (Db.queryLong("select count(*) from pm_project where project_no='" + no + "'") == 0) {
                return no;
            }
        }
        return prefix + System.currentTimeMillis();
    }

    // 成员
    public static List<Map<String, String>> members(String projectId) {
        if (!Db.isId(projectId)) {
            return new ArrayList<Map<String, String>>();
        }
        return Db.query("select m.id, m.user_id, m.role_code, m.allocation, m.join_date, u.user_name, u.dept_name,"
                + " u.login_id from pm_project_member m join pm_user u on u.id=m.user_id"
                + " where m.project_id=" + projectId + " order by field(m.role_code,'MANAGER','MEMBER','VIEWER'), m.id");
    }

    public static String addMember(String projectId, String userId, String role) {
        if (!Db.isId(projectId) || !Db.isId(userId)) {
            return "成员参数不合法";
        }
        String r = norm(role, "MEMBER", "MANAGER", "MEMBER", "VIEWER");
        long exists = Db.queryLong("select count(*) from pm_project_member where project_id="
                + projectId + " and user_id=" + userId);
        if (exists > 0) {
            return "该成员已在项目中";
        }
        Db.update("insert into pm_project_member(project_id,user_id,role_code,join_date) values("
                + projectId + "," + userId + ",'" + r + "',curdate())");
        return null;
    }

    public static void removeMember(String projectId, String userId) {
        if (Db.isId(projectId) && Db.isId(userId)) {
            Db.update("delete from pm_project_member where project_id=" + projectId
                    + " and user_id=" + userId);
        }
    }

    public static boolean isMember(String projectId, String userId) {
        if (!Db.isId(projectId) || !Db.isId(userId)) {
            return false;
        }
        return Db.queryLong("select count(*) from pm_project_member where project_id=" + projectId
                + " and user_id=" + userId) > 0;
    }

    // 管理员、项目经理（负责人）或项目内 MANAGER 可管理项目
    public static boolean canManage(String projectId, String uid, String role, boolean admin) {
        if (!Db.isId(projectId) || !Db.isId(uid)) {
            return false;
        }
        Map<String, String> p = get(projectId);
        if (p == null) {
            return false;
        }
        // 模块 20：行级数据权限优先；项目不可见时直接拒绝并记一次越权拦截
        if (!DataScopeDao.canSeeProject(projectId, uid, admin)) {
            DataScopeDao.recordIntercept(projectId, uid, "MANAGE");
            return false;
        }
        if (admin) {
            return true;
        }
        if (!"PM".equals(role)) {
            return false;
        }
        if (uid.equals(p.get("owner_id"))) {
            return true;
        }
        return Db.queryLong("select count(*) from pm_project_member where project_id=" + projectId
                + " and user_id=" + uid + " and role_code='MANAGER'") > 0;
    }

    public static boolean canView(String projectId, String uid, boolean admin) {
        if (!Db.isId(projectId) || !Db.isId(uid)) {
            return false;
        }
        Map<String, String> p = get(projectId);
        if (p == null) {
            return false;
        }
        if (DataScopeDao.canSeeProject(projectId, uid, admin)) {
            return true;
        }
        // 模块 20：详情/接口直接访问不可见项目时记录拦截，供越权统计使用
        DataScopeDao.recordIntercept(projectId, uid, "VIEW");
        return false;
    }

    // 当前用户有权管理的项目 id 集合，列表页一次查出，避免每行再查库
    public static Set<String> managedIds(String uid, String role, boolean admin) {
        Set<String> ids = new HashSet<String>();
        if (admin) {
            for (Map<String, String> r : Db.query("select id from pm_project where del_flag=0")) {
                ids.add(r.get("id"));
            }
            return ids;
        }
        if (!"PM".equals(role) || !Db.isId(uid)) {
            return ids;
        }
        for (Map<String, String> r : Db.query("select id from pm_project where del_flag=0 and owner_id=" + uid
                + " union select project_id as id from pm_project_member where user_id=" + uid
                + " and role_code='MANAGER'")) {
            ids.add(r.get("id"));
        }
        return ids;
    }

    // 下拉框：当前用户可见的项目
    public static List<Map<String, String>> forSelect(String uid, boolean all) {
        return Db.query("select p.id, p.project_no, p.name from pm_project p"
                + " where p.del_flag=0" + scope(uid, all) + " order by p.id desc");
    }

    public static List<Map<String, String>> overdue() {
        return Db.query(BASE_SELECT + " where p.del_flag=0 and p.end_date is not null"
                + " and p.end_date < curdate() and p.status in ('RUNNING','PAUSED','DONE')"
                + " order by p.end_date");
    }

    // 统计
    public static long countAll(String uid, boolean all) {
        return Db.queryLong("select count(*) from pm_project p where p.del_flag=0" + scope(uid, all));
    }

    public static List<Map<String, String>> countByStatus(String uid, boolean all) {
        return Db.query("select p.status, count(*) as cnt from pm_project p where p.del_flag=0"
                + scope(uid, all) + " group by p.status order by cnt desc");
    }

    public static Map<String, String> sumBudget(String uid, boolean all) {
        return Db.queryOne("select ifnull(sum(p.budget),0) as total from pm_project p"
                + " where p.del_flag=0" + scope(uid, all));
    }

    // 工具
    private static boolean notBlank(String s) {
        return s != null && !s.trim().isEmpty() && !"undefined".equals(s) && !"null".equals(s);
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
