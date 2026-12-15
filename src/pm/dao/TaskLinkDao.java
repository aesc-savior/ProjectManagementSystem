package pm.dao;

import java.util.List;
import java.util.Map;

// 任务关联：文档/附件/风险/问题
public class TaskLinkDao {

    public static List<Map<String, String>> list(String taskId) {
        if (!Db.isId(taskId)) {
            return java.util.Collections.emptyList();
        }
        return Db.query("select id,task_id,link_type,ref_id,title,url,remark,"
                + "create_time,creator from pm_task_link"
                + " where task_id=" + taskId + " order by id desc");
    }

    public static Map<String, String> get(String id) {
        if (!Db.isId(id)) {
            return null;
        }
        return Db.queryOne("select id,task_id,link_type,ref_id,title,url,remark,"
                + "create_time,creator from pm_task_link where id=" + id);
    }

    public static long add(String taskId, String type, String refId, String title,
                           String url, String remark, String uid, String uname) {
        if (!Db.isId(taskId) || title == null || title.trim().isEmpty()) {
            return 0;
        }
        String ref = Db.isId(refId) ? refId : "0";
        return Db.insert("insert into pm_task_link(task_id,link_type,ref_id,title,url,remark,"
                + "create_time,creator_id,creator) values("
                + taskId + ",'" + Db.esc(type) + "'," + ref + ",'"
                + Db.esc(cut(title, 255)) + "','" + Db.esc(cut(url, 500)) + "','"
                + Db.esc(cut(remark, 500)) + "','" + Db.now() + "',"
                + (Db.isId(uid) ? uid : "NULL") + ",'" + Db.esc(cut(uname, 64)) + "')");
    }

    public static void remove(String taskId, String linkId) {
        if (!Db.isId(taskId) || !Db.isId(linkId)) {
            return;
        }
        Db.update("delete from pm_task_link where id=" + linkId + " and task_id=" + taskId);
    }

    public static List<Map<String, String>> docs(String projectId) {
        if (!Db.isId(projectId) || "0".equals(projectId)) {
            return java.util.Collections.emptyList();
        }
        return Db.query("select id,name from pm_doc where project_id=" + projectId
                + " and del_flag=0 order by id desc");
    }

    private static String cut(String s, int max) {
        if (s == null) {
            return "";
        }
        s = s.trim();
        return s.length() > max ? s.substring(0, max) : s;
    }
}