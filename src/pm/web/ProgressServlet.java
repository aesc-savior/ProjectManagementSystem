package pm.web;

import pm.dao.Db;
import pm.dao.LogDao;
import pm.dao.MilestoneDao;
import pm.dao.ProjectDao;
import pm.dao.ProgressDao;
import pm.dao.UserDao;
import pm.dao.WorklogDao;
import pm.dao.TaskDependencyDao;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.net.URLEncoder;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// 进度模块：总览 + 里程碑 + 工时统计
public class ProgressServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        handle(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        handle(req, resp);
    }

    private void handle(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        req.setCharacterEncoding("UTF-8");
        String action = Web.p(req, "action");
        if (action.isEmpty()) {
            action = "overview";
        }

        if ("overview".equals(action)) {
            overview(req, resp);
        }  else if ("gantt".equals(action)) {
            gantt(req, resp);
        } else if ("milestones".equals(action)) {
            milestones(req, resp);
        } else if ("milestoneForm".equals(action)) {
            milestoneForm(req, resp);
        } else if ("saveMilestone".equals(action)) {
            saveMilestone(req, resp);
        } else if ("reachMilestone".equals(action)) {
            reachMilestone(req, resp);
        } else if ("deleteMilestone".equals(action)) {
            deleteMilestone(req, resp);
        } else if ("worklogs".equals(action)) {
            worklogs(req, resp);
        } else if ("worklogForm".equals(action)) {
            worklogForm(req, resp);
        } else if ("saveWorklog".equals(action)) {
            saveWorklog(req, resp);
        } else if ("deleteWorklog".equals(action)) {
            deleteWorklog(req, resp);
        } else {
            overview(req, resp);
        }
    }

    private void gantt(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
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
            req.getRequestDispatcher("/progress/gantt.jsp").forward(req, resp);
            return;
        }

        Map<String, String> project = ProjectDao.get(projectId);
        if (project == null) {
            req.setAttribute("empty", "项目不存在");
            req.getRequestDispatcher("/progress/gantt.jsp").forward(req, resp);
            return;
        }

        Map<String, Object> summary = ProgressDao.overview(projectId, Db.today());
        req.setAttribute("projectId", projectId);
        req.setAttribute("project", project);
        req.setAttribute("rows", summary.get("rows"));
        req.setAttribute("today", Db.today());
        req.setAttribute("edges", TaskDependencyDao.list(projectId));
        req.getRequestDispatcher("/progress/gantt.jsp").forward(req, resp);
    }

    private void overview(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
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

    private void milestones(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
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
            req.getRequestDispatcher("/progress/milestones.jsp").forward(req, resp);
            return;
        }

        Map<String, String> project = ProjectDao.get(projectId);
        if (project == null) {
            req.setAttribute("empty", "项目不存在");
            req.getRequestDispatcher("/progress/milestones.jsp").forward(req, resp);
            return;
        }

        String status = Web.p(req, "status");
        String keyword = Web.p(req, "keyword");
        req.setAttribute("projectId", projectId);
        req.setAttribute("project", project);
        req.setAttribute("rows", MilestoneDao.list(projectId, status, keyword, uid, all));
        req.setAttribute("total", Long.valueOf(
                MilestoneDao.count(projectId, status, keyword, uid, all)));
        req.setAttribute("fStatus", status);
        req.setAttribute("fKeyword", keyword);
        req.setAttribute("canManage", Boolean.valueOf(canManage(req, projectId)));
        req.getRequestDispatcher("/progress/milestones.jsp").forward(req, resp);
    }

    private void milestoneForm(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        String uid = Web.uid(req);
        boolean all = Web.isAdmin(req);
        String id = Web.p(req, "id");
        String projectId = Web.p(req, "projectId");
        Map<String, String> row;

        if (Db.isId(id)) {
            row = MilestoneDao.get(id);
            if (row == null) {
                redirect(req, resp, "/progress?action=milestones&projectId=" + projectId,
                        "里程碑不存在");
                return;
            }
            projectId = row.get("project_id");
            if (!canManage(req, projectId)) {
                redirect(req, resp, "/progress?action=milestones&projectId=" + projectId,
                        "没有权限修改该里程碑");
                return;
            }
        } else {
            if (!canManage(req, projectId)) {
                redirect(req, resp, "/progress?action=milestones&projectId=" + projectId,
                        "只有项目经理可以创建里程碑");
                return;
            }
            row = new HashMap<String, String>();
            row.put("status", "PENDING");
            row.put("warn_days", "3");
            row.put("project_id", projectId);
            row.put("owner_id", uid);
        }

        req.setAttribute("row", row);
        req.setAttribute("projectId", projectId);
        req.setAttribute("projects", ProjectDao.forSelect(uid, all));
        req.setAttribute("users", UserDao.activeUsers());
        req.getRequestDispatcher("/progress/milestone_form.jsp").forward(req, resp);
    }

    private void saveMilestone(HttpServletRequest req, HttpServletResponse resp)
            throws IOException {
        String id = Web.p(req, "id");
        String projectId = Web.p(req, "projectId");

        if (Db.isId(id)) {
            Map<String, String> old = MilestoneDao.get(id);
            if (old == null || !canManage(req, old.get("project_id"))) {
                redirect(req, resp, "/progress?action=milestones&projectId=" + projectId,
                        "没有权限修改该里程碑");
                return;
            }
        }
        if (!canManage(req, projectId)) {
            redirect(req, resp, "/progress?action=milestones&projectId=" + projectId,
                    "没有权限保存该里程碑");
            return;
        }

        String name = Web.p(req, "name");
        if (name.isEmpty()) {
            redirect(req, resp, "/progress?action=milestoneForm&projectId=" + projectId
                    + (Db.isId(id) ? "&id=" + id : ""), "里程碑名称不能为空");
            return;
        }

        String due = Web.p(req, "dueDate");
        if (!due.isEmpty() && !due.matches("\\d{4}-\\d{2}-\\d{2}")) {
            redirect(req, resp, "/progress?action=milestoneForm&projectId=" + projectId
                    + (Db.isId(id) ? "&id=" + id : ""), "计划完成日期格式不正确");
            return;
        }

        String status = Web.p(req, "status");
        if (!"REACHED".equals(status) && !"MISSED".equals(status)) {
            status = "PENDING";
        }

        Map<String, String> p = new HashMap<String, String>();
        p.put("projectId", projectId);
        p.put("name", name);
        p.put("description", Web.p(req, "description"));
        p.put("acceptance", Web.p(req, "acceptance"));
        p.put("dueDate", due);
        p.put("actualDate", Web.p(req, "actualDate"));
        p.put("ownerId", Web.p(req, "ownerId"));
        p.put("warnDays", String.valueOf(Web.i(req, "warnDays", 3)));
        p.put("status", status);
        p.put("creator", Web.uname(req));

        MilestoneDao.save(id, p);
        LogDao.write(Web.uid(req), Web.uname(req),
                Db.isId(id) ? "UPDATE" : "ADD", "milestone",
                "保存里程碑：" + name, Web.ip(req));
        redirect(req, resp, "/progress?action=milestones&projectId=" + projectId,
                "里程碑已保存");
    }

    private void reachMilestone(HttpServletRequest req, HttpServletResponse resp)
            throws IOException {
        String id = Web.p(req, "id");
        Map<String, String> row = MilestoneDao.get(id);
        if (row == null || !canManage(req, row.get("project_id"))) {
            redirect(req, resp, "/progress?action=milestones", "没有权限操作该里程碑");
            return;
        }
        if ("REACHED".equals(row.get("status"))) {
            redirect(req, resp, "/progress?action=milestones&projectId=" + row.get("project_id"),
                    "该里程碑已达成");
            return;
        }

        MilestoneDao.setStatus(id, "REACHED");
        LogDao.write(Web.uid(req), Web.uname(req), "UPDATE", "milestone",
                "里程碑达成：" + row.get("name"), Web.ip(req));
        redirect(req, resp, "/progress?action=milestones&projectId=" + row.get("project_id"),
                "已标记为达成");
    }

    private void deleteMilestone(HttpServletRequest req, HttpServletResponse resp)
            throws IOException {
        String id = Web.p(req, "id");
        Map<String, String> row = MilestoneDao.get(id);
        if (row == null || !canManage(req, row.get("project_id"))) {
            redirect(req, resp, "/progress?action=milestones", "没有权限删除该里程碑");
            return;
        }

        MilestoneDao.delete(id);
        LogDao.write(Web.uid(req), Web.uname(req), "DELETE", "milestone",
                "删除里程碑：" + row.get("name"), Web.ip(req));
        redirect(req, resp, "/progress?action=milestones&projectId=" + row.get("project_id"),
                "里程碑已删除");
    }

    private void worklogs(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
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
            req.getRequestDispatcher("/progress/worklogs.jsp").forward(req, resp);
            return;
        }

        Map<String, String> project = ProjectDao.get(projectId);
        if (project == null) {
            req.setAttribute("empty", "项目不存在");
            req.getRequestDispatcher("/progress/worklogs.jsp").forward(req, resp);
            return;
        }

        String taskId = Web.p(req, "taskId");
        String userId = Web.p(req, "userId");
        String from = Web.p(req, "from");
        String to = Web.p(req, "to");

        req.setAttribute("projectId", projectId);
        req.setAttribute("project", project);
        req.setAttribute("tasks", WorklogDao.tasks(projectId));
        req.setAttribute("users", UserDao.activeUsers());
        req.setAttribute("rows", WorklogDao.list(projectId, taskId, userId, from, to, uid, all));
        req.setAttribute("total", Long.valueOf(
                WorklogDao.count(projectId, taskId, userId, from, to, uid, all)));
        req.setAttribute("summary", WorklogDao.summary(projectId, taskId, userId, from, to, uid, all));
        req.setAttribute("fTaskId", taskId);
        req.setAttribute("fUserId", userId);
        req.setAttribute("fFrom", from);
        req.setAttribute("fTo", to);
        req.setAttribute("canManage", Boolean.valueOf(canManage(req, projectId)));
        req.getRequestDispatcher("/progress/worklogs.jsp").forward(req, resp);
    }

    private void worklogForm(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        String uid = Web.uid(req);
        boolean all = Web.isAdmin(req);
        String id = Web.p(req, "id");
        String projectId = Web.p(req, "projectId");
        Map<String, String> row;

        if (Db.isId(id)) {
            row = WorklogDao.get(id);
            if (row == null) {
                redirect(req, resp, "/progress?action=worklogs&projectId=" + projectId,
                        "工时记录不存在");
                return;
            }
            projectId = row.get("project_id");
            if (!canEditWorklog(req, row)) {
                redirect(req, resp, "/progress?action=worklogs&projectId=" + projectId,
                        "没有权限修改该工时记录");
                return;
            }
        } else {
            if (Web.isViewer(req)) {
                redirect(req, resp, "/progress?action=worklogs&projectId=" + projectId,
                        "查看者不能填报工时");
                return;
            }
            if (!Db.isId(projectId) || !ProjectDao.canView(projectId, uid, all)) {
                redirect(req, resp, "/progress?action=worklogs", "没有权限填报工时");
                return;
            }
            row = new HashMap<String, String>();
            row.put("project_id", projectId);
            row.put("work_date", Db.today());
            row.put("hours", "1.0");
        }

        req.setAttribute("row", row);
        req.setAttribute("projectId", projectId);
        req.setAttribute("tasks", WorklogDao.tasks(projectId));
        req.getRequestDispatcher("/progress/worklog_form.jsp").forward(req, resp);
    }

    private void saveWorklog(HttpServletRequest req, HttpServletResponse resp)
            throws IOException {
        String id = Web.p(req, "id");
        String taskId = Web.p(req, "taskId");

        if (!Db.isId(taskId)) {
            redirect(req, resp, "/progress?action=worklogs", "请选择任务");
            return;
        }

        Map<String, String> task = Db.queryOne(
                "select id,project_id,status from pm_task where id=" + taskId + " and del_flag=0");
        if (task == null) {
            redirect(req, resp, "/progress?action=worklogs", "任务不存在");
            return;
        }

        String projectId = task.get("project_id");
        if (Web.isViewer(req) || !ProjectDao.canView(projectId, Web.uid(req), Web.isAdmin(req))) {
            redirect(req, resp, "/progress?action=worklogs&projectId=" + projectId,
                    "没有权限填报工时");
            return;
        }
        if ("CANCELED".equals(task.get("status"))) {
            redirect(req, resp, "/progress?action=worklogs&projectId=" + projectId,
                    "已取消任务不能填报工时");
            return;
        }

        if (Db.isId(id)) {
            Map<String, String> old = WorklogDao.get(id);
            if (old == null || !canEditWorklog(req, old)) {
                redirect(req, resp, "/progress?action=worklogs&projectId=" + projectId,
                        "没有权限修改该工时记录");
                return;
            }
        }

        String workDate = Web.p(req, "workDate");
        if (workDate.isEmpty()) {
            workDate = Db.today();
        }
        if (!workDate.matches("\\d{4}-\\d{2}-\\d{2}")) {
            redirect(req, resp, "/progress?action=worklogForm&taskId=" + taskId
                    + "&projectId=" + projectId, "工作日期格式不正确");
            return;
        }

        double hours;
        try {
            hours = Double.parseDouble(Web.p(req, "hours"));
        } catch (Exception e) {
            redirect(req, resp, "/progress?action=worklogForm&taskId=" + taskId
                    + "&projectId=" + projectId, "工时必须是数字");
            return;
        }
        if (hours < 0.1 || hours > 24) {
            redirect(req, resp, "/progress?action=worklogForm&taskId=" + taskId
                    + "&projectId=" + projectId, "单条工时必须在 0.1 到 24 小时之间");
            return;
        }

        Map<String, String> p = new HashMap<String, String>();
        p.put("projectId", projectId);
        p.put("taskId", taskId);
        p.put("workDate", workDate);
        p.put("hours", String.format(java.util.Locale.US, "%.1f", hours));
        p.put("content", Web.p(req, "content"));

        WorklogDao.save(id, p, Web.uid(req), Web.uname(req));
        LogDao.write(Web.uid(req), Web.uname(req),
                Db.isId(id) ? "UPDATE" : "ADD", "worklog",
                "保存工时：任务 " + taskId + "，" + p.get("hours") + " 小时", Web.ip(req));
        redirect(req, resp, "/progress?action=worklogs&projectId=" + projectId,
                "工时记录已保存");
    }

    private void deleteWorklog(HttpServletRequest req, HttpServletResponse resp)
            throws IOException {
        String id = Web.p(req, "id");
        Map<String, String> row = WorklogDao.get(id);
        if (row == null || !canEditWorklog(req, row)) {
            redirect(req, resp, "/progress?action=worklogs", "没有权限删除该工时记录");
            return;
        }

        WorklogDao.delete(id);
        LogDao.write(Web.uid(req), Web.uname(req), "DELETE", "worklog",
                "删除工时记录：" + id, Web.ip(req));
        redirect(req, resp, "/progress?action=worklogs&projectId=" + row.get("project_id"),
                "工时记录已删除");
    }

    private boolean canManage(HttpServletRequest req, String projectId) {
        if (!Db.isId(projectId)) {
            return false;
        }
        return Web.isPm(req) && ProjectDao.canManage(projectId, Web.uid(req),
                Web.role(req), Web.isAdmin(req));
    }

    private boolean canEditWorklog(HttpServletRequest req, Map<String, String> row) {
        if (row == null) {
            return false;
        }
        return Web.uid(req).equals(row.get("user_id"))
                || canManage(req, row.get("project_id"));
    }

    private void redirect(HttpServletRequest req, HttpServletResponse resp, String path, String msg)
            throws IOException {
        String sep = path.contains("?") ? "&" : "?";
        resp.sendRedirect(req.getContextPath() + path + sep
                + "msg=" + URLEncoder.encode(msg == null ? "" : msg, "UTF-8"));
    }
}