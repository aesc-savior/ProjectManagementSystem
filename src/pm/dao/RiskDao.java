package pm.dao;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// PM-188~197 问题与风险
public class RiskDao {

    private static final String BASE =
            "select k.*, p.project_no, p.name as project_name"
            + " from pm_risk k join pm_project p on p.id=k.project_id";

    public static String levelText(String v) {
        if ("HIGH".equals(v)) return "高";
        if ("LOW".equals(v)) return "低";
        return "中";
    }

    // 概率 1-5 × 影响 1-5 = 风险分值；>=15 高、>=8 中、其余低
    public static String levelOf(int probability, int impact) {
        int score = probability * impact;
        if (score >= 15) return "HIGH";
        if (score >= 8) return "MID";
        return "LOW";
    }

    public static String statusText(String v) {
        if ("TRACKING".equals(v)) return "跟踪中";
        if ("CLOSED".equals(v)) return "已关闭";
        return "未关闭";
    }

    public static String normStatus(String v) {
        if (v == null || v.trim().isEmpty()) return null;
        String s = v.trim();
        if ("OPEN".equalsIgnoreCase(s) || "未关闭".equals(s)) return "OPEN";
        if ("TRACKING".equalsIgnoreCase(s) || "跟踪中".equals(s)) return "TRACKING";
        if ("CLOSED".equalsIgnoreCase(s) || "已关闭".equals(s)) return "CLOSED";
        return null;
    }

    public static String nextNo() {
        String year = String.valueOf(Db.year());
        long n = Db.queryLong("select count(*) from pm_risk where risk_no like 'RS-" + year + "-%'");
        return String.format("RS-%s-%04d", year, n + 1);
    }

    public static void addTrack(String riskId, String content, String operator) {
        if (!Db.isId(riskId) || content == null || content.trim().isEmpty()) {
            return;
        }
        Db.update("insert into pm_risk_track(risk_id,content,operator,create_time) values("
                + riskId + ",'" + Db.esc(content) + "','" + Db.esc(operator) + "','" + Db.now() + "')");
    }

    // 新增风险（PM-188）：评估概率与影响，自动算等级
    public static long add(String projectId, String title, String description, String prob,
                           String impact, String ownerId, String ownerName, String measure,
                           String operator, String ip) {
        int p = clamp(prob, 3);
        int i = clamp(impact, 3);
        String level = levelOf(p, i);
        long id = Db.insert("insert into pm_risk(risk_no,project_id,title,description,probability,impact,"
                + "risk_level,owner_id,owner,measure,status,create_time) values('"
                + Db.esc(nextNo()) + "'," + projectId + ",'" + Db.esc(title) + "','" + Db.esc(description) + "',"
                + p + "," + i + ",'" + level + "',"
                + (Db.isId(ownerId) ? ownerId : "null") + ",'" + Db.esc(ownerName) + "',"
                + "'" + Db.esc(measure) + "','OPEN','" + Db.now() + "')");
        if (id > 0) {
            addTrack(String.valueOf(id), "登记风险（概率 " + p + " × 影响 " + i + " = " + (p * i) + "，" + levelText(level) + "）", operator);
        }
        return id;
    }

    private static int clamp(String v, int def) {
        try {
            int n = Integer.parseInt(v == null ? "" : v.trim());
            return Math.max(1, Math.min(5, n));
        } catch (Exception e) {
            return def;
        }
    }

    public static Map<String, String> get(String id) {
        if (!Db.isId(id)) {
            return null;
        }
        return Db.queryOne(BASE + " where k.id=" + id + " and k.del_flag=0 and p.del_flag=0");
    }

    public static String buildWhere(String keyword, String projectId, String level, String ownerId,
                                    String uid, boolean all) {
        List<String> w = new ArrayList<String>();
        w.add("k.del_flag=0");
        w.add("p.del_flag=0");
        if (keyword != null && !keyword.trim().isEmpty()) {
            String k = Db.esc(keyword);
            w.add("(k.title like '%" + k + "%' or k.risk_no like '%" + k + "%')");
        }
        if (Db.isId(projectId)) {
            w.add("k.project_id=" + projectId);
        }
        if ("HIGH".equals(level) || "MID".equals(level) || "LOW".equals(level)) {
            w.add("k.risk_level='" + level + "'");
        }
        if (Db.isId(ownerId)) {
            w.add("k.owner_id=" + ownerId);
        }
        return " where " + String.join(" and ", w) + ProjectDao.scope(uid, all);
    }

    public static List<Map<String, String>> list(String keyword, String projectId, String level,
                                                 String ownerId, String sort, String uid, boolean all) {
        String order;
        if ("prob".equals(sort)) {
            order = " order by k.risk_level, k.probability desc, k.impact desc, k.id desc";
        } else if ("new".equals(sort)) {
            order = " order by k.id desc";
        } else {
            // PM-197 默认：风险等级 + 发生概率
            order = " order by field(k.risk_level,'HIGH','MID','LOW'), k.probability desc, k.impact desc, k.id desc";
        }
        return Db.query(BASE + buildWhere(keyword, projectId, level, ownerId, uid, all) + order);
    }

    // 修改风险等级可通过概率/影响重新计算（PM-190）
    public static String update(String id, String title, String description, String prob, String impact,
                                String ownerId, String ownerName, String measure, String status,
                                String operator) {
        Map<String, String> old = get(id);
        if (old == null) {
            return "风险不存在";
        }
        String s = normStatus(status);
        if (s == null) {
            s = old.get("status");
        }
        int p;
        int i;
        try {
            p = Integer.parseInt(prob == null ? "" : prob.trim());
            i = Integer.parseInt(impact == null ? "" : impact.trim());
        } catch (Exception e) {
            return "概率和影响必须是 1-5 的整数";
        }
        if (p < 1 || p > 5 || i < 1 || i > 5) {
            return "概率和影响必须在 1-5 之间";
        }
        String level = levelOf(p, i);
        String newTitle = title == null || title.trim().isEmpty() ? old.get("title") : title.trim();
        String closeTime = "CLOSED".equals(s) ? "'" + Db.now() + "'" : "null";
        Db.update("update pm_risk set title='" + Db.esc(newTitle) + "',"
                + "description='" + Db.esc(description) + "',"
                + "probability=" + p + ",impact=" + i + ",risk_level='" + level + "',"
                + "owner_id=" + (Db.isId(ownerId) ? ownerId : "null") + ","
                + "owner='" + Db.esc(ownerName) + "',"
                + "measure='" + Db.esc(measure) + "',"
                + "status='" + s + "',close_time=" + closeTime + ","
                + "update_time='" + Db.now() + "' where id=" + id);
        if (!level.equals(old.get("risk_level"))) {
            addTrack(id, "风险等级由「" + levelText(old.get("risk_level")) + "」调整为「" + levelText(level)
                    + "」（概率 " + p + " × 影响 " + i + "）", operator);
        }
        if (!s.equals(old.get("status"))) {
            addTrack(id, "状态由「" + statusText(old.get("status")) + "」改为「" + statusText(s) + "」", operator);
        }
        return null;
    }

    // 只能删除已关闭的风险（PM-189）
    public static String delete(String id, String operator) {
        Map<String, String> old = get(id);
        if (old == null) {
            return "风险不存在";
        }
        if (!"CLOSED".equals(old.get("status"))) {
            return "只能删除已关闭的风险";
        }
        Db.update("update pm_risk set del_flag=1,update_time='" + Db.now() + "' where id=" + id);
        return null;
    }

    public static List<Map<String, String>> tracks(String riskId) {
        if (!Db.isId(riskId)) {
            return new ArrayList<Map<String, String>>();
        }
        return Db.query("select * from pm_risk_track where risk_id=" + riskId + " order by id desc");
    }

    // PM-195 按等级统计风险数量趋势（按月）
    public static List<Map<String, String>> statTrend(String uid, boolean all) {
        return Db.query("select date_format(k.create_time,'%Y-%m') as ym, k.risk_level, count(*) as cnt"
                + " from pm_risk k join pm_project p on p.id=k.project_id"
                + " where k.del_flag=0 and p.del_flag=0" + ProjectDao.scope(uid, all)
                + " group by ym, k.risk_level order by ym");
    }

    // PM-192 导入一行风险
    public static String importRow(String projectNo, String title, String description, String probText,
                                   String impactText, String ownerLogin, String measure,
                                   String uid, boolean all) {
        if (projectNo == null || projectNo.trim().isEmpty()) {
            return "项目编号为空";
        }
        if (title == null || title.trim().isEmpty()) {
            return "风险标题为空";
        }
        Map<String, String> p = Db.queryOne("select p.id from pm_project p where p.project_no='"
                + Db.esc(projectNo) + "' and p.del_flag=0" + ProjectDao.scope(uid, all));
        if (p == null) {
            return "项目不存在或无权限：" + projectNo;
        }
        Map<String, String> owner = null;
        String ownerId = null;
        String ownerName = "";
        if (ownerLogin != null && !ownerLogin.trim().isEmpty()) {
            owner = Db.queryOne("select id, user_name from pm_user where login_id='"
                    + Db.esc(ownerLogin) + "' and del_flag=0");
            if (owner == null) {
                return "责任人账号不存在：" + ownerLogin;
            }
            ownerId = owner.get("id");
            ownerName = owner.get("user_name");
        }
        int pr;
        int im;
        try {
            pr = Integer.parseInt(probText == null ? "" : probText.trim());
            im = Integer.parseInt(impactText == null ? "" : impactText.trim());
        } catch (Exception e) {
            return "概率和影响必须是 1-5 的整数";
        }
        if (pr < 1 || pr > 5 || im < 1 || im > 5) {
            return "概率和影响必须在 1-5 之间";
        }
        long id = add(p.get("id"), title.trim(), description, String.valueOf(pr), String.valueOf(im),
                ownerId, ownerName, measure, "导入", null);
        return id > 0 ? null : "写入失败";
    }
}
