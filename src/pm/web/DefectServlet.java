package pm.web;

import pm.dao.*;
import pm.util.UploadUtil;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.MultipartConfig;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.Part;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@MultipartConfig(fileSizeThreshold = 1048576,
        maxFileSize = 20971520, maxRequestSize = 104857600)
public class DefectServlet extends HttpServlet {

    private static final int PAGE_SIZE = 12;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        req.setCharacterEncoding("UTF-8");
        String action = Web.p(req, "action");
        if (action.isEmpty()) {
            action = "list";
        }
        try {
            if ("addForm".equals(action)) {
                addForm(req, resp);
            } else if ("editForm".equals(action)) {
                editForm(req, resp);
            } else if ("view".equals(action)) {
                view(req, resp);
            } else if ("file".equals(action)) {
                file(req, resp);
            } else {
                list(req, resp);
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
        try {
            if ("save".equals(action)) {
                save(req, resp);
            } else if ("delete".equals(action)) {
                delete(req, resp);
            } else if ("deleteFile".equals(action)) {
                deleteFile(req, resp);
            } else {
                redirect(req, resp, "/defect?action=list", "不支持的操作");
            }
        } catch (Exception e) {
            throw new ServletException(e);
        }
    }

    private void list(HttpServletRequest req, HttpServletResponse resp) throws Exception {
        String projectId = Web.p(req, "projectId");
        String status = Web.p(req, "status");
        String severity = Web.p(req, "severity");
        String keyword = Web.p(req, "keyword");
        String uid = Web.uid(req);
        boolean all = Web.isAdmin(req);

        long total = DefectDao.count(projectId, status, severity, keyword, uid, all);
        int pages = (int) Math.max(1, (total + PAGE_SIZE - 1) / PAGE_SIZE);
        int page = Math.max(1, Web.i(req, "page", 1));
        if (page > pages) {
            page = pages;
        }
        List<Map<String, String>> rows =
                DefectDao.list(projectId, status, severity, keyword, uid, all, page, PAGE_SIZE);

        req.setAttribute("rows", rows);
        req.setAttribute("total", total);
        req.setAttribute("page", page);
        req.setAttribute("pages", pages);
        req.setAttribute("projects", ProjectDao.forSelect(uid, all));
        req.setAttribute("fProjectId", projectId);
        req.setAttribute("fStatus", status);
        req.setAttribute("fSeverity", severity);
        req.setAttribute("fKeyword", keyword);
        req.getRequestDispatcher("/defect/list.jsp").forward(req, resp);
    }

    private void addForm(HttpServletRequest req, HttpServletResponse resp) throws Exception {
        if (Web.isViewer(req)) {
            redirect(req, resp, "/defect?action=list", "查看者角色不能新建缺陷");
            return;
        }
        String uid = Web.uid(req);
        req.setAttribute("projects", ProjectDao.forSelect(uid, Web.isAdmin(req)));
        req.setAttribute("users", UserDao.activeUsers());
        req.getRequestDispatcher("/defect/form.jsp").forward(req, resp);
    }

    private void editForm(HttpServletRequest req, HttpServletResponse resp) throws Exception {
        Map<String, String> d = DefectDao.get(Web.p(req, "id"));
        if (d == null || !canEdit(req, d)) {
            redirect(req, resp, "/defect?action=list", "缺陷单不存在或没有权限");
            return;
        }
        String uid = Web.uid(req);
        req.setAttribute("row", d);
        req.setAttribute("files", DefectDao.files(d.get("id")));
        req.setAttribute("projects", ProjectDao.forSelect(uid, Web.isAdmin(req)));
        req.setAttribute("users", UserDao.activeUsers());
        req.getRequestDispatcher("/defect/form.jsp").forward(req, resp);
    }

    private void view(HttpServletRequest req, HttpServletResponse resp) throws Exception {
        Map<String, String> d = DefectDao.get(Web.p(req, "id"));
        if (d == null || !canView(req, d)) {
            redirect(req, resp, "/defect?action=list", "缺陷单不存在或没有权限");
            return;
        }
        req.setAttribute("row", d);
        req.setAttribute("files", DefectDao.files(d.get("id")));
        req.setAttribute("canEdit", Boolean.valueOf(canEdit(req, d)));
        req.setAttribute("canDelete", Boolean.valueOf(canDelete(req, d)));
        req.getRequestDispatcher("/defect/view.jsp").forward(req, resp);
    }

    private void file(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Map<String, String> f = DefectDao.file(Web.p(req, "id"));
        if (f == null) {
            resp.sendError(404);
            return;
        }
        Map<String, String> d = DefectDao.get(f.get("defect_id"));
        if (d == null || !canView(req, d)) {
            resp.sendError(403);
            return;
        }
        File file = UploadUtil.resolve(f.get("file_path"));
        if (file == null || !file.isFile()) {
            resp.sendError(404);
            return;
        }
        String name = f.get("file_name") == null ? "screenshot" : f.get("file_name");
        resp.setContentType(mimeOf(name));
        resp.setHeader("Content-Disposition",
                "inline; filename*=UTF-8''"
                        + URLEncoder.encode(name, "UTF-8").replace("+", "%20"));
        resp.setContentLengthLong(file.length());
        try (InputStream in = new FileInputStream(file);
             OutputStream out = resp.getOutputStream()) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
            }
        }
    }

    private void save(HttpServletRequest req, HttpServletResponse resp) throws Exception {
        req.getParts();
        String id = Web.p(req, "id");
        Map<String, String> old = Db.isId(id) ? DefectDao.get(id) : null;
        if (Db.isId(id) && (old == null || !canEdit(req, old))) {
            redirect(req, resp, "/defect?action=list", "没有权限编辑缺陷单");
            return;
        }

        String projectId = Web.p(req, "projectId");
        String title = Web.p(req, "title");
        String description = Web.p(req, "description");
        String repro = Web.p(req, "reproSteps");
        String expected = Web.p(req, "expectedResult");
        String actual = Web.p(req, "actualResult");
        String environment = Web.p(req, "environment");
        String severity = Web.p(req, "severity");
        String status = Web.p(req, "status");
        String fixNote = Web.p(req, "fixNote");

        if (!Db.isId(projectId) || "0".equals(projectId)
                || title.isEmpty() || repro.isEmpty()) {
            redirect(req, resp, formBack(id), "项目、标题、复现步骤必填");
            return;
        }

        String uid = Web.uid(req);
        if (!ProjectDao.canView(projectId, uid, Web.isAdmin(req))) {
            redirect(req, resp, formBack(id), "没有权限操作该项目");
            return;
        }

        String assigneeId = Web.p(req, "assigneeId");
        String assignee = "";
        if (Db.isId(assigneeId)) {
            Map<String, String> u = UserDao.get(assigneeId);
            if (u != null) {
                assignee = u.get("user_name");
            } else {
                assigneeId = "";
            }
        } else {
            assigneeId = "";
        }

        List<Part> shots = new ArrayList<Part>();
        for (Part part : req.getParts()) {
            if (!"screenshots".equals(part.getName()) || part.getSize() == 0) {
                continue;
            }
            String submitted = part.getSubmittedFileName();
            if (submitted == null || submitted.trim().isEmpty()) {
                continue;
            }
            if (!isImageName(submitted)) {
                redirect(req, resp, formBack(id), "截图只支持 png/jpg/jpeg/gif/webp 图片");
                return;
            }
            shots.add(part);
        }

        Map<String, String> p = new HashMap<String, String>();
        p.put("projectId", projectId);
        p.put("title", title);
        p.put("description", description);
        p.put("reproSteps", repro);
        p.put("expectedResult", expected);
        p.put("actualResult", actual);
        p.put("environment", environment);
        p.put("severity", severity);
        p.put("status", status);
        p.put("assigneeId", assigneeId);
        p.put("assignee", assignee);
        p.put("fixNote", fixNote);
        p.put("creatorId", old == null ? uid : old.get("creator_id"));
        p.put("creator", old == null ? Web.uname(req) : old.get("creator"));

        long did = DefectDao.save(id, p);
        if (did <= 0) {
            redirect(req, resp, formBack(id), "保存失败，请刷新后重试");
            return;
        }

        for (Part part : shots) {
            String[] info = UploadUtil.save(part, "defect");
            if (info != null) {
                DefectDao.addFile(String.valueOf(did), info[0], info[1],
                        Long.parseLong(info[2]), uid, Web.uname(req));
            }
        }

        LogDao.write(uid, Web.uname(req), Db.isId(id) ? "UPDATE" : "ADD",
                "defect:" + did, "保存缺陷单：" + title, Web.ip(req));
        redirect(req, resp, "/defect?action=view&id=" + did, "保存成功");
    }

    private void delete(HttpServletRequest req, HttpServletResponse resp) throws Exception {
        Map<String, String> d = DefectDao.get(Web.p(req, "id"));
        if (d == null || !canDelete(req, d)) {
            redirect(req, resp, "/defect?action=list", "没有权限删除缺陷单");
            return;
        }
        DefectDao.delete(d.get("id"));
        LogDao.write(Web.uid(req), Web.uname(req), "DELETE", "defect:" + d.get("id"),
                "删除缺陷单：" + d.get("title"), Web.ip(req));
        redirect(req, resp, "/defect?action=list", "缺陷单已删除");
    }

    private void deleteFile(HttpServletRequest req, HttpServletResponse resp) throws Exception {
        String fileId = Web.p(req, "fileId");
        String defectId = Web.p(req, "defectId");
        Map<String, String> f = DefectDao.file(fileId);
        if (f == null || !defectId.equals(f.get("defect_id"))) {
            redirect(req, resp, "/defect?action=list", "截图不存在");
            return;
        }
        Map<String, String> d = DefectDao.get(defectId);
        if (d == null || !canEdit(req, d)) {
            redirect(req, resp, "/defect?action=list", "没有权限删除截图");
            return;
        }
        DefectDao.deleteFile(fileId);
        redirect(req, resp, "/defect?action=editForm&id=" + defectId, "截图已删除");
    }

    private boolean canEdit(HttpServletRequest req, Map<String, String> d) {
        if (Web.isViewer(req)) {
            return false;
        }
        String uid = Web.uid(req);
        if (Web.isAdmin(req)) {
            return true;
        }
        if (ProjectDao.canManage(d.get("project_id"), uid, Web.role(req), false)) {
            return true;
        }
        return uid.equals(d.get("creator_id")) || uid.equals(d.get("assignee_id"));
    }

    private boolean canView(HttpServletRequest req, Map<String, String> d) {
        String uid = Web.uid(req);
        if (Web.isAdmin(req)) {
            return true;
        }
        if (uid.equals(d.get("creator_id")) || uid.equals(d.get("assignee_id"))) {
            return true;
        }
        return ProjectDao.canView(d.get("project_id"), uid, false);
    }

    private boolean canDelete(HttpServletRequest req, Map<String, String> d) {
        if (Web.isViewer(req)) {
            return false;
        }
        String uid = Web.uid(req);
        if (Web.isAdmin(req)) {
            return true;
        }
        if (ProjectDao.canManage(d.get("project_id"), uid, Web.role(req), false)) {
            return true;
        }
        return uid.equals(d.get("creator_id"));
    }

    private void redirect(HttpServletRequest req, HttpServletResponse resp,
                          String path, String msg) throws IOException {
        String url = req.getContextPath() + path;
        if (msg != null && !msg.isEmpty()) {
            url += (path.contains("?") ? "&" : "?") + "msg=" + URLEncoder.encode(msg, "UTF-8");
        }
        resp.sendRedirect(url);
    }

    private String formBack(String id) {
        return Db.isId(id)
                ? "/defect?action=editForm&id=" + id
                : "/defect?action=addForm";
    }

    private boolean isImageName(String name) {
        String n = name.toLowerCase();
        return n.endsWith(".png") || n.endsWith(".jpg") || n.endsWith(".jpeg")
                || n.endsWith(".gif") || n.endsWith(".webp");
    }

    private String mimeOf(String name) {
        String n = name.toLowerCase();
        if (n.endsWith(".png")) return "image/png";
        if (n.endsWith(".jpg") || n.endsWith(".jpeg")) return "image/jpeg";
        if (n.endsWith(".gif")) return "image/gif";
        if (n.endsWith(".webp")) return "image/webp";
        return "application/octet-stream";
    }
}