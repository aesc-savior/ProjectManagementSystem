package pm.dao;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// 合同台账、付款计划、变更与归档（PM-068～072）
public class ContractDao {

    private static final String BASE_SELECT =
            "select c.id, c.contract_no, c.name, c.contract_type, c.party_b, c.amount, c.paid_amount,"
                    + " c.sign_date, c.start_date, c.end_date, c.project_id, c.owner_id, c.owner_name,"
                    + " c.status, c.version, c.file_name, c.remark, c.create_time, c.creator,"
                    + " ifnull(p.name,'') as project_name, p.project_no,"
                    + " (select ifnull(sum(x.amount),0) from pm_contract_pay x where x.contract_id=c.id) as plan_total,"
                    + " (select ifnull(sum(y.amount),0) from pm_contract_pay y where y.contract_id=c.id and y.status='PAID') as paid_total,"
                    + " datediff(c.end_date, curdate()) as days_left"
                    + " from pm_contract c left join pm_project p on p.id=c.project_id";

    public static String nextNo() {
        String year = String.valueOf(Db.year());
        Map<String, String> row = Db.queryOne("select max(contract_no) as m from pm_contract"
                + " where contract_no like 'CT-" + year + "-%'");
        int seq = 1;
        if (row != null && row.get("m") != null && row.get("m").length() >= 4) {
            try {
                seq = Integer.parseInt(row.get("m").substring(row.get("m").length() - 4)) + 1;
            } catch (Exception ignore) {
                seq = (int) Db.queryLong("select count(*) from pm_contract") + 1;
            }
        }
        return "CT-" + year + "-" + String.format("%04d", seq);
    }

    public static String buildWhere(String keyword, String projectId, String type, String status,
                                    String expiring, String minAmount, String maxAmount) {
        List<String> w = new ArrayList<String>();
        w.add("c.del_flag=0");
        if (keyword != null && !keyword.trim().isEmpty()) {
            String k = Db.esc(keyword);
            w.add("(c.name like '%" + k + "%' or c.contract_no like '%" + k + "%' or c.party_b like '%" + k + "%')");
        }
        if (Db.isId(projectId)) {
            w.add("c.project_id=" + projectId);
        }
        if (type != null && type.matches("[A-Z]{3,12}")) {
            w.add("c.contract_type='" + type + "'");
        }
        if (status != null && status.matches("[A-Z]{3,12}")) {
            w.add("c.status='" + status + "'");
        }
        if ("1".equals(expiring)) {
            w.add("c.end_date is not null and c.end_date <= date_add(curdate(), interval 30 day)"
                    + " and c.status in ('ACTIVE','CHANGED')");
        }
        double min = parse(minAmount);
        double max = parse(maxAmount);
        if (min > 0) {
            w.add("c.amount >= " + min);
        }
        if (max > 0) {
            w.add("c.amount <= " + max);
        }
        return " where " + String.join(" and ", w);
    }

    public static List<Map<String, String>> list(String keyword, String projectId, String type,
                                                 String status, String expiring, String minAmount,
                                                 String maxAmount, int page, int size) {
        int offset = Math.max(0, (page - 1) * size);
        return Db.query(BASE_SELECT + buildWhere(keyword, projectId, type, status, expiring, minAmount, maxAmount)
                + " order by c.id desc limit " + offset + "," + size);
    }

    public static List<Map<String, String>> listAll(String keyword, String projectId, String type,
                                                    String status, String expiring, String minAmount,
                                                    String maxAmount) {
        return Db.query(BASE_SELECT + buildWhere(keyword, projectId, type, status, expiring, minAmount, maxAmount)
                + " order by c.id desc limit 2000");
    }

    public static long count(String keyword, String projectId, String type, String status,
                             String expiring, String minAmount, String maxAmount) {
        return Db.queryLong("select count(*) from pm_contract c"
                + buildWhere(keyword, projectId, type, status, expiring, minAmount, maxAmount));
    }

    public static Map<String, String> get(String id) {
        if (!Db.isId(id)) {
            return null;
        }
        return Db.queryOne(BASE_SELECT + " where c.id=" + id);
    }

    public static boolean noExists(String contractNo, String excludeId) {
        String sql = "select count(*) from pm_contract where contract_no='" + Db.esc(contractNo) + "'";
        if (Db.isId(excludeId)) {
            sql += " and id<>" + excludeId;
        }
        return Db.queryLong(sql) > 0;
    }

    // 新增或编辑；已归档/作废合同只读（PM-072 验收）
    public static String save(String id, Map<String, String> p) {
        String no = Db.esc(p.get("contractNo"));
        String name = Db.esc(p.get("name"));
        String type = p.get("contractType") != null && p.get("contractType").matches("[A-Z]{3,12}")
                ? p.get("contractType") : "PURCHASE";
        String partyB = Db.esc(p.get("partyB"));
        String amount = num(p.get("amount"));
        String signDate = dateOrNull(p.get("signDate"));
        String startDate = dateOrNull(p.get("startDate"));
        String endDate = dateOrNull(p.get("endDate"));
        String projectId = Db.isId(p.get("projectId")) ? p.get("projectId") : "0";
        String ownerId = Db.isId(p.get("ownerId")) ? p.get("ownerId") : "0";
        String ownerName = Db.esc(p.get("ownerName"));
        String status = p.get("status") != null && p.get("status").matches("[A-Z]{3,12}")
                ? p.get("status") : "ACTIVE";
        String fileName = Db.esc(p.get("fileName"));
        String remark = Db.esc(p.get("remark"));

        if (Db.isId(id)) {
            Db.update("update pm_contract set contract_no='" + no + "', name='" + name + "', contract_type='"
                    + type + "', party_b='" + partyB + "', amount=" + amount + ", sign_date=" + signDate
                    + ", start_date=" + startDate + ", end_date=" + endDate + ", project_id=" + projectId
                    + ", owner_id=" + ownerId + ", owner_name='" + ownerName + "', status='" + status
                    + "', file_name='" + fileName + "', remark='" + remark + "' where id=" + id);
            return id;
        }
        Db.update("insert into pm_contract(contract_no,name,contract_type,party_b,amount,paid_amount,"
                + "sign_date,start_date,end_date,project_id,owner_id,owner_name,status,version,file_name,"
                + "remark,create_time,creator) values('" + no + "','" + name + "','" + type + "','" + partyB
                + "'," + amount + ",0," + signDate + "," + startDate + "," + endDate + "," + projectId + ","
                + ownerId + ",'" + ownerName + "','" + status + "',1,'" + fileName + "','" + remark
                + "','" + Db.now() + "','" + Db.esc(p.get("creator")) + "')");
        Map<String, String> row = Db.queryOne("select id from pm_contract where contract_no='" + no + "'");
        return row == null ? "" : row.get("id");
    }

    // 已发生付款的合同不可删除，只能作废（PM-069 验收）
    public static boolean canDelete(String id) {
        if (!Db.isId(id)) {
            return false;
        }
        return Db.queryLong("select count(*) from pm_contract_pay where contract_id=" + id
                + " and status='PAID'") == 0;
    }

    public static void delete(String id) {
        if (Db.isId(id)) {
            Db.update("update pm_contract set del_flag=1 where id=" + id);
        }
    }

    public static void voidIt(String id) {
        if (Db.isId(id)) {
            Db.update("update pm_contract set status='VOID' where id=" + id);
        }
    }

    public static void archive(String id) {
        if (Db.isId(id)) {
            Db.update("update pm_contract set status='ARCHIVED' where id=" + id);
        }
    }

    public static boolean isReadOnly(String status) {
        return "ARCHIVED".equals(status) || "VOID".equals(status);
    }

    // 付款
    public static List<Map<String, String>> pays(String contractId) {
        if (!Db.isId(contractId)) {
            return new ArrayList<Map<String, String>>();
        }
        return Db.query("select id, contract_id, seq_no, amount, plan_date, pay_date, status, method,"
                + " remark, operator, create_time from pm_contract_pay where contract_id=" + contractId
                + " order by seq_no, id");
    }

    public static Map<String, String> pay(String payId) {
        if (!Db.isId(payId)) {
            return null;
        }
        return Db.queryOne("select * from pm_contract_pay where id=" + payId);
    }

    public static double planSum(String contractId) {
        Map<String, String> row = Db.queryOne("select ifnull(sum(amount),0) as s from pm_contract_pay"
                + " where contract_id=" + (Db.isId(contractId) ? contractId : "0"));
        return row == null ? 0 : parse(row.get("s"));
    }

    // 新增付款计划行；计划+已付合计不得超过合同金额（PM-068 验收）
    public static String addPay(String contractId, Map<String, String> p) {
        Map<String, String> c = get(contractId);
        if (c == null) {
            return "合同不存在";
        }
        double amount = parse(p.get("amount"));
        if (amount <= 0) {
            return "付款金额必须大于 0";
        }
        double limit = parse(c.get("amount"));
        double used = planSum(contractId);
        if (used + amount > limit + 0.001) {
            return "付款计划合计 " + fmt(used + amount) + " 超过合同金额 " + fmt(limit);
        }
        int seq = (int) Db.queryLong("select ifnull(max(seq_no),0)+1 from pm_contract_pay where contract_id=" + contractId);
        boolean paid = "PAID".equals(p.get("status"));
        Db.update("insert into pm_contract_pay(contract_id,seq_no,amount,plan_date,pay_date,status,method,"
                + "remark,operator,create_time) values(" + contractId + "," + seq + "," + fmt(amount) + ","
                + dateOrNull(p.get("planDate")) + "," + (paid ? "'" + Db.today() + "'" : "null") + ",'"
                + (paid ? "PAID" : "PLAN") + "','" + Db.esc(p.get("method")) + "','" + Db.esc(p.get("remark"))
                + "','" + Db.esc(p.get("operator")) + "','" + Db.now() + "')");
        if (paid) {
            Db.update("update pm_contract set paid_amount=paid_amount+" + fmt(amount) + " where id=" + contractId);
        }
        return null;
    }

    // 登记一笔实际付款：累加已付金额（PM-071 验收）
    public static boolean doPay(String payId, String payDate, String method, String operator) {
        Map<String, String> row = pay(payId);
        if (row == null || "PAID".equals(row.get("status"))) {
            return false;
        }
        String d = payDate != null && payDate.matches("\\d{4}-\\d{2}-\\d{2}") ? payDate : Db.today();
        Db.update("update pm_contract_pay set status='PAID', pay_date='" + d + "', method='" + Db.esc(method)
                + "', operator='" + Db.esc(operator) + "' where id=" + payId);
        Db.update("update pm_contract set paid_amount=paid_amount+" + fmt(parse(row.get("amount")))
                + " where id=" + row.get("contract_id"));
        return true;
    }

    public static void deletePay(String payId) {
        Map<String, String> row = pay(payId);
        if (row == null || "PAID".equals(row.get("status"))) {
            return;
        }
        Db.update("delete from pm_contract_pay where id=" + payId);
    }

    // 变更与归档
    public static List<Map<String, String>> changes(String contractId) {
        if (!Db.isId(contractId)) {
            return new ArrayList<Map<String, String>>();
        }
        return Db.query("select id, contract_id, version, old_amount, new_amount, old_end_date,"
                + " new_end_date, reason, operator, create_time from pm_contract_change"
                + " where contract_id=" + contractId + " order by version desc, id desc");
    }

    // 记录变更版本并同步合同金额/到期日（PM-072）
    public static String addChange(String contractId, String newAmount, String newEndDate,
                                   String reason, String operator) {
        Map<String, String> c = get(contractId);
        if (c == null) {
            return "合同不存在";
        }
        if (isReadOnly(c.get("status"))) {
            return "已归档或已作废的合同不可变更";
        }
        double oldAmount = parse(c.get("amount"));
        double amount = parse(newAmount == null || newAmount.trim().isEmpty() ? c.get("amount") : newAmount);
        if (amount <= 0) {
            return "变更后金额必须大于 0";
        }
        if (amount + 0.001 < parse(c.get("paid_total"))) {
            return "变更后金额不能小于已付金额 " + c.get("paid_total");
        }
        if (amount + 0.001 < planSum(contractId)) {
            return "变更后金额不能小于已排付款计划合计";
        }
        String end = newEndDate != null && newEndDate.matches("\\d{4}-\\d{2}-\\d{2}")
                ? newEndDate : c.get("end_date");
        int version = (int) parse(c.get("version")) + 1;
        Db.update("insert into pm_contract_change(contract_id,version,old_amount,new_amount,old_end_date,"
                + "new_end_date,reason,operator,create_time) values(" + contractId + "," + version + ","
                + fmt(oldAmount) + "," + fmt(amount) + ","
                + (c.get("end_date").isEmpty() ? "null" : "'" + c.get("end_date") + "'") + ","
                + (end == null || end.isEmpty() ? "null" : "'" + end + "'") + ",'" + Db.esc(reason) + "','"
                + Db.esc(operator) + "','" + Db.now() + "')");
        Db.update("update pm_contract set amount=" + fmt(amount) + ", end_date="
                + (end == null || end.isEmpty() ? "null" : "'" + end + "'")
                + ", version=" + version + ", status='CHANGED' where id=" + contractId);
        return null;
    }

    // 到期提醒与统计
    // 30 天内到期（含已过期未归档）的合同
    public static List<Map<String, String>> expiring(int days) {
        return Db.query(BASE_SELECT + " where c.del_flag=0 and c.end_date is not null"
                + " and c.end_date <= date_add(curdate(), interval " + Math.max(1, days) + " day)"
                + " and c.status in ('ACTIVE','CHANGED') order by c.end_date");
    }

    public static Map<String, String> stats() {
        return Db.queryOne("select count(*) as total,"
                + " ifnull(sum(amount),0) as amount_sum,"
                + " ifnull(sum(paid_total),0) as paid_sum,"
                + " sum(case when status='ACTIVE' then 1 else 0 end) as active_cnt,"
                + " sum(case when status='ARCHIVED' then 1 else 0 end) as archived_cnt"
                + " from (" + BASE_SELECT + " where c.del_flag=0) t");
    }

    public static double parse(String v) {
        try {
            return Double.parseDouble(v == null ? "" : v.trim());
        } catch (Exception e) {
            return 0;
        }
    }

    private static String num(String v) {
        return String.format("%.2f", Math.max(0, parse(v)));
    }

    private static String fmt(double d) {
        return String.format("%.2f", d);
    }

    private static String dateOrNull(String v) {
        return v != null && v.matches("\\d{4}-\\d{2}-\\d{2}") ? "'" + v + "'" : "null";
    }
}
