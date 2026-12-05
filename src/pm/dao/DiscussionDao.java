package pm.dao;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// 讨论区：项目/任务板块 + 主题 + 回复 + 附件
public class DiscussionDao {

    private static final String BASE_SELECT =
            "select d.id,d.project_id,d.task_id,d.title,d.content,"
                    + " d.attach_name,d.attach_path,d.attach_size,"
                    + " d.creator_id,d.creator,d.status,d.create_time,d.update_time,"
                    + " ifnull(p.name,'') as project_name,"
                    + " ifnull(t.title,'') as task_title,"
                    + " (select count(*) from pm_discussion_reply r"
                    + "   where r.discussion_id=d.id and r.del_flag=0) as reply_count,"
                    + " (select ifnull(max(r.create_time),'') from pm_discussion_reply r"
                    + "   where r.discussion_id=d.id and r.del_flag=0) as last_reply_time"
                    + " from pm_discussion d"
                    + " left join pm_project p on p.id=d.project_id"
                    + " left join pm_task t on t.id=d.task_id";

    public static List<Map<String, String>> list(String projectId, String taskId,
                                                 String keyword, String status,
                                                 String uid, boolean all) {
        List<String> w = new ArrayList<String>();
        w.add("d.del_flag=0");

        if (Db.isId(projectId)) {
            w.add("d.project_id=" + projectId);
        }
        if (Db.isId(taskId)) {
            w.add("d.task_id=" + taskId);
        } else if ("0".equals(taskId)) {
            w.add("d.task_id=0");
        }
        if ("OPEN".equals(status) || "CLOSED".equals(status)) {
            w.add("d.status='" + status + "'");
        }
        if (keyword != null && !keyword.trim().isEmpty()) {
            String k = Db.esc(keyword);
            w.add("(d.title like '%" + k + "%' or d.content like '%" + k + "%')");
        }

        String sql = BASE_SELECT
                + " where " + String.join(" and ", w)
                + ProjectDao.scope(Db.isId(uid) ? uid : "0", all)
                + " order by d.update_time desc, d.id desc limit 100";
        return Db.query(sql);
    }

    public static Map<String, String> get(String id) {
        if (!Db.isId(id)) {
            return null;
        }
        return Db.queryOne(BASE_SELECT + " where d.id=" + id + " and d.del_flag=0");
    }

    public static long add(String projectId, String taskId, String title, String content,
                           String creatorId, String creator, String[] attach) {
        String name = attach == null ? "NULL" : "'" + Db.esc(attach[0]) + "'";
        String path = attach == null ? "NULL" : "'" + Db.esc(attach[1]) + "'";
        long size = 0;
        if (attach != null) {
            try {
                size = Long.parseLong(attach[2]);
            } catch (Exception ignore) {
            }
        }

        return Db.insert("insert into pm_discussion(project_id,task_id,title,content,"
                + "attach_name,attach_path,attach_size,creator_id,creator,status,"
                + "create_time,update_time,del_flag) values("
                + projectId + "," + (Db.isId(taskId) ? taskId : "0") + ",'"
                + Db.esc(cut(title, 255)) + "','" + Db.esc(cut(content, 20000)) + "',"
                + name + "," + path + "," + size + ","
                + (Db.isId(creatorId) ? creatorId : "null") + ",'" + Db.esc(creator)
                + "','OPEN','" + Db.now() + "','" + Db.now() + "',0)");
    }

    public static void updateStatus(String id, String status) {
        if (!Db.isId(id)) {
            return;
        }
        Db.update("update pm_discussion set status='" + status + "', update_time='"
                + Db.now() + "' where id=" + id + " and del_flag=0");
    }

    public static void delete(String id) {
        if (!Db.isId(id)) {
            return;
        }
        Db.update("update pm_discussion set del_flag=1, update_time='" + Db.now()
                + "' where id=" + id);
    }

    public static List<Map<String, String>> tasks(String projectId) {
        if (!Db.isId(projectId)) {
            return new ArrayList<Map<String, String>>();
        }
        return Db.query("select id,title from pm_task where project_id=" + projectId
                + " and del_flag=0 order by id desc limit 500");
    }

    public static List<Map<String, String>> replies(String discussionId) {
        if (!Db.isId(discussionId)) {
            return new ArrayList<Map<String, String>>();
        }
        return Db.query("select r.id,r.discussion_id,r.user_id,r.user_name,r.content,"
                + "r.parent_id,r.attach_name,r.attach_path,r.attach_size,r.create_time,"
                + "ifnull(pr.user_name,'') as parent_user,"
                + "ifnull(pr.content,'') as parent_content"
                + " from pm_discussion_reply r"
                + " left join pm_discussion_reply pr on pr.id=r.parent_id"
                + " where r.discussion_id=" + discussionId
                + " and r.del_flag=0 order by r.id asc");
    }

    public static Map<String, String> getReply(String id) {
        if (!Db.isId(id)) {
            return null;
        }
        return Db.queryOne("select r.id,r.discussion_id,r.user_id,r.user_name,r.content,"
                + "r.parent_id,r.attach_name,r.attach_path,r.attach_size,r.create_time"
                + " from pm_discussion_reply r where r.id=" + id + " and r.del_flag=0");
    }

    // AttachmentServlet 里调的是 reply(id)，保留这个别名
    public static Map<String, String> reply(String id) {
        return getReply(id);
    }

    public static long addReply(String discussionId, String userId, String userName,
                                String content, String parentId, String[] attach) {
        String name = attach == null ? "NULL" : "'" + Db.esc(attach[0]) + "'";
        String path = attach == null ? "NULL" : "'" + Db.esc(attach[1]) + "'";
        long size = 0;
        if (attach != null) {
            try {
                size = Long.parseLong(attach[2]);
            } catch (Exception ignore) {
            }
        }

        return Db.insert("insert into pm_discussion_reply(discussion_id,user_id,user_name,"
                + "content,parent_id,attach_name,attach_path,attach_size,create_time,del_flag)"
                + " values(" + discussionId + "," + userId + ",'" + Db.esc(userName) + "','"
                + Db.esc(cut(content, 2000)) + "'," + (Db.isId(parentId) ? parentId : "0")
                + "," + name + "," + path + "," + size + ",'" + Db.now() + "',0)");
    }

    public static void deleteReply(String id) {
        if (!Db.isId(id)) {
            return;
        }
        Db.update("update pm_discussion_reply set del_flag=1 where id=" + id);
    }

    private static String cut(String s, int max) {
        if (s == null) {
            return "";
        }
        s = s.trim();
        return s.length() > max ? s.substring(0, max) : s;
    }
}