package pm.web;

import pm.dao.InitiationDao;
import pm.dao.LogDao;
import pm.util.UploadUtil;
import jakarta.servlet.ServletException;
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
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

// PM-124~127 项目立项：/initiation?action=list|addForm|view|print|stat|attach
public class InitiationServlet extends HttpServlet {

    private static final String[] TYPES = {"RND", "BUILD", "SERVICE", "OTHER"};

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        req.setCharacterEncoding("UTF-8");
        String action = Web.p(req, "action");
        if (action.isEmpty()) {
            action = "list";
        }
        if ("addForm".equals(action)) {
            req.getRequestDispatcher("/initiation/form.jsp").forward(req, resp);
            return;
        }
        if ("view".equals(action) || "print".equals(action)) {
            String id = Web.p(req, "id");
            Map<String, String> row = InitiationDao.get(id);
            if (row == null) {
                redirect(req, resp, "/initiation?action=list", "立项申请不存在");
                return;
            }
            req.setAttribute("row", row);
            req.setAttribute("approvals", InitiationDao.approvals(id));
            req.setAttribute("canApprove", Boolean.valueOf(Web.isPm(req) && "PENDING".equals(row.get("status"))));
            if ("print".equals(action)) {
                req.setAttribute("printTime", new SimpleDateFormat("yyyy-MM-dd HH:mm").format(new Date()));
                req.setAttribute("printer", Web.uname(req));
                req.getRequestDispatcher("/initiation/print.jsp").forward(req, resp);
                return;
            }
            req.getRequestDispatcher("/initiation/view.jsp").forward(req, resp);
            return;
        }
        if ("stat".equals(action)) {
            List<Map<String, String>> rows = InitiationDao.statByTypeAndYear();
            Set<String> yearSet = new LinkedHashSet<String>();
            Map<String, Map<String, Long>> matrix = new LinkedHashMap<String, Map<String, Long>>();
            for (Map<String, String> r : rows) {
                String yr = r.get("yr");
                String t = r.get("project_type");
                long c = 0;
                try {
                    c = Long.parseLong(r.get("cnt"));
                } catch (Exception ignore) {
                }
                yearSet.add(yr);
                Map<String, Long> m = matrix.get(yr);
                if (m == null) {
                    m = new LinkedHashMap<String, Long>();
                    matrix.put(yr, m);
                }
                m.put(t, c);
            }
            req.setAttribute("years", new ArrayList<String>(yearSet));
            req.setAttribute("types", TYPES);
            req.setAttribute("matrix", matrix);
            req.setAttribute("rows", rows);
            req.getRequestDispatcher("/initiation/stat.jsp").forward(req, resp);
            return;
        }
        if ("attach".equals(action)) {
            attach(req, resp);
            return;
        }

        String keyword = Web.p(req, "keyword");
        String type = Web.p(req, "type");
        String status = Web.p(req, "status");
        String year = Web.p(req, "year");
        req.setAttribute("rows", InitiationDao.list(keyword, type, status, year));
        req.setAttribute("fKeyword", keyword);
        req.setAttribute("fType", type);
        req.setAttribute("fStatus", status);
        req.setAttribute("fYear", year);
        req.getRequestDispatcher("/initiation/list.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        req.setCharacterEncoding("UTF-8");
        String action = Web.p(req, "action");
        String uid = Web.uid(req);
        String uname = Web.uname(req);

        if ("approve".equals(action)) {
            if (!Web.isPm(req)) {
                redirect(req, resp, "/initiation?action=view&id=" + Web.p(req, "id"), "没有审批权限");
                return;
            }
            String id = Web.p(req, "id");
            String decision = Web.p(req, "decision");
            String error = InitiationDao.approve(id, decision, Web.p(req, "opinion"), uid, uname);
            if (error != null) {
                redirect(req, resp, "/initiation?action=view&id=" + id, error);
                return;
            }
            LogDao.write(uid, uname, "APPROVE", "initiation:" + id,
                    "立项审批：" + InitiationDao.statusText(decision), Web.ip(req));
            redirect(req, resp, "/initiation?action=view&id=" + id, "审批已提交");
            return;
        }

        if ("save".equals(action)) {
            String title = Web.p(req, "title");
            String budget = Web.p(req, "budget");
            if (title.isEmpty()) {
                redirect(req, resp, "/initiation?action=addForm", "请填写申请标题");
                return;
            }
            if (!budget.isEmpty() && !budget.matches("\\d{1,12}(\\.\\d{1,2})?")) {
                redirect(req, resp, "/initiation?action=addForm", "预算必须是非负数字，最多两位小数");
                return;
            }
            String attachName = "";
            String attachPath = "";
            try {
                Part part = req.getPart("file");
                String[] saved = UploadUtil.save(part, "initiation");
                if (saved != null) {
                    attachName = saved[0];
                    attachPath = saved[1];
                }
            } catch (IllegalArgumentException e) {
                redirect(req, resp, "/initiation?action=addForm", e.getMessage());
                return;
            }
            long id = InitiationDao.add(title, Web.p(req, "projectType"), budget,
                    Web.p(req, "dept"), Web.p(req, "reason"), attachName, attachPath, uid, uname);
            if (id <= 0) {
                redirect(req, resp, "/initiation?action=addForm", "保存失败，请稍后重试");
                return;
            }
            LogDao.write(uid, uname, "ADD", "initiation:" + id, "新建立项申请：" + title, Web.ip(req));
            redirect(req, resp, "/initiation?action=view&id=" + id, "立项申请已提交");
            return;
        }

        resp.sendRedirect(req.getContextPath() + "/initiation?action=list");
    }

    private void attach(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Map<String, String> row = InitiationDao.get(Web.p(req, "id"));
        if (row == null || row.get("attach_path") == null || row.get("attach_path").isEmpty()) {
            resp.sendError(404);
            return;
        }
        File file = UploadUtil.resolve(row.get("attach_path"));
        if (file == null || !file.isFile()) {
            resp.sendError(404);
            return;
        }
        String name = row.get("attach_name") == null ? "attachment" : row.get("attach_name");
        resp.setContentType("application/octet-stream");
        resp.setHeader("Content-Disposition", "attachment; filename*=UTF-8''"
                + URLEncoder.encode(name, "UTF-8").replace("+", "%20"));
        resp.setContentLengthLong(file.length());
        try (InputStream in = new FileInputStream(file); OutputStream out = resp.getOutputStream()) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
            }
        }
    }

    private void redirect(HttpServletRequest req, HttpServletResponse resp,
                          String path, String msg) throws IOException {
        String sep = path.contains("?") ? "&" : "?";
        resp.sendRedirect(req.getContextPath() + path + sep + "msg=" + URLEncoder.encode(msg, "UTF-8"));
    }
}
