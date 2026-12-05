package pm.web;

import pm.dao.LogDao;
import pm.dao.NoticeDao;
import pm.dao.ProjectDao;
import pm.dao.Db;
import pm.dao.MeetingDao;
import pm.dao.UserDao;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.net.URLEncoder;
import java.util.List;
import java.util.Map;

// 公告：/notice?action=list|view|addForm|save|delete|sign
public class NoticeServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        req.setCharacterEncoding("UTF-8");
        String action = Web.p(req, "action");
        if (action.isEmpty()) {
            action = "list";
        }
        String uid = Web.uid(req);
        boolean all = Web.isAdmin(req);

        if ("view".equals(action)) {
            String id = Web.p(req, "id");
            Map<String, String> row = NoticeDao.get(id, uid);
            if (row == null) {
                redirect(req, resp, "/notice?action=list", "公告不存在");
                return;
            }
            if (!all) {
                boolean ok = "ALL".equals(row.get("scope"))
                        || ("PROJECT".equals(row.get("scope"))
                        && ProjectDao.canView(row.get("project_id"), uid, false))
                        || ("USERS".equals(row.get("scope"))
                        && NoticeDao.isRecipient(id, uid))
                        || uid.equals(row.get("publisher_id"));
                if (!ok) {
                    redirect(req, resp, "/notice?action=list", "你没有该公告的查看权限");
                    return;
                }
            }
            req.setAttribute("row", row);
            req.getRequestDispatcher("/notice/view.jsp").forward(req, resp);
            return;
        }

        if ("addForm".equals(action)) {
            if (!Web.isPm(req)) {
                redirect(req, resp, "/notice?action=list", "只有项目经理可以发布公告");
                return;
            }
            req.setAttribute("projects", ProjectDao.forSelect(uid, all));
            req.setAttribute("users", UserDao.activeUsers());
            req.setAttribute("meetings", MeetingDao.listAll(
                    "", "", "", "", "PUBLISHED", "", uid, all));
            req.getRequestDispatcher("/notice/form.jsp").forward(req, resp);
            return;
        }

        String projectId = Web.p(req, "projectId");
        List<Map<String, String>> rows =
                NoticeDao.list(Web.p(req, "keyword"), projectId, uid, all);
        req.setAttribute("rows", rows);
        req.setAttribute("projects", ProjectDao.forSelect(uid, all));
        req.setAttribute("fKeyword", Web.p(req, "keyword"));
        req.setAttribute("fProjectId", projectId);
        req.getRequestDispatcher("/notice/list.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        req.setCharacterEncoding("UTF-8");
        String action = Web.p(req, "action");
        String id = Web.p(req, "id");
        String uid = Web.uid(req);
        String ctx = req.getContextPath();

        if ("save".equals(action)) {
            if (!Web.isPm(req)) {
                redirect(req, resp, "/notice?action=list", "只有项目经理可以发布公告");
                return;
            }

            String title = Web.p(req, "title");
            String content = Web.p(req, "content");
            String type = Web.p(req, "noticeType");
            String scope = Web.p(req, "scope");
            String projectId = Web.p(req, "projectId");
            String meetingId = Web.p(req, "meetingId");
            String[] userIds = req.getParameterValues("userIds");

            // datetime-local 提交的是 2026-12-05T18:00，转成数据库格式
            String expireTime = Web.p(req, "expireTime").replace('T', ' ');
            if (expireTime.matches("\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}")) {
                expireTime += ":00";
            }

            if (title.isEmpty() || content.isEmpty()) {
                redirect(req, resp, "/notice?action=addForm", "标题和正文不能为空");
                return;
            }

            if (!"MEETING".equals(type) && !"UPDATE".equals(type)) {
                type = "NORMAL";
            }
            if (!"PROJECT".equals(scope) && !"USERS".equals(scope)) {
                scope = "ALL";
            }

            if ("PROJECT".equals(scope)
                    && (!Db.isId(projectId) || "0".equals(projectId))) {
                redirect(req, resp, "/notice?action=addForm", "项目公告必须选择项目");
                return;
            }
            if ("USERS".equals(scope)
                    && (userIds == null || userIds.length == 0)) {
                redirect(req, resp, "/notice?action=addForm", "指定成员可见时至少要选一个人");
                return;
            }
            if ("MEETING".equals(type)
                    && (!Db.isId(meetingId) || "0".equals(meetingId))) {
                redirect(req, resp, "/notice?action=addForm", "会议纪要公告必须选择会议");
                return;
            }

            long noticeId = NoticeDao.add(title, content, type, scope, projectId, meetingId,
                    expireTime, uid, Web.uname(req), userIds);
            if (noticeId <= 0) {
                redirect(req, resp, "/notice?action=addForm", "发布失败，请重试");
                return;
            }

            LogDao.write(uid, Web.uname(req), "ADD", "notice:" + noticeId,
                    "发布公告：" + title, Web.ip(req));
            redirect(req, resp, "/notice?action=list", "公告已发布");
        }else {
            resp.sendRedirect(ctx + "/notice?action=list");
        }
    }

    private void redirect(HttpServletRequest req, HttpServletResponse resp,
                          String path, String msg) throws IOException {
        String sep = path.contains("?") ? "&" : "?";
        resp.sendRedirect(req.getContextPath() + path + sep + "msg=" + URLEncoder.encode(msg, "UTF-8"));
    }
}
