package pm.web;

import pm.dao.Db;
import pm.dao.LogDao;
import pm.dao.SecurityDao;
import pm.util.PasswordUtil;
import pm.util.SecurityUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.net.URLEncoder;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 模块 19 账号与登录安全。
 * /security?action=policy        安全策略（密码策略、账号有效期、登录白名单、变更留痕）
 *           action=savePolicy    POST 保存策略（仅管理员，字段白名单 + 留痕）
 *           action=saveExpire    POST 设置/清除单个账号的到期日（仅管理员，留痕）
 *           action=logins        登录明细（设备、IP、地点、失败原因）
 *           action=loginDetail   单条登录详情 + 历史会话
 *           action=stats         活跃账号数、登录失败率、异地登录次数
 *           action=receipts      账号开通回执列表
 *           action=receipt       打印账号开通回执单（含初始密码信封栏）
 *           action=password      本人修改密码（所有登录用户）
 */
@WebServlet("/security")
public class SecurityServlet extends HttpServlet {

    private static final int LOGIN_PAGE_SIZE = 20;
    private static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        String action = Web.p(req, "action");
        if (action.isEmpty()) {
            action = "policy";
        }
        if ("password".equals(action)) {
            passwordForm(req, resp);
            return;
        }
        if (forceChange(req, resp)) {
            return;
        }
        if (!Web.isAdmin(req)) {
            deny(req, resp);
            return;
        }
        try {
            if ("logins".equals(action)) {
                logins(req, resp);
            } else if ("loginDetail".equals(action)) {
                loginDetail(req, resp);
            } else if ("stats".equals(action)) {
                stats(req, resp);
            } else if ("receipts".equals(action)) {
                receipts(req, resp);
            } else if ("receipt".equals(action)) {
                receipt(req, resp);
            } else {
                policyPage(req, resp);
            }
        } catch (Exception e) {
            throw new ServletException(e);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        req.setCharacterEncoding("UTF-8");
        String action = Web.p(req, "action");
        if ("changePassword".equals(action)) {
            changePassword(req, resp);
            return;
        }
        if (forceChange(req, resp)) {
            return;
        }
        if (!Web.isAdmin(req)) {
            deny(req, resp);
            return;
        }
        try {
            if ("savePolicy".equals(action)) {
                savePolicy(req, resp);
            } else if ("saveExpire".equals(action)) {
                saveExpire(req, resp);
            } else {
                redirect(req, resp, "/security?action=policy", "");
            }
        } catch (Exception e) {
            throw new ServletException(e);
        }
    }

    // ---------------- 安全策略页面（PM-243） ----------------

    private void policyPage(HttpServletRequest req, HttpServletResponse resp)
            throws Exception {
        String keyword = Web.p(req, "keyword");
        req.setAttribute("policy", SecurityDao.policy());
        req.setAttribute("accounts", SecurityDao.accounts(keyword));
        req.setAttribute("audits", SecurityDao.audits(100));
        req.setAttribute("fKeyword", keyword);
        req.setAttribute("currentIp", SecurityUtil.clientIp(req));
        req.getRequestDispatcher("/WEB-INF/security/policy.jsp").forward(req, resp);
    }

    private void savePolicy(HttpServletRequest req, HttpServletResponse resp) throws Exception {
        Map<String, String> old = SecurityDao.policy();
        String ip = SecurityUtil.clientIp(req);

        // 可改字段白名单：只读取下面这些明确列出的参数，其它参数一律忽略
        int minLen = intParam(req, "passwordMinLength");
        int pwdExpire = intParam(req, "passwordExpireDays");
        int accValid = intParam(req, "accountValidDays");
        boolean upper = req.getParameter("requireUpper") != null;
        boolean lower = req.getParameter("requireLower") != null;
        boolean digit = req.getParameter("requireDigit") != null;
        boolean special = req.getParameter("requireSpecial") != null;
        String whitelistRaw = Web.p(req, "loginWhitelist");

        String error = "";
        if (minLen < 6 || minLen > 64) {
            error = "密码最小长度必须在 6~64 之间";
        } else if (pwdExpire < 0 || pwdExpire > 3650) {
            error = "密码有效期必须在 0~3650 天之间（0=永不过期）";
        } else if (accValid < 0 || accValid > 3650) {
            error = "账号默认有效期必须在 0~3650 天之间（0=永久）";
        }
        SecurityUtil.WhitelistResult wl = SecurityUtil.normalizeWhitelist(whitelistRaw);
        if (error.isEmpty() && wl.error != null) {
            error = wl.error;
        }

        Map<String, String> next = SecurityUtil.defaultPolicy();
        next.put(SecurityUtil.K_MIN_LEN, String.valueOf(minLen));
        next.put(SecurityUtil.K_UPPER, upper ? "1" : "0");
        next.put(SecurityUtil.K_LOWER, lower ? "1" : "0");
        next.put(SecurityUtil.K_DIGIT, digit ? "1" : "0");
        next.put(SecurityUtil.K_SPECIAL, special ? "1" : "0");
        next.put(SecurityUtil.K_PWD_EXPIRE, String.valueOf(pwdExpire));
        next.put(SecurityUtil.K_ACC_VALID, String.valueOf(accValid));
        next.put(SecurityUtil.K_WHITELIST, wl.text == null ? "" : wl.text);

        if (error.isEmpty() && !wl.text.isEmpty() && !SecurityUtil.ipAllowed(wl.text, ip)) {
            error = "当前登录 IP（" + ip + "）不在新白名单中，保存后您将无法登录；请先把当前 IP 加入白名单";
        }
        Map<String, String> me = SecurityDao.getAccount(Web.uid(req));
        if (error.isEmpty() && me != null && SecurityDao.isAccountExpired(me, next)
                && !SecurityDao.isAccountExpired(me, old)) {
            error = "新的账号有效期策略会使当前登录管理员账号立即过期，请先为该账号设置更晚的到期日";
        }
        if (!error.isEmpty()) {
            redirect(req, resp, "/security?action=policy", error);
            return;
        }

        SecurityDao.savePolicy(next, Web.uname(req));
        SecurityDao.audit(Web.uid(req), Web.uname(req), "POLICY_UPDATE", "security:policy",
                SecurityUtil.policyText(old), SecurityUtil.policyText(next),
                "修改密码策略/账号有效期/登录白名单", ip);
        LogDao.write(Web.uid(req), Web.uname(req), "UPDATE", "security:policy",
                "修改密码策略/账号有效期/登录白名单", ip);
        redirect(req, resp, "/security?action=policy", "安全策略已保存并留痕");
    }

    private void saveExpire(HttpServletRequest req, HttpServletResponse resp) throws Exception {
        String id = Web.p(req, "id");
        String expireDate = Web.p(req, "expireDate");
        String keyword = Web.p(req, "keyword");
        String back = "/security?action=policy&keyword=" + Web.enc(keyword);
        Map<String, String> account = SecurityDao.getAccount(id);
        if (account == null) {
            redirect(req, resp, back, "账号不存在");
            return;
        }

        String newExpire = "";
        if (!expireDate.isEmpty()) {
            if (!expireDate.matches("\\d{4}-\\d{2}-\\d{2}")) {
                redirect(req, resp, back, "到期日格式应为 yyyy-MM-dd");
                return;
            }
            try {
                LocalDate d = LocalDate.parse(expireDate);
                newExpire = d + " 23:59:59";
            } catch (Exception e) {
                redirect(req, resp, back, "到期日不是有效日期");
                return;
            }
        }
        if (id.equals(Web.uid(req)) && !newExpire.isEmpty()
                && LocalDateTime.now().isAfter(LocalDateTime.parse(newExpire, DT))) {
            redirect(req, resp, back, "不能把当前登录账号的有效期设到过去");
            return;
        }

        String error = SecurityDao.updateExpire(id, newExpire);
        if (error != null) {
            redirect(req, resp, back, error);
            return;
        }
        String before = account.get("expire_time");
        if (before == null || before.trim().isEmpty()) {
            before = "（未单独指定，按策略默认/长期）";
        }
        String after = newExpire.isEmpty() ? "（已清除，按策略默认/长期）" : newExpire;
        SecurityDao.audit(Web.uid(req), Web.uname(req), "ACCOUNT_EXPIRE", "user:" + id,
                before, after, "修改账号有效期：" + account.get("user_name")
                        + "（" + account.get("login_id") + "）", SecurityUtil.clientIp(req));
        LogDao.write(Web.uid(req), Web.uname(req), "UPDATE", "user:" + id,
                "修改账号有效期：" + account.get("user_name"), SecurityUtil.clientIp(req));
        redirect(req, resp, back, newExpire.isEmpty() ? "已清除单独指定的到期日" : "账号有效期已保存");
    }

    // ---------------- 登录明细（PM-246） ----------------

    private void logins(HttpServletRequest req, HttpServletResponse resp) throws Exception {
        String account = Web.p(req, "fAccount");
        String result = Web.p(req, "fResult");
        String remote = Web.p(req, "fRemote");
        String from = Web.p(req, "from");
        String to = Web.p(req, "to");
        String keyword = Web.p(req, "keyword");
        int page = Math.max(1, Web.i(req, "page", 1));

        long total = SecurityDao.countLogins(account, result, remote, from, to, keyword);
        int pages = (int) Math.ceil(total / (double) LOGIN_PAGE_SIZE);
        if (pages < 1) {
            pages = 1;
        }
        if (page > pages) {
            page = pages;
        }
        List<Map<String, String>> rows = SecurityDao.logins(account, result, remote, from, to,
                keyword, page, LOGIN_PAGE_SIZE);
        req.setAttribute("rows", rows);
        req.setAttribute("total", total);
        req.setAttribute("page", page);
        req.setAttribute("pages", pages);
        req.setAttribute("fAccount", account);
        req.setAttribute("fResult", result);
        req.setAttribute("fRemote", remote);
        req.setAttribute("fFrom", from);
        req.setAttribute("fTo", to);
        req.setAttribute("fKeyword", keyword);
        req.getRequestDispatcher("/WEB-INF/security/logins.jsp").forward(req, resp);
    }

    private void loginDetail(HttpServletRequest req, HttpServletResponse resp) throws Exception {
        String id = Web.p(req, "id");
        Map<String, String> row = SecurityDao.loginLog(id);
        if (row == null) {
            redirect(req, resp, "/security?action=logins", "登录记录不存在");
            return;
        }
        req.setAttribute("row", row);
        req.setAttribute("history", SecurityDao.loginHistory(row.get("user_id"),
                row.get("login_id"), 50));
        req.getRequestDispatcher("/WEB-INF/security/login_detail.jsp").forward(req, resp);
    }

    // ---------------- 登录统计（PM-245） ----------------

    private void stats(HttpServletRequest req, HttpServletResponse resp) throws Exception {
        String from = Web.p(req, "from");
        String to = Web.p(req, "to");
        req.setAttribute("from", from);
        req.setAttribute("to", to);
        req.setAttribute("summary", SecurityDao.statsSummary(from, to));
        req.setAttribute("days", SecurityDao.statsByDay(from, to));
        req.setAttribute("locations", SecurityDao.statsByLocation(from, to));
        req.setAttribute("devices", SecurityDao.statsByDevice(from, to));
        req.setAttribute("topUsers", SecurityDao.statsTopUsers(from, to));
        req.setAttribute("remoteLogins", SecurityDao.remoteLogins(from, to, 20));
        req.setAttribute("accountCounts", SecurityDao.accountCounts());
        req.getRequestDispatcher("/WEB-INF/security/stats.jsp").forward(req, resp);
    }

    // ---------------- 账号开通回执（PM-244） ----------------

    private void receipts(HttpServletRequest req, HttpServletResponse resp) throws Exception {
        String keyword = Web.p(req, "keyword");
        req.setAttribute("accounts", SecurityDao.accounts(keyword));
        req.setAttribute("fKeyword", keyword);
        req.getRequestDispatcher("/WEB-INF/security/receipts.jsp").forward(req, resp);
    }

    private void receipt(HttpServletRequest req, HttpServletResponse resp) throws Exception {
        String id = Web.p(req, "id");
        Map<String, String> account = SecurityDao.getAccount(id);
        if (account == null) {
            redirect(req, resp, "/security?action=receipts", "账号不存在");
            return;
        }
        req.setAttribute("account", account);
        req.setAttribute("receiptNo", "KH-" + Db.today().replace("-", "") + "-" + id);
        req.setAttribute("printTime", Db.now());
        req.setAttribute("printer", Web.uname(req));
        SecurityDao.audit(Web.uid(req), Web.uname(req), "RECEIPT_PRINT", "user:" + id,
                "", account.get("effective_expire"),
                "打印账号开通回执：" + account.get("user_name") + "（" + account.get("login_id") + "）",
                SecurityUtil.clientIp(req));
        req.getRequestDispatcher("/WEB-INF/security/receipt.jsp").forward(req, resp);
    }

    // ---------------- 本人修改密码 ----------------

    private void passwordForm(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        Map<String, String> me = SecurityDao.getAccount(Web.uid(req));
        if (me == null) {
            resp.sendRedirect(req.getContextPath() + "/auth?action=logout");
            return;
        }
        req.setAttribute("me", me);
        req.setAttribute("policy", SecurityDao.policy());
        req.setAttribute("force", Web.p(req, "force"));
        req.getRequestDispatcher("/WEB-INF/security/password.jsp").forward(req, resp);
    }

    private void changePassword(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        String uid = Web.uid(req);
        Map<String, String> me = SecurityDao.getUserWithSecret(uid);
        if (me == null) {
            deny(req, resp);
            return;
        }
        String current = Web.p(req, "currentPassword");
        String next = Web.p(req, "newPassword");
        String confirm = Web.p(req, "confirmPassword");
        String error = "";
        if (current.isEmpty() || !PasswordUtil.matches(current, me.get("salt"), me.get("password"))) {
            error = "当前密码不正确";
        } else if (next.isEmpty()) {
            error = "新密码不能为空";
        } else if (!next.equals(confirm)) {
            error = "两次输入的新密码不一致";
        } else if (next.equals(current)) {
            error = "新密码不能与当前密码相同";
        } else {
            error = SecurityUtil.passwordError(next, SecurityDao.policy());
            if (error == null) {
                error = "";
            }
        }
        if (!error.isEmpty()) {
            redirect(req, resp, "/security?action=password", error);
            return;
        }
        String saveError = SecurityDao.updatePassword(uid, next);
        if (saveError != null) {
            redirect(req, resp, "/security?action=password", saveError);
            return;
        }
        SecurityDao.audit(uid, Web.uname(req), "PASSWORD_CHANGE", "user:" + uid,
                "", "", "本人修改登录密码", SecurityUtil.clientIp(req));
        LogDao.write(uid, Web.uname(req), "UPDATE", "user:" + uid, "修改本人登录密码",
                SecurityUtil.clientIp(req));
        HttpSession session = req.getSession(false);
        if (session != null) {
            session.removeAttribute("pwdExpired");
        }
        resp.sendRedirect(req.getContextPath() + "/home/index.jsp?msg="
                + Web.enc("密码修改成功"));
    }

    // ---------------- 公共 ----------------

    private boolean forceChange(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        HttpSession s = req.getSession(false);
        if (s != null && "1".equals(String.valueOf(s.getAttribute("pwdExpired")))) {
            resp.sendRedirect(req.getContextPath() + "/security?action=password&force=1");
            return true;
        }
        return false;
    }

    private void deny(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        resp.sendRedirect(req.getContextPath() + "/home/index.jsp?msg="
                + Web.enc("只有系统管理员可以访问账号与登录安全"));
    }

    private void redirect(HttpServletRequest req, HttpServletResponse resp,
                          String path, String msg) throws IOException {
        String sep = path.contains("?") ? "&" : "?";
        resp.sendRedirect(req.getContextPath() + path + sep + "msg="
                + URLEncoder.encode(msg == null ? "" : msg, "UTF-8"));
    }

    private int intParam(HttpServletRequest req, String name) {
        try {
            return Integer.parseInt(Web.p(req, name));
        } catch (Exception e) {
            return -1;
        }
    }
}
