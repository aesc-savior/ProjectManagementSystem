package pm.dao;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// PM-079 任务进展时间线：评论 + 操作日志按时间合并
public class TimelineDao {

    public static List<Map<String, String>> list(String taskId, String kind) {
        if (!Db.isId(taskId)) {
            return new ArrayList<Map<String, String>>();
        }
        String sql = "select * from ("
                + " select 'COMMENT' as kind, c.content as text, c.user_name as who, c.create_time as t"
                + " from pm_task_comment c where c.task_id=" + taskId + " and c.del_flag=0"
                + " union all"
                + " select 'LOG' as kind, l.detail as text, l.user_name as who, l.create_time as t"
                + " from pm_log l where l.target='task:" + taskId + "'"
                + ") x";
        if (kind != null && ("COMMENT".equals(kind) || "LOG".equals(kind))) {
            sql += " where x.kind='" + kind + "'";
        }
        sql += " order by x.t desc, x.kind desc";
        return Db.query(sql);
    }

    public static Map<String, String> task(String taskId) {
        if (!Db.isId(taskId)) {
            return null;
        }
        return Db.queryOne("select id, title, status, progress, project_id from pm_task where id=" + taskId);
    }
}
