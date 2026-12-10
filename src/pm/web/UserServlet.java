package pm.web;

import pm.dao.LogDao;
import pm.dao.UserDao;
import pm.dao.UserReportDao;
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
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// 用户管理（仅系统管理员）：/user?action=list|addForm|editForm|save|toggle|delete
// 另含 PM-099：importForm|template|import|export|print|stat
public class UserServlet extends HttpServlet {

    private static final int MAX_IMPORT_ROWS = 500;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        if (!Web.isAdmin(req)) {
            deny(req, resp);
            return;
        }
        String action = Web.p(req, "action");
        if (action.isEmpty()) {
            action = "list";
        }
        try {
            if ("addForm".equals(action)) {
                req.getRequestDispatcher("/user/form.jsp").forward(req, resp);
            } else if ("editForm".equals(action)) {
                Map<String, String> row = UserDao.get(Web.p(req, "id"));
                if (row == null) {
                    redirect(req, resp, "/user?action=list", "用户不存在");
                    return;
                }
                req.setAttribute("row", row);
                req.getRequestDispatcher("/user/form.jsp").forward(req, resp);
            } else if ("importForm".equals(action)) {
                req.getRequestDispatcher("/user/import.jsp").forward(req, resp);
            } else if ("template".equals(action)) {
                template(resp);
            } else if ("export".equals(action)) {
                export(req, resp);
            } else if ("print".equals(action)) {
                print(req, resp);
            } else if ("stat".equals(action)) {
                stat(req, resp);
            } else {
                String keyword = Web.p(req, "keyword");
                req.setAttribute("rows", UserDao.list(keyword));
                req.setAttribute("fKeyword", keyword);
                req.getRequestDispatcher("/user/list.jsp").forward(req, resp);
            }
        } catch (Exception e) {
            throw new ServletException(e);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        req.setCharacterEncoding("UTF-8");
        if (!Web.isAdmin(req)) {
            deny(req, resp);
            return;
        }
        String action = Web.p(req, "action");
        String id = Web.p(req, "id");

        if ("save".equals(action)) {
            Map<String, String> p = new HashMap<String, String>();
            p.put("loginId", Web.p(req, "loginId"));
            p.put("userName", Web.p(req, "userName"));
            p.put("roleCode", Web.p(req, "roleCode"));
            p.put("deptName", Web.p(req, "deptName"));
            p.put("phone", Web.p(req, "phone"));
            p.put("email", Web.p(req, "email"));
            p.put("password", Web.p(req, "password"));
            p.put("creator", Web.uname(req));
            String error = UserDao.save(id, p);
            if (error != null) {
                redirect(req, resp, "/user?action=list", error);
                return;
            }
            LogDao.write(Web.uid(req), Web.uname(req), id.isEmpty() ? "ADD" : "UPDATE",
                    "user:" + id, "保存用户：" + p.get("userName"), Web.ip(req));
            redirect(req, resp, "/user?action=list", "保存成功");
        } else if ("toggle".equals(action)) {
            if (id.equals(Web.uid(req))) {
                redirect(req, resp, "/user?action=list", "不能停用当前登录账号");
                return;
            }
            UserDao.toggle(id);
            LogDao.write(Web.uid(req), Web.uname(req), "UPDATE", "user:" + id, "启用/停用", Web.ip(req));
            redirect(req, resp, "/user?action=list", "状态已切换");
        } else if ("delete".equals(action)) {
            if (id.equals(Web.uid(req))) {
                redirect(req, resp, "/user?action=list", "不能删除当前登录账号");
                return;
            }
            String error = UserDao.delete(id);
            if (error != null) {
                redirect(req, resp, "/user?action=list", error);
                return;
            }
            LogDao.write(Web.uid(req), Web.uname(req), "DELETE", "user:" + id, "删除用户", Web.ip(req));
            redirect(req, resp, "/user?action=list", "已删除");
        } else if ("import".equals(action)) {
            try {
                importUsers(req, resp);
            } catch (Exception e) {
                throw new ServletException(e);
            }
        } else {
            resp.sendRedirect(req.getContextPath() + "/user?action=list");
        }
    }

    // ---------------- PM-099：导出 ----------------

    private void export(HttpServletRequest req, HttpServletResponse resp) throws Exception {
        String keyword = Web.p(req, "keyword");
        List<Map<String, String>> rows = UserDao.list(keyword);

        List<String> headers = Arrays.asList("姓名", "账号", "角色", "部门", "状态", "创建时间");
        List<List<String>> data = new ArrayList<List<String>>();
        for (Map<String, String> u : rows) {
            List<String> line = new ArrayList<String>();
            line.add(u.get("user_name"));
            line.add(u.get("login_id"));
            line.add(roleText(u.get("role_code")));
            line.add(u.get("dept_name"));
            line.add("NORMAL".equals(u.get("status")) ? "正常" : "停用");
            line.add(u.get("create_time"));
            data.add(line);
        }

        XlsxUtil.download(resp, "用户清单-" + pm.dao.Db.today() + ".xlsx", "用户清单", headers, data);
        LogDao.write(Web.uid(req), Web.uname(req), "EXPORT", "user:list",
                "导出用户清单 " + rows.size() + " 条", Web.ip(req));
    }

    // ---------------- PM-099：打印 ----------------

    private void print(HttpServletRequest req, HttpServletResponse resp) throws Exception {
        String keyword = Web.p(req, "keyword");
        List<Map<String, String>> rows = UserDao.list(keyword);
        req.setAttribute("rows", rows);
        req.setAttribute("fKeyword", keyword);
        req.setAttribute("printTime", pm.dao.Db.now());
        req.setAttribute("printer", Web.uname(req));
        req.getRequestDispatcher("/user/print.jsp").forward(req, resp);
    }

    // ---------------- PM-099：按角色/部门统计 ----------------

    private void stat(HttpServletRequest req, HttpServletResponse resp) throws Exception {
        req.setAttribute("total", UserReportDao.total());
        req.setAttribute("normal", UserReportDao.total("NORMAL"));
        req.setAttribute("disabled", UserReportDao.total("DISABLED"));
        req.setAttribute("roles", UserReportDao.byRole());
        req.setAttribute("depts", UserReportDao.byDept());
        req.getRequestDispatcher("/user/stat.jsp").forward(req, resp);
    }

    // ---------------- PM-099：导入模板与导入 ----------------

    private void template(HttpServletResponse resp) throws Exception {
        List<String> headers = Arrays.asList("登录账号", "姓名", "角色", "部门", "手机", "邮箱", "初始密码");
        XlsxUtil.download(resp, "用户导入模板.xlsx", "用户导入模板", headers,
                new ArrayList<List<String>>());
    }

    private void importUsers(HttpServletRequest req, HttpServletResponse resp) throws Exception {
        List<Map<String, String>> fails = new ArrayList<Map<String, String>>();
        int total = 0;
        int success = 0;
        String error = "";
        String fileName = "";

        Part part = null;
        try {
            part = req.getPart("file");
        } catch (Exception e) {
            error = "表单解析失败，请确认选择了 .xlsx 文件";
        }
        if (error.isEmpty()) {
            if (part == null || part.getSize() == 0) {
                error = "请选择要导入的 .xlsx 文件";
            } else {
                fileName = part.getSubmittedFileName() == null ? "" : part.getSubmittedFileName();
                if (!fileName.toLowerCase().endsWith(".xlsx")) {
                    error = "只支持 .xlsx 文件，请先下载模板";
                } else if (part.getSize() > 5L * 1024 * 1024) {
                    error = "导入文件不能超过 5MB";
                }
            }
        }

        if (error.isEmpty()) {
            try (InputStream in = part.getInputStream()) {
                List<List<String>> sheet = XlsxReader.read(in);
                if (sheet.size() > MAX_IMPORT_ROWS + 1) {
                    error = "单次最多导入 " + MAX_IMPORT_ROWS + " 行";
                } else {
                    for (int i = 1; i < sheet.size(); i++) {
                        List<String> row = sheet.get(i);
                        if (blank(row)) {
                            continue;
                        }
                        total++;
                        String loginId = cell(row, 0);
                        String userName = cell(row, 1);
                        String role = roleCode(cell(row, 2));
                        String dept = cell(row, 3);
                        String phone = cell(row, 4);
                        String email = cell(row, 5);
                        String password = cell(row, 6);
                        if (password.isEmpty()) {
                            password = "123456";
                        }

                        String reason = "";
                        if (loginId.isEmpty()) {
                            reason = "登录账号为空";
                        } else if (userName.isEmpty()) {
                            reason = "姓名为空";
                        } else if (role.isEmpty()) {
                            reason = "角色无法识别（应为 系统管理员/项目经理/项目成员/查看者）";
                        }

                        if (reason.isEmpty()) {
                            Map<String, String> p = new HashMap<String, String>();
                            p.put("loginId", loginId);
                            p.put("userName", userName);
                            p.put("roleCode", role);
                            p.put("deptName", dept);
                            p.put("phone", phone);
                            p.put("email", email);
                            p.put("password", password);
                            p.put("creator", Web.uname(req));
                            reason = UserDao.save("", p);
                        }

                        if (reason == null) {
                            success++;
                        } else {
                            Map<String, String> f = new LinkedHashMap<String, String>();
                            f.put("row", String.valueOf(i + 1));
                            f.put("loginId", loginId);
                            f.put("reason", reason);
                            fails.add(f);
                        }
                    }
                }
            } catch (Exception e) {
                error = "文件解析失败：" + e.getMessage();
            }
        }

        if (error.isEmpty()) {
            LogDao.write(Web.uid(req), Web.uname(req), "IMPORT", "user:batch",
                    "批量导入用户：成功 " + success + " 行，失败 " + fails.size() + " 行", Web.ip(req));
        }

        req.setAttribute("total", total);
        req.setAttribute("success", success);
        req.setAttribute("fails", fails);
        req.setAttribute("error", error);
        req.setAttribute("fileName", fileName);
        req.getRequestDispatcher("/user/import.jsp").forward(req, resp);
    }

    private static boolean blank(List<String> row) {
        for (String v : row) {
            if (v != null && !v.trim().isEmpty()) {
                return false;
            }
        }
        return true;
    }

    private static String cell(List<String> row, int index) {
        if (row == null || index >= row.size() || row.get(index) == null) {
            return "";
        }
        return row.get(index).trim();
    }

    private static String roleCode(String text) {
        String v = text == null ? "" : text.trim();
        if ("ADMIN".equalsIgnoreCase(v) || "系统管理员".equals(v) || "管理员".equals(v)) {
            return "ADMIN";
        }
        if ("PM".equalsIgnoreCase(v) || "项目经理".equals(v)) {
            return "PM";
        }
        if ("MEMBER".equalsIgnoreCase(v) || "项目成员".equals(v) || "成员".equals(v)) {
            return "MEMBER";
        }
        if ("VIEWER".equalsIgnoreCase(v) || "查看者".equals(v)) {
            return "VIEWER";
        }
        return "";
    }

    private static String roleText(String code) {
        if ("ADMIN".equals(code)) {
            return "系统管理员";
        }
        if ("PM".equals(code)) {
            return "项目经理";
        }
        if ("VIEWER".equals(code)) {
            return "查看者";
        }
        return "项目成员";
    }

    private void deny(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        resp.sendRedirect(req.getContextPath() + "/home/index.jsp?msg="
                + URLEncoder.encode("只有系统管理员可以管理用户", "UTF-8"));
    }

    private void redirect(HttpServletRequest req, HttpServletResponse resp,
                          String path, String msg) throws IOException {
        String sep = path.contains("?") ? "&" : "?";
        resp.sendRedirect(req.getContextPath() + path + sep + "msg=" + URLEncoder.encode(msg, "UTF-8"));
    }
}
