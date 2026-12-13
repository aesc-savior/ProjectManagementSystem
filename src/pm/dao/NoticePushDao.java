package pm.dao;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// 公告推送记录（PM-054）：范围内成员的小程序订阅消息下发情况
// 真实环境需要 AppID + 模板 ID，这里按项目约定做本地模拟：已绑定微信=成功，未绑定=失败可重试
public class NoticePushDao {

    // 推送一次；onlyFailed=true 时只重试之前失败的人
    public static Map<String, String> push(String noticeId, List<Map<String, String>> recipients,
                                           boolean onlyFailed) {
        Map<String, String> bound = new HashMap<String, String>();
        if (!recipients.isEmpty()) {
            StringBuilder ids = new StringBuilder();
            for (Map<String, String> u : recipients) {
                if (ids.length() > 0) {
                    ids.append(',');
                }
                ids.append(u.get("id"));
            }
            for (Map<String, String> b : Db.query("select user_id, openid from pm_mp_user"
                    + " where user_id in (" + ids + ")")) {
                bound.put(b.get("user_id"), b.get("openid") == null ? "" : b.get("openid"));
            }
        }

        int sent = 0;
        int failed = 0;
        for (Map<String, String> u : recipients) {
            String uid = u.get("id");
            if (onlyFailed) {
                long before = Db.queryLong("select count(*) from pm_notice_push"
                        + " where notice_id=" + noticeId + " and user_id=" + uid
                        + " and status='FAILED'");
                if (before == 0) {
                    continue;
                }
            }
            String openid = bound.get(uid);
            boolean ok = openid != null && !openid.isEmpty();
            String status = ok ? "SENT" : "FAILED";
            String detail = ok ? "小程序订阅消息已下发（模拟）" : "未绑定微信，未推送";
            if (ok) {
                sent++;
            } else {
                failed++;
            }
            Db.update("insert into pm_notice_push(notice_id,user_id,user_name,channel,status,"
                    + "detail,retry_count,push_time) values(" + noticeId + "," + uid + ",'"
                    + Db.esc(u.get("user_name")) + "','MP','" + status + "','" + Db.esc(detail) + "',"
                    + (onlyFailed ? 1 : 0) + ",'" + Db.now() + "')"
                    + " on duplicate key update status=values(status), detail=values(detail),"
                    + " push_time=values(push_time), retry_count=retry_count+"
                    + (onlyFailed ? 1 : 0));
        }

        Map<String, String> m = new HashMap<String, String>();
        m.put("sent", String.valueOf(sent));
        m.put("failed", String.valueOf(failed));
        return m;
    }

    public static Map<String, String> summary(String noticeId) {
        Map<String, String> m = new HashMap<String, String>();
        m.put("SENT", "0");
        m.put("FAILED", "0");
        m.put("total", "0");
        if (!Db.isId(noticeId)) {
            return m;
        }
        for (Map<String, String> r : Db.query("select status, count(*) as cnt from pm_notice_push"
                + " where notice_id=" + noticeId + " group by status")) {
            m.put(r.get("status"), r.get("cnt"));
        }
        m.put("total", String.valueOf(Db.queryLong(
                "select count(*) from pm_notice_push where notice_id=" + noticeId)));
        return m;
    }

    public static List<Map<String, String>> rows(String noticeId, String status) {
        List<Map<String, String>> list = new ArrayList<Map<String, String>>();
        if (!Db.isId(noticeId)) {
            return list;
        }
        String where = " where notice_id=" + noticeId;
        if ("SENT".equals(status) || "FAILED".equals(status)) {
            where += " and status='" + status + "'";
        }
        return Db.query("select id, notice_id, user_id, user_name, channel, status, detail,"
                + " retry_count, push_time from pm_notice_push" + where + " order by id");
    }
}
