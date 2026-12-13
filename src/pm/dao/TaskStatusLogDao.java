package pm.dao;

import java.util.List;
import java.util.Map;

// 任务状态/进度变更日志
public class TaskStatusLogDao {

    public static void add(String taskId, String action, String fromStatus, String toStatus,
                           int progress, String reason, String operatorId, String operatorName) {
        if (!Db.isId(taskId)) {
            return;
        }
        String opId = Db.isId(operatorId) ? operatorId : "NULL";
        Db.update("insert into pm_task_status_log(task_id,action,from_status,to_status,progress,"
                + "reason,operator_id,operator_name,create_time) values("
                + taskId + ",'" + Db.esc(action) + "',"
                + (fromStatus == null || fromStatus.isEmpty() ? "NULL" : "'" + Db.esc(fromStatus) + "'") + ","
                + (toStatus == null || toStatus.isEmpty() ? "NULL" : "'" + Db.esc(toStatus) + "'") + ","
                + progress + ",'" + Db.esc(cut(reason, 500)) + "',"
                + opId + ",'" + Db.esc(cut(operatorName, 64)) + "','" + Db.now() + "')");
    }

    public static List<Map<String, String>> list(String taskId) {
        if (!Db.isId(taskId)) {
            return java.util.Collections.emptyList();
        }
        return Db.query("select id,task_id,action,from_status,to_status,progress,reason,"
                + "operator_name,create_time from pm_task_status_log"
                + " where task_id=" + taskId + " order by id desc");
    }

    private static String cut(String s, int max) {
        if (s == null) {
            return "";
        }
        s = s.trim();
        return s.length() > max ? s.substring(0, max) : s;
    }
}