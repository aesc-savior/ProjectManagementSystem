package pm.util;

import pm.dao.Db;
import pm.dao.RemindDao;

import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

// 任务到期预警：每天 08:30
public class TaskDueRemindJob implements ServletContextListener {

    private ScheduledExecutorService pool;

    @Override
    public void contextInitialized(ServletContextEvent sce) {
        pool = Executors.newSingleThreadScheduledExecutor();
        long delay = initialDelay();
        pool.scheduleAtFixedRate(new Runnable() {
            @Override
            public void run() {
                try {
                    scan();
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
        }, delay, 24 * 60 * 60, TimeUnit.SECONDS);
    }

    @Override
    public void contextDestroyed(ServletContextEvent sce) {
        if (pool != null) {
            pool.shutdownNow();
        }
    }

    private static long initialDelay() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime at = now.withHour(8).withMinute(30).withSecond(0).withNano(0);
        if (!at.isAfter(now)) {
            at = at.plusDays(1);
        }
        return java.time.Duration.between(now, at).getSeconds();
    }

    private void scan() {
        List<Map<String, String>> rows = Db.query(
                "select t.id,t.title,t.due_date,t.assignee_id,"
                        + " ifnull(u.user_name,'') as assignee"
                        + " from pm_task t left join pm_user u on u.id=t.assignee_id"
                        + " where t.del_flag=0 and t.status not in ('DONE','CANCELED')"
                        + " and t.due_date is not null"
                        + " and t.due_date <= date_add(curdate(), interval 3 day)"
                        + " and t.due_date >= date_sub(curdate(), interval 30 day)");
        for (Map<String, String> t : rows) {
            String uid = t.get("assignee_id");
            if (!Db.isId(uid)) {
                continue;
            }
            String due = t.get("due_date");
            boolean overdue = due.compareTo(Db.today()) < 0;
            String title = (overdue ? "任务已逾期：" : "任务即将到期：") + t.get("title");
            String content = "截止日期：" + due + "，请及时处理。";
            RemindDao.add(uid, t.get("assignee"), "TASK_DUE", title, content,
                    "/task?action=editForm&id=" + t.get("id"), false);
        }
    }
}