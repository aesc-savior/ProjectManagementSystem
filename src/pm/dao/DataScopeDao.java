package pm.dao;

import pm.util.DataScopeUtil;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 模块 20 数据权限与行级过滤。
 *
 * 规则按“角色 × 维度”配置，同一角色同一维度唯一。多个生效规则取并集；
 * 某角色没有任何规则时沿用旧口径（管理员看全部，其他角色看负责人/成员项目）；
 * 某角色存在规则但当前没有生效规则时，该角色看不到任何项目。
 */
public class DataScopeDao {

    private static final String RULE_COLS =
            "id,role_code,dim_type,dim_value,effect_start,effect_end,remark,creator,create_time,updater,update_time";

    // ---------------- 基础读取 ----------------

    public static String roleOf(String uid) {
        if (!Db.isId(uid)) {
            return "";
        }
        Map<String, String> row = Db.queryOne("select role_code from pm_user where id=" + uid
                + " and del_flag=0");
        return row == null ? "" : row.get("role_code");
    }

    /** 某角色某维度的原始规则（未附加字段信息），供行级过滤快速使用。 */
    private static List<Map<String, String>> rawRules(String role) {
        return Db.query("select " + RULE_COLS + " from pm_data_scope where role_code='"
                + Db.esc(role) + "' order by field(dim_type,'DEPT','REGION','SELF','CUSTOM'), id");
    }

    /** 规则列表（页面用，已附加字段、状态、中文值）。 */
    public static List<Map<String, String>> rules(String role, String dim) {
        StringBuilder sql = new StringBuilder("select " + RULE_COLS + " from pm_data_scope where 1=1");
        if (role != null && !role.trim().isEmpty()) {
            sql.append(" and role_code='").append(Db.esc(role)).append("'");
        }
        if (dim != null && !dim.trim().isEmpty()) {
            sql.append(" and dim_type='").append(Db.esc(dim)).append("'");
        }
        sql.append(" order by field(role_code,'ADMIN','PM','MEMBER','VIEWER'),")
                .append(" field(dim_type,'DEPT','REGION','SELF','CUSTOM'), id");
        List<Map<String, String>> rows = Db.query(sql.toString());
        for (Map<String, String> r : rows) {
            decorate(r);
        }
        return rows;
    }

    public static Map<String, String> rule(String id) {
        if (!Db.isId(id)) {
            return null;
        }
        Map<String, String> row = Db.queryOne("select " + RULE_COLS + " from pm_data_scope where id=" + id);
        if (row != null) {
            decorate(row);
        }
        return row;
    }

    public static Map<String, String> ruleByRoleDim(String role, String dim) {
        Map<String, String> row = Db.queryOne("select " + RULE_COLS + " from pm_data_scope"
                + " where role_code='" + Db.esc(role) + "' and dim_type='" + Db.esc(dim) + "' limit 1");
        if (row != null) {
            decorate(row);
        }
        return row;
    }

    public static List<Map<String, String>> fields(String scopeId) {
        if (!Db.isId(scopeId)) {
            return new ArrayList<Map<String, String>>();
        }
        return Db.query("select id,scope_id,field_name,mask_type from pm_data_scope_field"
                + " where scope_id=" + scopeId + " order by id");
    }

    private static void decorate(Map<String, String> r) {
        List<Map<String, String>> fs = fields(r.get("id"));
        List<String> visible = new ArrayList<String>();
        List<String> masked = new ArrayList<String>();
        for (Map<String, String> f : fs) {
            visible.add(f.get("field_name"));
            if ("MASK".equals(f.get("mask_type"))) {
                masked.add(f.get("field_name"));
            }
        }
        List<String> orderedVisible = DataScopeUtil.orderFields(visible);
        List<String> orderedMasked = DataScopeUtil.orderFields(masked);
        r.put("visible_fields", DataScopeUtil.join(orderedVisible));
        r.put("masked_fields", DataScopeUtil.join(orderedMasked));
        r.put("visible_field_text", fieldText(orderedVisible));
        r.put("masked_field_text", fieldText(orderedMasked));
        String dim = r.get("dim_type");
        String value = r.get("dim_value");
        if ("SELF".equals(dim)) {
            r.put("value_text", "本人负责/参与的项目");
        } else if (value == null || value.trim().isEmpty()) {
            r.put("value_text", "（未设置）");
        } else {
            r.put("value_text", value);
        }
        r.put("status", statusOf(r));
    }

    private static String fieldText(List<String> fields) {
        StringBuilder sb = new StringBuilder();
        for (String f : fields) {
            if (sb.length() > 0) {
                sb.append("、");
            }
            sb.append(DataScopeUtil.fieldText(f));
        }
        return sb.toString();
    }

    public static String statusOf(Map<String, String> r) {
        String now = Db.now();
        String start = r.get("effect_start");
        String end = r.get("effect_end");
        if (start != null && !start.trim().isEmpty() && start.compareTo(now) > 0) {
            return "未生效";
        }
        if (end != null && !end.trim().isEmpty() && end.compareTo(now) < 0) {
            return "已过期";
        }
        return "生效中";
    }

    private static boolean isActive(Map<String, String> r) {
        return "生效中".equals(statusOf(r));
    }

    // ---------------- 行级过滤 SQL ----------------

    /**
     * 与现有 SQL 中 p 别名配套的条件片段，始终以 " and " 开头或返回空串。
     * 由 ProjectDao.scope 调用，因此项目、任务、周报、文档、公告等所有使用
     * ProjectDao.scope 的查询会自动套用同样的行级规则。
     */
    public static String scope(String uid, boolean all) {
        if (!Db.isId(uid)) {
            return " and 1=0";
        }
        String role;
        List<Map<String, String>> rules;
        try {
            role = roleOf(uid);
            if (role.isEmpty()) {
                return " and 1=0";
            }
            rules = rawRules(role);
        } catch (Exception e) {
            // 未执行升级脚本时保持原行为，避免影响已有模块
            return legacy(uid, all);
        }
        if (rules == null || rules.isEmpty()) {
            return legacy(uid, all);
        }
        List<String> conds = new ArrayList<String>();
        for (Map<String, String> r : rules) {
            if (!isActive(r)) {
                continue;
            }
            String c = condition(r, uid);
            if (c != null && !c.isEmpty()) {
                conds.add(c);
            }
        }
        if (conds.isEmpty()) {
            // 有规则但当前均未生效：没有可命中的数据
            return " and 1=0";
        }
        return " and (" + join(conds, " or ") + ")";
    }

    private static String legacy(String uid, boolean all) {
        if (all) {
            return "";
        }
        String u = Db.esc(uid);
        return " and (p.owner_id=" + u + " or exists(select 1 from pm_project_member m"
                + " where m.project_id=p.id and m.user_id=" + u + "))";
    }

    private static String condition(Map<String, String> r, String uid) {
        String dim = r.get("dim_type");
        String value = r.get("dim_value");
        if ("SELF".equals(dim)) {
            return legacy(uid, false).substring(" and ".length());
        }
        if ("DEPT".equals(dim)) {
            return inCondition("p.dept_name", value);
        }
        if ("REGION".equals(dim)) {
            return inCondition("p.region_name", value);
        }
        if ("CUSTOM".equals(dim)) {
            return customCondition(value);
        }
        return "";
    }

    private static String inCondition(String column, String raw) {
        List<String> vals = DataScopeUtil.values(raw);
        if (vals.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder(column).append(" in (");
        for (int i = 0; i < vals.size(); i++) {
            if (i > 0) {
                sb.append(",");
            }
            sb.append("'").append(Db.esc(vals.get(i))).append("'");
        }
        sb.append(")");
        return sb.toString();
    }

    private static String customCondition(String raw) {
        List<String> tokens = DataScopeUtil.values(raw);
        List<String> ids = new ArrayList<String>();
        List<String> nos = new ArrayList<String>();
        for (String t : tokens) {
            if (Db.isId(t)) {
                if (!ids.contains(t)) {
                    ids.add(t);
                }
            } else if (t.matches("[A-Za-z0-9_-]{1,64}")) {
                if (!nos.contains(t)) {
                    nos.add(t);
                }
            }
        }
        List<String> parts = new ArrayList<String>();
        if (!ids.isEmpty()) {
            parts.add("p.id in (" + join(ids, ",") + ")");
        }
        if (!nos.isEmpty()) {
            StringBuilder sb = new StringBuilder("p.project_no in (");
            for (int i = 0; i < nos.size(); i++) {
                if (i > 0) {
                    sb.append(",");
                }
                sb.append("'").append(Db.esc(nos.get(i))).append("'");
            }
            sb.append(")");
            parts.add(sb.toString());
        }
        if (parts.isEmpty()) {
            return "";
        }
        return "(" + join(parts, " or ") + ")";
    }

    private static String join(List<String> items, String sep) {
        StringBuilder sb = new StringBuilder();
        for (String s : items) {
            if (sb.length() > 0) {
                sb.append(sep);
            }
            sb.append(s);
        }
        return sb.toString();
    }

    // ---------------- 规则值校验 ----------------

    public static class ValueResult {
        public final String value;
        public final String error;

        private ValueResult(String value, String error) {
            this.value = value;
            this.error = error;
        }
    }

    /** 按维度校验并规范化授权范围值。 */
    public static ValueResult normalizeRuleValue(String dim, String raw) {
        if ("SELF".equals(dim)) {
            return new ValueResult("", null);
        }
        if ("CUSTOM".equals(dim)) {
            List<String> tokens = DataScopeUtil.values(raw);
            if (tokens.isEmpty()) {
                return new ValueResult("", "自定义项目不能为空，请填写项目编号或项目ID");
            }
            LinkedHashSet<String> ids = new LinkedHashSet<String>();
            for (String t : tokens) {
                Map<String, String> p;
                if (Db.isId(t)) {
                    p = Db.queryOne("select id from pm_project where del_flag=0 and id=" + t);
                } else if (t.matches("[A-Za-z0-9_-]{1,64}")) {
                    p = Db.queryOne("select id from pm_project where del_flag=0 and project_no='"
                            + Db.esc(t) + "' limit 1");
                } else {
                    return new ValueResult("", "自定义项目格式不正确：" + t);
                }
                if (p == null) {
                    return new ValueResult("", "项目不存在：" + t);
                }
                ids.add(p.get("id"));
            }
            StringBuilder sb = new StringBuilder();
            for (String id : ids) {
                if (sb.length() > 0) {
                    sb.append(",");
                }
                sb.append(id);
            }
            return new ValueResult(sb.toString(), null);
        }
        if (!"DEPT".equals(dim) && !"REGION".equals(dim)) {
            return new ValueResult("", "数据维度不正确");
        }
        List<String> vals = DataScopeUtil.values(raw);
        if (vals.isEmpty()) {
            return new ValueResult("", "授权范围不能为空，请填写" + ("DEPT".equals(dim) ? "部门" : "区域") + "名称");
        }
        if (vals.size() > 100) {
            return new ValueResult("", "授权范围最多填写 100 个值");
        }
        for (String v : vals) {
            if (v.length() > 64) {
                return new ValueResult("", "授权范围中的单个值不能超过 64 个字符：" + v.substring(0, 20) + "…");
            }
            if (v.indexOf('\r') >= 0 || v.indexOf('\n') >= 0) {
                return new ValueResult("", "授权范围不能包含换行");
            }
        }
        String joined = DataScopeUtil.join(vals);
        if (joined.length() > 1000) {
            return new ValueResult("", "授权范围内容过长（最多 1000 个字符）");
        }
        return new ValueResult(joined, null);
    }

    // ---------------- 规则写入 ----------------

    public static long insertRule(String role, String dim, String value, String start, String end,
                                  String remark, String creator) {
        return Db.insert("insert into pm_data_scope(role_code,dim_type,dim_value,effect_start,"
                + "effect_end,remark,creator,create_time) values('"
                + Db.esc(role) + "','" + Db.esc(dim) + "','" + Db.esc(value) + "',"
                + dateSql(start) + "," + dateSql(end) + ",'" + Db.esc(cut(remark, 500)) + "','"
                + Db.esc(cut(creator, 64)) + "','" + Db.now() + "')");
    }

    public static void updateRule(String id, String value, String start, String end,
                                  String remark, String updater) {
        Db.update("update pm_data_scope set dim_value='" + Db.esc(value) + "',"
                + " effect_start=" + dateSql(start) + ", effect_end=" + dateSql(end) + ","
                + " remark='" + Db.esc(cut(remark, 500)) + "', updater='" + Db.esc(cut(updater, 64))
                + "', update_time='" + Db.now() + "' where id=" + id);
    }

    public static void deleteRule(String id) {
        if (!Db.isId(id)) {
            return;
        }
        Db.update("delete from pm_data_scope_field where scope_id=" + id);
        Db.update("delete from pm_data_scope where id=" + id);
    }

    /**
     * 保存可见字段/脱敏字段。visible 为空且 masked 为空表示全部字段可见；
     * visible 为空但 masked 非空时按全部字段可见、指定字段脱敏处理。
     */
    public static String saveFields(String scopeId, List<String> visible, List<String> masked) {
        if (!Db.isId(scopeId)) {
            return "规则编号不合法";
        }
        List<String> vis = DataScopeUtil.orderFields(visible);
        List<String> msk = DataScopeUtil.orderFields(masked);
        if (vis.isEmpty() && !msk.isEmpty()) {
            vis = DataScopeUtil.allFields();
        }
        for (String m : msk) {
            if (!vis.contains(m)) {
                return "脱敏字段必须在可见字段内：" + DataScopeUtil.fieldText(m);
            }
        }
        Db.update("delete from pm_data_scope_field where scope_id=" + scopeId);
        for (String f : vis) {
            String mask = msk.contains(f) ? "MASK" : "NONE";
            Db.update("insert into pm_data_scope_field(scope_id,field_name,mask_type) values("
                    + scopeId + ",'" + Db.esc(f) + "','" + mask + "')");
        }
        return null;
    }

    private static String dateSql(String v) {
        return v == null || v.trim().isEmpty() ? "null" : "'" + Db.esc(v) + "'";
    }

    // ---------------- 留痕 ----------------

    public static void log(String scopeId, String action, String target, String before, String after,
                           String operatorId, String operatorName, String ip) {
        try {
            String sid = Db.isId(scopeId) ? scopeId : "0";
            String oid = Db.isId(operatorId) ? operatorId : "0";
            Db.insert("insert into pm_data_scope_log(scope_id,action,target,before_value,after_value,"
                    + "operator_id,operator_name,ip,create_time) values(" + sid + ",'"
                    + Db.esc(cut(action, 32)) + "','" + Db.esc(cut(target, 128)) + "','"
                    + Db.esc(cut(before, 60000)) + "','" + Db.esc(cut(after, 60000)) + "',"
                    + oid + ",'" + Db.esc(cut(operatorName, 64)) + "','" + Db.esc(cut(ip, 64))
                    + "','" + Db.now() + "')");
        } catch (Exception e) {
            System.out.println("[DataScopeDao] 写数据权限留痕失败：" + e.getMessage());
        }
    }

    public static List<Map<String, String>> logs(int limit) {
        int n = Math.max(1, Math.min(limit, 500));
        return Db.query("select id,scope_id,action,target,before_value,after_value,operator_id,"
                + "operator_name,ip,create_time from pm_data_scope_log order by id desc limit " + n);
    }

    // ---------------- 行级访问与越权拦截 ----------------

    public static boolean canSeeProject(String projectId, String uid, boolean allHint) {
        if (!Db.isId(projectId) || !Db.isId(uid)) {
            return false;
        }
        return Db.queryLong("select count(*) from pm_project p where p.del_flag=0 and p.id="
                + projectId + scope(uid, allHint)) > 0;
    }

    /** 记录一次因行级数据权限被拒绝的访问；失败不影响主流程。 */
    public static void recordIntercept(String projectId, String uid, String action) {
        try {
            if (!Db.isId(uid)) {
                return;
            }
            Map<String, String> u = Db.queryOne("select user_name,role_code from pm_user where id=" + uid);
            if (u == null) {
                return;
            }
            String pid = Db.isId(projectId) ? projectId : "0";
            Db.insert("insert into pm_data_scope_intercept(user_id,user_name,role_code,project_id,"
                    + "action,detail,create_time) values(" + uid + ",'" + Db.esc(cut(u.get("user_name"), 64))
                    + "','" + Db.esc(cut(u.get("role_code"), 16)) + "'," + pid + ",'"
                    + Db.esc(cut(action, 16)) + "','请求访问不在当前用户可见范围内的项目',"
                    + "'" + Db.now() + "')");
        } catch (Exception e) {
            System.out.println("[DataScopeDao] 写越权拦截记录失败：" + e.getMessage());
        }
    }

    public static long visibleProjectCount(String uid) {
        if (!Db.isId(uid)) {
            return 0L;
        }
        String role = roleOf(uid);
        return Db.queryLong("select count(*) from pm_project p where p.del_flag=0"
                + scope(uid, "ADMIN".equals(role)));
    }

    // ---------------- 角色统计 / 越权拦截 ----------------

    public static List<Map<String, String>> roleStats() {
        List<Map<String, String>> out = new ArrayList<Map<String, String>>();
        for (String role : DataScopeUtil.ROLES) {
            Map<String, String> row = new LinkedHashMap<String, String>();
            row.put("role_code", role);
            row.put("role_text", DataScopeUtil.roleText(role));
            long users = 0;
            long sumVisible = 0;
            long intercepts = 0;
            long totalRules = 0;
            long activeRules = 0;
            try {
                List<Map<String, String>> us = Db.query("select id from pm_user where del_flag=0"
                        + " and role_code='" + role + "'");
                users = us.size();
                for (Map<String, String> u : us) {
                    sumVisible += visibleProjectCount(u.get("id"));
                }
                intercepts = Db.queryLong("select count(*) from pm_data_scope_intercept"
                        + " where role_code='" + role + "'");
                totalRules = Db.queryLong("select count(*) from pm_data_scope where role_code='" + role + "'");
                for (Map<String, String> r : rules(role, "")) {
                    if ("生效中".equals(r.get("status"))) {
                        activeRules++;
                    }
                }
            } catch (Exception e) {
                // 表未升级等异常时保持 0，页面仍可打开
            }
            double avg = users == 0 ? 0 : sumVisible * 1.0 / users;
            row.put("users", String.valueOf(users));
            row.put("visible_sum", String.valueOf(sumVisible));
            row.put("avg", String.format(Locale.ROOT, "%.1f", avg));
            row.put("intercepts", String.valueOf(intercepts));
            row.put("total_rules", String.valueOf(totalRules));
            row.put("active_rules", String.valueOf(activeRules));
            out.add(row);
        }
        return out;
    }

    public static List<Map<String, String>> recentIntercepts(int limit) {
        int n = Math.max(1, Math.min(limit, 200));
        return Db.query("select i.id,i.user_id,i.user_name,i.role_code,i.project_id,i.action,"
                + "i.detail,i.create_time,ifnull(p.project_no,'') project_no,"
                + "ifnull(p.name,'') project_name from pm_data_scope_intercept i"
                + " left join pm_project p on p.id=i.project_id order by i.id desc limit " + n);
    }

    // ---------------- 可见数据试算 ----------------

    public static List<Map<String, String>> trialProjects(String uid, int limit) {
        int n = Math.max(1, Math.min(limit, 500));
        String role = roleOf(uid);
        return Db.query("select p.id,p.project_no,p.name,p.project_type,p.priority,p.status,"
                + "p.start_date,p.end_date,ifnull(u.user_name,'未指定') owner_name,p.budget,p.dept_name,"
                + "p.description,p.region_name,"
                + " (select ifnull(round(avg(t.progress)),0) from pm_task t where t.project_id=p.id"
                + " and t.del_flag=0) as progress"
                + " from pm_project p left join pm_user u on u.id=p.owner_id"
                + " where p.del_flag=0" + scope(uid, "ADMIN".equals(role))
                + " order by p.id desc limit " + n);
    }

    /** 字段可见策略：VISIBLE/MASK/HIDDEN。多个生效规则取并集，任一规则不限字段则全部可见。 */
    public static Map<String, String> fieldPolicy(String role) {
        Map<String, String> policy = new LinkedHashMap<String, String>();
        for (String f : DataScopeUtil.FIELDS) {
            policy.put(f, "VISIBLE");
        }
        List<Map<String, String>> active = new ArrayList<Map<String, String>>();
        for (Map<String, String> r : rules(role, "")) {
            if ("生效中".equals(r.get("status"))) {
                active.add(r);
            }
        }
        if (active.isEmpty()) {
            return policy;
        }
        Map<String, Set<String>> flags = new LinkedHashMap<String, Set<String>>();
        for (Map<String, String> r : active) {
            List<Map<String, String>> fs = fields(r.get("id"));
            if (fs.isEmpty()) {
                // 某条生效规则未限制字段，按“全部可见”处理
                return policy;
            }
            for (Map<String, String> f : fs) {
                String name = f.get("field_name");
                Set<String> s = flags.get(name);
                if (s == null) {
                    s = new LinkedHashSet<String>();
                    flags.put(name, s);
                }
                s.add(f.get("mask_type"));
            }
        }
        for (String f : DataScopeUtil.FIELDS) {
            Set<String> s = flags.get(f);
            if (s == null) {
                policy.put(f, "HIDDEN");
            } else if (s.contains("NONE")) {
                policy.put(f, "VISIBLE");
            } else {
                policy.put(f, "MASK");
            }
        }
        return policy;
    }

    public static void applyFieldPolicy(List<Map<String, String>> rows, Map<String, String> policy) {
        if (rows == null || policy == null) {
            return;
        }
        for (Map<String, String> row : rows) {
            for (String f : DataScopeUtil.FIELDS) {
                if (!row.containsKey(f)) {
                    continue;
                }
                String p = policy.get(f);
                if ("HIDDEN".equals(p)) {
                    row.put(f, "—（不可见）");
                } else if ("MASK".equals(p)) {
                    row.put(f, DataScopeUtil.maskValue(f, row.get(f)));
                }
            }
        }
    }

    // ---------------- 项目区域维护 ----------------

    public static List<Map<String, String>> projectsForRegion(String keyword) {
        StringBuilder sql = new StringBuilder("select id,project_no,name,dept_name,"
                + "ifnull(region_name,'') region_name from pm_project where del_flag=0");
        if (keyword != null && !keyword.trim().isEmpty()) {
            String k = Db.esc(keyword);
            sql.append(" and (name like '%").append(k).append("%' or project_no like '%")
                    .append(k).append("%' or dept_name like '%").append(k).append("%')");
        }
        sql.append(" order by id");
        return Db.query(sql.toString());
    }

    public static String updateRegion(String projectId, String region) {
        if (!Db.isId(projectId)) {
            return "项目编号不合法";
        }
        String v = region == null ? "" : region.trim();
        if (v.length() > 64) {
            return "区域名称不能超过 64 个字符";
        }
        if (v.indexOf('\r') >= 0 || v.indexOf('\n') >= 0) {
            return "区域名称不能包含换行";
        }
        try {
            if (v.isEmpty()) {
                Db.update("update pm_project set region_name=NULL where id=" + projectId);
            } else {
                Db.update("update pm_project set region_name='" + Db.esc(v) + "' where id=" + projectId);
            }
            return null;
        } catch (Exception e) {
            return "保存项目区域失败：" + e.getMessage();
        }
    }

    // ---------------- 展示辅助 ----------------

    /** 规则完整文本，用于变更留痕和打印页面。 */
    public static String ruleText(Map<String, String> r) {
        if (r == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        sb.append("角色=").append(DataScopeUtil.roleText(r.get("role_code"))).append("\n");
        sb.append("维度=").append(DataScopeUtil.dimText(r.get("dim_type"))).append("\n");
        sb.append("范围=").append(r.get("value_text")).append("\n");
        String start = r.get("effect_start");
        String end = r.get("effect_end");
        sb.append("生效时段=").append(start == null || start.isEmpty() ? "不限" : start)
                .append(" ~ ").append(end == null || end.isEmpty() ? "不限" : end).append("\n");
        String vt = r.get("visible_field_text");
        sb.append("可见字段=").append(vt == null || vt.isEmpty() ? "全部字段" : vt).append("\n");
        String mt = r.get("masked_field_text");
        sb.append("脱敏字段=").append(mt == null || mt.isEmpty() ? "无" : mt).append("\n");
        sb.append("备注=").append(r.get("remark") == null ? "" : r.get("remark"));
        return sb.toString();
    }

    private static String cut(String s, int max) {
        if (s == null) {
            return "";
        }
        return s.length() <= max ? s : s.substring(0, max);
    }
}
