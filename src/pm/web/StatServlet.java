package pm.web;

import pm.dao.ApprovalDao;
import pm.dao.Db;
import pm.dao.FineDao;
import pm.dao.ProjectDao;
import pm.dao.TaskDao;
import pm.dao.WeeklyDao;
import pm.dao.StatDao;
import pm.util.Conf;
import pm.util.XlsxUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.PrintWriter;
import java.net.URLEncoder;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class StatServlet extends HttpServlet {
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        req.setCharacterEncoding("UTF-8");
        String action = Web.p(req, "action");
        String uid = Web.uid(req);
        boolean all = Web.isAdmin(req);//有无完整权限(管理员标识)
        String type = Web.p(req, "type");
        String status = Web.p(req, "status");
        //个人驾驶舱成本处理
        if ("ajaxMyDriveTable".equals(action)) {
            resp.setContentType("application/json;charset=UTF-8");
            PrintWriter out = resp.getWriter();//获取并把数据拼成JSON字符串输出给前端
            List<Map<String, String>> budgetList = StatDao.projectBudgetStatus(uid, all);
            StringBuilder json = new StringBuilder("[");
            for (int i = 0; i < budgetList.size(); i++) {//手动拼json方便异步局部刷新，无需刷新整个页面
                Map<String, String> r = budgetList.get(i);
                if (i > 0) json.append(",");
                json.append("{\"id\":\"").append(r.get("id")).append("\",")
                        .append("\"name\":\"").append(r.get("name")).append("\",")
                        .append("\"budget\":\"").append(r.get("budget")).append("\",")
                        .append("\"actual_cost\":\"").append(r.get("actual_cost")).append("\"}");
            }
            json.append("]");
            out.print(json.toString());
            out.flush();
            return;
        }
        //个人驾驶舱顶部卡片及工时处理
        if ("ajaxMyDriveCards".equals(action)) {
            resp.setContentType("application/json;charset=UTF-8");
            PrintWriter out = resp.getWriter();
            long projectTotal = ProjectDao.countAll(uid, all);
            long taskTotal = StatDao.countMyTasks(uid);
            long taskDone = StatDao.countMyDoneTasks(uid);
            int doneRate = 0;
            if (taskTotal > 0) {
                doneRate = (int) Math.round(taskDone * 100.0 / taskTotal);
            }
            long delayTaskCount = StatDao.myDelayTasks(uid).size();
            long overdueProjCount = StatDao.myOverdueProjects(uid, all).size();
            long overdueTaskCount = StatDao.myOverdueTasks(uid).size();
            Map<String, String> myHours = StatDao.myHours(uid);
            String est = "0";
            String act = "0";
            if (myHours != null) {
                if (myHours.get("est") != null) est = myHours.get("est");
                if (myHours.get("act") != null) act = myHours.get("act");
            }
            StringBuilder json = new StringBuilder("{");
            json.append("\"projectTotal\":").append(projectTotal).append(",");
            json.append("\"doneRate\":").append(doneRate).append(",");
            json.append("\"taskTotal\":").append(taskTotal).append(",");
            json.append("\"taskDone\":").append(taskDone).append(",");
            json.append("\"delayTaskCount\":").append(delayTaskCount).append(",");
            json.append("\"overdueProjCount\":").append(overdueProjCount).append(",");
            json.append("\"overdueTaskCount\":").append(overdueTaskCount).append(",");
            json.append("\"est\":").append(est).append(",");
            json.append("\"act\":").append(act);
            json.append("}");
            out.print(json.toString());
            out.flush();
            return;
        }
        //各类excel导出
        if ("export".equals(action)) {
            List<String> headers = new ArrayList<String>();
            List<List<String>> rows = new ArrayList<List<String>>();
            String reportName = "统计报表";
            //统计报表首页
            if ("all".equals(type)) {
                reportName = "统计报表";
                headers = buildAllHeaders();
                rows = buildAllRows(uid, all);
            } else if ("myProjects".equals(type)) {//个人驾驶舱内点开查看并导出个人参加的项目
                reportName = "项目状态明细";
                List<Map<String, String>> data = StatDao.myProjects(uid, all);
                headers.add("项目名称");
                headers.add("预算");
                headers.add("已用成本");
                headers.add("状态");
                headers.add("负责人");
                for (int i = 0; i < data.size(); i++) {//逐行读取
                    Map<String, String> r = data.get(i);
                    List<String> row = new ArrayList<String>();
                    row.add(r.get("name"));
                    row.add(r.get("budget"));
                    row.add(r.get("actual_cost"));
                    row.add(transStatus(r.get("status")));
                    row.add(r.get("owner_name"));
                    rows.add(row);//将各行存起
                }
            } else if ("myTasks".equals(type)) {//个人驾驶舱内点开查看
                reportName = "任务状态明细";
                List<Map<String, String>> data = StatDao.myTasks(uid, all);
                headers.add("任务名称");
                headers.add("所属项目");
                headers.add("状态");
                headers.add("截止日期");
                for (int i = 0; i < data.size(); i++) {
                    Map<String, String> r = data.get(i);
                    List<String> row = new ArrayList<String>();
                    row.add(r.get("title"));
                    row.add(r.get("project_name"));
                    row.add(transStatus(r.get("status")));
                    row.add(r.get("due_date"));
                    rows.add(row);
                }
            } else if ("delayTasks".equals(type)) {
                reportName = "延期任务明细";
                List<Map<String, String>> data = StatDao.myDelayTasks(uid);
                headers.add("任务名称");
                headers.add("所属项目");
                headers.add("最新截止日");
                headers.add("审批意见");
                for (int i = 0; i < data.size(); i++) {
                    Map<String, String> r = data.get(i);
                    List<String> row = new ArrayList<String>();
                    row.add(r.get("title"));
                    row.add(r.get("project_name"));
                    row.add(r.get("latest_due"));
                    row.add(r.get("opinion"));
                    rows.add(row);
                }
            } else if ("overdueProjects".equals(type)) {
                reportName = "超期项目明细";
                List<Map<String, String>> data = StatDao.myOverdueProjects(uid, all);
                headers.add("项目名称"); headers.add("截止日期"); headers.add("状态");
                for (int i = 0; i < data.size(); i++) {
                    Map<String, String> r = data.get(i);
                    List<String> row = new ArrayList<String>();
                    row.add(r.get("name"));
                    row.add(r.get("end_date"));
                    row.add(transStatus(r.get("status")));
                    rows.add(row);
                }
            } else if ("overdueTasks".equals(type)) {
                reportName = "超期任务明细";
                List<Map<String, String>> data = StatDao.myOverdueTasks(uid);
                headers.add("任务名称");
                headers.add("所属项目");
                headers.add("截止日期");
                headers.add("状态");
                for (int i = 0; i < data.size(); i++) {
                    Map<String, String> r = data.get(i);
                    List<String> row = new ArrayList<String>();
                    row.add(r.get("title"));
                    row.add(r.get("project_name"));
                    row.add(r.get("due_date"));
                    row.add(transStatus(r.get("status")));
                    rows.add(row);
                }
            } else if ("custom".equals(type)) {//自定义报表导出
                String customType = req.getParameter("customType");
                reportName = "自定义报表";
                //根据自定义维度+状态(+用户权限)筛选出数据并存入data
                List<Map<String, String>> data = StatDao.customReport(customType, status, uid, all);
                if (!data.isEmpty()) {
                    Map<String, String> first = data.get(0);//报表表头
                    List<String> keys = new ArrayList<String>(first.keySet());
                    for (int k = 0; k < keys.size(); k++) {//逐个表头项存入
                        headers.add(keys.get(k));
                    }
                    for (int i = 0; i < data.size(); i++) {//遍历所有数据
                        Map<String, String> r = data.get(i);
                        List<String> row = new ArrayList<String>();
                        for (int k = 0; k < keys.size(); k++) {
                            row.add(r.get(keys.get(k)));
                        }
                        rows.add(row);//存入rows方便导出excel
                    }
                }
            }
            //统一的导出excel过程
            String userName = Web.uname(req);
            String timeStr = new SimpleDateFormat("yyyyMMdd_HHmm").format(new Date());
            String fileName = userName + "_" + reportName + "_" + timeStr + ".xlsx";
            //导出并自动下载xlsx:用户名_报表名_导出时间.xlsx
            XlsxUtil.download(resp, fileName, "数据", headers, rows);
            return;
        }
        //在个人驾驶舱中点开查看明细
        if ("detail".equals(action)) {
            List<Map<String, String>> details = new ArrayList<Map<String, String>>();
            List<String> headers = new ArrayList<String>();
            if ("myProjects".equals(type)) {
                details = StatDao.myProjects(uid, all);//根据当前用户(权限)获取相关数据
                headers.add("项目名称");
                headers.add("预算");
                headers.add("已用成本");
                headers.add("状态");
                headers.add("负责人");
                req.setAttribute("title", "我参与的项目明细");
            } else if ("myTasks".equals(type)) {
                details = StatDao.myTasks(uid, all);
                headers.add("任务名称");
                headers.add("所属项目");
                headers.add("状态");
                headers.add("截止日期");
                req.setAttribute("title", "我负责的任务明细");
            } else if ("delayTasks".equals(type)) {
                details = StatDao.myDelayTasks(uid);
                headers.add("任务名称");
                headers.add("所属项目");
                headers.add("最新截止日");
                headers.add("审批意见");
                req.setAttribute("title", "延时任务明细");
            } else if ("overdueProjects".equals(type)) {
                details = StatDao.myOverdueProjects(uid, all);
                headers.add("项目名称");
                headers.add("截止日期");
                headers.add("状态");
                req.setAttribute("title", "超期项目明细");
            } else if ("overdueTasks".equals(type)) {
                details = StatDao.myOverdueTasks(uid);
                headers.add("任务名称");
                headers.add("所属项目");
                headers.add("截止日期");
                headers.add("状态");
                req.setAttribute("title", "超期任务明细");
            }
            //将配好的要呈现的表数据、表头和页面名(在不同分支不同的title)传给前端转发到/stat/detail.jsp
            req.setAttribute("details", details);
            req.setAttribute("headers", headers);
            req.getRequestDispatcher("/stat/detail.jsp").forward(req, resp);
            return;
        }
        //个人驾驶舱
        if ("mydrive".equals(action)) {
            req.getRequestDispatcher("/stat/mydrive.jsp").forward(req, resp);
            return;
        }
        //团队驾驶舱
        if ("teamdrive".equals(action)) {
            req.getRequestDispatcher("/stat/teamdrive.jsp").forward(req, resp);
            return;
        }
        //统计报表快照下载
        if ("downloadSnapshot".equals(action)) {
            String id = Web.p(req, "id");//要下载的快照id
            Map<String, String> snap = StatDao.getSnapshot(id, uid);//检测用户id
            if (snap == null) {
                resp.sendRedirect(req.getContextPath() + "/stat");//快照路径
                return;
            }
            File file = new File(snap.get("file_path"));
            if (!file.exists()) {
                resp.sendError(404, "快照文件不存在");
                return;
            }
            String downloadName = snap.get("name") + ".xlsx";
            String encoded = URLEncoder.encode(downloadName, "UTF-8").replace("+", "%20");
            resp.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
            resp.setHeader("Content-Disposition", "attachment; filename*=UTF-8''" + encoded);
            try (InputStream in = new FileInputStream(file); OutputStream out = resp.getOutputStream()) {
                byte[] buf = new byte[8192];
                int len;
                while ((len = in.read(buf)) > 0) {
                    out.write(buf, 0, len);
                }
            }
            return;
        }
        //统计报表快照预览
        if ("previewSnapshot".equals(action)) {
            String id = Web.p(req, "id");
            Map<String, String> snap = StatDao.getSnapshot(id, uid);
            resp.setContentType("application/json;charset=UTF-8");
            if (snap == null || snap.get("snapshot_data") == null) {
                resp.getWriter().write("{\"headers\":[],\"rows\":[]}");
                return;
            }
            resp.getWriter().write(snap.get("snapshot_data"));//保存快照时用 toSnapshotJson(headers, rows) 生成的JSON字符串直接写回浏览器
            return;
        }
        //备忘录列表：id+标题+创建时间的JSON数组
        if ("listMemos".equals(action)) {
            resp.setContentType("application/json;charset=UTF-8");
            //"select id, title, create_time from pm_memo where del_flag=0 and user_id=" + Db.esc(uid) + " order by id desc")
            List<Map<String, String>> memos = StatDao.listMemos(uid);
            StringBuilder sb = new StringBuilder("[");
            for (int i = 0; i < memos.size(); i++) {
                Map<String, String> m = memos.get(i);
                if (i > 0) sb.append(",");
                sb.append("{\"id\":\"").append(m.get("id")).append("\",")
                        .append("\"title\":\"").append(jsonEscape(m.get("title"))).append("\",")
                        .append("\"create_time\":\"").append(m.get("create_time")).append("\"}");
            }
            sb.append("]");
            resp.getWriter().write(sb.toString());
            return;
        }
        //备忘录内容详情
        if ("getMemo".equals(action)) {
            String id = Web.p(req, "id");
            resp.setContentType("application/json;charset=UTF-8");
            //"select id, title, content, create_time from pm_memo where id=" + id + " and user_id=" + Db.esc(uid) + " and del_flag=0")
            Map<String, String> memo = StatDao.getMemo(id, uid);
            if (memo == null) {
                resp.getWriter().write("{\"ok\":false}");
                return;
            }
            resp.getWriter().write("{\"ok\":true,\"title\":\"" + jsonEscape(memo.get("title")) +
                    "\",\"content\":\"" + jsonEscape(memo.get("content")) +
                    "\",\"create_time\":\"" + memo.get("create_time") + "\"}");
            return;
        }
        //团队留言列表
        if ("listTeamMessages".equals(action)) {
            String projectId = Web.p(req, "projectId");
            resp.setContentType("application/json;charset=UTF-8");
            List<Map<String, String>> list = StatDao.listTeamMessages(projectId);
            StringBuilder sb = new StringBuilder("[");
            for (int i = 0; i < list.size(); i++) {
                Map<String, String> m = list.get(i);
                if (i > 0) sb.append(",");
                sb.append("{\"id\":\"").append(m.get("id")).append("\",")
                        .append("\"title\":\"").append(jsonEscape(m.get("title"))).append("\",")
                        .append("\"user_name\":\"").append(jsonEscape(m.get("user_name"))).append("\",")
                        .append("\"create_time\":\"").append(m.get("create_time")).append("\"}");
            }
            sb.append("]");
            resp.getWriter().write(sb.toString());
            return;
        }
        //团队留言内容详情
        if ("getTeamMessage".equals(action)) {
            String id = Web.p(req, "id");
            resp.setContentType("application/json;charset=UTF-8");
            Map<String, String> msg = StatDao.getTeamMessage(id);
            if (msg == null) {
                resp.getWriter().write("{\"ok\":false}");
                return;
            }
            resp.getWriter().write("{\"ok\":true,\"title\":\"" + jsonEscape(msg.get("title")) +
                    "\",\"content\":\"" + jsonEscape(msg.get("content")) +
                    "\",\"user_name\":\"" + jsonEscape(msg.get("user_name")) +
                    "\",\"create_time\":\"" + msg.get("create_time") + "\"}");
            return;
        }

        //自定义报表回显参数
        req.setAttribute("customType", type);//选择的维度(项目任务二选一)
        req.setAttribute("customStatus", status);//选择的状态
        if (!type.isEmpty()) {//如果对自定义报表进行过操作(上传了所需type)才查数据
            req.setAttribute("reportData", StatDao.customReport(type, status, uid, all));
        }
        //传给前端所有参与的总预算
        req.setAttribute("budget", sumBudgetStr(uid, all));
        req.getRequestDispatcher("/stat/index.jsp").forward(req, resp);
    }
    //项目状态翻译表
    private String transStatus(String s) {
        if ("PENDING".equals(s)) return "待启动";
        if ("RUNNING".equals(s)) return "进行中";
        if ("PAUSED".equals(s)) return "暂停";
        if ("DONE".equals(s)) return "已完成";
        if ("CANCELED".equals(s)) return "已取消";
        if ("ARCHIVED".equals(s)) return "已归档";
        if ("TODO".equals(s)) return "待开始";
        if ("DOING".equals(s)) return "进行中";
        return s;
    }
    private String sumBudgetStr(String uid, boolean all) {
        Map<String, String> b = ProjectDao.sumBudget(uid, all);
        if (b == null || b.get("total") == null) return "0";
        return b.get("total");
    }

    // ---------- 新增辅助方法：统计报表"全部数据"表头/数据，供导出与快照复用 ----------
    private List<String> buildAllHeaders() {
        List<String> headers = new ArrayList<String>();
        headers.add("指标名称");
        headers.add("数值");
        return headers;
    }
    private List<List<String>> buildAllRows(String uid, boolean all) {
        List<List<String>> rows = new ArrayList<List<String>>();
        long projectTotal = ProjectDao.countAll(uid, all);
        long taskTotal = StatDao.countMyTasks(uid);
        long taskDone = StatDao.countMyDoneTasks(uid);
//    public static Map<String, String> sumBudget(String uid, boolean all) {
//        return Db.queryOne("select ifnull(sum(p.budget),0) as total from pm_project p"
//                + " where p.del_flag=0" + scope(uid, all));
        //统计报表首页8个卡片里展现的数据
        List<String> r1 = new ArrayList<String>();//表格内容第一行
        r1.add("项目总数");//数据名
        r1.add(String.valueOf(projectTotal));//数据值
        rows.add(r1);//整行存起来准备输出
        List<String> r2 = new ArrayList<String>();
        r2.add("预算总额");
        r2.add(sumBudgetStr(uid, all));
        rows.add(r2);
        List<String> r3 = new ArrayList<String>();
        r3.add("任务总数");
        r3.add(String.valueOf(taskTotal));
        rows.add(r3);
        List<String> r4 = new ArrayList<String>();
        r4.add("已完成任务数");
        r4.add(String.valueOf(taskDone));
        rows.add(r4);
        List<String> r5 = new ArrayList<String>();
        r5.add("待审批申请数");
        r5.add(String.valueOf(ApprovalDao.countPending(uid, all)));
        rows.add(r5);
        List<String> r6 = new ArrayList<String>();
        r6.add("未缴罚款总额");
        r6.add(String.valueOf(FineDao.sumUnpaid(uid, all)));
        rows.add(r6);
        List<String> r7 = new ArrayList<String>();
        r7.add("延期任务数");
        r7.add(String.valueOf(StatDao.myDelayTasks(uid).size()));
        rows.add(r7);
        List<String> r8 = new ArrayList<String>();
        r8.add("超期项目数");
        r8.add(String.valueOf(StatDao.myOverdueProjects(uid, all).size()));
        rows.add(r8);
        List<String> r9 = new ArrayList<String>();
        r9.add("超期任务数");
        r9.add(String.valueOf(StatDao.myOverdueTasks(uid).size()));
        rows.add(r9);
        return rows;
    }
    // 把表头/行数据转成快照 JSON 字符串（用于预览）
    private String toSnapshotJson(List<String> headers, List<List<String>> rows) {
        StringBuilder sb = new StringBuilder("{\"headers\":[");
        for (int i = 0; i < headers.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append("\"").append(jsonEscape(headers.get(i))).append("\"");
        }
        sb.append("],\"rows\":[");
        for (int r = 0; r < rows.size(); r++) {
            if (r > 0) sb.append(",");
            sb.append("[");
            List<String> row = rows.get(r);
            for (int c = 0; c < row.size(); c++) {
                if (c > 0) sb.append(",");
                sb.append("\"").append(jsonEscape(row.get(c))).append("\"");
            }
            sb.append("]");
        }
        sb.append("]}");
        return sb.toString();
    }
    // JSON 字符串转义
    private String jsonEscape(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        req.setCharacterEncoding("UTF-8");
        String action = Web.p(req, "action");
        String uid = Web.uid(req);
        boolean all = Web.isAdmin(req);//有无完整权限(管理员标识)
        //更新成本
        if ("updateCost".equals(action)) {
            String projectId = Web.p(req, "projectId");
            String cost = Web.p(req, "cost");
            StatDao.addActualCost(projectId, cost);
            resp.getWriter().write("success");
            return;
        }

        // ========== 以下为新增：快照保存 / 删除 / 改名 ==========

        // 保存统计快照（复用"导出统计报表Excel"type=all 的数据，把 xlsx 保存到服务器）
        if ("saveSnapshot".equals(action)) {
            List<String> headers = buildAllHeaders();
            List<List<String>> rows = buildAllRows(uid, all);
            String timeLabel = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date());
            String defaultName = timeLabel + "统计快照";
            String timeStr = new SimpleDateFormat("yyyyMMdd_HHmmss").format(new Date());
            String uuidStr = UUID.randomUUID().toString().replace("-", "").substring(0, 8);
            String fileName = "snapshot_" + uid + "_" + timeStr + "_" + uuidStr + ".xlsx";
            //与项目文档一致，使用配置的上传目录下的 snapshots 子文件夹
            String dir = Conf.get("pm.upload.dir", "PM_UPLOAD_DIR", System.getProperty("java.io.tmpdir") + File.separator + "pm-upload");
            File folder = new File(dir, "snapshots");
            if (!folder.exists()) folder.mkdirs();
            File target = new File(folder, fileName);
            try {
                byte[] bytes = XlsxUtil.build("数据", headers, rows);
                try (FileOutputStream fos = new FileOutputStream(target)) {
                    fos.write(bytes);
                }
                String json = toSnapshotJson(headers, rows);
                StatDao.addSnapshot(defaultName, fileName, target.getAbsolutePath(), json, uid);
            } catch (Exception e) {
                e.printStackTrace();
            }
            resp.sendRedirect(req.getContextPath() + "/stat");
            return;
        }
        // 删除快照
        if ("deleteSnapshot".equals(action)) {
            String id = Web.p(req, "id");
            // 先删文件
            Map<String, String> snap = StatDao.getSnapshot(id, uid);
            if (snap != null) {
                File file = new File(snap.get("file_path"));
                if (file.exists()) {
                    file.delete();
                }
            }
            StatDao.deleteSnapshot(id, uid);
            resp.sendRedirect(req.getContextPath() + "/stat");
            return;
        }
        // 改名
        if ("renameSnapshot".equals(action)) {
            String id = Web.p(req, "id");
            String name = Web.p(req, "name");
            if (name == null || name.trim().isEmpty()) name = "未命名快照";
            StatDao.renameSnapshot(id, name.trim(), uid);
            resp.sendRedirect(req.getContextPath() + "/stat");
            return;
        }

        // ========== 以下为新增：备忘录 / 留言 的新增、删除（AJAX 返回 JSON） ==========

        // 新增备忘录
        if ("addMemo".equals(action)) {
            String title = Web.p(req, "title");
            String content = Web.p(req, "content");
            resp.setContentType("application/json;charset=UTF-8");
            if (title == null || title.trim().isEmpty()) {
                resp.getWriter().write("{\"ok\":false,\"msg\":\"标题不能为空\"}");
                return;
            }
            StatDao.addMemo(uid, title.trim(), content == null ? "" : content);
            resp.getWriter().write("{\"ok\":true}");
            return;
        }
        // 删除备忘录（不校验上传者）
        if ("deleteMemo".equals(action)) {
            String id = Web.p(req, "id");
            resp.setContentType("application/json;charset=UTF-8");
            StatDao.deleteMemo(id);
            resp.getWriter().write("{\"ok\":true}");
            return;
        }
        // 新增团队留言
        if ("addTeamMessage".equals(action)) {
            String projectId = Web.p(req, "projectId");
            String title = Web.p(req, "title");
            String content = Web.p(req, "content");
            resp.setContentType("application/json;charset=UTF-8");
            if (title == null || title.trim().isEmpty()) {
                resp.getWriter().write("{\"ok\":false,\"msg\":\"标题不能为空\"}");
                return;
            }
            StatDao.addTeamMessage(projectId, uid, title.trim(), content == null ? "" : content);
            resp.getWriter().write("{\"ok\":true}");
            return;
        }
        // 删除团队留言（不校验上传者）
        if ("deleteTeamMessage".equals(action)) {
            String id = Web.p(req, "id");
            resp.setContentType("application/json;charset=UTF-8");
            StatDao.deleteTeamMessage(id);
            resp.getWriter().write("{\"ok\":true}");
            return;
        }

        resp.sendRedirect(req.getContextPath() + "/stat");
    }
}