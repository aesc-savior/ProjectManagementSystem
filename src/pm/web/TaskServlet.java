package pm.web;

import pm.dao.Db;
import pm.util.XlsxUtil;
import java.util.Arrays;
import pm.dao.TaskCheckDao;
import pm.dao.TaskLinkDao;
import pm.dao.TaskStatusLogDao;
import jakarta.servlet.http.Part;
import pm.dao.LogDao;
import pm.dao.ProjectDao;
import pm.dao.TaskDao;
import pm.dao.UserDao;
import pm.dao.RemindDao;
import pm.dao.TaskCommentDao;
import pm.dao.TaskDependencyDao;
import pm.util.UploadUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// 任务模块：/task?action=list|addForm|editForm|assignForm|progressForm|save|assign|delete|progress
public class TaskServlet extends HttpServlet {

    private static final int PAGE_SIZE = 12;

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
        if ("deps".equals(action)) {
            List<Map<String, String>> projects = ProjectDao.forSelect(uid, all);
            String projectId = Web.p(req, "projectId");
            if (!Db.isId(projectId) && !projects.isEmpty()) {
                projectId = projects.get(0).get("id");
            }
            if (!Db.isId(projectId) || !ProjectDao.canView(projectId, uid, all)) {
                redirect(req, resp, "/task?action=list", "请选择有权限的项目");
                return;
            }

            Map<String, String> project = ProjectDao.get(projectId);
            String taskId = Web.p(req, "taskId");

            req.setAttribute("projectId", projectId);
            req.setAttribute("project", project);
            req.setAttribute("projects", projects);
            req.setAttribute("nodes", TaskDependencyDao.nodes(projectId));
            req.setAttribute("edges", TaskDependencyDao.list(projectId));
            req.setAttribute("parallel", TaskDependencyDao.parallel(projectId, taskId));
            req.setAttribute("taskId", taskId);
            req.setAttribute("canManage", Boolean.valueOf(canManage(req, projectId)));
            req.getRequestDispatcher("/task/deps.jsp").forward(req, resp);
            return;
        }
        if ("export".equals(action)) {
            String keyword = Web.p(req, "keyword");
            String projectId = Web.p(req, "projectId");
            String assigneeId = Web.p(req, "assigneeId");
            String status = Web.p(req, "status");
            String sort = Web.p(req, "sort");

            List<Map<String, String>> rows =
                    TaskDao.listAll(keyword, projectId, assigneeId, status, sort, uid, all);

            List<String> headers = Arrays.asList(
                    "任务", "项目", "负责人", "参与人数", "优先级", "状态", "进度", "截止时间");
            List<List<String>> data = new ArrayList<List<String>>();
            for (Map<String, String> r : rows) {
                List<String> line = new ArrayList<String>();
                line.add(nvl(r.get("title")));
                line.add(nvl(r.get("project_name")));
                line.add(nvl(r.get("assignee")));
                line.add(nvl(r.get("member_count")) + " 人");
                line.add(taskPrioText(r.get("priority")));
                line.add(taskStatusText(r.get("status")));
                line.add(nvl(r.get("progress")) + "%");
                line.add(nvl(r.get("due_date")));
                data.add(line);
            }

            XlsxUtil.download(resp,
                    "任务清单-" + Db.today().replace("-", "") + ".xlsx",
                    "任务清单", headers, data);
            LogDao.write(uid, Web.uname(req), "EXPORT", "task",
                    "导出任务清单：" + data.size() + " 条", Web.ip(req));
            return;
        }
        if ("addForm".equals(action)) {
            String projectId = Web.p(req, "projectId");
            if (!canManage(req, projectId)) {
                redirect(req, resp, "/task?action=list", "只有项目经理可以在该项目下创建任务");
                return;
            }
            req.setAttribute("projectId", projectId);
            req.setAttribute("projects", ProjectDao.forSelect(uid, all));
            req.setAttribute("candidates", TaskDao.candidates(projectId, "", "", ""));
            req.setAttribute("members", new ArrayList<Map<String, String>>());
            req.setAttribute("skills", TaskDao.skills());
            req.setAttribute("parents", TaskDao.topTasks(projectId, ""));
            req.setAttribute("canManage", Boolean.TRUE);
            req.setAttribute("canEditContent", Boolean.TRUE);
            req.setAttribute("canProgress", Boolean.TRUE);
            req.getRequestDispatcher("/task/form.jsp").forward(req, resp);
            return;
        }

        if ("editForm".equals(action)) {
            String id = Web.p(req, "id");
            Map<String, String> row = TaskDao.get(id, uid);
            if (row == null || !canView(req, row)) {
                redirect(req, resp, "/task?action=list", "任务不存在或没有权限");
                return;
            }
            boolean manage = canManage(req, row.get("project_id"));
            boolean isAssignee = uid.equals(row.get("assignee_id"));
            req.setAttribute("row", row);
            req.setAttribute("projectId", row.get("project_id"));
            req.setAttribute("projects", ProjectDao.forSelect(uid, all));
            req.setAttribute("candidates", TaskDao.candidates(row.get("project_id"), "", "", id));
            req.setAttribute("members", TaskDao.members(id));
            req.setAttribute("skills", TaskDao.skills());
            req.setAttribute("parents", TaskDao.topTasks(row.get("project_id"), id));
            req.setAttribute("canManage", Boolean.valueOf(manage));
            req.setAttribute("canEditContent", Boolean.valueOf(manage || isAssignee));
            req.setAttribute("canProgress", Boolean.valueOf(manage || isAssignee || TaskDao.isMember(id, uid)));
            req.setAttribute("comments", TaskCommentDao.list(id));
            req.setAttribute("mentionUsers", TaskCommentDao.candidates(id));
            req.setAttribute("checks", TaskCheckDao.list(id));
            int[] checkStats = TaskCheckDao.stats(id);
            req.setAttribute("checkTotal", checkStats[0]);
            req.setAttribute("checkDone", checkStats[1]);
            req.setAttribute("links", TaskLinkDao.list(id));
            req.setAttribute("statusLogs", TaskStatusLogDao.list(id));
            req.setAttribute("docs", TaskLinkDao.docs(row.get("project_id")));
            req.setAttribute("proposedDue", TaskDao.proposedResumeDue(id));
            req.setAttribute("canComment", Boolean.valueOf(!Web.isViewer(req)));
            req.getRequestDispatcher("/task/form.jsp").forward(req, resp);
            return;
        }

        if ("assignForm".equals(action)) {
            String id = Web.p(req, "id");
            Map<String, String> row = TaskDao.get(id, uid);
            if (row == null || !canManage(req, row.get("project_id"))) {
                redirect(req, resp, "/task?action=list", "没有分配权限");
                return;
            }
            String role = Web.p(req, "requiredRole");
            String skill = Web.p(req, "requiredSkill");
            req.setAttribute("row", row);
            req.setAttribute("candidates", TaskDao.candidates(row.get("project_id"), role, skill, id));
            req.setAttribute("members", TaskDao.members(id));
            req.setAttribute("skills", TaskDao.skills());
            req.setAttribute("fRole", role);
            req.setAttribute("fSkill", skill);
            req.getRequestDispatcher("/task/assign.jsp").forward(req, resp);
            return;
        }

        if ("progressForm".equals(action)) {
            String id = Web.p(req, "id");
            Map<String, String> row = TaskDao.get(id, uid);
            if (row == null || !canProgress(req, row)) {
                redirect(req, resp, "/task?action=list", "没有更新进度的权限");
                return;
            }
            req.setAttribute("row", row);
            req.getRequestDispatcher("/task/progress.jsp").forward(req, resp);
            return;
        }

        String keyword = Web.p(req, "keyword");
        String projectId = Web.p(req, "projectId");
        String assigneeId = Web.p(req, "assigneeId");
        String status = Web.p(req, "status");
        String sort = Web.p(req, "sort");
        int page = Math.max(1, Web.i(req, "page", 1));

        long total = TaskDao.count(keyword, projectId, assigneeId, status, uid, all);
        List<Map<String, String>> rows = TaskDao.list(keyword, projectId, assigneeId, status, sort,
                page, PAGE_SIZE, uid, all);

        req.setAttribute("rows", rows);
        req.setAttribute("total", total);
        req.setAttribute("page", page);
        req.setAttribute("pages", (int) Math.ceil(total / (double) PAGE_SIZE));
        req.setAttribute("fKeyword", keyword);
        req.setAttribute("fProjectId", projectId);
        req.setAttribute("fAssigneeId", assigneeId);
        req.setAttribute("fStatus", status);
        req.setAttribute("fSort", sort);
        req.setAttribute("projects", ProjectDao.forSelect(uid, all));
        req.setAttribute("users", UserDao.activeUsers());
        req.getRequestDispatcher("/task/list.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        req.setCharacterEncoding("UTF-8");
        String action = Web.p(req, "action");
        String id = Web.p(req, "id");
        String uid = Web.uid(req);
        boolean admin = Web.isAdmin(req);
        String ctx = req.getContextPath();
        if ("addDep".equals(action)) {
            String projectId = Web.p(req, "projectId");
            if (!canManage(req, projectId)) {
                redirect(req, resp, "/task?action=list", "没有维护依赖的权限");
                return;
            }
            String taskId = Web.p(req, "taskId");
            String preTaskId = Web.p(req, "preTaskId");
            String error = TaskDependencyDao.add(projectId, taskId, preTaskId,
                    Web.p(req, "depType"), Web.p(req, "lagDays"), Web.uname(req));
            if (error != null) {
                redirect(req, resp, "/task?action=deps&projectId=" + projectId, error);
                return;
            }
            LogDao.write(uid, Web.uname(req), "ADD",
                    "task_dep:" + taskId + "<" + preTaskId,
                    "添加任务依赖", Web.ip(req));
            redirect(req, resp, "/task?action=deps&projectId=" + projectId, "依赖已添加");
            return;
        }

        if ("removeDep".equals(action)) {
            String projectId = Web.p(req, "projectId");
            if (!canManage(req, projectId)) {
                redirect(req, resp, "/task?action=list", "没有维护依赖的权限");
                return;
            }
            String depId = Web.p(req, "depId");
            if (!TaskDependencyDao.delete(depId, projectId)) {
                redirect(req, resp, "/task?action=deps&projectId=" + projectId, "依赖不存在");
                return;
            }
            LogDao.write(uid, Web.uname(req), "DELETE", "task_dep:" + depId,
                    "删除任务依赖", Web.ip(req));
            redirect(req, resp, "/task?action=deps&projectId=" + projectId, "依赖已删除");
            return;
        }
        if ("comment".equals(action)) {
            Map<String, String> task = TaskDao.get(id, uid);
            if (task == null || !canView(req, task)) {
                redirect(req, resp, "/task?action=list", "任务不存在或没有权限");
                return;
            }
            if (Web.isViewer(req)) {
                redirect(req, resp, "/task?action=editForm&id=" + id, "查看者不能评论");
                return;
            }

            String content = Web.p(req, "content");
            String[] attach;
            try {
                attach = UploadUtil.save(req.getPart("file"), "task-comment");
            } catch (Exception e) {
                redirect(req, resp, "/task?action=editForm&id=" + id,
                        "附件上传失败：" + e.getMessage());
                return;
            }
            if (content.isEmpty() && attach == null) {
                redirect(req, resp, "/task?action=editForm&id=" + id, "请输入评论或选择附件");
                return;
            }

            String parentId = Web.p(req, "parentId");
            if (!Db.isId(parentId)) {
                parentId = "0";
            }
            if (!"0".equals(parentId)) {
                Map<String, String> parent = TaskCommentDao.get(parentId);
                if (parent == null || !id.equals(parent.get("task_id"))) {
                    parentId = "0";   // 不能回复别的任务的评论
                }
            }

            long commentId = TaskCommentDao.add(id, uid, Web.uname(req), content, parentId,
                    req.getParameterValues("mentionIds"), attach);
            if (commentId <= 0) {
                redirect(req, resp, "/task?action=editForm&id=" + id, "评论失败，请重试");
                return;
            }

            // @ 提及的人发站内提醒；自己 @ 自己不提醒
            for (Map<String, String> m : TaskCommentDao.mentions(commentId)) {
                if (uid.equals(m.get("user_id"))) {
                    continue;
                }
                RemindDao.add(m.get("user_id"), m.get("user_name"), "TASK",
                        "任务评论@你：" + cut(task.get("title"), 30),
                        cut(content, 120),
                        "/task?action=editForm&id=" + id, false);
            }

            LogDao.write(uid, Web.uname(req), "COMMENT", "task:" + id,
                    "评论任务：" + cut(content, 50), Web.ip(req));
            redirect(req, resp, "/task?action=editForm&id=" + id, "评论已发布");
            return;
        }
        if ("save".equals(action)) {
            Map<String, String> old = id.isEmpty() ? null : TaskDao.get(id, uid);
            if (!id.isEmpty() && old == null) {
                redirect(req, resp, "/task?action=list", "任务不存在");
                return;
            }

            String projectId = Web.p(req, "projectId");
            boolean manage;
            boolean isAssignee = false;
            if (old == null) {
                manage = canManage(req, projectId);
                if (!manage) {
                    redirect(req, resp, "/task?action=list", "只有项目经理可以创建任务");
                    return;
                }
            } else {
                manage = canManage(req, old.get("project_id"));
                isAssignee = uid.equals(old.get("assignee_id"));
                if (!manage && !isAssignee) {
                    redirect(req, resp, "/task?action=list", "没有保存该任务的权限");
                    return;
                }
                if (!manage) {
                    projectId = old.get("project_id");
                } else if (!projectId.equals(old.get("project_id")) && !canManage(req, projectId)) {
                    redirect(req, resp, "/task?action=editForm&id=" + id, "没有目标项目的管理权限");
                    return;
                }
            }

            String title = Web.p(req, "title");
            if (title.isEmpty()) {
                redirect(req, resp, "/task?action=editForm&id=" + id, "任务标题不能为空");
                return;
            }
            if (!Db.isId(projectId)) {
                redirect(req, resp, "/task?action=list", "请选择所属项目");
                return;
            }

            String assigneeId = manage ? Web.p(req, "assigneeId") : old.get("assignee_id");
            if (assigneeId == null || assigneeId.isEmpty()) {
                redirect(req, resp, "/task?action=editForm&id=" + id, "请选择负责人");
                return;
            }
            String[] memberIds = manage ? req.getParameterValues("memberIds") : null;
            String memberError = validateMembers(projectId, assigneeId, memberIds);
            if (memberError != null) {
                redirect(req, resp, "/task?action=editForm&id=" + id, memberError);
                return;
            }

            String parentId = manage ? Web.p(req, "parentId") : old.get("parent_id");
            if (parentId == null || parentId.isEmpty()) {
                parentId = "0";
            }
            if (!TaskDao.validParent(id, parentId, projectId)) {
                redirect(req, resp, "/task?action=editForm&id=" + id, "父任务不合法或形成循环");
                return;
            }

            Map<String, String> p = new HashMap<String, String>();
            p.put("projectId", projectId);
            p.put("parentId", parentId);
            p.put("title", title);
            p.put("description", cut(Web.p(req, "description"), 2000));
            p.put("assigneeId", assigneeId);
            p.put("priority", Web.p(req, "priority"));
            p.put("status", Web.p(req, "status"));
            p.put("progress", Web.p(req, "progress"));
            p.put("startDate", Web.p(req, "startDate"));
            p.put("dueDate", Web.p(req, "dueDate"));
            p.put("estimateHours", Web.p(req, "estimateHours"));
            p.put("actualHours", Web.p(req, "actualHours"));
            p.put("requiredRole", manage ? Web.p(req, "requiredRole") : old.get("required_role"));
            p.put("requiredSkill", manage ? Web.p(req, "requiredSkill") : old.get("required_skill"));
            p.put("creator", Web.uname(req));

            String savedId = TaskDao.save(id, p);
            if (savedId.isEmpty()) {
                redirect(req, resp, "/task?action=list", "保存失败，请重试");
                return;
            }
            if (manage) {
                TaskDao.saveMembers(savedId, assigneeId, memberIds);
            }
            LogDao.write(uid, Web.uname(req), id.isEmpty() ? "ADD" : "UPDATE", "task:" + savedId,
                    (id.isEmpty() ? "创建" : "修改") + "任务：" + title, Web.ip(req));
            redirect(req, resp, "/task?action=editForm&id=" + savedId, "保存成功");
            return;
        }

        if ("assign".equals(action)) {
            Map<String, String> task = TaskDao.get(id, uid);
            if (task == null || !canManage(req, task.get("project_id"))) {
                redirect(req, resp, "/task?action=list", "没有分配权限");
                return;
            }
            String assigneeId = Web.p(req, "assigneeId");
            if (assigneeId.isEmpty()) {
                redirect(req, resp, "/task?action=assignForm&id=" + id, "请选择负责人");
                return;
            }
            String[] memberIds = req.getParameterValues("memberIds");
            String memberError = validateMembers(task.get("project_id"), assigneeId, memberIds);
            if (memberError != null) {
                redirect(req, resp, "/task?action=assignForm&id=" + id, memberError);
                return;
            }
            TaskDao.assign(id, assigneeId, memberIds, Web.p(req, "requiredRole"),
                    Web.p(req, "requiredSkill"), Web.p(req, "estimateHours"));
            LogDao.write(uid, Web.uname(req), "ASSIGN", "task:" + id,
                    "分配任务：负责人 " + assigneeId + "，参与人 "
                            + (memberIds == null ? 0 : memberIds.length) + " 人", Web.ip(req));
            redirect(req, resp, "/task?action=assignForm&id=" + id, "分配已保存");
            return;
        }

        if ("delete".equals(action)) {
            Map<String, String> task = TaskDao.get(id, uid);
            if (task == null || !canManage(req, task.get("project_id"))) {
                redirect(req, resp, "/task?action=list", "没有删除权限");
                return;
            }
            String error = TaskDao.delete(id);
            if (error != null) {
                redirect(req, resp, "/task?action=list", error);
                return;
            }
            String reason = Web.p(req, "reason");
            String detail = "删除任务：" + task.get("title")
                    + "；项目：" + task.get("project_name")
                    + "；负责人：" + task.get("assignee")
                    + "；截止：" + task.get("due_date")
                    + (reason.isEmpty() ? "" : "；原因：" + reason);
            LogDao.write(uid, Web.uname(req), "DELETE", "task:" + id, detail, Web.ip(req));
            redirect(req, resp, "/task?action=list", "任务已删除");
            return;
        }

        if ("progress".equals(action)) {
            Map<String, String> task = TaskDao.get(id, uid);
            if (task == null || !canProgress(req, task)) {
                redirect(req, resp, "/task?action=list", "没有更新进度的权限");
                return;
            }
            if ("CANCELED".equals(task.get("status"))) {
                redirect(req, resp, "/task?action=editForm&id=" + id, "已取消的任务不能更新进度");
                return;
            }
            int progress = Web.i(req, "progress", 0);
            String error = TaskDao.updateProgress(id, progress,
                    Web.p(req, "actualHours"), Web.p(req, "reason"), uid, Web.uname(req));
            if (!error.isEmpty()) {
                redirect(req, resp, "/task?action=editForm&id=" + id, error);
                return;
            }
            LogDao.write(uid, Web.uname(req), "PROGRESS", "task:" + id,
                    "更新进度：" + progress + "%", Web.ip(req));
            redirect(req, resp, "/task?action=editForm&id=" + id, "进度已更新");
            return;
        }
        if ("pause".equals(action)) {
            Map<String, String> task = TaskDao.get(id, uid);
            if (task == null || !canProgress(req, task)) {
                redirect(req, resp, "/task?action=list", "没有操作权限");
                return;
            }
            String error = TaskDao.pause(id, Web.p(req, "reason"), uid, Web.uname(req));
            if (!error.isEmpty()) {
                redirect(req, resp, "/task?action=editForm&id=" + id, error);
                return;
            }
            LogDao.write(uid, Web.uname(req), "PAUSE", "task:" + id,
                    "暂停任务：" + Web.p(req, "reason"), Web.ip(req));
            redirect(req, resp, "/task?action=editForm&id=" + id, "任务已暂停");
            return;
        }

        if ("resume".equals(action)) {
            Map<String, String> task = TaskDao.get(id, uid);
            if (task == null || !canProgress(req, task)) {
                redirect(req, resp, "/task?action=list", "没有操作权限");
                return;
            }
            String error = TaskDao.resume(id, Web.p(req, "newDue"),
                    Web.p(req, "reason"), uid, Web.uname(req));
            if (!error.isEmpty()) {
                redirect(req, resp, "/task?action=editForm&id=" + id, error);
                return;
            }
            LogDao.write(uid, Web.uname(req), "RESUME", "task:" + id,
                    "恢复任务", Web.ip(req));
            redirect(req, resp, "/task?action=editForm&id=" + id, "任务已恢复，截止日期已顺延");
            return;
        }

        if ("status".equals(action)) {
            Map<String, String> task = TaskDao.get(id, uid);
            if (task == null || !canProgress(req, task)) {
                redirect(req, resp, "/task?action=list", "没有操作权限");
                return;
            }
            String error = TaskDao.changeStatus(id, Web.p(req, "status"),
                    Web.p(req, "reason"), uid, Web.uname(req));
            if (!error.isEmpty()) {
                redirect(req, resp, "/task?action=editForm&id=" + id, error);
                return;
            }
            LogDao.write(uid, Web.uname(req), "STATUS", "task:" + id,
                    "变更状态：" + Web.p(req, "status"), Web.ip(req));
            redirect(req, resp, "/task?action=editForm&id=" + id, "状态已更新");
            return;
        }

        if ("checkAdd".equals(action)) {
            Map<String, String> task = TaskDao.get(id, uid);
            if (task == null || !canProgress(req, task)) {
                redirect(req, resp, "/task?action=list", "没有操作权限");
                return;
            }
            TaskCheckDao.add(id, Web.p(req, "item"));
            redirect(req, resp, "/task?action=editForm&id=" + id, "检查项已添加");
            return;
        }

        if ("checkToggle".equals(action)) {
            Map<String, String> task = TaskDao.get(id, uid);
            if (task == null || !canProgress(req, task)) {
                redirect(req, resp, "/task?action=list", "没有操作权限");
                return;
            }
            TaskCheckDao.toggle(id, Web.p(req, "checkId"),
                    "1".equals(Web.p(req, "checked")));
            redirect(req, resp, "/task?action=editForm&id=" + id, "检查项已更新");
            return;
        }

        if ("checkDelete".equals(action)) {
            Map<String, String> task = TaskDao.get(id, uid);
            if (task == null || !canProgress(req, task)) {
                redirect(req, resp, "/task?action=list", "没有操作权限");
                return;
            }
            TaskCheckDao.remove(id, Web.p(req, "checkId"));
            redirect(req, resp, "/task?action=editForm&id=" + id, "检查项已删除");
            return;
        }

        if ("linkAdd".equals(action)) {
            Map<String, String> task = TaskDao.get(id, uid);
            if (task == null || !canProgress(req, task)) {
                redirect(req, resp, "/task?action=list", "没有操作权限");
                return;
            }
            String type = Web.p(req, "linkType");
            if (!"DOC".equals(type) && !"ATTACHMENT".equals(type)
                    && !"RISK".equals(type) && !"ISSUE".equals(type)) {
                type = "DOC";
            }
            String refId = Web.p(req, "refId");
            String title = Web.p(req, "title");
            String url = "";
            try {
                Part file = req.getPart("file");
                if (file != null && file.getSize() > 0) {
                    String[] saved = UploadUtil.save(file, "task-link");
                    if (saved == null) {
                        redirect(req, resp, "/task?action=editForm&id=" + id, "附件上传失败");
                        return;
                    }
                    url = saved[1];
                    if (title.isEmpty()) {
                        title = saved[0];
                    }
                    type = "ATTACHMENT";
                }
            } catch (Exception e) {
                redirect(req, resp, "/task?action=editForm&id=" + id, "附件上传失败");
                return;
            }
            if ("DOC".equals(type) && Db.isId(refId)) {
                Map<String, String> doc = Db.queryOne(
                        "select name from pm_doc where id=" + refId);
                if (doc != null) {
                    title = doc.get("name");
                    url = "/doc?action=download&id=" + refId;
                }
            }
            if (title == null || title.trim().isEmpty()) {
                redirect(req, resp, "/task?action=editForm&id=" + id, "关联标题不能为空");
                return;
            }
            TaskLinkDao.add(id, type, refId, title, url, Web.p(req, "remark"),
                    uid, Web.uname(req));
            LogDao.write(uid, Web.uname(req), "LINK", "task:" + id,
                    "新增关联：" + title, Web.ip(req));
            redirect(req, resp, "/task?action=editForm&id=" + id, "关联已添加");
            return;
        }

        if ("linkDelete".equals(action)) {
            Map<String, String> task = TaskDao.get(id, uid);
            if (task == null || !canProgress(req, task)) {
                redirect(req, resp, "/task?action=list", "没有操作权限");
                return;
            }
            TaskLinkDao.remove(id, Web.p(req, "linkId"));
            redirect(req, resp, "/task?action=editForm&id=" + id, "关联已删除");
            return;
        }
        resp.sendRedirect(ctx + "/task?action=list");
    }

    private boolean canManage(HttpServletRequest req, String projectId) {
        if (!Db.isId(projectId)) {
            return false;
        }
        if (Web.isAdmin(req)) {
            return true;
        }
        return Web.isPm(req) && ProjectDao.canManage(projectId, Web.uid(req), Web.role(req), false);
    }

    private boolean canView(HttpServletRequest req, Map<String, String> row) {
        if (Web.isAdmin(req)) {
            return true;
        }
        if (canManage(req, row.get("project_id"))) {
            return true;
        }
        String uid = Web.uid(req);
        return uid.equals(row.get("assignee_id"))
                || TaskDao.isMember(row.get("id"), uid)
                || ProjectDao.canView(row.get("project_id"), uid, false);
    }

    private boolean canProgress(HttpServletRequest req, Map<String, String> row) {
        String uid = Web.uid(req);
        return canManage(req, row.get("project_id"))
                || uid.equals(row.get("assignee_id"))
                || TaskDao.isMember(row.get("id"), uid);
    }

    private String validateMembers(String projectId, String assigneeId, String[] memberIds) {
        if (!ProjectDao.isMember(projectId, assigneeId)) {
            return "负责人不是项目成员";
        }
        if (memberIds != null) {
            for (String memberId : memberIds) {
                if (!ProjectDao.isMember(projectId, memberId)) {
                    return "参与人不是项目成员";
                }
            }
        }
        return null;
    }

    private String cut(String s, int max) {
        if (s == null) {
            return "";
        }
        s = s.trim();
        return s.length() > max ? s.substring(0, max) : s;
    }

    private void redirect(HttpServletRequest req, HttpServletResponse resp,
                          String path, String msg) throws IOException {
        String sep = path.contains("?") ? "&" : "?";
        resp.sendRedirect(req.getContextPath() + path + sep + "msg="
                + URLEncoder.encode(msg, "UTF-8"));
    }
    private static String nvl(String v) {
        return v == null ? "" : v;
    }

    private static String taskStatusText(String s) {
        if ("DOING".equals(s)) return "进行中";
        if ("PAUSED".equals(s)) return "暂停";
        if ("DONE".equals(s)) return "已完成";
        if ("CANCELED".equals(s)) return "已取消";
        return "待开始";
    }

    private static String taskPrioText(String p) {
        if ("HIGH".equals(p)) return "高";
        if ("LOW".equals(p)) return "低";
        return "中";
    }
}