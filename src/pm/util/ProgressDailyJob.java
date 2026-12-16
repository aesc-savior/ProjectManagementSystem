package pm.util;

import pm.dao.Db;
import pm.dao.ProgressDao;
import pm.dao.RemindDao;

import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

// 进度：每天 23:55 生成快照，第二天 08:35 检查项目进度预警
public class ProgressDailyJob implements ServletContextListener {

    private ScheduledExecutorService pool;

    @Override
    public void contextInitialized(ServletContextEvent sce) {
        pool = Executors.newSingleThreadScheduledExecutor();
        pool.scheduleAtFixedRate(new Runnable() {
            @Override
            public void run() {
                try {
                    ProgressDao.snapshotAll(Db.today());
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
        }, delay(23, 55), 24 * 60 * 60, TimeUnit.SECONDS);

        pool.scheduleAtFixedRate(new Runnable() {
            @Override
            public void run() {
                try {
                    alertAll();
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
        }, delay(8, 35), 24 * 60 * 60, TimeUnit.SECONDS);
    }

    @Override
    public void contextDestroyed(ServletContextEvent sce) {
        if (pool != null) {
            pool.shutdownNow();
        }
    }

    private static long delay(int hour, int minute) {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime at = now.withHour(hour).withMinute(minute).withSecond(0).withNano(0);
        if (!at.isAfter(now)) {
            at = at.plusDays(1);
        }
        return Duration.between(now, at).getSeconds();
    }

    private void alertAll() {
        List<Map<String, String>> ps = Db.query(
                "select p.id,p.name,p.owner_id,ifnull(u.user_name,'') as owner_name"
                        + " from pm_project p left join pm_user u on u.id=p.owner_id"
                        + " where p.del_flag=0 and p.owner_id is not null"
                        + " and p.status not in ('DONE','ARCHIVED','CANCELED')");
        for (Map<String, String> p : ps) {
            Map<String, Object> s = ProgressDao.overview(p.get("id"), Db.today());
            int delayed = ((Number) s.get("delayed")).intValue();
            double dev = ((Number) s.get("deviation")).doubleValue();
            if (delayed <= 0 && dev > -10) {
                continue;
            }
            String title = "项目进度预警：" + p.get("name");
            String content = "实际 " + String.format("%.1f%%", ((Number) s.get("actual")).doubleValue())
                    + "，计划 " + String.format("%.1f%%", ((Number) s.get("planned")).doubleValue())
                    + "，偏差 " + String.format("%.1f", dev) + " pp，延期任务 " + delayed + " 个。";
            RemindDao.add(p.get("owner_id"), p.get("owner_name"), "PROGRESS_ALERT",
                    title, content, "/progress?action=overview&projectId=" + p.get("id"), true);
        }
    }
}