package pm.web;

import pm.dao.LogDao;
import pm.dao.ProjectDao;
import pm.dao.RemindDao;
import pm.dao.TodoDao;
import pm.dao.UserDao;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.net.URLEncoder;
import java.util.List;
import java.util.Map;

// PM-078 待办事项：/todo?action=list|addForm|save|finish
public class TodoServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        req.setCharacterEncoding("UTF-8");
        String action = Web.p(req, "action");
        if (action.isEmpty()) {
            action = "list";
        }
        String uid = Web.uid(req);

        if ("addForm".equals(action)) {
            req.setAttribute("users", UserDao.activeUsers());
            req.setAttribute("projects", ProjectDao.forSelect(uid, Web.isAdmin(req)));
            req.getRequestDispatcher("/todo/form.jsp").forward(req, resp);
            return;
        }

        String box = "sent".equals(Web.p(req, "box")) ? "sent" : "mine";
        List<Map<String, String>> rows = TodoDao.list(box, Web.p(req, "status"),
                Web.p(req, "keyword"), uid);
        req.setAttribute("rows", rows);
        req.setAttribute("box", box);
        req.setAttribute("fStatus", Web.p(req, "status"));
        req.setAttribute("fKeyword", Web.p(req, "keyword"));
        req.getRequestDispatcher("/todo/list.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        req.setCharacterEncoding("UTF-8");
        String action = Web.p(req, "action");
        String id = Web.p(req, "id");
        String uid = Web.uid(req);

        if ("save".equals(action)) {
            String title = Web.p(req, "title");
            String toUserId = Web.p(req, "toUserId");
            String error = TodoDao.add(title, Web.p(req, "content"), Web.p(req, "projectId"), "",
                    uid, Web.uname(req), toUserId, Web.p(req, "dueDate"));
            if (error != null) {
                redirect(req, resp, "/todo?action=addForm", error);
                return;
            }
            // 复用站内提醒通道通知接收人（PM-076 的提醒入口会显示未读数）
            // 通知失败不影响待办本身，所以单独兜住异常
            try {
                RemindDao.add(toUserId, UserDao.name(toUserId), "TODO",
                        "你有一条新待办：" + title,
                        "来自 " + Web.uname(req) + "，请及时处理。",
                        "/todo?action=list", false);
            } catch (Exception ignore) {
                // 提醒表不可用时忽略，待办已成功写入
            }
            LogDao.write(uid, Web.uname(req), "ADD", "todo", "下发待办：" + title, Web.ip(req));
            redirect(req, resp, "/todo?action=list&box=sent", "待办已下发");
        } else if ("finish".equals(action)) {
            if (TodoDao.finish(id, uid)) {
                LogDao.write(uid, Web.uname(req), "UPDATE", "todo:" + id, "完成待办", Web.ip(req));
                redirect(req, resp, "/todo?action=list", "已标记完成");
            } else {
                redirect(req, resp, "/todo?action=list", "只有接收人可以处理该待办");
            }
        } else {
            resp.sendRedirect(req.getContextPath() + "/todo?action=list");
        }
    }

    private void redirect(HttpServletRequest req, HttpServletResponse resp,
                          String path, String msg) throws IOException {
        String sep = path.contains("?") ? "&" : "?";
        resp.sendRedirect(req.getContextPath() + path + sep + "msg=" + URLEncoder.encode(msg, "UTF-8"));
    }
}
