package pm.dao;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// 会议纪要：内容、决议、待办
public class MeetingMinuteDao {

    private static String s(String v) { return v == null ? "" : v; }

    private static String cut(String v, int max) {
        v = s(v);
        return v.length() > max ? v.substring(0, max) : v;
    }

    private static String arr(String[] a, int i) {
        return a != null && i < a.length ? s(a[i]) : "";
    }

    public static Map<String, String> get(String meetingId) {
        if (!Db.isId(meetingId)) return null;
        return Db.queryOne("select id, meeting_id, content, resolution, recorder_id, recorder,"
                + " status, create_time, update_time, publish_time"
                + " from pm_meeting_minute where meeting_id=" + meetingId);
    }

    // 保存内容，不改状态；status 由 publish 单独改
    public static void save(String meetingId, String content, String resolution,
                            String recorderId, String recorder) {
        content = cut(content, 60000);
        resolution = cut(resolution, 20000);
        String rid = Db.isId(recorderId) ? recorderId : "null";
        int n = Db.update("update pm_meeting_minute set content='" + Db.esc(content)
                + "', resolution='" + Db.esc(resolution)
                + "', recorder_id=" + rid
                + ", recorder='" + Db.esc(cut(recorder, 64))
                + "', update_time='" + Db.now() + "'"
                + " where meeting_id=" + meetingId);
        if (n == 0) {
            Db.update("insert into pm_meeting_minute(meeting_id,content,resolution,"
                    + "recorder_id,recorder,status,create_time,update_time)"
                    + " values(" + meetingId + ",'" + Db.esc(content) + "','"
                    + Db.esc(resolution) + "'," + rid + ",'"
                    + Db.esc(cut(recorder, 64)) + "','DRAFT','"
                    + Db.now() + "','" + Db.now() + "')");
        }
    }

    public static void publish(String meetingId) {
        String now = Db.now();
        Db.update("update pm_meeting_minute set status='PUBLISHED', publish_time='" + now
                + "', update_time='" + now + "' where meeting_id=" + meetingId);
    }

    public static List<Map<String, String>> todos(String meetingId) {
        return Db.query("select td.id, td.meeting_id, td.content, td.owner_id, td.owner,"
                + " td.due_date, td.status, td.task_id, td.sort_no, td.done_time,"
                + " ifnull(t.status,'') as task_status, ifnull(t.title,'') as task_title,"
                + " case"
                + "   when td.task_id>0 and t.id is null then 'CANCELED'"
                + "   when td.task_id>0 and t.status='DONE' then 'DONE'"
                + "   when td.task_id>0 and t.status='CANCELED' then 'CANCELED'"
                + "   when td.task_id>0 then 'PENDING'"
                + "   else td.status end as show_status"
                + " from pm_meeting_todo td"
                + " left join pm_task t on t.id=td.task_id and t.del_flag=0"
                + " where td.meeting_id=" + meetingId
                + " order by td.sort_no, td.id");
    }

    public static Map<String, String> todo(String id) {
        if (!Db.isId(id)) return null;
        return Db.queryOne("select * from pm_meeting_todo where id=" + id);
    }

    // 保存整张待办表：有 id 更新，无 id 新增，没提交的未转任务标记 CANCELED
    public static void saveTodos(String meetingId, String[] ids, String[] contents,
                                 String[] ownerIds, String[] dues, String[] statuses) {
        List<String> keep = new ArrayList<String>();
        int size = contents == null ? 0 : contents.length;
        for (int i = 0; i < size; i++) {
            String content = arr(contents, i);
            if (content.isEmpty()) continue;

            String id = arr(ids, i);
            String ownerId = arr(ownerIds, i);
            String due = arr(dues, i);
            String status = arr(statuses, i);
            if (!"DONE".equals(status) && !"CANCELED".equals(status)) status = "PENDING";

            String owner = "";
            if (Db.isId(ownerId)) {
                Map<String, String> u = Db.queryOne("select user_name from pm_user where id=" + ownerId);
                if (u != null) owner = u.get("user_name");
            }
            String ownerSql = Db.isId(ownerId) ? ownerId : "null";
            String dueSql = due.matches("\\d{4}-\\d{2}-\\d{2}") ? "'" + due + "'" : "null";

            if (Db.isId(id)) {
                Map<String, String> old = Db.queryOne(
                        "select task_id from pm_meeting_todo where id=" + id);
                String oldTask = old == null ? "" : s(old.get("task_id"));
                if (Db.isId(oldTask) && !"0".equals(oldTask)) {
                    // 已转任务的待办，只允许改排序，内容/负责人/截止日锁定
                    Db.update("update pm_meeting_todo set sort_no=" + i
                            + " where id=" + id + " and meeting_id=" + meetingId);
                } else {
                    Db.update("update pm_meeting_todo set content='" + Db.esc(content)
                            + "', owner_id=" + ownerSql
                            + ", owner='" + Db.esc(owner)
                            + "', due_date=" + dueSql
                            + ", status='" + status
                            + "', sort_no=" + i
                            + " where id=" + id + " and meeting_id=" + meetingId);
                }
                keep.add(id);
            } else {
                long newId = Db.insert("insert into pm_meeting_todo(meeting_id,content,"
                        + "owner_id,owner,due_date,status,sort_no,create_time)"
                        + " values(" + meetingId + ",'" + Db.esc(content) + "',"
                        + ownerSql + ",'" + Db.esc(owner) + "'," + dueSql + ",'"
                        + status + "'," + i + ",'" + Db.now() + "')");
                keep.add(String.valueOf(newId));
            }
        }

        String notIn = keep.isEmpty() ? "" : " and id not in (" + String.join(",", keep) + ")";
        Db.update("update pm_meeting_todo set status='CANCELED'"
                + " where meeting_id=" + meetingId
                + " and status<>'CANCELED' and task_id=0" + notIn);
    }

    public static void markDone(String todoId) {
        Map<String, String> td = todo(todoId);
        if (td == null) return;
        String now = Db.now();
        Db.update("update pm_meeting_todo set status='DONE', done_time='" + now
                + "' where id=" + todoId);
        String taskId = s(td.get("task_id"));
        if (Db.isId(taskId) && !"0".equals(taskId)) {
            Db.update("update pm_task set status='DONE', progress=100"
                    + " where id=" + taskId + " and del_flag=0 and status<>'CANCELED'");
        }
    }

    // 待办转任务；返回新任务 id
    public static String syncTask(String todoId, Map<String, String> m, String creator) {
        Map<String, String> td = todo(todoId);
        if (td == null) throw new IllegalArgumentException("待办不存在");
        if (!"0".equals(s(td.get("task_id")))) {
            throw new IllegalStateException("该待办已经转过任务");
        }
        String projectId = s(m.get("project_id"));
        if (!Db.isId(projectId) || "0".equals(projectId)) {
            throw new IllegalStateException("会议未关联项目，不能转任务");
        }
        String ownerId = s(td.get("owner_id"));
        if (Db.isId(ownerId) && !ProjectDao.isMember(projectId, ownerId)) {
            throw new IllegalStateException("负责人不是项目成员");
        }

        String topic = s(m.get("topic"));
        String content = s(td.get("content"));
        String title = cut(content, 200);
        String description = cut("来源：会议《" + topic + "》\n" + content, 1000);
        String startDate = s(m.get("start_time")).length() >= 10
                ? s(m.get("start_time")).substring(0, 10) : "";
        String due = s(td.get("due_date"));
        String startSql = startDate.matches("\\d{4}-\\d{2}-\\d{2}") ? "'" + startDate + "'" : "null";
        String dueSql = due.matches("\\d{4}-\\d{2}-\\d{2}") ? "'" + due + "'" : "null";
        String assigneeSql = Db.isId(ownerId) ? ownerId : "null";

        long taskId = Db.insert("insert into pm_task(project_id,parent_id,title,description,"
                + "assignee_id,priority,status,progress,start_date,due_date,"
                + "estimate_hours,actual_hours,create_time,creator)"
                + " values(" + projectId + ",0,'" + Db.esc(title) + "','"
                + Db.esc(description) + "'," + assigneeSql
                + ",'MID','TODO',0," + startSql + "," + dueSql
                + ",0,0,'" + Db.now() + "','" + Db.esc(creator) + "')");

        int n = Db.update("update pm_meeting_todo set task_id=" + taskId
                + " where id=" + todoId + " and task_id=0");
        if (n == 0) throw new IllegalStateException("转任务失败，请刷新后重试");
        return String.valueOf(taskId);
    }
}