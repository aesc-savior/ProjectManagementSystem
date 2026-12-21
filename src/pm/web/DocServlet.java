package pm.web;

import pm.dao.Db;
import pm.dao.DocDao;
import pm.dao.LogDao;
import pm.dao.ProjectDao;
import pm.util.Conf;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.MultipartConfig;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.Part;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.PrintWriter;
import java.net.URLEncoder;
import java.nio.charset.Charset;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

//上传的文档最大200MB
@MultipartConfig(fileSizeThreshold = 1024 * 1024, maxFileSize = 200L * 1024 * 1024, maxRequestSize = 210L * 1024 * 1024)
public class DocServlet extends HttpServlet {

    private static final String[] ALLOWED = {"pdf", "doc", "docx", "xls", "xlsx", "csv", "ppt", "pptx",
            "jpg", "jpeg", "png", "gif", "zip", "rar", "txt", "md"};

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException { //无法处理的错误
        req.setCharacterEncoding("UTF-8");
        String action = Web.p(req, "action");
//调用Web.java
// public static String p(HttpServletRequest req, String name) {
//        String v = req.getParameter(name);
//        return v == null ? "" : v.trim();
//    }
        if ("download".equals(action)) { download(req, resp); return; }
        if ("downloadZip".equals(action)) { downloadZip(req, resp); return; }
        if ("preview".equals(action)) { preview(req, resp); return; }
        if ("export".equals(action)) { exportExcel(req, resp); return; }
        //编辑框
        if ("permissionNames".equals(action)) {
            String id = Web.p(req, "id");
            resp.setContentType("application/json;charset=UTF-8");
            List<Map<String, String>> list = DocDao.permissionUsers(id);
            StringBuilder sb = new StringBuilder("[");
            for (int i = 0; i < list.size(); i++) {
                Map<String, String> m = list.get(i);
                if (i > 0) sb.append(",");
                sb.append("{\"id\":\"").append(m.get("id")).append("\",\"name\":\"")
                        .append(jsonEsc(m.get("name"))).append("\"}");
            }
            sb.append("]");
            resp.getWriter().write(sb.toString());
            return;
        }
        //编辑框
        if ("projectMembers".equals(action)) {
            String projectId = Web.p(req, "projectId");
            String excludeUid = Web.p(req, "excludeUid");
            resp.setContentType("application/json;charset=UTF-8");
            List<Map<String, String>> list = DocDao.listProjectMembers(projectId, excludeUid);
            StringBuilder sb = new StringBuilder("[");
            for (int i = 0; i < list.size(); i++) {
                Map<String, String> m = list.get(i);
                if (i > 0) sb.append(",");
                sb.append("{\"id\":\"").append(m.get("id")).append("\",\"name\":\"")
                        .append(jsonEsc(m.get("user_name"))).append("\"}");
            }
            sb.append("]");
            resp.getWriter().write(sb.toString());
            return;
        }
        //打印移交清单
        if ("handover".equals(action)) {
            String projectId = Web.p(req, "projectId");
            String taskId = Web.p(req, "taskId");
            String status = Web.p(req, "status");
            String keyword = Web.p(req, "keyword");
            String ext = Web.p(req, "ext");
            String dateFrom = Web.p(req, "dateFrom");
            String dateTo = Web.p(req, "dateTo");
            String hash = Web.p(req, "hash");
            boolean removeDup = isRemoveDup(req);
            List<Map<String, String>> rows = DocDao.handoverList(projectId, taskId, status, keyword, ext, dateFrom, dateTo, hash, removeDup, Web.uid(req), Web.isAdmin(req));
            String projectName = "";
            if (Db.isId(projectId)) {
                Map<String, String> p = ProjectDao.get(projectId);
                if (p != null) projectName = p.get("name");
            }
            String taskTitle = "";
            if (Db.isId(taskId)) {
                Map<String, String> t = Db.queryOne("select title from pm_task where id=" + taskId);
                if (t != null) taskTitle = t.get("title");
            }
            req.setAttribute("rows", rows);
            req.setAttribute("projectName", projectName);
            req.setAttribute("taskTitle", taskTitle);
            req.getRequestDispatcher("/doc/handover.jsp").forward(req, resp);
            return;
        }

        //详情页展示当前筛选结果下所有文档的文档详情
        if ("detailList".equals(action)) {
            String projectId = Web.p(req, "projectId");
            String taskId = Web.p(req, "taskId");
            String status = Web.p(req, "status");
            String keyword = Web.p(req, "keyword");
            String orderBy = Web.p(req, "orderBy");
            String ext = Web.p(req, "ext");
            String uploaderScope = Web.p(req, "uploaderScope");
            String dateFrom = Web.p(req, "dateFrom");
            String dateTo = Web.p(req, "dateTo");
            String hash = Web.p(req, "hash");
            boolean removeDup = isRemoveDup(req);
            List<Map<String, String>> rows = DocDao.detailList(projectId, taskId, status, keyword, orderBy, ext, uploaderScope, dateFrom, dateTo, hash, removeDup, Web.uid(req), Web.isAdmin(req));
            req.setAttribute("rows", rows);
            req.getRequestDispatcher("/doc/detailList.jsp").forward(req, resp);
            return;
        }

        //查看历史版本
        if ("history".equals(action)) {
            String id = Web.p(req, "id");
            Map<String, String> d = DocDao.get(id);//先判断被查看历史版本的文档是否存在，有没有权限
            if (d == null) {
                redirect(req, resp, "/doc?action=list", "文档不存在");
                return;
            }
            if (!canAccess(d, req)) {
                redirect(req, resp, "/doc?action=list", "权限不足");
                return;
            }

            //去数据库查出同项目、同任务、同文件名的所有版本
            List<Map<String, String>> allHistory = DocDao.listHistory(d.get("project_id"), d.get("task_id"), d.get("name"));

            //循环遍历每个版本进行权限检查
            List<Map<String, String>> allowedHistory = new ArrayList<Map<String, String>>();
            for (Map<String, String> version : allHistory) {
                if (canAccess(version, req)) {
                    allowedHistory.add(version);//如果有权限看，放入这里
                }
            }

            req.setAttribute("rows", allowedHistory);
            req.setAttribute("docName", d.get("name"));
            req.getRequestDispatcher("/doc/history.jsp").forward(req, resp);
            return;
        }

        String projectId = Web.p(req, "projectId");
        String taskId = Web.p(req, "taskId");
        String status = Web.p(req, "status");
        String keyword = Web.p(req, "keyword");
        String orderBy = Web.p(req, "orderBy");
        String isRecycle = Web.p(req, "isRecycle");
        if (isRecycle == null) isRecycle = "0";
        String ext = Web.p(req, "ext");
        String uploaderScope = Web.p(req, "uploaderScope");
        String dateFrom = Web.p(req, "dateFrom");
        String dateTo = Web.p(req, "dateTo");
        String hash = Web.p(req, "hash");
        boolean removeDup = isRemoveDup(req);
        //回收站清理超过30天的文档
        if ("1".equals(isRecycle)) {
            List<Map<String, String>> expired = DocDao.purgeExpired();
            for (int i = 0; i < expired.size(); i++) {
                Map<String, String> e = expired.get(i);
                LogDao.write(Web.uid(req), Web.uname(req), "DELETE", "doc:" + e.get("id"), "超30天自动彻底删除：" + e.get("name"), Web.ip(req));
            }
        }

        String uploadProjectId = Web.p(req, "uploadProjectId");
        String uploadTaskId = Web.p(req, "uploadTaskId");

        // 分页
        int page = Web.i(req, "page", 1);
        if (page < 1) page = 1;
        int pageSize = 200;
        long totalCount = DocDao.countDocs(projectId, taskId, status, keyword, isRecycle, ext, uploaderScope, dateFrom, dateTo, hash, removeDup, Web.uid(req), Web.isAdmin(req));
        int totalPages = (int) ((totalCount + pageSize - 1) / pageSize);
        if (totalPages < 1) totalPages = 1;
        if (page > totalPages) page = totalPages;
        List<Map<String, String>> rows = DocDao.list(projectId, taskId, status, keyword, orderBy, isRecycle, ext, uploaderScope, dateFrom, dateTo, hash, removeDup, Web.uid(req), Web.isAdmin(req), page, pageSize);
        //用条件筛选出文档
        req.setAttribute("rows", rows);
        req.setAttribute("page", page);
        req.setAttribute("totalPages", totalPages);
        req.setAttribute("totalCount", totalCount);
        //根据具体用户筛选其参加的项目方便上传下拉框
        req.setAttribute("projects", ProjectDao.forSelect(Web.uid(req), Web.isAdmin(req)));
        //统计当前筛选条件下类型分布+存储占用+文件数+重复率+最多次重复Top3的哈希
        if (!"1".equals(isRecycle)) {
            List<Map<String, String>> statRows = DocDao.detailList(projectId, taskId, status, keyword, orderBy, ext, uploaderScope, dateFrom, dateTo, hash, removeDup, Web.uid(req), Web.isAdmin(req));
            Map<String, long[]> extMap = new HashMap<String, long[]>();
            long statTotalCnt = 0;
            long statTotalSize = 0;
            for (int i = 0; i < statRows.size(); i++) {
                Map<String, String> r = statRows.get(i);
                String e = r.get("ext");
                if (e == null || e.trim().isEmpty()) e = "未知";
                long sz = 0;
                try { sz = Long.parseLong(r.get("size")); } catch (Exception ex) {}
                long[] arr = extMap.get(e);
                if (arr == null) {
                    arr = new long[]{0, 0};
                    extMap.put(e, arr);
                }
                arr[0]++;
                arr[1] += sz;
                statTotalCnt++;
                statTotalSize += sz;
            }
            List<Map<String, String>> extStats = new ArrayList<Map<String, String>>();
            for (Map.Entry<String, long[]> en : extMap.entrySet()) {
                Map<String, String> m = new HashMap<String, String>();
                m.put("ext", en.getKey());
                m.put("cnt", String.valueOf(en.getValue()[0]));
                m.put("total_size", String.valueOf(en.getValue()[1]));
                extStats.add(m);
            }
            java.util.Collections.sort(extStats, new java.util.Comparator<Map<String, String>>() {
                public int compare(Map<String, String> a, Map<String, String> b) {
                    long ca = 0, cb = 0;
                    try { ca = Long.parseLong(a.get("cnt")); } catch (Exception e) {}
                    try { cb = Long.parseLong(b.get("cnt")); } catch (Exception e) {}
                    if (ca > cb) return -1;
                    if (ca < cb) return 1;
                    return 0;
                }
            });
            req.setAttribute("extStats", extStats);
            req.setAttribute("statTotalCnt", statTotalCnt);
            req.setAttribute("statTotalSize", statTotalSize);

            // 哈希重复统计
            int hashFileCount = 0;
            Set<String> distinctHash = new HashSet<String>();
            Map<String, Integer> hashCnt = new HashMap<String, Integer>();
            for (int i = 0; i < statRows.size(); i++) {
                String h = statRows.get(i).get("file_hash");
                if (h != null && !h.trim().isEmpty()) {
                    hashFileCount++;
                    distinctHash.add(h);
                    Integer c = hashCnt.get(h);
                    if (c == null) c = 0;
                    hashCnt.put(h, c + 1);
                }
            }
            int dupFiles = hashFileCount - distinctHash.size();
            if (dupFiles < 0) dupFiles = 0;
            int dupRate = 0;
            if (statTotalCnt > 0) dupRate = (int) Math.round(dupFiles * 100.0 / statTotalCnt);
            req.setAttribute("dupFiles", dupFiles);
            req.setAttribute("dupRate", dupRate);
            List<Map.Entry<String, Integer>> hList = new ArrayList<Map.Entry<String, Integer>>(hashCnt.entrySet());
            java.util.Collections.sort(hList, new java.util.Comparator<Map.Entry<String, Integer>>() {
                public int compare(Map.Entry<String, Integer> a, Map.Entry<String, Integer> b) {
                    int c = b.getValue().compareTo(a.getValue());
                    if (c != 0) return c;
                    return a.getKey().compareTo(b.getKey());
                }
            });
            List<String> topHashes = new ArrayList<String>();
            for (int i = 0; i < hList.size() && topHashes.size() < 3; i++) {
                if (hList.get(i).getValue() > 1) {
                    topHashes.add(hList.get(i).getKey() + "(" + hList.get(i).getValue() + ")");
                }
            }
            req.setAttribute("topHashes", topHashes);
        }

        if ("folder".equals(action)) {
            List<Map<String, String>> treeProjects = DocDao.listTreeProjects(Web.uid(req), Web.isAdmin(req));
            req.setAttribute("treeProjects", treeProjects);

            List<Map<String, String>> allTasks = new ArrayList<Map<String, String>>();
            for(int i = 0; i < treeProjects.size(); i++) {
                allTasks.addAll(DocDao.listTreeTasks(treeProjects.get(i).get("id")));
            }//任务属于哪个项目可以在任务表里查，项目属于哪个状态可以在项目表里查
            req.setAttribute("allTasks", allTasks);//将当前用户可访问到的任务全列出来

            req.getRequestDispatcher("/doc/folder.jsp").forward(req, resp);//执行显示folder页面
            return;
        }

        //搜索区任务下拉框，如果搜索区选中了一个项目则列出项目里有的任务
        List<Map<String, String>> searchTasks = new ArrayList<Map<String, String>>();
        //如果是“其他公开文档”则无所谓属于哪个任务，不然隶属的任务太多
        if (projectId != null && !projectId.isEmpty() && !"public".equals(projectId)) {
            searchTasks = DocDao.listTreeTasks(projectId);
        }
        req.setAttribute("searchTasks", searchTasks);

        List<Map<String, String>> uploadTasks = new ArrayList<Map<String, String>>();
        List<Map<String, String>> uploadMembers = new ArrayList<Map<String, String>>();
        if (uploadProjectId != null && !uploadProjectId.trim().isEmpty()) {
            uploadTasks = DocDao.listTreeTasks(uploadProjectId);
            //如果在上传区选了具体任务，就查任务相关人员；否则查全项目成员(用于指定人员才能查看文档的权限设置)
            if (uploadTaskId != null && !uploadTaskId.trim().isEmpty()) {
                uploadMembers = DocDao.listTaskMembers(uploadProjectId, uploadTaskId, Web.uid(req));
            } else {
                uploadMembers = DocDao.listProjectMembers(uploadProjectId, Web.uid(req));
            }
        }

        req.setAttribute("uploadTasks", uploadTasks);
        req.setAttribute("uploadMembers", uploadMembers);

        req.getRequestDispatcher("/doc/list.jsp").forward(req, resp);
    }

    private boolean isRemoveDup(HttpServletRequest req) {
        String v = Web.p(req, "removeDup");
        return "1".equals(v) || "on".equals(v) || "true".equals(v);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        req.setCharacterEncoding("UTF-8");
        String action = Web.p(req, "action");
        String contextPath = req.getContextPath();  //获取上下文路径，跳转用

        if ("upload".equals(action)) {
            upload(req, resp);
        }
        else if ("import".equals(action)) { // 批量导入 CSV
            importCsv(req, resp);
        }
        else if ("delete".equals(action)) {
            Map<String, String> d = DocDao.get(Web.p(req, "id"));
            if (d != null && (Web.isAdmin(req)  //管理员、对应项目的项目经理和上传者才可以删除
                    || Web.uid(req).equals(d.get("uploader_id"))
                    || (Web.isPm(req) && ProjectDao.canManage(d.get("project_id"), Web.uid(req), Web.role(req), false)))) {
                //附件引用：如pm_meeting/pm_weekly表有对应条目则不能删
                if (DocDao.isReferenced(d)) {
                    redirect(req, resp, "/doc?action=list", "该附件被会议或周报引用，不可删除");
                    return;
                }
                DocDao.delete(d.get("id"));//根据id移入回收站
                LogDao.write(Web.uid(req), Web.uname(req), "DELETE", "doc:" + d.get("id"), "移入回收站：" + d.get("name"), Web.ip(req));

                if ("1".equals(Web.p(req, "returnHistory"))) {//在历史版本界面执行删除则重定向回历史版本界面
                    redirect(req, resp, "/doc?action=history&id=" + d.get("id"), "操作成功");
                } else {//否则回到文档管理首页(没别的界面有删除)
                    redirect(req, resp, "/doc?action=list", "操作成功");
                }
            } else {
                redirect(req, resp, "/doc?action=list", "权限不足，无法删除");
            }
        }
        else if ("restore".equals(action)) {//从回收站恢复
            Map<String, String> d = DocDao.get(Web.p(req, "id"));
            if (d != null && (Web.isAdmin(req)  //管理员、对应项目的项目经理和上传者才可以恢复
                    || Web.uid(req).equals(d.get("uploader_id"))
                    || (Web.isPm(req) && ProjectDao.canManage(d.get("project_id"), Web.uid(req), Web.role(req), false)))) {
                DocDao.restore(d.get("id"));
                redirect(req, resp, "/doc?action=list&isRecycle=1", "文档已恢复");
            } else {
                redirect(req, resp, "/doc?action=list&isRecycle=1", "权限不足，无法恢复");
            }
        }
        else if ("forceDelete".equals(action)) {//调用彻底删除
            Map<String, String> d = DocDao.get(Web.p(req, "id"));
            if (d != null && (Web.isAdmin(req)//同删除条件判断，管理员、对应项目的项目经理和上传者
                    || Web.uid(req).equals(d.get("uploader_id"))
                    || (Web.isPm(req) && ProjectDao.canManage(d.get("project_id"), Web.uid(req), Web.role(req), false)))) {
                DocDao.forceDelete(d.get("id"));
                LogDao.write(Web.uid(req), Web.uname(req), "DELETE", "doc:" + d.get("id"), "彻底删除：" + d.get("name"), Web.ip(req));
                redirect(req, resp, "/doc?action=list&isRecycle=1", "文档已彻底删除");
            } else {
                redirect(req, resp, "/doc?action=list&isRecycle=1", "权限不足，无法彻底删除");
            }
        }
        else if ("updateInfo".equals(action)) { //编辑功能
            Map<String, String> d = DocDao.get(Web.p(req, "id"));
            if (d != null && (Web.isAdmin(req)  //管理员、对应项目的项目经理和上传者才可以编辑
                    || Web.uid(req).equals(d.get("uploader_id"))
                    || (Web.isPm(req) && ProjectDao.canManage(d.get("project_id"), Web.uid(req), Web.role(req), false)))) {
                String id = Web.p(req, "id");
                String newName = Web.p(req, "name");
                String newDesc = Web.p(req, "description");
                String newTags = Web.p(req, "tags");
                String newVis = Web.p(req, "visibility");
                if (!"PUBLIC".equals(newVis) && !"PROJECT".equals(newVis) && !"PRIVATE".equals(newVis)) {
                    newVis = d.get("visibility");
                }
                String[] allowedUsers = null;
                if ("PRIVATE".equals(newVis)) {
                    allowedUsers = req.getParameterValues("allowedUsers");
                    if (allowedUsers == null) allowedUsers = new String[0];
                }
                StringBuilder log = new StringBuilder("修改文档：" + d.get("name"));
                if (!safeEq(d.get("name"), newName)) log.append("；名称：").append(d.get("name")).append("→").append(newName);
                if (!safeEq(d.get("description"), newDesc)) log.append("；说明：").append(d.get("description")).append("→").append(newDesc);
                if (!safeEq(d.get("tags"), newTags)) log.append("；标签：").append(d.get("tags")).append("→").append(newTags);
                if (!safeEq(d.get("visibility"), newVis)) {
                    log.append("；可见范围：").append(visText(d.get("visibility"))).append("→").append(visText(newVis));
                }
                if ("PRIVATE".equals(newVis) && allowedUsers != null) {
                    log.append("；指定人员已更新");
                }
                DocDao.updateInfo(id, newName, newDesc, newTags, newVis, allowedUsers);
                LogDao.write(Web.uid(req), Web.uname(req), "UPDATE", "doc:" + id, log.toString(), Web.ip(req));

                if ("1".equals(Web.p(req, "returnHistory"))) {
                    redirect(req, resp, "/doc?action=history&id=" + id, "文档信息已更新");
                } else {
                    redirect(req, resp, "/doc?action=list", "文档信息已更新");
                }
            } else {
                redirect(req, resp, "/doc?action=list", "权限不足，无法修改");
            }
        }

        else if ("rollback".equals(action)) {//回滚
            Map<String, String> d = DocDao.get(Web.p(req, "id"));//如果是管理员或该项目项目经理或文档上传者，可进行回滚
            if (d != null && (Web.isAdmin(req)
                    || Web.uid(req).equals(d.get("uploader_id"))
                    || (Web.isPm(req) && ProjectDao.canManage(d.get("project_id"), Web.uid(req), Web.role(req), false)))) {
                DocDao.rollback(d.get("id"));
                LogDao.write(Web.uid(req), Web.uname(req), "UPDATE", "doc:" + d.get("id"), "回滚历史版本：" + d.get("name"), Web.ip(req));
                redirect(req, resp, "/doc?action=history&id=" + d.get("id"), "回滚成功");
            } else {
                redirect(req, resp, "/doc?action=list", "权限不足，无法回滚");
            }
        }
        else {  //回文档管理首页
            resp.sendRedirect(contextPath + "/doc?action=list");
        }
    }
    private boolean safeEq(String a, String b) {
        if (a == null) a = "";
        if (b == null) b = "";
        return a.equals(b);
    }
    private String visText(String v) {
        if ("PUBLIC".equals(v)) return "公开";
        if ("PROJECT".equals(v)) return "项目成员可见";
        if ("PRIVATE".equals(v)) return "仅指定人员";
        return v == null ? "" : v;
    }

    private String jsonEsc(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\n", "\\n").replace("\r", "\\r").replace("\t", "\\t");
    }
    private String sha256(File file) {
        try (InputStream in = new FileInputStream(file)) {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] buf = new byte[8192];
            int len;
            while ((len = in.read(buf)) != -1) {
                md.update(buf, 0, len);
            }
            byte[] digest = md.digest();
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < digest.length; i++) {
                sb.append(String.format("%02x", digest[i]));
            }
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }

    //批量导入CSV（固定13列）
    private void importCsv(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        List<Map<String, String>> results = new ArrayList<Map<String, String>>();
        int total = 0, okCount = 0, failCount = 0;
        try {
            Part part = req.getPart("file");
            String submitted = part == null ? null : part.getSubmittedFileName();
            if (submitted == null || submitted.trim().isEmpty() || part.getSize() == 0) {
                redirect(req, resp, "/doc?action=list", "请选择要导入的 CSV 文件");
                return;
            }
            if (!submitted.toLowerCase().endsWith(".csv")) {
                redirect(req, resp, "/doc?action=list", "只支持 CSV 文件");
                return;
            }
            List<List<String>> csv = readCsv(part.getInputStream());
            if (csv.isEmpty()) {
                redirect(req, resp, "/doc?action=list", "CSV 为空");
                return;
            }
            List<String> header = csv.get(0);
            String[] expect = {"项目编号","项目名称","任务标题","文档名称","文件路径","说明","标签","可见范围","指定人员","大小(KB)","上传人","上传者ID","上传时间"};
            boolean headerOk = header.size() == expect.length;
            for (int i = 0; headerOk && i < expect.length; i++) {
                String h = header.get(i);
                if (i == 0 && h != null) h = h.replace("\ufeff", "");
                if (!expect[i].equals(h == null ? "" : h.trim())) headerOk = false;
            }
            if (!headerOk) {
                redirect(req, resp, "/doc?action=list", "CSV 表头不符合模板（需固定13列）");
                return;
            }
            for (int i = 1; i < csv.size(); i++) {
                List<String> row = csv.get(i);
                boolean blank = true;
                for (String v : row) { if (v != null && !v.trim().isEmpty()) { blank = false; break; } }
                if (blank) continue;
                total++;
                Map<String, String> r = new HashMap<String, String>();
                r.put("rowNo", String.valueOf(i + 1));
                String projectNo = col(row, 0);
                String projectName = col(row, 1);
                String taskTitle = col(row, 2);
                String docName = col(row, 3);
                String filePath = col(row, 4);
                String desc = col(row, 5);
                String tags = col(row, 6);
                String visRaw = col(row, 7);
                String allowedNamesRaw = col(row, 8);
                String uploaderId = col(row, 11);
                if (uploaderId.isEmpty() || !Db.isId(uploaderId)) {
                    r.put("status","失败"); r.put("reason","上传者ID为空或非法"); results.add(r); failCount++; continue;
                }
                Map<String, String> userRow = Db.queryOne("select * from pm_user where id=" + uploaderId);
                if (userRow == null) {
                    r.put("status","失败"); r.put("reason","上传者不存在：" + uploaderId); results.add(r); failCount++; continue;
                }
                String roleVal = userRow.get("role");
                if (roleVal == null || roleVal.trim().isEmpty()) roleVal = userRow.get("role_code");
                boolean uploaderAdmin = "ADMIN".equals(roleVal);
                String vis = "PROJECT";
                if ("PUBLIC".equals(visRaw) || "公开".equals(visRaw)) vis = "PUBLIC";
                else if ("PRIVATE".equals(visRaw) || "仅指定人员".equals(visRaw) || "仅指定人员可见".equals(visRaw)) vis = "PRIVATE";
                else if ("PROJECT".equals(visRaw) || "项目成员".equals(visRaw) || "项目成员可见".equals(visRaw) || visRaw.isEmpty()) vis = "PROJECT";
                else { r.put("status","失败"); r.put("reason","可见范围不合法：" + visRaw); results.add(r); failCount++; continue; }
                if (docName.isEmpty()) { r.put("status","失败"); r.put("reason","文档名称为空"); results.add(r); failCount++; continue; }
                if (filePath.isEmpty()) { r.put("status","失败"); r.put("reason","文件路径为空"); results.add(r); failCount++; continue; }
                File file = new File(filePath);
                if (!file.exists()) { r.put("status","失败"); r.put("reason","文件不存在：" + filePath); results.add(r); failCount++; continue; }
                Map<String, String> project = DocDao.findProject(projectNo, projectName);
                if (project == null) { r.put("status","失败"); r.put("reason","项目不存在（编号/名称都没匹配到）"); results.add(r); failCount++; continue; }
                String projectId = project.get("id");
                if (!ProjectDao.canView(projectId, uploaderId, uploaderAdmin)) {
                    r.put("status","失败"); r.put("reason","上传者无该项目权限"); results.add(r); failCount++; continue;
                }
                String taskId = "0";
                if (!taskTitle.isEmpty() && !"不关联".equals(taskTitle)) {
                    Map<String, String> task = DocDao.findTask(projectId, taskTitle);
                    if (task == null) { r.put("status","失败"); r.put("reason","任务不存在：" + taskTitle); results.add(r); failCount++; continue; }
                    taskId = task.get("id");
                }
                String ext = "";
                int dot = docName.lastIndexOf('.');
                if (dot > -1) ext = docName.substring(dot + 1).toLowerCase();
                String fileHash = sha256(file);
                DocDao.add(projectId, taskId, docName, ext, file.length(), filePath, vis, uploaderId, desc, tags, fileHash);
                if ("PRIVATE".equals(vis)) {
                    String[] names = allowedNamesRaw.split("[,、，]");
                    if (names.length > 0) {
                        Map<String, String> latestDoc = Db.queryOne("select id from pm_doc order by id desc limit 1");
                        String docId = latestDoc.get("id");
                        for (int ni = 0; ni < names.length; ni++) {
                            String un = names[ni].trim();
                            if (un.isEmpty()) continue;
                            Map<String, String> u = DocDao.findUserByName(un);
                            if (u != null) {
                                Db.update("insert ignore into pm_doc_permission(doc_id,user_id) values(" + docId + "," + u.get("id") + ")");
                            }
                        }
                    }
                }
                r.put("status","成功");
                r.put("reason","");
                results.add(r);
                okCount++;
            }
            LogDao.write(Web.uid(req), Web.uname(req), "IMPORT", "doc:import",
                    "批量导入文档：共" + total + "条，成功" + okCount + "，失败" + failCount, Web.ip(req));
        } catch (Exception e) {
            redirect(req, resp, "/doc?action=list", "导入失败：" + e.getMessage());
            return;
        }
        req.setAttribute("importResults", results);
        req.setAttribute("importTotal", total);
        req.setAttribute("importOk", okCount);
        req.setAttribute("importFail", failCount);
        try {
            req.getRequestDispatcher("/doc/importResult.jsp").forward(req, resp);
        } catch (ServletException e) {
            throw new IOException(e);
        }
    }
    private String col(List<String> row, int idx) {
        if (row == null || idx >= row.size() || row.get(idx) == null) return "";
        return row.get(idx).trim();
    }
    private List<List<String>> readCsv(InputStream in) throws IOException {
        List<List<String>> rows = new ArrayList<List<String>>();
        BufferedReader br = new BufferedReader(new InputStreamReader(in, Charset.forName("UTF-8")));
        StringBuilder cur = new StringBuilder();
        List<String> row = new ArrayList<String>();
        boolean inQuote = false;
        boolean first = true;
        int ch;
        while ((ch = br.read()) != -1) {
            char c = (char) ch;
            if (first) {
                first = false;
                if (c == '\ufeff') continue;
            }
            if (inQuote) {
                if (c == '"') {
                    br.mark(1);
                    int next = br.read();
                    if (next == '"') {
                        cur.append('"');
                    } else {
                        inQuote = false;
                        if (next != -1) br.reset();
                    }
                } else {
                    cur.append(c);
                }
            } else {
                if (c == '"') {
                    inQuote = true;
                } else if (c == ',') {
                    row.add(cur.toString());
                    cur.setLength(0);
                } else if (c == '\n') {
                    row.add(cur.toString());
                    cur.setLength(0);
                    rows.add(row);
                    row = new ArrayList<String>();
                } else if (c == '\r') {
                    // 忽略
                } else {
                    cur.append(c);
                }
            }
        }
        if (cur.length() > 0 || !row.isEmpty()) {
            row.add(cur.toString());
            rows.add(row);
        }
        br.close();
        return rows;
    }
    private void upload(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String contextPath = req.getContextPath();
        String projectId = Web.p(req, "projectId");

        if (!ProjectDao.canView(projectId, Web.uid(req), Web.isAdmin(req))) {//调用校验权限：是不是项目成员
            redirect(req, resp, "/doc?action=list", "这不是你参与的项目");
            return;
        }
        try {
            Part part = req.getPart("file");
            String submitted = null;
            if (part != null) {
                submitted = part.getSubmittedFileName();//上传的文件名
            }
            if (submitted == null || submitted.trim().isEmpty() || part.getSize() == 0) {//未选择上传的文件
                redirect(req, resp, "/doc?action=list&uploadProjectId=" + projectId, "请选择要上传的文件");
                return;
            }
            String ext = "";
            int dot = submitted.lastIndexOf('.');
            if (dot > -1) ext = submitted.substring(dot + 1).toLowerCase();//提取后缀并转为全小写(适配白名单的格式)

            boolean ok = false;
            for (int i = 0; i < ALLOWED.length; i++) {//将后缀与白名单逐一比对
                String a = ALLOWED[i];
                if (a.equals(ext)) {
                    ok = true;
                    break;
                }
            }
            if (!ok) {
                redirect(req, resp, "/doc?action=list&uploadProjectId=" + projectId, "不支持的文件类型：" + ext);
                return;
            }
            //暂存入临时文件夹\pm-upload方便读取
            String dir = Conf.get("pm.upload.dir", "PM_UPLOAD_DIR", System.getProperty("java.io.tmpdir") + File.separator + "pm-upload");
            File folder = new File(dir);
            if (!folder.exists()) folder.mkdirs();//创建文件夹

            String storeName = UUID.randomUUID().toString().replace("-", "") + "." + ext;//文件随机起名方便回滚避免上传相互覆盖
            File target = new File(folder, storeName);//在存文件的文件夹里创上传文档同名的文档
            //然后将数据慢慢搬进新建的同名文档
            try (InputStream in = part.getInputStream(); OutputStream out = new FileOutputStream(target)) {
                byte[] buf = new byte[8192]; int len;
                while ((len = in.read(buf)) != -1) out.write(buf, 0, len);
            }
            //写入数据库（计算hash）
            String taskId = Web.p(req, "taskId");
            String fileHash = sha256(target);
            DocDao.add(projectId, taskId, submitted, ext, part.getSize(),
                    target.getAbsolutePath(), Web.p(req, "visibility"), Web.uid(req),
                    Web.p(req, "description"), Web.p(req, "tags"), fileHash);

            String[] allowedUsers = req.getParameterValues("allowedUsers");//指定人员
            if ("PRIVATE".equals(Web.p(req, "visibility"))) {//如果设置为只供指定人员看
                //就写入权限表：刚刚上传(ID最新)的文档允许这个(allowedUsers)访问(每个人写一条记录)
                Map<String, String> latestDoc = Db.queryOne("select id from pm_doc order by id desc limit 1");
                DocDao.addPermissions(latestDoc.get("id"), allowedUsers);
            }
            //调用写日志
            LogDao.write(Web.uid(req), Web.uname(req), "UPLOAD", "project:" + projectId, "上传：" + submitted, Web.ip(req));
            //上传结果提示
            redirect(req, resp, "/doc?action=list&uploadProjectId=" + projectId + (Db.isId(taskId) ? "&uploadTaskId=" + taskId : ""), "上传成功：" + submitted);
        } catch (Exception e) {
            redirect(req, resp, "/doc?action=list&uploadProjectId=" + projectId, "上传失败：" + e.getMessage());
        }
    }

    //下载文档
    private void download(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Map<String, String> d = DocDao.get(Web.p(req, "id"));

        if (d == null) { resp.sendError(404, "不存在"); return; }        //数据库查不到
        if (!canAccess(d, req)) { resp.sendError(403, "没有权限"); return; }//没权限

        File file = new File(d.get("path"));
        if (!file.exists()) { resp.sendError(404, "文档不见了"); return; }//跟着路径找不到文档

        String name = URLEncoder.encode(d.get("name"), "UTF-8").replace("+", "%20");//从数据库里读取文件名并转码(因为之前上传时服务器存的是不一样的名字)
        resp.setContentType("application/octet-stream");//写入resp
        resp.setHeader("Content-Disposition", "attachment; filename*=UTF-8''" + name);
        try (InputStream in = new FileInputStream(file); OutputStream out = resp.getOutputStream()) {
            byte[] buf = new byte[8192]; int len;
            while ((len = in.read(buf)) != -1) out.write(buf, 0, len);
        }
        LogDao.write(Web.uid(req), Web.uname(req), "DOWNLOAD", "doc:" + d.get("id"), "下载：" + d.get("name"), Web.ip(req));
    }
    //打包下载（附清单.csv）
    private void downloadZip(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String ids = Web.p(req, "ids");//获取的需要打包的文档ID是一个用逗号分隔的字符串

        String userName = Web.uname(req);
        //拼成最终的文件名如 "张三_20261124_153022.zip"
        String timeStr = new java.text.SimpleDateFormat("yyyyMMdd_HHmmss").format(new java.util.Date());
        String zipFileName = userName + "_" + timeStr + ".zip";
        String encodedName = URLEncoder.encode(zipFileName, "UTF-8").replace("+", "%20");
        resp.setContentType("application/zip");
        resp.setHeader("Content-Disposition", "attachment; filename*=UTF-8''" + encodedName);
        ZipOutputStream outZip = new ZipOutputStream(resp.getOutputStream(), Charset.forName("UTF-8"));
        try {
            StringBuilder csv = new StringBuilder();
            csv.append('\ufeff');
            csv.append("项目编号,项目名称,任务标题,文档名称,文件路径,说明,标签,上传者,上传时间\r\n");
            Set<String> usedNames = new HashSet<String>();
            String[] idArray = ids.split(",");//提取出用逗号分割的各个id
            for (int i = 0; i < idArray.length; i++) {//依次放入压缩包
                String id = idArray[i];
                Map<String, String> d = DocDao.get(id);
                if (d != null && canAccess(d, req)) {//权限校验
                    File file = new File(d.get("path"));
                    if (file.exists()) {
                        String entryName = d.get("name");
                        if (usedNames.contains(entryName)) {
                            int dot = entryName.lastIndexOf('.');
                            String base = dot > -1 ? entryName.substring(0, dot) : entryName;
                            String suffix = dot > -1 ? entryName.substring(dot) : "";
                            String candidate = base + "_" + d.get("id") + suffix;
                            int n = 1;
                            while (usedNames.contains(candidate)) {
                                candidate = base + "_" + d.get("id") + "_" + n + suffix;
                                n++;
                            }
                            entryName = candidate;
                        }
                        usedNames.add(entryName);
                        outZip.putNextEntry(new ZipEntry(entryName));//在压缩包中创建同名文档
                        try (FileInputStream inZip = new FileInputStream(file)) {//写入压缩包
                            byte[] buf = new byte[8192]; int len;
                            while ((len = inZip.read(buf)) != -1) outZip.write(buf, 0, len);
                        }
                        outZip.closeEntry();
                        //清单
                        String projectNo = "";
                        if (Db.isId(d.get("project_id"))) {
                            Map<String, String> p = Db.queryOne("select project_no from pm_project where id=" + d.get("project_id"));
                            if (p != null && p.get("project_no") != null) projectNo = p.get("project_no");
                        }
                        String taskTitle = "";
                        if (Db.isId(d.get("task_id")) && !"0".equals(d.get("task_id"))) {
                            Map<String, String> t = Db.queryOne("select title from pm_task where id=" + d.get("task_id"));
                            if (t != null && t.get("title") != null) taskTitle = t.get("title");
                        }
                        csv.append(csvCell(projectNo)).append(",")
                                .append(csvCell(d.get("project_name"))).append(",")
                                .append(csvCell(taskTitle)).append(",")
                                .append(csvCell(d.get("name"))).append(",")
                                .append(csvCell(entryName)).append(",")
                                .append(csvCell(d.get("description"))).append(",")
                                .append(csvCell(d.get("tags"))).append(",")
                                .append(csvCell(d.get("uploader"))).append(",")
                                .append(csvCell(d.get("create_time"))).append("\r\n");
                    }
                }
            }
            String listName = "清单.csv";
            int ln = 1;
            while (usedNames.contains(listName)) {
                listName = "清单(" + ln + ").csv";
                ln++;
            }
            outZip.putNextEntry(new ZipEntry(listName));
            outZip.write(csv.toString().getBytes("UTF-8"));
            outZip.closeEntry();
        } finally {
            outZip.close();
        }
    }

    //预览
    private void preview(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Map<String, String> d = DocDao.get(Web.p(req, "id"));
        if (d == null) { resp.sendError(404); return; }//对应ID无记录
        if (!canAccess(d, req)) { resp.sendError(403, "权限不足"); return; }

        String ext = d.get("ext"); //后缀名
        File file = new File(d.get("path"));
        if (!file.exists()) { resp.sendError(404); return; }//按路径发现不存在

        //pdf和图片可以直接在浏览器上预览
        if ("pdf".equals(ext) || "jpg".equals(ext) || "png".equals(ext) || "jpeg".equals(ext) || "gif".equals(ext)) {
            if ("pdf".equals(ext)) resp.setContentType("application/pdf");
            else resp.setContentType("image/" + ext);
            try (InputStream in = new FileInputStream(file); OutputStream out = resp.getOutputStream()) {
                byte[] buf = new byte[8192]; int len;
                while ((len = in.read(buf)) != -1) out.write(buf, 0, len);
            }
            return;
        }

        //如果是word或excel文件，先变成html预览。如果需要pdf则点击跳转到打印界面展示pdf的预览
        resp.setContentType("text/html;charset=UTF-8");
        PrintWriter out = resp.getWriter();
        out.println("<!DOCTYPE html><html><head><meta charset='UTF-8'><title>预览 - " + d.get("name") + "</title>");
        //在html模拟PDF预览的纸张效果：灰底背景、主题内容白底、加阴影模拟纸张效果，透明度0.1像微微凸起
        //打印时只展示中央主体部分，去掉灰底背景换为纯白并且去掉阴影
        out.println("<style>body{background:#f4f6f9; padding:20px;} .preview-container{background:#fff; box-shadow:0 2px 10px rgba(0,0,0,0.1); max-width:1000px; margin:0 auto; padding:20px;} @media print { .no-print { display: none !important; } body { background: #fff; } .preview-container { box-shadow: none; padding: 0; } }</style>");
        out.println("</head><body>");
        //在新的html预览页面允许用户点开预览pdf
        //按钮蓝底白字，手型
        out.println("<div style='text-align:center; margin-bottom:20px;' class='no-print'><button onclick='window.print()' style='padding:8px 15px; background:#007bff; color:#fff; border:none; cursor:pointer;'>PDF预览</button></div>");
        out.println("<div class='preview-container'>");

        try {
            if ("doc".equals(ext)) {
                //用POI打开读取word
                InputStream is = new FileInputStream(file);
                org.apache.poi.hwpf.HWPFDocument doc = new org.apache.poi.hwpf.HWPFDocument(is);
                org.apache.poi.hwpf.usermodel.Range range = doc.getRange();
                for (int i = 0; i < range.numParagraphs(); i++) {//逐段提取
                    String text = range.getParagraph(i).text();
                    if (text != null) {
                        //将危险字符转义防止预览的html出现没想到的错误
                        text = text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
                        //将提取出的文本加上<p>渲染到网页里
                        out.println("<p style='line-height:1.6;'>" + text + "</p>");
                    }
                }
                is.close();
            } else if ("xls".equals(ext)) {
                InputStream xls = new FileInputStream(file);
                org.apache.poi.hssf.usermodel.HSSFWorkbook workbook = new org.apache.poi.hssf.usermodel.HSSFWorkbook(xls);

                int numberOfSheets = workbook.getNumberOfSheets();//xls文件内数据表数量

                for (int i = 0; i < numberOfSheets; i++) {//逐个数据表写入
                    org.apache.poi.ss.usermodel.Sheet sheet = workbook.getSheetAt(i);
                    String sheetName = workbook.getSheetName(i); //获取该页表名
                    out.println("<h3 style='margin-top:20px; color:#333;'>" + sheetName + "</h3>");
                    out.println("<table border='1' cellspacing='0' cellpadding='6' style='border-collapse: collapse; width:100%; text-align:left;'>");
                    for (int j = 0; j <= sheet.getLastRowNum(); j++) {//逐行写入
                        org.apache.poi.ss.usermodel.Row row = sheet.getRow(j);
                        if (row == null) continue;
                        out.println("<tr>");//新起一行
                        for (int k = 0; k < row.getLastCellNum(); k++) {//逐个单元格写入
                            org.apache.poi.ss.usermodel.Cell cell = row.getCell(k);
                            String cellValue = "";
                            if (cell != null) {
                                cellValue = cell.toString();//单元格内内容强制转为字符串写入
                            }
                            //表头加灰底与其他内容区别开
                            if (j == 0) out.println("<th style='background:#eee;'>" + cellValue + "</th>");
                            else out.println("<td>" + cellValue + "</td>");
                        }
                        out.println("</tr>");//行结束
                    }
                    out.println("</table>"); //当前页数据表结束
                }
                xls.close();

            } else if ("xlsx".equals(ext)) {
                //xlsx不用POI用JDK的ZipInputStream+javax.xml解析
                previewXlsx(file, out);

            } else if ("docx".equals(ext)) {
                //docx也不用POI，只取文字
                previewDocx(file, out);

            } else if ("csv".equals(ext)) {
                java.io.FileInputStream fileInput = new java.io.FileInputStream(file);
                byte[] fileBytes = new byte[fileInput.available()];
                fileInput.read(fileBytes);//读取文档内容
                fileInput.close();
                String allText = new String(fileBytes, "UTF-8");//将读取到的文档内容转为正确的UTG-8格式
                String[] lines = allText.split("\n");//根据csv的特点以换行符划分行
                out.println("<table border='1' cellspacing='0' cellpadding='6' style='border-collapse: collapse; width:100%; text-align:left;'>");

                for (int i = 0; i < lines.length; i++) {//逐行写入
                    String line = lines[i].trim();//获取要写入的整行的文本内容
                    if (line.isEmpty()) continue;
                    out.println("<tr>");//行开头
                    String[] cells = line.split(",");//用逗号分隔的各个单元格
                    for (int k = 0; k < cells.length; k++) {//逐个单元格写入
                        String cell = cells[k];
                        if (i == 0) out.println("<th style='background:#eee;'>" + cell.trim() + "</th>");//表头
                        else out.println("<td>" + cell.trim() + "</td>");
                    }
                    out.println("</tr>");
                }
                out.println("</table>");
            } else {
                //无法渲染则提供下载按钮
                out.println("<div style='text-align:center; padding:50px; color:#666;'>");
                out.println("<h3>该格式（" + ext.toUpperCase() + "）暂不支持在线渲染</h3>");
                out.println("<p>由于系统底层环境限制，请直接使用下载功能查看。</p>");
                out.println("<a href='" + req.getContextPath() + "/doc?action=download&id=" + d.get("id") + "' class='btn btn-primary' style='margin-top:20px; display:inline-block; padding:10px 20px; text-decoration:none; background:#007bff; color:#fff; border-radius:5px;'>下载文档</a>");
                out.println("</div>");
            }
        } catch (Exception e) {
            out.println("<div style='color:red; text-align:center;'>解析失败：" + e.getMessage() + "</div>");
        }

        out.println("</div></body></html>");
        out.flush();
    }
    //读取xlsx或docx中的一个XML文件为字节数组(方便预览。xlsx和docx本质都是内含XML文件的zip)
    private byte[] readZipEntry(File file, String entryName) throws IOException {
        ZipInputStream zis = new ZipInputStream(new FileInputStream(file), Charset.forName("UTF-8"));//把数据当zip按字节逐个读取
        try {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {//遍历zip内所有文件
                if (entryName.equals(entry.getName())) {
                    java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
                    byte[] buf = new byte[8192];//最多读8KB的内存容器
                    int len;//实际长度
                    while ((len = zis.read(buf)) != -1) bos.write(buf, 0, len);//循环从当前条目读字节，读到-1表示当前条目结束；把读到的有效部分写进bos
                    return bos.toByteArray();//取出(byte[])
                }
                zis.closeEntry();
            }
        } finally {
            zis.close();
        }
        return null;
    }
    //XML字节解析为DOM树方便解析时取节点
    private Document parseXml(byte[] bytes) throws Exception {
        DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
        dbf.setNamespaceAware(true);//去除标签前缀直接找文件本名
        DocumentBuilder db = dbf.newDocumentBuilder();
        return db.parse(new ByteArrayInputStream(bytes));//db.parse解析成Document返回
    }
    //取父元素的所有下一代子元素（按本名匹配忽略标签前缀），用于docx的表格
    private List<Element> childElements(Element parent, String localName) {
        List<Element> result = new ArrayList<Element>();
        if (parent == null) return result;
        NodeList children = parent.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {//遍历所有子节点
            Node n = children.item(i);
            if (n.getNodeType() == Node.ELEMENT_NODE) {//不处理文本和标签
                Element e = (Element) n;
                String ln = e.getLocalName();
                if (ln == null) ln = e.getNodeName();
                if (ln.endsWith(":" + localName) || ln.equals(localName)) {//如果本名确实一致，是下一代的子元素
                    result.add(e);
                }
            }
        }
        return result;
    }
    //取元素的第一个下一代子元素（按本名匹配），用于xlsx单元格
    private Element firstChildElement(Element parent, String localName) {
        List<Element> list = childElements(parent, localName);
        if (list.isEmpty()) {
            return null;
        }
        return list.get(0);
    }
    //HTML转义防止特殊字符出错
    private String escHtml(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder(s.length() + 16);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '&': sb.append("&amp;"); break;
                case '<': sb.append("&lt;"); break;
                case '>': sb.append("&gt;"); break;
                case '"': sb.append("&quot;"); break;
                default: sb.append(c);
            }
        }
        return sb.toString();
    }
    //解析xlsx：sheet名+sharedStrings+单元格，输出为HTML表格
    private void previewXlsx(File file, PrintWriter out) throws Exception {
        //读可能存在的共享字符串sharedStrings
        List<String> sharedStrings = new ArrayList<String>();//字符串表
        byte[] ssBytes = readZipEntry(file, "xl/sharedStrings.xml");//xlsx里可能存在的共享字符串文件
        if (ssBytes != null) {//转化为DOM树
            Document ssDoc = parseXml(ssBytes);
            NodeList sis = ssDoc.getElementsByTagNameNS("*", "si");//共享字符串一般为<si>标签
            for (int i = 0; i < sis.getLength(); i++) {//逐个si获取处理
                Element si = (Element) sis.item(i);
                //一个si下可能有多段文本，全拼起来
                NodeList ts = si.getElementsByTagNameNS("*", "t");
                StringBuilder sb = new StringBuilder();
                for (int j = 0; j < ts.getLength(); j++) {
                    sb.append(ts.item(j).getTextContent());
                }
                sharedStrings.add(sb.toString());//按下标顺序存入
            }
        }
        //读workbook.xml拿sheet列表（名字+id，name+r:id）
        byte[] wbBytes = readZipEntry(file, "xl/workbook.xml");
        Document wbDoc = parseXml(wbBytes);
        NodeList sheetNodes = wbDoc.getElementsByTagNameNS("*", "sheet");
//id与页名(文件路径)对应
        Map<String, String> relMap = new HashMap<String, String>();
        byte[] relBytes = readZipEntry(file, "xl/_rels/workbook.xml.rels");
        if (relBytes != null) {
            Document relDoc = parseXml(relBytes);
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
        //遍历每个<sheet>标签(每页)取表格
        for (int s = 0; s < sheetNodes.getLength(); s++) {
            Element sheet = (Element) sheetNodes.item(s);
            String sheetName = sheet.getAttribute("name");
            String rid = null;
            for (int a = 0; a < sheet.getAttributes().getLength(); a++) {
                Node attr = sheet.getAttributes().item(a);
                String an = attr.getNodeName();
                if (an != null && (an.equals("r:id") || an.endsWith(":id"))) {
                    rid = attr.getNodeValue();
                    break;
                }
            }
            String sheetPath = null;
            if (rid != null) {
                sheetPath = relMap.get(rid);
            }
            if (sheetPath == null) {
                sheetPath = "xl/worksheets/sheet" + (s + 1) + ".xml";
            }
            byte[] sheetBytes = readZipEntry(file, sheetPath);
            out.println("<h3 style='margin-top:20px; color:#333;'>" + escHtml(sheetName) + "</h3>");//页名作为标题
            if (sheetBytes == null) {
                out.println("<div class='empty'>该页数据表无数据" + escHtml(sheetPath) + "</div>");
                continue;
            }
            Document shDoc = parseXml(sheetBytes);
            NodeList rowNodes = shDoc.getElementsByTagNameNS("*", "row");//页内的每一行
            out.println("<table border='1' cellspacing='0' cellpadding='6' style='border-collapse: collapse; width:100%; text-align:left;'>");
            for (int r = 0; r < rowNodes.getLength(); r++) {//遍历每一行
                Element row = (Element) rowNodes.item(r);
                out.println("<tr>");
                NodeList cells = row.getChildNodes();
                int colIndex = 0;
                for (int c = 0; c < cells.getLength(); c++) {//遍历每个单元格每一项
                    Node cn = cells.item(c);
                    if (cn.getNodeType() != Node.ELEMENT_NODE) continue;
                    Element cell = (Element) cn;
                    String ln = cell.getLocalName();
                    if (ln == null) ln = cell.getNodeName();
                    if (!(ln.equals("c") || ln.endsWith(":c"))) continue;
                    //处理列时为缺失列补空单元格
                    String ref = cell.getAttribute("r");
                    int targetCol = colIndex;
                    if (ref != null && ref.length() > 0) {
                        int ci = 0;
                        for (int k = 0; k < ref.length(); k++) {//把单元格上标记位置的属性转成列号
                            char ch = ref.charAt(k);
                            if (ch >= 'A' && ch <= 'Z') ci = ci * 26 + (ch - 'A' + 1);
                            else if (ch >= 'a' && ch <= 'z') ci = ci * 26 + (ch - 'a' + 1);
                            else break;
                        }
                        targetCol = ci - 1;
                    }
                    while (colIndex < targetCol) {//补空单元格占位
                        out.println("<td></td>");
                        colIndex++;
                    }
                    String t = cell.getAttribute("t");//t是cell的值的类型：t="s"：值是共享字符串下标；t="inlineStr"：值在<is><t>里；t="str"：公式算出的字符串；t="b"：布尔值；t="e"；错误；没有t属性默认为数字
                    String value = "";
                    if ("inlineStr".equals(t)) {
                        Element is = firstChildElement(cell, "is");//直接取
                        if (is != null) {
                            NodeList ts = is.getElementsByTagNameNS("*", "t");
                            StringBuilder sb = new StringBuilder();
                            for (int j = 0; j < ts.getLength(); j++) sb.append(ts.item(j).getTextContent());
                            value = sb.toString();
                        }
                    } else if ("s".equals(t)) {//按下标找共享字符串取
                        Element v = firstChildElement(cell, "v");
                        if (v != null) {
                            try {
                                int idx = Integer.parseInt(v.getTextContent().trim());
                                if (idx >= 0 && idx < sharedStrings.size()) value = sharedStrings.get(idx);
                            } catch (Exception ignore) {}
                        }
                    } else if ("str".equals(t) || "b".equals(t) || "e".equals(t)) {
                        Element v = firstChildElement(cell, "v");
                        if (v != null) value = v.getTextContent();
                    } else {
                        Element v = firstChildElement(cell, "v");
                        if (v != null) value = v.getTextContent();
                        else {
                            Element is = firstChildElement(cell, "is");
                            if (is != null) value = is.getTextContent();
                        }
                    }
                    if (r == 0) out.println("<th style='background:#eee;'>" + escHtml(value) + "</th>");//r==0，第一个<row>，第一行表头
                    else out.println("<td>" + escHtml(value) + "</td>");
                    colIndex++;
                }
                out.println("</tr>");//结束遍历单元格输出，结束一行
            }
            out.println("</table>");//结束整个表
        }
    }//结束所有sheet页
    //解析docx：只取文字，但可能有段落也可能有表格
    private void previewDocx(File file, PrintWriter out) throws Exception {
        byte[] docBytes = readZipEntry(file, "word/document.xml");
        if (docBytes == null) {
            return;
        }
        Document doc = parseXml(docBytes);
        Element body = null;
        NodeList bodies = doc.getElementsByTagNameNS("*", "body");//找到正文<w:body>标签
        if (bodies.getLength() > 0) body = (Element) bodies.item(0);
        if (body == null) {
            out.println("<div class='empty'>docx 内容为空</div>");
            return;
        }
        //遍历body的子元素：<w:p>段落与<w:tbl>表格，跳过文本/注释，拿本名
        NodeList children = body.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            Node n = children.item(i);
            if (n.getNodeType() != Node.ELEMENT_NODE) continue;
            Element e = (Element) n;
            String ln = e.getLocalName();
            if (ln == null) ln = e.getNodeName();
            if (ln.equals("p") || ln.endsWith(":p")) {
                String text = docxParagraphText(e);
                out.println("<p style='line-height:1.6;'>" + escHtml(text) + "</p>");
            } else if (ln.equals("tbl") || ln.endsWith(":tbl")) {
                //表格开始
                out.println("<table border='1' cellspacing='0' cellpadding='6' style='border-collapse: collapse; width:100%; text-align:left;'>");
                List<Element> trs = childElements(e, "tr");//拿表格的行元素,标签<w:tr>
                for (int r = 0; r < trs.size(); r++) {//遍历每一行
                    out.println("<tr>");
                    List<Element> tcs = childElements(trs.get(r), "tc");//拿行内单元格<w:tc>
                    for (int c = 0; c < tcs.size(); c++) {//遍历单元格
                        StringBuilder cellText = new StringBuilder();
                        List<Element> ps = childElements(tcs.get(c), "p");//单元格内段落<w:p>
                        for (int p = 0; p < ps.size(); p++) {
                            if (p > 0) cellText.append("\n");
                            cellText.append(docxParagraphText(ps.get(p)));
                        }
                        out.println("<td>" + escHtml(cellText.toString()) + "</td>");
                    }
                    out.println("</tr>");
                }
                out.println("</table>");
            }
        }
    }
    //递归找这个段落里所有<w:t>逐个取文本拼起来
    private String docxParagraphText(Element p) {
        StringBuilder sb = new StringBuilder();
        NodeList ts = p.getElementsByTagNameNS("*", "t");
        for (int i = 0; i < ts.getLength(); i++) {
            sb.append(ts.item(i).getTextContent());
        }
        return sb.toString();
    }
    //判断是否为系统管理员/上传者/项目经理/公开文档/是项目成员可见文档的项目成员/是被指定可见的成员
    private boolean canAccess(Map<String, String> d, HttpServletRequest req) {
        String visibility = d.get("visibility");//PUBLIC 公开、PROJECT 项目成员、PRIVATE 指定人员
        return Web.isAdmin(req)
                || Web.uid(req).equals(d.get("uploader_id"))
                || (Web.isPm(req) && ProjectDao.canManage(d.get("project_id"), Web.uid(req), Web.role(req), Web.isAdmin(req)))
                || "PUBLIC".equals(visibility)
                || ("PROJECT".equals(visibility) && ProjectDao.canView(d.get("project_id"), Web.uid(req), Web.isAdmin(req)))
                || ("PRIVATE".equals(visibility) && DocDao.hasPermission(d.get("id"), Web.uid(req)));
    }
    //导出搜索到的文档列表，以csv格式（固定13列）
    private void exportExcel(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String projectId = Web.p(req, "projectId");
        String taskId = Web.p(req, "taskId");
        String status = Web.p(req, "status");
        String keyword = Web.p(req, "keyword");
        String ext = Web.p(req, "ext");
        String uploaderScope = Web.p(req, "uploaderScope");
        String dateFrom = Web.p(req, "dateFrom");
        String dateTo = Web.p(req, "dateTo");
        String hash = Web.p(req, "hash");
        boolean removeDup = isRemoveDup(req);
        String orderBy = Web.p(req, "orderBy");
        List<Map<String, String>> rows = DocDao.exportList(projectId, taskId, status, keyword, orderBy, ext, uploaderScope, dateFrom, dateTo, hash, removeDup, Web.uid(req), Web.isAdmin(req));
        resp.setContentType("text/csv;charset=UTF-8");
        resp.setHeader("Content-Disposition", "attachment; filename=doc_list.csv");
        PrintWriter out = resp.getWriter();
        out.write('\ufeff');//UTF-8的BOM标记
        out.println("项目编号,项目名称,任务标题,文档名称,文件路径,说明,标签,可见范围,指定人员,大小(KB),上传人,上传者ID,上传时间");//表头
        for (int i = 0; i < rows.size(); i++) {//逐行(逐个文档)
            Map<String, String> r = rows.get(i);
            long size = 0;//文档大小
            try {
                size = Long.parseLong(r.get("size"));
            } catch (Exception e) {
            }
            String description = "";//文档描述
            if (r.get("description") != null) {
                description = r.get("description");
            }
            String tags = "";//文档标签
            if (r.get("tags") != null) {
                tags = r.get("tags");
            }
            String projectNo = "";
            if (Db.isId(r.get("project_id"))) {
                Map<String, String> p = Db.queryOne("select project_no from pm_project where id=" + r.get("project_id"));
                if (p != null && p.get("project_no") != null) projectNo = p.get("project_no");
            }
            String taskTitle = "";
            if (Db.isId(r.get("task_id")) && !"0".equals(r.get("task_id"))) {
                Map<String, String> t = Db.queryOne("select title from pm_task where id=" + r.get("task_id"));
                if (t != null && t.get("title") != null) taskTitle = t.get("title");
            }
            String permNames = "";
            if ("PRIVATE".equals(r.get("visibility")) && r.get("perm_names") != null) {
                permNames = r.get("perm_names");
            }
            out.println(csvCell(projectNo) + ","
                    + csvCell(r.get("project_name")) + ","
                    + csvCell(taskTitle) + ","
                    + csvCell(r.get("name")) + ","
                    + csvCell(r.get("path")) + ","
                    + csvCell(description) + ","
                    + csvCell(tags) + ","
                    + csvCell(r.get("visibility")) + ","
                    + csvCell(permNames) + ","
                    + String.format("%.1f", size / 1024.0) + ","//单位：KB
                    + csvCell(r.get("uploader")) + ","
                    + csvCell(r.get("uploader_id")) + ","
                    + csvCell(r.get("create_time")));
        }
        out.flush();
    }
    //CSV转义
    private String csvCell(String s) {
        if (s == null) return "";
        if (s.contains(",") || s.contains("\"") || s.contains("\n") || s.contains("\r")) {
            return "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }
    private void redirect(HttpServletRequest req, HttpServletResponse resp, String path, String msg) throws IOException {
        String a = "?";
        if (path.contains("?")) {
            a = "&";
        }
        String encodedMsg = URLEncoder.encode(msg, "UTF-8");//提示编码为中午防止乱码
        String fullUrl = req.getContextPath() + path + a + "msg=" + encodedMsg;//根目录+路径+提示文字
        //权限不足则跳转
        if (msg != null && msg.contains("权限不足")) {
            resp.setContentType("text/html;charset=UTF-8");
            PrintWriter out = resp.getWriter();
            out.println("<script type='text/javascript'>");
            out.println("alert('" + msg + "');");
            out.println("window.location.href='" + fullUrl + "';");
            out.println("</script>");
            out.flush();
            return;
        }

        resp.sendRedirect(fullUrl);
    }
}