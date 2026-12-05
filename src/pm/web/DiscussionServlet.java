package pm.web;

import pm.dao.Db;
import pm.dao.DiscussionDao;
import pm.dao.LogDao;
import pm.dao.ProjectDao;
import pm.dao.TaskDao;
import pm.util.UploadUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.MultipartConfig;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.net.URLEncoder;
import java.util.List;
import java.util.Map;

// 讨论区：/discussion?action=list|view|addForm|save|reply|close|reopen|delete|deleteReply
@MultipartConfig(maxFileSize = 20L * 1024 * 1024,
        maxRequestSize = 25L * 1024 * 1024,
        fileSizeThreshold = 1024 * 1024)
public class DiscussionServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        String action = Web.p(req, "action");
        if (action.isEmpty()) {
            action = "list";
        }
        String uid = Web.uid(req);
        boolean all = Web.isAdmin(req);

        if ("list".equals(action)) {
            String projectId = Web.p(req, "projectId");
            String taskId = Web.p(req, "taskId");
            String keyword = Web.p(req, "keyword");
            String status = Web.p(req, "status");

            req.setAttribute("rows", DiscussionDao.list(projectId, taskId, keyword, status, uid, all));
            req.setAttribute("projects", ProjectDao.forSelect(uid, all));
            req.setAttribute("tasks", DiscussionDao.tasks(projectId));
            req.setAttribute("fProjectId", projectId);
            req.setAttribute("fTaskId", taskId);
            req.setAttribute("fKeyword", keyword);
            req.setAttribute("fStatus", status);
            req.getRequestDispatcher("/discussion/list.jsp").forward(req, resp);
            return;
        }

        if ("view".equals(action)) {
            String id = Web.p(req, "id");
            Map<String, String> row = DiscussionDao.get(id);
            if (row == null || !canView(req, row)) {
                redirect(req, resp, "/discussion?action=list", "讨论不存在或没有权限");
                return;
            }
            req.setAttribute("row", row);
            req.setAttribute("replies", DiscussionDao.replies(id));
            req.setAttribute("canManage", Boolean.valueOf(canManage(req, row)));
            req.setAttribute("canReply",
                    Boolean.valueOf(!"CLOSED".equals(row.get("status")) && !Web.isViewer(req)));
            req.getRequestDispatcher("/discussion/view.jsp").forward(req, resp);
            return;
        }

        if ("addForm".equals(action)) {
            String projectId = Web.p(req, "projectId");
            if (!Db.isId(projectId)) {
                List<Map<String, String>> ps = ProjectDao.forSelect(uid, all);
                if (!ps.isEmpty()) {
                    projectId = ps.get(0).get("id");
                }
            }
            if (!canPost(req, projectId, "")) {
                redirect(req, resp, "/discussion?action=list", "没有可发起讨论的项目");
                return;
            }
            req.setAttribute("projects", ProjectDao.forSelect(uid, all));
            req.setAttribute("tasks", DiscussionDao.tasks(projectId));
            req.setAttribute("fProjectId", projectId);
            req.setAttribute("fTaskId", Web.p(req, "taskId"));
            req.getRequestDispatcher("/discussion/form.jsp").forward(req, resp);
            return;
        }

        redirect(req, resp, "/discussion?action=list", "");
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        req.setCharacterEncoding("UTF-8");
        String action = Web.p(req, "action");
        String uid = Web.uid(req);

        if ("save".equals(action)) {
            String projectId = Web.p(req, "projectId");
            String taskId = Web.p(req, "taskId");
            String title = Web.p(req, "title");
            String content = Web.p(req, "content");

            if (!canPost(req, projectId, taskId)) {
                redirect(req, resp, "/discussion?action=list", "没有权限在该项目发起讨论");
                return;
            }
            if (title.isEmpty()) {
                redirect(req, resp, "/discussion?action=addForm&projectId=" + projectId,
                        "请填写讨论主题");
                return;
            }

            String[] attach;
            try {
                attach = UploadUtil.save(req.getPart("file"), "discussion");
            } catch (Exception e) {
                redirect(req, resp, "/discussion?action=addForm&projectId=" + projectId,
                        "附件上传失败：" + e.getMessage());
                return;
            }

            long id = DiscussionDao.add(projectId, taskId, title, content,
                    uid, Web.uname(req), attach);
            if (id <= 0) {
                redirect(req, resp, "/discussion?action=addForm&projectId=" + projectId,
                        "发布失败，请重试");
                return;
            }

            LogDao.write(uid, Web.uname(req), "ADD", "discussion:" + id,
                    "发起讨论：" + title, Web.ip(req));
            redirect(req, resp, "/discussion?action=view&id=" + id, "讨论已发布");
            return;
        }

        if ("reply".equals(action)) {
            String id = Web.p(req, "id");
            Map<String, String> row = DiscussionDao.get(id);

            if (row == null || !canView(req, row)) {
                redirect(req, resp, "/discussion?action=list", "讨论不存在或没有权限");
                return;
            }
            if ("CLOSED".equals(row.get("status"))) {
                redirect(req, resp, "/discussion?action=view&id=" + id, "讨论已关闭，不能回复");
                return;
            }
            if (Web.isViewer(req)) {
                redirect(req, resp, "/discussion?action=view&id=" + id, "查看者不能回复");
                return;
            }

            String content = Web.p(req, "content");
            String[] attach;
            try {
                attach = UploadUtil.save(req.getPart("file"), "discussion");
            } catch (Exception e) {
                redirect(req, resp, "/discussion?action=view&id=" + id,
                        "附件上传失败：" + e.getMessage());
                return;
            }
            if (content.isEmpty() && attach == null) {
                redirect(req, resp, "/discussion?action=view&id=" + id,
                        "请输入回复内容或选择附件");
                return;
            }

            String parentId = Web.p(req, "parentId");
            if (!Db.isId(parentId)) {
                parentId = "0";
            }
            if (!"0".equals(parentId)) {
                Map<String, String> parent = DiscussionDao.getReply(parentId);
                if (parent == null || !id.equals(parent.get("discussion_id"))) {
                    parentId = "0";
                }
            }

            long replyId = DiscussionDao.addReply(id, uid, Web.uname(req),
                    content, parentId, attach);
            if (replyId <= 0) {
                redirect(req, resp, "/discussion?action=view&id=" + id, "回复失败，请重试");
                return;
            }

            LogDao.write(uid, Web.uname(req), "REPLY", "discussion:" + id,
                    "回复讨论：" + cut(content, 50), Web.ip(req));
            redirect(req, resp, "/discussion?action=view&id=" + id, "回复成功");
            return;
        }

        if ("close".equals(action) || "reopen".equals(action)) {
            String id = Web.p(req, "id");
            Map<String, String> row = DiscussionDao.get(id);
            if (row == null || !canManage(req, row)) {
                redirect(req, resp, "/discussion?action=list", "没有权限");
                return;
            }
            String status = "close".equals(action) ? "CLOSED" : "OPEN";
            DiscussionDao.updateStatus(id, status);
            LogDao.write(uid, Web.uname(req), "UPDATE", "discussion:" + id,
                    "close".equals(action) ? "关闭讨论" : "重新打开讨论", Web.ip(req));
            redirect(req, resp, "/discussion?action=view&id=" + id,
                    "close".equals(action) ? "讨论已关闭" : "讨论已重新打开");
            return;
        }

        if ("delete".equals(action)) {
            String id = Web.p(req, "id");
            Map<String, String> row = DiscussionDao.get(id);
            if (row == null || !canManage(req, row)) {
                redirect(req, resp, "/discussion?action=list", "没有权限");
                return;
            }
            DiscussionDao.delete(id);
            LogDao.write(uid, Web.uname(req), "DELETE", "discussion:" + id,
                    "删除讨论：" + row.get("title"), Web.ip(req));
            redirect(req, resp, "/discussion?action=list", "讨论已删除");
            return;
        }

        if ("deleteReply".equals(action)) {
            String id = Web.p(req, "id");
            Map<String, String> reply = DiscussionDao.getReply(id);
            if (reply == null) {
                redirect(req, resp, "/discussion?action=list", "回复不存在");
                return;
            }
            Map<String, String> row = DiscussionDao.get(reply.get("discussion_id"));
            if (row == null || (!canManage(req, row) && !uid.equals(reply.get("user_id")))) {
                redirect(req, resp, "/discussion?action=list", "没有权限");
                return;
            }
            DiscussionDao.deleteReply(id);
            LogDao.write(uid, Web.uname(req), "DELETE", "discussion_reply:" + id,
                    "删除讨论回复", Web.ip(req));
            redirect(req, resp, "/discussion?action=view&id=" + row.get("id"), "回复已删除");
            return;
        }

        redirect(req, resp, "/discussion?action=list", "");
    }

    private boolean canView(HttpServletRequest req, Map<String, String> d) {
        if (d == null) {
            return false;
        }
        if (Web.isAdmin(req)) {
            return true;
        }
        String uid = Web.uid(req);
        if (!ProjectDao.canView(d.get("project_id"), uid, false)) {
            return false;
        }
        if ("0".equals(d.get("task_id"))) {
            return true;
        }
        Map<String, String> t = TaskDao.get(d.get("task_id"), uid);
        if (t == null) {
            return false;
        }
        return uid.equals(t.get("assignee_id"))
                || TaskDao.isMember(d.get("task_id"), uid)
                || (Web.isPm(req) && ProjectDao.canManage(d.get("project_id"),
                uid, Web.role(req), false));
    }

    private boolean canPost(HttpServletRequest req, String projectId, String taskId) {
        if (Web.isViewer(req) || !Db.isId(projectId)) {
            return false;
        }
        String uid = Web.uid(req);
        if (!ProjectDao.canView(projectId, uid, Web.isAdmin(req))) {
            return false;
        }
        if (Db.isId(taskId) && !"0".equals(taskId)) {
            Map<String, String> t = TaskDao.get(taskId, uid);
            return t != null && projectId.equals(t.get("project_id"));
        }
        return true;
    }

    private boolean canManage(HttpServletRequest req, Map<String, String> d) {
        if (d == null) {
            return false;
        }
        if (Web.isAdmin(req)) {
            return true;
        }
        String uid = Web.uid(req);
        if (uid.equals(d.get("creator_id"))) {
            return true;
        }
        return Web.isPm(req) && ProjectDao.canManage(d.get("project_id"),
                uid, Web.role(req), false);
    }

    private void redirect(HttpServletRequest req, HttpServletResponse resp,
                          String path, String msg) throws IOException {
        String url = req.getContextPath() + path;
        if (msg != null && !msg.isEmpty()) {
            url += (url.contains("?") ? "&" : "?") + "msg="
                    + URLEncoder.encode(msg, "UTF-8");
        }
        resp.sendRedirect(url);
    }

    private String cut(String s, int max) {
        if (s == null) {
            return "";
        }
        s = s.trim();
        return s.length() > max ? s.substring(0, max) : s;
    }
}