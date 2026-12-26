<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,java.util.*" %>
<% String pageTitle = "缺陷管理"; String active = "defect"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%
    List<Map<String, String>> rows = (List<Map<String, String>>) request.getAttribute("rows");
    if (rows == null) rows = new ArrayList<Map<String, String>>();
    List<Map<String, String>> projects =
            (List<Map<String, String>>) request.getAttribute("projects");
    if (projects == null) projects = new ArrayList<Map<String, String>>();

    long total = request.getAttribute("total") == null ? 0L
            : ((Number) request.getAttribute("total")).longValue();
    int pageNo = request.getAttribute("page") == null ? 1
            : ((Number) request.getAttribute("page")).intValue();
    int pages = request.getAttribute("pages") == null ? 1
            : ((Number) request.getAttribute("pages")).intValue();
    if (pages < 1) pages = 1;

    String fProjectId = (String) request.getAttribute("fProjectId");
    String fStatus = (String) request.getAttribute("fStatus");
    String fSeverity = (String) request.getAttribute("fSeverity");
    String fKeyword = (String) request.getAttribute("fKeyword");
    if (fProjectId == null) fProjectId = "";
    if (fStatus == null) fStatus = "";
    if (fSeverity == null) fSeverity = "";
    if (fKeyword == null) fKeyword = "";

    String qs = "&projectId=" + fProjectId + "&status=" + fStatus
            + "&severity=" + fSeverity + "&keyword=" + fKeyword;
%>
<div class="page-title">
    <div>
        <h2>缺陷管理</h2>
        <div class="sub">共 <b><%= total %></b> 个缺陷单</div>
    </div>
    <div class="flex">
        <% if (!isViewer) { %>
        <a class="btn btn-primary" href="<%= ctx %>/defect?action=addForm">+ 新建缺陷单</a>
        <% } %>
    </div>
</div>

<form class="filters" method="get" action="<%= ctx %>/defect">
    <input type="hidden" name="action" value="list">
    <div class="field">
        <label>项目</label>
        <select name="projectId">
            <option value="">全部</option>
            <% for (Map<String, String> p : projects) { %>
            <option value="<%= p.get("id") %>" <%= p.get("id").equals(fProjectId) ? "selected" : "" %>>
                <%= h(p.get("name")) %>
            </option>
            <% } %>
        </select>
    </div>
    <div class="field">
        <label>状态</label>
        <select name="status">
            <option value="">全部</option>
            <option value="OPEN" <%= "OPEN".equals(fStatus) ? "selected" : "" %>>待处理</option>
            <option value="IN_PROGRESS" <%= "IN_PROGRESS".equals(fStatus) ? "selected" : "" %>>处理中</option>
            <option value="FIXED" <%= "FIXED".equals(fStatus) ? "selected" : "" %>>已修复</option>
            <option value="VERIFIED" <%= "VERIFIED".equals(fStatus) ? "selected" : "" %>>已验证</option>
            <option value="CLOSED" <%= "CLOSED".equals(fStatus) ? "selected" : "" %>>已关闭</option>
            <option value="REJECTED" <%= "REJECTED".equals(fStatus) ? "selected" : "" %>>已驳回</option>
        </select>
    </div>
    <div class="field">
        <label>严重程度</label>
        <select name="severity">
            <option value="">全部</option>
            <option value="CRITICAL" <%= "CRITICAL".equals(fSeverity) ? "selected" : "" %>>致命</option>
            <option value="HIGH" <%= "HIGH".equals(fSeverity) ? "selected" : "" %>>严重</option>
            <option value="MEDIUM" <%= "MEDIUM".equals(fSeverity) ? "selected" : "" %>>一般</option>
            <option value="LOW" <%= "LOW".equals(fSeverity) ? "selected" : "" %>>轻微</option>
        </select>
    </div>
    <div class="field grow">
        <label>关键词</label>
        <input type="text" name="keyword" value="<%= h(fKeyword) %>" placeholder="标题/描述/复现步骤">
    </div>
    <button class="btn btn-primary" type="submit">查询</button>
    <a class="btn" href="<%= ctx %>/defect?action=list">重置</a>
</form>

<table class="grid">
    <thead>
    <tr>
        <th>标题</th>
        <th>项目</th>
        <th>严重程度</th>
        <th>状态</th>
        <th>负责人</th>
        <th>提交人</th>
        <th>提交时间</th>
        <th>操作</th>
    </tr>
    </thead>
    <tbody>
    <% if (rows.isEmpty()) { %>
    <tr><td colspan="8" class="empty">暂无缺陷单</td></tr>
    <% } %>
    <% for (Map<String, String> d : rows) { %>
    <tr>
        <td><a href="<%= ctx %>/defect?action=view&id=<%= d.get("id") %>"><%= h(d.get("title")) %></a></td>
        <td><%= h(d.get("project_name")) %></td>
        <td><%= h(DefectDao.severityText(d.get("severity"))) %></td>
        <td><%= h(DefectDao.statusText(d.get("status"))) %></td>
        <td><%= h(d.get("assignee")) %></td>
        <td><%= h(d.get("creator")) %></td>
        <td><%= h(d.get("create_time")) %></td>
        <td>
            <a class="btn btn-sm" href="<%= ctx %>/defect?action=view&id=<%= d.get("id") %>">详情</a>
            <% if (!isViewer) { %>
            <a class="btn btn-sm" href="<%= ctx %>/defect?action=editForm&id=<%= d.get("id") %>">编辑</a>
            <% } %>
        </td>
    </tr>
    <% } %>
    </tbody>
</table>

<div class="pager">
    <% if (pageNo > 1) { %>
    <a class="btn btn-sm" href="<%= ctx %>/defect?action=list<%= qs %>&page=<%= pageNo - 1 %>">上一页</a>
    <% } %>
    <span class="muted">第 <%= pageNo %> / <%= pages %> 页</span>
    <% if (pageNo < pages) { %>
    <a class="btn btn-sm" href="<%= ctx %>/defect?action=list<%= qs %>&page=<%= pageNo + 1 %>">下一页</a>
    <% } %>
</div>

<%@ include file="/WEB-INF/inc/foot.jspf" %>