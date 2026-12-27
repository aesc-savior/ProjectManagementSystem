package pm.web;

import pm.dao.Db;
import pm.dao.LogDao;
import pm.dao.MemberDao;
import pm.dao.ProjectDao;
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
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Map;

// PM-232~236 成员与角色：/member?action=list|editForm|stat|print|export|importForm|template
public class MemberServlet extends HttpServlet {

    private static final List<String> EXPORT_HEADERS = Arrays.asList(
            "项目编号", "项目名称", "姓名", "账号", "部门", "项目角色", "投入比例(%)", "加入日期");

    private static final List<String> IMPORT_HEADERS = Arrays.asList(
            "项目编号", "账号", "项目角色", "投入比例(%)");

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

        if ("editForm".equals(action)) {
            Map<String, String> row = MemberDao.get(Web.p(req, "id"));
            if (row == null) {
                redirect(req, resp, "/member?action=list", "成员记录不存在");
                return;
            }
            req.setAttribute("row", row);
            req.getRequestDispatcher("/member/edit.jsp").forward(req, resp);
            return;
        }
        if ("stat".equals(action)) {
            List<Map<String, String>> stats = MemberDao.statsByRole(uid, all);
            long people = 0;
            double hours = 0;
            for (Map<String, String> s : stats) {
                try {
                    people += Long.parseLong(s.get("cnt"));
                    hours += Double.parseDouble(s.get("hours"));
                } catch (Exception ignore) {
                }
            }
            req.setAttribute("rows", stats);
            req.setAttribute("people", Long.valueOf(people));
            req.setAttribute("hours", Double.valueOf(hours));
            req.getRequestDispatcher("/member/stat.jsp").forward(req, resp);
            return;
        }
        if ("importForm".equals(action)) {
            req.getRequestDispatcher("/member/import.jsp").forward(req, resp);
            return;
        }
        if ("template".equals(action)) {
            XlsxUtil.download(resp, "成员名单导入模板.xlsx", "成员导入模板", IMPORT_HEADERS,
                    new ArrayList<List<String>>());
            return;
        }

        String projectId = Web.p(req, "projectId");
        String role = Web.p(req, "role");
        String keyword = Web.p(req, "keyword");

        if ("export".equals(action) || "print".equals(action)) {
            List<Map<String, String>> rows = MemberDao.list(projectId, role, keyword, uid, all);
            if ("export".equals(action)) {
                export(resp, rows, uid, req);
                return;
            }
            req.setAttribute("rows", rows);
            req.setAttribute("printTime", new SimpleDateFormat("yyyy-MM-dd HH:mm").format(new Date()));
            req.setAttribute("printer", Web.uname(req));
            req.getRequestDispatcher("/member/print.jsp").forward(req, resp);
            return;
        }

        req.setAttribute("rows", MemberDao.list(projectId, role, keyword, uid, all));
        req.setAttribute("projects", ProjectDao.forSelect(uid, all));
        req.setAttribute("fProjectId", projectId);
        req.setAttribute("fRole", role);
        req.setAttribute("fKeyword", keyword);
        req.getRequestDispatcher("/member/list.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        req.setCharacterEncoding("UTF-8");
        String action = Web.p(req, "action");
        String uid = Web.uid(req);
        String uname = Web.uname(req);

        if ("save".equals(action)) {
            String id = Web.p(req, "id");
            String error = MemberDao.update(id, Web.p(req, "role"), Web.p(req, "allocation"));
            if (error != null) {
                redirect(req, resp, "/member?action=editForm&id=" + id, error);
                return;
            }
            LogDao.write(uid, uname, "UPDATE", "member:" + id,
                    "修改成员角色为 " + MemberDao.roleText(Web.p(req, "role"))
                            + "，投入比例 " + Web.p(req, "allocation") + "%", Web.ip(req));
            redirect(req, resp, "/member?action=list", "成员信息已更新");
            return;
        }

        if ("import".equals(action)) {
            if (Web.isViewer(req)) {
                redirect(req, resp, "/member?action=list", "查看者不能导入成员名单");
                return;
            }
            importMembers(req, resp);
            return;
        }

        resp.sendRedirect(req.getContextPath() + "/member?action=list");
    }

    private void export(HttpServletResponse resp, List<Map<String, String>> rows,
                        String uid, HttpServletRequest req) throws IOException {
        List<List<String>> data = new ArrayList<List<String>>();
        for (Map<String, String> r : rows) {
            List<String> line = new ArrayList<String>();
            line.add(r.get("project_no"));
            line.add(r.get("project_name"));
            line.add(r.get("user_name"));
            line.add(r.get("login_id"));
            line.add(r.get("dept_name"));
            line.add(MemberDao.roleText(r.get("role_code")));
            line.add(r.get("allocation"));
            line.add(r.get("join_date"));
            data.add(line);
        }
        XlsxUtil.download(resp, "项目成员花名册-" + Db.today() + ".xlsx", "成员花名册", EXPORT_HEADERS, data);
        LogDao.write(uid, Web.uname(req), "EXPORT", "member:list",
                "导出项目成员花名册 " + rows.size() + " 条", Web.ip(req));
    }

    private void importMembers(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        String fileName = "";
        Part part = null;
        try {
            part = req.getPart("file");
        } catch (Exception e) {
            redirect(req, resp, "/member?action=importForm", "表单解析失败，请确认选择了 .xlsx 文件");
            return;
        }
        if (part == null || part.getSize() == 0) {
            redirect(req, resp, "/member?action=importForm", "请选择要导入的 .xlsx 文件");
            return;
        }
        fileName = part.getSubmittedFileName() == null ? "" : part.getSubmittedFileName();
        if (!fileName.toLowerCase().endsWith(".xlsx")) {
            redirect(req, resp, "/member?action=importForm", "只支持 .xlsx 文件，请先下载导入模板");
            return;
        }
        if (part.getSize() > 5L * 1024 * 1024) {
            redirect(req, resp, "/member?action=importForm", "导入文件不能超过 5MB");
            return;
        }

        List<List<String>> sheet;
        try (InputStream in = part.getInputStream()) {
            sheet = XlsxReader.read(in);
        } catch (Exception e) {
            redirect(req, resp, "/member?action=importForm", "文件解析失败：" + e.getMessage());
            return;
        }
        if (sheet.isEmpty() || sheet.get(0).size() < 2) {
            redirect(req, resp, "/member?action=importForm", "模板不正确，请使用下载的导入模板");
            return;
        }
        String h0 = sheet.get(0).get(0) == null ? "" : sheet.get(0).get(0).trim();
        String h1 = sheet.get(0).get(1) == null ? "" : sheet.get(0).get(1).trim();
        if (!h0.contains("项目编号") || !h1.contains("账号")) {
            redirect(req, resp, "/member?action=importForm", "模板表头不正确，第一列应为项目编号、第二列应为账号");
            return;
        }
        int dataRows = 0;
        for (int i = 1; i < sheet.size(); i++) {
            if (!blank(sheet.get(i))) {
                dataRows++;
            }
        }
        if (dataRows == 0) {
            redirect(req, resp, "/member?action=importForm", "模板中没有可导入的数据行");
            return;
        }
        if (dataRows > 500) {
            redirect(req, resp, "/member?action=importForm", "单次最多导入 500 行");
            return;
        }

        String uid = Web.uid(req);
        String uname = Web.uname(req);
        boolean all = Web.isAdmin(req);
        int success = 0;
        int fail = 0;
        List<String> errors = new ArrayList<String>();
        for (int i = 1; i < sheet.size(); i++) {
            List<String> r = sheet.get(i);
            if (blank(r)) {
                continue;
            }
            String projectNo = cell(r, 0);
            String loginId = cell(r, 1);
            String role = cell(r, 2);
            String alloc = cell(r, 3);
            String error = MemberDao.importRow(projectNo, loginId, role, alloc, uid, all);
            if (error == null) {
                success++;
            } else {
                fail++;
                if (errors.size() < 3) {
                    errors.add("第 " + (i + 1) + " 行：" + error);
                }
            }
        }
        LogDao.write(uid, uname, "IMPORT", "member:batch",
                "导入成员名单 " + fileName + "：成功 " + success + " 条，失败 " + fail + " 条", Web.ip(req));
        String msg = "导入完成：成功 " + success + " 条，失败 " + fail + " 条";
        if (!errors.isEmpty()) {
            msg += "（" + String.join("；", errors) + "）";
        }
        redirect(req, resp, "/member?action=list", msg);
    }

    private String cell(List<String> row, int idx) {
        if (row == null || idx >= row.size() || row.get(idx) == null) {
            return "";
        }
        return row.get(idx).trim();
    }

    private boolean blank(List<String> row) {
        if (row == null) {
            return true;
        }
        for (String s : row) {
            if (s != null && !s.trim().isEmpty()) {
                return false;
            }
        }
        return true;
    }

    private void redirect(HttpServletRequest req, HttpServletResponse resp,
                          String path, String msg) throws IOException {
        String sep = path.contains("?") ? "&" : "?";
        resp.sendRedirect(req.getContextPath() + path + sep + "msg=" + URLEncoder.encode(msg, "UTF-8"));
    }
}
