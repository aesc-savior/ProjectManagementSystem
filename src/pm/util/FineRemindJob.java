package pm.util;

import pm.dao.Db;
import pm.dao.RemindDao;
import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;

import java.time.Duration;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * 罚款逾期未缴提醒（PM-087 的配套能力）。
 *
 * 每天 09:00 扫一遍：状态仍是 UNPAID、且超期截止日已过 N 天（默认 7 天）的罚单，
 * 给被罚人发一条站内提醒，同时给管理员/项目经理发一条汇总，两条通道都走 RemindDao
 * + WeChatNotifier，和 PC 端的周报催交共用一套。
 *
 * 开关：pm.fine.remind.enabled（环境变量 PM_FINE_REMIND_ENABLED），默认 true；
 *       阈值：pm.fine.remind.days（PM_FINE_REMIND_DAYS），默认 7。
 */
public class FineRemindJob implements ServletContextListener {

    private ScheduledExecutorService pool;

    @Override
    public void contextInitialized(ServletContextEvent sce) {
        if (!Conf.getBool("pm.fine.remind.enabled", "PM_FINE_REMIND_ENABLED", true)) {
            log("罚款逾期提醒定时任务已禁用");
            return;
        }
        ZonedDateTime now = ZonedDateTime.now();
        ZonedDateTime target = now.withHour(9).withMinute(0).withSecond(0).withNano(0);
        if (!target.isAfter(now)) {
            target = target.plusDays(1);
        }
        long delay = Math.max(60, Duration.between(now, target).getSeconds());
        pool = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "fine-remind");
            t.setDaemon(true);
            return t;
        });
        pool.scheduleAtFixedRate(this::runOnce, delay, 24 * 3600L, TimeUnit.SECONDS);
        log("罚款逾期提醒定时任务已启动，下次执行：" + target);
    }

    private void runOnce() {
        try {
            int days = Conf.getInt("pm.fine.remind.days", "PM_FINE_REMIND_DAYS", 7);
            if (days < 1) {
                days = 7;
            }
            List<Map<String, String>> rows = overdue(days);
            if (rows.isEmpty()) {
                log("罚款逾期检查完成，没有逾期未缴的罚单");
                return;
            }
            StringBuilder summary = new StringBuilder();
            int sent = 0;
            for (Map<String, String> f : rows) {
                String title = "罚款逾期未缴提醒 · " + nvl(f.get("project_no"));
                String content = "项目 " + nvl(f.get("project_no")) + "（" + nvl(f.get("project_name"))
                        + "）的罚款单 #" + nvl(f.get("id")) + " 应缴 " + nvl(f.get("net_amount"))
                        + " 元，已逾期 " + nvl(f.get("overdue_days")) + " 天未缴纳，请尽快处理。";
                long rid = RemindDao.add(f.get("user_id"), f.get("user_name"), "FINE",
                        title, content, "/fine?action=list&id=" + f.get("id"));
                if (rid > 0) {
                    String[] r = WeChatNotifier.send(title, content);
                    RemindDao.markWeChat(rid, r[0], r[1]);
                    sent++;
                }
                summary.append(nvl(f.get("user_name"))).append("(").append(nvl(f.get("project_no")))
                        .append(" ").append(nvl(f.get("net_amount"))).append("元) ");
            }

            // 汇总给管理员/项目经理：一条覆盖全部，避免逐个刷屏
            if (sent > 0) {
                String t = "罚款逾期汇总 · " + rows.size() + " 笔待处理";
                String c = "逾期未缴 " + rows.size() + " 笔：" + summary;
                for (Map<String, String> mgr : RemindDao.managers()) {
                    long rid = RemindDao.add(mgr.get("id"), mgr.get("user_name"), "FINE", t, c,
                            "/fine?action=list");
                    if (rid > 0) {
                        String[] r = WeChatNotifier.send(t, c);
                        RemindDao.markWeChat(rid, r[0], r[1]);
                    }
                }
            }
            log("罚款逾期提醒已执行，逾期 " + rows.size() + " 笔，新建提醒 " + sent + " 条");
        } catch (Throwable t) {
            log("罚款逾期提醒执行失败：" + t.getMessage());
        }
    }

    // 未执行 upgrade_fine_reduce.sql 时表里没有 reduce_amount 列，回退到只看 amount，
    // 保证队友只拉代码不跑脚本也不会让定时任务报错。
    private List<Map<String, String>> overdue(int days) {
        String base = "select f.id, f.user_id, f.user_name, f.due_date,"
                + " datediff(curdate(), f.due_date) as overdue_days,"
                + " p.project_no, p.name as project_name, ";
        String tail = " from pm_fine f join pm_project p on p.id=f.project_id"
                + " where f.status='UNPAID' and f.due_date is not null"
                + " and datediff(curdate(), f.due_date) >= " + days
                + " order by f.due_date";
        try {
            return Db.query(base + " f.amount, ifnull(f.reduce_amount,0) as reduce_amount,"
                    + " (f.amount - ifnull(f.reduce_amount,0)) as net_amount" + tail);
        } catch (RuntimeException e) {
            List<Map<String, String>> rows = new ArrayList<Map<String, String>>();
            for (Map<String, String> r : Db.query(base + " f.amount, f.amount as net_amount" + tail)) {
                Map<String, String> one = new LinkedHashMap<String, String>(r);
                one.put("reduce_amount", "0");
                rows.add(one);
            }
            return rows;
        }
    }

    private static String nvl(String s) {
        return s == null ? "" : s;
    }

    private void log(String msg) {
        System.out.println("[FineRemindJob] " + msg);
    }

    @Override
    public void contextDestroyed(ServletContextEvent sce) {
        if (pool != null) {
            pool.shutdownNow();
        }
    }
}
