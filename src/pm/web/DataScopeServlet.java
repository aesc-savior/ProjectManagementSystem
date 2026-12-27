package pm.web;

import pm.dao.DataScopeDao;
import pm.dao.Db;
import pm.dao.LogDao;
import pm.util.DataScopeUtil;
import pm.util.XlsxReader;
import pm.util.XlsxUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.MultipartConfig;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.Part;

import java.io.IOException;
import java.io.InputStream;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 模块 20 数据权限与行级过滤。
 * /datascope?action=list|addForm|editForm|importForm|template|export|print|stats|trial|regions
 * POST create|update|delete|import|saveRegion
 */
@WebServlet("/datascope")
@MultipartConfig(maxFileSize = 5242880, maxRequestSize = 6291456, fileSizeThreshold = 1048576)
public class DataScopeServlet extends HttpServlet {

    private static final int MAX_IMPORT_ROWS = 500;

    private static final List<String> IMPORT_HEADERS = Arrays.asList(
            "角色", "维度", "范围值", "生效开始", "生效结束", "可见字段", "脱敏字段", "备注");

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        req.setCharacterEncoding("UTF-8");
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
                form(req, resp, null);
            } else if ("editForm".equals(action)) {
                Map<String, String> r = DataScopeDao.rule(Web.p(req, "id"));
                if (r == null) {
                    redirect(req, resp, "/datascope?action=list", "规则不存在");
                    return;
                }
                form(req, resp, r);
            } else if ("importForm".equals(action)) {
                req.setAttribute("importHeaders", IMPORT_HEADERS);
                req.getRequestDispatcher("/WEB-INF/datascope/import.jsp").forward(req, resp);
            } else if ("template".equals(action)) {
                XlsxUtil.download(resp, "数据权限授权矩阵模板.xlsx", "授权矩阵",
                        IMPORT_HEADERS, new ArrayList<List<String>>());
            } else if ("export".equals(action)) {
                export(req, resp);
            } else if ("print".equals(action)) {
                print(req, resp);
            } else if ("stats".equals(action)) {
                req.setAttribute("roleStats", DataScopeDao.roleStats());
                req.setAttribute("intercepts", DataScopeDao.recentIntercepts(30));
                req.getRequestDispatcher("/WEB-INF/datascope/stats.jsp").forward(req, resp);
            } else if ("trial".equals(action)) {
                trial(req, resp);
            } else if ("regions".equals(action)) {
                regions(req, resp);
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
        if (!Web.isAdmin(req)) {
            deny(req, resp);
            return;
        }
        String action = Web.p(req, "action");
        try {
            if ("create".equals(action)) {
                create(req, resp);
            } else if ("update".equals(action)) {
                update(req, resp);
            } else if ("delete".equals(action)) {
                delete(req, resp);
            } else if ("import".equals(action)) {
                importExcel(req, resp);
            } else if ("saveRegion".equals(action)) {
                saveRegion(req, resp);
            } else {
                redirect(req, resp, "/datascope?action=list", "");
            }
        } catch (Exception e) {
            throw new ServletException(e);
        }
    }

    // ---------------- 规则列表 / 表单 ----------------

    private void list(HttpServletRequest req, HttpServletResponse resp) throws Exception {
        String fRole = Web.p(req, "fRole");
        String fDim = Web.p(req, "fDim");
        req.setAttribute("rules", DataScopeDao.rules(fRole, fDim));
        req.setAttribute("logs", DataScopeDao.logs(50));
        req.setAttribute("fRole", fRole);
        req.setAttribute("fDim", fDim);
        req.getRequestDispatcher("/WEB-INF/datascope/list.jsp").forward(req, resp);
    }

    private void form(HttpServletRequest req, HttpServletResponse resp, Map<String, String> rule)
            throws Exception {
        req.setAttribute("rule", rule);
        req.setAttribute("edit", Boolean.valueOf(rule != null));
        req.setAttribute("projects", Db.query("select id,project_no,name from pm_project"
                + " where del_flag=0 order by id"));
        req.getRequestDispatcher("/WEB-INF/datascope/form.jsp").forward(req, resp);
    }

    private void create(HttpServletRequest req, HttpServletResponse resp) throws Exception {
        String role = DataScopeUtil.roleCode(Web.p(req, "roleCode"));
        String dim = DataScopeUtil.dimCode(Web.p(req, "dimType"));
        String error = "";
        if (role.isEmpty()) {
            error = "请选择有效角色（系统管理员/项目经理/项目成员/查看者）";
        } else if (dim.isEmpty()) {
            error = "请选择有效数据维度（部门/区域/本人/自定义项目）";
        }
        RuleInput in = null;
        FieldSelection fs = null;
        if (error.isEmpty()) {
            in = parseRuleInput(dim, Web.p(req, "dimValue"), Web.p(req, "effectStart"),
                    Web.p(req, "effectEnd"), Web.p(req, "remark"));
            if (in.error != null) {
                error = in.error;
            }
        }
        if (error.isEmpty()) {
            fs = readFields(req);
            if (fs.error != null) {
                error = fs.error;
            }
        }
        if (error.isEmpty() && DataScopeDao.ruleByRoleDim(role, dim) != null) {
            error = "同一角色同一维度已存在规则，请编辑已有规则";
        }
        if (!error.isEmpty()) {
            redirect(req, resp, "/datascope?action=addForm", error);
            return;
        }
        long id = DataScopeDao.insertRule(role, dim, in.value, in.start, in.end, in.remark, Web.uname(req));
        String fieldError = DataScopeDao.saveFields(String.valueOf(id), fs.visible, fs.masked);
        if (fieldError != null) {
            DataScopeDao.deleteRule(String.valueOf(id));
            redirect(req, resp, "/datascope?action=addForm", fieldError);
            return;
        }
        Map<String, String> saved = DataScopeDao.rule(String.valueOf(id));
        DataScopeDao.log(String.valueOf(id), "ADD", "datascope:" + id, "",
                DataScopeDao.ruleText(saved), Web.uid(req), Web.uname(req), Web.ip(req));
        LogDao.write(Web.uid(req), Web.uname(req), "ADD", "datascope:" + id,
                "新增数据权限规则：" + DataScopeUtil.roleText(role) + " / " + DataScopeUtil.dimText(dim),
                Web.ip(req));
        redirect(req, resp, "/datascope?action=list", "规则已保存并留痕");
    }

    private void update(HttpServletRequest req, HttpServletResponse resp) throws Exception {
        String id = Web.p(req, "id");
        Map<String, String> old = DataScopeDao.rule(id);
        if (old == null) {
            redirect(req, resp, "/datascope?action=list", "规则不存在");
            return;
        }
        // 可改字段白名单：只改范围值、生效时段、可见/脱敏字段、备注；角色与维度不可改
        String dim = old.get("dim_type");
        RuleInput in = parseRuleInput(dim, Web.p(req, "dimValue"), Web.p(req, "effectStart"),
                Web.p(req, "effectEnd"), Web.p(req, "remark"));
        if (in.error != null) {
            redirect(req, resp, "/datascope?action=editForm&id=" + id, in.error);
            return;
        }
        FieldSelection fs = readFields(req);
        if (fs.error != null) {
            redirect(req, resp, "/datascope?action=editForm&id=" + id, fs.error);
            return;
        }
        DataScopeDao.updateRule(id, in.value, in.start, in.end, in.remark, Web.uname(req));
        String fieldError = DataScopeDao.saveFields(id, fs.visible, fs.masked);
        if (fieldError != null) {
            redirect(req, resp, "/datascope?action=editForm&id=" + id, fieldError);
            return;
        }
        Map<String, String> saved = DataScopeDao.rule(id);
        DataScopeDao.log(id, "UPDATE", "datascope:" + id, DataScopeDao.ruleText(old),
                DataScopeDao.ruleText(saved), Web.uid(req), Web.uname(req), Web.ip(req));
        LogDao.write(Web.uid(req), Web.uname(req), "UPDATE", "datascope:" + id,
                "修改数据权限规则：" + DataScopeUtil.roleText(saved.get("role_code")) + " / "
                        + DataScopeUtil.dimText(saved.get("dim_type")), Web.ip(req));
        redirect(req, resp, "/datascope?action=list", "规则已更新并留痕");
    }

    private void delete(HttpServletRequest req, HttpServletResponse resp) throws Exception {
        String id = Web.p(req, "id");
        Map<String, String> old = DataScopeDao.rule(id);
        if (old == null) {
            redirect(req, resp, "/datascope?action=list", "规则不存在");
            return;
        }
        DataScopeDao.deleteRule(id);
        DataScopeDao.log(id, "DELETE", "datascope:" + id, DataScopeDao.ruleText(old), "",
                Web.uid(req), Web.uname(req), Web.ip(req));
        LogDao.write(Web.uid(req), Web.uname(req), "DELETE", "datascope:" + id,
                "删除数据权限规则：" + DataScopeUtil.roleText(old.get("role_code")) + " / "
                        + DataScopeUtil.dimText(old.get("dim_type")), Web.ip(req));
        redirect(req, resp, "/datascope?action=list", "规则已删除并留痕");
    }

    // ---------------- 输入校验 ----------------

    private static class RuleInput {
        String value = "";
        String start = "";
        String end = "";
        String remark = "";
        String error;
    }

    private RuleInput parseRuleInput(String dim, String rawValue, String startRaw, String endRaw,
                                     String remark) {
        RuleInput in = new RuleInput();
        DataScopeDao.ValueResult vr = DataScopeDao.normalizeRuleValue(dim, rawValue);
        if (vr.error != null) {
            in.error = vr.error;
            return in;
        }
        in.value = vr.value;
        String start = DataScopeUtil.normalizeDate(startRaw, false);
        String end = DataScopeUtil.normalizeDate(endRaw, true);
        if (start == null) {
            in.error = "生效开始时间格式不正确（应为 yyyy-MM-dd）";
            return in;
        }
        if (end == null) {
            in.error = "生效结束时间格式不正确（应为 yyyy-MM-dd）";
            return in;
        }
        if (!start.isEmpty() && !end.isEmpty() && start.compareTo(end) > 0) {
            in.error = "生效结束时间不能早于生效开始时间";
            return in;
        }
        in.start = start;
        in.end = end;
        in.remark = remark == null ? "" : remark.trim();
        if (in.remark.length() > 500) {
            in.error = "备注不能超过 500 个字符";
        }
        return in;
    }

    private static class FieldSelection {
        List<String> visible = new ArrayList<String>();
        List<String> masked = new ArrayList<String>();
        String error;
    }

    private FieldSelection readFields(HttpServletRequest req) {
        FieldSelection fs = new FieldSelection();
        List<String> visible = new ArrayList<String>();
        List<String> masked = new ArrayList<String>();
        String[] vis = req.getParameterValues("visibleFields");
        String[] msk = req.getParameterValues("maskedFields");
        String err = addFieldValues(visible, vis, "可见字段");
        if (err == null) {
            err = addFieldValues(masked, msk, "脱敏字段");
        }
        if (err != null) {
            fs.error = err;
            return fs;
        }
        fs.visible = visible;
        fs.masked = masked;
        fs.error = normalizeFields(fs);
        return fs;
    }

    private String addFieldValues(List<String> target, String[] values, String label) {
        if (values == null) {
            return null;
        }
        for (String raw : values) {
            List<String> parsed = DataScopeUtil.parseFieldList(raw);
            if (parsed == null) {
                return label + "包含无法识别的字段：" + raw;
            }
            for (String f : parsed) {
                if (!target.contains(f)) {
                    target.add(f);
                }
            }
        }
        return null;
    }

    /** 校验并规范化字段选择；空可见+空脱敏=全部字段可见。 */
    private String normalizeFields(FieldSelection fs) {
        List<String> visible = DataScopeUtil.orderFields(fs.visible);
        List<String> masked = DataScopeUtil.orderFields(fs.masked);
        if (visible.isEmpty() && !masked.isEmpty()) {
            visible = DataScopeUtil.allFields();
        }
        for (String m : masked) {
            if (!visible.contains(m)) {
                return "脱敏字段必须在可见字段内：" + DataScopeUtil.fieldText(m);
            }
        }
        fs.visible = visible;
        fs.masked = masked;
        return null;
    }

    // ---------------- 导入授权矩阵 ----------------

    private void importExcel(HttpServletRequest req, HttpServletResponse resp) throws Exception {
        String error = "";
        String fileName = "";
        List<Map<String, String>> results = new ArrayList<Map<String, String>>();
        int total = 0;
        int success = 0;
        int conflict = 0;
        int fail = 0;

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
                if (sheet.isEmpty()) {
                    error = "导入文件为空";
                } else if (sheet.get(0).size() < IMPORT_HEADERS.size()) {
                    error = "表头列数不足，应有 8 列：" + joinHeaders();
                } else {
                    for (int i = 0; i < IMPORT_HEADERS.size(); i++) {
                        if (!IMPORT_HEADERS.get(i).equals(cell(sheet.get(0), i))) {
                            error = "表头第 " + (i + 1) + " 列应为「" + IMPORT_HEADERS.get(i) + "」";
                            break;
                        }
                    }
                }
                if (error.isEmpty()) {
                    Set<String> existing = new HashSet<String>();
                    for (Map<String, String> r : DataScopeDao.rules("", "")) {
                        existing.add(r.get("role_code") + "|" + r.get("dim_type"));
                    }
                    for (int i = 1; i < sheet.size(); i++) {
                        List<String> row = sheet.get(i);
                        if (blank(row)) {
                            continue;
                        }
                        total++;
                        if (total > MAX_IMPORT_ROWS) {
                            error = "单次最多导入 " + MAX_IMPORT_ROWS + " 行";
                            break;
                        }
                        Map<String, String> res = new LinkedHashMap<String, String>();
                        String role = DataScopeUtil.roleCode(cell(row, 0));
                        String dim = DataScopeUtil.dimCode(cell(row, 1));
                        res.put("row", String.valueOf(i + 1));
                        res.put("role", cell(row, 0));
                        res.put("dim", cell(row, 1));
                        res.put("value", cell(row, 2));
                        res.put("period", dateText(cell(row, 3)) + " ~ " + dateText(cell(row, 4)));
                        res.put("conflict", "0");
                        res.put("status", "成功");
                        res.put("reason", "");

                        if (role.isEmpty()) {
                            res.put("status", "失败");
                            res.put("reason", "角色无法识别");
                            fail++;
                            results.add(res);
                            continue;
                        }
                        if (dim.isEmpty()) {
                            res.put("status", "失败");
                            res.put("reason", "维度无法识别");
                            fail++;
                            results.add(res);
                            continue;
                        }
                        String key = role + "|" + dim;
                        if (existing.contains(key)) {
                            res.put("status", "冲突");
                            res.put("conflict", "1");
                            res.put("reason", "同一角色同一维度已存在规则（以已有规则为准）");
                            conflict++;
                            results.add(res);
                            continue;
                        }
                        RuleInput input = parseRuleInput(dim, cell(row, 2), cell(row, 3),
                                cell(row, 4), cell(row, 7));
                        if (input.error != null) {
                            res.put("status", "失败");
                            res.put("reason", input.error);
                            fail++;
                            results.add(res);
                            continue;
                        }
                        List<String> vis = DataScopeUtil.parseFieldList(cell(row, 5));
                        List<String> msk = DataScopeUtil.parseFieldList(cell(row, 6));
                        if (vis == null || msk == null) {
                            res.put("status", "失败");
                            res.put("reason", "可见字段/脱敏字段包含无法识别的字段");
                            fail++;
                            results.add(res);
                            continue;
                        }
                        FieldSelection fs = new FieldSelection();
                        fs.visible = vis;
                        fs.masked = msk;
                        String ferr = normalizeFields(fs);
                        if (ferr != null) {
                            res.put("status", "失败");
                            res.put("reason", ferr);
                            fail++;
                            results.add(res);
                            continue;
                        }
                        long id = DataScopeDao.insertRule(role, dim, input.value, input.start, input.end,
                                input.remark, Web.uname(req));
                        String fieldError = DataScopeDao.saveFields(String.valueOf(id), fs.visible, fs.masked);
                        if (fieldError != null) {
                            DataScopeDao.deleteRule(String.valueOf(id));
                            res.put("status", "失败");
                            res.put("reason", fieldError);
                            fail++;
                            results.add(res);
                            continue;
                        }
                        existing.add(key);
                        Map<String, String> saved = DataScopeDao.rule(String.valueOf(id));
                        DataScopeDao.log(String.valueOf(id), "ADD", "datascope:" + id, "",
                                DataScopeDao.ruleText(saved), Web.uid(req), Web.uname(req), Web.ip(req));
                        success++;
                        res.put("status", "成功");
                        res.put("reason", "已新增，规则ID=" + id);
                        res.put("id", String.valueOf(id));
                        results.add(res);
                    }
                }
            } catch (IOException e) {
                error = "文件解析失败：" + e.getMessage();
            }
        }

        if (error.isEmpty()) {
            LogDao.write(Web.uid(req), Web.uname(req), "IMPORT", "datascope:matrix",
                    "导入授权矩阵：成功 " + success + " 行，冲突 " + conflict + " 行，失败 " + fail
                            + " 行", Web.ip(req));
        }
        req.setAttribute("rows", results);
        req.setAttribute("total", total);
        req.setAttribute("success", success);
        req.setAttribute("conflict", conflict);
        req.setAttribute("fail", fail);
        req.setAttribute("error", error);
        req.setAttribute("fileName", fileName);
        req.setAttribute("importHeaders", IMPORT_HEADERS);
        req.getRequestDispatcher("/WEB-INF/datascope/import.jsp").forward(req, resp);
    }

    // ---------------- 导出 / 打印 / 统计 / 试算 / 区域 ----------------

    private void export(HttpServletRequest req, HttpServletResponse resp) throws Exception {
        String fRole = Web.p(req, "fRole");
        String fDim = Web.p(req, "fDim");
        List<Map<String, String>> rules = DataScopeDao.rules(fRole, fDim);
        List<String> headers = Arrays.asList("规则ID", "角色", "维度", "授权范围", "生效开始", "生效结束",
                "状态", "可见字段", "脱敏字段", "授权人", "授权时间", "最近修改人", "最近修改时间", "备注");
        List<List<String>> data = new ArrayList<List<String>>();
        for (Map<String, String> r : rules) {
            List<String> line = new ArrayList<String>();
            line.add(r.get("id"));
            line.add(DataScopeUtil.roleText(r.get("role_code")));
            line.add(DataScopeUtil.dimText(r.get("dim_type")));
            line.add(r.get("value_text"));
            line.add(r.get("effect_start"));
            line.add(r.get("effect_end"));
            line.add(r.get("status"));
            line.add(r.get("visible_field_text") == null || r.get("visible_field_text").isEmpty()
                    ? "全部字段" : r.get("visible_field_text"));
            line.add(r.get("masked_field_text") == null || r.get("masked_field_text").isEmpty()
                    ? "无" : r.get("masked_field_text"));
            line.add(r.get("creator"));
            line.add(r.get("create_time"));
            line.add(r.get("updater"));
            line.add(r.get("update_time"));
            line.add(r.get("remark"));
            data.add(line);
        }
        XlsxUtil.download(resp, "数据权限清单-" + Db.today() + ".xlsx", "数据权限清单", headers, data);
        LogDao.write(Web.uid(req), Web.uname(req), "EXPORT", "datascope:list",
                "导出数据权限清单 " + rules.size() + " 条", Web.ip(req));
    }

    private void print(HttpServletRequest req, HttpServletResponse resp) throws Exception {
        String id = Web.p(req, "id");
        Map<String, String> rule = DataScopeDao.rule(id);
        if (rule == null) {
            redirect(req, resp, "/datascope?action=list", "规则不存在");
            return;
        }
        req.setAttribute("rule", rule);
        req.setAttribute("noticeNo", "SQ-" + Db.today().replace("-", "") + "-" + id);
        req.setAttribute("printTime", Db.now());
        req.setAttribute("printer", Web.uname(req));
        DataScopeDao.log(id, "PRINT", "datascope:" + id, "", DataScopeDao.ruleText(rule),
                Web.uid(req), Web.uname(req), Web.ip(req));
        req.getRequestDispatcher("/WEB-INF/datascope/print.jsp").forward(req, resp);
    }

    private void trial(HttpServletRequest req, HttpServletResponse resp) throws Exception {
        req.setAttribute("users", Db.query("select id,login_id,user_name,role_code,dept_name"
                + " from pm_user where del_flag=0 order by id"));
        String userId = Web.p(req, "userId");
        req.setAttribute("fUserId", userId);
        if (!userId.isEmpty()) {
            Map<String, String> user = Db.queryOne("select id,login_id,user_name,role_code,dept_name"
                    + " from pm_user where id=" + (Db.isId(userId) ? userId : "0") + " and del_flag=0");
            if (user == null) {
                req.setAttribute("error", "用户不存在");
            } else {
                String role = user.get("role_code");
                List<Map<String, String>> rules = DataScopeDao.rules(role, "");
                Map<String, String> fieldPolicy = DataScopeDao.fieldPolicy(role);
                List<Map<String, String>> projects = DataScopeDao.trialProjects(userId, 500);
                DataScopeDao.applyFieldPolicy(projects, fieldPolicy);
                req.setAttribute("user", user);
                req.setAttribute("rules", rules);
                req.setAttribute("fieldPolicy", fieldPolicy);
                req.setAttribute("projects", projects);
                req.setAttribute("hitCount", String.valueOf(DataScopeDao.visibleProjectCount(userId)));
                boolean hasActive = false;
                for (Map<String, String> r : rules) {
                    if ("生效中".equals(r.get("status"))) {
                        hasActive = true;
                        break;
                    }
                }
                req.setAttribute("hasActiveRule", Boolean.valueOf(hasActive));
            }
        }
        req.getRequestDispatcher("/WEB-INF/datascope/trial.jsp").forward(req, resp);
    }

    private void regions(HttpServletRequest req, HttpServletResponse resp) throws Exception {
        String keyword = Web.p(req, "keyword");
        req.setAttribute("projects", DataScopeDao.projectsForRegion(keyword));
        req.setAttribute("fKeyword", keyword);
        req.getRequestDispatcher("/WEB-INF/datascope/regions.jsp").forward(req, resp);
    }

    private void saveRegion(HttpServletRequest req, HttpServletResponse resp) throws Exception {
        String id = Web.p(req, "id");
        String region = Web.p(req, "regionName");
        String keyword = Web.p(req, "keyword");
        Map<String, String> old = Db.isId(id)
                ? Db.queryOne("select region_name from pm_project where id=" + id) : null;
        String error = DataScopeDao.updateRegion(id, region);
        if (error != null) {
            redirect(req, resp, "/datascope?action=regions&keyword=" + Web.enc(keyword), error);
            return;
        }
        String before = old == null ? "" : old.get("region_name");
        DataScopeDao.log("0", "REGION_UPDATE", "project:" + id, before, region,
                Web.uid(req), Web.uname(req), Web.ip(req));
        LogDao.write(Web.uid(req), Web.uname(req), "UPDATE", "project:" + id,
                "设置项目区域：" + (region == null || region.isEmpty() ? "（清空）" : region), Web.ip(req));
        redirect(req, resp, "/datascope?action=regions&keyword=" + Web.enc(keyword),
                "项目区域已保存并留痕");
    }

    // ---------------- 工具 ----------------

    private static boolean blank(List<String> row) {
        if (row == null) {
            return true;
        }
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

    private static String dateText(String v) {
        return v == null || v.trim().isEmpty() ? "不限" : v.trim();
    }

    private static String joinHeaders() {
        StringBuilder sb = new StringBuilder();
        for (String h : IMPORT_HEADERS) {
            if (sb.length() > 0) {
                sb.append("、");
            }
            sb.append(h);
        }
        return sb.toString();
    }

    private void deny(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        resp.sendRedirect(req.getContextPath() + "/home/index.jsp?msg="
                + Web.enc("只有系统管理员可以维护数据权限"));
    }

    private void redirect(HttpServletRequest req, HttpServletResponse resp,
                          String path, String msg) throws IOException {
        String sep = path.contains("?") ? "&" : "?";
        resp.sendRedirect(req.getContextPath() + path + sep + "msg="
                + URLEncoder.encode(msg == null ? "" : msg, "UTF-8"));
    }
}
