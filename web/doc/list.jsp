<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,java.util.*,java.net.URLEncoder,pm.web.Web" %>
<% String pageTitle = "项目文档"; String active = "doc"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%
    List<Map<String, String>> rows = (List<Map<String, String>>) request.getAttribute("rows");
    if (rows == null) rows = new ArrayList<Map<String, String>>();
    List<Map<String, String>> projects = (List<Map<String, String>>) request.getAttribute("projects");
    if (projects == null) projects = new ArrayList<Map<String, String>>();

    List<Map<String, String>> searchTasks = (List<Map<String, String>>) request.getAttribute("searchTasks");
    if (searchTasks == null) searchTasks = new ArrayList<Map<String, String>>();
    List<Map<String, String>> uploadTasks = (List<Map<String, String>>) request.getAttribute("uploadTasks");
    if (uploadTasks == null) uploadTasks = new ArrayList<Map<String, String>>();
    List<Map<String, String>> uploadMembers = (List<Map<String, String>>) request.getAttribute("uploadMembers");
    if (uploadMembers == null) uploadMembers = new ArrayList<Map<String, String>>();

    List<Map<String, String>> extStats = (List<Map<String, String>>) request.getAttribute("extStats");
    if (extStats == null) extStats = new ArrayList<Map<String, String>>();
    Long statTotalCntObj = (Long) request.getAttribute("statTotalCnt");
    long statTotalCnt = 0;
    if (statTotalCntObj != null) statTotalCnt = statTotalCntObj;
    Long statTotalSizeObj = (Long) request.getAttribute("statTotalSize");
    long statTotalSize = 0;
    if (statTotalSizeObj != null) statTotalSize = statTotalSizeObj;
    Integer dupRateObj = (Integer) request.getAttribute("dupRate");
    int dupRate = 0;
    if (dupRateObj != null) dupRate = dupRateObj;
    Integer dupFilesObj = (Integer) request.getAttribute("dupFiles");
    int dupFiles = 0;
    if (dupFilesObj != null) dupFiles = dupFilesObj;
    List<String> topHashes = (List<String>) request.getAttribute("topHashes");
    if (topHashes == null) topHashes = new ArrayList<String>();

    String projectId = request.getParameter("projectId"); if (projectId == null) projectId = "";
    String taskId = request.getParameter("taskId"); if (taskId == null) taskId = "";
    String status = request.getParameter("status"); if (status == null) status = "";
    String keyword = request.getParameter("keyword"); if (keyword == null) keyword = "";
    String orderBy = request.getParameter("orderBy"); if (orderBy == null) orderBy = "id_desc";
    String isRecycleStr = request.getParameter("isRecycle"); if (isRecycleStr == null) isRecycleStr = "0";
    String ext = request.getParameter("ext"); if (ext == null) ext = "";
    String uploaderScope = request.getParameter("uploaderScope"); if (uploaderScope == null) uploaderScope = "";
    String dateFrom = request.getParameter("dateFrom"); if (dateFrom == null) dateFrom = "";
    String dateTo = request.getParameter("dateTo"); if (dateTo == null) dateTo = "";
    String hash = request.getParameter("hash"); if (hash == null) hash = "";
    String removeDupStr = request.getParameter("removeDup"); if (removeDupStr == null) removeDupStr = "";
    boolean removeDup = "1".equals(removeDupStr) || "on".equals(removeDupStr) || "true".equals(removeDupStr);

    String uploadProjectId = request.getParameter("uploadProjectId"); if (uploadProjectId == null) uploadProjectId = "";
    String uploadTaskId = request.getParameter("uploadTaskId"); if (uploadTaskId == null) uploadTaskId = "";

    String uid = (String) session.getAttribute("uid");

    String[] exts = {"pdf","doc","docx","xls","xlsx","csv","ppt","pptx","jpg","jpeg","png","gif","zip","rar","txt","md"};

    String filterQuery = "&projectId=" + URLEncoder.encode(projectId, "UTF-8")
            + "&taskId=" + URLEncoder.encode(taskId, "UTF-8")
            + "&status=" + URLEncoder.encode(status, "UTF-8")
            + "&keyword=" + URLEncoder.encode(keyword, "UTF-8")
            + "&ext=" + URLEncoder.encode(ext, "UTF-8")
            + "&uploaderScope=" + URLEncoder.encode(uploaderScope, "UTF-8")
            + "&dateFrom=" + URLEncoder.encode(dateFrom, "UTF-8")
            + "&dateTo=" + URLEncoder.encode(dateTo, "UTF-8")
            + "&hash=" + URLEncoder.encode(hash, "UTF-8")
            + "&orderBy=" + URLEncoder.encode(orderBy, "UTF-8");
    if (removeDup) filterQuery += "&removeDup=1";

    Integer pageObj = (Integer) request.getAttribute("page");
    int curPage = 1;
    if (pageObj != null) curPage = pageObj;
    Integer totalPagesObj = (Integer) request.getAttribute("totalPages");
    int totalPages = 1;
    if (totalPagesObj != null) totalPages = totalPagesObj;
    Long totalCountObj = (Long) request.getAttribute("totalCount");
    long totalCount = 0;
    if (totalCountObj != null) totalCount = totalCountObj;
%>
<div class="page-title" style="display:flex; justify-content:space-between; align-items:center;">
    <div>
        <h2>项目文档 <% if ("1".equals(isRecycleStr)) { %> - 回收站 <% } %></h2>
        <div class="sub">共 <b><%= totalCount %></b> 个文档</div>
    </div>
    <div>
        <% if (!"1".equals(isRecycleStr)) { %>
        <!-- 文档管理首页的按钮 -->
        <a class="btn btn-primary" href="<%= ctx %>/doc?action=folder">我的文件夹</a>
        <a class="btn" href="<%= ctx %>/doc?action=export<%=filterQuery%>">导出 Excel</a>
        <a class="btn" href="<%= ctx %>/doc?action=detailList<%=filterQuery%>" target="_blank">查看详情</a>
        <a class="btn" href="<%= ctx %>/doc?action=handover<%=filterQuery%>" target="_blank">打印移交清单</a>
        <a class="btn btn-warning" href="<%= ctx %>/doc?action=list&isRecycle=1">回收站</a>
        <% } else { %>
        <!-- 回收站按钮 -->
        <a class="btn btn-primary" href="<%= ctx %>/doc?action=list">返回文档管理</a>
        <% } %>
    </div>
</div>

<!-- 搜索表单 -->
<div class="card">
    <form class="filters" method="get" action="<%= ctx %>/doc" style="flex-wrap:wrap;">
        <input type="hidden" name="action" value="list">
        <input type="hidden" name="isRecycle" value="<%= isRecycleStr %>">
        <input type="hidden" name="status" value="<%= h(status) %>">

        <%-- 第一行：项目 / 任务 / 类型 / 排序 / 上传人 / 关键词 --%>
        <div style="display:flex; flex-wrap:wrap; gap:10px; width:100%; align-items:flex-end; margin-bottom:10px;">
            <div class="field">
                <label>项目筛选</label><!-- 项目下拉框 -->
                <select name="projectId" onchange="this.form.submit();">
                    <option value="">全部项目</option><!-- 项目筛选的第一项 -->
                    <!--其他公开文档的下拉框按钮，传值public给后端-->
                    <option value="public" <% if ("public".equals(projectId)) { %>selected<% } %>>其他公开文档</option>
                    <% for (int i = 0; i < projects.size(); i++) {
                        Map<String, String> p = projects.get(i); %><!-- 根据权限循环为项目筛选提供选项 -->
                    <option value="<%= p.get("id") %>" <% if (p.get("id").equals(projectId)) { %>selected<% } %>><%= h(p.get("name")) %></option>
                    <% } %>
                </select>
            </div>

            <div class="field">
                <label>任务筛选</label>
                <select name="taskId" onchange="this.form.submit();">
                    <option value="">全部任务</option>
                    <% for (int i = 0; i < searchTasks.size(); i++) {
                        Map<String, String> t = searchTasks.get(i); %><!-- 根据权限循环为任务筛选提供选项 -->
                    <option value="<%= t.get("id") %>" <% if (t.get("id").equals(taskId)) { %>selected<% } %>><%= h(t.get("title")) %></option>
                    <% } %>
                </select>
            </div>

            <div class="field">
                <label>类型</label>
                <select name="ext">
                    <option value="">全部类型</option>
                    <% for (int i = 0; i < exts.length; i++) {
                        String ex = exts[i]; %>
                    <option value="<%= ex %>" <% if (ex.equals(ext)) { %>selected<% } %>><%= ex %></option>
                    <% } %>
                </select>
            </div>

            <div class="field">
                <label>排序</label>
                <select name="orderBy">
                    <option value="id_desc" <% if ("id_desc".equals(orderBy)) { %>selected<% } %>>创建时间降序</option>
                    <option value="time_asc" <% if ("time_asc".equals(orderBy)) { %>selected<% } %>>创建时间升序</option>
                    <option value="name_asc" <% if ("name_asc".equals(orderBy)) { %>selected<% } %>>文件名升序</option>
                    <option value="name_desc" <% if ("name_desc".equals(orderBy)) { %>selected<% } %>>文件名降序</option>
                    <option value="size_desc" <% if ("size_desc".equals(orderBy)) { %>selected<% } %>>大小降序</option>
                    <option value="size_asc" <% if ("size_asc".equals(orderBy)) { %>selected<% } %>>大小升序</option>
                    <option value="ext_asc" <% if ("ext_asc".equals(orderBy)) { %>selected<% } %>>类型升序</option>
                    <option value="ext_desc" <% if ("ext_desc".equals(orderBy)) { %>selected<% } %>>类型降序</option>
                </select>
            </div>

            <div class="field">
                <label>上传人</label>
                <select name="uploaderScope">
                    <option value="" <% if ("".equals(uploaderScope)) { %>selected<% } %>>全部上传人</option>
                    <option value="mine" <% if ("mine".equals(uploaderScope)) { %>selected<% } %>>本人上传的</option>
                    <option value="others" <% if ("others".equals(uploaderScope)) { %>selected<% } %>>非本人上传的</option>
                </select>
            </div>

            <div class="field grow">
                <label>关键词搜索</label>
                <input type="text" name="keyword" value="<%= h(keyword) %>">
            </div>
        </div>

        <%-- 第二行：创建时间起止 + 哈希，最右边 查询/重置/去重 --%>
        <div style="display:flex; flex-wrap:wrap; gap:10px; width:100%; align-items:flex-end;">
            <div class="field">
                <label>创建时间从</label>
                <input type="date" name="dateFrom" value="<%= h(dateFrom) %>">
            </div>

            <div class="field">
                <label>创建时间到</label>
                <input type="date" name="dateTo" value="<%= h(dateTo) %>">
            </div>

            <div class="field">
                <label>哈希</label>
                <input type="text" name="hash" value="<%= h(hash) %>" placeholder="文件SHA-256">
            </div>

            <div class="field" style="margin-left:auto;">
                <label>&nbsp;</label>
                <div class="flex" style="align-items:center;">
                    <!-- 查询按钮，点击后提交GET请求，把选中的条件拼到URL后面。 -->
                    <button class="btn btn-primary" type="submit">查询</button>
                    <!-- 重置按钮，点击后跳转回首页/doc?action=list并清空所有搜索条件 -->
                    <!-- 添加了条件isRecycle=isRecycleStr，修正在回收站点击重置会回到首页的bug -->
                    <a class="btn" href="<%= ctx %>/doc?action=list&isRecycle=<%=isRecycleStr%>">重置</a>
                    <label style="display:inline-flex; align-items:center; margin-left:8px;">
                        <input type="checkbox" name="removeDup" value="1" <% if (removeDup) { %>checked<% } %> style="margin-right:4px;">去重
                    </label>
                </div>
            </div>
        </div>
    </form>
</div>

<!-- 按类型统计数量与总容量（随筛选结果变化，非回收站显示） -->
<% if (!"1".equals(isRecycleStr)) { %>
<div class="card">
    <h3>按类型统计</h3>
    <% if (extStats.isEmpty()) { %>
    <div class="empty" style="text-align:center; padding:20px;">暂无数据</div>
    <% } else { %>
    <table class="grid">
        <thead>
        <tr><th>类型</th><th>数量</th><th>总容量</th></tr>
        </thead>
        <tbody>
        <% for (int i = 0; i < extStats.size(); i++) {
            Map<String, String> es = extStats.get(i);
            long totalSize = 0; try { totalSize = Long.parseLong(es.get("total_size")); } catch (Exception e) {}
            String sizeStr = "";
            if (totalSize > 1024 * 1024) {
                sizeStr = String.format("%.1f MB", totalSize / (1024.0 * 1024.0));
            } else {
                sizeStr = String.format("%.1f KB", totalSize / 1024.0);
            }
        %>
        <tr>
            <td><%= h(es.get("ext")) %></td>
            <td><%= h(es.get("cnt")) %></td>
            <td><%= sizeStr %></td>
        </tr>
        <% } %>
        <%
            String totalSizeStr = "";
            if (statTotalSize > 1024 * 1024) {
                totalSizeStr = String.format("%.1f MB", statTotalSize / (1024.0 * 1024.0));
            } else {
                totalSizeStr = String.format("%.1f KB", statTotalSize / 1024.0);
            }
        %>
        <tr style="font-weight:bold; background:#f8f9fa;">
            <td>合计</td>
            <td><%= statTotalCnt %></td>
            <td><%= totalSizeStr %></td>
        </tr>
        </tbody>
    </table>
    <% } %>
    <div style="margin-top:12px; line-height:1.8;">
        重复率：<b><%= dupRate %>%</b>（重复文件数 <%= dupFiles %> / 总文件数 <%= statTotalCnt %>）<br>
        Top3 重复哈希：
        <% if (topHashes.isEmpty()) { %>
        <span style="color:#999;">无</span>
        <% } else { %>
        <% for (int i = 0; i < topHashes.size(); i++) { %>
        <code style="background:#f1f3f5; padding:2px 4px; margin-right:6px;"><%= h(topHashes.get(i)) %></code>
        <% } %>
        <% } %>
    </div>
</div>
<% } %>

<!-- 上传文档 / 批量导入 同一卡片 -->
<% if (!projects.isEmpty() && !isViewer && !"1".equals(isRecycleStr)) { %><!-- 不是游客且有项目且在首页(不在回收站) -->
<div class="card">
    <h3>上传文档</h3>
    <form class="flex" method="post" action="<%= ctx %>/doc?action=upload" enctype="multipart/form-data" style="flex-wrap: wrap; gap: 10px;">
        <div class="field" style="min-width:180px">
            <label>所属项目 *</label><!-- 文档必须背靠一个上传者参与的项目，必选 -->
            <!-- 根据已选中的项目ID刷新页面(包括下拉框的选项回显、关联任务下拉框选择范围) -->
            <select name="projectId" onchange="location.href='<%= ctx %>/doc?action=list&projectId=<%=projectId%>&uploadProjectId=' + this.value;">
                <% for (int i = 0; i < projects.size(); i++) {//循环所有项目以生成可选项
                    Map<String, String> p = projects.get(i); %>
                <option value="<%= p.get("id") %>" <% if (p.get("id").equals(uploadProjectId)) { %>selected<% } %>><%= h(p.get("name")) %></option>
                <% } %>
            </select>
        </div>

        <div class="field" style="min-width:150px">
            <label>关联任务</label><!-- 文档可以关联一个上传者选择背靠的项目中参与的一个任务 -->
            <!-- 根据已选中的任务ID刷新页面(包括下拉框的选项回显、指定人员下拉框选择范围) -->
            <select name="taskId" onchange="location.href='<%= ctx %>/doc?action=list&projectId=<%=projectId%>&uploadProjectId=<%=uploadProjectId%>&uploadTaskId=' + this.value;">
                <option value="">不关联</option><!-- 也可以不关联 -->
                <% for (int i = 0; i < uploadTasks.size(); i++) {
                    Map<String, String> t = uploadTasks.get(i); %>
                <option value="<%= t.get("id") %>" <% if (t.get("id").equals(uploadTaskId)) { %>selected<% } %>><%= h(t.get("title")) %></option>
                <% } %>
            </select>
        </div>

        <div class="field">
            <label>可见范围</label>
            <!-- 根据已选中可见范围刷新页面(如果是PRIVATE则需要“仅指定人员”的下拉框) -->
            <!-- 选中PRIVATE时将id="userSelectDiv"的div下拉框显示出来，否则隐藏 -->
            <select name="visibility" id="visSelect" onchange="if (this.value == 'PRIVATE') { document.getElementById('userSelectDiv').style.display = 'block'; } else { document.getElementById('userSelectDiv').style.display = 'none'; }">
                <option value="PROJECT">项目成员</option>
                <option value="PUBLIC">公开</option>
                <option value="PRIVATE">仅指定人员</option>
            </select>
        </div>

        <div class="field" id="userSelectDiv" style="display:none;">
            <label>指定人员(多选)</label><!-- 根据文档背靠的项目和关联的任务，即使由上传者指定人员可查看，指定人员也必须是文档的项目/任务参与者 -->
            <select name="allowedUsers" multiple style="height:60px; width:150px;">

                <!-- 循环根据项目和任务查人员，生成选项 -->
                <% for (int i = 0; i < uploadMembers.size(); i++) {
                    Map<String, String> m = uploadMembers.get(i); %>
                <option value="<%= m.get("id") %>"><%= h(m.get("user_name")) %></option>
                <% } %>
            </select>
        </div>

        <div class="field grow" style="min-width:150px">
            <label>文件 *</label>
            <input type="file" name="file" required>
        </div>

        <div class="field grow">
            <label>说明</label>
            <input type="text" name="description">
        </div>

        <div class="field">
            <label>标签</label>
            <input type="text" name="tags">
        </div>

        <div class="field" style="width:110px">
            <label>&nbsp;</label>
            <button class="btn btn-primary" type="submit">上传</button>
        </div>
    </form>

    <hr style="margin:16px 0; border:none; border-top:1px dashed #ddd;">

    <h3>批量导入文档清单（CSV）</h3>
    <form method="post" action="<%= ctx %>/doc?action=import" enctype="multipart/form-data" class="flex" style="align-items:center; gap:10px;">
        <input type="file" name="file" accept=".csv" required>
        <button class="btn btn-primary" type="submit">导入</button>
    </form>
</div>
<% } %>

<!-- 文档管理首页筛选搜索出的文档列表 -->
<div class="card">
    <% if (!"1".equals(isRecycleStr) && !rows.isEmpty()) { %>
    <div style="margin-bottom: 10px;">
        <button class="btn btn-primary" onclick="batchDownload()">打包下载选中文件</button>
    </div>
    <% } %>

    <table class="grid">
        <thead>
        <tr>
            <% if (!"1".equals(isRecycleStr)) { %><!-- 文档管理首页 -->
            <th style="width:40px;"><input type="checkbox" onclick="checkAll(this)"></th><!-- 全选 -->
            <% } %>
            <th>文件名</th>
            <th>版本号</th>
            <th>说明</th><th>标签</th><th>密级</th><th>项目</th><th>大小</th><th>上传人</th><th>操作</th>
        </tr>
        </thead>
        <tbody>
        <% for (int i = 0; i < rows.size(); i++) {//循环遍历所有文档
            Map<String, String> r = rows.get(i);
            long size = 0; //把文件大小转为数字
            try { size = Long.parseLong(r.get("size")); } catch (Exception e) { }

            String sizeStr = "";
            if (size > 1024 * 1024) {
                sizeStr = String.format("%.1f MB", size / (1024.0 * 1024.0));
            } else {
                sizeStr = String.format("%.1f KB", size / 1024.0);
            }
            String vis = r.get("visibility");
            String permNames = r.get("perm_names");
            if (permNames == null) permNames = "";
            String visStr = "项目成员可见";
            if ("PUBLIC".equals(vis)) visStr = "公开";
            else if ("PRIVATE".equals(vis)) {
                visStr = "仅指定人员";
                if (!permNames.isEmpty()) visStr += "（" + permNames + "）";
                else visStr += "（无）";
            }
        %>
        <tr>
            <% if (!"1".equals(isRecycleStr)) { %>
            <td><input type="checkbox" name="docId" value="<%= r.get("id") %>"></td>
            <% } %>
            <td><%= h(r.get("name")) %></td>
            <td>v<%= r.get("version") %></td>
            <td><%= h(r.get("description")) %></td>
            <td><%= h(r.get("tags")) %></td>
            <td><%= h(visStr) %></td>
            <td><%= h(r.get("project_name")) %></td>
            <td><%= sizeStr %></td>
            <td><%= h(r.get("uploader")) %></td>
            <td class="ops">
                <% if ("1".equals(isRecycleStr)) {//如果在回收站 %>
                <form method="post" action="<%= ctx %>/doc?action=restore&id=<%= r.get("id") %>" style="display:inline">
                    <button class="btn btn-sm btn-success" type="submit">恢复</button>
                </form>
                <form method="post" action="<%= ctx %>/doc?action=forceDelete&id=<%= r.get("id") %>" style="display:inline" onsubmit="return confirm('彻底删除后不可恢复，确定？')">
                    <button class="btn btn-sm btn-danger" type="submit">彻底删除</button>
                </form>
                <% } else { %>
                <a class="btn btn-sm" href="<%= ctx %>/doc?action=preview&id=<%= r.get("id") %>" target="_blank">预览</a>
                <a class="btn btn-sm" href="<%= ctx %>/doc?action=download&id=<%= r.get("id") %>">下载</a>
                <a class="btn btn-sm" href="<%= ctx %>/doc?action=history&id=<%= r.get("id") %>">历史版本</a>
                <button class="btn btn-sm" onclick="editDoc('<%= r.get("id") %>', '<%= h(r.get("name")).replace("'","\\'") %>', '<%= h(r.get("description")).replace("'","\\'") %>', '<%= h(r.get("tags")).replace("'","\\'") %>', '<%= vis %>', '<%= r.get("project_id") %>', '<%= r.get("uploader_id") %>')">编辑</button>
                <form method="post" action="<%= ctx %>/doc?action=delete&id=<%= r.get("id") %>" style="display:inline" onsubmit="return confirm('确认移入回收站？')">
                    <button class="btn btn-sm btn-danger" type="submit">删除</button>
                </form>
                <% } %>
            </td>
        </tr>
        <% } %>
        </tbody>
    </table>

    <!-- 分页条 -->
    <div style="display:flex; justify-content:space-between; align-items:center; margin-top:12px;">
        <div style="color:#666;">共 <b><%= totalCount %></b> 条，第 <b><%= curPage %></b> / <b><%= totalPages %></b> 页（每页 200 条）</div>
        <div class="flex">
            <% if (curPage > 1) { %>
            <a class="btn btn-sm" href="<%= ctx %>/doc?action=list&isRecycle=<%= isRecycleStr %>&page=1<%= filterQuery %>">首页</a>
            <a class="btn btn-sm" href="<%= ctx %>/doc?action=list&isRecycle=<%= isRecycleStr %>&page=<%= curPage - 1 %><%= filterQuery %>">上一页</a>
            <% } %>
            <% if (curPage < totalPages) { %>
            <a class="btn btn-sm" href="<%= ctx %>/doc?action=list&isRecycle=<%= isRecycleStr %>&page=<%= curPage + 1 %><%= filterQuery %>">下一页</a>
            <a class="btn btn-sm" href="<%= ctx %>/doc?action=list&isRecycle=<%= isRecycleStr %>&page=<%= totalPages %><%= filterQuery %>">末页</a>
            <% } %>
        </div>
    </div>
</div>

<!-- 将修改后的数据POST到后端，可能有新文档ID、新文件名、新说明、新标签和新密级 -->
<form id="editForm" method="post" action="<%= ctx %>/doc?action=updateInfo" style="display:none;">
    <input type="hidden" name="id" id="editId"><input type="hidden" name="name" id="editName">
    <input type="hidden" name="description" id="editDesc"><input type="hidden" name="tags" id="editTags">
    <input type="hidden" name="visibility" id="editVisibility">
    <div id="allowedHiddenBox"></div>
</form>

<!-- 编辑模态框 -->
<div id="editModal" style="display:none; position:fixed; left:0; top:0; width:100%; height:100%; background:rgba(0,0,0,0.5); z-index:9999;">
    <div style="position:relative; margin:80px auto; background:#fff; width:520px; padding:20px; border-radius:8px;">
        <h3 style="margin-top:0;">编辑文档</h3>
        <div style="margin-bottom:10px;">
            <label>文件名：</label>
            <input type="text" id="mName" style="width:100%;">
        </div>
        <div style="margin-bottom:10px;">
            <label>说明：</label>
            <input type="text" id="mDesc" style="width:100%;">
        </div>
        <div style="margin-bottom:10px;">
            <label>标签：</label>
            <input type="text" id="mTags" style="width:100%;">
        </div>
        <div style="margin-bottom:15px;">
            <label>密级：</label>
            <select id="mVis" onchange="toggleAllowedBox()" style="width:100%;">
                <option value="PROJECT">项目成员可见</option>
                <option value="PUBLIC">公开</option>
                <option value="PRIVATE">仅指定人员</option>
            </select>
        </div>
        <div id="allowedBox" style="margin-bottom:15px; display:none;">
            <label>指定人员(多选)：</label>
            <select id="allowedSelect" multiple style="width:100%; height:120px;">
            </select>
        </div>
        <div style="text-align:right;">
            <button class="btn" type="button" onclick="document.getElementById('editModal').style.display='none';">取消</button>
            <button class="btn btn-primary" type="button" onclick="submitEdit()">保存</button>
        </div>
    </div>
</div>

<script>
    //全选框功能实现
    function checkAll(obj) { var bs = document.getElementsByName("docId"); for (var i=0; i<bs.length; i++) bs[i].checked = obj.checked; }
    //处理批量打包下载zip请求：将要一起下载的文档的ID拼起来提交给后端方便后端执行
    function batchDownload() {
        var bs = document.getElementsByName("docId"), ids = "";
        for (var i=0; i<bs.length; i++) { if (bs[i].checked) { if (ids!="") ids += ","; ids += bs[i].value; } }
        if (ids == "") { alert("请勾选要下载的文档！"); return; }
        window.location.href = "<%= ctx %>/doc?action=downloadZip&ids=" + ids;
    }

    // 编辑模态框：选择 PRIVATE 时显示指定人员多选
    function toggleAllowedBox() {
        var vis = document.getElementById("mVis").value;
        if (vis === "PRIVATE") {
            document.getElementById("allowedBox").style.display = "block";
        } else {
            document.getElementById("allowedBox").style.display = "none";
        }
    }
    //在项目成员之间选择可见的指定人员
    function fillAllowedSelect(projectId, selectedIds, excludeUid) {
        var sel = document.getElementById("allowedSelect");
        sel.innerHTML = "";
        var url = '<%= ctx %>/doc?action=projectMembers&projectId=' + encodeURIComponent(projectId);
        if (excludeUid) url += '&excludeUid=' + encodeURIComponent(excludeUid);
        fetch(url)
            .then(function(r) { return r.json(); })
            .then(function(list) {
                for (var i = 0; i < list.length; i++) {
                    var opt = document.createElement("option");
                    opt.value = list[i].id;
                    opt.text = list[i].name;
                    if (selectedIds.indexOf(list[i].id) >= 0) opt.selected = true;
                    sel.appendChild(opt);
                }
            });
    }

    function editDoc(id, name, desc, tags, visibility, projectId, excludeUid) {
        document.getElementById("editId").value = id;
        document.getElementById("mName").value = name;
        document.getElementById("mDesc").value = desc;
        document.getElementById("mTags").value = tags;
        document.getElementById("mVis").value = visibility;
        toggleAllowedBox();
        if (visibility === "PRIVATE") {
            fetch('<%= ctx %>/doc?action=permissionNames&id=' + id)
                .then(function(r) { return r.json(); })
                .then(function(list) {
                    var ids = [];
                    for (var i = 0; i < list.length; i++) ids.push(list[i].id);
                    fillAllowedSelect(projectId, ids, excludeUid);
                });
        } else {
            fillAllowedSelect(projectId, [], excludeUid);
        }
        document.getElementById("editModal").style.display = "block";
    }

    function submitEdit() {
        document.getElementById("editName").value = document.getElementById("mName").value;
        document.getElementById("editDesc").value = document.getElementById("mDesc").value;
        document.getElementById("editTags").value = document.getElementById("mTags").value;
        var vis = document.getElementById("mVis").value;
        document.getElementById("editVisibility").value = vis;
        var box = document.getElementById("allowedHiddenBox");
        box.innerHTML = "";
        if (vis === "PRIVATE") {
            var sel = document.getElementById("allowedSelect");
            for (var i = 0; i < sel.options.length; i++) {
                if (sel.options[i].selected) {
                    var inp = document.createElement("input");
                    inp.type = "hidden";
                    inp.name = "allowedUsers";
                    inp.value = sel.options[i].value;
                    box.appendChild(inp);
                }
            }
        }
        document.getElementById("editForm").submit();
    }
</script>
<%@ include file="/WEB-INF/inc/foot.jspf" %>