package pm.web;

import pm.dao.*;
import pm.util.UploadUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URLEncoder;
import java.util.Map;

// 评论/讨论区附件下载：/attachment?action=taskComment|discussionReply|discussionTopic&id=...
public class AttachmentServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        String action = Web.p(req, "action");
        String id = Web.p(req, "id");
        Map<String, String> row = null;
        if ("taskLink".equals(action)) {
            Map<String, String> link = TaskLinkDao.get(id);
            if (link == null || !"ATTACHMENT".equals(link.get("link_type"))) {
                resp.sendError(404);
                return;
            }
            Map<String, String> task = TaskDao.get(link.get("task_id"), Web.uid(req));
            if (task == null) {
                resp.sendError(403);
                return;
            }
            String baseDir = pm.util.Conf.get("pm.upload.dir", "PM_UPLOAD_DIR",
                    System.getProperty("java.io.tmpdir") + java.io.File.separator + "pm-upload");
            java.io.File file = new java.io.File(baseDir, link.get("url"));
            if (!file.isFile()) {
                resp.sendError(404);
                return;
            }
            resp.setContentType("application/octet-stream");
            resp.setHeader("Content-Disposition",
                    "attachment; filename*=UTF-8''" + java.net.URLEncoder.encode(
                            link.get("title"), "UTF-8").replace("+", "%20"));
            resp.setContentLengthLong(file.length());
            java.io.InputStream in = new java.io.FileInputStream(file);
            java.io.OutputStream out = resp.getOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
            }
            in.close();
            return;
        }
        if ("taskComment".equals(action)) {
            row = TaskCommentDao.get(id);
            if (row != null && !canViewTask(req, row.get("task_id"))) {
                resp.sendError(403, "没有权限");
                return;
            }
        } else if ("discussionReply".equals(action)) {
            row = DiscussionDao.reply(id);
            if (row != null) {
                Map<String, String> d = DiscussionDao.get(row.get("discussion_id"));
                if (d == null || !canViewDiscussion(req, d)) {
                    resp.sendError(403, "没有权限");
                    return;
                }
            }
        } else if ("discussionTopic".equals(action)) {
            row = DiscussionDao.get(id);
            if (row != null && !canViewDiscussion(req, row)) {
                resp.sendError(403, "没有权限");
                return;
            }
        }

        if (row == null || row.get("attach_path").isEmpty()) {
            resp.sendError(404, "附件不存在");
            return;
        }

        File file = UploadUtil.resolve(row.get("attach_path"));
        if (file == null || !file.exists()) {
            resp.sendError(404, "文件不见了");
            return;
        }

        String name = URLEncoder.encode(row.get("attach_name"), "UTF-8").replace("+", "%20");
        resp.setContentType("application/octet-stream");
        resp.setHeader("Content-Disposition", "attachment; filename*=UTF-8''" + name);

        try (InputStream in = new FileInputStream(file);
             OutputStream out = resp.getOutputStream()) {
            byte[] buf = new byte[8192];
            int len;
            while ((len = in.read(buf)) != -1) {
                out.write(buf, 0, len);
            }
        }
    }

    private boolean canViewTask(HttpServletRequest req, String taskId) {
        Map<String, String> t = TaskDao.get(taskId, Web.uid(req));
        if (t == null) {
            return false;
        }
        if (Web.isAdmin(req)) {
            return true;
        }
        if (Web.isPm(req) && ProjectDao.canManage(t.get("project_id"),
                Web.uid(req), Web.role(req), false)) {
            return true;
        }
        String uid = Web.uid(req);
        return uid.equals(t.get("assignee_id"))
                || TaskDao.isMember(taskId, uid)
                || ProjectDao.canView(t.get("project_id"), uid, false);
    }

    private boolean canViewDiscussion(HttpServletRequest req, Map<String, String> d) {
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
        return t != null && (uid.equals(t.get("assignee_id"))
                || TaskDao.isMember(d.get("task_id"), uid)
                || (Web.isPm(req) && ProjectDao.canManage(d.get("project_id"),
                uid, Web.role(req), false)));
    }
}