package pm.dao;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// 任务评论：主楼 + 回复 + @提及 + 附件
public class TaskCommentDao {

    private static final String BASE_SELECT =
            "select c.id,c.task_id,c.user_id,c.user_name,c.content,c.parent_id,"
                    + " c.attach_name,c.attach_path,c.attach_size,c.create_time,"
                    + " ifnull(pc.user_name,'') as parent_user,"
                    + " ifnull(pc.content,'') as parent_content,"
                    + " (select group_concat(m.user_name order by m.id separator '、')"
                    + "    from pm_task_comment_mention m where m.comment_id=c.id) as mention_names"
                    + " from pm_task_comment c"
                    + " left join pm_task_comment pc on pc.id=c.parent_id";

    public static List<Map<String, String>> list(String taskId) {
        if (!Db.isId(taskId)) {
            return new ArrayList<Map<String, String>>();
        }
        return Db.query(BASE_SELECT + " where c.task_id=" + taskId
                + " and c.del_flag=0 order by c.id asc");
    }

    public static Map<String, String> get(String id) {
        if (!Db.isId(id)) {
            return null;
        }
        return Db.queryOne(BASE_SELECT + " where c.id=" + id + " and c.del_flag=0");
    }

    public static long add(String taskId, String userId, String userName, String content,
                           String parentId, String[] mentionIds, String[] attach) {
        if (!Db.isId(taskId) || !Db.isId(userId)) {
            return 0;
        }
        String parent = Db.isId(parentId) ? parentId : "0";
        String name = attach == null ? "NULL" : "'" + Db.esc(attach[0]) + "'";
        String path = attach == null ? "NULL" : "'" + Db.esc(attach[1]) + "'";
        long size = 0;
        if (attach != null) {
            try {
                size = Long.parseLong(attach[2]);
            } catch (Exception ignore) {
            }
        }

        long id = Db.insert("insert into pm_task_comment(task_id,user_id,user_name,content,"
                + "parent_id,attach_name,attach_path,attach_size,create_time,del_flag) values("
                + taskId + "," + userId + ",'" + Db.esc(userName) + "','"
                + Db.esc(cut(content, 2000)) + "'," + parent + "," + name + "," + path + ","
                + size + ",'" + Db.now() + "',0)");
        if (id > 0) {
            saveMentions(id, mentionIds);
        }
        return id;
    }

    private static void saveMentions(long commentId, String[] ids) {
        if (commentId <= 0 || ids == null) {
            return;
        }
        for (String uid : ids) {
            if (!Db.isId(uid)) {
                continue;
            }
            Db.update("insert ignore into pm_task_comment_mention(comment_id,user_id,user_name)"
                    + " select " + commentId + ",id,user_name from pm_user where id=" + uid);
        }
    }

    public static List<Map<String, String>> mentions(long commentId) {
        return Db.query("select user_id,user_name from pm_task_comment_mention"
                + " where comment_id=" + commentId);
    }

    // 可 @ 的人：任务参与人 + 负责人 + 项目成员
    public static List<Map<String, String>> candidates(String taskId) {
        if (!Db.isId(taskId)) {
            return new ArrayList<Map<String, String>>();
        }
        return Db.query("select u.id,u.user_name from pm_user u"
                + " where u.status='NORMAL' and u.del_flag=0 and ("
                + " u.id in (select user_id from pm_task_member where task_id=" + taskId + ")"
                + " or u.id=(select assignee_id from pm_task where id=" + taskId + ")"
                + " or u.id in (select user_id from pm_project_member where project_id="
                + "   (select project_id from pm_task where id=" + taskId + "))"
                + " ) order by u.user_name");
    }

    private static String cut(String s, int max) {
        if (s == null) {
            return "";
        }
        s = s.trim();
        return s.length() > max ? s.substring(0, max) : s;
    }
}