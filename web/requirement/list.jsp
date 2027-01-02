<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="java.util.*" %>
<% String pageTitle = "需求管理"; String active = "requirement"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%
    List<Map<String, String>> rows = (List<Map<String, String>>) request.getAttribute("rows");
    if (rows == null) rows = new ArrayList<Map<String, String>>();
    List<Map<String, String>> projects = (List<Map<String, String>>) request.getAttribute("projects");
    if (projects == null) projects = new ArrayList<Map<String, String>>();
    String fKeyword = (String) request.getAttribute("fKeyword");
    String fProjectId = (String) request.getAttribute("fProjectId");
    String fPriority = (String) request.getAttribute("fPriority");
    String fStatus = (String) request.getAttribute("fStatus");
    String fSort = (String) request.getAttribute("fSort");
    if (fKeyword == null) fKeyword = "";
    if (fProjectId == null) fProjectId = "";
    if (fPriority == null) fPriority = "";
    if (fStatus == null) fStatus = "";
    if (fSort == null) fSort = "";
    String qs = "&keyword=" + java.net.URLEncoder.encode(fKeyword, "UTF-8")
            + "&projectId=" + java.net.URLEncoder.encode(fProjectId, "UTF-8")
            + "&priority=" + fPriority + "&status=" + fStatus + "&sort=" + fSort;
%>
<div class="page-title">
    <div>
        <h2>需求管理</h2>
        <div class="sub">共 <b><%= rows.size() %></b> 条需求；支持按项目/优先级/状态查询与排序，变更记录在详情页。</div>
    </div>
    <div class="flex">
        <a class="btn btn-primary" href="<%= ctx %>/requirement?action=addForm">+ 新增需求</a>
        <a class="btn" href="<%= ctx %>/requirement?action=importForm">导入需求</a>
        <a class="btn" href="<%= ctx %>/requirement?action=export<%= qs %>">导出需求矩阵</a>
        <a class="btn" href="<%= ctx %>/requirement?action=stat">按状态与优先级统计</a>
    </div>
</div>

<div class="card">
    <form class="filters" method="get" action="<%= ctx %>/requirement">
        <input type="hidden" name="action" value="list">
        <div class="field grow">
            <label>关键词（标题 / 编号）</label>
            <input type="text" name="keyword" value="<%= h(fKeyword) %>" placeholder="例如 首页">
        </div>
        <div class="field">
            <label>项目</label>
            <select name="projectId">
                <option value="">全部</option>
                <% for (Map<String, String> p : projects) { %>
                <option value="<%= p.get("id") %>" <%= p.get("id").equals(fProjectId) ? "selected" : "" %>>
                    <%= h(p.get("project_no")) %> <%= h(p.get("name")) %>
                </option>
                <% } %>
            </select>
        </div>
        <div class="field">
            <label>优先级</label>
            <select name="priority">
                <option value="">全部</option>
                <option value="HIGH" <%= "HIGH".equals(fPriority) ? "selected" : "" %>>高</option>
                <option value="MID" <%= "MID".equals(fPriority) ? "selected" : "" %>>中</option>
                <option value="LOW" <%= "LOW".equals(fPriority) ? "selected" : "" %>>低</option>
            </select>
        </div>
        <div class="field">
            <label>状态</label>
            <select name="status">
                <option value="">全部</option>
                <option value="DRAFT" <%= "DRAFT".equals(fStatus) ? "selected" : "" %>>草稿</option>
                <option value="REVIEWING" <%= "REVIEWING".equals(fStatus) ? "selected" : "" %>>评审中</option>
                <option value="APPROVED" <%= "APPROVED".equals(fStatus) ? "selected" : "" %>>已批准</option>
                <option value="REJECTED" <%= "REJECTED".equals(fStatus) ? "selected" : "" %>>已拒绝</option>
                <option value="IMPLEMENTED" <%= "IMPLEMENTED".equals(fStatus) ? "selected" : "" %>>已实现</option>
                <option value="REVOKED" <%= "REVOKED".equals(fStatus) ? "selected" : "" %>>已撤销</option>
            </select>
        </div>
        <div class="field">
            <label>排序</label>
            <select name="sort">
                <option value="" <%= fSort.isEmpty() ? "selected" : "" %>>优先级 + 提出日期</option>
                <option value="date" <%= "date".equals(fSort) ? "selected" : "" %>>提出日期最新</option>
                <option value="new" <%= "new".equals(fSort) ? "selected" : "" %>>最新创建</option>
            </select>
        </div>
        <div class="field" style="width:100px">
            <label>&nbsp;</label>
            <button class="btn btn-primary" type="submit">查询</button>
        </div>
    </form>
</div>

<div class="card">
    <% if (rows.isEmpty()) { %>
    <div class="empty">暂无需求条目。</div>
    <% } else { %>
    <table class="grid">
        <thead>
        <tr><th>编号</th><th>项目</th><th>需求标题</th><th>优先级</th><th>状态</th><th>提出人</th><th>提出日期</th><th>操作</th></tr>
        </thead>
        <tbody>
        <% for (Map<String, String> r : rows) {
            String st = r.get("status");
            String badge = "APPROVED".equals(st) || "IMPLEMENTED".equals(st) ? "badge-approved"
                    : ("REJECTED".equals(st) ? "badge-rejected"
                    : ("REVOKED".equals(st) ? "badge-disabled" : "badge-pending"));
        %>
        <tr>
            <td class="nowrap"><%= h(r.get("req_no")) %></td>
            <td><%= h(r.get("project_no")) %> <%= h(r.get("project_name")) %></td>
            <td><a href="<%= ctx %>/requirement?action=view&id=<%= r.get("id") %>"><%= h(r.get("title")) %></a></td>
            <td><%= h(pm.dao.RequirementDao.priorityText(r.get("priority"))) %></td>
            <td><span class="badge <%= badge %>"><%= h(pm.dao.RequirementDao.statusText(st)) %></span></td>
            <td><%= h(r.get("proposer")) %></td>
            <td class="nowrap"><%= h(r.get("propose_date")) %></td>
            <td class="ops">
                <a class="btn btn-sm" href="<%= ctx %>/requirement?action=view&id=<%= r.get("id") %>">查看</a>
                <a class="btn btn-sm" href="<%= ctx %>/requirement?action=editForm&id=<%= r.get("id") %>">编辑</a>
                <a class="btn btn-sm" href="<%= ctx %>/requirement?action=print&id=<%= r.get("id") %>" target="_blank">打印</a>
            </td>
        </tr>
        <% } %>
        </tbody>
    </table>
    <% } %>
</div>
<%@ include file="/WEB-INF/inc/foot.jspf" %>
