package pm.web;

import pm.dao.ChangeDao;
import pm.dao.Db;
import pm.dao.LogDao;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// 变更管理（FR-12）：
// PM-198 新增变更申请、PM-199 删除未提交草稿、PM-200 修改范围与影响评估、
// PM-201 按项目/类型/审批状态组合查询与分页、PM-202 导入变更申请 Excel 清单、
// PM-203 导出变更台账 Excel、PM-204 打印变更申请审批单、
// PM-205 按类型统计变更数量与影响、PM-206 查看变更详情含审批链
// 路由：/change?action=list|addForm|view|editForm|importForm|template|export|print|stat（GET）
//       create|update|delete|import（POST）
public class ChangeServlet extends HttpServlet {

    // 变更列表每页条数（PM-201 分页）
    private static final int PAGE_SIZE = 10;

    // 单次导入最大数据行数（PM-202，与用户批量导入保持一致）
    private static final int MAX_IMPORT_ROWS = 500;

    // 导入模板表头（PM-202 模板校验与页面示例共用）
    private static final List<String> IMPORT_HEADERS = Arrays.asList(
            "项目编号", "变更类型", "变更标题", "申请原因", "变更范围说明", "影响评估");

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        req.setCharacterEncoding("UTF-8");
        String action = Web.p(req, "action");
        if (action.isEmpty()) {
            action = "list";
        }
        String uid = Web.uid(req);
        boolean admin = Web.isAdmin(req);

        if ("addForm".equals(action)) {
            if (Web.isViewer(req)) {
                redirect(req, resp, "/change?action=list", "查看者不能新增变更申请");
                return;
            }
            req.setAttribute("mode", "add");
            req.setAttribute("projects", ProjectDao.forSelect(uid, admin));
            req.getRequestDispatcher("/change/form.jsp").forward(req, resp);
            return;
        }

        if ("view".equals(action)) {
            Map<String, String> row = ChangeDao.get(Web.p(req, "id"));
            if (row == null || !canView(req, row)) {
                redirect(req, resp, "/change?action=list", "变更申请不存在或无权查看");
                return;
            }
            req.setAttribute("row", row);
            req.setAttribute("chain", ChangeDao.chain(row.get("id")));
            req.setAttribute("logs", ChangeDao.auditTrail(row.get("id")));
            req.getRequestDispatcher("/change/view.jsp").forward(req, resp);
            return;
        }

        if ("editForm".equals(action)) {
            Map<String, String> row = ChangeDao.get(Web.p(req, "id"));
            if (row == null || !canView(req, row)) {
                redirect(req, resp, "/change?action=list", "变更申请不存在或无权查看");
                return;
            }
            if (!canEdit(req, row)) {
                redirect(req, resp, "/change?action=view&id=" + row.get("id"), "无权修改该变更申请");
                return;
            }
            if (!ChangeDao.STATUS_DRAFT.equals(row.get("status"))) {
                redirect(req, resp, "/change?action=view&id=" + row.get("id"),
                        "仅未提交的变更草稿可以修改范围与影响评估");
                return;
            }
            req.setAttribute("mode", "edit");
            req.setAttribute("row", row);
            req.getRequestDispatcher("/change/form.jsp").forward(req, resp);
            return;
        }

        // PM-202 导入页与模板下载：查看者只读，不提供导入
        if ("importForm".equals(action)) {
            if (Web.isViewer(req)) {
                redirect(req, resp, "/change?action=list", "查看者不能导入变更申请");
                return;
            }
            req.getRequestDispatcher("/change/import.jsp").forward(req, resp);
            return;
        }

        if ("template".equals(action)) {
            if (Web.isViewer(req)) {
                redirect(req, resp, "/change?action=list", "查看者不能导入变更申请");
                return;
            }
            XlsxUtil.download(resp, "变更申请导入模板.xlsx", "变更申请导入模板", IMPORT_HEADERS,
                    new ArrayList<List<String>>());
            return;
        }

        // PM-203 导出变更台账 Excel：沿用列表筛选与可见范围，导出全部命中行（不分页）
        if ("export".equals(action)) {
            export(req, resp, uid, admin);
            return;
        }

        // PM-204 打印变更申请审批单（主表 + 审批链 + 签章位）
        if ("print".equals(action)) {
            Map<String, String> row = ChangeDao.get(Web.p(req, "id"));
            if (row == null || !canView(req, row)) {
                redirect(req, resp, "/change?action=list", "变更申请不存在或无权查看");
                return;
            }
            req.setAttribute("row", row);
            req.setAttribute("chain", ChangeDao.chain(row.get("id")));
            req.setAttribute("printTime", new SimpleDateFormat("yyyy-MM-dd HH:mm").format(new Date()));
            req.setAttribute("printer", Web.uname(req));
            req.getRequestDispatcher("/change/print.jsp").forward(req, resp);
            return;
        }

        // PM-205 按变更类型统计数量与影响
        if ("stat".equals(action)) {
            req.setAttribute("stats", ChangeDao.statsByType(uid, admin));
            req.setAttribute("total", ChangeDao.count(uid, admin, "", "", ""));
            req.getRequestDispatcher("/change/stat.jsp").forward(req, resp);
            return;
        }

        // PM-201 列表：按项目/类型/审批状态组合过滤 + 分页（默认按 id 倒序，最新在前）
        // 参数不合法一律按“不限”处理，避免拼出脏 SQL
        String fProjectId = normProject(Web.p(req, "projectId"));
        String fType = normType(Web.p(req, "changeType"));
        String fStatus = normStatus(Web.p(req, "status"));
        long total = ChangeDao.count(uid, admin, fProjectId, fType, fStatus);
        int pages = (int) Math.ceil(total / (double) PAGE_SIZE);
        if (pages < 1) {
            pages = 1;
        }
        int page = Web.i(req, "page", 1);
        if (page < 1) {
            page = 1;
        }
        if (page > pages) {
            page = pages;
        }
        req.setAttribute("rows", ChangeDao.list(uid, admin, fProjectId, fType, fStatus, page, PAGE_SIZE));
        req.setAttribute("total", total);
        req.setAttribute("page", page);
        req.setAttribute("pages", pages);
        req.setAttribute("fProjectId", fProjectId);
        req.setAttribute("fType", fType);
        req.setAttribute("fStatus", fStatus);
        req.setAttribute("projects", ProjectDao.forSelect(uid, admin));
        req.getRequestDispatcher("/change/list.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        req.setCharacterEncoding("UTF-8");
        String action = Web.p(req, "action");
        String uid = Web.uid(req);
        String uname = Web.uname(req);
        boolean admin = Web.isAdmin(req);

        if ("create".equals(action)) {
            if (Web.isViewer(req)) {
                LogDao.write(uid, uname, "ADD", "change", "新增变更申请被拒绝：查看者无权限", Web.ip(req), "FAILED");
                redirect(req, resp, "/change?action=list", "查看者不能新增变更申请");
                return;
            }
            String projectId = Web.p(req, "projectId");
            String title = Web.p(req, "title");
            String type = Web.p(req, "changeType");
            String reason = Web.p(req, "reason");
            String scopeDesc = Web.p(req, "scopeDesc");
            String impact = Web.p(req, "impact");

            String error = null;
            if (!ProjectDao.canView(projectId, uid, admin)) {
                error = "无权在该项目下提交变更申请";
            }
            if (error == null) {
                error = ChangeDao.validate(projectId, title, type, reason, scopeDesc, impact);
            }
            if (error != null) {
                Map<String, String> form = new LinkedHashMap<String, String>();
                form.put("projectId", projectId);
                form.put("title", title);
                form.put("changeType", type);
                form.put("reason", reason);
                form.put("scopeDesc", scopeDesc);
                form.put("impact", impact);
                req.setAttribute("error", error);
                req.setAttribute("form", form);
                req.setAttribute("mode", "add");
                req.setAttribute("projects", ProjectDao.forSelect(uid, admin));
                req.getRequestDispatcher("/change/form.jsp").forward(req, resp);
                return;
            }

            long id = ChangeDao.create(projectId, title, type, reason, scopeDesc, impact, uid, uname);
            if (id <= 0) {
                redirect(req, resp, "/change?action=addForm", "保存失败，请稍后重试");
                return;
            }
            Map<String, String> row = ChangeDao.get(String.valueOf(id));
            String no = row == null ? ("#" + id) : row.get("change_no");
            LogDao.write(uid, uname, "ADD", "change:" + id,
                    "新增变更申请 " + no + "（" + ChangeDao.typeText(type) + "）：" + title, Web.ip(req));
            redirect(req, resp, "/change?action=view&id=" + id, "变更申请已保存为草稿，编号 " + no);
            return;
        }

        if ("update".equals(action)) {
            String id = Web.p(req, "id");
            Map<String, String> row = ChangeDao.get(id);
            if (row == null) {
                redirect(req, resp, "/change?action=list", "变更申请不存在或已删除");
                return;
            }
            if (!canEdit(req, row)) {
                LogDao.write(uid, uname, "UPDATE", "change:" + id, "修改变更申请被拒绝：无权操作", Web.ip(req), "FAILED");
                redirect(req, resp, "/change?action=view&id=" + id, "无权修改该变更申请");
                return;
            }
            if (!ChangeDao.STATUS_DRAFT.equals(row.get("status"))) {
                redirect(req, resp, "/change?action=view&id=" + id,
                        "仅未提交的变更草稿可以修改范围与影响评估");
                return;
            }
            // 字段白名单：只接收 scopeDesc 与 impact，其余 POST 字段一律忽略
            String newScope = Web.p(req, "scopeDesc");
            String newImpact = Web.p(req, "impact");
            String error = ChangeDao.validateScopeImpact(newScope, newImpact);
            if (error != null) {
                req.setAttribute("error", error);
                req.setAttribute("mode", "edit");
                req.setAttribute("row", row);
                req.setAttribute("formScope", newScope);
                req.setAttribute("formImpact", newImpact);
                req.getRequestDispatcher("/change/form.jsp").forward(req, resp);
                return;
            }
            String diff = ChangeDao.diff(row.get("scope_desc"), row.get("impact"), newScope, newImpact);
            if (diff.isEmpty()) {
                redirect(req, resp, "/change?action=view&id=" + id, "内容没有变化，未写入留痕");
                return;
            }
            int n = ChangeDao.updateScopeImpact(id, newScope, newImpact);
            if (n == 0) {
                redirect(req, resp, "/change?action=view&id=" + id,
                        "保存失败：该变更申请状态已变化，请刷新后重试");
                return;
            }
            LogDao.write(uid, uname, "UPDATE", "change:" + id,
                    "编辑变更申请 " + row.get("change_no") + "（白名单字段）：" + diff, Web.ip(req));
            redirect(req, resp, "/change?action=view&id=" + id, "变更范围与影响评估已保存，并记录留痕");
            return;
        }

        if ("delete".equals(action)) {
            String id = Web.p(req, "id");
            Map<String, String> row = ChangeDao.get(id);
            if (row == null) {
                redirect(req, resp, "/change?action=list", "变更申请不存在或已删除");
                return;
            }
            if (!canEdit(req, row)) {
                LogDao.write(uid, uname, "DELETE", "change:" + id,
                        "删除变更草稿被拒绝：无权操作", Web.ip(req), "FAILED");
                redirect(req, resp, "/change?action=view&id=" + id, "无权删除该变更申请");
                return;
            }
            String error = ChangeDao.deleteDraft(id, uid);
            if (error != null) {
                LogDao.write(uid, uname, "DELETE", "change:" + id,
                        "删除变更草稿 " + row.get("change_no") + " 被拒绝：" + error, Web.ip(req), "FAILED");
                redirect(req, resp, "/change?action=view&id=" + id, error);
                return;
            }
            LogDao.write(uid, uname, "DELETE", "change:" + id,
                    "删除变更草稿 " + row.get("change_no") + "：" + row.get("title"), Web.ip(req));
            redirect(req, resp, "/change?action=list", "变更草稿 " + row.get("change_no") + " 已删除");
            return;
        }

        // PM-202 导入变更申请 Excel 清单
        if ("import".equals(action)) {
            if (Web.isViewer(req)) {
                LogDao.write(uid, uname, "IMPORT", "change:batch",
                        "导入变更申请清单被拒绝：查看者无权限", Web.ip(req), "FAILED");
                redirect(req, resp, "/change?action=list", "查看者不能导入变更申请");
                return;
            }
            importChanges(req, resp);
            return;
        }

        resp.sendRedirect(req.getContextPath() + "/change?action=list");
    }

    // ---------------- PM-203：导出变更台账 Excel ----------------

    private void export(HttpServletRequest req, HttpServletResponse resp, String uid, boolean admin)
            throws IOException {
        String fProjectId = normProject(Web.p(req, "projectId"));
        String fType = normType(Web.p(req, "changeType"));
        String fStatus = normStatus(Web.p(req, "status"));
        List<Map<String, String>> rows = ChangeDao.listAll(uid, admin, fProjectId, fType, fStatus);

        List<String> headers = Arrays.asList("变更编号", "所属项目", "变更标题", "变更类型", "审批状态",
                "申请人", "申请原因", "变更范围说明", "影响评估", "引用次数", "创建时间", "提交时间", "最后修改时间");
        List<List<String>> data = new ArrayList<List<String>>();
        for (Map<String, String> r : rows) {
            List<String> line = new ArrayList<String>();
            line.add(r.get("change_no"));
            line.add((r.get("project_no") == null ? "" : r.get("project_no")) + " "
                    + (r.get("project_name") == null ? "" : r.get("project_name")));
            line.add(r.get("title"));
            line.add(ChangeDao.typeText(r.get("change_type")));
            line.add(ChangeDao.statusText(r.get("status")));
            line.add(r.get("applicant_name"));
            line.add(r.get("reason"));
            line.add(r.get("scope_desc"));
            line.add(r.get("impact"));
            line.add(r.get("ref_count"));
            line.add(r.get("create_time"));
            line.add(r.get("submit_time"));
            line.add(r.get("update_time"));
            data.add(line);
        }
        if (data.isEmpty()) {
            redirect(req, resp, "/change?action=list", "当前筛选条件没有可导出的变更申请");
            return;
        }

        XlsxUtil.download(resp, "变更台账-" + Db.today() + ".xlsx", "变更台账", headers, data);
        String filter = "项目=" + (fProjectId.isEmpty() ? "全部" : fProjectId)
                + "，类型=" + (fType.isEmpty() ? "全部" : ChangeDao.typeText(fType))
                + "，状态=" + (fStatus.isEmpty() ? "全部" : ChangeDao.statusText(fStatus));
        LogDao.write(uid, Web.uname(req), "EXPORT", "change:list",
                "导出变更台账 " + rows.size() + " 条（" + filter + "）", Web.ip(req));
    }

    // ---------------- PM-202：导入变更申请 Excel 清单 ----------------

    private void importChanges(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        List<Map<String, String>> receipts = new ArrayList<Map<String, String>>();
        int total = 0;
        int success = 0;
        int fail = 0;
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
                    error = "只支持 .xlsx 文件，请先下载导入模板";
                } else if (part.getSize() > 5L * 1024 * 1024) {
                    error = "导入文件不能超过 5MB";
                }
            }
        }

        if (error.isEmpty()) {
            try (InputStream in = part.getInputStream()) {
                List<List<String>> sheet = XlsxReader.read(in);
                String headerError = checkImportHeader(sheet);
                if (headerError != null) {
                    error = headerError;
                } else {
                    int dataRows = 0;
                    for (int i = 1; i < sheet.size(); i++) {
                        if (!blank(sheet.get(i))) {
                            dataRows++;
                        }
                    }
                    if (dataRows == 0) {
                        error = "模板中没有可导入的数据行（请从第 2 行起填写）";
                    } else if (dataRows > MAX_IMPORT_ROWS) {
                        error = "单次最多导入 " + MAX_IMPORT_ROWS + " 行（当前 " + dataRows + " 行）";
                    } else {
                        String uid = Web.uid(req);
                        String uname = Web.uname(req);
                        boolean admin = Web.isAdmin(req);
                        String ip = Web.ip(req);

                        for (int i = 1; i < sheet.size(); i++) {
                            List<String> r = sheet.get(i);
                            if (blank(r)) {
                                continue;
                            }
                            total++;
                            String projectKey = cell(r, 0);
                            String typeRaw = cell(r, 1);
                            String title = cell(r, 2);
                            String rowReason = cell(r, 3);
                            String scope = cell(r, 4);
                            String impact = cell(r, 5);

                            Map<String, String> project = null;
                            String err = "";
                            if (projectKey.isEmpty()) {
                                err = "项目编号为空";
                            } else {
                                project = ChangeDao.resolveProject(projectKey);
                                if (project == null) {
                                    err = "项目不存在或已删除：" + projectKey;
                                }
                            }
                            String typeCode = ChangeDao.typeCode(typeRaw);
                            if (err.isEmpty() && typeCode.isEmpty()) {
                                err = "变更类型无法识别（应为 范围变更/进度变更/需求变更/预算变更/其他，或 SCOPE/SCHEDULE/REQUIREMENT/COST/OTHER）";
                            }
                            if (err.isEmpty() && !ProjectDao.canView(project.get("id"), uid, admin)) {
                                err = "无权在该项目下提交变更申请";
                            }
                            if (err.isEmpty()) {
                                String v = ChangeDao.validate(project.get("id"), title, typeCode,
                                        rowReason, scope, impact);
                                if (v != null) {
                                    err = v;
                                }
                            }

                            String result = "FAIL";
                            String changeNo = "";
                            String message;
                            if (err.isEmpty()) {
                                long id = ChangeDao.create(project.get("id"), title, typeCode,
                                        rowReason, scope, impact, uid, uname);
                                if (id > 0) {
                                    Map<String, String> created = ChangeDao.get(String.valueOf(id));
                                    changeNo = created == null ? ("#" + id) : created.get("change_no");
                                    result = "SUCCESS";
                                    success++;
                                    message = "导入成功，已保存为草稿，编号 " + changeNo;
                                    LogDao.write(uid, uname, "IMPORT", "change:" + id,
                                            "导入变更申请 " + changeNo + "（" + ChangeDao.typeText(typeCode)
                                                    + "）：" + title, ip);
                                } else {
                                    fail++;
                                    message = "写入数据库失败，请稍后重试";
                                }
                            } else {
                                fail++;
                                message = err;
                            }

                            Map<String, String> rec = new LinkedHashMap<String, String>();
                            rec.put("row", String.valueOf(i + 1));
                            rec.put("project", projectKey);
                            rec.put("type", typeRaw);
                            rec.put("title", title);
                            rec.put("result", result);
                            rec.put("changeNo", changeNo);
                            rec.put("message", message);
                            receipts.add(rec);
                        }

                        LogDao.write(uid, uname, "IMPORT", "change:batch",
                                "导入变更申请清单 " + fileName + "：共 " + total + " 行，成功 " + success
                                        + " 行，失败 " + fail + " 行", ip);
                    }
                }
            } catch (Exception e) {
                String m = e.getMessage();
                error = "文件解析失败：" + (m == null || m.trim().isEmpty() ? e.getClass().getSimpleName() : m);
            }
        }

        req.setAttribute("total", total);
        req.setAttribute("success", success);
        req.setAttribute("fail", fail);
        req.setAttribute("receipts", receipts);
        req.setAttribute("error", error);
        req.setAttribute("fileName", fileName);
        req.getRequestDispatcher("/change/import.jsp").forward(req, resp);
    }

    // 模板校验：表头必须与模板完全一致（列名、顺序、列数）
    private String checkImportHeader(List<List<String>> sheet) {
        if (sheet.isEmpty()) {
            return "Excel 文件为空";
        }
        List<String> header = sheet.get(0);
        for (int i = 0; i < IMPORT_HEADERS.size(); i++) {
            String v = i < header.size() ? header.get(i).trim() : "";
            if (!IMPORT_HEADERS.get(i).equals(v)) {
                return "模板表头不匹配：第 " + (i + 1) + " 列应为「" + IMPORT_HEADERS.get(i)
                        + "」，当前为「" + v + "」；请重新下载导入模板";
            }
        }
        for (int i = IMPORT_HEADERS.size(); i < header.size(); i++) {
            if (!header.get(i).trim().isEmpty()) {
                return "模板列数超出要求（应为 " + IMPORT_HEADERS.size() + " 列），请重新下载导入模板";
            }
        }
        return null;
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

    // 查询参数统一收敛：非法值按“不限”处理
    private static String normProject(String v) {
        return Db.isId(v) ? v : "";
    }

    private static String normType(String v) {
        return ChangeDao.validType(v) ? v : "";
    }

    private static String normStatus(String v) {
        return ChangeDao.validStatus(v) ? v : "";
    }

    // 可见性：管理员全部；其他人看自己提交的、或自己能查看的项目下的
    private boolean canView(HttpServletRequest req, Map<String, String> row) {
        String uid = Web.uid(req);
        if (Web.isAdmin(req)) {
            return true;
        }
        if (uid != null && !uid.isEmpty() && uid.equals(row.get("applicant_id"))) {
            return true;
        }
        return ProjectDao.canView(row.get("project_id"), uid, false);
    }

    // 可编辑/删除：管理员、项目经理或申请人本人
    private boolean canEdit(HttpServletRequest req, Map<String, String> row) {
        String uid = Web.uid(req);
        if (Web.isPm(req)) {
            return true;
        }
        return uid != null && !uid.isEmpty() && uid.equals(row.get("applicant_id"));
    }

    private void redirect(HttpServletRequest req, HttpServletResponse resp,
                          String path, String msg) throws IOException {
        String sep = path.contains("?") ? "&" : "?";
        resp.sendRedirect(req.getContextPath() + path + sep
                + "msg=" + URLEncoder.encode(msg == null ? "" : msg, "UTF-8"));
    }
}
