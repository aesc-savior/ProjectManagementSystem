package pm.web;

import pm.dao.Db;
import pm.dao.LogDao;
import pm.dao.MeetingDao;
import pm.dao.NoticeDao;
import pm.dao.ProjectDao;
import pm.dao.UserDao;
import pm.util.XlsxUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

// 公告：GET /notice?action=list|view|addForm|editForm|print|export
//      POST /notice?action=save|update|delete
public class NoticeServlet extends HttpServlet {

    private static final int PAGE_SIZE = 10;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        req.setCharacterEncoding("UTF-8");
        String action = Web.p(req, "action");
        if (action.isEmpty()) {
            action = "list";
        }
        try {
            if ("view".equals(action)) {
                view(req, resp);
            } else if ("addForm".equals(action)) {
                addForm(req, resp);
            } else if ("editForm".equals(action)) {
                editForm(req, resp);
            } else if ("print".equals(action)) {
                print(req, resp);
            } else if ("export".equals(action)) {
                export(req, resp);
            } else {
                list(req, resp);
            }
        } catch (Exception e) {
            throw new ServletException(e);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        req.setCharacterEncoding("UTF-8");
        String action = Web.p(req, "action");
        try {
            if ("save".equals(action)) {
                save(req, resp);
            } else if ("update".equals(action)) {
                update(req, resp);
            } else if ("delete".equals(action)) {
                delete(req, resp);
            } else {
                redirect(req, resp, "/notice?action=list", "不支持的操作");
            }
        } catch (Exception e) {
            throw new ServletException(e);
        }
    }

    // ---------------- 列表（PM-051：按标题/范围/时间/状态查询并排序，分页） ----------------

    private void list(HttpServletRequest req, HttpServletResponse resp) throws Exception {
        String keyword = Web.p(req, "keyword");
        String projectId = Web.p(req, "projectId");
        String scope = Web.p(req, "scope");
        String status = Web.p(req, "status");
        String from = Web.p(req, "from");
        String to = Web.p(req, "to");
        String sort = Web.p(req, "sort");
        int page = Math.max(1, Web.i(req, "page", 1));
        String uid = Web.uid(req);
        boolean all = Web.isAdmin(req);

        // “已删除”只有管理员能查
        if ("DELETED".equals(status) && !all) {
            status = "";
        }

        long total = NoticeDao.count(keyword, projectId, scope, status, from, to, uid, all);
        int pages = (int) Math.ceil(total / (double) PAGE_SIZE);
        if (pages < 1) {
            pages = 1;
        }
        if (page > pages) {
            page = pages;
        }
        List<Map<String, String>> rows = NoticeDao.list(keyword, projectId, scope, status,
                from, to, sort, page, PAGE_SIZE, uid, all);

        req.setAttribute("rows", rows);
        req.setAttribute("total", total);
        req.setAttribute("page", page);
        req.setAttribute("pages", pages);
        req.setAttribute("projects", ProjectDao.forSelect(uid, all));
        req.setAttribute("fKeyword", keyword);
        req.setAttribute("fProjectId", projectId);
        req.setAttribute("fScope", scope);
        req.setAttribute("fStatus", status);
        req.setAttribute("fFrom", from);
        req.setAttribute("fTo", to);
        req.setAttribute("fSort", sort);
        req.setAttribute("canEditIds", editableIds(req, rows));
        req.getRequestDispatcher("/notice/list.jsp").forward(req, resp);
    }

    // ---------------- 详情 ----------------

    private void view(HttpServletRequest req, HttpServletResponse resp) throws Exception {
        String id = Web.p(req, "id");
        Map<String, String> row = NoticeDao.get(id, Web.uid(req));
        boolean deleted = false;
        if (row == null && Web.isAdmin(req)) {
            // 已删除的公告只有管理员还能打开查看
            row = NoticeDao.getAny(id);
            deleted = row != null && "1".equals(row.get("del_flag"));
            if (!deleted) {
                row = null;
            }
        }
        if (row == null) {
            redirect(req, resp, "/notice?action=list", "公告不存在");
            return;
        }
        if (!deleted && !canView(req, row)) {
            redirect(req, resp, "/notice?action=list", "你没有该公告的查看权限");
            return;
        }
        req.setAttribute("row", row);
        req.setAttribute("deleted", deleted);
        req.setAttribute("canEdit", !deleted && canEdit(req, row));
        req.getRequestDispatcher("/notice/view.jsp").forward(req, resp);
    }

    // ---------------- 发布 / 编辑表单 ----------------

    private void addForm(HttpServletRequest req, HttpServletResponse resp) throws Exception {
        if (!Web.isPm(req)) {
            redirect(req, resp, "/notice?action=list", "只有项目经理可以发布公告");
            return;
        }
        prepareForm(req);
        req.getRequestDispatcher("/notice/form.jsp").forward(req, resp);
    }

    private void editForm(HttpServletRequest req, HttpServletResponse resp) throws Exception {
        Map<String, String> row = NoticeDao.get(Web.p(req, "id"), Web.uid(req));
        if (row == null) {
            redirect(req, resp, "/notice?action=list", "公告不存在");
            return;
        }
        if (!canEdit(req, row)) {
            redirect(req, resp, "/notice?action=view&id=" + row.get("id"), "没有权限编辑该公告");
            return;
        }
        prepareForm(req);
        req.setAttribute("row", row);
        req.setAttribute("recipients", NoticeDao.recipients(row.get("id")));
        req.getRequestDispatcher("/notice/form.jsp").forward(req, resp);
    }

    private void prepareForm(HttpServletRequest req) {
        String uid = Web.uid(req);
        boolean all = Web.isAdmin(req);
        req.setAttribute("projects", ProjectDao.forSelect(uid, all));
        req.setAttribute("users", UserDao.activeUsers());
        req.setAttribute("meetings", MeetingDao.listAll(
                "", "", "", "", "PUBLISHED", "", uid, all));
    }

    // ---------------- 单条打印（PM-052） ----------------

    private void print(HttpServletRequest req, HttpServletResponse resp) throws Exception {
        Map<String, String> row = NoticeDao.get(Web.p(req, "id"), Web.uid(req));
        if (row == null) {
            redirect(req, resp, "/notice?action=list", "公告不存在");
            return;
        }
        if (!canView(req, row)) {
            redirect(req, resp, "/notice?action=list", "没有权限查看该公告");
            return;
        }
        req.setAttribute("row", row);
        req.setAttribute("printTime", Db.now());
        req.setAttribute("printer", Web.uname(req));
        req.getRequestDispatcher("/notice/print.jsp").forward(req, resp);
    }

    // ---------------- 导出清单（PM-052） ----------------

    private void export(HttpServletRequest req, HttpServletResponse resp) throws Exception {
        String keyword = Web.p(req, "keyword");
        String projectId = Web.p(req, "projectId");
        String scope = Web.p(req, "scope");
        String status = Web.p(req, "status");
        String from = Web.p(req, "from");
        String to = Web.p(req, "to");
        String sort = Web.p(req, "sort");
        String uid = Web.uid(req);
        boolean all = Web.isAdmin(req);
        if ("DELETED".equals(status) && !all) {
            status = "";
        }

        List<Map<String, String>> rows = NoticeDao.listAll(keyword, projectId, scope, status,
                from, to, sort, uid, all);

        List<String> headers = Arrays.asList("标题", "类型", "可见范围", "关联项目",
                "发布人", "发布时间", "有效期至", "签收人数", "状态");
        List<List<String>> data = new ArrayList<List<String>>();
        for (Map<String, String> r : rows) {
            List<String> line = new ArrayList<String>();
            line.add(r.get("title"));
            line.add(NoticeDao.typeText(r.get("notice_type")));
            line.add(NoticeDao.scopeText(r.get("scope"), r.get("project_name")));
            line.add(r.get("project_name"));
            line.add(r.get("publisher"));
            line.add(r.get("create_time"));
            line.add(r.get("expire_time"));
            line.add(r.get("read_count"));
            line.add(NoticeDao.stateText(r.get("state")));
            data.add(line);
        }

        XlsxUtil.download(resp, "公告清单-" + Db.today() + ".xlsx", "公告清单", headers, data);
        LogDao.write(uid, Web.uname(req), "EXPORT", "notice:list",
                "导出公告清单 " + rows.size() + " 条", Web.ip(req));
    }

    // ---------------- 保存 / 更新 / 删除 ----------------

    private void save(HttpServletRequest req, HttpServletResponse resp) throws Exception {
        if (!Web.isPm(req)) {
            redirect(req, resp, "/notice?action=list", "只有项目经理可以发布公告");
            return;
        }
        Form f = Form.read(req);
        String err = f.validate();
        if (!err.isEmpty()) {
            redirect(req, resp, "/notice?action=addForm", err);
            return;
        }

        long noticeId = NoticeDao.add(f.title, f.content, f.type, f.scope, f.projectId,
                f.meetingId, f.expireTime, Web.uid(req), Web.uname(req), f.userIds);
        if (noticeId <= 0) {
            redirect(req, resp, "/notice?action=addForm", "发布失败，请重试");
            return;
        }

        LogDao.write(Web.uid(req), Web.uname(req), "ADD", "notice:" + noticeId,
                "发布公告：" + f.title, Web.ip(req));
        redirect(req, resp, "/notice?action=list", "公告已发布");
    }

    private void update(HttpServletRequest req, HttpServletResponse resp) throws Exception {
        String id = Web.p(req, "id");
        Map<String, String> row = NoticeDao.getAny(id);
        if (row == null) {
            redirect(req, resp, "/notice?action=list", "公告不存在");
            return;
        }
        if (!canEdit(req, row)) {
            redirect(req, resp, "/notice?action=list", "没有权限编辑该公告");
            return;
        }

        Form f = Form.read(req);
        String err = f.validate();
        if (!err.isEmpty()) {
            redirect(req, resp, "/notice?action=editForm&id=" + id, err);
            return;
        }

        int n = NoticeDao.update(id, f.title, f.content, f.type, f.scope, f.projectId,
                f.meetingId, f.expireTime);
        if (n <= 0) {
            redirect(req, resp, "/notice?action=editForm&id=" + id, "保存失败，请重试");
            return;
        }
        if ("USERS".equals(f.scope)) {
            NoticeDao.saveRecipients(id, f.userIds);
        } else {
            // 从“指定成员”改成全员/项目时，清掉旧的接收人记录
            NoticeDao.saveRecipients(id, null);
        }
        LogDao.write(Web.uid(req), Web.uname(req), "UPDATE", "notice:" + id,
                "编辑公告：" + f.title, Web.ip(req));
        redirect(req, resp, "/notice?action=view&id=" + id, "公告已更新");
    }

    private void delete(HttpServletRequest req, HttpServletResponse resp) throws Exception {
        String id = Web.p(req, "id");
        Map<String, String> row = NoticeDao.getAny(id);
        if (row == null) {
            redirect(req, resp, "/notice?action=list", "公告不存在");
            return;
        }
        if (!canEdit(req, row)) {
            redirect(req, resp, "/notice?action=list", "没有权限删除该公告");
            return;
        }
        NoticeDao.delete(id);
        LogDao.write(Web.uid(req), Web.uname(req), "DELETE", "notice:" + id,
                "删除公告：" + row.get("title"), Web.ip(req));
        redirect(req, resp, "/notice?action=list", "公告已删除");
    }

    // ---------------- 权限 ----------------

    private boolean canView(HttpServletRequest req, Map<String, String> row) {
        if (Web.isAdmin(req)) {
            return true;
        }
        String uid = Web.uid(req);
        if (uid.isEmpty()) {
            return false;
        }
        if ("ALL".equals(row.get("scope")) || uid.equals(row.get("publisher_id"))) {
            return true;
        }
        if ("PROJECT".equals(row.get("scope"))) {
            return ProjectDao.canView(row.get("project_id"), uid, false);
        }
        if ("USERS".equals(row.get("scope"))) {
            return NoticeDao.isRecipient(row.get("id"), uid);
        }
        return false;
    }

    // 管理员可编辑全部；项目经理可编辑自己发布的、以及自己管理的项目公告
    private boolean canEdit(HttpServletRequest req, Map<String, String> row) {
        if (Web.isAdmin(req)) {
            return true;
        }
        String uid = Web.uid(req);
        String role = Web.role(req);
        if (!"PM".equals(role) || uid.isEmpty()) {
            return false;
        }
        if (uid.equals(row.get("publisher_id"))) {
            return true;
        }
        return "PROJECT".equals(row.get("scope"))
                && ProjectDao.canManage(row.get("project_id"), uid, role, false);
    }

    // 列表页一次算出可编辑行，避免每行再查库
    private Set<String> editableIds(HttpServletRequest req, List<Map<String, String>> rows) {
        String uid = Web.uid(req);
        String role = Web.role(req);
        boolean admin = Web.isAdmin(req);
        Set<String> ids = new HashSet<String>();
        if (admin) {
            for (Map<String, String> r : rows) {
                ids.add(r.get("id"));
            }
            return ids;
        }
        if (!"PM".equals(role)) {
            return ids;
        }
        Set<String> managed = ProjectDao.managedIds(uid, role, false);
        for (Map<String, String> r : rows) {
            if (uid.equals(r.get("publisher_id"))
                    || ("PROJECT".equals(r.get("scope")) && managed.contains(r.get("project_id")))) {
                ids.add(r.get("id"));
            }
        }
        return ids;
    }

    // ---------------- 表单 ----------------

    // 把发布/编辑表单的提交值统一整理，两个入口共用
    private static class Form {
        private String title;
        private String content;
        private String type;
        private String scope;
        private String projectId;
        private String meetingId;
        private String expireTime;
        private String[] userIds;

        static Form read(HttpServletRequest req) {
            Form f = new Form();
            f.title = Web.p(req, "title");
            f.content = Web.p(req, "content");
            String type = Web.p(req, "noticeType");
            f.type = "MEETING".equals(type) || "UPDATE".equals(type) ? type : "NORMAL";
            String scope = Web.p(req, "scope");
            f.scope = "PROJECT".equals(scope) || "USERS".equals(scope) ? scope : "ALL";
            f.projectId = Web.p(req, "projectId");
            f.meetingId = Web.p(req, "meetingId");
            f.userIds = req.getParameterValues("userIds");
            // datetime-local 提交 2026-12-05T18:00，转成数据库格式
            String expire = Web.p(req, "expireTime").replace('T', ' ');
            if (expire.matches("\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}")) {
                expire += ":00";
            }
            f.expireTime = expire;
            return f;
        }

        String validate() {
            if (title.isEmpty() || content.isEmpty()) {
                return "标题和正文不能为空";
            }
            if ("PROJECT".equals(scope) && (!Db.isId(projectId) || "0".equals(projectId))) {
                return "项目公告必须选择项目";
            }
            if ("USERS".equals(scope) && (userIds == null || userIds.length == 0)) {
                return "指定成员可见时至少要选一个人";
            }
            if ("MEETING".equals(type) && (!Db.isId(meetingId) || "0".equals(meetingId))) {
                return "会议纪要公告必须选择会议";
            }
            return "";
        }
    }

    private void redirect(HttpServletRequest req, HttpServletResponse resp,
                          String path, String msg) throws IOException {
        String sep = path.contains("?") ? "&" : "?";
        resp.sendRedirect(req.getContextPath() + path + sep + "msg="
                + URLEncoder.encode(msg, "UTF-8"));
    }
}
