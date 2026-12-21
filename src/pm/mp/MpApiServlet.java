package pm.mp;

import pm.dao.ApprovalDao;
import pm.dao.Db;
import pm.dao.DocDao;
import pm.dao.FineDao;
import pm.dao.LogDao;
import pm.dao.ProjectDao;
import pm.dao.RemindDao;
import pm.dao.UserDao;
import pm.dao.WeeklyDao;
import pm.web.WeeklyServlet;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.PrintWriter;
import java.net.URLEncoder;
import java.time.LocalDate;
import java.time.temporal.IsoFields;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 小程序端唯一入口：/api/mp/*
 *
 * 鉴权统一在 MpAuthFilter 完成（/ping、/auth/login、/auth/bind 免鉴权），
 * 这里只管路由和业务。用注解注册，不动 web/WEB-INF/web.xml。
 *
 * ── 接口清单 ────────────────────────────────────────────────
 * GET  /ping                      探活
 * GET  /config                    服务端能力（罚款单价、令牌天数、是否 mock）
 * GET  /me                        当前账号
 * GET  /stats                     工作台概览
 * GET  /projects?keyword&status&page&size
 * GET  /projects/{id}             详情（含成员）
 * GET  /tasks?projectId&mine&status&keyword&page&size
 * GET  /tasks/{id}                详情（含子任务）
 * GET  /notices?page&size
 * GET  /notices/{id}
 * GET  /approvals?tab=pending|mine|done&page&size
 * GET  /approvals/{id}
 * GET  /fines?status=UNPAID|PAID&page&size
 * GET  /fines/{id}
 * GET  /reminds?onlyUnread&type&page&size   消息中心（含未读数）
 * GET  /weekly/stat?weekNo                周报统计（管理员/项目经理）
 * GET  /weekly/mine?weekNo&status&page&size  我的周报
 * GET  /weekly/{id}                       周报详情
 *
 * POST /auth/login                {code}
 * POST /auth/bind                 {code, loginId, password}
 * POST /auth/logout
 * POST /auth/unbind
 * POST /tasks/{id}/progress       {progress, actualHours}
 * POST /notices/{id}/sign
 * POST /approvals/{id}/decide     {pass, opinion}
 * POST /fines/{id}/pay
 * POST /reminds/{id}/read         单条已读
 * POST /reminds/readAll           全部已读
 * POST /weekly/remind             {weekNo, projectId} 催交（管理员/项目经理）
 * POST /upload                    multipart，见 MpUploadServlet
 * ────────────────────────────────────────────────────────────
 */
@WebServlet(urlPatterns = "/api/mp/*")
public class MpApiServlet extends HttpServlet {

    private static final int DEFAULT_SIZE = 10;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        req.setCharacterEncoding("UTF-8");
        String[] seg = segs(req);

        if (seg.length == 0) {
            ok(resp, Json.obj().put("service", "mp-api").put("mock", WxApi.isMock())
                    .put("hint", "GET /ping 探活，POST /auth/bind 首次绑定"));
            return;
        }

        String head = seg[0];
        String id = seg.length > 1 ? seg[1] : "";

        if ("ping".equals(head)) {
            ok(resp, Json.obj().put("service", "mp-api").put("mock", WxApi.isMock())
                    .put("serverTime", Db.now()));
            return;
        }
        if ("config".equals(head)) {
            ok(resp, Json.obj()
                    .put("mock", WxApi.isMock())
                    .put("finePerDay", (long) FineDao.perDay())
                    .put("tokenDays", (long) MpDao.TOKEN_DAYS)
                    .put("maxUploadMb", (long) MpUploadServlet.MAX_MB)
                    .put("serverTime", Db.now()));
            return;
        }
        if ("me".equals(head)) {
            ok(resp, Json.obj().put("user", userJson(user(req))));
            return;
        }
        if ("stats".equals(head)) {
            ok(resp, statsJson(req));
            return;
        }
        if ("projects".equals(head)) {
            projects(req, resp, id);
            return;
        }
        if ("tasks".equals(head)) {
            tasks(req, resp, id);
            return;
        }
        if ("notices".equals(head)) {
            notices(req, resp, id);
            return;
        }
        // 文档：/docs 列表、/docs/{id} 详情、/docs/{id}/file 下载（小程序 openDocument 用）
        if ("docs".equals(head)) {
            docs(req, resp, id, seg.length > 2 ? seg[2] : "");
            return;
        }
        if ("approvals".equals(head)) {
            approvals(req, resp, id);
            return;
        }
        if ("fines".equals(head)) {
            fines(req, resp, id);
            return;
        }
        if ("reminds".equals(head)) {
            reminds(req, resp);
            return;
        }
        if ("weekly".equals(head)) {
            weekly(req, resp, id);
            return;
        }
        fail(resp, 404, 404, "接口不存在：" + req.getPathInfo());
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        req.setCharacterEncoding("UTF-8");
        String[] seg = segs(req);

        if (seg.length >= 2 && "auth".equals(seg[0])) {
            String action = seg[1];
            if ("login".equals(action)) {
                login(req, resp);
                return;
            }
            if ("bind".equals(action)) {
                bind(req, resp);
                return;
            }
            if ("logout".equals(action)) {
                MpDao.logout((String) req.getAttribute(MpAuthFilter.ATTR_TOKEN));
                ok(resp, Json.obj().put("logout", true));
                return;
            }
            if ("unbind".equals(action)) {
                Map<String, String> u = user(req);
                MpDao.unbind(u.get("user_id"));
                LogDao.write(u.get("user_id"), u.get("user_name"), "UPDATE",
                        "mp:bind:" + u.get("user_id"), "小程序解绑微信", ip(req));
                ok(resp, Json.obj().put("unbind", true));
                return;
            }
        }

        // 提交延期申请：/approvals/apply
        if (seg.length == 2 && "approvals".equals(seg[0]) && "apply".equals(seg[1])) {
            Map<String, String> u = user(req);
            String error = ApprovalDao.applyDelay(param(req, "taskId"), param(req, "newDate"),
                    param(req, "reason"), u.get("user_id"), u.get("user_name"));
            if (error != null) {
                fail(resp, 400, 400, error);
                return;
            }
            LogDao.write(u.get("user_id"), u.get("user_name"), "UPDATE",
                    "mp:approval:apply", "提交任务延期申请（小程序）", ip(req));
            ok(resp, Json.obj().put("applied", true));
            return;
        }

        // 消息中心：/reminds/readAll 全部标记已读（不写日志，读了就点，太碎）
        if (seg.length == 2 && "reminds".equals(seg[0]) && "readAll".equals(seg[1])) {
            RemindDao.markAllRead(uid(req));
            ok(resp, Json.obj().put("unread", 0L));
            return;
        }

        // 周报催交：/weekly/remind（与 PC 端「一键催交」同一套逻辑，复用 WeeklyServlet.remindMissing）
        if (seg.length == 2 && "weekly".equals(seg[0]) && "remind".equals(seg[1])) {
            remindWeekly(req, resp);
            return;
        }

        // 写操作：/资源/{id}/动作
        if (seg.length >= 3) {
            String head = seg[0];
            String id = seg[1];
            String action = seg[2];

            if ("reminds".equals(head) && "read".equals(action)) {
                RemindDao.markRead(id, uid(req));
                ok(resp, Json.obj().put("read", true)
                        .put("unread", (long) RemindDao.unreadCount(uid(req))));
                return;
            }
            if ("tasks".equals(head) && "progress".equals(action)) {
                String error = MpQuery.updateProgress(id, intParam(req, "progress", -1),
                        param(req, "actualHours"), uid(req), all(req));
                if (error != null) {
                    fail(resp, 400, 400, error);
                    return;
                }
                ok(resp, Json.obj().put("task", taskJson(MpQuery.task(id, uid(req), all(req)))));
                return;
            }
            if ("notices".equals(head) && "sign".equals(action)) {
                String error = MpQuery.sign(id, uid(req));
                if (error != null) {
                    fail(resp, 400, 400, error);
                    return;
                }
                ok(resp, Json.obj().put("signed", true)
                        .put("readCount", longOf(String.valueOf(
                                Db.queryLong("select count(*) from pm_notice_read where notice_id="
                                        + Db.esc(id))))));
                return;
            }
            if ("approvals".equals(head) && "decide".equals(action)) {
                boolean pass = boolParam(req, "pass", false);
                String error = ApprovalDao.decide(id, pass, param(req, "opinion"),
                        uid(req), all(req));
                if (error != null) {
                    fail(resp, 400, 400, error);
                    return;
                }
                Map<String, String> u = user(req);
                LogDao.write(u.get("user_id"), u.get("user_name"), "UPDATE",
                        "mp:approval:" + id, (pass ? "通过" : "驳回") + "审批（小程序）", ip(req));
                ok(resp, Json.obj().put("pass", pass)
                        .put("status", pass ? "APPROVED" : "REJECTED"));
                return;
            }
            if ("fines".equals(head) && "pay".equals(action)) {
                String error = FineDao.pay(id, uid(req), all(req));
                if (error != null) {
                    fail(resp, 400, 400, error);
                    return;
                }
                Map<String, String> u = user(req);
                LogDao.write(u.get("user_id"), u.get("user_name"), "UPDATE",
                        "mp:fine:" + id, "缴纳罚款（小程序）", ip(req));
                ok(resp, Json.obj().put("paid", true).put("fine", fineJson(FineDao.get(id))));
                return;
            }

            // PM-087：小程序端提交罚款减免申请，与 PC 端走同一个 applyReduce（写审批流）
            if ("fines".equals(head) && "reduce".equals(action)) {
                Map<String, String> u = user(req);
                String error = FineDao.applyReduce(id, param(req, "amount"), param(req, "reason"),
                        uid(req), u.get("user_name"));
                if (error != null) {
                    fail(resp, 400, 400, error);
                    return;
                }
                LogDao.write(u.get("user_id"), u.get("user_name"), "SUBMIT",
                        "mp:fine:" + id, "小程序申请罚款减免 " + param(req, "amount") + " 元", ip(req));
                ok(resp, Json.obj().put("applied", true).put("fine", fineJson(FineDao.get(id))));
                return;
            }
        }
        fail(resp, 404, 404, "接口不存在：" + req.getPathInfo());
    }

    // ================= 业务：读 =================

    private void projects(HttpServletRequest req, HttpServletResponse resp, String id) throws IOException {
        if (!id.isEmpty()) {
            Map<String, String> p = MpQuery.project(id, uid(req), all(req));
            if (p == null) {
                fail(resp, 404, 404, "项目不存在或无权查看");
                return;
            }
            ok(resp, Json.obj()
                    .put("project", projectJson(p))
                    .putRows("members", MpQuery.members(id)));
            return;
        }
        int page = Math.max(1, intParam(req, "page", 1));
        int size = size(req);
        String keyword = param(req, "keyword");
        String status = param(req, "status");
        List<Map<String, String>> rows = MpQuery.projects(uid(req), all(req), keyword, status,
                (page - 1) * size, size);
        long total = MpQuery.countProjects(uid(req), all(req), keyword, status);
        paged(resp, rows, total, page, size);
    }

    private void tasks(HttpServletRequest req, HttpServletResponse resp, String id) throws IOException {
        if (!id.isEmpty()) {
            Map<String, String> t = MpQuery.task(id, uid(req), all(req));
            if (t == null) {
                fail(resp, 404, 404, "任务不存在或无权查看");
                return;
            }
            ok(resp, Json.obj().put("task", taskJson(t))
                    .putRows("children", MpQuery.children(id)));
            return;
        }
        int page = Math.max(1, intParam(req, "page", 1));
        int size = size(req);
        String projectId = param(req, "projectId");
        boolean mine = boolParam(req, "mine", false);
        String status = param(req, "status");
        String keyword = param(req, "keyword");
        List<Map<String, String>> rows = MpQuery.tasks(uid(req), all(req), projectId, mine,
                status, keyword, (page - 1) * size, size);
        long total = MpQuery.countTasks(uid(req), all(req), projectId, mine, status, keyword);
        paged(resp, rows, total, page, size);
    }

    private void notices(HttpServletRequest req, HttpServletResponse resp, String id) throws IOException {
        if (!id.isEmpty()) {
            Map<String, String> n = MpQuery.notice(id, uid(req), all(req));
            if (n == null) {
                fail(resp, 404, 404, "公告不存在或无权查看");
                return;
            }
            ok(resp, Json.obj().put("notice", noticeJson(n, true)));
            return;
        }
        int page = Math.max(1, intParam(req, "page", 1));
        int size = size(req);
        List<Map<String, String>> rows = MpQuery.notices(uid(req), all(req), (page - 1) * size, size);
        paged(resp, rows, MpQuery.countNotices(uid(req), all(req)), page, size);
    }

    // ================= 文档：小程序端查看 / 下载（PM-121） =================

    private void docs(HttpServletRequest req, HttpServletResponse resp, String id, String sub)
            throws IOException {
        Map<String, String> u = user(req);
        boolean all = all(req);

        if (!id.isEmpty()) {
            Map<String, String> d = DocDao.get(id);
            if (d == null || !canAccessDoc(d, u, all)) {
                fail(resp, 404, 404, "文档不存在或无权查看");
                return;
            }
            if ("file".equals(sub)) {
                sendDocFile(req, resp, d);
                return;
            }
            ok(resp, Json.obj().put("doc", docJson(d)));
            return;
        }

        String projectId = param(req, "projectId");
        String keyword = param(req, "keyword");
        // 可见性（PUBLIC / 项目成员 / 指定人员 / 管理员全量）由 DocDao.list 过滤，
        // 这里只做内存分页，避免为一个只读列表再造一套 SQL
        String pid = "";
        if (Db.isId(projectId)) {
            pid = projectId;
        }
        List<Map<String, String>> rows = DocDao.list(pid, "", null, keyword, "", "0", "ALL",
                "", "", "", "", false, uid(req), all, 1, 200);
        int page = Math.max(1, intParam(req, "page", 1));
        int size = size(req);
        int from = Math.min((page - 1) * size, rows.size());
        int to = Math.min(from + size, rows.size());
        List<Map<String, String>> out = new ArrayList<Map<String, String>>();
        for (Map<String, String> d : rows.subList(from, to)) {
            out.add(docMap(d));
        }
        paged(resp, out, rows.size(), page, size);
    }

    // 与 PC 端 DocServlet.canAccess 同口径，只是把 session 换成 token 里的用户
    private boolean canAccessDoc(Map<String, String> d, Map<String, String> u, boolean all) {
        String me = u == null ? "" : nz(u.get("user_id"));
        String role = u == null ? "" : nz(u.get("role_code"));
        String vis = nz(d.get("visibility"));
        return all
                || me.equals(d.get("uploader_id"))
                || ("PM".equals(role) && ProjectDao.canManage(d.get("project_id"), me, role, all))
                || "PUBLIC".equals(vis)
                || ("PROJECT".equals(vis) && ProjectDao.canView(d.get("project_id"), me, all))
                || ("PRIVATE".equals(vis) && DocDao.hasPermission(d.get("id"), me));
    }

    private Json docJson(Map<String, String> d) {
        long size = longOf(nz(d.get("size")));
        return Json.obj()
                .put("id", nz(d.get("id")))
                .put("name", nz(d.get("name")))
                .put("ext", nz(d.get("ext")))
                .put("size", size)
                .put("sizeText", sizeText(size))
                .put("version", nz(d.get("version")))
                .put("visibility", nz(d.get("visibility")))
                .put("description", nz(d.get("description")))
                .put("tags", nz(d.get("tags")))
                .put("projectId", nz(d.get("project_id")))
                .put("projectName", nz(d.get("project_name")))
                .put("uploader", nz(d.get("uploader")))
                .put("createTime", nz(d.get("create_time")));
    }

    private Map<String, String> docMap(Map<String, String> d) {
        long size = longOf(nz(d.get("size")));
        Map<String, String> m = new LinkedHashMap<String, String>();
        m.put("id", nz(d.get("id")));
        m.put("name", nz(d.get("name")));
        m.put("ext", nz(d.get("ext")));
        m.put("size", String.valueOf(size));
        m.put("sizeText", sizeText(size));
        m.put("version", nz(d.get("version")));
        m.put("visibility", nz(d.get("visibility")));
        m.put("description", nz(d.get("description")));
        m.put("tags", nz(d.get("tags")));
        m.put("projectId", nz(d.get("project_id")));
        m.put("projectName", nz(d.get("project_name")));
        m.put("uploader", nz(d.get("uploader")));
        m.put("createTime", nz(d.get("create_time")));
        return m;
    }

    private String sizeText(long bytes) {
        if (bytes < 1024) {
            return bytes + " B";
        }
        if (bytes < 1024L * 1024) {
            return String.format("%.1f KB", bytes / 1024.0);
        }
        return String.format("%.1f MB", bytes / 1024.0 / 1024.0);
    }

    // 输出文件流：小程序 wx.downloadFile 带 Authorization 头请求这个地址
    private void sendDocFile(HttpServletRequest req, HttpServletResponse resp, Map<String, String> d)
            throws IOException {
        File file = new File(nz(d.get("path")));
        if (!file.exists()) {
            fail(resp, 404, 404, "文件不存在（可能已被清理）");
            return;
        }
        String name = URLEncoder.encode(nz(d.get("name")), "UTF-8").replace("+", "%20");
        resp.setContentType("application/octet-stream");
        resp.setHeader("Content-Disposition", "attachment; filename*=UTF-8''" + name);
        try (InputStream in = new FileInputStream(file); OutputStream out = resp.getOutputStream()) {
            byte[] buf = new byte[8192];
            int len;
            while ((len = in.read(buf)) != -1) {
                out.write(buf, 0, len);
            }
        }
        Map<String, String> me = user(req);
        LogDao.write(uid(req), me == null ? "" : nz(me.get("user_name")), "DOWNLOAD",
                "mp:doc:" + d.get("id"), "小程序下载：" + nz(d.get("name")), ip(req));
    }

    private void approvals(HttpServletRequest req, HttpServletResponse resp, String id) throws IOException {
        if (!id.isEmpty()) {
            Map<String, String> a = ApprovalDao.get(id);
            if (a == null) {
                fail(resp, 404, 404, "审批记录不存在");
                return;
            }
            // 申请人、审批人、管理员可以看；approver_id 为空（申请人=负责人）时管理员兜底
            String me = uid(req);
            boolean allowed = all(req) || me.equals(a.get("applicant_id"))
                    || me.equals(a.get("approver_id"));
            if (!allowed) {
                fail(resp, 403, 403, "无权查看该审批");
                return;
            }
            ok(resp, Json.obj().put("approval", approvalJson(a)));
            return;
        }
        int page = Math.max(1, intParam(req, "page", 1));
        int size = size(req);
        String tab = param(req, "tab");
        if (tab.isEmpty()) {
            tab = "pending";
        }
        int offset = (page - 1) * size;
        List<Map<String, String>> rows;
        long total;
        if ("mine".equals(tab)) {
            rows = ApprovalDao.mine(uid(req), offset, size);
            total = ApprovalDao.countMine(uid(req));
        } else if ("done".equals(tab)) {
            rows = ApprovalDao.done(uid(req), all(req), offset, size);
            total = ApprovalDao.countDone(uid(req), all(req));
        } else {
            rows = ApprovalDao.pending(uid(req), all(req), offset, size);
            total = ApprovalDao.countPending(uid(req), all(req));
        }
        paged(resp, rows, total, page, size);
    }

    private void fines(HttpServletRequest req, HttpServletResponse resp, String id) throws IOException {
        if (!id.isEmpty()) {
            Map<String, String> f = FineDao.get(id);
            if (f == null) {
                fail(resp, 404, 404, "罚款单不存在");
                return;
            }
            if (!all(req) && !uid(req).equals(f.get("user_id"))) {
                fail(resp, 403, 403, "只能查看自己的罚款单");
                return;
            }
            ok(resp, Json.obj().put("fine", fineJson(f)));
            return;
        }
        int page = Math.max(1, intParam(req, "page", 1));
        int size = size(req);
        String status = param(req, "status");
        List<Map<String, String>> rows = FineDao.list(uid(req), all(req), status,
                (page - 1) * size, size);
        // 统一成驼峰字段（与详情接口一致）：库里的 project_name / due_date 这类列名
        // 小程序拿不到，直接透传会出现「项目名空白、超期截止日不显示」的问题
        List<Map<String, String>> out = new ArrayList<Map<String, String>>();
        for (Map<String, String> f : rows) {
            Map<String, String> m = new LinkedHashMap<String, String>();
            m.put("id", nz(f.get("id")));
            m.put("projectId", nz(f.get("project_id")));
            m.put("projectName", nz(f.get("project_name")));
            m.put("projectNo", nz(f.get("project_no")));
            m.put("userId", nz(f.get("user_id")));
            m.put("userName", nz(f.get("user_name")));
            m.put("amount", nz(f.get("amount")));
            m.put("reduceAmount", nz(f.get("reduce_amount")));
            m.put("netAmount", String.valueOf(FineDao.netAmount(f)));
            m.put("reduceApply", nz(f.get("reduce_apply")));
            m.put("reason", nz(f.get("reason")));
            m.put("status", nz(f.get("status")));
            m.put("dueDate", nz(f.get("due_date")));
            m.put("tradeNo", nz(f.get("trade_no")));
            m.put("payTime", nz(f.get("pay_time")));
            m.put("createTime", nz(f.get("create_time")));
            out.add(m);
        }
        paged(resp, out, FineDao.count(uid(req), all(req), status), page, size);
    }

    // 消息中心（PM-119）。RemindDao.list 已带 limit 100 且不支持 offset，
    // 这里在内存里按页切片，保持与其它列表接口一致的 page/size/total/hasMore 契约
    private void reminds(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String me = uid(req);
        boolean onlyUnread = boolParam(req, "onlyUnread", false);
        int page = Math.max(1, intParam(req, "page", 1));
        int size = size(req);

        List<Map<String, String>> rows = new ArrayList<Map<String, String>>();
        for (Map<String, String> r : RemindDao.list(me, param(req, "type"))) {
            if (onlyUnread && !"0".equals(r.get("read_flag"))) {
                continue;
            }
            rows.add(remindJson(r));
        }
        long total = rows.size();
        int from = Math.min((page - 1) * size, rows.size());
        int to = Math.min(from + size, rows.size());
        ok(resp, Json.obj()
                .put("page", (long) page)
                .put("size", (long) size)
                .put("total", total)
                .put("hasMore", (long) page * size < total)
                .put("unread", (long) RemindDao.unreadCount(me))
                .putRows("list", rows.subList(from, to)));
    }

    private Map<String, String> remindJson(Map<String, String> r) {
        Map<String, String> m = new LinkedHashMap<String, String>();
        m.put("id", r.get("id"));
        m.put("type", r.get("type"));
        m.put("title", r.get("title"));
        m.put("content", r.get("content") == null ? "" : r.get("content"));
        m.put("targetUrl", r.get("target_url") == null ? "" : r.get("target_url"));
        m.put("readFlag", "0".equals(r.get("read_flag")) ? "0" : "1");
        m.put("createTime", r.get("create_time"));
        return m;
    }

    // ================= 周报（小程序端移植 PM-034 / PM-037 / PM-038） =================
    // PC 端逻辑在 WeeklyServlet + WeeklyDao + WeeklyRemindJob，这里只做「读」和「催交」，
    // 不复用 PC 的 JSP，也不改 WeeklyDao，避免和周报模块负责人冲突。

    // GET /weekly/stat | /weekly/mine | /weekly/{id}
    private void weekly(HttpServletRequest req, HttpServletResponse resp, String id) throws IOException {
        if ("stat".equals(id)) {
            weeklyStat(req, resp);
            return;
        }
        if ("mine".equals(id)) {
            weeklyMine(req, resp);
            return;
        }
        Map<String, String> w = WeeklyDao.get(id);
        if (w == null) {
            fail(resp, 404, 404, "周报不存在");
            return;
        }
        if (!all(req) && !uid(req).equals(w.get("user_id"))) {
            fail(resp, 403, 403, "只能查看自己的周报");
            return;
        }
        ok(resp, Json.obj().put("weekly", weeklyJson(w)));
    }

    // 周报统计：按项目给出 应交/已交/未交 + 名单，口径与 PC 端 web/weekly/stat.jsp 一致
    private void weeklyStat(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        if (!isPm(req)) {
            fail(resp, 403, 403, "只有管理员/项目经理可以查看周报统计");
            return;
        }
        String weekNo = param(req, "weekNo");
        if (!weekNo.matches("\\d{4}-W\\d{2}")) {
            weekNo = WeeklyDao.currentWeek();
        }
        String me = uid(req);
        boolean all = all(req);

        // 未交名单：WeeklyDao.missing 已经按「项目成员 ∪ 负责人，排除 VIEWER」算好
        Map<String, List<Map<String, String>>> missByProject =
                new LinkedHashMap<String, List<Map<String, String>>>();
        for (Map<String, String> m : WeeklyDao.missing("", weekNo, me, all)) {
            String pid = m.get("project_id");
            List<Map<String, String>> one = missByProject.get(pid);
            if (one == null) {
                one = new ArrayList<Map<String, String>>();
                missByProject.put(pid, one);
            }
            one.add(memberRow(m.get("user_id"), m.get("user_name"), "", "未提交"));
        }

        // 已交名单：同一人同一周可能留下多条（草稿改过），按 userId 去重，保留最新状态
        Map<String, List<Map<String, String>>> doneByProject =
                new LinkedHashMap<String, List<Map<String, String>>>();
        for (Map<String, String> r : Db.query("select w.project_id, w.user_id, w.status, u.user_name"
                + " from pm_weekly w join pm_user u on u.id=w.user_id"
                + " where w.week_no='" + Db.esc(weekNo) + "'"
                + " and w.status in ('SUBMITTED','REVIEWED')"
                + " order by w.id desc")) {
            String pid = r.get("project_id");
            List<Map<String, String>> one = doneByProject.get(pid);
            if (one == null) {
                one = new ArrayList<Map<String, String>>();
                doneByProject.put(pid, one);
            }
            boolean dup = false;
            for (Map<String, String> existed : one) {
                if (existed.get("userId").equals(nz(r.get("user_id")))) {
                    dup = true;
                    break;
                }
            }
            if (!dup) {
                one.add(memberRow(r.get("user_id"), r.get("user_name"),
                        r.get("status"), weeklyStatusText(r.get("status"))));
            }
        }

        Json projects = Json.arr();
        long sumDue = 0L;
        long sumDone = 0L;
        long sumMissing = 0L;
        for (Map<String, String> p : WeeklyDao.statByProject(weekNo, me, all)) {
            String pid = p.get("project_id");
            long due = longOf(p.get("due_cnt"));
            long done = longOf(p.get("done_cnt"));
            List<Map<String, String>> miss = missByProject.get(pid);
            List<Map<String, String>> finished = doneByProject.get(pid);
            long missCnt = miss == null ? 0L : (long) miss.size();

            Json members = Json.arr();
            if (miss != null) {
                for (Map<String, String> m : miss) {
                    members.add(mapJson(m));
                }
            }
            if (finished != null) {
                for (Map<String, String> m : finished) {
                    members.add(mapJson(m));
                }
            }

            sumDue += due;
            sumDone += done;
            sumMissing += missCnt;
            projects.add(Json.obj()
                    .put("projectId", nz(pid))
                    .put("projectNo", nz(p.get("project_no")))
                    .put("projectName", nz(p.get("project_name")))
                    .put("due", due)
                    .put("done", done)
                    .put("missing", missCnt)
                    .put("rate", due > 0 ? Math.round(done * 100.0 / due) : 100L)
                    .put("members", members));
        }

        ok(resp, Json.obj()
                .put("weekNo", weekNo)
                .raw("weeks", weekArray(8))
                .put("summary", Json.obj()
                        .put("due", sumDue)
                        .put("done", sumDone)
                        .put("missing", sumMissing)
                        .put("rate", sumDue > 0 ? Math.round(sumDone * 100.0 / sumDue) : 100L))
                .put("projects", projects));
    }

    // 我的周报：默认按周次倒序，不带 weekNo 时返回全部历史
    private void weeklyMine(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String weekNo = param(req, "weekNo");
        if (!weekNo.matches("\\d{4}-W\\d{2}")) {
            weekNo = "";
        }
        String status = param(req, "status");
        int page = Math.max(1, intParam(req, "page", 1));
        int size = size(req);
        String me = uid(req);

        List<Map<String, String>> rows = WeeklyDao.list("", me, weekNo, status, page, size, me, false);
        long total = WeeklyDao.count("", me, weekNo, status, me, false);
        List<Map<String, String>> out = new ArrayList<Map<String, String>>();
        for (Map<String, String> w : rows) {
            Map<String, String> m = new LinkedHashMap<String, String>();
            m.put("id", nz(w.get("id")));
            m.put("projectId", nz(w.get("project_id")));
            m.put("projectNo", nz(w.get("project_no")));
            m.put("projectName", nz(w.get("project_name")));
            m.put("weekNo", nz(w.get("week_no")));
            m.put("status", nz(w.get("status")));
            m.put("statusText", weeklyStatusText(w.get("status")));
            m.put("hours", nz(w.get("hours")));
            m.put("doneText", nz(w.get("done_text")));
            m.put("planText", nz(w.get("plan_text")));
            m.put("issueText", nz(w.get("issue_text")));
            m.put("review", nz(w.get("review")));
            m.put("score", nz(w.get("score")));
            m.put("submitTime", nz(w.get("submit_time")));
            m.put("createTime", nz(w.get("create_time")));
            m.put("attachName", nz(w.get("attach_name")));
            out.add(m);
        }
        paged(resp, out, total, page, size);
    }

    // POST /weekly/remind：与 PC 端「一键催交」共用 WeeklyServlet.remindMissing，
    // 站内提醒 + 企业微信两条通道都由它负责，小程序端只是换了个触发入口
    private void remindWeekly(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        if (!isPm(req)) {
            fail(resp, 403, 403, "只有管理员/项目经理可以发起催交");
            return;
        }
        String weekNo = param(req, "weekNo");
        if (!weekNo.matches("\\d{4}-W\\d{2}")) {
            weekNo = WeeklyDao.currentWeek();
        }
        String projectId = param(req, "projectId");
        if (!projectId.isEmpty() && !ProjectDao.canManage(projectId, uid(req), role(req), all(req))) {
            fail(resp, 403, 403, "只能对本人负责的项目发起催交");
            return;
        }
        Map<String, String> u = user(req);
        int sent = WeeklyServlet.remindMissing(weekNo, projectId, uid(req), all(req), u.get("user_name"));
        LogDao.write(uid(req), u.get("user_name"), "REMIND", "mp:weekly:" + weekNo,
                "小程序发起周报催交，新建 " + sent + " 条提醒", ip(req));
        ok(resp, Json.obj().put("weekNo", weekNo).put("sent", (long) sent));
    }

    private Json weeklyJson(Map<String, String> w) {
        return Json.obj()
                .put("id", nz(w.get("id")))
                .put("projectId", nz(w.get("project_id")))
                .put("projectNo", nz(w.get("project_no")))
                .put("projectName", nz(w.get("project_name")))
                .put("userId", nz(w.get("user_id")))
                .put("userName", nz(w.get("user_name")))
                .put("weekNo", nz(w.get("week_no")))
                .put("status", nz(w.get("status")))
                .put("statusText", weeklyStatusText(w.get("status")))
                .put("hours", nz(w.get("hours")))
                .put("doneText", nz(w.get("done_text")))
                .put("planText", nz(w.get("plan_text")))
                .put("issueText", nz(w.get("issue_text")))
                .put("review", nz(w.get("review")))
                .put("score", nz(w.get("score")))
                .put("submitTime", nz(w.get("submit_time")))
                .put("createTime", nz(w.get("create_time")))
                .put("attachName", nz(w.get("attach_name")))
                .put("attachSize", nz(w.get("attach_size")));
    }

    private String weeklyStatusText(String status) {
        if ("SUBMITTED".equals(status)) {
            return "已提交";
        }
        if ("REVIEWED".equals(status)) {
            return "已审核";
        }
        if ("REJECTED".equals(status)) {
            return "已退回";
        }
        if ("DRAFT".equals(status)) {
            return "草稿";
        }
        return "未提交";
    }

    private Map<String, String> memberRow(String userId, String userName,
                                          String status, String statusText) {
        Map<String, String> m = new LinkedHashMap<String, String>();
        m.put("userId", nz(userId));
        m.put("userName", nz(userName));
        m.put("status", nz(status));
        m.put("statusText", statusText);
        return m;
    }

    private Json mapJson(Map<String, String> m) {
        Json o = Json.obj();
        for (Map.Entry<String, String> e : m.entrySet()) {
            o.put(e.getKey(), e.getValue());
        }
        return o;
    }

    // 近 n 个自然周（含本周），供小程序周次选择器用
    private String weekArray(int n) {
        StringBuilder b = new StringBuilder("[");
        LocalDate today = LocalDate.now();
        for (int i = 0; i < n; i++) {
            LocalDate d = today.minusWeeks(i);
            if (i > 0) {
                b.append(',');
            }
            b.append('"').append(d.get(IsoFields.WEEK_BASED_YEAR)).append("-W")
                    .append(String.format("%02d", d.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)))
                    .append('"');
        }
        return b.append(']').toString();
    }

    private String nz(String v) {
        return v == null ? "" : v;
    }

    private String role(HttpServletRequest req) {
        Map<String, String> u = user(req);
        return u == null ? "" : u.get("role_code");
    }

    private boolean isPm(HttpServletRequest req) {
        String r = role(req);
        return "ADMIN".equals(r) || "PM".equals(r);
    }

    private Json statsJson(HttpServletRequest req) {
        Map<String, Object> s = MpQuery.overview(uid(req), all(req));
        // 消息未读数放在这里返回，「我的」页的入口红点直接复用，省一次请求
        s.put("remindUnread", RemindDao.unreadCount(uid(req)));
        Json data = Json.obj();
        for (Map.Entry<String, Object> e : s.entrySet()) {
            Object v = e.getValue();
            if (v instanceof Number) {
                data.put(e.getKey(), ((Number) v).longValue());
            } else {
                data.put(e.getKey(), String.valueOf(v));
            }
        }
        return data;
    }

    // ================= 业务：登录 =================

    /** 已绑定：换令牌直接登录。未绑定：返回 409 + needBind，让前端跳绑定页。 */
    private void login(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String openid;
        try {
            openid = WxApi.codeToOpenid(param(req, "code"));
        } catch (IOException e) {
            fail(resp, 401, 401, e.getMessage());
            return;
        }

        Map<String, String> binding = MpDao.bindingByOpenid(openid);
        if (binding == null) {
            fail(resp, 409, 409, "该微信尚未绑定平台账号");
            return;
        }
        Map<String, String> user = MpDao.activeUser(binding.get("user_id"));
        if (user == null) {
            fail(resp, 403, 403, "账号已停用或已删除，请联系管理员");
            return;
        }

        String nickName = param(req, "nickName");
        String avatar = param(req, "avatarUrl");
        if (!nickName.isEmpty() || !avatar.isEmpty()) {
            MpDao.updateProfile(openid, nickName, avatar);
        }

        MpDao.purgeExpired();
        String token = MpDao.newToken(user.get("id"), openid);
        LogDao.write(user.get("id"), user.get("user_name"), "LOGIN",
                "mp:user:" + user.get("id"), "小程序登录", ip(req));
        tokenResponse(resp, token, user);
    }

    /** 首次使用：账号密码 + openid 建立绑定，同时返回令牌。 */
    private void bind(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String loginId = param(req, "loginId");
        String password = param(req, "password");
        if (loginId.isEmpty() || password.isEmpty()) {
            fail(resp, 400, 400, "请输入平台账号和密码");
            return;
        }
        Map<String, String> account = UserDao.login(loginId, password);
        if (account == null) {
            fail(resp, 401, 401, "账号或密码不正确，或账号已停用");
            return;
        }
        String openid;
        try {
            openid = WxApi.codeToOpenid(param(req, "code"));
        } catch (IOException e) {
            fail(resp, 401, 401, e.getMessage());
            return;
        }

        String error = MpDao.bind(account.get("id"), openid,
                param(req, "nickName"), param(req, "avatarUrl"));
        if (error != null) {
            fail(resp, 400, 400, error);
            return;
        }

        MpDao.purgeExpired();
        String token = MpDao.newToken(account.get("id"), openid);
        Map<String, String> user = MpDao.activeUser(account.get("id"));
        LogDao.write(account.get("id"), account.get("user_name"), "UPDATE",
                "mp:bind:" + account.get("id"), "小程序绑定微信账号", ip(req));
        tokenResponse(resp, token, user);
    }

    private void tokenResponse(HttpServletResponse resp, String token, Map<String, String> user)
            throws IOException {
        resp.setStatus(200);
        write(resp, Json.obj().put("code", 200).put("message", "ok")
                .raw("data", Json.obj()
                        .put("token", token)
                        .put("expireAt", MpDao.expireAt(token))
                        .put("mock", WxApi.isMock())
                        .put("user", userJson(user))
                        .done()).done());
    }

    // ================= 输出模型 =================

    private Json userJson(Map<String, String> u) {
        if (u == null) {
            return Json.obj();
        }
        return Json.obj()
                .put("userId", u.get("user_id") == null ? u.get("id") : u.get("user_id"))
                .put("loginId", u.get("login_id"))
                .put("userName", u.get("user_name"))
                .put("role", u.get("role_code"))
                .put("roleName", roleName(u.get("role_code")))
                .put("dept", u.get("dept_name"))
                .put("phone", u.get("phone"))
                .put("email", u.get("email"));
    }

    private Json projectJson(Map<String, String> p) {
        return Json.obj()
                .put("id", p.get("id"))
                .put("projectNo", p.get("project_no"))
                .put("name", p.get("name"))
                .put("status", p.get("status"))
                .put("priority", p.get("priority"))
                .put("projectType", p.get("project_type"))
                .put("startDate", p.get("start_date"))
                .put("endDate", p.get("end_date"))
                .put("ownerName", p.get("owner_name"))
                .put("dept", p.get("dept_name"))
                .put("description", p.get("description"))
                .put("taskCount", longOf(p.get("task_count")))
                .put("doneCount", longOf(p.get("done_count")))
                .put("progress", longOf(p.get("progress")))
                .put("overdueDays", longOf(p.get("overdue_days")));
    }

    private Json taskJson(Map<String, String> t) {
        if (t == null) {
            return Json.obj();
        }
        return Json.obj()
                .put("id", t.get("id"))
                .put("projectId", t.get("project_id"))
                .put("projectName", t.get("project_name"))
                .put("parentId", t.get("parent_id"))
                .put("parentTitle", t.get("parent_title"))
                .put("title", t.get("title"))
                .put("description", t.get("description"))
                .put("assigneeId", t.get("assignee_id"))
                .put("assignee", t.get("assignee"))
                .put("priority", t.get("priority"))
                .put("status", t.get("status"))
                .put("progress", longOf(t.get("progress")))
                .put("startDate", t.get("start_date"))
                .put("dueDate", t.get("due_date"))
                .put("estimateHours", t.get("estimate_hours"))
                .put("actualHours", t.get("actual_hours"))
                .put("overdueDays", longOf(t.get("overdue_days")));
    }

    private Json noticeJson(Map<String, String> n, boolean withContent) {
        Json j = Json.obj()
                .put("id", n.get("id"))
                .put("title", n.get("title"))
                .put("scope", n.get("scope"))
                .put("projectName", n.get("project_name"))
                .put("publisher", n.get("publisher"))
                .put("createTime", n.get("create_time"))
                .put("expireTime", n.get("expire_time"))
                .put("readCount", longOf(n.get("read_count")))
                .put("signed", longOf(n.get("signed")) > 0);
        if (withContent) {
            j.put("content", n.get("content"));
        }
        return j;
    }

    private Json approvalJson(Map<String, String> a) {
        return Json.obj()
                .put("id", a.get("id"))
                .put("bizType", a.get("biz_type"))
                .put("bizId", a.get("biz_id"))
                .put("title", a.get("title"))
                .put("applicantId", a.get("applicant_id"))
                .put("applicant", a.get("applicant"))
                .put("approverId", a.get("approver_id"))
                .put("approverName", a.get("approver_name"))
                .put("status", a.get("status"))
                .put("detail", a.get("detail"))
                .put("oldDate", a.get("old_date"))
                .put("newDate", a.get("new_date"))
                .put("opinion", a.get("opinion"))
                .put("createTime", a.get("create_time"))
                .put("approveTime", a.get("approve_time"))
                .put("taskTitle", a.get("task_title"))
                .put("projectName", a.get("project_name"));
    }

    private Json fineJson(Map<String, String> f) {
        long amount = longOf(f.get("amount"));
        // 减免后按应缴金额展示，避免小程序和 PC 台账上的数字对不上
        long net = FineDao.netAmount(f);
        long reduce = longOf(f.get("reduce_amount"));
        long apply = FineDao.applyAmount(f);
        return Json.obj()
                .put("id", f.get("id"))
                .put("projectId", f.get("project_id"))
                .put("projectName", f.get("project_name"))
                .put("projectNo", f.get("project_no"))
                .put("userId", f.get("user_id"))
                .put("userName", f.get("user_name"))
                .put("amount", amount)
                .put("reduceAmount", reduce)
                .put("netAmount", net)
                .put("reduceApply", apply)
                .put("reason", f.get("reason"))
                .put("status", f.get("status"))
                .put("dueDate", f.get("due_date"))
                .put("tradeNo", f.get("trade_no"))
                .put("payTime", f.get("pay_time"))
                .put("createTime", f.get("create_time"));
    }

    private String roleName(String role) {
        if ("ADMIN".equals(role)) {
            return "系统管理员";
        }
        if ("PM".equals(role)) {
            return "项目经理";
        }
        if ("VIEWER".equals(role)) {
            return "查看者";
        }
        return "项目成员";
    }

    // ================= 工具 =================

    private Map<String, String> user(HttpServletRequest req) {
        @SuppressWarnings("unchecked")
        Map<String, String> u = (Map<String, String>) req.getAttribute(MpAuthFilter.ATTR_USER);
        return u;
    }

    private String uid(HttpServletRequest req) {
        Map<String, String> u = user(req);
        return u == null ? "" : u.get("user_id");
    }

    /** 管理员看全部数据；其余人只看自己负责/参与的范围。 */
    private boolean all(HttpServletRequest req) {
        Map<String, String> u = user(req);
        return u != null && "ADMIN".equals(u.get("role_code"));
    }

    private int size(HttpServletRequest req) throws IOException {
        int size = intParam(req, "size", DEFAULT_SIZE);
        if (size <= 0) {
            size = DEFAULT_SIZE;
        }
        return Math.min(size, 50);
    }

    private long longOf(String s) {
        if (s == null || s.trim().isEmpty() || "null".equals(s)) {
            return 0L;
        }
        try {
            return (long) Double.parseDouble(s.trim());
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    private String[] segs(HttpServletRequest req) {
        String p = req.getPathInfo();
        if (p == null) {
            return new String[0];
        }
        while (p.startsWith("/")) {
            p = p.substring(1);
        }
        while (p.endsWith("/")) {
            p = p.substring(0, p.length() - 1);
        }
        return p.isEmpty() ? new String[0] : p.split("/");
    }

    private int intParam(HttpServletRequest req, String key, int def) throws IOException {
        String v = param(req, key);
        if (v == null || v.trim().isEmpty()) {
            return def;
        }
        try {
            return Integer.parseInt(v.trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private boolean boolParam(HttpServletRequest req, String key, boolean def) throws IOException {
        String v = param(req, key);
        if (v == null || v.trim().isEmpty()) {
            return def;
        }
        String s = v.trim().toLowerCase();
        return "true".equals(s) || "1".equals(s) || "yes".equals(s);
    }

    /** 取参数：优先表单/查询串，其次 JSON body（body 只读一次，缓存在 attribute 里）。 */
    private String param(HttpServletRequest req, String key) throws IOException {
        String v = req.getParameter(key);
        if (v != null && !v.trim().isEmpty()) {
            return v.trim();
        }
        String json = Json.pick(body(req), key);
        return json == null ? "" : json.trim();
    }

    private String body(HttpServletRequest req) throws IOException {
        Object cached = req.getAttribute("mpBody");
        if (cached != null) {
            return (String) cached;
        }
        StringBuilder sb = new StringBuilder();
        BufferedReader br = req.getReader();
        char[] buf = new char[512];
        int n;
        while ((n = br.read(buf)) > 0) {
            sb.append(buf, 0, n);
        }
        String s = sb.toString();
        req.setAttribute("mpBody", s);
        return s;
    }

    private String ip(HttpServletRequest req) {
        String xff = req.getHeader("X-Forwarded-For");
        if (xff != null && !xff.trim().isEmpty()) {
            return xff.split(",")[0].trim();
        }
        return req.getRemoteAddr();
    }

    private void paged(HttpServletResponse resp, List<Map<String, String>> rows, long total,
                       int page, int size) throws IOException {
        Json data = Json.obj()
                .put("page", (long) page)
                .put("size", (long) size)
                .put("total", total)
                .put("hasMore", (long) page * size < total)
                .putRows("list", rows);
        ok(resp, data);
    }

    private void ok(HttpServletResponse resp, Json data) throws IOException {
        resp.setStatus(200);
        write(resp, Json.obj().put("code", 200).put("message", "ok")
                .raw("data", data.done()).done());
    }

    private void fail(HttpServletResponse resp, int httpStatus, int code, String msg) throws IOException {
        resp.setStatus(httpStatus);
        write(resp, Json.obj().put("code", code).put("message", msg)
                .put("data", (String) null).done());
    }

    private void write(HttpServletResponse resp, String json) throws IOException {
        resp.setContentType("application/json;charset=UTF-8");
        PrintWriter out = resp.getWriter();
        out.write(json);
        out.flush();
    }
}
