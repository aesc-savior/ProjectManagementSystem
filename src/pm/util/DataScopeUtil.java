package pm.util;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/**
 * 模块 20 数据权限与行级过滤的展示/校验辅助。
 *
 * 角色：ADMIN/PM/MEMBER/VIEWER
 * 维度：DEPT 部门 / REGION 区域 / SELF 本人 / CUSTOM 自定义项目
 */
public final class DataScopeUtil {

    public static final String[] ROLES = new String[]{"ADMIN", "PM", "MEMBER", "VIEWER"};
    public static final String[] DIMS = new String[]{"DEPT", "REGION", "SELF", "CUSTOM"};

    /** 可在规则中配置可见/脱敏的项目字段（字段白名单）。 */
    public static final String[] FIELDS = new String[]{
            "project_no", "name", "project_type", "priority", "status",
            "start_date", "end_date", "owner_name", "budget", "dept_name",
            "description", "region_name", "progress"
    };

    private static final Map<String, String> ROLE_NAMES = new LinkedHashMap<String, String>();
    private static final Map<String, String> DIM_NAMES = new LinkedHashMap<String, String>();
    private static final Map<String, String> FIELD_NAMES = new LinkedHashMap<String, String>();
    private static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    static {
        ROLE_NAMES.put("ADMIN", "系统管理员");
        ROLE_NAMES.put("PM", "项目经理");
        ROLE_NAMES.put("MEMBER", "项目成员");
        ROLE_NAMES.put("VIEWER", "查看者");

        DIM_NAMES.put("DEPT", "部门");
        DIM_NAMES.put("REGION", "区域");
        DIM_NAMES.put("SELF", "本人");
        DIM_NAMES.put("CUSTOM", "自定义项目");

        FIELD_NAMES.put("project_no", "项目编号");
        FIELD_NAMES.put("name", "项目名称");
        FIELD_NAMES.put("project_type", "项目类型");
        FIELD_NAMES.put("priority", "优先级");
        FIELD_NAMES.put("status", "项目状态");
        FIELD_NAMES.put("start_date", "开始日期");
        FIELD_NAMES.put("end_date", "结束日期");
        FIELD_NAMES.put("owner_name", "负责人");
        FIELD_NAMES.put("budget", "预算");
        FIELD_NAMES.put("dept_name", "所属部门");
        FIELD_NAMES.put("description", "项目描述");
        FIELD_NAMES.put("region_name", "所属区域");
        FIELD_NAMES.put("progress", "任务平均进度");
    }

    private DataScopeUtil() {
    }

    // ---------------- 角色 / 维度 ----------------

    public static String roleText(String code) {
        String v = ROLE_NAMES.get(code);
        return v == null ? (code == null ? "" : code) : v;
    }

    /** 从代码或中文解析角色，无法识别返回空串。 */
    public static String roleCode(String text) {
        String v = text == null ? "" : text.trim();
        for (Map.Entry<String, String> e : ROLE_NAMES.entrySet()) {
            if (e.getKey().equalsIgnoreCase(v) || e.getValue().equals(v)) {
                return e.getKey();
            }
        }
        return "";
    }

    public static String dimText(String code) {
        String v = DIM_NAMES.get(code);
        return v == null ? (code == null ? "" : code) : v;
    }

    public static String dimCode(String text) {
        String v = text == null ? "" : text.trim();
        for (Map.Entry<String, String> e : DIM_NAMES.entrySet()) {
            if (e.getKey().equalsIgnoreCase(v) || e.getValue().equals(v)) {
                return e.getKey();
            }
        }
        return "";
    }

    // ---------------- 字段白名单 ----------------

    public static boolean isField(String code) {
        return FIELD_NAMES.containsKey(code);
    }

    public static String fieldText(String code) {
        String v = FIELD_NAMES.get(code);
        return v == null ? (code == null ? "" : code) : v;
    }

    /** 代码或中文标签都接受，无法识别返回 null。 */
    public static String fieldCode(String text) {
        String v = text == null ? "" : text.trim();
        if (FIELD_NAMES.containsKey(v)) {
            return v;
        }
        for (Map.Entry<String, String> e : FIELD_NAMES.entrySet()) {
            if (e.getValue().equals(v)) {
                return e.getKey();
            }
        }
        return null;
    }

    public static List<String> allFields() {
        List<String> out = new ArrayList<String>();
        for (String f : FIELDS) {
            out.add(f);
        }
        return out;
    }

    // ---------------- 值列表 ----------------

    /** 用逗号/分号/换行拆范围值，去重并保持顺序。 */
    public static List<String> values(String raw) {
        LinkedHashSet<String> out = new LinkedHashSet<String>();
        if (raw != null) {
            String[] tokens = raw.split("[,，;；\\r\\n]+");
            for (String token : tokens) {
                String t = token == null ? "" : token.trim();
                if (!t.isEmpty()) {
                    out.add(t);
                }
            }
        }
        return new ArrayList<String>(out);
    }

    public static String join(List<String> values) {
        StringBuilder sb = new StringBuilder();
        if (values != null) {
            for (String v : values) {
                if (v == null || v.trim().isEmpty()) {
                    continue;
                }
                if (sb.length() > 0) {
                    sb.append(",");
                }
                sb.append(v.trim());
            }
        }
        return sb.toString();
    }

    /** 可见字段列：逗号/空格/分号分隔，可填代码或中文标签。无法识别返回 null。 */
    public static List<String> parseFieldList(String raw) {
        LinkedHashSet<String> out = new LinkedHashSet<String>();
        if (raw != null) {
            String[] tokens = raw.split("[,，;；\\s]+");
            for (String token : tokens) {
                String t = token == null ? "" : token.trim();
                if (t.isEmpty()) {
                    continue;
                }
                String code = fieldCode(t);
                if (code == null) {
                    return null;
                }
                out.add(code);
            }
        }
        return new ArrayList<String>(out);
    }

    /** 按字段白名单顺序排序并去重；null 元素忽略。 */
    public static List<String> orderFields(List<String> fields) {
        LinkedHashSet<String> set = new LinkedHashSet<String>();
        if (fields != null) {
            for (String f : fields) {
                if (f != null && isField(f.trim())) {
                    set.add(f.trim());
                }
            }
        }
        List<String> out = new ArrayList<String>();
        for (String f : FIELDS) {
            if (set.contains(f)) {
                out.add(f);
            }
        }
        return out;
    }

    // ---------------- 生效时段 ----------------

    /**
     * 把日期输入规范成 yyyy-MM-dd HH:mm:ss；开始日补 00:00:00，结束日补 23:59:59。
     * 空串表示不限制；格式非法返回 null。
     */
    public static String normalizeDate(String raw, boolean end) {
        if (raw == null || raw.trim().isEmpty()) {
            return "";
        }
        String s = raw.trim().replace('T', ' ');
        if (s.length() == 10) {
            s = s + (end ? " 23:59:59" : " 00:00:00");
        }
        if (!s.matches("\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2}")) {
            return null;
        }
        try {
            LocalDateTime.parse(s, DT);
            return s;
        } catch (Exception e) {
            return null;
        }
    }

    // ---------------- 字段脱敏 ----------------

    public static String maskValue(String field, String value) {
        if (value == null || value.isEmpty()) {
            return value;
        }
        if ("name".equals(field)) {
            return first(value) + "***";
        }
        if ("owner_name".equals(field)) {
            return first(value) + "**";
        }
        if ("start_date".equals(field) || "end_date".equals(field)) {
            return "****-**-**";
        }
        if ("progress".equals(field) || "budget".equals(field) || "description".equals(field)
                || "project_no".equals(field)) {
            return "***";
        }
        return "***";
    }

    private static String first(String s) {
        return s.substring(0, 1);
    }

    public static String logActionText(String action) {
        if ("ADD".equals(action)) {
            return "新增规则";
        }
        if ("UPDATE".equals(action)) {
            return "修改规则";
        }
        if ("DELETE".equals(action)) {
            return "删除规则";
        }
        if ("PRINT".equals(action)) {
            return "打印通知书";
        }
        if ("REGION_UPDATE".equals(action)) {
            return "修改项目区域";
        }
        return action == null ? "" : action;
    }
}
