package pm.dao;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// 站内提醒：周报催交（PM-038）
public class RemindDao {

    // 同一个人、同类型、同标题一天只写一条，免得定时任务刷屏；返回新 id，0 表示没写
    public static long add(String userId, String userName, String type,
                           String title, String content, String targetUrl) {
        return add(userId, userName, type, title, content, targetUrl, true);
    }

    public static long add(String userId, String userName, String type,
                           String title, String content, String targetUrl, boolean dedupe) {
        if (!Db.isId(userId)) {
            return 0L;
        }
        if (dedupe) {
            long dup = Db.queryLong("select count(*) from pm_remind where user_id=" + userId
                    + " and type='" + Db.esc(type) + "' and title='" + Db.esc(title) + "'"
                    + " and date(create_time)=curdate()");
            if (dup > 0) {
                return 0L;
            }
        }
        Db.update("insert into pm_remind(user_id,user_name,type,title,content,target_url,"
                + "read_flag,create_time) values(" + userId + ",'" + Db.esc(userName) + "','"
                + Db.esc(type) + "','" + Db.esc(title) + "','" + Db.esc(content) + "','"
                + Db.esc(targetUrl) + "',0,'" + Db.now() + "')");
        return Db.queryLong("select max(id) from pm_remind where user_id=" + userId);
    }

    // 回写微信通道的推送结果（PM-038：站内与微信各一条）
    public static void markWeChat(long remindId, String status, String detail) {
        if (remindId <= 0) {
            return;
        }
        Db.update("update pm_remind set wechat_status='" + Db.esc(status) + "', wechat_detail='"
                + Db.esc(detail) + "' where id=" + remindId);
    }

    public static List<Map<String, String>> list(String uid, String type) {
        String where = " where user_id=" + Db.esc(uid);
        if (type != null && type.matches("[A-Z]{3,10}")) {
            where += " and type='" + type + "'";
        }
        return Db.query("select id,user_id,user_name,type,title,content,target_url,read_flag,create_time,"
                + "wechat_status,wechat_detail from pm_remind" + where
                + " order by read_flag asc, id desc limit 100");
    }

    public static long unreadCount(String uid) {
        if (!Db.isId(uid)) {
            return 0;
        }
        return Db.queryLong("select count(*) from pm_remind where user_id=" + uid + " and read_flag=0");
    }

    public static void markRead(String id, String uid) {
        if (Db.isId(id)) {
            Db.update("update pm_remind set read_flag=1 where id=" + id + " and user_id=" + Db.esc(uid));
        }
    }

    public static void markAllRead(String uid) {
        if (Db.isId(uid)) {
            Db.update("update pm_remind set read_flag=1 where user_id=" + uid);
        }
    }

    // 取项目经理（ADMIN/PM）账号，用于把催交提醒同时推给他们
    public static List<Map<String, String>> managers() {
        return Db.query("select id, user_name from pm_user where del_flag=0 and status='NORMAL'"
                + " and role_code in ('ADMIN','PM') order by id");
    }

    // PM-077 消息收发记录：按类型 / 状态 / 时间筛选
    public static List<Map<String, String>> records(String uid, String type, String state,
                                                    String from, String to) {
        if (!Db.isId(uid)) {
            return new ArrayList<Map<String, String>>();
        }
        StringBuilder w = new StringBuilder(" where user_id=" + uid);
        if (type != null && type.matches("[A-Z]{3,10}")) {
            w.append(" and type='").append(Db.esc(type)).append("'");
        }
        if ("0".equals(state) || "1".equals(state)) {
            w.append(" and read_flag=").append(state);
        } else if ("FAILED".equals(state)) {
            w.append(" and wechat_status in ('FAILED','PENDING')");
        }
        if (from != null && from.matches("\\d{4}-\\d{2}-\\d{2}")) {
            w.append(" and create_time >= '").append(from).append(" 00:00:00'");
        }
        if (to != null && to.matches("\\d{4}-\\d{2}-\\d{2}")) {
            w.append(" and create_time <= '").append(to).append(" 23:59:59'");
        }
        return Db.query("select id,user_id,user_name,type,title,content,target_url,read_flag,"
                + "create_time,wechat_status,wechat_detail from pm_remind" + w
                + " order by id desc limit 200");
    }

    // 失败消息重发：把渠道状态重置成待发送
    public static void resend(String id, String uid) {
        if (Db.isId(id)) {
            Db.update("update pm_remind set wechat_status='PENDING', wechat_detail='手动重发'"
                    + " where id=" + id + " and user_id=" + Db.esc(uid));
        }
    }
}
