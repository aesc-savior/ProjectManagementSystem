package pm.dao;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// 公告与签收：发布、编辑、逻辑删除、组合查询（筛选/排序/分页）、签收与未签收名单
public class NoticeDao {

    private static final String BASE_SELECT =
            "select n.id, n.title, n.content, n.notice_type, n.meeting_id,"
                    + " n.scope, n.project_id, n.expire_time, n.publisher_id, n.publisher,"
                    + " n.create_time, n.del_flag, n.attach_name, n.attach_path,"
                    + " (select count(*) from pm_notice_read r where r.notice_id=n.id) as read_count,"
                    + " (select count(*) from pm_notice_read r where r.notice_id=n.id"
                    + "   and r.user_id=%UID%) as signed,"
                    + " ifnull(p.name,'') as project_name,"
                    + " ifnull(m.topic,'') as meeting_topic,"
                    + " case when n.del_flag=1 then 'DELETED'"
                    + "   when n.expire_time is not null and n.expire_time < now() then 'EXPIRED'"
                    + "   else 'VALID' end as state"
                    + " from pm_notice n"
                    + " left join pm_project p on p.id=n.project_id"
                    + " left join pm_meeting m on m.id=n.meeting_id";

    // ---------------- 查询 ----------------

    // 组合查询：标题、项目、可见范围、状态（有效/过期/已删除）、发布时间段 + 排序 + 分页
    public static List<Map<String, String>> list(String keyword, String projectId, String scope,
                                                 String status, String from, String to,
                                                 String sort, int page, int size,
                                                 String uid, boolean all) {
        int offset = Math.max(0, (page - 1) * size);
        return Db.query(BASE_SELECT.replace("%UID%", uidSql(uid))
                + buildWhere(keyword, projectId, scope, status, from, to, uid, all)
                + orderBy(sort) + " limit " + offset + "," + size);
    }

    // 导出/打印用：不加分页，其余条件与列表一致
    public static List<Map<String, String>> listAll(String keyword, String projectId, String scope,
                                                    String status, String from, String to,
                                                    String sort, String uid, boolean all) {
        return Db.query(BASE_SELECT.replace("%UID%", uidSql(uid))
                + buildWhere(keyword, projectId, scope, status, from, to, uid, all)
                + orderBy(sort));
    }

    public static long count(String keyword, String projectId, String scope, String status,
                             String from, String to, String uid, boolean all) {
        return Db.queryLong("select count(*) from pm_notice n"
                + buildWhere(keyword, projectId, scope, status, from, to, uid, all));
    }

    // 单条（不含已删除），带当前用户的签收状态
    public static Map<String, String> get(String id, String uid) {
        if (!Db.isId(id)) {
            return null;
        }
        return Db.queryOne(BASE_SELECT.replace("%UID%", uidSql(uid))
                + " where n.id=" + id + " and n.del_flag=0");
    }

    // 单条（含已删除），编辑/删除前做权限判断用；不需要本人签收状态
    public static Map<String, String> getAny(String id) {
        if (!Db.isId(id)) {
            return null;
        }
        return Db.queryOne(BASE_SELECT.replace("%UID%", "0") + " where n.id=" + id);
    }

    private static String buildWhere(String keyword, String projectId, String scope, String status,
                                     String from, String to, String uid, boolean all) {
        List<String> w = new ArrayList<String>();
        // 已删除只有管理员能查，且只能查已删除
        boolean deleted = all && "DELETED".equals(status);
        w.add(deleted ? "n.del_flag=1" : "n.del_flag=0");

        if (keyword != null && !keyword.trim().isEmpty()) {
            w.add("n.title like '%" + Db.esc(keyword) + "%'");
        }
        if (Db.isId(projectId)) {
            w.add("n.project_id=" + projectId);
        }
        if ("ALL".equals(scope) || "PROJECT".equals(scope) || "USERS".equals(scope)) {
            w.add("n.scope='" + scope + "'");
        }
        if (!deleted) {
            if ("VALID".equals(status)) {
                w.add("(n.expire_time is null or n.expire_time >= now())");
            } else if ("EXPIRED".equals(status)) {
                w.add("n.expire_time is not null and n.expire_time < now()");
            }
        }
        String f = date(from);
        String t = date(to);
        if (!f.isEmpty()) {
            w.add("n.create_time >= '" + f + " 00:00:00'");
        }
        if (!t.isEmpty()) {
            w.add("n.create_time <= '" + t + " 23:59:59'");
        }
        if (!all) {
            w.add(visibleTo(uid));
        }
        return " where " + String.join(" and ", w);
    }

    // 数据权限：全员公告、自己参与项目的项目公告、指定给自己的公告、自己发布的公告
    private static String visibleTo(String uid) {
        String u = uidSql(uid);
        String scopeSql = "select p.id from pm_project p where p.del_flag=0"
                + ProjectDao.scope(uid, false);
        return "(n.scope='ALL'"
                + " or (n.scope='PROJECT' and n.project_id in (" + scopeSql + "))"
                + " or (n.scope='USERS' and exists("
                + "   select 1 from pm_notice_user nu"
                + "   where nu.notice_id=n.id and nu.user_id=" + u + "))"
                + " or n.publisher_id=" + u + ")";
    }

    private static String orderBy(String sort) {
        if ("time_asc".equals(sort)) {
            return " order by n.create_time asc, n.id asc";
        }
        if ("title_asc".equals(sort)) {
            return " order by n.title asc, n.id desc";
        }
        return " order by n.id desc";
    }

    private static String uidSql(String uid) {
        return Db.isId(uid) ? uid : "0";
    }

    // 日期参数只接受 yyyy-MM-dd，避免拼接出错或注入
    private static String date(String v) {
        return v != null && v.matches("\\d{4}-\\d{2}-\\d{2}") ? v : "";
    }

    // ---------------- 写入 ----------------

    public static long add(String title, String content, String noticeType, String scope,
                           String projectId, String meetingId, String expireTime,
                           String publisherId, String publisher, String[] userIds) {
        String type = normalizeType(noticeType);
        String sc = normalizeScope(scope);

        long id = Db.insert("insert into pm_notice(title,content,notice_type,scope,project_id,"
                + "meeting_id,expire_time,publisher_id,publisher,create_time,del_flag) values('"
                + Db.esc(title) + "','" + Db.esc(content) + "','" + type + "','" + sc + "',"
                + (Db.isId(projectId) ? projectId : "0") + ","
                + (Db.isId(meetingId) ? meetingId : "0") + ","
                + expireLiteral(expireTime) + ","
                + (Db.isId(publisherId) ? publisherId : "null") + ",'"
                + Db.esc(publisher) + "','" + Db.now() + "',0)");

        if (id > 0) {
            saveRecipients(String.valueOf(id), "USERS".equals(sc) ? userIds : null);
        }
        return id;
    }

    // 编辑：只改内容与范围，不动 create_time，也不动 pm_notice_read，签收记录因此保留
    public static int update(String id, String title, String content, String noticeType,
                             String scope, String projectId, String meetingId, String expireTime) {
        if (!Db.isId(id)) {
            return 0;
        }
        return Db.update("update pm_notice set title='" + Db.esc(title)
                + "', content='" + Db.esc(content)
                + "', notice_type='" + normalizeType(noticeType)
                + "', scope='" + normalizeScope(scope)
                + "', project_id=" + (Db.isId(projectId) ? projectId : "0")
                + ", meeting_id=" + (Db.isId(meetingId) ? meetingId : "0")
                + ", expire_time=" + expireLiteral(expireTime)
                + " where id=" + id + " and del_flag=0");
    }

    // 逻辑删除：前台列表不再展示，管理员可按“已删除”查回
    public static int delete(String id) {
        if (!Db.isId(id)) {
            return 0;
        }
        return Db.update("update pm_notice set del_flag=1 where id=" + id + " and del_flag=0");
    }

    // 指定成员可见：先清空再写入，编辑时可重新选人
    public static void saveRecipients(String noticeId, String[] userIds) {
        if (!Db.isId(noticeId)) {
            return;
        }
        Db.update("delete from pm_notice_user where notice_id=" + noticeId);
        if (userIds == null) {
            return;
        }
        for (String userId : userIds) {
            if (!Db.isId(userId)) {
                continue;
            }
            Db.update("insert ignore into pm_notice_user(notice_id,user_id,user_name)"
                    + " select " + noticeId + ",id,user_name from pm_user where id=" + userId);
        }
    }

    // 编辑表单回显：当前公告的指定接收人
    public static List<Map<String, String>> recipients(String noticeId) {
        if (!Db.isId(noticeId)) {
            return new ArrayList<Map<String, String>>();
        }
        return Db.query("select user_id as id, user_name from pm_notice_user"
                + " where notice_id=" + noticeId + " order by id");
    }

    public static boolean isRecipient(String noticeId, String uid) {
        if (!Db.isId(noticeId) || !Db.isId(uid)) {
            return false;
        }
        return Db.queryLong("select count(*) from pm_notice_user"
                + " where notice_id=" + noticeId + " and user_id=" + uid) > 0;
    }

    public static void sign(String noticeId, String userId) {
        if (!Db.isId(noticeId) || !Db.isId(userId)) {
            return;
        }
        long exists = Db.queryLong("select count(*) from pm_notice_read where notice_id="
                + noticeId + " and user_id=" + userId);
        if (exists == 0) {
            Db.update("insert into pm_notice_read(notice_id,user_id,read_time,device) values("
                    + noticeId + "," + userId + ",'" + Db.now() + "','PC')");
        }
    }

    // ---------------- 首页 / 附件 / 名单 / 阅读 / 统计（PM-049/053/055） ----------------

    // 首页展示用：只取未过期、当前用户可见的公告
    public static List<Map<String, String>> latest(String uid, boolean all, int limit) {
        int n = Math.max(1, Math.min(limit, 20));
        return Db.query(BASE_SELECT.replace("%UID%", uidSql(uid))
                + " where n.del_flag=0 and (n.expire_time is null or n.expire_time >= now())"
                + (all ? "" : " and " + visibleTo(uid))
                + " order by n.id desc limit " + n);
    }

    public static void setAttachment(String noticeId, String name, String path) {
        if (!Db.isId(noticeId)) {
            return;
        }
        Db.update("update pm_notice set attach_name='" + Db.esc(name) + "', attach_path='"
                + Db.esc(path) + "' where id=" + noticeId);
    }

    public static void clearAttachment(String noticeId) {
        if (Db.isId(noticeId)) {
            Db.update("update pm_notice set attach_name=null, attach_path=null where id=" + noticeId);
        }
    }

    // 范围接收人：全员=所有正常用户；项目=负责人+项目成员；指定人员=pm_notice_user
    public static List<Map<String, String>> scopeRecipients(String noticeId) {
        Map<String, String> n = getAny(noticeId);
        if (n == null) {
            return new ArrayList<Map<String, String>>();
        }
        String base = "select u.id, u.user_name, u.dept_name from pm_user u"
                + " where u.del_flag=0 and u.status='NORMAL'";
        String scope = n.get("scope");
        if ("PROJECT".equals(scope)) {
            String pid = Db.isId(n.get("project_id")) ? n.get("project_id") : "0";
            return Db.query(base + " and (u.id=(select owner_id from pm_project where id=" + pid + ")"
                    + " or u.id in (select user_id from pm_project_member where project_id=" + pid + "))"
                    + " order by u.id");
        }
        if ("USERS".equals(scope)) {
            return Db.query(base + " and u.id in (select user_id from pm_notice_user"
                    + " where notice_id=" + noticeId + ") order by u.id");
        }
        return Db.query(base + " order by u.id");
    }

    // 已签收明细：人、时间、设备
    public static List<Map<String, String>> signedRows(String noticeId) {
        if (!Db.isId(noticeId)) {
            return new ArrayList<Map<String, String>>();
        }
        return Db.query("select r.user_id, r.read_time, r.device,"
                + " ifnull(u.user_name,'') as user_name, ifnull(u.dept_name,'') as dept_name"
                + " from pm_notice_read r left join pm_user u on u.id=r.user_id"
                + " where r.notice_id=" + noticeId + " order by r.read_time desc, r.id desc");
    }

    // 未签收名单 = 范围内接收人 - 已签收
    public static List<Map<String, String>> unsigned(String noticeId) {
        List<Map<String, String>> all = scopeRecipients(noticeId);
        List<Map<String, String>> signed = signedRows(noticeId);
        List<String> signedIds = new ArrayList<String>();
        for (Map<String, String> r : signed) {
            signedIds.add(r.get("user_id"));
        }
        List<Map<String, String>> out = new ArrayList<Map<String, String>>();
        for (Map<String, String> u : all) {
            if (!signedIds.contains(u.get("id"))) {
                out.add(u);
            }
        }
        return out;
    }

    // 详情页打开即记一次阅读（同一人同一公告只记一次）
    public static void markView(String noticeId, String uid) {
        if (!Db.isId(noticeId) || !Db.isId(uid)) {
            return;
        }
        Db.update("insert ignore into pm_notice_view(notice_id,user_id,view_time) values("
                + noticeId + "," + uid + ",'" + Db.now() + "')");
    }

    public static long viewCount(String noticeId) {
        if (!Db.isId(noticeId)) {
            return 0L;
        }
        return Db.queryLong("select count(*) from pm_notice_view where notice_id=" + noticeId);
    }

    // 阅读率/签收率统计：接收人数按范围现算，避免历史数据不一致
    public static List<Map<String, String>> stat(String projectId, String from, String to) {
        StringBuilder sql = new StringBuilder();
        sql.append("select n.id, n.title, n.scope, n.project_id, n.create_time,"
                + " ifnull(p.name,'') as project_name,"
                + " case n.scope"
                + "   when 'PROJECT' then (select count(*) from pm_user u"
                + "     where u.del_flag=0 and u.status='NORMAL'"
                + "     and (u.id=(select owner_id from pm_project where id=n.project_id)"
                + "     or u.id in (select user_id from pm_project_member where project_id=n.project_id)))"
                + "   when 'USERS' then (select count(*) from pm_notice_user nu where nu.notice_id=n.id)"
                + "   else (select count(*) from pm_user u where u.del_flag=0 and u.status='NORMAL')"
                + " end as recipients,"
                + " (select count(*) from pm_notice_read r where r.notice_id=n.id) as signed,"
                + " (select count(*) from pm_notice_view v where v.notice_id=n.id) as viewed"
                + " from pm_notice n left join pm_project p on p.id=n.project_id"
                + " where n.del_flag=0");
        if (Db.isId(projectId)) {
            sql.append(" and n.project_id=").append(projectId);
        }
        String f = date(from);
        String t = date(to);
        if (!f.isEmpty()) {
            sql.append(" and n.create_time >= '").append(f).append(" 00:00:00'");
        }
        if (!t.isEmpty()) {
            sql.append(" and n.create_time <= '").append(t).append(" 23:59:59'");
        }
        sql.append(" order by n.id desc limit 200");
        return Db.query(sql.toString());
    }

    // ---------------- 文案 ----------------

    public static String typeText(String v) {
        if ("MEETING".equals(v)) {
            return "会议纪要";
        }
        if ("UPDATE".equals(v)) {
            return "重要更新";
        }
        return "通知";
    }

    public static String scopeText(String scope, String projectName) {
        if ("PROJECT".equals(scope)) {
            return "项目：" + (projectName == null ? "" : projectName);
        }
        if ("USERS".equals(scope)) {
            return "指定人员";
        }
        return "全员";
    }

    public static String stateText(String state) {
        if ("EXPIRED".equals(state)) {
            return "已过期";
        }
        if ("DELETED".equals(state)) {
            return "已删除";
        }
        return "有效";
    }

    private static String normalizeType(String noticeType) {
        return "MEETING".equals(noticeType) || "UPDATE".equals(noticeType) ? noticeType : "NORMAL";
    }

    private static String normalizeScope(String scope) {
        return "PROJECT".equals(scope) || "USERS".equals(scope) ? scope : "ALL";
    }

    private static String expireLiteral(String expireTime) {
        return expireTime != null
                && expireTime.matches("\\d{4}-\\d{2}-\\d{2}( \\d{2}:\\d{2}(:\\d{2})?)?")
                ? "'" + expireTime + "'" : "null";
    }
}
