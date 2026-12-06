package pm.dao;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// PM-078 待办事项：下发、接收、完成
public class TodoDao {

    private static final String BASE_SELECT =
            "select t.id,t.title,t.content,t.project_id,t.task_id,t.due_date,t.status,"
                    + " t.finish_time,t.create_time,t.from_user_id,t.to_user_id,"
                    + " ifnull(t.from_user_name,'') as from_name,"
                    + " ifnull(ut.user_name,'') as to_name,"
                    + " ifnull(p.name,'') as project_name"
                    + " from pm_todo t"
                    + " left join pm_user ut on ut.id=t.to_user_id"
                    + " left join pm_project p on p.id=t.project_id";

    // box=mine 我收到的；box=sent 我下发的
    public static List<Map<String, String>> list(String box, String status, String keyword, String uid) {
        if (!Db.isId(uid)) {
            return new ArrayList<Map<String, String>>();
        }
        StringBuilder w = new StringBuilder("t.del_flag=0");
        if ("sent".equals(box)) {
            w.append(" and t.from_user_id=").append(uid);
        } else {
            w.append(" and t.to_user_id=").append(uid);
        }
        if (status != null && !status.trim().isEmpty()) {
            w.append(" and t.status='").append(Db.esc(status)).append("'");
        }
        if (keyword != null && !keyword.trim().isEmpty()) {
            String k = Db.esc(keyword);
            w.append(" and (t.title like '%").append(k).append("%'")
                    .append(" or t.content like '%").append(k).append("%')");
        }
        return Db.query(BASE_SELECT + " where " + w
                + " order by (t.status='OPEN') desc, t.due_date is null, t.due_date asc, t.id desc limit 200");
    }

    public static Map<String, String> get(String id) {
        if (!Db.isId(id)) {
            return null;
        }
        return Db.queryOne(BASE_SELECT + " where t.id=" + id);
    }

    // 下发待办；返回错误提示，成功返回 null
    public static String add(String title, String content, String projectId, String taskId,
                             String fromUserId, String fromUserName, String toUserId, String dueDate) {
        if (!Db.isId(fromUserId)) {
            return "登录信息失效，请重新登录";
        }
        if (title == null || title.trim().isEmpty()) {
            return "待办标题不能为空";
        }
        if (!Db.isId(toUserId)) {
            return "请选择接收人";
        }
        Db.update("insert into pm_todo(title,content,project_id,task_id,from_user_id,from_user_name,"
                + "to_user_id,due_date,status,create_time,del_flag) values('"
                + Db.esc(title) + "','" + Db.esc(content) + "',"
                + (Db.isId(projectId) ? projectId : "null") + ","
                + (Db.isId(taskId) ? taskId : "null") + ","
                + fromUserId + ",'" + Db.esc(fromUserName) + "',"
                + toUserId + ","
                + (dueDate != null && dueDate.matches("\\d{4}-\\d{2}-\\d{2}") ? "'" + dueDate + "'" : "null")
                + ",'OPEN','" + Db.now() + "',0)");
        return null;
    }

    // 只有接收人能完成；返回 false 表示无权或不存在
    public static boolean finish(String id, String uid) {
        if (!Db.isId(id) || !Db.isId(uid)) {
            return false;
        }
        Map<String, String> row = Db.queryOne("select to_user_id,status from pm_todo where id=" + id);
        if (row == null || !uid.equals(row.get("to_user_id"))) {
            return false;
        }
        if ("DONE".equals(row.get("status"))) {
            return true;
        }
        Db.update("update pm_todo set status='DONE', finish_time='" + Db.now() + "' where id=" + id);
        return true;
    }

    // 首页角标：我收到且未完成的数量
    public static long countOpen(String uid) {
        if (!Db.isId(uid)) {
            return 0L;
        }
        return Db.queryLong("select count(*) from pm_todo where del_flag=0 and status='OPEN'"
                + " and to_user_id=" + uid);
    }
}
