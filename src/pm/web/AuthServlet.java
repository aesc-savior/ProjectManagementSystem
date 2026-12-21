package pm.web;

import pm.dao.LogDao;
import pm.dao.SecurityDao;
import pm.util.PasswordUtil;
import pm.util.SecurityUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.util.Map;

// 登录与退出：POST /auth?action=login，GET /auth?action=logout
// 模块 19：登录时校验账号有效期、密码策略到期、登录白名单，并记录设备/IP/地点/会话
public class AuthServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        String action = Web.p(req, "action");
        String ctx = req.getContextPath();
        if ("logout".equals(action)) {
            HttpSession s = req.getSession(false);
            if (s != null) {
                Object uid = s.getAttribute("uid");
                Object uname = s.getAttribute("uname");
                if (uid != null) {
                    // PM-102：退出也留痕
                    LogDao.write(String.valueOf(uid), String.valueOf(uname), "LOGOUT",
                            "user:" + uid, "退出系统", Web.ip(req));
                }
                // 模块 19：把本次会话标记为已退出，便于查看历史会话
                SecurityDao.markLogout(s.getId());
                s.invalidate();
            }
            resp.sendRedirect(ctx + "/login.jsp?msg=" + Web.enc("已安全退出"));
            return;
        }
        resp.sendRedirect(ctx + "/login.jsp");
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        req.setCharacterEncoding("UTF-8");
        String ctx = req.getContextPath();
        String action = Web.p(req, "action");
        if (!"login".equals(action)) {
            resp.sendRedirect(ctx + "/login.jsp");
            return;
        }

        String loginId = Web.p(req, "loginId");
        String password = Web.p(req, "password");
        String ip = SecurityUtil.clientIp(req);
        String ua = req.getHeader("User-Agent");
        String device = SecurityUtil.deviceLabel(ua);
        String browser = SecurityUtil.browserOf(ua);
        String os = SecurityUtil.osOf(ua);
        String location = SecurityUtil.locationFor(ip, req);
        Map<String, String> policy = SecurityDao.policy();
        Map<String, String> user = null;
        String reason = "";
        boolean pwdExpired = false;
        boolean remote = false;

        String loginTrim = loginId == null ? "" : loginId.trim();
        if (!SecurityUtil.ipAllowed(policy.get(SecurityUtil.K_WHITELIST), ip)) {
            reason = "IP 不在登录白名单";
        } else if (loginTrim.isEmpty()) {
            reason = "登录账号为空";
        } else {
            user = SecurityDao.findUserByLoginId(loginTrim);
            if (user == null || "1".equals(user.get("del_flag"))) {
                reason = "账号不存在";
            } else if (!"NORMAL".equals(user.get("status"))) {
                reason = "账号已停用";
            } else {
                String oldIp = user.get("last_login_ip");
                remote = oldIp != null && !oldIp.trim().isEmpty() && !oldIp.trim().equals(ip);
                if (!PasswordUtil.matches(password, user.get("salt"), user.get("password"))) {
                    reason = "密码错误";
                } else if (SecurityDao.isAccountExpired(user, policy)) {
                    reason = "账号已过期";
                } else if (SecurityDao.isPasswordExpired(user, policy)) {
                    // 凭据正确但密码到期：允许进入，LoginFilter 会强制跳到修改密码页
                    pwdExpired = true;
                }
            }
        }

        if (!reason.isEmpty()) {
            // PM-102：登录失败留痕；模块 19 另外记录登录明细
            String who = loginTrim.isEmpty() ? "（空账号）" : loginTrim;
            if (who.length() > 64) {
                who = who.substring(0, 64);
            }
            String uid = user == null ? "0" : user.get("id");
            String uname = user == null ? who : user.get("user_name");
            SecurityDao.writeLoginLog(uid, uname, loginTrim, ip, location, device, browser, os, ua,
                    "FAILED", reason, remote, "");
            LogDao.write(uid, uname, "LOGIN_FAIL", "user:" + who, "登录失败：" + reason,
                    ip, "FAILED");
            String err = "IP 不在登录白名单".equals(reason) ? "ip"
                    : ("账号已过期".equals(reason) ? "expired" : "1");
            resp.sendRedirect(ctx + "/login.jsp?error=" + err);
            return;
        }

        // 登录成功：换新会话，避免会话固定攻击
        HttpSession old = req.getSession(false);
        if (old != null) {
            old.invalidate();
        }
        HttpSession session = req.getSession(true);
        session.setAttribute("uid", user.get("id"));
        session.setAttribute("uname", user.get("user_name"));
        session.setAttribute("role", user.get("role_code"));
        session.setAttribute("dept", user.get("dept_name"));
        session.setAttribute("loginId", user.get("login_id"));
        session.setMaxInactiveInterval(60 * 60);

        SecurityDao.markLoginSuccess(user.get("id"), ip, location, device);
        SecurityDao.writeLoginLog(user.get("id"), user.get("user_name"), user.get("login_id"),
                ip, location, device, browser, os, ua, "SUCCESS", "", remote, session.getId());
        String detail = pwdExpired ? "登录系统（密码已过期，需修改）"
                : (remote ? "登录系统（异地登录）" : "登录系统");
        LogDao.write(user.get("id"), user.get("user_name"), "LOGIN", "user:" + user.get("id"),
                detail, ip);

        if (pwdExpired) {
            session.setAttribute("pwdExpired", "1");
            resp.sendRedirect(ctx + "/security?action=password&force=1");
            return;
        }
        resp.sendRedirect(ctx + "/home/index.jsp");
    }
}
