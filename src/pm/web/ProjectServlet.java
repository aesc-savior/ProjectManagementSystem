package pm.web;

import pm.dao.Db;
import pm.dao.LogDao;
import pm.dao.ProjectDao;
import pm.dao.RemindDao;
import pm.dao.UserDao;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;

import java.io.IOException;
import java.net.URLEncoder;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// 项目：列表、详情、导出、生命周期看板、保存、删除、归档、状态流转、成员维护
// 页面在 web/project/ 下
public class ProjectServlet extends HttpServlet {

    private static final int PAGE_SIZE = 10;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        req.setCharacterEncoding("UTF-8");
        String action = Web.p(req, "action");
        if (action.isEmpty()) {
            action = "list";
        }
        if ("addForm".equals(action)) {
            if (!Web.isPm(req)) {
                deny(req, resp);
                return;
            }
            req.setAttribute("users", UserDao.activeUsers());
            req.getRequestDispatcher("/project/form.jsp").forward(req, resp);
        } else if ("editForm".equals(action)) {
            Map<String, String> row = ProjectDao.get(Web.p(req, "id"));
            if (row == null || !ProjectDao.canManage(row.get("id"), Web.uid(req), Web.role(req), Web.isAdmin(req))) {
                redirect(req, resp, "/project?action=list", "项目不存在或没有编辑权限");
                return;
            }
            // PM-004 归档只读：已归档不给进编辑页
            if ("ARCHIVED".equals(row.get("status"))) {
                redirect(req, resp, "/project?action=view&id=" + row.get("id"),
                        "已归档项目只读，请先恢复到归档前状态再修改");
                return;
            }
            req.setAttribute("row", row);
            req.setAttribute("users", UserDao.activeUsers());
            req.getRequestDispatcher("/project/form.jsp").forward(req, resp);
        } else if ("export".equals(action)) {
            export(req, resp);                 // PM-009 导出当前查询结果
        } else if ("stage".equals(action)) {
            stage(req, resp);                  // PM-013 生命周期看板
        } else if ("view".equals(action)) {
            view(req, resp);
        } else {
            list(req, resp);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        req.setCharacterEncoding("UTF-8");
        if (!Web.isPm(req)) {
            deny(req, resp);
            return;
        }
        String action = Web.p(req, "action");
        String id = Web.p(req, "id");
        String ctx = req.getContextPath();

        if ("save".equals(action)) {
            boolean edit = !id.isEmpty();
            Map<String, String> old = null;
            if (edit) {
                old = ProjectDao.get(id);
                if (old == null) {
                    redirect(req, resp, "/project?action=list", "项目不存在");
                    return;
                }
                if (!ProjectDao.canManage(id, Web.uid(req), Web.role(req), Web.isAdmin(req))) {
                    redirect(req, resp, "/project?action=list", "只有项目负责人可以编辑该项目");
                    return;
                }
                // PM-004 归档只读：服务端拦截，防止绕过页面直接提交
                if ("ARCHIVED".equals(old.get("status"))) {
                    redirect(req, resp, "/project?action=view&id=" + id,
                            "已归档项目只读，请先恢复到归档前状态再修改");
                    return;
                }
            }
            String name = Web.p(req, "name");
            if (name.isEmpty()) {
                redirect(req, resp, edit ? "/project?action=editForm&id=" + id : "/project?action=addForm", "项目名称不能为空");
                return;
            }
            String start = Web.p(req, "startDate");
            String end = Web.p(req, "endDate");
            if (!start.isEmpty() && !end.isEmpty() && start.compareTo(end) > 0) {
                redirect(req, resp, edit ? "/project?action=editForm&id=" + id : "/project?action=addForm",
                        "结束时间不能早于开始时间");
                return;
            }
            String newStatus = Web.p(req, "status");
            String oldStatus = edit ? old.get("status") : "";
            if (edit && !newStatus.isEmpty() && !newStatus.equals(oldStatus)) {
                if ("ARCHIVED".equals(newStatus)) {
                    redirect(req, resp, "/project?action=editForm&id=" + id,
                            "归档请使用列表页的「归档」按钮，不要在编辑页改状态");
                    return;
                }
                // PM-005 非法流转拦截
                if (!ProjectDao.canTransit(oldStatus, newStatus)) {
                    redirect(req, resp, "/project?action=editForm&id=" + id,
                            "不允许从「" + ProjectDao.statusText(oldStatus) + "」改为「"
                                    + ProjectDao.statusText(newStatus) + "」");
                    return;
                }
            }
            Map<String, String> p = new HashMap<String, String>();
            p.put("name", name);
            p.put("projectType", Web.p(req, "projectType"));
            p.put("priority", Web.p(req, "priority"));
            p.put("status", newStatus.isEmpty() ? "PENDING" : newStatus);
            p.put("startDate", start);
            p.put("endDate", end);
            p.put("ownerId", Web.p(req, "ownerId"));
            p.put("budget", Web.p(req, "budget"));
            p.put("deptName", Web.p(req, "deptName"));
            p.put("description", Web.p(req, "description"));
            p.put("creator", Web.uname(req));
            String savedId = ProjectDao.save(id, p);
            LogDao.write(Web.uid(req), Web.uname(req), edit ? "UPDATE" : "ADD", "project:" + savedId,
                    (edit ? "修改" : "创建") + "项目：" + name, Web.ip(req));

            if (edit) {
                // PM-005 状态变更留痕
                if (!newStatus.isEmpty() && !newStatus.equals(oldStatus)) {
                    ProjectDao.logStatus(savedId, oldStatus, newStatus, "编辑时变更",
                            Web.uid(req), Web.uname(req));
                }
                // PM-003 更换负责人后通知新负责人（复用站内提醒通道）
                String oldOwner = old.get("owner_id");
                String newOwner = Web.p(req, "ownerId");
                if (Db.isId(newOwner) && !newOwner.equals(oldOwner) && !newOwner.equals(Web.uid(req))) {
                    try {
                        RemindDao.add(newOwner, UserDao.name(newOwner), "PROJECT",
                                "你被指定为项目负责人",
                                "项目「" + name + "」的负责人已变更为你，请及时跟进。",
                                "/project?action=view&id=" + savedId, false);
                    } catch (Exception ignore) {
                        // 提醒失败不影响保存
                    }
                }
            }
            redirect(req, resp, "/project?action=view&id=" + savedId, "保存成功");
        } else if ("delete".equals(action)) {
            Map<String, String> old = ProjectDao.get(id);
            if (old == null) {
                redirect(req, resp, "/project?action=list", "项目不存在");
                return;
            }
            if (!ProjectDao.canManage(id, Web.uid(req), Web.role(req), Web.isAdmin(req))) {
                redirect(req, resp, "/project?action=list", "没有删除权限");
                return;
            }
            // PM-004 归档只读：先恢复再删除
            if ("ARCHIVED".equals(old.get("status"))) {
                redirect(req, resp, "/project?action=view&id=" + id,
                        "已归档项目只读，请先恢复后再删除");
                return;
            }
            ProjectDao.delete(id, Web.uid(req));
            LogDao.write(Web.uid(req), Web.uname(req), "DELETE", "project:" + id,
                    "删除项目（进回收站）", Web.ip(req));
            redirect(req, resp, "/project?action=list", "项目已移入回收站，可在回收站恢复");
        } else if ("archive".equals(action)) {
            if (!ProjectDao.canManage(id, Web.uid(req), Web.role(req), Web.isAdmin(req))) {
                redirect(req, resp, "/project?action=list", "没有归档权限");
                return;
            }
            String error = ProjectDao.archive(id, Web.uid(req), Web.uname(req));
            if (error != null) {
                redirect(req, resp, "/project?action=view&id=" + id, error);
                return;
            }
            LogDao.write(Web.uid(req), Web.uname(req), "ARCHIVE", "project:" + id, "归档项目", Web.ip(req));
            redirect(req, resp, "/project?action=view&id=" + id, "已归档，归档后项目只读");
        } else if ("unarchive".equals(action)) {
            if (!ProjectDao.canManage(id, Web.uid(req), Web.role(req), Web.isAdmin(req))) {
                redirect(req, resp, "/project?action=list", "没有恢复权限");
                return;
            }
            String error = ProjectDao.unarchive(id, Web.uid(req), Web.uname(req));
            if (error != null) {
                redirect(req, resp, "/project?action=view&id=" + id, error);
                return;
            }
            LogDao.write(Web.uid(req), Web.uname(req), "UPDATE", "project:" + id, "归档恢复", Web.ip(req));
            redirect(req, resp, "/project?action=view&id=" + id, "已恢复到归档前状态");
        } else if ("restore".equals(action)) {
            Map<String, String> row = ProjectDao.getAny(id);
            if (row == null) {
                redirect(req, resp, "/project?action=list&recycle=1", "项目不存在");
                return;
            }
            if (!Web.isAdmin(req) && !Web.uid(req).equals(row.get("owner_id"))) {
                redirect(req, resp, "/project?action=list&recycle=1", "只有管理员或原负责人可以恢复该项目");
                return;
            }
            String error = ProjectDao.restore(id, Web.uid(req), Web.uname(req));
            if (error != null) {
                redirect(req, resp, "/project?action=list&recycle=1", error);
                return;
            }
            LogDao.write(Web.uid(req), Web.uname(req), "UPDATE", "project:" + id, "从回收站恢复项目", Web.ip(req));
            redirect(req, resp, "/project?action=list&recycle=1", "已从回收站恢复");
        } else if ("status".equals(action)) {
            if (!ProjectDao.canManage(id, Web.uid(req), Web.role(req), Web.isAdmin(req))) {
                redirect(req, resp, "/project?action=view&id=" + id, "没有变更状态的权限");
                return;
            }
            String status = Web.p(req, "status");
            String error = ProjectDao.changeStatus(id, status, "页面变更状态", Web.uid(req), Web.uname(req));
            if (error != null) {
                redirect(req, resp, "/project?action=view&id=" + id, error);
                return;
            }
            LogDao.write(Web.uid(req), Web.uname(req), "UPDATE", "project:" + id,
                    "状态变更为 " + ProjectDao.statusText(status), Web.ip(req));
            redirect(req, resp, "/project?action=view&id=" + id, "状态已更新");
        } else if ("memberAdd".equals(action)) {
            if (!ProjectDao.canManage(id, Web.uid(req), Web.role(req), Web.isAdmin(req))) {
                redirect(req, resp, "/project?action=view&id=" + id, "没有成员管理权限");
                return;
            }
            String error = ProjectDao.addMember(id, Web.p(req, "userId"), Web.p(req, "memberRole"));
            if (error != null) {
                redirect(req, resp, "/project?action=view&id=" + id, error);
                return;
            }
            LogDao.write(Web.uid(req), Web.uname(req), "ADD", "project:" + id, "添加项目成员", Web.ip(req));
            redirect(req, resp, "/project?action=view&id=" + id, "成员已添加");
        } else if ("memberRemove".equals(action)) {
            if (!ProjectDao.canManage(id, Web.uid(req), Web.role(req), Web.isAdmin(req))) {
                redirect(req, resp, "/project?action=view&id=" + id, "没有成员管理权限");
                return;
            }
            ProjectDao.removeMember(id, Web.p(req, "userId"));
            LogDao.write(Web.uid(req), Web.uname(req), "DELETE", "project:" + id, "移除项目成员", Web.ip(req));
            redirect(req, resp, "/project?action=view&id=" + id, "成员已移除");
        } else {
            resp.sendRedirect(ctx + "/project?action=list");
        }
    }

    // 列表
    private void list(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        String keyword = Web.p(req, "keyword");
        String status = Web.p(req, "status");
        String type = Web.p(req, "projectType");
        String priority = Web.p(req, "priority");
        String sort = Web.p(req, "sort");
        String tag = Web.p(req, "tag");
        int page = Math.max(1, Web.i(req, "page", 1));
        boolean all = Web.isAdmin(req);
        String uid = Web.uid(req);

        long total;
        List<Map<String, String>> rows;
        int pages;
        boolean recycle = "1".equals(Web.p(req, "recycle"));
        if (recycle) {
            // 回收站：查 del_flag=1 的项目
            rows = ProjectDao.listDeleted(keyword, uid, all);
            total = rows.size();
            page = 1;
            pages = 1;
        } else {
            total = ProjectDao.count(keyword, status, type, priority, tag, uid, all);
            rows = ProjectDao.list(keyword, status, type, priority, tag, sort, page, PAGE_SIZE, uid, all);
            pages = (int) Math.ceil(total / (double) PAGE_SIZE);
        }

        req.setAttribute("rows", rows);
        req.setAttribute("total", total);
        req.setAttribute("page", page);
        req.setAttribute("pageSize", PAGE_SIZE);
        req.setAttribute("pages", pages);
        req.setAttribute("recycle", Boolean.valueOf(recycle));
        req.setAttribute("deletedCount", Long.valueOf(ProjectDao.countDeleted("", uid, all)));
        req.setAttribute("fKeyword", keyword);
        req.setAttribute("fStatus", status);
        req.setAttribute("fType", type);
        req.setAttribute("fPriority", priority);
        req.setAttribute("fSort", sort);
        req.setAttribute("fTag", tag);
        req.setAttribute("allTags", pm.dao.TagDao.listAll());
        req.getRequestDispatcher("/project/list.jsp").forward(req, resp);
    }

    // 详情
    private void view(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        String id = Web.p(req, "id");
        Map<String, String> row = ProjectDao.get(id);
        if (row == null || !ProjectDao.canView(id, Web.uid(req), Web.isAdmin(req))) {
            req.setAttribute("error", "项目不存在，或你没有查看权限");
            req.getRequestDispatcher("/project/view.jsp").forward(req, resp);
            return;
        }
        req.setAttribute("row", row);
        req.setAttribute("statusLogs", ProjectDao.statusLogs(id));
        req.setAttribute("nav", ProjectDao.neighbors(id, Web.uid(req), Web.isAdmin(req)));  // PM-012
        req.setAttribute("projectTags", pm.dao.TagDao.byProject(id));                        // PM-007
        req.setAttribute("members", ProjectDao.members(id));
        req.setAttribute("tasks", pm.dao.Db.query(
                "select t.id,t.title,t.status,t.progress,t.due_date,ifnull(u.user_name,'未分配') as assignee"
                        + " from pm_task t left join pm_user u on u.id=t.assignee_id"
                        + " where t.project_id=" + id + " and t.del_flag=0 order by t.id desc limit 12"));
        req.setAttribute("users", UserDao.activeUsers());
        req.setAttribute("weeklyCount", pm.dao.Db.queryLong(
                "select count(*) from pm_weekly where project_id=" + id));
        req.setAttribute("fineTotal", pm.dao.Db.queryLong(
                "select ifnull(sum(amount),0) from pm_fine where project_id=" + id));
        req.getRequestDispatcher("/project/view.jsp").forward(req, resp);
    }

    // PM-009 把当前查询条件的结果导出成 Excel
    private void export(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String keyword = Web.p(req, "keyword");
        String status = Web.p(req, "status");
        String type = Web.p(req, "projectType");
        String priority = Web.p(req, "priority");
        String sort = Web.p(req, "sort");
        String tag = Web.p(req, "tag");
        String uid = Web.uid(req);
        boolean all = Web.isAdmin(req);

        List<Map<String, String>> rows =
                ProjectDao.list(keyword, status, type, priority, tag, sort, 1, 100000, uid, all);

        HSSFWorkbook wb = new HSSFWorkbook();
        Sheet sheet = wb.createSheet("project");
        String[] heads = {"编号", "名称", "类型", "优先级", "状态", "负责人", "进度(%)", "开始", "截止"};
        Row head = sheet.createRow(0);
        for (int i = 0; i < heads.length; i++) {
            head.createCell(i).setCellValue(heads[i]);
        }
        int r = 1;
        for (Map<String, String> row : rows) {
            Row x = sheet.createRow(r++);
            x.createCell(0).setCellValue(row.get("project_no"));
            x.createCell(1).setCellValue(row.get("name"));
            x.createCell(2).setCellValue(ProjectDao.typeText(row.get("project_type")));
            x.createCell(3).setCellValue(ProjectDao.priorityText(row.get("priority")));
            x.createCell(4).setCellValue(ProjectDao.statusText(row.get("status")));
            x.createCell(5).setCellValue(row.get("owner_name"));
            x.createCell(6).setCellValue(row.get("progress"));
            x.createCell(7).setCellValue(row.get("start_date"));
            x.createCell(8).setCellValue(row.get("end_date"));
        }
        String fileName = "projects-" + Db.today() + ".xls";
        resp.setContentType("application/vnd.ms-excel;charset=UTF-8");
        resp.setHeader("Content-Disposition", "attachment;filename=" + fileName);
        wb.write(resp.getOutputStream());
        resp.getOutputStream().flush();
    }

    // PM-013 生命周期看板：按启动/规划/执行/监控/收尾汇总
    private void stage(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        String uid = Web.uid(req);
        boolean all = Web.isAdmin(req);

        Map<String, Long> cnt = new LinkedHashMap<String, Long>();
        cnt.put("PENDING", 0L);
        cnt.put("RUNNING", 0L);
        cnt.put("PAUSED", 0L);
        cnt.put("DONE", 0L);
        cnt.put("CANCELED", 0L);
        cnt.put("ARCHIVED", 0L);
        for (Map<String, String> r : ProjectDao.countByStatus(uid, all)) {
            String s = r.get("status");
            if (cnt.containsKey(s)) {
                try {
                    cnt.put(s, Long.valueOf(r.get("cnt")));
                } catch (Exception ignore) {
                }
            }
        }
        req.setAttribute("cnt", cnt);
        req.setAttribute("total", Long.valueOf(ProjectDao.countAll(uid, all)));
        req.getRequestDispatcher("/project/stage.jsp").forward(req, resp);
    }

    private void deny(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        resp.sendRedirect(req.getContextPath() + "/home/index.jsp?msg="
                + URLEncoder.encode("只有系统管理员或项目经理可以维护项目", "UTF-8"));
    }

    private void redirect(HttpServletRequest req, HttpServletResponse resp,
                          String path, String msg) throws IOException {
        String sep = path.contains("?") ? "&" : "?";
        resp.sendRedirect(req.getContextPath() + path + sep + "msg=" + URLEncoder.encode(msg, "UTF-8"));
    }
}
