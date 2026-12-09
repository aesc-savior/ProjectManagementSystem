package pm.dao;

import pm.util.WeChatNotifier;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

// 延期罚款：按超期天数生成罚款单，支付走模拟回调
public class FineDao {

    // 默认单价：pm_fine_rule 没有配置行（或没执行升级脚本）时用它兜底
    public static final int PER_DAY = 100;

    // PM-084 可配置单价。表不存在 / 没配置行 / 值非法时都回落到 PER_DAY，
    // 这样队友只拉代码不执行 upgrade_fine_rule.sql 也不会 500
    public static int perDay() {
        try {
            long v = Db.queryLong("select per_day from pm_fine_rule where id=1");
            return v > 0 ? (int) v : PER_DAY;
        } catch (RuntimeException e) {
            return PER_DAY;
        }
    }

    // 配置页展示用；表不存在时返回默认值
    public static Map<String, String> rule() {
        try {
            Map<String, String> r = Db.queryOne(
                    "select per_day, remark, update_by, update_time from pm_fine_rule where id=1");
            if (r != null && !r.isEmpty()) {
                return r;
            }
        } catch (RuntimeException e) {
            // 未执行升级脚本，走下面的默认值
        }
        Map<String, String> def = new java.util.LinkedHashMap<String, String>();
        def.put("per_day", String.valueOf(PER_DAY));
        def.put("remark", "系统默认单价（配置表未初始化）");
        def.put("update_by", "");
        def.put("update_time", "");
        return def;
    }

    // 保存单价；返回错误提示，成功返回 null
    public static String savePerDay(String perDay, String remark, String operator) {
        int v;
        try {
            v = Integer.parseInt(perDay == null ? "" : perDay.trim());
        } catch (NumberFormatException e) {
            return "罚款单价必须是整数";
        }
        if (v < 1 || v > 10000) {
            return "罚款单价需在 1 ~ 10000 元/天之间";
        }
        // 先 update，影响 0 行说明还没有配置行，再补 insert（单行 upsert）
        int rows = Db.update("update pm_fine_rule set per_day=" + v + ", remark='" + sql(remark)
                + "', update_by='" + sql(operator) + "', update_time='" + Db.now() + "' where id=1");
        if (rows == 0) {
            Db.update("insert into pm_fine_rule(id,per_day,remark,update_by,update_time) values(1,"
                    + v + ",'" + sql(remark) + "','" + sql(operator) + "','" + Db.now() + "')");
        }
        return null;
    }

    private static final String BASE_SELECT =
            "select f.id, f.project_id, f.user_id, f.user_name, f.amount, f.reason, f.status,"
                    + " f.due_date, f.reduce_amount, f.reduce_apply, f.reduce_time,"
                    + " f.trade_no, f.pay_time, f.create_time, p.name as project_name,"
                    + " p.project_no"
                    + " from pm_fine f join pm_project p on p.id=f.project_id";

    private static String sql(String s) {
        if (s == null) {
            return "";
        }
        return s.trim().replace("\\", "\\\\").replace("'", "''");
    }

    private static boolean isDate(String s) {
        return s != null && s.matches("\\d{4}-\\d{2}-\\d{2}");
    }

    // 列表：管理员看全部，其他人只看自己的罚款单。
    public static List<Map<String, String>> list(String uid, boolean all) {
        return list(uid, all, null, 0, 200);
    }

    // 按状态筛选 + 分页（小程序端用；status 传 null/空表示全部）。
    public static List<Map<String, String>> list(String uid, boolean all, String status,
                                                 int offset, int size) {
        return Db.query(BASE_SELECT + where(uid, all, status) + " order by f.id desc"
                + " limit " + Math.max(0, offset) + "," + (size <= 0 ? 20 : Math.min(size, 100)));
    }

    public static long count(String uid, boolean all, String status) {
        return Db.queryLong("select count(*) from pm_fine f" + where(uid, all, status));
    }

    private static String where(String uid, boolean all, String status) {
        String where = " where 1=1";
        if (!all) {
            where += " and f.user_id=" + Db.esc(uid);
        }
        if (status != null && status.matches("[A-Z]{3,10}")) {
            where += " and f.status='" + status + "'";
        }
        return where;
    }

    public static Map<String, String> get(String id) {
        if (!Db.isId(id)) {
            return null;
        }
        return Db.queryOne(BASE_SELECT + " where f.id=" + id);
    }

    // 已有未缴罚款单的项目 id，用于在生成下拉里把它们排除掉
    public static Set<String> unpaidProjects() {
        Set<String> ids = new HashSet<String>();
        for (Map<String, String> r : Db.query(
                "select distinct project_id from pm_fine where status='UNPAID'")) {
            ids.add(r.get("project_id"));
        }
        return ids;
    }

    // 对某项目生成罚款单；返回错误提示，成功返回 null
    public static String generate(String projectId) {
        if (!Db.isId(projectId)) {
            return "项目不存在";
        }
        Map<String, String> p = ProjectDao.get(projectId);
        if (p == null) {
            return "项目不存在";
        }
        if (!isDate(p.get("end_date"))) {
            return "该项目未设置截止日期，无法计算超期天数";
        }
        if (!Db.isId(p.get("owner_id"))) {
            return "该项目未设置负责人（项目经理），无法确定罚款对象";
        }

        String endDate = p.get("end_date");
        long days = Db.queryLong("select datediff(curdate(),'" + endDate + "')");
        if (days <= 0) {
            return "该项目尚未超期，无需罚款";
        }

        // 同一项目存在未缴罚款单时，不允许再开新单
        long exists = Db.queryLong("select count(*) from pm_fine where project_id=" + projectId
                + " and status='UNPAID'");
        if (exists > 0) {
            return "该项目已有未缴纳的罚款单，请先处理";
        }

        // 同一项目、同一期（同一截止日）只允许一张罚款单：缴完也不能对同一期重复开单
        long sameTerm = Db.queryLong("select count(*) from pm_fine where project_id=" + projectId
                + " and due_date='" + endDate + "'");
        if (sameTerm > 0) {
            return "该项目本期（截止 " + endDate + "）的罚款单已生成过，不能重复开单";
        }

        int perDay = perDay();
        long amount = (long) days * perDay;
        String reason = "项目「" + p.get("name") + "」超期 " + days + " 天，按 " + perDay + " 元/天计。";
        try {
            Db.update("insert into pm_fine(project_id,user_id,user_name,amount,reason,status,"
                    + "due_date,create_time) values(" + projectId + "," + p.get("owner_id") + ",'"
                    + sql(p.get("owner_name")) + "'," + amount + ",'" + sql(reason)
                    + "','UNPAID','" + endDate + "','" + Db.now() + "')");
        } catch (RuntimeException e) {
            // 并发下可能撞唯一键 uk_project_term，当作业务提示返回，不抛 500
            String msg = String.valueOf(e.getMessage());
            if (msg.contains("uk_project_term") || msg.contains("Duplicate")) {
                return "该项目本期罚款单已生成，请勿重复提交";
            }
            throw e;
        }
        return null;
    }

    // 模拟微信支付：把状态改为已缴纳
    public static String pay(String id, String uid, boolean admin) {
        Map<String, String> f = get(id);
        if (f == null) {
            return "罚款单不存在";
        }
        if (!admin && !uid.equals(f.get("user_id"))) {
            return "只有被罚人本人可以缴纳";
        }
        if ("PAID".equals(f.get("status"))) {
            return "该罚款单已缴纳";
        }
        // 带状态条件的更新：双击/并发时只有一次能改成功
        int rows = Db.update("update pm_fine set status='PAID', trade_no='MOCK"
                + System.currentTimeMillis() + "', pay_time='" + Db.now()
                + "' where id=" + id + " and status='UNPAID'");
        if (rows == 0) {
            return "该罚款单已缴纳，请刷新后查看";
        }
        return null;
    }

    // 未缴罚款合计（元）。金额用 BigDecimal 汇总，避免 double 丢精度。
    // 有减免的单按「原额 - 已减免」算，否则台账上的合计会和实际应缴对不上。
    public static long sumUnpaid(String uid, boolean all) {
        String where = all ? "" : " and user_id=" + Db.esc(uid);
        Map<String, String> row = Db.queryOne(
                "select ifnull(sum(amount - ifnull(reduce_amount,0)),0) as total"
                        + " from pm_fine where status='UNPAID'" + where);
        if (row == null || row.get("total") == null || row.get("total").isEmpty()) {
            return 0L;
        }
        try {
            return new BigDecimal(row.get("total"))
                    .setScale(0, RoundingMode.HALF_UP).longValue();
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    // ================= PM-087 罚款减免 / 申诉 =================

    // 应缴金额 = 罚款金额 - 已生效的减免
    public static long netAmount(Map<String, String> f) {
        if (f == null) {
            return 0L;
        }
        try {
            BigDecimal amount = new BigDecimal(f.get("amount") == null ? "0" : f.get("amount"));
            BigDecimal reduce = new BigDecimal(
                    f.get("reduce_amount") == null || f.get("reduce_amount").isEmpty()
                            ? "0" : f.get("reduce_amount"));
            return amount.subtract(reduce).setScale(0, RoundingMode.HALF_UP).longValue();
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    // 申请中的减免金额（0 表示没有在途申请）
    public static long applyAmount(Map<String, String> f) {
        if (f == null) {
            return 0L;
        }
        try {
            return new BigDecimal(f.get("reduce_apply") == null || f.get("reduce_apply").isEmpty()
                    ? "0" : f.get("reduce_apply")).setScale(0, RoundingMode.HALF_UP).longValue();
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    // 提交减免申请：金额暂存 reduce_apply，同时写一条 pm_approval 走统一审批流，
    // 审批通过后由 ApprovalDao.decide 把 reduce_apply 挪到 reduce_amount 才真正生效。
    public static String applyReduce(String id, String amountText, String reason,
                                     String uid, String uname) {
        Map<String, String> f = get(id);
        if (f == null) {
            return "罚款单不存在";
        }
        if (!uid.equals(f.get("user_id"))) {
            return "只有被罚人本人可以申请减免";
        }
        if ("PAID".equals(f.get("status"))) {
            return "该罚款单已缴纳，无需减免";
        }
        if (applyAmount(f) > 0) {
            return "该罚单已有减免申请正在审批中，请等待处理";
        }
        long payable = netAmount(f);
        long amount;
        try {
            amount = Long.parseLong(amountText == null ? "" : amountText.trim());
        } catch (NumberFormatException e) {
            return "减免金额必须是整数元";
        }
        if (amount <= 0) {
            return "减免金额必须大于 0";
        }
        if (amount > payable) {
            return "减免金额不能超过应缴金额 " + payable + " 元";
        }
        if (reason == null || reason.trim().isEmpty()) {
            return "请填写减免理由";
        }

        // 带条件更新：并发或重复提交时只有一次能占住 reduce_apply
        int rows = Db.update("update pm_fine set reduce_apply=" + amount
                + " where id=" + id + " and status='UNPAID' and ifnull(reduce_apply,0)=0");
        if (rows == 0) {
            return "该罚单状态已变化，请刷新后重试";
        }

        String title = "罚款减免申请：" + nvl(f.get("project_name")) + " ¥" + amount;
        String detail = "罚单 #" + id + " 应缴 " + payable + " 元，申请减免 " + amount
                + " 元。理由：" + reason.trim();
        Db.update("insert into pm_approval(biz_type,biz_id,title,applicant_id,applicant,"
                + "status,detail,create_time) values('FINE_REDUCE'," + id + ",'" + sql(title)
                + "'," + uid + ",'" + sql(uname) + "','PENDING','" + sql(detail)
                + "','" + Db.now() + "')");

        // 通知管理员/项目经理去审
        for (Map<String, String> mgr : RemindDao.managers()) {
            long rid = RemindDao.add(mgr.get("id"), mgr.get("user_name"), "APPROVAL",
                    "待审批：罚款减免申请", detail, "/approval?action=list");
            if (rid > 0) {
                String[] r = WeChatNotifier.send("待审批：罚款减免申请", detail);
                RemindDao.markWeChat(rid, r[0], r[1]);
            }
        }
        return null;
    }

    // 导出用：不分页，最多 10000 条
    public static List<Map<String, String>> exportList(String uid, boolean all, String status) {
        return Db.query(BASE_SELECT + where(uid, all, status) + " order by f.id desc limit 10000");
    }

    private static String nvl(String s) {
        return s == null ? "" : s;
    }
}
