package pm.dao;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// 缺陷单
public class DefectDao {

    private static final String FROM =
            " from pm_defect d join pm_project p on p.id=d.project_id";

    private static final String BASE_SELECT =
            "select d.id, d.project_id, d.title, d.description, d.repro_steps,"
                    + " d.expected_result, d.actual_result, d.environment, d.severity, d.status,"
                    + " d.assignee_id, d.assignee, d.fix_note, d.creator_id, d.creator,"
                    + " d.create_time, d.update_time, ifnull(p.name,'') as project_name"
                    + FROM;

    // 数据范围：项目可见 + 自己创建/负责的缺陷
    public static String buildWhere(String projectId, String status, String severity,
                                    String keyword, String uid, boolean all) {
        List<String> w = new ArrayList<String>();
        w.add("d.del_flag=0");
        w.add("p.del_flag=0");
        if (Db.isId(projectId)) {
            w.add("d.project_id=" + projectId);
        }
        if (status != null && status.matches("[A-Z_]{3,20}")) {
            w.add("d.status='" + status + "'");
        }
        if (severity != null && severity.matches("[A-Z_]{3,10}")) {
            w.add("d.severity='" + severity + "'");
        }
        if (keyword != null && !keyword.trim().isEmpty()) {
            String k = Db.esc(keyword);
            w.add("(d.title like '%" + k + "%' or d.description like '%" + k + "%'"
                    + " or d.repro_steps like '%" + k + "%')");
        }
        String scope = "";
        if (!all) {
            String u = uid == null ? "" : uid.trim();
            if (!Db.isId(u)) {
                scope = " and 1=0";
            } else {
                scope = " and (p.owner_id=" + u
                        + " or exists(select 1 from pm_project_member m"
                        + " where m.project_id=p.id and m.user_id=" + u + ")"
                        + " or d.creator_id=" + u + " or d.assignee_id=" + u + ")";
            }
        }
        return " where " + String.join(" and ", w) + scope;
    }

    public static long count(String projectId, String status, String severity,
                             String keyword, String uid, boolean all) {
        return Db.queryLong("select count(*)" + FROM
                + buildWhere(projectId, status, severity, keyword, uid, all));
    }

    public static List<Map<String, String>> list(String projectId, String status, String severity,
                                                 String keyword, String uid, boolean all,
                                                 int page, int size) {
        int offset = (Math.max(1, page) - 1) * size;
        return Db.query(BASE_SELECT
                + buildWhere(projectId, status, severity, keyword, uid, all)
                + " order by d.id desc limit " + offset + "," + size);
    }

    public static Map<String, String> get(String id) {
        if (!Db.isId(id)) {
            return null;
        }
        return Db.queryOne(BASE_SELECT + " where d.id=" + id + " and d.del_flag=0");
    }

    public static long save(String id, Map<String, String> p) {
        String projectId = Db.esc(p.get("projectId"));
        String title = Db.esc(p.get("title"));
        String description = Db.esc(p.get("description"));
        String repro = Db.esc(p.get("reproSteps"));
        String expected = Db.esc(p.get("expectedResult"));
        String actual = Db.esc(p.get("actualResult"));
        String env = Db.esc(p.get("environment"));
        String severity = normSeverity(p.get("severity"));
        String status = normStatus(p.get("status"));
        String assigneeId = idOrNull(p.get("assigneeId"));
        String assignee = Db.esc(p.get("assignee"));
        String fixNote = Db.esc(p.get("fixNote"));

        if (Db.isId(id)) {
            int n = Db.update("update pm_defect set project_id=" + projectId
                    + ", title='" + title + "', description='" + description
                    + "', repro_steps='" + repro + "', expected_result='" + expected
                    + "', actual_result='" + actual + "', environment='" + env
                    + "', severity='" + severity + "', status='" + status
                    + "', assignee_id=" + assigneeId + ", assignee='" + assignee
                    + "', fix_note='" + fixNote + "', update_time='" + Db.now()
                    + "' where id=" + id + " and del_flag=0");
            return n > 0 ? Long.parseLong(id) : 0L;
        }

        return Db.insert("insert into pm_defect(project_id,title,description,repro_steps,"
                + "expected_result,actual_result,environment,severity,status,assignee_id,assignee,"
                + "fix_note,creator_id,creator,create_time) values("
                + projectId + ",'" + title + "','" + description + "','" + repro + "','"
                + expected + "','" + actual + "','" + env + "','" + severity + "','"
                + status + "'," + assigneeId + ",'" + assignee + "','" + fixNote + "',"
                + idOrNull(p.get("creatorId")) + ",'" + Db.esc(p.get("creator")) + "','"
                + Db.now() + "')");
    }

    public static void delete(String id) {
        if (!Db.isId(id)) {
            return;
        }
        Db.update("update pm_defect set del_flag=1, update_time='" + Db.now()
                + "' where id=" + id);
    }

    public static List<Map<String, String>> files(String defectId) {
        if (!Db.isId(defectId)) {
            return new ArrayList<Map<String, String>>();
        }
        return Db.query("select id, defect_id, file_name, file_path, file_size,"
                + " uploader_id, uploader, create_time from pm_defect_file"
                + " where defect_id=" + defectId + " and del_flag=0 order by id");
    }

    public static Map<String, String> file(String id) {
        if (!Db.isId(id)) {
            return null;
        }
        return Db.queryOne("select id, defect_id, file_name, file_path, file_size,"
                + " uploader_id, uploader, create_time from pm_defect_file"
                + " where id=" + id + " and del_flag=0");
    }

    public static long addFile(String defectId, String name, String path,
                               long size, String uid, String uploader) {
        return Db.insert("insert into pm_defect_file(defect_id,file_name,file_path,"
                + "file_size,uploader_id,uploader,create_time) values("
                + defectId + ",'" + Db.esc(name) + "','" + Db.esc(path) + "',"
                + size + "," + idOrNull(uid) + ",'" + Db.esc(uploader) + "','"
                + Db.now() + "')");
    }

    public static void deleteFile(String id) {
        if (!Db.isId(id)) {
            return;
        }
        Db.update("update pm_defect_file set del_flag=1 where id=" + id);
    }

    public static String statusText(String s) {
        if ("IN_PROGRESS".equals(s)) return "处理中";
        if ("FIXED".equals(s)) return "已修复";
        if ("VERIFIED".equals(s)) return "已验证";
        if ("CLOSED".equals(s)) return "已关闭";
        if ("REJECTED".equals(s)) return "已驳回";
        return "待处理";
    }

    public static String severityText(String s) {
        if ("CRITICAL".equals(s)) return "致命";
        if ("HIGH".equals(s)) return "严重";
        if ("LOW".equals(s)) return "轻微";
        return "一般";
    }

    private static String normStatus(String s) {
        if ("IN_PROGRESS".equals(s) || "FIXED".equals(s) || "VERIFIED".equals(s)
                || "CLOSED".equals(s) || "REJECTED".equals(s) || "OPEN".equals(s)) {
            return s;
        }
        return "OPEN";
    }

    private static String normSeverity(String s) {
        if ("LOW".equals(s) || "MEDIUM".equals(s) || "HIGH".equals(s)
                || "CRITICAL".equals(s)) {
            return s;
        }
        return "MEDIUM";
    }

    private static String idOrNull(String v) {
        return Db.isId(v) ? v : "null";
    }
}