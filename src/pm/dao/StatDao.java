package pm.dao;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class StatDao {
    //用户能看到的项目及相关信息
    public static List<Map<String, String>> myProjects(String uid, boolean all) {
        String sql = "select p.id, p.name, p.budget, p.actual_cost, p.status, p.start_date, p.end_date, u.user_name as owner_name " +
                "from pm_project p left join pm_user u on u.id=p.owner_id " +
                "where p.del_flag=0" + ProjectDao.scope(uid, all) + " order by p.id desc";
        return Db.query(sql);
    }
    //用户参与的任务及相关信息
    public static List<Map<String, String>> myTasks(String uid, boolean all) {
        String sql = "select t.title, t.status, t.due_date, p.name as project_name, p.project_no " +
                "from pm_task t join pm_project p on p.id=t.project_id " +
                "where t.del_flag=0 and p.del_flag=0 and t.assignee_id=" + Db.esc(uid) +
                " order by t.id desc";
        return Db.query(sql);
    }
    //参与的任务数量
    public static long countMyTasks(String uid) {
        return Db.queryLong("select count(*) from pm_task where del_flag=0 and assignee_id=" + Db.esc(uid));
    }
    //已完成任务数
    public static long countMyDoneTasks(String uid) {
        return Db.queryLong("select count(*) from pm_task where del_flag=0 and status='DONE' and assignee_id=" + Db.esc(uid));
    }
    //延期任务数：发起过延期申请、已经审批通过、但到现在还没完成的任务
    public static List<Map<String, String>> myDelayTasks(String uid) {
        String sql = "select t.title, p.name as project_name, a.new_date as latest_due, a.opinion " +
                "from pm_approval a " +
                "join pm_task t on t.id = a.biz_id " +
                "join pm_project p on p.id = t.project_id " +
                "where a.biz_type='TASK_DELAY' and a.applicant_id=" + Db.esc(uid) +
                " and a.status='APPROVED' and t.status != 'DONE' and t.del_flag=0";
        return Db.query(sql);
    }
    //参与的超期项目数量：截止时间早于当前日期
    public static List<Map<String, String>> myOverdueProjects(String uid, boolean all) {
        String sql = "select p.name, p.end_date, p.status from pm_project p " +
                "where p.del_flag=0 and p.end_date < curdate() " +
                "and p.status not in ('DONE', 'CANCELED', 'ARCHIVED')" + ProjectDao.scope(uid, all);
        return Db.query(sql);
    }
    //超期任务
    public static List<Map<String, String>> myOverdueTasks(String uid) {
        String sql = "select t.title, p.name as project_name, t.due_date, t.status " +
                "from pm_task t join pm_project p on p.id = t.project_id " +
                "where t.del_flag=0 and t.due_date < curdate() " +
                "and t.status not in ('DONE', 'CANCELED') and t.assignee_id=" + Db.esc(uid);
        return Db.query(sql);
    }
    //查项目预算列表
    public static List<Map<String, String>> projectBudgetStatus(String uid, boolean all) {
        String sql = "select p.id, p.name, p.budget, p.actual_cost from pm_project p " +
                "where p.del_flag=0" + ProjectDao.scope(uid, all);
        return Db.query(sql);
    }
    //增加成本金额(成本只能增不能减)
    public static void addActualCost(String projectId, String addCost) {
        if (Db.isId(projectId)) {
            java.math.BigDecimal add;
            try { add = new java.math.BigDecimal(addCost.trim()); } catch (Exception e) { return; }
            if (add.compareTo(java.math.BigDecimal.ZERO) > 0) {
                Db.update("update pm_project set actual_cost = actual_cost + " + add.toPlainString() + " where id=" + projectId);
            }
        }
    }
    //项目预估工时与实际总工时
    public static Map<String, String> projectHours(String projectId) {
        String sql = "select ifnull(sum(estimate_hours),0) as est, ifnull(sum(actual_hours),0) as act " +
                "from pm_task where project_id=" + Db.esc(projectId) + " and del_flag=0";
        return Db.queryOne(sql);
    }
    //资源负载(参与者被分配的工时预估工时与实际总工时)
    public static List<Map<String, String>> resourceLoad(String projectId) {
        String sql = "select u.user_name, sum(t.estimate_hours) as est, sum(t.actual_hours) as act " +
                "from pm_task t join pm_user u on u.id=t.assignee_id " +
                "where t.project_id=" + Db.esc(projectId) + " and t.del_flag=0 " +
                "group by u.id, u.user_name";
        return Db.query(sql);
    }
    //团队驾驶舱选择团队(项目)下拉框
    public static List<Map<String, String>> teamProjectSelect(String uid, boolean all) {
        return Db.query("select p.id, p.name from pm_project p where p.del_flag=0" + ProjectDao.scope(uid, all) + " order by p.id desc");
    }
    //团队驾驶舱项目成员数
    public static long memberCountByProject(String projectId) {
        if (!Db.isId(projectId)) {
            return 0;
        }
        return Db.queryLong("select count(*) from pm_project_member where project_id=" + projectId);
    }
    //团队驾驶舱所有任务状态统计
    public static List<Map<String, String>> taskStatusByProject(String projectId) {
        String sql = "select t.status, count(*) as cnt from pm_task t where t.del_flag=0 and t.project_id=" + Db.esc(projectId) + " group by t.status order by cnt desc";
        return Db.query(sql);
    }
    //团队驾驶舱取项目预算与实际成本
    public static Map<String, String> projectCost(String projectId) {
        if (!Db.isId(projectId)) {
            return null;
        }
        return Db.queryOne(
                "select ifnull(budget,0) as budget, ifnull(actual_cost,0) as actual_cost " +
                        "from pm_project where id=" + projectId + " and del_flag=0");
    }
    //团队驾驶舱所有周报状态统计
    public static List<Map<String, String>> weeklyStatusByProject(String projectId) {
        String sql = "select w.status, count(*) as cnt from pm_weekly w where w.project_id=" + Db.esc(projectId) + " group by w.status order by cnt desc";
        return Db.query(sql);
    }
    // 统计任务状态分布（普通用户只看个人，管理员看全部）
    public static List<Map<String, String>> myTaskStatus(String uid, boolean all) {
        String sql = "";
        if (all) {
            sql = "select t.status, count(*) as cnt from pm_task t where t.del_flag=0 group by t.status order by cnt desc";
        } else {
            sql = "select t.status, count(*) as cnt from pm_task t where t.del_flag=0 and t.assignee_id=" + Db.esc(uid) + " group by t.status order by cnt desc";
        }
        return Db.query(sql);
    }
    //统计报表首页个人周报状态统计
    public static List<Map<String, String>> weeklyStatusByUser(String uid, boolean all) {
        String sql = "select w.status, count(*) as cnt from pm_weekly w join pm_project p on p.id=w.project_id" +
                " where w.user_id=" + Db.esc(uid) + ProjectDao.scope(uid, all) + " group by w.status order by cnt desc";
        return Db.query(sql);
    }
    //个人项目状态分布在projectDao

    //自定义报表：根据选择的维度（项目/任务）和状态查出报表数据
    public static List<Map<String, String>> customReport(String type, String status, String uid, boolean all,
                                                         String dateFrom, String dateTo) {
        String sql = "";
        if ("project".equals(type)) {
            sql = "select p.name as 项目名称, p.budget as 预算, p.actual_cost as 已用成本, " +
                    "(select round(w.progress) from pm_weekly w where w.project_id=p.id and w.progress is not null order by w.week_no desc, w.id desc limit 1) as 进度, " +
                    "case p.status when 'RUNNING' then '进行中' when 'PENDING' then '待启动' when 'PAUSED' then '暂停' when 'DONE' then '已完成' when 'CANCELED' then '已取消' when 'ARCHIVED' then '已归档' else p.status end as 状态 " +
                    "from pm_project p where p.del_flag=0" + ProjectDao.scope(uid, all);
            if (status != null && !status.isEmpty()) { sql += " and p.status='" + Db.esc(status) + "'"; }
            if (dateFrom != null && dateFrom.matches("\\d{4}-\\d{2}-\\d{2}")) { sql += " and p.start_date >= '" + dateFrom + "'"; }
            if (dateTo != null && dateTo.matches("\\d{4}-\\d{2}-\\d{2}")) { sql += " and p.start_date <= '" + dateTo + "'"; }
        } else {
            sql = "select t.title as 任务名称, p.name as 所属项目, " +
                    "case t.status when 'TODO' then '待开始' when 'DOING' then '进行中' when 'PAUSED' then '暂停' when 'DONE' then '已完成' when 'CANCELED' then '已取消' else t.status end as 状态 " +
                    "from pm_task t join pm_project p on p.id=t.project_id where t.del_flag=0";

            //只有管理员能看全部，其他人只能看自己参与的项目/任务
            if (!all) {
                sql += " and t.assignee_id=" + Db.esc(uid);
            }

            if (status != null && !status.isEmpty()) { sql += " and t.status='" + Db.esc(status) + "'"; }
            if (dateFrom != null && dateFrom.matches("\\d{4}-\\d{2}-\\d{2}")) { sql += " and t.start_date >= '" + dateFrom + "'"; }
            if (dateTo != null && dateTo.matches("\\d{4}-\\d{2}-\\d{2}")) { sql += " and t.start_date <= '" + dateTo + "'"; }
        }
        return Db.query(sql);
    }
    //报表首页最近6个月新增项目数
    public static List<Map<String, String>> monthlyNewProjects(String uid, boolean all) {
        String sql = "select date_format(p.create_time,'%Y-%m') as m, count(*) as cnt from pm_project p" +
                " where p.del_flag=0" + ProjectDao.scope(uid, all) +
                " and p.create_time >= date_sub(curdate(), interval 6 month)" +
                " group by date_format(p.create_time,'%Y-%m') order by m";
        return Db.query(sql);
    }
    //个人驾驶舱个人工时(预计和实际)
    public static Map<String, String> myHours(String uid) {
        String sql = "select ifnull(sum(estimate_hours),0) as est, ifnull(sum(actual_hours),0) as act " +
                "from pm_task where del_flag=0 and assignee_id=" + Db.esc(uid);
        return Db.queryOne(sql);
    }
    //保存统计快照记录
    public static void addSnapshot(String name, String fileName, String filePath, String data, String uid) {
        Db.update("insert into pm_stat_snapshot(name, file_name, file_path, snapshot_data, user_id, create_time) values(" +
                "'" + Db.esc(name) + "'," +
                "'" + Db.esc(fileName) + "'," +
                "'" + Db.esc(filePath) + "'," +
                "'" + Db.esc(data) + "'," +
                Db.esc(uid) + ",'" + Db.now() + "')");
    }
    //查当前用户的快照列表
    public static List<Map<String, String>> listSnapshots(String uid) {
        return Db.query("select id, name, file_name, create_time from pm_stat_snapshot " +
                "where del_flag=0 and user_id=" + Db.esc(uid) + " order by id desc");
    }
    //获取单个快照
    public static Map<String, String> getSnapshot(String id, String uid) {
        if (!Db.isId(id)) {
            return null;
        }
        return Db.queryOne("select id, name, file_name, file_path, snapshot_data from pm_stat_snapshot " +
                "where id=" + id + " and user_id=" + Db.esc(uid) + " and del_flag=0");
    }
    //删除快照记录
    public static void deleteSnapshot(String id, String uid) {
        if (!Db.isId(id)) {
            return;
        }
        Db.update("update pm_stat_snapshot set del_flag=1 where id=" + id + " and user_id=" + Db.esc(uid));
    }
    //快照修改名称
    public static void renameSnapshot(String id, String newName, String uid) {
        if (!Db.isId(id)) {
            return;
        }
        Db.update("update pm_stat_snapshot set name='" + Db.esc(newName) + "' " +
                "where id=" + id + " and user_id=" + Db.esc(uid));
    }
    //本人备忘录列表
    public static List<Map<String, String>> listMemos(String uid) {
        return Db.query("select id, title, create_time from pm_memo " +
                "where del_flag=0 and user_id=" + Db.esc(uid) + " order by id desc");
    }
    //获取个人单条备忘录内容
    public static Map<String, String> getMemo(String id, String uid) {
        if (!Db.isId(id)) {
            return null;
        }
        return Db.queryOne("select id, title, content, create_time from pm_memo " +
                "where id=" + id + " and user_id=" + Db.esc(uid) + " and del_flag=0");
    }
    //新建备忘录
    public static void addMemo(String uid, String title, String content) {
        Db.update("insert into pm_memo(user_id, title, content, create_time) values(" +
                Db.esc(uid) + ",'" + Db.esc(title) + "','" + Db.esc(content) + "','" + Db.now() + "')");
    }
    //删除备忘录记录
    public static void deleteMemo(String id) {
        if (!Db.isId(id)) {
            return;
        }
        Db.update("update pm_memo set del_flag=1 where id=" + id);
    }
    //团队留言列表
    public static List<Map<String, String>> listTeamMessages(String projectId) {
        List<Map<String, String>> empty = new ArrayList<Map<String, String>>();
        if (!Db.isId(projectId)) {
            return empty;
        }
        return Db.query("select m.id, m.title, m.create_time, u.user_name " +
                "from pm_team_message m left join pm_user u on u.id=m.user_id " +
                "where m.del_flag=0 and m.project_id=" + projectId + " order by m.id desc");
    }
    //获取团队留言内容
    public static Map<String, String> getTeamMessage(String id) {
        if (!Db.isId(id)) {
            return null;
        }
        return Db.queryOne("select m.id, m.title, m.content, m.create_time, m.user_id, u.user_name " +
                "from pm_team_message m left join pm_user u on u.id=m.user_id " +
                "where m.id=" + id + " and m.del_flag=0");
    }
    //新建团队留言
    public static void addTeamMessage(String projectId, String uid, String title, String content) {
        if (!Db.isId(projectId)) {
            return;
        }
        Db.update("insert into pm_team_message(project_id, user_id, title, content, create_time) values(" +
                projectId + "," + Db.esc(uid) + ",'" + Db.esc(title) + "','" + Db.esc(content) + "','" + Db.now() + "')");
    }
    //删除团队留言记录
    public static void deleteTeamMessage(String id) {
        if (!Db.isId(id)) {
            return;
        }
        Db.update("update pm_team_message set del_flag=1 where id=" + id);
    }
    //获取用户配置
    public static Map<String, String> getReportConfig(String uid) {
        if (!Db.isId(uid)) return null;
        Map<String, String> row = Db.queryOne("select * from pm_report_config where user_id=" + uid);
        if (row == null) {
            Db.update("insert into pm_report_config(user_id,"
                    + " projectTotal_show, projectTotal_alias, projectTotal_desc,"
                    + " doneRate_show, doneRate_alias, doneRate_desc,"
                    + " unpaidFine_show, unpaidFine_alias, unpaidFine_desc,"
                    + " delayTask_show, delayTask_alias, delayTask_desc,"
                    + " overdueProject_show, overdueProject_alias, overdueProject_desc,"
                    + " overdueTask_show, overdueTask_alias, overdueTask_desc,"
                    + " view_count, avg_cost_ms, update_time, update_user) values("
                    + uid + ","
                    + " 1,'项目总数','预算合计',"
                    + " 1,'任务完成率','个任务',"
                    + " 1,'未缴罚款','元',"
                    + " 1,'延时任务数','延期任务未完成',"
                    + " 1,'超期项目数','已过截止日期',"
                    + " 1,'超期任务数','已过截止日期',"
                    + " 0,0,'" + Db.now() + "'," + uid + ")");
            row = Db.queryOne("select * from pm_report_config where user_id=" + uid);
        }
        return row;
    }
    public static void updateReportView(String uid, int costMs) {
        if (!Db.isId(uid)) return;
        Map<String, String> row = Db.queryOne("select view_count, avg_cost_ms from pm_report_config where user_id=" + uid);
        if (row == null) return;
        int oldView = 0, oldAvg = 0;
        try { oldView = Integer.parseInt(row.get("view_count")); } catch (Exception e) {}
        try { oldAvg = Integer.parseInt(row.get("avg_cost_ms")); } catch (Exception e) {}
        int newView = oldView + 1;
        int newAvg = (int) Math.round((oldAvg * (long) oldView + costMs) / (double) newView);
        Db.update("update pm_report_config set view_count=" + newView + ", avg_cost_ms=" + newAvg
                + ", update_time='" + Db.now() + "' where user_id=" + uid);
    }
    //保存用户卡片配置
    public static void saveReportConfig(String uid, String[] shows, String[] aliases, String[] descs, String opUid) {
        if (!Db.isId(uid)) return;
        getReportConfig(uid);
        String[] keys = {"projectTotal", "doneRate", "unpaidFine", "delayTask", "overdueProject", "overdueTask"};
        StringBuilder sql = new StringBuilder("update pm_report_config set ");
        for (int i = 0; i < keys.length; i++) {
            String k = keys[i];
            String show = "1";
            if (i < shows.length && "0".equals(shows[i])) show = "0";
            String alias = "";
            if (i < aliases.length && aliases[i] != null) alias = aliases[i];
            String desc = "";
            if (i < descs.length && descs[i] != null) desc = descs[i];
            sql.append(k).append("_show=").append(show).append(",");
            sql.append(k).append("_alias='").append(Db.esc(alias)).append("',");
            sql.append(k).append("_desc='").append(Db.esc(desc)).append("',");
        }
        sql.append("update_time='").append(Db.now()).append("', update_user=");
        if (Db.isId(opUid)) {
            sql.append(opUid);
        } else {
            sql.append("NULL");
        }
        sql.append(" where user_id=").append(uid);
        Db.update(sql.toString());
    }
    //单卡片显示/隐藏
    public static void setCardShow(String uid, String cardKey, String show) {
        if (!Db.isId(uid)) return;
        getReportConfig(uid);
        String safeKey = "";
        String[] keys = {"projectTotal", "doneRate", "unpaidFine", "delayTask", "overdueProject", "overdueTask"};
        for (int i = 0; i < keys.length; i++) {
            if (keys[i].equals(cardKey)) { safeKey = keys[i]; break; }
        }
        if (safeKey.isEmpty()) return;
        String sv = "1";
        if ("0".equals(show)) sv = "0";
        Db.update("update pm_report_config set " + safeKey + "_show=" + sv + ", update_time='" + Db.now() + "' where user_id=" + uid);
    }
    //单卡片修改
    public static void updateCardText(String uid, String cardKey, String alias, String desc) {
        if (!Db.isId(uid)) return;
        getReportConfig(uid);
        String safeKey = "";
        String[] keys = {"projectTotal", "doneRate", "unpaidFine", "delayTask", "overdueProject", "overdueTask"};
        for (int i = 0; i < keys.length; i++) {
            if (keys[i].equals(cardKey)) { safeKey = keys[i]; break; }
        }
        if (safeKey.isEmpty()) return;
        Db.update("update pm_report_config set " + safeKey + "_alias='" + Db.esc(alias) + "', "
                + safeKey + "_desc='" + Db.esc(desc) + "', update_time='" + Db.now() + "' where user_id=" + uid);
    }
    //管理员可见总访问量、订阅人数、平均响应时间
    public static Map<String, String> reportAdminStat() {
        return Db.queryOne("select ifnull(sum(view_count),0) as total_view, count(*) as sub_count,"
                + " ifnull(sum(avg_cost_ms * view_count),0) as wsum, ifnull(sum(view_count),0) as vsum"
                + " from pm_report_config");
    }
}