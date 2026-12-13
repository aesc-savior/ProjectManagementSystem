package pm.web;

import pm.dao.LogDao;
import pm.dao.UserDao;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.util.Map;

// 登录与退出：POST /auth?action=login，GET /auth?action=logout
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
        Map<String, String> user = UserDao.login(loginId, password);
        if (user == null) {
            // PM-102：登录失败留痕（账号、原因、IP、时间），不阻断跳转
            String reason = UserDao.loginFailReason(loginId, password);
            if (reason.isEmpty()) {
                reason = "账号或密码错误";
            }
            String who = loginId == null || loginId.trim().isEmpty() ? "（空账号）" : loginId.trim();
            if (who.length() > 64) {
                who = who.substring(0, 64);
            }
            LogDao.write("0", who, "LOGIN_FAIL", "user:" + who, "登录失败：" + reason,
                    Web.ip(req), "FAILED");
            resp.sendRedirect(ctx + "/login.jsp?error=1");
            return;
        }

        HttpSession session = req.getSession(true);
        session.setAttribute("uid", user.get("id"));
        session.setAttribute("uname", user.get("user_name"));
        session.setAttribute("role", user.get("role_code"));
        session.setAttribute("dept", user.get("dept_name"));
        session.setAttribute("loginId", user.get("login_id"));
        session.setMaxInactiveInterval(60 * 60);

        LogDao.write(user.get("id"), user.get("user_name"), "LOGIN", "user:" + user.get("id"),
                "登录系统", Web.ip(req));
        resp.sendRedirect(ctx + "/home/index.jsp");
    }
}
