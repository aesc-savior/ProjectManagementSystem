package pm.dao;

import java.time.LocalDate;
import java.time.temporal.IsoFields;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// 周报：填写、提交、撤回、审核、查询、导出与按周统计
public class WeeklyDao {

    private static final String BASE_SELECT =
            "select w.id, w.project_id, w.user_id, w.week_no, w.done_text, w.plan_text, w.issue_text,"
                    + " w.hours, w.progress, w.status, w.review, w.score, w.submit_time, w.create_time,"
                    + " w.reviewer, w.review_time, w.attach_name, w.attach_path, w.attach_size, w.withdraw_time,"
                    + " p.project_no, p.name as project_name, u.user_name"
                    + " from pm_weekly w join pm_project p on p.id=w.project_id"
                    + " join pm_user u on u.id=w.user_id";

    public static String currentWeek() {
        LocalDate d = LocalDate.now();
        int week = d.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR);
        int year = d.get(IsoFields.WEEK_BASED_YEAR);
        return year + "-W" + String.format("%02d", week);
    }

    // 2026-W05 → 202605，用于规范化文件名
    public static String weekCompact(String weekNo) {
        if (weekNo == null || !weekNo.matches("\\d{4}-W\\d{2}")) {
            return "";
        }
        return weekNo.substring(0, 4) + weekNo.substring(6);
    }

    // 周报文件名规范化（PM-031）：项目编号-YYYYWW-姓名-周报
    // seq>1 时追加序号，用于批量导出时避免同名覆盖
    public static String fileName(String projectNo, String weekNo, String userName, int seq, String ext) {
        String base = (projectNo == null || projectNo.isEmpty() ? "项目" : projectNo)
                + "-" + weekCompact(weekNo)
                + "-" + (userName == null || userName.isEmpty() ? "成员" : userName)
                + "-周报";
        if (seq > 1) {
            base = base + "(" + seq + ")";
        }
        return base + (ext == null || ext.isEmpty() ? "" : "." + ext);
    }

    // 附件下载统一命名：{日期}-{第X周周报}-{汇报人}
    // 日期取提交日期，未提交（草稿）时退回建档日期，都没有则取当天
    public static String downloadName(Map<String, String> row, String ext) {
        String date = datePart(row == null ? null : row.get("submit_time"));
        if (date.isEmpty()) {
            date = datePart(row == null ? null : row.get("create_time"));
        }
        if (date.isEmpty()) {
            date = LocalDate.now().toString();
        }
        String who = cleanName(row == null ? null : row.get("user_name"));
        if (who.isEmpty()) {
            who = "未知汇报人";
        }
        String base = date + "-第" + weekIndex(row == null ? null : row.get("week_no")) + "周周报-" + who;
        return base + (ext == null || ext.isEmpty() ? "" : "." + ext);
    }

    // "2026-W50" -> "50"；格式异常时退回当前周，保证文件名始终可读
    private static String weekIndex(String weekNo) {
        if (weekNo != null && weekNo.matches("\\d{4}-W\\d{2}")) {
            return String.valueOf(Integer.parseInt(weekNo.substring(6)));
        }
        LocalDate d = LocalDate.now();
        return String.valueOf(d.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR));
    }

    // 从 "2026-12-10 17:11:52" 之类的写法里取出 yyyy-MM-dd
    private static String datePart(String ts) {
        if (ts == null) {
            return "";
        }
        String s = ts.trim().replace('/', '-');
        if (s.length() >= 10 && s.substring(0, 10).matches("\\d{4}-\\d{2}-\\d{2}")) {
            return s.substring(0, 10);
        }
        return "";
    }

    // 去掉文件名非法字符，避免各系统下载失败
    private static String cleanName(String name) {
        if (name == null) {
            return "";
        }
        String s = name.replaceAll("[\\\\/:*?\"<>|\\r\\n\\t]", "").trim();
        return s.length() > 40 ? s.substring(0, 40) : s;
    }

    public static String buildWhere(String projectId, String userId, String weekNo, String status,
                                    String uid, boolean all) {
        List<String> w = new ArrayList<String>();
        w.add("p.del_flag=0");
        if (Db.isId(projectId)) {
            w.add("w.project_id=" + projectId);
        }
        if (Db.isId(userId)) {
            w.add("w.user_id=" + userId);
        }
        if (weekNo != null && weekNo.matches("\\d{4}-W\\d{2}")) {
            w.add("w.week_no='" + weekNo + "'");
        }
        if (status != null && status.matches("[A-Z]{3,10}")) {
            w.add("w.status='" + status + "'");
        }
        return " where " + String.join(" and ", w) + ProjectDao.scope(uid, all);
    }

    // 排序白名单，避免把前端参数拼进 order by
    private static String orderBy(String sort, String order) {
        String col;
        if ("status".equals(sort)) {
            col = "w.status";
        } else if ("project".equals(sort)) {
            col = "p.name";
        } else if ("member".equals(sort)) {
            col = "u.user_name";
        } else if ("hours".equals(sort)) {
            col = "w.hours";
        } else if ("submit".equals(sort)) {
            col = "w.submit_time";
        } else {
            col = "w.week_no";
        }
        String dir = "asc".equalsIgnoreCase(order) ? "asc" : "desc";
        return " order by " + col + " " + dir + ", w.id desc";
    }

    public static List<Map<String, String>> list(String projectId, String userId, String weekNo,
                                                 String status, int page, int size,
                                                 String uid, boolean all) {
        return list(projectId, userId, weekNo, status, page, size, uid, all, "", "");
    }

    public static List<Map<String, String>> list(String projectId, String userId, String weekNo,
                                                 String status, int page, int size,
                                                 String uid, boolean all, String sort, String order) {
        int offset = Math.max(0, (page - 1) * size);
        return Db.query(BASE_SELECT + buildWhere(projectId, userId, weekNo, status, uid, all)
                + orderBy(sort, order) + " limit " + offset + "," + size);
    }

    // 导出用：不分页（超过上限时调用方需提示，避免“导出了一半还不知道”）
    public static final int EXPORT_LIMIT = 10000;

    public static List<Map<String, String>> listAll(String projectId, String userId, String weekNo,
                                                    String status, String uid, boolean all,
                                                    String sort, String order) {
        return Db.query(BASE_SELECT + buildWhere(projectId, userId, weekNo, status, uid, all)
                + orderBy(sort, order) + " limit " + EXPORT_LIMIT);
    }

    public static long count(String projectId, String userId, String weekNo, String status,
                             String uid, boolean all) {
        return Db.queryLong("select count(*) from pm_weekly w join pm_project p on p.id=w.project_id"
                + buildWhere(projectId, userId, weekNo, status, uid, all));
    }

    // 当前查询条件下本人工时合计（PM-030 工时自动汇总）
    public static String sumHours(String projectId, String userId, String weekNo, String status,
                                  String uid, boolean all) {
        Map<String, String> row = Db.queryOne("select ifnull(sum(w.hours),0) as h from pm_weekly w"
                + " join pm_project p on p.id=w.project_id"
                + buildWhere(projectId, userId, weekNo, status, uid, all));
        return row == null ? "0" : row.get("h");
    }

    public static Map<String, String> get(String id) {
        if (!Db.isId(id)) {
            return null;
        }
        return Db.queryOne(BASE_SELECT + " where w.id=" + id);
    }

    public static boolean exists(String projectId, String userId, String weekNo, String excludeId) {
        String sql = "select count(*) from pm_weekly where project_id=" + Db.esc(projectId)
                + " and user_id=" + Db.esc(userId) + " and week_no='" + Db.esc(weekNo) + "'";
        if (Db.isId(excludeId)) {
            sql += " and id<>" + excludeId;
        }
        return Db.queryLong(sql) > 0;
    }

    // 新增或修改；返回周报 id。仅草稿/退回态允许改写（PM-032）
    // 返回 null 表示“没有真正写入”（状态已被改、或撞了同人同周唯一键），
    // 调用方必须据此给出失败提示，不能一律报“保存成功”。
    // 完成度取值：空 / 非数字 / 越界(0~100) 一律写 NULL（视为未填报），合法值统一两位小数
    private static String progressValue(String v) {
        if (v == null) {
            return "null";
        }
        String t = v.trim();
        if (t.isEmpty() || !t.matches("\\d{1,3}(\\.\\d{1,2})?")) {
            return "null";
        }
        try {
            double d = Double.parseDouble(t);
            if (d < 0 || d > 100) {
                return "null";
            }
            return String.format(java.util.Locale.ROOT, "%.2f", d);
        } catch (NumberFormatException e) {
            return "null";
        }
    }

    public static String save(String id, Map<String, String> p) {
        String projectId = Db.isId(p.get("projectId")) ? p.get("projectId") : "0";
        String userId = Db.isId(p.get("userId")) ? p.get("userId") : "0";
        String weekNo = Db.esc(p.get("weekNo"));
        String done = Db.esc(p.get("done"));
        String plan = Db.esc(p.get("plan"));
        String issue = Db.esc(p.get("issue"));
        String hours = p.get("hours") == null || p.get("hours").trim().isEmpty() ? "0" : Db.esc(p.get("hours"));
        if (!hours.matches("\\d{1,3}(\\.\\d{1,2})?")) {
            hours = "0";
        }
        // 完成度：空值写 NULL（表示未填报），越界或非数字一律视为未填报，由 Servlet 负责提示
        String progressSql = progressValue(p.get("progress"));
        if (Db.isId(id)) {
            int n = Db.update("update pm_weekly set done_text='" + done + "', plan_text='" + plan + "', issue_text='"
                    + issue + "', hours=" + hours + ", progress=" + progressSql + " where id=" + id
                    + " and status in ('DRAFT','REJECTED')");
            return n > 0 ? id : null;
        }
        try {
            Db.update("insert into pm_weekly(project_id,user_id,week_no,done_text,plan_text,issue_text,hours,"
                    + "progress,status,create_time) values(" + projectId + "," + userId + ",'" + weekNo + "','"
                    + done + "','" + plan + "','" + issue + "'," + hours + "," + progressSql
                    + ",'DRAFT','" + Db.now() + "')");
        } catch (RuntimeException e) {
            // 并发提交时唯一键 uk_week 会拦下第二次插入，这里转成“已存在”而不是 500
            String m = e.getMessage() == null ? "" : e.getMessage();
            if (m.contains("Duplicate entry") || m.contains("uk_week")) {
                return null;
            }
            throw e;
        }
        Map<String, String> row = Db.queryOne("select id from pm_weekly where project_id=" + projectId
                + " and user_id=" + userId + " and week_no='" + weekNo + "'");
        return row == null ? null : row.get("id");
    }

    public static void updateAttach(String id, String name, String path, long size) {
        if (Db.isId(id)) {
            Db.update("update pm_weekly set attach_name='" + Db.esc(name) + "', attach_path='"
                    + Db.esc(path) + "', attach_size=" + size + " where id=" + id);
        }
    }

    public static void clearAttach(String id) {
        if (Db.isId(id)) {
            Db.update("update pm_weekly set attach_name=null, attach_path=null, attach_size=0 where id=" + id);
        }
    }

    public static void submit(String id) {
        if (Db.isId(id)) {
            Db.update("update pm_weekly set status='SUBMITTED', submit_time='" + Db.now()
                    + "' where id=" + id + " and status in ('DRAFT','REJECTED')");
        }
    }

    // 撤回：已提交未审核可撤回为草稿（PM-032）
    // 同时清掉 submit_time，否则列表里会出现“草稿”却带提交时间的记录
    public static boolean withdraw(String id) {
        if (!Db.isId(id)) {
            return false;
        }
        int n = Db.update("update pm_weekly set status='DRAFT', submit_time=null, withdraw_time='" + Db.now()
                + "' where id=" + id + " and status='SUBMITTED'");
        return n > 0;
    }

    // 审核：只对“已提交”生效；返回 false 表示状态已变、本次未写入
    // score 传空表示本次不打分，写 null（避免未评分被展示成 0 分）
    public static boolean review(String id, boolean pass, String review, String score, String reviewer) {
        if (!Db.isId(id)) {
            return false;
        }
        String scoreVal = "null";
        if (score != null && !score.trim().isEmpty() && score.trim().matches("\\d{1,3}")) {
            int v = Integer.parseInt(score.trim());
            if (v >= 0 && v <= 100) {
                scoreVal = String.valueOf(v);
            }
        }
        int n = Db.update("update pm_weekly set status='" + (pass ? "REVIEWED" : "REJECTED")
                + "', review='" + Db.esc(review) + "', score=" + scoreVal
                + ", reviewer='" + Db.esc(reviewer) + "', review_time='" + Db.now()
                + "' where id=" + id + " and status='SUBMITTED'");
        return n > 0;
    }

    // 删除草稿/退回态周报（已提交、已审核不允许删除，保证审计链完整）
    public static boolean delete(String id) {
        if (!Db.isId(id)) {
            return false;
        }
        return Db.update("delete from pm_weekly where id=" + id
                + " and status in ('DRAFT','REJECTED')") > 0;
    }

    public static List<Map<String, String>> countByStatus(String uid, boolean all) {
        return Db.query("select w.status, count(*) as cnt from pm_weekly w join pm_project p on p.id=w.project_id"
                + buildWhere("", "", "", "", uid, all) + " group by w.status order by cnt desc");
    }

    // 未交名单与提交统计（PM-034 / PM-037）
    // 应交集合 = 项目成员 ∪ 项目负责人，同一人只保留一行并取最高权限角色
    // （负责人同时被登记为 VIEWER 成员时仍算应交，反之项目内只读成员不算）
    private static final String MEMBER_UNION =
            "select t.project_id as project_id, t.user_id as user_id,"
                    + " min(t.role_code) as role_code from ("
                    + " select m.project_id, m.user_id, m.role_code from pm_project_member m"
                    + " union all select p2.id, p2.owner_id, 'MANAGER' from pm_project p2 where p2.owner_id>0"
                    + ") t group by t.project_id, t.user_id";

    // 应交未交名单：项目成员（含负责人，排除只读成员）中，该周未提交/未审核的人
    // projectId 为空时按当前用户可见范围统计全部项目
    public static List<Map<String, String>> missing(String projectId, String weekNo,
                                                    String uid, boolean all) {
        List<String> w = new ArrayList<String>();
        w.add("p.del_flag=0");
        w.add("p.status in ('RUNNING','PAUSED','PENDING')");
        w.add("u.status='NORMAL'");
        w.add("u.del_flag=0");
        w.add("u.role_code<>'VIEWER'");
        w.add("x.role_code<>'VIEWER'");
        if (Db.isId(projectId)) {
            w.add("p.id=" + projectId);
        }
        w.add("not exists(select 1 from pm_weekly w2 where w2.project_id=p.id"
                + " and w2.user_id=u.id and w2.week_no='" + Db.esc(weekNo) + "'"
                + " and w2.status in ('SUBMITTED','REVIEWED'))");
        return Db.query("select u.id as user_id, u.user_name, p.id as project_id, p.project_no,"
                + " p.name as project_name, p.owner_id"
                + " from (" + MEMBER_UNION + ") x"
                + " join pm_user u on u.id=x.user_id"
                + " join pm_project p on p.id=x.project_id"
                + " where " + String.join(" and ", w) + ProjectDao.scope(uid, all)
                + " order by p.id, u.id");
    }

    // 按项目汇总某周的应交/已交/未交数量
    // 已交只统计“当前应交集合内”的人，避免成员被移出项目后出现 已交 > 应交
    public static List<Map<String, String>> statByProject(String weekNo, String uid, boolean all) {
        String wk = Db.esc(weekNo);
        return Db.query("select p.id as project_id, p.project_no, p.name as project_name,"
                + " (select count(*) from (" + MEMBER_UNION + ") x"
                + "   join pm_user u2 on u2.id=x.user_id"
                + "   where x.project_id=p.id and x.role_code<>'VIEWER'"
                + "   and u2.status='NORMAL' and u2.del_flag=0 and u2.role_code<>'VIEWER') as due_cnt,"
                + " (select count(distinct w2.user_id) from pm_weekly w2"
                + "   join (" + MEMBER_UNION + ") y on y.project_id=w2.project_id and y.user_id=w2.user_id"
                + "   where w2.project_id=p.id and y.role_code<>'VIEWER'"
                + "   and w2.week_no='" + wk + "' and w2.status in ('SUBMITTED','REVIEWED')) as done_cnt"
                + " from pm_project p where p.del_flag=0 and p.status in ('RUNNING','PAUSED','PENDING')"
                + ProjectDao.scope(uid, all) + " order by p.id");
    }

    // 项目完成度（期中评估）：完成度来自组长填报，系统只做取数与汇总，不对周报文本做任何推断。
    // 取数规则：只认「已提交/已审核」且有填报值的周报；按周次倒序取最新一周，
    //          同一周优先项目负责人填报的那份，其次取较晚提交的一份（id 倒序）。
    // 附带任务完成率（pm_task 已完成/全部），与填报值对照，用于发现口径偏差。
    public static List<Map<String, String>> progressByProject(String uid, boolean all) {
        return Db.query("select p.id as project_id, p.project_no, p.name as project_name, p.status,"
                + " o.user_name as owner_name,"
                + " w.week_no as last_week, w.progress as progress, w.submit_time,"
                + " ru.user_name as reporter_name,"
                + " (select count(*) from pm_task t where t.project_id=p.id and t.del_flag=0) as task_all,"
                + " (select count(*) from pm_task t where t.project_id=p.id and t.del_flag=0"
                + "   and t.status='DONE') as task_done"
                + " from pm_project p"
                + " left join pm_user o on o.id=p.owner_id"
                + " left join pm_weekly w on w.id=("
                + "   select w2.id from pm_weekly w2"
                + "   where w2.project_id=p.id and w2.progress is not null"
                + "     and w2.status in ('SUBMITTED','REVIEWED')"
                + "   order by w2.week_no desc, (w2.user_id=p.owner_id) desc, w2.id desc limit 1)"
                + " left join pm_user ru on ru.id=w.user_id"
                + " where p.del_flag=0 and p.status in ('RUNNING','PAUSED','PENDING')"
                + ProjectDao.scope(uid, all)
                + " order by p.id");
    }

    // 近 N 个自然周的提交情况（PM-037 出图用）
    // 与“提交率”同口径：分母是当前应交人数，缺席的周补 0，避免只画出“有数据的周”
    public static List<Map<String, String>> trend(int weeks, String uid, boolean all) {
        int n = Math.max(1, weeks);
        long due = 0;
        for (Map<String, String> r : statByProject(currentWeek(), uid, all)) {
            try {
                due += Long.parseLong(r.get("due_cnt"));
            } catch (Exception ignore) {
                // 忽略异常行
            }
        }
        List<String> weekList = new ArrayList<String>();
        List<String> quoted = new ArrayList<String>();
        LocalDate d = LocalDate.now();
        for (int i = 0; i < n; i++) {
            LocalDate x = d.minusWeeks(i);
            String w = x.get(IsoFields.WEEK_BASED_YEAR) + "-W"
                    + String.format("%02d", x.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR));
            weekList.add(w);
            quoted.add("'" + w + "'");
        }
        List<Map<String, String>> rows = Db.query("select w.week_no,"
                + " count(distinct case when w.status in ('SUBMITTED','REVIEWED') then w.user_id end) as done_cnt"
                + " from pm_weekly w join pm_project p on p.id=w.project_id"
                + buildWhere("", "", "", "", uid, all)
                + " and w.week_no in (" + String.join(",", quoted) + ")"
                + " group by w.week_no");
        java.util.Map<String, String> done = new java.util.HashMap<String, String>();
        for (Map<String, String> r : rows) {
            done.put(r.get("week_no"), r.get("done_cnt"));
        }
        List<Map<String, String>> out = new ArrayList<Map<String, String>>();
        for (String w : weekList) {
            Map<String, String> m = new java.util.LinkedHashMap<String, String>();
            m.put("week_no", w);
            m.put("done_cnt", done.containsKey(w) ? done.get(w) : "0");
            m.put("due_cnt", String.valueOf(due));
            out.add(m);
        }
        return out;
    }

    // 完成度随周次变化（趋势图用），返回近 n 周且按时间正序（旧 → 新）。
    // 口径与「项目完成度（期中评估）」保持一致：只认状态为「已提交/已审核」且有填报值的周报。
    // projectId 为空 → 全局基线：每周先按项目去重（同周同项目取一条，负责人优先、id 倒序），
    //                再对当周有填报的项目求算术平均；非空 → 只取该项目。
    // 无填报的周 progress 返回空串，由页面断开曲线：不对缺口做插值，避免把估算值当成实测值。
    public static List<Map<String, String>> progressTrend(String projectId, int weeks, String uid, boolean all) {
        int n = Math.max(1, Math.min(weeks, 52));
        List<String> weekList = new ArrayList<String>();
        List<String> quoted = new ArrayList<String>();
        LocalDate d = LocalDate.now();
        for (int i = n - 1; i >= 0; i--) {
            LocalDate x = d.minusWeeks(i);
            String w = x.get(IsoFields.WEEK_BASED_YEAR) + "-W"
                    + String.format("%02d", x.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR));
            weekList.add(w);
            quoted.add("'" + w + "'");
        }
        boolean one = projectId != null && !projectId.trim().isEmpty();
        List<Map<String, String>> rows = Db.query("select w.week_no, w.project_id, w.progress"
                + " from pm_weekly w join pm_project p on p.id=w.project_id"
                + " where p.del_flag=0 and w.progress is not null"
                + " and w.status in ('SUBMITTED','REVIEWED')"
                + " and w.week_no in (" + String.join(",", quoted) + ")"
                + (one ? " and w.project_id=" + Db.esc(projectId.trim()) : "")
                + ProjectDao.scope(uid, all)
                + " order by w.week_no, w.project_id, (w.user_id=p.owner_id) desc, w.id desc");

        // 周次 → (项目 → 该周采用的完成度)，同周同项目只保留排序后的第一条
        Map<String, Map<String, Double>> shard = new java.util.HashMap<String, Map<String, Double>>();
        for (Map<String, String> r : rows) {
            String w = r.get("week_no");
            String pid = r.get("project_id");
            if (w == null || w.isEmpty() || pid == null || pid.isEmpty()) {
                continue;
            }
            double v;
            try {
                v = Double.parseDouble(r.get("progress"));
            } catch (Exception ignore) {
                continue;
            }
            if (v < 0 || v > 100) {
                continue;
            }
            Map<String, Double> m = shard.get(w);
            if (m == null) {
                m = new java.util.LinkedHashMap<String, Double>();
                shard.put(w, m);
            }
            if (!m.containsKey(pid)) {
                m.put(pid, v);
            }
        }

        List<Map<String, String>> out = new ArrayList<Map<String, String>>();
        for (String w : weekList) {
            Map<String, String> o = new java.util.LinkedHashMap<String, String>();
            o.put("week_no", w);
            Map<String, Double> m = shard.get(w);
            if (m == null || m.isEmpty()) {
                o.put("progress", "");
                o.put("projects", "0");
            } else {
                double sum = 0;
                for (Double v : m.values()) {
                    sum += v;
                }
                o.put("progress", String.format(java.util.Locale.ROOT, "%.1f", sum / m.size()));
                o.put("projects", String.valueOf(m.size()));
            }
            out.add(o);
        }
        return out;
    }
}
