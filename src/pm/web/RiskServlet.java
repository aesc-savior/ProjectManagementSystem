package pm.web;

import pm.dao.Db;
import pm.dao.LogDao;
import pm.dao.ProjectDao;
import pm.dao.RiskDao;
import pm.dao.UserDao;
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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

// PM-188~197 问题与风险：/risk?action=list|addForm|editForm|view|print|stat|export|importForm|template
public class RiskServlet extends HttpServlet {

    private static final String[] LEVELS = {"HIGH", "MID", "LOW"};

    private static final List<String> EXPORT_HEADERS = Arrays.asList(
            "风险编号", "所属项目", "风险标题", "风险描述", "发生概率", "影响程度", "风险等级",
            "责任人", "应对措施", "状态", "登记时间");

    private static final List<String> IMPORT_HEADERS = Arrays.asList(
            "项目编号", "风险标题", "风险描述", "发生概率(1-5)", "影响程度(1-5)", "责任人账号", "应对措施");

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
                redirect(req, resp, "/risk?action=list", "查看者不能新增风险");
                return;
            }
            req.setAttribute("projects", ProjectDao.forSelect(uid, all));
            req.setAttribute("users", UserDao.activeUsers());
            req.getRequestDispatcher("/risk/form.jsp").forward(req, resp);
            return;
        }
        if ("editForm".equals(action)) {
            Map<String, String> row = RiskDao.get(Web.p(req, "id"));
            if (row == null || !ProjectDao.canView(row.get("project_id"), uid, all)) {
                redirect(req, resp, "/risk?action=list", "风险不存在或无权限");
                return;
            }
            if (Web.isViewer(req)) {
                redirect(req, resp, "/risk?action=view&id=" + row.get("id"), "查看者不能修改风险");
                return;
            }
            req.setAttribute("row", row);
            req.setAttribute("projects", ProjectDao.forSelect(uid, all));
            req.setAttribute("users", UserDao.activeUsers());
            req.getRequestDispatcher("/risk/form.jsp").forward(req, resp);
            return;
        }
        if ("view".equals(action)) {
            String id = Web.p(req, "id");
            Map<String, String> row = RiskDao.get(id);
            if (row == null || !ProjectDao.canView(row.get("project_id"), uid, all)) {
                redirect(req, resp, "/risk?action=list", "风险不存在或无权限");
                return;
            }
            req.setAttribute("row", row);
            req.setAttribute("tracks", RiskDao.tracks(id));
            req.getRequestDispatcher("/risk/view.jsp").forward(req, resp);
            return;
        }
        if ("stat".equals(action)) {
            List<Map<String, String>> rows = RiskDao.statTrend(uid, all);
            Set<String> months = new LinkedHashSet<String>();
            Map<String, Map<String, Long>> matrix = new LinkedHashMap<String, Map<String, Long>>();
            for (Map<String, String> r : rows) {
                String ym = r.get("ym");
                String lv = r.get("risk_level");
                long c = 0;
                try {
                    c = Long.parseLong(r.get("cnt"));
                } catch (Exception ignore) {
                }
                months.add(ym);
                Map<String, Long> m = matrix.get(ym);
                if (m == null) {
                    m = new LinkedHashMap<String, Long>();
                    matrix.put(ym, m);
                }
                m.put(lv, c);
            }
            req.setAttribute("months", new ArrayList<String>(months));
            req.setAttribute("levels", LEVELS);
            req.setAttribute("matrix", matrix);
            req.getRequestDispatcher("/risk/stat.jsp").forward(req, resp);
            return;
        }
        if ("importForm".equals(action)) {
            if (Web.isViewer(req)) {
                redirect(req, resp, "/risk?action=list", "查看者不能导入风险");
                return;
            }
            req.getRequestDispatcher("/risk/import.jsp").forward(req, resp);
            return;
        }
        if ("template".equals(action)) {
            XlsxUtil.download(resp, "风险登记册导入模板.xlsx", "风险导入模板", IMPORT_HEADERS,
                    new ArrayList<List<String>>());
            return;
        }

        String keyword = Web.p(req, "keyword");
        String projectId = Web.p(req, "projectId");
        String level = Web.p(req, "level");
        String ownerId = Web.p(req, "ownerId");
        String sort = Web.p(req, "sort");

        if ("export".equals(action) || "print".equals(action)) {
            List<Map<String, String>> rows = RiskDao.list(keyword, projectId, level, ownerId, sort, uid, all);
            if ("export".equals(action)) {
                export(resp, rows, req);
                return;
            }
            req.setAttribute("rows", rows);
            req.setAttribute("projects", ProjectDao.forSelect(uid, all));
            req.setAttribute("fProjectId", projectId);
            req.setAttribute("fLevel", level);
            req.getRequestDispatcher("/risk/print.jsp").forward(req, resp);
            return;
        }

        req.setAttribute("rows", RiskDao.list(keyword, projectId, level, ownerId, sort, uid, all));
        req.setAttribute("projects", ProjectDao.forSelect(uid, all));
        req.setAttribute("users", UserDao.activeUsers());
        req.setAttribute("fKeyword", keyword);
        req.setAttribute("fProjectId", projectId);
        req.setAttribute("fLevel", level);
        req.setAttribute("fOwnerId", ownerId);
        req.setAttribute("fSort", sort);
        req.getRequestDispatcher("/risk/list.jsp").forward(req, resp);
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
                redirect(req, resp, "/risk?action=list", "查看者不能保存风险");
                return;
            }
            String id = Web.p(req, "id");
            String ownerId = Web.p(req, "ownerId");
            String ownerName = "";
            if (Db.isId(ownerId)) {
                Map<String, String> u = Db.queryOne("select user_name from pm_user where id=" + ownerId);
                if (u != null) ownerName = u.get("user_name");
            }
            if (id.isEmpty()) {
                String projectId = Web.p(req, "projectId");
                String title = Web.p(req, "title");
                if (!Db.isId(projectId) || !ProjectDao.canView(projectId, uid, all)) {
                    redirect(req, resp, "/risk?action=addForm", "请选择有权限的项目");
                    return;
                }
                if (title.isEmpty()) {
                    redirect(req, resp, "/risk?action=addForm", "请填写风险标题");
                    return;
                }
                long newId = RiskDao.add(projectId, title, Web.p(req, "description"),
                        Web.p(req, "probability"), Web.p(req, "impact"), ownerId, ownerName,
                        Web.p(req, "measure"), uname, Web.ip(req));
                if (newId <= 0) {
                    redirect(req, resp, "/risk?action=addForm", "保存失败，请稍后重试");
                    return;
                }
                LogDao.write(uid, uname, "ADD", "risk:" + newId, "新增风险：" + title, Web.ip(req));
                redirect(req, resp, "/risk?action=view&id=" + newId, "风险已登记");
                return;
            }
            Map<String, String> row = RiskDao.get(id);
            if (row == null || !ProjectDao.canView(row.get("project_id"), uid, all)) {
                redirect(req, resp, "/risk?action=list", "风险不存在或无权限");
                return;
            }
            String error = RiskDao.update(id, Web.p(req, "title"), Web.p(req, "description"),
                    Web.p(req, "probability"), Web.p(req, "impact"), ownerId, ownerName,
                    Web.p(req, "measure"), Web.p(req, "status"), uname);
            if (error != null) {
                redirect(req, resp, "/risk?action=editForm&id=" + id, error);
                return;
            }
            LogDao.write(uid, uname, "UPDATE", "risk:" + id, "修改风险", Web.ip(req));
            redirect(req, resp, "/risk?action=view&id=" + id, "风险已更新");
            return;
        }

        if ("track".equals(action)) {
            String id = Web.p(req, "id");
            Map<String, String> row = RiskDao.get(id);
            if (row == null || !ProjectDao.canView(row.get("project_id"), uid, all)) {
                redirect(req, resp, "/risk?action=list", "风险不存在或无权限");
                return;
            }
            if (Web.isViewer(req)) {
                redirect(req, resp, "/risk?action=view&id=" + id, "查看者不能添加跟踪记录");
                return;
            }
            String content = Web.p(req, "content");
            if (content.isEmpty()) {
                redirect(req, resp, "/risk?action=view&id=" + id, "请填写跟踪内容");
                return;
            }
            RiskDao.addTrack(id, content, uname);
            LogDao.write(uid, uname, "ADD", "risk:" + id, "添加风险跟踪记录", Web.ip(req));
            redirect(req, resp, "/risk?action=view&id=" + id, "跟踪记录已添加");
            return;
        }

        if ("delete".equals(action)) {
            String id = Web.p(req, "id");
            Map<String, String> row = RiskDao.get(id);
            if (row == null || !ProjectDao.canView(row.get("project_id"), uid, all)) {
                redirect(req, resp, "/risk?action=list", "风险不存在或无权限");
                return;
            }
            if (Web.isViewer(req)) {
                redirect(req, resp, "/risk?action=view&id=" + id, "查看者不能删除风险");
                return;
            }
            String error = RiskDao.delete(id, uname);
            if (error != null) {
                redirect(req, resp, "/risk?action=view&id=" + id, error);
                return;
            }
            LogDao.write(uid, uname, "DELETE", "risk:" + id, "删除已关闭风险", Web.ip(req));
            redirect(req, resp, "/risk?action=list", "风险已删除");
            return;
        }

        if ("import".equals(action)) {
            if (Web.isViewer(req)) {
                redirect(req, resp, "/risk?action=list", "查看者不能导入风险");
                return;
            }
            importRisks(req, resp);
            return;
        }

        resp.sendRedirect(req.getContextPath() + "/risk?action=list");
    }

    private void export(HttpServletResponse resp, List<Map<String, String>> rows,
                        HttpServletRequest req) throws IOException {
        List<List<String>> data = new ArrayList<List<String>>();
        for (Map<String, String> r : rows) {
            List<String> line = new ArrayList<String>();
            line.add(r.get("risk_no"));
            line.add((r.get("project_no") == null ? "" : r.get("project_no")) + " "
                    + (r.get("project_name") == null ? "" : r.get("project_name")));
            line.add(r.get("title"));
            line.add(r.get("description"));
            line.add(r.get("probability"));
            line.add(r.get("impact"));
            line.add(RiskDao.levelText(r.get("risk_level")));
            line.add(r.get("owner"));
            line.add(r.get("measure"));
            line.add(RiskDao.statusText(r.get("status")));
            line.add(r.get("create_time"));
            data.add(line);
        }
        XlsxUtil.download(resp, "风险台账-" + Db.today() + ".xlsx", "风险台账", EXPORT_HEADERS, data);
        LogDao.write(Web.uid(req), Web.uname(req), "EXPORT", "risk:list",
                "导出风险台账 " + rows.size() + " 条", Web.ip(req));
    }

    private void importRisks(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        Part part = null;
        try {
            part = req.getPart("file");
        } catch (Exception e) {
            redirect(req, resp, "/risk?action=importForm", "表单解析失败，请确认选择了 .xlsx 文件");
            return;
        }
        if (part == null || part.getSize() == 0) {
            redirect(req, resp, "/risk?action=importForm", "请选择要导入的 .xlsx 文件");
            return;
        }
        String fileName = part.getSubmittedFileName() == null ? "" : part.getSubmittedFileName();
        if (!fileName.toLowerCase().endsWith(".xlsx")) {
            redirect(req, resp, "/risk?action=importForm", "只支持 .xlsx 文件，请先下载导入模板");
            return;
        }
        List<List<String>> sheet;
        try (InputStream in = part.getInputStream()) {
            sheet = XlsxReader.read(in);
        } catch (Exception e) {
            redirect(req, resp, "/risk?action=importForm", "文件解析失败：" + e.getMessage());
            return;
        }
        if (sheet.isEmpty() || sheet.get(0).size() < 2) {
            redirect(req, resp, "/risk?action=importForm", "模板不正确，请使用下载的导入模板");
            return;
        }
        if (!cell(sheet.get(0), 0).contains("项目编号") || !cell(sheet.get(0), 1).contains("风险标题")) {
            redirect(req, resp, "/risk?action=importForm", "模板表头不正确，前两列应为项目编号、风险标题");
            return;
        }
        int dataRows = 0;
        for (int i = 1; i < sheet.size(); i++) {
            if (!blank(sheet.get(i))) dataRows++;
        }
        if (dataRows == 0) {
            redirect(req, resp, "/risk?action=importForm", "模板中没有可导入的数据行");
            return;
        }
        if (dataRows > 500) {
            redirect(req, resp, "/risk?action=importForm", "单次最多导入 500 行");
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
            String error = RiskDao.importRow(cell(r, 0), cell(r, 1), cell(r, 2), cell(r, 3),
                    cell(r, 4), cell(r, 5), cell(r, 6), uid, all);
            if (error == null) {
                success++;
            } else {
                fail++;
                if (errors.size() < 3) errors.add("第 " + (i + 1) + " 行：" + error);
            }
        }
        LogDao.write(uid, uname, "IMPORT", "risk:batch",
                "导入风险登记册 " + fileName + "：成功 " + success + " 条，失败 " + fail + " 条", Web.ip(req));
        String msg = "导入完成：成功 " + success + " 条，失败 " + fail + " 条";
        if (!errors.isEmpty()) msg += "（" + String.join("；", errors) + "）";
        redirect(req, resp, "/risk?action=list", msg);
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
