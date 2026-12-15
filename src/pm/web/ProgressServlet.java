package pm.web;

import pm.dao.Db;
import pm.dao.ProjectDao;
import pm.dao.ProgressDao;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.List;
import java.util.Map;

// 进度：/progress?action=overview&projectId=1
public class ProgressServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        req.setCharacterEncoding("UTF-8");

        String uid = Web.uid(req);
        boolean all = Web.isAdmin(req);
        List<Map<String, String>> projects = ProjectDao.forSelect(uid, all);
        String projectId = Web.p(req, "projectId");

        if (!Db.isId(projectId) && !projects.isEmpty()) {
            projectId = projects.get(0).get("id");
        }

        req.setAttribute("projects", projects);
        if (!Db.isId(projectId) || !ProjectDao.canView(projectId, uid, all)) {
            req.setAttribute("empty", "请选择有权限的项目");
            req.getRequestDispatcher("/progress/overview.jsp").forward(req, resp);
            return;
        }

        Map<String, String> project = ProjectDao.get(projectId);
        if (project == null) {
            req.setAttribute("empty", "项目不存在");
            req.getRequestDispatcher("/progress/overview.jsp").forward(req, resp);
            return;
        }

        req.setAttribute("projectId", projectId);
        req.setAttribute("project", project);
        req.setAttribute("summary", ProgressDao.overview(projectId, Db.today()));
        req.getRequestDispatcher("/progress/overview.jsp").forward(req, resp);
    }
}