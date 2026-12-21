package pm.dao;

import pm.util.PasswordUtil;
import pm.util.SecurityUtil;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 模块 19 账号与登录安全的数据访问。
 * 表：pm_security_policy / pm_login_log / pm_security_audit，以及 pm_user 上的安全字段。
 */
public class SecurityDao {

    private static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static final String LOG_COLS =
            "id,user_id,login_id,user_name,login_time,login_ip,location,device,browser,os,"
                    + "user_agent,session_id,result,fail_reason,remote_login,logout_time,logout_type";

    // ---------------- 安全策略 ----------------

    /** 读取单例策略；表不存在（未执行升级脚本）时退回兼容默认值，保证登录不被卡死。 */
    public static Map<String, String> policy() {
        Map<String, String> p = SecurityUtil.defaultPolicy();
        try {
            Map<String, String> row = Db.queryOne("select password_min_length,require_upper,require_lower,"
                    + "require_digit,require_special,password_expire_days,account_valid_days,login_whitelist"
                    + " from pm_security_policy where id=1");
            if (row != null) {
                for (String k : SecurityUtil.POLICY_KEYS) {
                    if (row.get(k) != null) {
                        p.put(k, row.get(k));
                    }
                }
            }
        } catch (Exception e) {
            System.out.println("[SecurityDao] 未找到安全策略表，使用默认策略：" + e.getMessage());
        }
        return p;
    }

    public static void savePolicy(Map<String, String> p, String operator) {
        Db.update("insert ignore into pm_security_policy(id) values(1)");
        Db.update("update pm_security_policy set"
                + " password_min_length=" + SecurityUtil.intOf(p.get(SecurityUtil.K_MIN_LEN), 6)
                + ", require_upper=" + one(SecurityUtil.boolOf(p.get(SecurityUtil.K_UPPER)))
                + ", require_lower=" + one(SecurityUtil.boolOf(p.get(SecurityUtil.K_LOWER)))
                + ", require_digit=" + one(SecurityUtil.boolOf(p.get(SecurityUtil.K_DIGIT)))
                + ", require_special=" + one(SecurityUtil.boolOf(p.get(SecurityUtil.K_SPECIAL)))
                + ", password_expire_days=" + SecurityUtil.intOf(p.get(SecurityUtil.K_PWD_EXPIRE), 0)
                + ", account_valid_days=" + SecurityUtil.intOf(p.get(SecurityUtil.K_ACC_VALID), 0)
                + ", login_whitelist='" + Db.esc(p.get(SecurityUtil.K_WHITELIST)) + "'"
                + ", update_time='" + Db.now() + "', update_by='" + Db.esc(operator) + "'"
                + " where id=1");
    }

    private static int one(boolean b) {
        return b ? 1 : 0;
    }

    // ---------------- 安全变更留痕 ----------------

    public static void audit(String operatorId, String operatorName, String action, String target,
                             String before, String after, String detail, String ip) {
        try {
            if (!Db.isId(operatorId)) {
                operatorId = "0";
            }
            Db.update("insert into pm_security_audit(operator_id,operator_name,action,target,"
                    + "before_value,after_value,detail,ip,create_time) values("
                    + operatorId + ",'" + Db.esc(cut(operatorName, 64)) + "','" + Db.esc(cut(action, 32))
                    + "','" + Db.esc(cut(target, 128)) + "','" + Db.esc(cut(before, 60000))
                    + "','" + Db.esc(cut(after, 60000)) + "','" + Db.esc(cut(detail, 500))
                    + "','" + Db.esc(cut(ip, 64)) + "','" + Db.now() + "')");
        } catch (Exception e) {
            System.out.println("[SecurityDao] 写安全留痕失败：" + e.getMessage());
        }
    }

    public static List<Map<String, String>> audits(int limit) {
        int n = Math.max(1, Math.min(limit, 500));
        return Db.query("select id,operator_id,operator_name,action,target,before_value,after_value,"
                + "detail,ip,create_time from pm_security_audit order by id desc limit " + n);
    }

    // ---------------- 账号与有效期 ----------------

    /** 按登录账号查用户（含已删除/停用），用于登录认证。 */
    public static Map<String, String> findUserByLoginId(String loginId) {
        if (loginId == null || loginId.trim().isEmpty()) {
            return null;
        }
        return Db.queryOne("select * from pm_user where login_id='" + Db.esc(loginId) + "' limit 1");
    }

    public static Map<String, String> getUserWithSecret(String id) {
        if (!Db.isId(id)) {
            return null;
        }
        return Db.queryOne("select * from pm_user where id=" + id + " and del_flag=0");
    }

    public static Map<String, String> getAccount(String id) {
        if (!Db.isId(id)) {
            return null;
        }
        Map<String, String> row = Db.queryOne("select * from pm_user where id=" + id + " and del_flag=0");
        if (row == null) {
            return null;
        }
        decorateAccount(row, policy());
        return row;
    }

    public static List<Map<String, String>> accounts(String keyword) {
        StringBuilder sql = new StringBuilder("select * from pm_user where del_flag=0");
        if (keyword != null && !keyword.trim().isEmpty()) {
            String k = Db.esc(keyword);
            sql.append(" and (user_name like '%").append(k).append("%' or login_id like '%")
                    .append(k).append("%' or dept_name like '%").append(k).append("%')");
        }
        sql.append(" order by id");
        List<Map<String, String>> rows = Db.query(sql.toString());
        Map<String, String> p = policy();
        for (Map<String, String> r : rows) {
            decorateAccount(r, p);
        }
        return rows;
    }

    private static void decorateAccount(Map<String, String> row, Map<String, String> policy) {
        String explicit = row.get("expire_time");
        String eff = effectiveExpireTime(row, policy);
        row.put("effective_expire", eff);
        String source;
        if (explicit != null && !explicit.trim().isEmpty()) {
            source = "单独指定";
        } else if (SecurityUtil.intOf(policy.get(SecurityUtil.K_ACC_VALID), 0) > 0) {
            source = "按策略默认";
        } else {
            source = "长期有效";
        }
        row.put("expire_source", source);
        row.put("expired", isAccountExpired(row, policy) ? "1" : "0");
    }

    /** 账号到期时间：优先账号上单独指定的 expire_time，否则 create_time + 策略天数；0 天表示长期。 */
    public static String effectiveExpireTime(Map<String, String> user, Map<String, String> policy) {
        if (user == null) {
            return "";
        }
        String explicit = user.get("expire_time");
        if (explicit != null && !explicit.trim().isEmpty()) {
            return explicit.trim();
        }
        int days = SecurityUtil.intOf(policy == null ? null : policy.get(SecurityUtil.K_ACC_VALID), 0);
        if (days <= 0) {
            return "";
        }
        try {
            LocalDateTime base = LocalDateTime.parse(user.get("create_time"), DT);
            return base.plusDays(days).format(DT);
        } catch (Exception e) {
            return "";
        }
    }

    public static boolean isAccountExpired(Map<String, String> user, Map<String, String> policy) {
        String eff = effectiveExpireTime(user, policy);
        if (eff.isEmpty()) {
            return false;
        }
        try {
            return LocalDateTime.now().isAfter(LocalDateTime.parse(eff, DT));
        } catch (Exception e) {
            return false;
        }
    }

    /** 密码有效期从 pwd_update_time 起算；历史数据为空时退回 create_time。 */
    public static boolean isPasswordExpired(Map<String, String> user, Map<String, String> policy) {
        int days = SecurityUtil.intOf(policy == null ? null : policy.get(SecurityUtil.K_PWD_EXPIRE), 0);
        if (days <= 0 || user == null) {
            return false;
        }
        String base = user.get("pwd_update_time");
        if (base == null || base.trim().isEmpty()) {
            base = user.get("create_time");
        }
        try {
            LocalDateTime t = LocalDateTime.parse(base, DT).plusDays(days);
            return LocalDateTime.now().isAfter(t);
        } catch (Exception e) {
            return false;
        }
    }

    public static Map<String, String> accountCounts() {
        Map<String, String> row = null;
        try {
            row = Db.queryOne("select count(*) total,"
                    + " coalesce(sum(case when status='NORMAL' then 1 else 0 end),0) normal,"
                    + " coalesce(sum(case when status='DISABLED' then 1 else 0 end),0) disabled"
                    + " from pm_user where del_flag=0");
        } catch (Exception ignore) {
            // 由下面兜底
        }
        if (row == null) {
            row = new LinkedHashMap<String, String>();
        }
        if (row.get("total") == null) row.put("total", "0");
        if (row.get("normal") == null) row.put("normal", "0");
        if (row.get("disabled") == null) row.put("disabled", "0");
        int expired = 0;
        try {
            for (Map<String, String> u : accounts("")) {
                if ("1".equals(u.get("expired"))) {
                    expired++;
                }
            }
        } catch (Exception ignore) {
            // 忽略
        }
        row.put("expired", String.valueOf(expired));
        return row;
    }

    public static String updateExpire(String id, String expireTime) {
        if (!Db.isId(id)) {
            return "用户编号不合法";
        }
        try {
            if (expireTime == null || expireTime.trim().isEmpty()) {
                Db.update("update pm_user set expire_time=NULL where id=" + id);
            } else {
                Db.update("update pm_user set expire_time='" + Db.esc(expireTime) + "' where id=" + id);
            }
            return null;
        } catch (Exception e) {
            return "保存账号有效期失败：" + e.getMessage();
        }
    }

    public static String updatePassword(String userId, String rawPassword) {
        if (!Db.isId(userId)) {
            return "用户编号不合法";
        }
        try {
            String salt = PasswordUtil.newSalt();
            String hash = PasswordUtil.hash(rawPassword.trim(), salt);
            Db.update("update pm_user set password='" + hash + "', salt='" + salt
                    + "', pwd_update_time='" + Db.now() + "' where id=" + userId);
            return null;
        } catch (Exception e) {
            return "修改密码失败：" + e.getMessage();
        }
    }

    // ---------------- 登录明细与会话 ----------------

    public static void markLoginSuccess(String userId, String ip, String location, String device) {
        try {
            if (!Db.isId(userId)) {
                return;
            }
            Db.update("update pm_user set last_login_time='" + Db.now() + "',"
                    + " last_login_ip='" + Db.esc(cut(ip, 64)) + "',"
                    + " last_login_location='" + Db.esc(cut(location, 128)) + "',"
                    + " last_login_device='" + Db.esc(cut(device, 255)) + "'"
                    + " where id=" + userId);
        } catch (Exception e) {
            System.out.println("[SecurityDao] 更新最近登录信息失败：" + e.getMessage());
        }
    }

    /**
     * 写一条登录明细。失败不影响登录主流程（例如尚未执行升级脚本时）。
     */
    public static long writeLoginLog(String userId, String userName, String loginId,
                                     String ip, String location, String device,
                                     String browser, String os, String userAgent,
                                     String result, String failReason, boolean remote,
                                     String sessionId) {
        try {
            long uid = Db.isId(userId) ? Long.parseLong(userId) : 0L;
            return Db.insert("insert into pm_login_log(user_id,login_id,user_name,login_time,"
                    + "login_ip,location,device,browser,os,user_agent,session_id,result,"
                    + "fail_reason,remote_login,logout_time) values(" + uid + ",'"
                    + Db.esc(cut(loginId, 64)) + "','" + Db.esc(cut(userName, 64)) + "','"
                    + Db.now() + "','" + Db.esc(cut(ip, 64)) + "','"
                    + Db.esc(cut(location, 128)) + "','" + Db.esc(cut(device, 255)) + "','"
                    + Db.esc(cut(browser, 64)) + "','" + Db.esc(cut(os, 64)) + "','"
                    + Db.esc(cut(userAgent, 512)) + "','" + Db.esc(cut(sessionId, 128)) + "','"
                    + ("FAILED".equals(result) ? "FAILED" : "SUCCESS") + "','"
                    + Db.esc(cut(failReason, 255)) + "'," + (remote ? 1 : 0) + ",null)");
        } catch (Exception e) {
            System.out.println("[SecurityDao] 写登录明细失败：" + e.getMessage());
            return 0L;
        }
    }

    public static void markLogout(String sessionId) {
        if (sessionId == null || sessionId.trim().isEmpty()) {
            return;
        }
        try {
            Db.update("update pm_login_log set logout_time='" + Db.now()
                    + "', logout_type='LOGOUT' where session_id='" + Db.esc(sessionId)
                    + "' and result='SUCCESS' and logout_time is null");
        } catch (Exception e) {
            System.out.println("[SecurityDao] 记录退出时间失败：" + e.getMessage());
        }
    }

    public static List<Map<String, String>> logins(String account, String result, String remote,
                                                   String from, String to, String keyword,
                                                   int page, int size) {
        int offset = Math.max(0, (page - 1) * size);
        return Db.query("select " + LOG_COLS + " from pm_login_log"
                + loginWhere(account, result, remote, from, to, keyword)
                + " order by id desc limit " + offset + "," + size);
    }

    public static long countLogins(String account, String result, String remote,
                                   String from, String to, String keyword) {
        return Db.queryLong("select count(*) from pm_login_log"
                + loginWhere(account, result, remote, from, to, keyword));
    }

    private static String loginWhere(String account, String result, String remote,
                                     String from, String to, String keyword) {
        StringBuilder w = new StringBuilder(" where 1=1");
        if (account != null && !account.trim().isEmpty()) {
            String k = Db.esc(account);
            w.append(" and (login_id like '%").append(k).append("%' or user_name like '%")
                    .append(k).append("%')");
        }
        if ("SUCCESS".equals(result) || "FAILED".equals(result)) {
            w.append(" and result='").append(result).append("'");
        }
        if ("1".equals(remote) || "0".equals(remote)) {
            w.append(" and remote_login=").append(remote);
        }
        String f = date(from);
        String t = date(to);
        if (!f.isEmpty()) {
            w.append(" and login_time >= '").append(f).append(" 00:00:00'");
        }
        if (!t.isEmpty()) {
            w.append(" and login_time <= '").append(t).append(" 23:59:59'");
        }
        if (keyword != null && !keyword.trim().isEmpty()) {
            String k = Db.esc(keyword);
            w.append(" and (login_ip like '%").append(k).append("%' or location like '%")
                    .append(k).append("%' or device like '%").append(k).append("%'"
                    + " or fail_reason like '%").append(k).append("%' or user_agent like '%")
                    .append(k).append("%')");
        }
        return w.toString();
    }

    public static Map<String, String> loginLog(String id) {
        if (!Db.isId(id)) {
            return null;
        }
        return Db.queryOne("select " + LOG_COLS + " from pm_login_log where id=" + id);
    }

    /** 查看某账号的历史会话（成功的登录记录）。 */
    public static List<Map<String, String>> loginHistory(String userId, String loginId, int limit) {
        int n = Math.max(1, Math.min(limit, 200));
        StringBuilder w = new StringBuilder(" where result='SUCCESS' and ");
        if (Db.isId(userId)) {
            w.append("user_id=").append(userId);
        } else if (loginId != null && !loginId.trim().isEmpty()) {
            w.append("login_id='").append(Db.esc(loginId)).append("'");
        } else {
            w.append("1=0");
        }
        return Db.query("select " + LOG_COLS
                + ", timestampdiff(minute,login_time,coalesce(logout_time,now())) as duration_minutes"
                + " from pm_login_log" + w.append(" order by id desc limit ").append(n));
    }

    // ---------------- 登录统计 ----------------

    public static Map<String, String> statsSummary(String from, String to) {
        Map<String, String> row = null;
        try {
            row = Db.queryOne("select count(*) total,"
                    + " coalesce(sum(case when result='SUCCESS' then 1 else 0 end),0) success,"
                    + " coalesce(sum(case when result='FAILED' then 1 else 0 end),0) failed,"
                    + " count(distinct case when result='SUCCESS' and user_id>0 then user_id end) active_users,"
                    + " coalesce(sum(case when result='SUCCESS' and remote_login=1 then 1 else 0 end),0) remote_logins"
                    + " from pm_login_log" + dateWhere(from, to));
        } catch (Exception ignore) {
            // 兜底
        }
        if (row == null) {
            row = new LinkedHashMap<String, String>();
        }
        for (String k : new String[]{"total", "success", "failed", "active_users", "remote_logins"}) {
            if (row.get(k) == null) {
                row.put(k, "0");
            }
        }
        return row;
    }

    public static List<Map<String, String>> statsByDay(String from, String to) {
        return Db.query("select * from ("
                + " select date(login_time) d,"
                + " coalesce(sum(case when result='SUCCESS' then 1 else 0 end),0) success,"
                + " coalesce(sum(case when result='FAILED' then 1 else 0 end),0) failed,"
                + " coalesce(sum(case when result='SUCCESS' and remote_login=1 then 1 else 0 end),0) remote"
                + " from pm_login_log" + dateWhere(from, to)
                + " group by date(login_time) order by d desc limit 14) t order by d");
    }

    public static List<Map<String, String>> statsByLocation(String from, String to) {
        return Db.query("select ifnull(nullif(location,''),'未知') name,"
                + " count(*) total,"
                + " coalesce(sum(case when result='SUCCESS' then 1 else 0 end),0) success,"
                + " coalesce(sum(case when result='FAILED' then 1 else 0 end),0) failed,"
                + " coalesce(sum(case when result='SUCCESS' and remote_login=1 then 1 else 0 end),0) remote"
                + " from pm_login_log" + dateWhere(from, to)
                + " group by ifnull(nullif(location,''),'未知') order by total desc, name");
    }

    public static List<Map<String, String>> statsByDevice(String from, String to) {
        return Db.query("select ifnull(nullif(device,''),'未知') name, count(*) total,"
                + " coalesce(sum(case when result='SUCCESS' then 1 else 0 end),0) success,"
                + " coalesce(sum(case when result='FAILED' then 1 else 0 end),0) failed"
                + " from pm_login_log" + dateWhere(from, to)
                + " group by ifnull(nullif(device,''),'未知') order by total desc, name limit 10");
    }

    public static List<Map<String, String>> statsTopUsers(String from, String to) {
        return Db.query("select user_id, max(login_id) account, max(user_name) user_name, count(*) total,"
                + " coalesce(sum(case when result='SUCCESS' then 1 else 0 end),0) success,"
                + " coalesce(sum(case when result='FAILED' then 1 else 0 end),0) failed,"
                + " coalesce(sum(case when result='SUCCESS' and remote_login=1 then 1 else 0 end),0) remote"
                + " from pm_login_log" + dateWhere(from, to)
                + " group by user_id, login_id order by success desc, total desc limit 10");
    }

    public static List<Map<String, String>> remoteLogins(String from, String to, int limit) {
        int n = Math.max(1, Math.min(limit, 200));
        return Db.query("select " + LOG_COLS + " from pm_login_log"
                + dateWhere(from, to)
                + " and result='SUCCESS' and remote_login=1 order by id desc limit " + n);
    }

    private static String dateWhere(String from, String to) {
        StringBuilder w = new StringBuilder(" where 1=1");
        String f = date(from);
        String t = date(to);
        if (!f.isEmpty()) {
            w.append(" and login_time >= '").append(f).append(" 00:00:00'");
        }
        if (!t.isEmpty()) {
            w.append(" and login_time <= '").append(t).append(" 23:59:59'");
        }
        return w.toString();
    }

    private static String date(String v) {
        return v != null && v.matches("\\d{4}-\\d{2}-\\d{2}") ? v : "";
    }

    private static String cut(String s, int max) {
        if (s == null) {
            return "";
        }
        return s.length() <= max ? s : s.substring(0, max);
    }
}
