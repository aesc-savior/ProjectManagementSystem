package pm.web;

import pm.dao.LogDao;
import pm.dao.ProjectDao;
import pm.dao.TagDao;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.net.URLEncoder;

// PM-007 项目标签：/tag?action=list|add|remove|delete
public class TagServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        req.setCharacterEncoding("UTF-8");
        String action = Web.p(req, "action");
        if ("list".equals(action) || action.isEmpty()) {
            req.setAttribute("rows", TagDao.listAll());
            req.getRequestDispatcher("/project/tags.jsp").forward(req, resp);
            return;
        }
        resp.sendRedirect(req.getContextPath() + "/tag?action=list");
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        req.setCharacterEncoding("UTF-8");
        String action = Web.p(req, "action");
        String uid = Web.uid(req);
        String uname = Web.uname(req);

        if ("delete".equals(action)) {
            if (!Web.isPm(req)) {
                redirect(req, resp, "/tag?action=list", "只有项目经理可以删除标签");
                return;
            }
            String id = Web.p(req, "id");
            TagDao.deleteTag(id);
            LogDao.write(uid, uname, "DELETE", "tag:" + id, "删除项目标签", Web.ip(req));
            redirect(req, resp, "/tag?action=list", "标签已删除，项目数据不受影响");
            return;
        }

        String projectId = Web.p(req, "projectId");
        if (!ProjectDao.canManage(projectId, uid, Web.role(req), Web.isAdmin(req))) {
            redirect(req, resp, "/project?action=view&id=" + projectId, "没有管理标签的权限");
            return;
        }

        if ("add".equals(action)) {
            String name = Web.p(req, "name");
            String error = TagDao.add(projectId, name);
            if (error != null) {
                redirect(req, resp, "/project?action=view&id=" + projectId, error);
                return;
            }
            LogDao.write(uid, uname, "ADD", "project:" + projectId, "添加标签：" + name, Web.ip(req));
            redirect(req, resp, "/project?action=view&id=" + projectId, "标签已添加");
            return;
        }

        if ("remove".equals(action)) {
            TagDao.remove(projectId, Web.p(req, "tagId"));
            LogDao.write(uid, uname, "DELETE", "project:" + projectId, "移除项目标签", Web.ip(req));
            redirect(req, resp, "/project?action=view&id=" + projectId, "标签已移除");
            return;
        }

        resp.sendRedirect(req.getContextPath() + "/project?action=view&id=" + projectId);
    }

    private void redirect(HttpServletRequest req, HttpServletResponse resp,
                          String path, String msg) throws IOException {
        String sep = path.contains("?") ? "&" : "?";
        resp.sendRedirect(req.getContextPath() + path + sep + "msg=" + URLEncoder.encode(msg, "UTF-8"));
    }
}
