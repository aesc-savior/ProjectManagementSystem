package pm.web;

import pm.dao.Db;
import pm.dao.LogDao;
import pm.dao.MeetingDao;
import pm.dao.NoticeDao;
import pm.dao.NoticePushDao;
import pm.dao.ProjectDao;
import pm.dao.RemindDao;
import pm.dao.UserDao;
import pm.util.UploadUtil;
import pm.util.XlsxUtil;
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
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

// 公告：GET /notice?action=list|view|addForm|editForm|print|export|unsigned|unsignedExport|attach|stat
//      POST /notice?action=save|update|delete|sign|remind|push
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
            } else if ("unsigned".equals(action)) {
                unsigned(req, resp);
            } else if ("unsignedExport".equals(action)) {
                unsignedExport(req, resp);
            } else if ("attach".equals(action)) {
                attach(req, resp);
            } else if ("stat".equals(action)) {
                stat(req, resp);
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
            } else if ("sign".equals(action)) {
                sign(req, resp);
            } else if ("remind".equals(action)) {
                remind(req, resp);
            } else if ("push".equals(action)) {
                push(req, resp);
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
        if (!deleted) {
            // PM-055：打开详情记一次阅读（同一人只记一次）
            NoticeDao.markView(row.get("id"), Web.uid(req));
            // PM-053：未签收人数（管理/发布者看名单入口时用）
            req.setAttribute("unsignedCount", NoticeDao.unsigned(row.get("id")).size());
            // PM-054：推送结果摘要
            req.setAttribute("push", NoticePushDao.summary(row.get("id")));
            req.setAttribute("viewCount", NoticeDao.viewCount(row.get("id")));
        }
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

        // PM-049：附件
        saveAttachment(req, String.valueOf(noticeId));
        // PM-049：发布后范围内成员收到站内消息
        int reminded = notifyRecipients(String.valueOf(noticeId), f.title, false);
        // PM-054：向范围内已绑定小程序的成员推送订阅消息
        Map<String, String> pushed = pushNotice(String.valueOf(noticeId), false);

        LogDao.write(Web.uid(req), Web.uname(req), "ADD", "notice:" + noticeId,
                "发布公告：" + f.title + "（提醒 " + reminded + " 人，推送成功 " + pushed.get("sent") + " 人）",
                Web.ip(req));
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
        // PM-049：替换/删除附件（不选新文件则保留原附件）
        if ("1".equals(Web.p(req, "removeAttach"))) {
            NoticeDao.clearAttachment(id);
        } else {
            saveAttachment(req, id);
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

    // ---------------- 签收（PM-053） ----------------

    private void sign(HttpServletRequest req, HttpServletResponse resp) throws Exception {
        String id = Web.p(req, "id");
        Map<String, String> row = NoticeDao.get(id, Web.uid(req));
        if (row == null) {
            redirect(req, resp, "/notice?action=list", "公告不存在");
            return;
        }
        if (!canView(req, row)) {
            redirect(req, resp, "/notice?action=list", "没有权限签收该公告");
            return;
        }
        NoticeDao.sign(id, Web.uid(req));
        NoticeDao.markView(id, Web.uid(req));
        LogDao.write(Web.uid(req), Web.uname(req), "UPDATE", "notice:" + id,
                "签收公告：" + row.get("title"), Web.ip(req));
        redirect(req, resp, "/notice?action=view&id=" + id, "已签收");
    }

    // ---------------- 未签收名单（PM-053） ----------------

    private void unsigned(HttpServletRequest req, HttpServletResponse resp) throws Exception {
        String id = Web.p(req, "id");
        Map<String, String> row = NoticeDao.getAny(id);
        if (row == null || "1".equals(row.get("del_flag"))) {
            redirect(req, resp, "/notice?action=list", "公告不存在");
            return;
        }
        if (!canEdit(req, row)) {
            redirect(req, resp, "/notice?action=view&id=" + id, "没有权限查看未签收名单");
            return;
        }
        req.setAttribute("row", row);
        req.setAttribute("signedRows", NoticeDao.signedRows(id));
        req.setAttribute("unsignedRows", NoticeDao.unsigned(id));
        req.setAttribute("recipientCount", NoticeDao.scopeRecipients(id).size());
        req.getRequestDispatcher("/notice/unsigned.jsp").forward(req, resp);
    }

    private void unsignedExport(HttpServletRequest req, HttpServletResponse resp) throws Exception {
        String id = Web.p(req, "id");
        Map<String, String> row = NoticeDao.getAny(id);
        if (row == null || "1".equals(row.get("del_flag"))) {
            redirect(req, resp, "/notice?action=list", "公告不存在");
            return;
        }
        if (!canEdit(req, row)) {
            redirect(req, resp, "/notice?action=view&id=" + id, "没有权限导出未签收名单");
            return;
        }
        List<Map<String, String>> rows = NoticeDao.unsigned(id);
        List<String> headers = Arrays.asList("序号", "姓名", "部门");
        List<List<String>> data = new ArrayList<List<String>>();
        int i = 1;
        for (Map<String, String> u : rows) {
            data.add(Arrays.asList(String.valueOf(i++), u.get("user_name"), u.get("dept_name")));
        }
        XlsxUtil.download(resp, "未签收名单-" + id + "-" + Db.today() + ".xlsx",
                "未签收名单", headers, data);
        LogDao.write(Web.uid(req), Web.uname(req), "EXPORT", "notice:" + id,
                "导出未签收名单 " + rows.size() + " 人", Web.ip(req));
    }

    // 再次提醒未签收的人（PM-053）
    private void remind(HttpServletRequest req, HttpServletResponse resp) throws Exception {
        String id = Web.p(req, "id");
        Map<String, String> row = NoticeDao.getAny(id);
        if (row == null || "1".equals(row.get("del_flag"))) {
            redirect(req, resp, "/notice?action=list", "公告不存在");
            return;
        }
        if (!canEdit(req, row)) {
            redirect(req, resp, "/notice?action=view&id=" + id, "没有权限提醒");
            return;
        }
        int n = notifyRecipients(id, row.get("title"), true);
        LogDao.write(Web.uid(req), Web.uname(req), "UPDATE", "notice:" + id,
                "提醒未签收 " + n + " 人", Web.ip(req));
        redirect(req, resp, "/notice?action=unsigned&id=" + id, "已向 " + n + " 人发送提醒");
    }

    // 推送失败重试（PM-054）
    private void push(HttpServletRequest req, HttpServletResponse resp) throws Exception {
        String id = Web.p(req, "id");
        Map<String, String> row = NoticeDao.getAny(id);
        if (row == null || "1".equals(row.get("del_flag"))) {
            redirect(req, resp, "/notice?action=list", "公告不存在");
            return;
        }
        if (!canEdit(req, row)) {
            redirect(req, resp, "/notice?action=view&id=" + id, "没有权限推送");
            return;
        }
        Map<String, String> result = pushNotice(id, true);
        LogDao.write(Web.uid(req), Web.uname(req), "UPDATE", "notice:" + id,
                "重试推送：成功 " + result.get("sent") + "，失败 " + result.get("failed"), Web.ip(req));
        redirect(req, resp, "/notice?action=view&id=" + id,
                "重试完成：成功 " + result.get("sent") + " 人，仍失败 " + result.get("failed") + " 人");
    }

    // ---------------- 附件下载（PM-049） ----------------

    private void attach(HttpServletRequest req, HttpServletResponse resp) throws Exception {
        Map<String, String> row = NoticeDao.get(Web.p(req, "id"), Web.uid(req));
        if (row == null) {
            resp.sendError(404, "公告不存在");
            return;
        }
        if (!canView(req, row)) {
            resp.sendError(403, "没有权限");
            return;
        }
        String path = row.get("attach_path");
        if (path == null || path.isEmpty()) {
            resp.sendError(404, "附件不存在");
            return;
        }
        File file = UploadUtil.resolve(path);
        if (file == null || !file.exists()) {
            resp.sendError(404, "附件不存在");
            return;
        }
        String name = row.get("attach_name");
        if (name == null || name.trim().isEmpty()) {
            name = file.getName();
        }
        resp.setContentType("application/octet-stream");
        resp.setHeader("Content-Disposition", "attachment; filename=\"file\"; filename*=UTF-8''"
                + URLEncoder.encode(name, "UTF-8").replace("+", "%20"));
        try (InputStream in = new FileInputStream(file);
             OutputStream out = resp.getOutputStream()) {
            byte[] buf = new byte[8192];
            int len;
            while ((len = in.read(buf)) != -1) {
                out.write(buf, 0, len);
            }
        }
        LogDao.write(Web.uid(req), Web.uname(req), "DOWNLOAD", "notice:" + row.get("id"),
                "下载公告附件：" + name, Web.ip(req));
    }

    // ---------------- 阅读/签收统计（PM-055） ----------------

    private void stat(HttpServletRequest req, HttpServletResponse resp) throws Exception {
        if (!Web.isPm(req)) {
            redirect(req, resp, "/notice?action=list", "只有项目经理可以查看公告统计");
            return;
        }
        String projectId = Web.p(req, "projectId");
        String from = Web.p(req, "from");
        String to = Web.p(req, "to");
        String uid = Web.uid(req);
        req.setAttribute("rows", NoticeDao.stat(projectId, from, to));
        req.setAttribute("projects", ProjectDao.forSelect(uid, Web.isAdmin(req)));
        req.setAttribute("fProjectId", projectId);
        req.setAttribute("fFrom", from);
        req.setAttribute("fTo", to);
        req.getRequestDispatcher("/notice/stat.jsp").forward(req, resp);
    }

    // ---------------- 公告附件 / 消息 / 推送辅助 ----------------

    private void saveAttachment(HttpServletRequest req, String noticeId) throws Exception {
        Part part = part(req, "attach");
        if (part == null || part.getSize() == 0) {
            return;
        }
        String[] saved = UploadUtil.save(part, "notice");
        if (saved == null) {
            return;
        }
        NoticeDao.setAttachment(noticeId, saved[0], saved[1]);
        LogDao.write(Web.uid(req), Web.uname(req), "UPLOAD", "notice:" + noticeId,
                "上传公告附件：" + saved[0], Web.ip(req));
    }

    private Part part(HttpServletRequest req, String name) {
        try {
            return req.getPart(name);
        } catch (Exception e) {
            return null;
        }
    }

    // 写站内提醒：onlyUnsigned=true 只提醒未签收的人
    private int notifyRecipients(String noticeId, String title, boolean onlyUnsigned) {
        List<Map<String, String>> targets = onlyUnsigned
                ? NoticeDao.unsigned(noticeId) : NoticeDao.scopeRecipients(noticeId);
        String url = "/notice?action=view&id=" + noticeId;
        int n = 0;
        for (Map<String, String> u : targets) {
            long id = RemindDao.add(u.get("id"), u.get("user_name"), "NOTICE",
                    onlyUnsigned ? "公告未签收提醒：" + title : "新公告：" + title,
                    onlyUnsigned ? "你有一条公告尚未签收，请及时处理。" : "有一条新公告，请查看并签收。",
                    url, false);
            if (id > 0) {
                n++;
            }
        }
        return n;
    }

    private Map<String, String> pushNotice(String noticeId, boolean onlyFailed) {
        return NoticePushDao.push(noticeId, NoticeDao.scopeRecipients(noticeId), onlyFailed);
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
