package pm.dao;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// 资产台账、领用归还与库存预警（PM-063～067）
public class AssetDao {

    private static final String BASE_SELECT =
            "select a.id, a.asset_no, a.name, a.category, a.spec, a.unit, a.quantity, a.available_qty,"
                    + " a.lent_qty, a.status, a.threshold, a.location, a.keeper, a.project_id, a.price,"
                    + " a.purchase_date, a.remark, a.create_time, a.creator,"
                    + " ifnull(p.name,'公共资产') as project_name, p.project_no"
                    + " from pm_asset a left join pm_project p on p.id=a.project_id";

    // 资产编号：AST-年份-4 位流水（PM-063 唯一）
    public static String nextNo() {
        String year = String.valueOf(Db.year());
        Map<String, String> row = Db.queryOne("select max(asset_no) as m from pm_asset"
                + " where asset_no like 'AST-" + year + "-%'");
        int seq = 1;
        if (row != null && row.get("m") != null && row.get("m").length() >= 4) {
            try {
                seq = Integer.parseInt(row.get("m").substring(row.get("m").length() - 4)) + 1;
            } catch (Exception ignore) {
                seq = (int) Db.queryLong("select count(*) from pm_asset") + 1;
            }
        }
        return "AST-" + year + "-" + String.format("%04d", seq);
    }

    public static String buildWhere(String keyword, String category, String status,
                                    String projectId, String keeper, boolean onlyLow) {
        List<String> w = new ArrayList<String>();
        w.add("a.del_flag=0");
        if (keyword != null && !keyword.trim().isEmpty()) {
            String k = Db.esc(keyword);
            w.add("(a.name like '%" + k + "%' or a.asset_no like '%" + k + "%' or a.spec like '%" + k + "%'"
                    + " or a.keeper like '%" + k + "%')");
        }
        if (category != null && category.matches("[A-Z]{3,12}")) {
            w.add("a.category='" + category + "'");
        }
        if (status != null && status.matches("[A-Z_]{3,12}")) {
            w.add("a.status='" + status + "'");
        }
        if (Db.isId(projectId)) {
            w.add("a.project_id=" + projectId);
        }
        if (keeper != null && !keeper.trim().isEmpty()) {
            w.add("a.keeper like '%" + Db.esc(keeper) + "%'");
        }
        if (onlyLow) {
            w.add("a.available_qty <= a.threshold and a.status<>'SCRAP'");
        }
        return " where " + String.join(" and ", w);
    }

    public static List<Map<String, String>> list(String keyword, String category, String status,
                                                 String projectId, String keeper, boolean onlyLow,
                                                 int page, int size) {
        int offset = Math.max(0, (page - 1) * size);
        return Db.query(BASE_SELECT + buildWhere(keyword, category, status, projectId, keeper, onlyLow)
                + " order by a.id desc limit " + offset + "," + size);
    }

    public static List<Map<String, String>> listAll(String keyword, String category, String status,
                                                    String projectId, String keeper, boolean onlyLow) {
        return Db.query(BASE_SELECT + buildWhere(keyword, category, status, projectId, keeper, onlyLow)
                + " order by a.id desc limit 2000");
    }

    public static long count(String keyword, String category, String status,
                             String projectId, String keeper, boolean onlyLow) {
        return Db.queryLong("select count(*) from pm_asset a"
                + buildWhere(keyword, category, status, projectId, keeper, onlyLow));
    }

    public static Map<String, String> get(String id) {
        if (!Db.isId(id)) {
            return null;
        }
        return Db.queryOne(BASE_SELECT + " where a.id=" + id);
    }

    public static boolean noExists(String assetNo, String excludeId) {
        String sql = "select count(*) from pm_asset where asset_no='" + Db.esc(assetNo) + "'";
        if (Db.isId(excludeId)) {
            sql += " and id<>" + excludeId;
        }
        return Db.queryLong(sql) > 0;
    }

    // 新增或编辑资产，数量变了要同步在库数（总量 = 在库 + 借出 + 报废）
    public static String save(String id, Map<String, String> p) {
        String assetNo = Db.esc(p.get("assetNo"));
        String name = Db.esc(p.get("name"));
        String category = p.get("category") != null && p.get("category").matches("[A-Z]{3,12}")
                ? p.get("category") : "DEVICE";
        String spec = Db.esc(p.get("spec"));
        String unit = Db.esc(p.get("unit"));
        String location = Db.esc(p.get("location"));
        String keeper = Db.esc(p.get("keeper"));
        String remark = Db.esc(p.get("remark"));
        String projectId = Db.isId(p.get("projectId")) ? p.get("projectId") : "0";
        String price = num(p.get("price"));
        String purchaseDate = dateOrNull(p.get("purchaseDate"));
        int qty = intOf(p.get("quantity"));
        int threshold = intOf(p.get("threshold"));
        String status = p.get("status") != null && p.get("status").matches("[A-Z_]{3,12}")
                ? p.get("status") : "IDLE";

        if (Db.isId(id)) {
            Map<String, String> old = get(id);
            int oldQty = old == null ? 0 : intOf(old.get("quantity"));
            int oldAvail = old == null ? 0 : intOf(old.get("available_qty"));
            int newAvail = Math.max(0, oldAvail + (qty - oldQty));
            int lent = Math.max(0, qty - newAvail);
            Db.update("update pm_asset set asset_no='" + assetNo + "', name='" + name + "', category='"
                    + category + "', spec='" + spec + "', unit='" + unit + "', quantity=" + qty
                    + ", available_qty=" + newAvail + ", lent_qty=" + lent + ", status='" + status
                    + "', threshold=" + threshold + ", location='" + location + "', keeper='" + keeper
                    + "', project_id=" + projectId + ", price=" + price
                    + ", purchase_date=" + purchaseDate + ", remark='" + remark + "' where id=" + id);
            return id;
        }
        Db.update("insert into pm_asset(asset_no,name,category,spec,unit,quantity,available_qty,lent_qty,"
                + "status,threshold,location,keeper,project_id,price,purchase_date,remark,create_time,creator)"
                + " values('" + assetNo + "','" + name + "','" + category + "','" + spec + "','" + unit + "',"
                + qty + "," + qty + ",0,'" + status + "'," + threshold + ",'" + location + "','" + keeper
                + "'," + projectId + "," + price + "," + purchaseDate + ",'" + remark + "','"
                + Db.now() + "','" + Db.esc(p.get("creator")) + "')");
        Map<String, String> row = Db.queryOne("select id from pm_asset where asset_no='" + assetNo + "'");
        return row == null ? "" : row.get("id");
    }

    // 逻辑删除；库存统计按 del_flag 自然扣减，历史领用记录保留（PM-064 验收）
    public static void delete(String id) {
        if (Db.isId(id)) {
            Db.update("update pm_asset set del_flag=1 where id=" + id);
        }
    }

    // 状态变更并留流水（PM-067）
    public static void changeStatus(String id, String toStatus, String operator, String remark) {
        if (!Db.isId(id) || toStatus == null || !toStatus.matches("[A-Z_]{3,12}")) {
            return;
        }
        Map<String, String> old = get(id);
        if (old == null) {
            return;
        }
        String from = old.get("status");
        Db.update("update pm_asset set status='" + toStatus + "' where id=" + id);
        Db.update("insert into pm_asset_record(asset_id,user_id,user_name,qty,action,status,from_status,"
                + "to_status,apply_time,approver,approve_time,remark) values(" + id + ",0,'" + Db.esc(operator)
                + "',0,'STATUS','DONE','" + Db.esc(from) + "','" + toStatus + "','" + Db.now() + "','"
                + Db.esc(operator) + "','" + Db.now() + "','" + Db.esc(remark) + "')");
    }

    // 领用与归还（PM-066）
    public static void apply(String assetId, String userId, String userName, String projectId,
                             int qty, String remark) {
        Db.update("insert into pm_asset_record(asset_id,user_id,user_name,project_id,qty,action,status,"
                + "apply_time,remark) values(" + assetId + "," + Db.esc(userId) + ",'" + Db.esc(userName)
                + "'," + (Db.isId(projectId) ? projectId : "0") + "," + qty + ",'BORROW','PENDING','"
                + Db.now() + "','" + Db.esc(remark) + "')");
    }

    // 审批通过：扣减在库、累加借出，库存为 0 时置为在用
    public static boolean approve(String recordId, String approver) {
        Map<String, String> r = record(recordId);
        if (r == null || !"PENDING".equals(r.get("status"))) {
            return false;
        }
        Map<String, String> a = get(r.get("asset_id"));
        if (a == null) {
            return false;
        }
        int qty = intOf(r.get("qty"));
        int avail = intOf(a.get("available_qty"));
        if (qty <= 0 || qty > avail) {
            return false;
        }
        Db.update("update pm_asset_record set status='IN_USE', approver='" + Db.esc(approver)
                + "', approve_time='" + Db.now() + "' where id=" + recordId);
        int newAvail = avail - qty;
        int lent = intOf(a.get("lent_qty")) + qty;
        // 有借出即视为「在用」，全部归还后由 giveBack 还原为闲置（PM-066 验收）
        String status = lent > 0 && !"SCRAP".equals(a.get("status")) ? "IN_USE" : a.get("status");
        Db.update("update pm_asset set available_qty=" + newAvail + ", lent_qty=" + lent
                + ", status='" + status + "' where id=" + r.get("asset_id"));
        return true;
    }

    public static void reject(String recordId, String approver, String remark) {
        Db.update("update pm_asset_record set status='REJECTED', approver='" + Db.esc(approver)
                + "', approve_time='" + Db.now() + "', remark=concat(ifnull(remark,''),' 驳回："
                + Db.esc(remark) + "') where id=" + recordId + " and status='PENDING'");
    }

    // 归还：在库回补、借出冲减；无借出时自动回到闲置
    public static boolean giveBack(String recordId, String approver) {
        Map<String, String> r = record(recordId);
        if (r == null || !"IN_USE".equals(r.get("status"))) {
            return false;
        }
        Map<String, String> a = get(r.get("asset_id"));
        if (a == null) {
            return false;
        }
        int qty = intOf(r.get("qty"));
        Db.update("update pm_asset_record set status='RETURNED', return_time='" + Db.now()
                + "', approver='" + Db.esc(approver) + "' where id=" + recordId);
        int newAvail = Math.min(intOf(a.get("quantity")), intOf(a.get("available_qty")) + qty);
        int lent = Math.max(0, intOf(a.get("lent_qty")) - qty);
        String status = newAvail >= intOf(a.get("quantity")) && !"SCRAP".equals(a.get("status"))
                ? "IDLE" : a.get("status");
        Db.update("update pm_asset set available_qty=" + newAvail + ", lent_qty=" + lent
                + ", status='" + status + "' where id=" + r.get("asset_id"));
        return true;
    }

    public static Map<String, String> record(String id) {
        if (!Db.isId(id)) {
            return null;
        }
        return Db.queryOne("select r.*, a.asset_no, a.name as asset_name, a.unit as qty_unit"
                + " from pm_asset_record r left join pm_asset a on a.id=r.asset_id where r.id=" + id);
    }

    public static List<Map<String, String>> records(String assetId, String status) {
        List<String> w = new ArrayList<String>();
        w.add("1=1");
        if (Db.isId(assetId)) {
            w.add("r.asset_id=" + assetId);
        }
        if (status != null && status.matches("[A-Z_]{3,12}")) {
            w.add("r.status='" + status + "'");
        }
        return Db.query("select r.id, r.asset_id, r.user_id, r.user_name, r.project_id, r.qty, r.action,"
                + " r.status, r.from_status, r.to_status, r.apply_time, r.approver, r.approve_time,"
                + " r.return_time, r.remark, a.asset_no, a.name as asset_name, a.unit, ifnull(p.name,'') as project_name"
                + " from pm_asset_record r left join pm_asset a on a.id=r.asset_id"
                + " left join pm_project p on p.id=r.project_id"
                + " where " + String.join(" and ", w) + " order by r.id desc limit 200");
    }

    // 我的领用申请（成员视角）
    public static List<Map<String, String>> myRecords(String uid) {
        if (!Db.isId(uid)) {
            return new ArrayList<Map<String, String>>();
        }
        return Db.query("select r.id, r.asset_id, r.user_id, r.user_name, r.qty, r.action, r.status,"
                + " r.apply_time, r.approver, r.approve_time, r.return_time, r.remark,"
                + " a.asset_no, a.name as asset_name, a.unit from pm_asset_record r"
                + " left join pm_asset a on a.id=r.asset_id where r.user_id=" + uid
                + " order by r.id desc limit 50");
    }

    // 统计与预警（PM-067）
    public static Map<String, String> stats() {
        return Db.queryOne("select count(*) as kinds, ifnull(sum(quantity),0) as total_qty,"
                + " ifnull(sum(available_qty),0) as avail_qty, ifnull(sum(price*quantity),0) as total_value,"
                + " sum(case when status='IN_USE' then 1 else 0 end) as in_use_cnt,"
                + " sum(case when status='IDLE' then 1 else 0 end) as idle_cnt,"
                + " sum(case when status='REPAIR' then 1 else 0 end) as repair_cnt,"
                + " sum(case when status='SCRAP' then 1 else 0 end) as scrap_cnt,"
                + " sum(case when available_qty<=threshold and status<>'SCRAP' then 1 else 0 end) as low_cnt"
                + " from pm_asset where del_flag=0");
    }

    public static List<Map<String, String>> lowStock() {
        return Db.query(BASE_SELECT + " where a.del_flag=0 and a.status<>'SCRAP'"
                + " and a.available_qty<=a.threshold order by a.available_qty");
    }

    public static List<Map<String, String>> countByCategory() {
        return Db.query("select category, count(*) as cnt, ifnull(sum(quantity),0) as qty from pm_asset"
                + " where del_flag=0 group by category order by cnt desc");
    }

    // 工具
    public static int intOf(String v) {
        try {
            return Integer.parseInt(v == null ? "" : v.trim());
        } catch (Exception e) {
            return 0;
        }
    }

    private static String num(String v) {
        try {
            double d = Double.parseDouble(v == null ? "" : v.trim());
            return String.format("%.2f", Math.max(0, d));
        } catch (Exception e) {
            return "0.00";
        }
    }

    private static String dateOrNull(String v) {
        return v != null && v.matches("\\d{4}-\\d{2}-\\d{2}") ? "'" + v + "'" : "null";
    }
}
