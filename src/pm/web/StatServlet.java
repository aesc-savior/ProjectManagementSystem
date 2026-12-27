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
import jakarta.servlet.annotation.MultipartConfig;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.Part;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.PrintWriter;
import java.net.URLEncoder;
import java.nio.charset.Charset;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

@MultipartConfig(fileSizeThreshold = 1024 * 1024, maxFileSize = 20L * 1024 * 1024, maxRequestSize = 30L * 1024 * 1024)
public class StatServlet extends HttpServlet {
    private static final String[] CFG_KEYS = {"projectTotal", "doneRate", "unpaidFine", "delayTask", "overdueProject", "overdueTask"};
    private static final String[] CFG_DEFAULT_ALIAS = {"项目总数", "任务完成率", "未缴罚款", "延时任务数", "超期项目数", "超期任务数"};
    private static final String[] CFG_DEFAULT_DESC = {"预算合计", "个任务", "元", "延期任务未完成", "已过截止日期", "已过截止日期"};

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        req.setCharacterEncoding("UTF-8");
        String action = Web.p(req, "action");
        String uid = Web.uid(req);
        boolean all = Web.isAdmin(req);//有无完整权限(管理员标识)
        String type = Web.p(req, "type");
        String status = Web.p(req, "status");
        String dateFrom = Web.p(req, "dateFrom");
        String dateTo = Web.p(req, "dateTo");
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
        //导出本人现有配置
        if ("exportConfig".equals(action)) {
            Map<String, String> cfg = StatDao.getReportConfig(uid);
            List<String> headers = new ArrayList<String>();
            headers.add("用户ID");
            for (int i = 0; i < CFG_KEYS.length; i++) {
                headers.add(CFG_KEYS[i] + "_show");
                headers.add(CFG_KEYS[i] + "_alias");
                headers.add(CFG_KEYS[i] + "_desc");
            }
            List<List<String>> rows = new ArrayList<List<String>>();
            List<String> one = new ArrayList<String>();
            one.add(uid);
            for (int i = 0; i < CFG_KEYS.length; i++) {
                String k = CFG_KEYS[i];
                String sv = "1";
                if (cfg != null && cfg.get(k + "_show") != null && "0".equals(cfg.get(k + "_show"))) sv = "0";
                one.add(sv);
                String av = "";
                if (cfg != null && cfg.get(k + "_alias") != null) av = cfg.get(k + "_alias");
                one.add(av);
                String dv = "";
                if (cfg != null && cfg.get(k + "_desc") != null) dv = cfg.get(k + "_desc");
                one.add(dv);
            }
            rows.add(one);
            String timeStr = new SimpleDateFormat("yyyyMMdd_HHmm").format(new Date());
            XlsxUtil.download(resp, "统计报表配置_" + timeStr + ".xlsx", "配置", headers, rows);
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
                List<Map<String, String>> data = StatDao.customReport(customType, status, uid, all, dateFrom, dateTo);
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
        long t0 = System.currentTimeMillis();
        Map<String, String> reportCfg = StatDao.getReportConfig(uid);
        //自定义报表回显参数
        req.setAttribute("customType", type);//选择的维度(项目任务二选一)
        req.setAttribute("customStatus", status);//选择的状态
        if (!type.isEmpty()) {//如果对自定义报表进行过操作(上传了所需type)才查数据
            req.setAttribute("reportData", StatDao.customReport(type, status, uid, all, dateFrom, dateTo));
        }
        //传给前端所有参与的总预算
        req.setAttribute("budget", sumBudgetStr(uid, all));
        //记录本次访问耗时并更新查看次数/平均响应时间
        int costMs = (int) (System.currentTimeMillis() - t0);
        StatDao.updateReportView(uid, costMs);
        reportCfg = StatDao.getReportConfig(uid);
        req.setAttribute("reportCfg", reportCfg);
        req.setAttribute("lastCostMs", String.valueOf(costMs));
        if (all) {
            req.setAttribute("adminStat", StatDao.reportAdminStat());
        }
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
    //读配置规定卡片是否显示
    private boolean cfgShow(Map<String, String> cfg, String key) {
        if (cfg == null) return true;
        String v = cfg.get(key + "_show");
        if (v == null || v.trim().isEmpty()) return true;
        return "1".equals(v.trim());
    }
    private String cfgAlias(Map<String, String> cfg, String key, String def) {
        if (cfg == null) return def;
        String v = cfg.get(key + "_alias");
        if (v == null || v.trim().isEmpty()) return def;
        return v.trim();
    }
    private String cfgDesc(Map<String, String> cfg, String key, String def) {
        if (cfg == null) return def;
        String v = cfg.get(key + "_desc");
        if (v == null || v.trim().isEmpty()) return def;
        return v.trim();
    }
    private List<String> buildAllHeaders() {
        List<String> headers = new ArrayList<String>();
        headers.add("指标名称");
        headers.add("数值");
        headers.add("口径说明");
        return headers;
    }
    private List<List<String>> buildAllRows(String uid, boolean all) {
        List<List<String>> rows = new ArrayList<List<String>>();
        Map<String, String> cfg = StatDao.getReportConfig(uid);
        long projectTotal = ProjectDao.countAll(uid, all);
        long taskTotal = StatDao.countMyTasks(uid);
        long taskDone = StatDao.countMyDoneTasks(uid);
        int doneRate = 0;
        if (taskTotal > 0) { doneRate = (int) Math.round(taskDone * 100.0 / taskTotal); }
        //项目总数
        if (cfgShow(cfg, "projectTotal")) {
            List<String> r = new ArrayList<String>();
            r.add(cfgAlias(cfg, "projectTotal", "项目总数"));
            r.add(String.valueOf(projectTotal));
            String d = cfgDesc(cfg, "projectTotal", "预算合计");
            if ("预算合计".equals(d)) d = "预算合计 " + sumBudgetStr(uid, all) + " 元";
            r.add(d);
            rows.add(r);
        }
        //任务完成率
        if (cfgShow(cfg, "doneRate")) {
            List<String> r = new ArrayList<String>();
            r.add(cfgAlias(cfg, "doneRate", "任务完成率"));
            r.add(doneRate + "%");
            String d = cfgDesc(cfg, "doneRate", "个任务");
            if ("个任务".equals(d)) d = taskDone + " / " + taskTotal + " 个任务";
            r.add(d);
            rows.add(r);
        }
        //待我审批
        {
            List<String> r = new ArrayList<String>();
            r.add("待我审批");
            r.add(String.valueOf(ApprovalDao.countPending(uid, all)));
            r.add("去处理");
            rows.add(r);
        }
        //未缴罚款
        if (cfgShow(cfg, "unpaidFine")) {
            List<String> r = new ArrayList<String>();
            r.add(cfgAlias(cfg, "unpaidFine", "未缴罚款"));
            r.add(String.valueOf(FineDao.sumUnpaid(uid, all)));
            r.add(cfgDesc(cfg, "unpaidFine", "元"));
            rows.add(r);
        }
        //延时任务数
        if (cfgShow(cfg, "delayTask")) {
            List<String> r = new ArrayList<String>();
            r.add(cfgAlias(cfg, "delayTask", "延时任务数"));
            r.add(String.valueOf(StatDao.myDelayTasks(uid).size()));
            r.add(cfgDesc(cfg, "delayTask", "延期任务未完成"));
            rows.add(r);
        }
        //超期项目数
        if (cfgShow(cfg, "overdueProject")) {
            List<String> r = new ArrayList<String>();
            r.add(cfgAlias(cfg, "overdueProject", "超期项目数"));
            r.add(String.valueOf(StatDao.myOverdueProjects(uid, all).size()));
            r.add(cfgDesc(cfg, "overdueProject", "已过截止日期"));
            rows.add(r);
        }
        //超期任务数
        if (cfgShow(cfg, "overdueTask")) {
            List<String> r = new ArrayList<String>();
            r.add(cfgAlias(cfg, "overdueTask", "超期任务数"));
            r.add(String.valueOf(StatDao.myOverdueTasks(uid).size()));
            r.add(cfgDesc(cfg, "overdueTask", "已过截止日期"));
            rows.add(r);
        }
        return rows;
    }
    //把表头/行数据转成快照 JSON 字符串（用于预览）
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
    //JSON字符串转义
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
        //保存统计快照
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
        //删除快照
        if ("deleteSnapshot".equals(action)) {
            String id = Web.p(req, "id");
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
        //快照改名
        if ("renameSnapshot".equals(action)) {
            String id = Web.p(req, "id");
            String name = Web.p(req, "name");
            if (name == null || name.trim().isEmpty()) name = "未命名快照";
            StatDao.renameSnapshot(id, name.trim(), uid);
            resp.sendRedirect(req.getContextPath() + "/stat");
            return;
        }
        //新增备忘录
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
        //删除备忘录
        if ("deleteMemo".equals(action)) {
            String id = Web.p(req, "id");
            resp.setContentType("application/json;charset=UTF-8");
            StatDao.deleteMemo(id);
            resp.getWriter().write("{\"ok\":true}");
            return;
        }
        //新增团队留言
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
        //删除团队留言
        if ("deleteTeamMessage".equals(action)) {
            String id = Web.p(req, "id");
            resp.setContentType("application/json;charset=UTF-8");
            StatDao.deleteTeamMessage(id);
            resp.getWriter().write("{\"ok\":true}");
            return;
        }
        //单个卡片隐藏
        if ("hideCard".equals(action)) {
            String cardKey = Web.p(req, "cardKey");
            StatDao.setCardShow(uid, cardKey, "0");
            resp.sendRedirect(req.getContextPath() + "/stat");
            return;
        }
        //单个卡片显示
        if ("showCard".equals(action)) {
            String cardKey = Web.p(req, "cardKey");
            StatDao.setCardShow(uid, cardKey, "1");
            resp.sendRedirect(req.getContextPath() + "/stat");
            return;
        }
        //单个卡片别名/口径修改
        if ("updateCardText".equals(action)) {
            String cardKey = Web.p(req, "cardKey");
            String alias = Web.p(req, "alias");
            String desc = Web.p(req, "desc");
            StatDao.updateCardText(uid, cardKey, alias, desc);
            resp.sendRedirect(req.getContextPath() + "/stat");
            return;
        }
        //保存当前用户的卡片配置
        if ("saveReportConfig".equals(action)) {
            String[] shows = new String[CFG_KEYS.length];
            String[] aliases = new String[CFG_KEYS.length];
            String[] descs = new String[CFG_KEYS.length];
            for (int i = 0; i < CFG_KEYS.length; i++) {
                shows[i] = Web.p(req, CFG_KEYS[i] + "_show");
                aliases[i] = Web.p(req, CFG_KEYS[i] + "_alias");
                descs[i] = Web.p(req, CFG_KEYS[i] + "_desc");
            }
            StatDao.saveReportConfig(uid, shows, aliases, descs, uid);
            resp.sendRedirect(req.getContextPath() + "/stat");
            return;
        }
        //导入统计报表配置
        if ("importReportConfig".equals(action)) {
            List<Map<String, String>> results = new ArrayList<Map<String, String>>();
            int total = 0, okCount = 0, failCount = 0;
            try {
                Part part = req.getPart("file");
                String submitted = part == null ? null : part.getSubmittedFileName();
                if (submitted == null || submitted.trim().isEmpty() || part.getSize() == 0) {
                    resp.sendRedirect(req.getContextPath() + "/stat?msg=" + URLEncoder.encode("请选择要导入的 Excel 文件", "UTF-8"));
                    return;
                }
                if (!submitted.toLowerCase().endsWith(".xlsx")) {
                    resp.sendRedirect(req.getContextPath() + "/stat?msg=" + URLEncoder.encode("只支持 .xlsx 文件", "UTF-8"));
                    return;
                }
                byte[] fileBytes;
                try (InputStream in = part.getInputStream(); ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
                    byte[] buf = new byte[8192]; int len;
                    while ((len = in.read(buf)) != -1) bos.write(buf, 0, len);
                    fileBytes = bos.toByteArray();
                }
                List<List<String>> rows = readXlsxRows(fileBytes);
                if (rows.isEmpty()) {
                    resp.sendRedirect(req.getContextPath() + "/stat?msg=" + URLEncoder.encode("Excel 为空", "UTF-8"));
                    return;
                }
                List<String> header = rows.get(0);
                List<String> expect = new ArrayList<String>();
                expect.add("用户ID");
                for (int i = 0; i < CFG_KEYS.length; i++) {
                    expect.add(CFG_KEYS[i] + "_show");
                    expect.add(CFG_KEYS[i] + "_alias");
                    expect.add(CFG_KEYS[i] + "_desc");
                }
                boolean headerOk = header.size() == expect.size();
                for (int i = 0; headerOk && i < expect.size(); i++) {
                    String h = header.get(i);
                    if (h == null) h = "";
                    h = h.trim();
                    if (!expect.get(i).equals(h)) headerOk = false;
                }
                if (!headerOk) {
                    resp.sendRedirect(req.getContextPath() + "/stat?msg=" + URLEncoder.encode("Excel 表头不符合模板（需固定19列）", "UTF-8"));
                    return;
                }
                for (int i = 1; i < rows.size(); i++) {
                    List<String> row = rows.get(i);
                    boolean blank = true;
                    for (int vi = 0; vi < row.size(); vi++) {
                        String v = row.get(vi);
                        if (v != null && !v.trim().isEmpty()) {
                            blank = false;
                            break;
                        }
                    }
                    if (blank) continue;
                    total++;
                    Map<String, String> r = new HashMap<String, String>();
                    r.put("rowNo", String.valueOf(i + 1));
                    String rUserId = col(row, 0);
                    if (!Db.isId(rUserId)) {
                        r.put("status", "失败"); r.put("reason", "用户ID为空或非法"); results.add(r); failCount++; continue;
                    }
                    Map<String, String> userRow = Db.queryOne("select id, user_name from pm_user where id=" + rUserId);
                    if (userRow == null) {
                        r.put("status", "失败"); r.put("reason", "用户不存在：" + rUserId); results.add(r); failCount++; continue;
                    }
                    if (!all && !rUserId.equals(uid)) {
                        r.put("status", "失败"); r.put("reason", "无权导入其他用户配置"); results.add(r); failCount++; continue;
                    }
                    String[] shows = new String[CFG_KEYS.length];
                    String[] aliases = new String[CFG_KEYS.length];
                    String[] descs = new String[CFG_KEYS.length];
                    boolean okRow = true;
                    String errReason = "";
                    int c = 1;
                    for (int k = 0; k < CFG_KEYS.length; k++) {
                        String sv = col(row, c++);
                        if (sv.isEmpty()) sv = "1";
                        if (!"0".equals(sv) && !"1".equals(sv)) {
                            okRow = false; errReason = CFG_KEYS[k] + "_show 必须为 0 或 1"; break;
                        }
                        shows[k] = sv;
                        aliases[k] = col(row, c++);
                        descs[k] = col(row, c++);
                    }
                    if (!okRow) {
                        r.put("status", "失败"); r.put("reason", errReason); results.add(r); failCount++; continue;
                    }
                    Map<String, String> exist = Db.queryOne("select user_id from pm_report_config where user_id=" + rUserId);
                    if (exist == null) {
                        Db.update("insert into pm_report_config(user_id,"
                                + " projectTotal_show, projectTotal_alias, projectTotal_desc,"
                                + " doneRate_show, doneRate_alias, doneRate_desc,"
                                + " unpaidFine_show, unpaidFine_alias, unpaidFine_desc,"
                                + " delayTask_show, delayTask_alias, delayTask_desc,"
                                + " overdueProject_show, overdueProject_alias, overdueProject_desc,"
                                + " overdueTask_show, overdueTask_alias, overdueTask_desc,"
                                + " view_count, avg_cost_ms, update_time, update_user) values("
                                + rUserId + ","
                                + shows[0] + ",'" + Db.esc(aliases[0]) + "','" + Db.esc(descs[0]) + "',"
                                + shows[1] + ",'" + Db.esc(aliases[1]) + "','" + Db.esc(descs[1]) + "',"
                                + shows[2] + ",'" + Db.esc(aliases[2]) + "','" + Db.esc(descs[2]) + "',"
                                + shows[3] + ",'" + Db.esc(aliases[3]) + "','" + Db.esc(descs[3]) + "',"
                                + shows[4] + ",'" + Db.esc(aliases[4]) + "','" + Db.esc(descs[4]) + "',"
                                + shows[5] + ",'" + Db.esc(aliases[5]) + "','" + Db.esc(descs[5]) + "',"
                                + " 0,0,'" + Db.now() + "'," + uid + ")");
                    } else {
                        StatDao.saveReportConfig(rUserId, shows, aliases, descs, uid);
                    }
                    r.put("status", "成功");
                    r.put("reason", "");
                    results.add(r);
                    okCount++;
                }
            } catch (Exception e) {
                resp.sendRedirect(req.getContextPath() + "/stat?msg=" + URLEncoder.encode("导入失败：" + e.getMessage(), "UTF-8"));
                return;
            }
            req.setAttribute("importResults", results);
            req.setAttribute("importTotal", total);
            req.setAttribute("importOk", okCount);
            req.setAttribute("importFail", failCount);
            req.getRequestDispatcher("/stat/reportConfigImportResult.jsp").forward(req, resp);
            return;
        }
        resp.sendRedirect(req.getContextPath() + "/stat");
    }
    private String col(List<String> row, int idx) {
        if (row == null || idx >= row.size() || row.get(idx) == null) return "";
        return row.get(idx).trim();
    }
    private List<List<String>> readXlsxRows(byte[] bytes) throws Exception {
        List<List<String>> allRows = new ArrayList<List<String>>();
        byte[] ssBytes = readZipEntryBytes(bytes, "xl/sharedStrings.xml");
        List<String> sharedStrings = new ArrayList<String>();
        if (ssBytes != null) {
            Document ssDoc = parseXmlBytes(ssBytes);
            NodeList sis = ssDoc.getElementsByTagNameNS("*", "si");
            for (int i = 0; i < sis.getLength(); i++) {
                Element si = (Element) sis.item(i);
                NodeList ts = si.getElementsByTagNameNS("*", "t");
                StringBuilder sb = new StringBuilder();
                for (int j = 0; j < ts.getLength(); j++) sb.append(ts.item(j).getTextContent());
                sharedStrings.add(sb.toString());
            }
        }
        byte[] wbBytes = readZipEntryBytes(bytes, "xl/workbook.xml");
        if (wbBytes == null) return allRows;
        Document wbDoc = parseXmlBytes(wbBytes);
        NodeList sheetNodes = wbDoc.getElementsByTagNameNS("*", "sheet");
        if (sheetNodes.getLength() == 0) return allRows;
        String sheetPath = "xl/worksheets/sheet1.xml";
        Map<String, String> relMap = new HashMap<String, String>();
        byte[] relBytes = readZipEntryBytes(bytes, "xl/_rels/workbook.xml.rels");
        if (relBytes != null) {
            Document relDoc = parseXmlBytes(relBytes);
            NodeList rels = relDoc.getElementsByTagNameNS("*", "Relationship");
            for (int i = 0; i < rels.getLength(); i++) {
                Element rel = (Element) rels.item(i);
                String id = rel.getAttribute("Id");
                String target = rel.getAttribute("Target");
                if (id != null && target != null) {
                    String t = target;
                    if (t.startsWith("/")) t = t.substring(1);
                    if (!t.startsWith("xl/")) t = "xl/" + t;
                    relMap.put(id, t);
                }
            }
        }
        Element sheet = (Element) sheetNodes.item(0);
        String rid = null;
        for (int a = 0; a < sheet.getAttributes().getLength(); a++) {
            Node attr = sheet.getAttributes().item(a);
            String an = attr.getNodeName();
            if (an != null && (an.equals("r:id") || an.endsWith(":id"))) { rid = attr.getNodeValue(); break; }
        }
        if (rid != null && relMap.containsKey(rid)) sheetPath = relMap.get(rid);
        byte[] sheetBytes = readZipEntryBytes(bytes, sheetPath);
        if (sheetBytes == null) return allRows;
        Document shDoc = parseXmlBytes(sheetBytes);
        NodeList rowNodes = shDoc.getElementsByTagNameNS("*", "row");
        for (int r = 0; r < rowNodes.getLength(); r++) {
            Element rowEl = (Element) rowNodes.item(r);
            List<String> cellsList = new ArrayList<String>();
            NodeList cells = rowEl.getChildNodes();
            int colIndex = 0;
            for (int c = 0; c < cells.getLength(); c++) {
                Node cn = cells.item(c);
                if (cn.getNodeType() != Node.ELEMENT_NODE) continue;
                Element cell = (Element) cn;
                String ln = cell.getLocalName();
                if (ln == null) ln = cell.getNodeName();
                if (!(ln.equals("c") || ln.endsWith(":c"))) continue;
                String ref = cell.getAttribute("r");
                int targetCol = colIndex;
                if (ref != null && ref.length() > 0) {
                    int ci = 0;
                    for (int k = 0; k < ref.length(); k++) {
                        char ch = ref.charAt(k);
                        if (ch >= 'A' && ch <= 'Z') ci = ci * 26 + (ch - 'A' + 1);
                        else if (ch >= 'a' && ch <= 'z') ci = ci * 26 + (ch - 'a' + 1);
                        else break;
                    }
                    targetCol = ci - 1;
                }
                while (colIndex < targetCol) { cellsList.add(""); colIndex++; }
                String t = cell.getAttribute("t");
                String value = "";
                if ("inlineStr".equals(t)) {
                    Element is = firstChildElement(cell, "is");
                    if (is != null) {
                        NodeList ts = is.getElementsByTagNameNS("*", "t");
                        StringBuilder sb = new StringBuilder();
                        for (int j = 0; j < ts.getLength(); j++) sb.append(ts.item(j).getTextContent());
                        value = sb.toString();
                    }
                } else if ("s".equals(t)) {
                    Element v = firstChildElement(cell, "v");
                    if (v != null) {
                        try {
                            int idx = Integer.parseInt(v.getTextContent().trim());
                            if (idx >= 0 && idx < sharedStrings.size()) value = sharedStrings.get(idx);
                        } catch (Exception ignore) {}
                    }
                } else {
                    Element v = firstChildElement(cell, "v");
                    if (v != null) value = v.getTextContent();
                    else {
                        Element is = firstChildElement(cell, "is");
                        if (is != null) value = is.getTextContent();
                    }
                }
                cellsList.add(value);
                colIndex++;
            }
            allRows.add(cellsList);
        }
        return allRows;
    }
    private byte[] readZipEntryBytes(byte[] zipBytes, String entryName) throws IOException {
        ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(zipBytes), Charset.forName("UTF-8"));
        try {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                if (entryName.equals(entry.getName())) {
                    ByteArrayOutputStream bos = new ByteArrayOutputStream();
                    byte[] buf = new byte[8192];
                    int len;
                    while ((len = zis.read(buf)) != -1) bos.write(buf, 0, len);
                    return bos.toByteArray();
                }
                zis.closeEntry();
            }
        } finally {
            zis.close();
        }
        return null;
    }
    private Document parseXmlBytes(byte[] bytes) throws Exception {
        DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
        dbf.setNamespaceAware(true);
        DocumentBuilder db = dbf.newDocumentBuilder();
        return db.parse(new ByteArrayInputStream(bytes));
    }
    private Element firstChildElement(Element parent, String localName) {
        if (parent == null) return null;
        NodeList children = parent.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            Node n = children.item(i);
            if (n.getNodeType() == Node.ELEMENT_NODE) {
                Element e = (Element) n;
                String ln = e.getLocalName();
                if (ln == null) ln = e.getNodeName();
                if (ln.endsWith(":" + localName) || ln.equals(localName)) return e;
            }
        }
        return null;
    }
}