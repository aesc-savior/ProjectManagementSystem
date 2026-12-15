package pm.dao;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

// 操作日志：登录、增删改、提交、审批、上传下载、支付、导出、导入等关键动作留痕
public class LogDao {

    private static final String SELECT =
            "select id,user_id,user_name,action,target,detail,ip,result,create_time from pm_log";

    // 兼容旧调用：结果默认成功
    public static void write(String userId, String userName, String action,
                             String target, String detail, String ip) {
        write(userId, userName, action, target, detail, ip, "SUCCESS");
    }

    // 写日志失败不影响主流程，只打印到控制台；result 取 SUCCESS / FAILED
    public static void write(String userId, String userName, String action,
                             String target, String detail, String ip, String result) {
        try {
            Db.update("insert into pm_log(user_id,user_name,action,target,detail,ip,result,create_time)"
                    + " values('" + Db.esc(userId) + "','" + Db.esc(userName) + "','"
                    + Db.esc(action) + "','" + Db.esc(target) + "','" + Db.esc(detail) + "','"
                    + Db.esc(ip) + "','" + Db.esc("FAILED".equals(result) ? "FAILED" : "SUCCESS")
                    + "','" + Db.now() + "')");
        } catch (Exception e) {
            System.out.println("[LogDao] 写日志失败：" + e.getMessage());
        }
    }

    // 组合查询：动作、结果、操作人、关键词（对象/说明）、时间范围
    public static List<Map<String, String>> list(String action, String result, String user,
                                                 String keyword, String from, String to,
                                                 int page, int size) {
        int offset = Math.max(0, (page - 1) * size);
        return Db.query(SELECT + buildWhere(action, result, user, keyword, from, to)
                + " order by id desc limit " + offset + "," + size);
    }

    // 导出用：不分页，最多 5000 条
    public static List<Map<String, String>> listAll(String action, String result, String user,
                                                    String keyword, String from, String to,
                                                    int limit) {
        int n = Math.max(1, Math.min(limit, 5000));
        return Db.query(SELECT + buildWhere(action, result, user, keyword, from, to)
                + " order by id desc limit " + n);
    }

    public static long count(String action, String result, String user,
                             String keyword, String from, String to) {
        return Db.queryLong("select count(*) from pm_log"
                + buildWhere(action, result, user, keyword, from, to));
    }

    private static String buildWhere(String action, String result, String user,
                                     String keyword, String from, String to) {
        StringBuilder w = new StringBuilder(" where 1=1");
        if (action != null && action.matches("[A-Z_]{3,20}")) {
            w.append(" and action='").append(action).append("'");
        }
        if ("SUCCESS".equals(result) || "FAILED".equals(result)) {
            w.append(" and result='").append(result).append("'");
        }
        if (user != null && !user.trim().isEmpty()) {
            w.append(" and user_name like '%").append(Db.esc(user)).append("%'");
        }
        if (keyword != null && !keyword.trim().isEmpty()) {
            String k = Db.esc(keyword);
            w.append(" and (user_name like '%").append(k).append("%' or target like '%")
                    .append(k).append("%' or detail like '%").append(k).append("%')");
        }
        String f = date(from);
        String t = date(to);
        if (!f.isEmpty()) {
            w.append(" and create_time >= '").append(f).append(" 00:00:00'");
        }
        if (!t.isEmpty()) {
            w.append(" and create_time <= '").append(t).append(" 23:59:59'");
        }
        return w.toString();
    }

    // 日期参数只接受 yyyy-MM-dd，避免拼接出错或注入
    private static String date(String v) {
        return v != null && v.matches("\\d{4}-\\d{2}-\\d{2}") ? v : "";
    }

    // 动作码转中文，页面和导出共用
    public static String actionText(String action) {
        if ("LOGIN".equals(action)) return "登录";
        if ("LOGIN_FAIL".equals(action)) return "登录失败";
        if ("LOGOUT".equals(action)) return "退出";
        if ("ADD".equals(action)) return "新增";
        if ("UPDATE".equals(action)) return "修改";
        if ("DELETE".equals(action)) return "删除";
        if ("ARCHIVE".equals(action)) return "归档";
        if ("SUBMIT".equals(action)) return "提交";
        if ("APPROVE".equals(action)) return "审批";
        if ("UPLOAD".equals(action)) return "上传";
        if ("DOWNLOAD".equals(action)) return "下载";
        if ("PAY".equals(action)) return "支付";
        if ("EXPORT".equals(action)) return "导出";
        if ("IMPORT".equals(action)) return "导入";
        return action == null ? "" : action;
    }

    // ---------------- 日志统计（按时间范围 + 操作人，忽略动作/结果筛选） ----------------

    // 汇总：总数、失败、登录失败、登录、退出、涉及账号数
    public static Map<String, String> summary(String from, String to, String user) {
        Map<String, String> row = Db.queryOne("select count(*) as total,"
                + " sum(case when result='FAILED' then 1 else 0 end) as failed,"
                + " sum(case when action='LOGIN_FAIL' then 1 else 0 end) as login_fail,"
                + " sum(case when action='LOGIN' then 1 else 0 end) as login,"
                + " sum(case when action='LOGOUT' then 1 else 0 end) as logout,"
                + " count(distinct user_id) as users"
                + " from pm_log" + buildWhere("", "", user, "", from, to));
        if (row == null) {
            row = new HashMap<String, String>();
        }
        if (row.get("total") == null) row.put("total", "0");
        if (row.get("failed") == null) row.put("failed", "0");
        if (row.get("login_fail") == null) row.put("login_fail", "0");
        if (row.get("login") == null) row.put("login", "0");
        if (row.get("logout") == null) row.put("logout", "0");
        if (row.get("users") == null) row.put("users", "0");
        return row;
    }

    // 按动作统计：次数 + 其中失败次数
    public static List<Map<String, String>> byAction(String from, String to, String user) {
        return Db.query("select action, count(*) as cnt,"
                + " sum(case when result='FAILED' then 1 else 0 end) as failed"
                + " from pm_log" + buildWhere("", "", user, "", from, to)
                + " group by action order by cnt desc, action");
    }

    // 按结果统计
    public static List<Map<String, String>> byResult(String from, String to, String user) {
        return Db.query("select result, count(*) as cnt from pm_log"
                + buildWhere("", "", user, "", from, to) + " group by result");
    }

    // 按天统计最近 14 天（按天升序返回，方便画趋势）
    public static List<Map<String, String>> byDay(String from, String to, String user) {
        return Db.query("select d, cnt, failed from ("
                + " select date(create_time) as d, count(*) as cnt,"
                + " sum(case when result='FAILED' then 1 else 0 end) as failed"
                + " from pm_log" + buildWhere("", "", user, "", from, to)
                + " group by date(create_time) order by d desc limit 14) t order by d");
    }

    // 操作次数 Top10：次数 + 其中登录失败次数
    public static List<Map<String, String>> byUser(String from, String to) {
        return Db.query("select user_name, count(*) as cnt,"
                + " sum(case when action='LOGIN_FAIL' then 1 else 0 end) as login_fail"
                + " from pm_log" + buildWhere("", "", "", "", from, to)
                + " and user_name<>'' group by user_name order by cnt desc, user_name limit 10");
    }
}
