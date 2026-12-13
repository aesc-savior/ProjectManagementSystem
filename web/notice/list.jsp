<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,java.util.*" %>
<% String pageTitle = "通知公告"; String active = "notice"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%!
    private String q(String v) {
        try {
            return java.net.URLEncoder.encode(v == null ? "" : v, "UTF-8");
        } catch (Exception e) {
            return "";
        }
    }

    private String stateBadge(String s) {
        if ("EXPIRED".equals(s)) return "badge badge-pending";
        if ("DELETED".equals(s)) return "badge badge-destroyed";
        return "badge badge-approved";
    }
%>
<%
    List<Map<String, String>> rows = (List<Map<String, String>>) request.getAttribute("rows");
    if (rows == null) rows = new ArrayList<Map<String, String>>();
    List<Map<String, String>> projects =
            (List<Map<String, String>>) request.getAttribute("projects");
    if (projects == null) projects = new ArrayList<Map<String, String>>();
    Set<String> canEditIds = (Set<String>) request.getAttribute("canEditIds");
    if (canEditIds == null) canEditIds = new HashSet<String>();

    long total = request.getAttribute("total") == null ? 0L
            : ((Number) request.getAttribute("total")).longValue();
    int pageNo = request.getAttribute("page") == null ? 1
            : ((Number) request.getAttribute("page")).intValue();
    int pages = request.getAttribute("pages") == null ? 1
            : ((Number) request.getAttribute("pages")).intValue();
    if (pages < 1) pages = 1;

    String fKeyword = (String) request.getAttribute("fKeyword");
    String fProjectId = (String) request.getAttribute("fProjectId");
    String fScope = (String) request.getAttribute("fScope");
    String fStatus = (String) request.getAttribute("fStatus");
    String fFrom = (String) request.getAttribute("fFrom");
    String fTo = (String) request.getAttribute("fTo");
    String fSort = (String) request.getAttribute("fSort");
    if (fKeyword == null) fKeyword = "";
    if (fProjectId == null) fProjectId = "";
    if (fScope == null) fScope = "";
    if (fStatus == null) fStatus = "";
    if (fFrom == null) fFrom = "";
    if (fTo == null) fTo = "";
    if (fSort == null) fSort = "";

    String qs = "&keyword=" + q(fKeyword) + "&projectId=" + q(fProjectId)            + "&scope=" + q(fScope) + "&status=" + q(fStatus)
            + "&from=" + q(fFrom) + "&to=" + q(fTo) + "&sort=" + q(fSort);
%>
<div class="page-title">
    <div>
        <h2>通知公告</h2>
        <div class="sub">共 <b><%= total %></b> 条；发布后需成员签收，签收情况可在列表中查看。</div>
    </div>
    <div class="flex">
        <a class="btn" href="<%= ctx %>/notice?action=export<%= qs %>">导出 Excel</a>
        <% if (isPm) { %>
        <a class="btn" href="<%= ctx %>/notice?action=stat">统计</a>
        <a class="btn btn-primary" href="<%= ctx %>/notice?action=addForm">+ 发布公告</a>
        <% } %>
    </div>
</div>

<div class="card">
    <form class="filters" method="get" action="<%= ctx %>/notice">
        <input type="hidden" name="action" value="list">
        <div class="field grow">
            <label>标题关键词</label>
            <input type="text" name="keyword" value="<%= h(fKeyword) %>" placeholder="公告标题">
        </div>
        <div class="field" style="width:140px">
            <label>可见范围</label>
            <select name="scope">
                <option value="">全部</option>
                <option value="ALL" <%= "ALL".equals(fScope) ? "selected" : "" %>>全员</option>
                <option value="PROJECT" <%= "PROJECT".equals(fScope) ? "selected" : "" %>>指定项目</option>
                <option value="USERS" <%= "USERS".equals(fScope) ? "selected" : "" %>>指定人员</option>
            </select>
        </div>
        <div class="field" style="width:200px">
            <label>项目</label>
            <select name="projectId">
                <option value="">全部</option>
                <% for (Map<String, String> p : projects) { %>
                <option value="<%= p.get("id") %>"
                        <%= p.get("id").equals(fProjectId) ? "selected" : "" %>>
                    <%= h(p.get("name")) %>
                </option>
                <% } %>
            </select>
        </div>
        <div class="field" style="width:120px">
            <label>状态</label>
            <select name="status">
                <option value="">全部</option>
                <option value="VALID" <%= "VALID".equals(fStatus) ? "selected" : "" %>>有效</option>
                <option value="EXPIRED" <%= "EXPIRED".equals(fStatus) ? "selected" : "" %>>已过期</option>
                <% if (isAdmin) { %>
                <option value="DELETED" <%= "DELETED".equals(fStatus) ? "selected" : "" %>>已删除</option>
                <% } %>
            </select>
        </div>
        <div class="field" style="width:150px">
            <label>发布起始</label>
            <input type="date" name="from" value="<%= h(fFrom) %>">
        </div>
        <div class="field" style="width:150px">
            <label>发布截止</label>
            <input type="date" name="to" value="<%= h(fTo) %>">
        </div>
        <div class="field" style="width:160px">
            <label>排序</label>
            <select name="sort">
                <option value="time_desc" <%= "time_desc".equals(fSort) ? "selected" : "" %>>发布时间 新→旧</option>
                <option value="time_asc" <%= "time_asc".equals(fSort) ? "selected" : "" %>>发布时间 旧→新</option>
                <option value="title_asc" <%= "title_asc".equals(fSort) ? "selected" : "" %>>标题 A→Z</option>
            </select>
        </div>
        <div class="field" style="width:100px">
            <label>&nbsp;</label>
            <button class="btn btn-primary" type="submit">查询</button>
        </div>
        <div class="field" style="width:70px">
            <label>&nbsp;</label>
            <a class="btn" href="<%= ctx %>/notice?action=list">重置</a>
        </div>
    </form>
</div>

<div class="card">
    <% if (rows.isEmpty()) { %>
    <div class="empty">没有符合条件的公告。</div>
    <% } else { %>
    <table class="grid">
        <thead>
        <tr>
            <th>标题</th>
            <th>类型</th>
            <th>范围</th>
            <th>发布人</th>
            <th>发布时间</th>
            <th>有效期至</th>
            <th>状态</th>
            <th>签收</th>
            <th>操作</th>
        </tr>
        </thead>
        <tbody>
        <% for (Map<String, String> r : rows) {
            String state = r.get("state");
            boolean signed = !"0".equals(r.get("signed"));
            boolean deleted = "DELETED".equals(state);
            boolean valid = "VALID".equals(state);
            boolean rowEditable = canEditIds.contains(r.get("id"));
        %>
        <tr>
            <td>
                <% if (deleted) { %>
                <%= h(r.get("title")) %>
                <% } else { %>
                <a href="<%= ctx %>/notice?action=view&id=<%= r.get("id") %>"><%= h(r.get("title")) %></a>
                <% } %>
            </td>
            <td><%= h(NoticeDao.typeText(r.get("notice_type"))) %></td>
            <td><%= h(NoticeDao.scopeText(r.get("scope"), r.get("project_name"))) %></td>
            <td><%= h(r.get("publisher")) %></td>
            <td class="nowrap"><%= h(r.get("create_time")) %></td>
            <td class="nowrap"><%= r.get("expire_time").isEmpty() ? "长期有效" : h(r.get("expire_time")) %></td>
            <td><span class="<%= stateBadge(state) %>"><%= NoticeDao.stateText(state) %></span></td>
            <td>
                <%= signed ? "已签收" : "未签收" %>
                <span class="hint">（<%= h(r.get("read_count")) %> 人）</span>
            </td>
            <td class="ops">
                <% if (!deleted) { %>
                <a class="btn btn-sm" href="<%= ctx %>/notice?action=view&id=<%= r.get("id") %>">查看</a>
                <a class="btn btn-sm" href="<%= ctx %>/notice?action=print&id=<%= r.get("id") %>"
                   target="_blank">打印</a>
                <% if (rowEditable) { %>
                <a class="btn btn-sm" href="<%= ctx %>/notice?action=unsigned&id=<%= r.get("id") %>">名单</a>
                <a class="btn btn-sm" href="<%= ctx %>/notice?action=editForm&id=<%= r.get("id") %>">编辑</a>
                <form method="post" action="<%= ctx %>/notice?action=delete&id=<%= r.get("id") %>"
                      style="display:inline" onsubmit="return confirm('删除后前台不再展示，管理员仍可查。确认删除？')">
                    <button class="btn btn-sm btn-danger" type="submit">删除</button>
                </form>
                <% } %>
                <% if (!signed && valid) { %>
                <form method="post" action="<%= ctx %>/notice?action=sign&id=<%= r.get("id") %>" style="display:inline">
                    <button class="btn btn-sm btn-primary" type="submit">签收</button>
                </form>
                <% } %>
                <% } %>
            </td>
        </tr>
        <% } %>
        </tbody>
    </table>

    <% if (pages > 1) { %>
    <div class="pager">
        <span class="info">第 <%= pageNo %> / <%= pages %> 页，共 <%= total %> 条</span>
        <% if (pageNo > 1) { %>
        <a href="<%= ctx %>/notice?action=list&page=<%= pageNo - 1 %><%= qs %>">上一页</a>
        <% } %>
        <% for (int p = Math.max(1, pageNo - 2); p <= Math.min(pages, pageNo + 2); p++) { %>
        <% if (p == pageNo) { %><span class="cur"><%= p %></span><% } else { %>
        <a href="<%= ctx %>/notice?action=list&page=<%= p %><%= qs %>"><%= p %></a><% } %>
        <% } %>
        <% if (pageNo < pages) { %>
        <a href="<%= ctx %>/notice?action=list&page=<%= pageNo + 1 %><%= qs %>">下一页</a>
        <% } %>
    </div>
    <% } %>
    <% } %>
</div>
<%@ include file="/WEB-INF/inc/foot.jspf" %>
