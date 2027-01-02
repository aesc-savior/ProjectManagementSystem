package pm.web;

import pm.dao.Db;
import pm.dao.LogDao;
import pm.dao.ProjectDao;
import pm.dao.RequirementDao;
import pm.util.XlsxReader;
import pm.util.XlsxUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.Part;

import java.io.IOException;
import java.io.InputStream;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// PM-168~177 需求管理：/requirement?action=list|addForm|editForm|view|print|stat|export|importForm|template
public class RequirementServlet extends HttpServlet {

    private static final String[] PRIORITIES = {"HIGH", "MID", "LOW"};
    private static final String[] STATUSES = {"DRAFT", "REVIEWING", "APPROVED", "REJECTED",
            "IMPLEMENTED", "REVOKED"};

    private static final List<String> EXPORT_HEADERS = Arrays.asList(
            "需求编号", "所属项目", "需求标题", "需求描述", "验收标准", "优先级", "状态", "提出人", "提出日期");

    private static final List<String> IMPORT_HEADERS = Arrays.asList(
            "项目编号", "需求标题", "需求描述", "验收标准", "优先级", "提出人");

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

        if ("addForm".equals(action)) {
            if (Web.isViewer(req)) {
                redirect(req, resp, "/requirement?action=list", "查看者不能新增需求");
                return;
            }
            req.setAttribute("projects", ProjectDao.forSelect(uid, all));
            req.getRequestDispatcher("/requirement/form.jsp").forward(req, resp);
            return;
        }
        if ("editForm".equals(action)) {
            Map<String, String> row = RequirementDao.get(Web.p(req, "id"));
            if (row == null || !ProjectDao.canView(row.get("project_id"), uid, all)) {
                redirect(req, resp, "/requirement?action=list", "需求不存在或无权限");
                return;
            }
            if (Web.isViewer(req)) {
                redirect(req, resp, "/requirement?action=view&id=" + row.get("id"), "查看者不能修改需求");
                return;
            }
            req.setAttribute("row", row);
            req.setAttribute("projects", ProjectDao.forSelect(uid, all));
            req.getRequestDispatcher("/requirement/form.jsp").forward(req, resp);
            return;
        }
        if ("view".equals(action) || "print".equals(action)) {
            String id = Web.p(req, "id");
            Map<String, String> row = RequirementDao.get(id);
            if (row == null || !ProjectDao.canView(row.get("project_id"), uid, all)) {
                redirect(req, resp, "/requirement?action=list", "需求不存在或无权限");
                return;
            }
            req.setAttribute("row", row);
            req.setAttribute("changes", RequirementDao.changes(id));
            if ("print".equals(action)) {
                req.getRequestDispatcher("/requirement/print.jsp").forward(req, resp);
                return;
            }
            req.getRequestDispatcher("/requirement/view.jsp").forward(req, resp);
            return;
        }
        if ("stat".equals(action)) {
            List<Map<String, String>> rows = RequirementDao.statByStatusPriority(uid, all);
            Map<String, Map<String, Long>> matrix = new LinkedHashMap<String, Map<String, Long>>();
            for (String st : STATUSES) {
                matrix.put(st, new LinkedHashMap<String, Long>());
                for (String p : PRIORITIES) {
                    matrix.get(st).put(p, 0L);
                }
            }
            long total = 0;
            for (Map<String, String> r : rows) {
                String st = r.get("status");
                String p = r.get("priority");
                long c = 0;
                try {
                    c = Long.parseLong(r.get("cnt"));
                } catch (Exception ignore) {
                }
                if (matrix.containsKey(st) && matrix.get(st).containsKey(p)) {
                    matrix.get(st).put(p, c);
                    total += c;
                }
            }
            req.setAttribute("matrix", matrix);
            req.setAttribute("statuses", STATUSES);
            req.setAttribute("priorities", PRIORITIES);
            req.setAttribute("total", Long.valueOf(total));
            req.getRequestDispatcher("/requirement/stat.jsp").forward(req, resp);
            return;
        }
        if ("importForm".equals(action)) {
            if (Web.isViewer(req)) {
                redirect(req, resp, "/requirement?action=list", "查看者不能导入需求");
                return;
            }
            req.getRequestDispatcher("/requirement/import.jsp").forward(req, resp);
            return;
        }
        if ("template".equals(action)) {
            XlsxUtil.download(resp, "需求清单导入模板.xlsx", "需求导入模板", IMPORT_HEADERS,
                    new ArrayList<List<String>>());
            return;
        }

        String keyword = Web.p(req, "keyword");
        String projectId = Web.p(req, "projectId");
        String priority = Web.p(req, "priority");
        String status = Web.p(req, "status");
        String sort = Web.p(req, "sort");

        if ("export".equals(action)) {
            export(resp, keyword, projectId, priority, status, sort, uid, all, req);
            return;
        }

        req.setAttribute("rows", RequirementDao.list(keyword, projectId, priority, status, sort, uid, all));
        req.setAttribute("projects", ProjectDao.forSelect(uid, all));
        req.setAttribute("fKeyword", keyword);
        req.setAttribute("fProjectId", projectId);
        req.setAttribute("fPriority", priority);
        req.setAttribute("fStatus", status);
        req.setAttribute("fSort", sort);
        req.getRequestDispatcher("/requirement/list.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        req.setCharacterEncoding("UTF-8");
        String action = Web.p(req, "action");
        String uid = Web.uid(req);
        String uname = Web.uname(req);
        boolean all = Web.isAdmin(req);

        if ("save".equals(action)) {
            if (Web.isViewer(req)) {
                redirect(req, resp, "/requirement?action=list", "查看者不能保存需求");
                return;
            }
            String id = Web.p(req, "id");
            if (id.isEmpty()) {
                String projectId = Web.p(req, "projectId");
                String title = Web.p(req, "title");
                if (!Db.isId(projectId) || !ProjectDao.canView(projectId, uid, all)) {
                    redirect(req, resp, "/requirement?action=addForm", "请选择有权限的项目");
                    return;
                }
                if (title.isEmpty()) {
                    redirect(req, resp, "/requirement?action=addForm", "请填写需求标题");
                    return;
                }
                long newId = RequirementDao.add(projectId, title, Web.p(req, "description"),
                        Web.p(req, "acceptance"), Web.p(req, "priority"), Web.p(req, "status"),
                        uname, uname);
                if (newId <= 0) {
                    redirect(req, resp, "/requirement?action=addForm", "保存失败，请稍后重试");
                    return;
                }
                LogDao.write(uid, uname, "ADD", "requirement:" + newId, "新增需求：" + title, Web.ip(req));
                redirect(req, resp, "/requirement?action=view&id=" + newId, "需求已创建");
                return;
            }
            Map<String, String> row = RequirementDao.get(id);
            if (row == null || !ProjectDao.canView(row.get("project_id"), uid, all)) {
                redirect(req, resp, "/requirement?action=list", "需求不存在或无权限");
                return;
            }
            String error = RequirementDao.update(id, Web.p(req, "title"), Web.p(req, "description"),
                    Web.p(req, "acceptance"), Web.p(req, "priority"), Web.p(req, "status"), uname);
            if (error != null) {
                redirect(req, resp, "/requirement?action=editForm&id=" + id, error);
                return;
            }
            LogDao.write(uid, uname, "UPDATE", "requirement:" + id, "修改需求", Web.ip(req));
            redirect(req, resp, "/requirement?action=view&id=" + id, "需求已保存");
            return;
        }

        if ("revoke".equals(action)) {
            String id = Web.p(req, "id");
            Map<String, String> row = RequirementDao.get(id);
            if (row == null || !ProjectDao.canView(row.get("project_id"), uid, all)) {
                redirect(req, resp, "/requirement?action=list", "需求不存在或无权限");
                return;
            }
            if (Web.isViewer(req)) {
                redirect(req, resp, "/requirement?action=view&id=" + id, "查看者不能撤销需求");
                return;
            }
            String error = RequirementDao.revoke(id, uname);
            if (error != null) {
                redirect(req, resp, "/requirement?action=view&id=" + id, error);
                return;
            }
            LogDao.write(uid, uname, "UPDATE", "requirement:" + id, "撤销需求", Web.ip(req));
            redirect(req, resp, "/requirement?action=view&id=" + id, "需求已撤销");
            return;
        }

        if ("delete".equals(action)) {
            String id = Web.p(req, "id");
            Map<String, String> row = RequirementDao.get(id);
            if (row == null || !ProjectDao.canView(row.get("project_id"), uid, all)) {
                redirect(req, resp, "/requirement?action=list", "需求不存在或无权限");
                return;
            }
            if (Web.isViewer(req)) {
                redirect(req, resp, "/requirement?action=view&id=" + id, "查看者不能删除需求");
                return;
            }
            String error = RequirementDao.delete(id, uname);
            if (error != null) {
                redirect(req, resp, "/requirement?action=view&id=" + id, error);
                return;
            }
            LogDao.write(uid, uname, "DELETE", "requirement:" + id, "删除已撤销需求", Web.ip(req));
            redirect(req, resp, "/requirement?action=list", "需求已删除");
            return;
        }

        if ("import".equals(action)) {
            if (Web.isViewer(req)) {
                redirect(req, resp, "/requirement?action=list", "查看者不能导入需求");
                return;
            }
            importRequirements(req, resp);
            return;
        }

        resp.sendRedirect(req.getContextPath() + "/requirement?action=list");
    }

    private void export(HttpServletResponse resp, String keyword, String projectId, String priority,
                        String status, String sort, String uid, boolean all, HttpServletRequest req)
            throws IOException {
        List<Map<String, String>> rows =
                RequirementDao.list(keyword, projectId, priority, status, sort, uid, all);
        List<List<String>> data = new ArrayList<List<String>>();
        for (Map<String, String> r : rows) {
            List<String> line = new ArrayList<String>();
            line.add(r.get("req_no"));
            line.add((r.get("project_no") == null ? "" : r.get("project_no")) + " "
                    + (r.get("project_name") == null ? "" : r.get("project_name")));
            line.add(r.get("title"));
            line.add(r.get("description"));
            line.add(r.get("acceptance"));
            line.add(RequirementDao.priorityText(r.get("priority")));
            line.add(RequirementDao.statusText(r.get("status")));
            line.add(r.get("proposer"));
            line.add(r.get("propose_date"));
            data.add(line);
        }
        XlsxUtil.download(resp, "需求跟踪矩阵-" + Db.today() + ".xlsx", "需求跟踪矩阵", EXPORT_HEADERS, data);
        LogDao.write(uid, Web.uname(req), "EXPORT", "requirement:list",
                "导出需求跟踪矩阵 " + rows.size() + " 条", Web.ip(req));
    }

    private void importRequirements(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        Part part = null;
        try {
            part = req.getPart("file");
        } catch (Exception e) {
            redirect(req, resp, "/requirement?action=importForm", "表单解析失败，请确认选择了 .xlsx 文件");
            return;
        }
        if (part == null || part.getSize() == 0) {
            redirect(req, resp, "/requirement?action=importForm", "请选择要导入的 .xlsx 文件");
            return;
        }
        String fileName = part.getSubmittedFileName() == null ? "" : part.getSubmittedFileName();
        if (!fileName.toLowerCase().endsWith(".xlsx")) {
            redirect(req, resp, "/requirement?action=importForm", "只支持 .xlsx 文件，请先下载导入模板");
            return;
        }
        List<List<String>> sheet;
        try (InputStream in = part.getInputStream()) {
            sheet = XlsxReader.read(in);
        } catch (Exception e) {
            redirect(req, resp, "/requirement?action=importForm", "文件解析失败：" + e.getMessage());
            return;
        }
        if (sheet.isEmpty() || sheet.get(0).size() < 2) {
            redirect(req, resp, "/requirement?action=importForm", "模板不正确，请使用下载的导入模板");
            return;
        }
        if (!cell(sheet.get(0), 0).contains("项目编号") || !cell(sheet.get(0), 1).contains("需求标题")) {
            redirect(req, resp, "/requirement?action=importForm", "模板表头不正确，前两列应为项目编号、需求标题");
            return;
        }
        int dataRows = 0;
        for (int i = 1; i < sheet.size(); i++) {
            if (!blank(sheet.get(i))) dataRows++;
        }
        if (dataRows == 0) {
            redirect(req, resp, "/requirement?action=importForm", "模板中没有可导入的数据行");
            return;
        }
        if (dataRows > 500) {
            redirect(req, resp, "/requirement?action=importForm", "单次最多导入 500 行");
            return;
        }
        String uid = Web.uid(req);
        String uname = Web.uname(req);
        boolean all = Web.isAdmin(req);
        int success = 0, fail = 0;
        List<String> errors = new ArrayList<String>();
        for (int i = 1; i < sheet.size(); i++) {
            List<String> r = sheet.get(i);
            if (blank(r)) continue;
            String error = RequirementDao.importRow(cell(r, 0), cell(r, 1), cell(r, 2), cell(r, 3),
                    cell(r, 4), cell(r, 5), uid, all);
            if (error == null) {
                success++;
            } else {
                fail++;
                if (errors.size() < 3) errors.add("第 " + (i + 1) + " 行：" + error);
            }
        }
        LogDao.write(uid, uname, "IMPORT", "requirement:batch",
                "导入需求清单 " + fileName + "：成功 " + success + " 条，失败 " + fail + " 条", Web.ip(req));
        String msg = "导入完成：成功 " + success + " 条，失败 " + fail + " 条";
        if (!errors.isEmpty()) msg += "（" + String.join("；", errors) + "）";
        redirect(req, resp, "/requirement?action=list", msg);
    }

    private String cell(List<String> row, int idx) {
        if (row == null || idx >= row.size() || row.get(idx) == null) return "";
        return row.get(idx).trim();
    }

    private boolean blank(List<String> row) {
        if (row == null) return true;
        for (String s : row) {
            if (s != null && !s.trim().isEmpty()) return false;
        }
        return true;
    }

    private void redirect(HttpServletRequest req, HttpServletResponse resp,
                          String path, String msg) throws IOException {
        String sep = path.contains("?") ? "&" : "?";
        resp.sendRedirect(req.getContextPath() + path + sep + "msg=" + URLEncoder.encode(msg, "UTF-8"));
    }
}
