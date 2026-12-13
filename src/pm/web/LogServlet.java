package pm.web;

import pm.dao.Db;
import pm.dao.LogDao;
import pm.util.XlsxUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

// 操作日志（管理员/项目经理）：/log?action=list|export
// 支持按动作、结果、操作人、时间范围、关键词筛选，并导出 Excel
public class LogServlet extends HttpServlet {

    private static final int PAGE_SIZE = 20;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        if (!(Web.isAdmin(req) || "PM".equals(Web.role(req)))) {
            resp.sendRedirect(req.getContextPath() + "/home/index.jsp?msg="
                    + Web.enc("没有查看日志的权限"));
            return;
        }
        String action = Web.p(req, "action");
        if (!action.isEmpty() && !"list".equals(action) && !"export".equals(action)) {
            resp.sendRedirect(req.getContextPath() + "/log?action=list");
            return;
        }
        try {
            if ("export".equals(action)) {
                export(req, resp);
                return;
            }
            list(req, resp);
        } catch (Exception e) {
            throw new ServletException(e);
        }
    }

    private void list(HttpServletRequest req, HttpServletResponse resp) throws Exception {
        String actionFilter = Web.p(req, "fAction");
        String result = Web.p(req, "fResult");
        String user = Web.p(req, "fUser");
        String keyword = Web.p(req, "keyword");
        String from = Web.p(req, "from");
        String to = Web.p(req, "to");
        int page = Math.max(1, Web.i(req, "page", 1));

        long total = LogDao.count(actionFilter, result, user, keyword, from, to);
        int pages = (int) Math.ceil(total / (double) PAGE_SIZE);
        if (pages < 1) {
            pages = 1;
        }
        if (page > pages) {
            page = pages;
        }
        List<Map<String, String>> rows = LogDao.list(actionFilter, result, user, keyword,
                from, to, page, PAGE_SIZE);

        req.setAttribute("rows", rows);
        req.setAttribute("total", total);
        req.setAttribute("page", page);
        req.setAttribute("pages", pages);
        req.setAttribute("fAction", actionFilter);
        req.setAttribute("fResult", result);
        req.setAttribute("fUser", user);
        req.setAttribute("fKeyword", keyword);
        req.setAttribute("fFrom", from);
        req.setAttribute("fTo", to);
        req.getRequestDispatcher("/log/list.jsp").forward(req, resp);
    }

    private void export(HttpServletRequest req, HttpServletResponse resp) throws Exception {
        String actionFilter = Web.p(req, "fAction");
        String result = Web.p(req, "fResult");
        String user = Web.p(req, "fUser");
        String keyword = Web.p(req, "keyword");
        String from = Web.p(req, "from");
        String to = Web.p(req, "to");

        List<Map<String, String>> rows = LogDao.listAll(actionFilter, result, user, keyword,
                from, to, 5000);

        List<String> headers = Arrays.asList("时间", "操作人", "动作", "结果", "对象", "说明", "IP");
        List<List<String>> data = new ArrayList<List<String>>();
        for (Map<String, String> r : rows) {
            List<String> line = new ArrayList<String>();
            line.add(r.get("create_time"));
            line.add(r.get("user_name"));
            line.add(LogDao.actionText(r.get("action")));
            line.add("FAILED".equals(r.get("result")) ? "失败" : "成功");
            line.add(r.get("target"));
            line.add(r.get("detail"));
            line.add(r.get("ip"));
            data.add(line);
        }

        XlsxUtil.download(resp, "操作日志-" + Db.today() + ".xlsx", "操作日志", headers, data);
        LogDao.write(Web.uid(req), Web.uname(req), "EXPORT", "log:list",
                "导出操作日志 " + rows.size() + " 条", Web.ip(req));
    }
}
