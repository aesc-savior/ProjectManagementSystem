<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="java.util.*" %>
<% String pageTitle = "问题与风险"; String active = "risk"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%
    List<Map<String, String>> rows = (List<Map<String, String>>) request.getAttribute("rows");
    if (rows == null) rows = new ArrayList<Map<String, String>>();
    List<Map<String, String>> projects = (List<Map<String, String>>) request.getAttribute("projects");
    if (projects == null) projects = new ArrayList<Map<String, String>>();
    List<Map<String, String>> users = (List<Map<String, String>>) request.getAttribute("users");
    if (users == null) users = new ArrayList<Map<String, String>>();
    String fKeyword = (String) request.getAttribute("fKeyword");
    String fProjectId = (String) request.getAttribute("fProjectId");
    String fLevel = (String) request.getAttribute("fLevel");
    String fOwnerId = (String) request.getAttribute("fOwnerId");
    String fSort = (String) request.getAttribute("fSort");
    if (fKeyword == null) fKeyword = "";
    if (fProjectId == null) fProjectId = "";
    if (fLevel == null) fLevel = "";
    if (fOwnerId == null) fOwnerId = "";
    if (fSort == null) fSort = "";
    String qs = "&keyword=" + java.net.URLEncoder.encode(fKeyword, "UTF-8")
            + "&projectId=" + java.net.URLEncoder.encode(fProjectId, "UTF-8")
            + "&level=" + fLevel + "&ownerId=" + java.net.URLEncoder.encode(fOwnerId, "UTF-8")
            + "&sort=" + fSort;
%>
<div class="page-title">
    <div>
        <h2>问题与风险</h2>
        <div class="sub">共 <b><%= rows.size() %></b> 条风险；登记时按概率 × 影响自动评估等级，支持导入/导出/打印周报与趋势统计。</div>
    </div>
    <div class="flex">
        <a class="btn btn-primary" href="<%= ctx %>/risk?action=addForm">+ 新增风险</a>
        <a class="btn" href="<%= ctx %>/risk?action=importForm">导入登记册</a>
        <a class="btn" href="<%= ctx %>/risk?action=export<%= qs %>">导出风险台账</a>
        <a class="btn" href="<%= ctx %>/risk?action=print<%= qs %>" target="_blank">打印风险周报</a>
        <a class="btn" href="<%= ctx %>/risk?action=stat">等级趋势统计</a>
    </div>
</div>

<div class="card">
    <form class="filters" method="get" action="<%= ctx %>/risk">
        <input type="hidden" name="action" value="list">
        <div class="field grow">
            <label>关键词（标题 / 编号）</label>
            <input type="text" name="keyword" value="<%= h(fKeyword) %>" placeholder="例如 供应商">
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
            <label>风险等级</label>
            <select name="level">
                <option value="">全部</option>
                <option value="HIGH" <%= "HIGH".equals(fLevel) ? "selected" : "" %>>高</option>
                <option value="MID" <%= "MID".equals(fLevel) ? "selected" : "" %>>中</option>
                <option value="LOW" <%= "LOW".equals(fLevel) ? "selected" : "" %>>低</option>
            </select>
        </div>
        <div class="field">
            <label>责任人</label>
            <select name="ownerId">
                <option value="">全部</option>
                <% for (Map<String, String> u : users) { %>
                <option value="<%= u.get("id") %>" <%= u.get("id").equals(fOwnerId) ? "selected" : "" %>><%= h(u.get("user_name")) %></option>
                <% } %>
            </select>
        </div>
        <div class="field">
            <label>排序</label>
            <select name="sort">
                <option value="" <%= fSort.isEmpty() ? "selected" : "" %>>等级 + 概率</option>
                <option value="prob" <%= "prob".equals(fSort) ? "selected" : "" %>>概率从高到低</option>
                <option value="new" <%= "new".equals(fSort) ? "selected" : "" %>>最新登记</option>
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
    <div class="empty">暂无风险记录。</div>
    <% } else { %>
    <table class="grid">
        <thead>
        <tr><th>编号</th><th>项目</th><th>风险标题</th><th>概率</th><th>影响</th><th>等级</th><th>责任人</th><th>状态</th><th>操作</th></tr>
        </thead>
        <tbody>
        <% for (Map<String, String> r : rows) {
            String lv = r.get("risk_level");
            String badge = "HIGH".equals(lv) ? "badge-rejected"
                    : ("LOW".equals(lv) ? "badge-disabled" : "badge-pending");
        %>
        <tr>
            <td class="nowrap"><%= h(r.get("risk_no")) %></td>
            <td><%= h(r.get("project_no")) %> <%= h(r.get("project_name")) %></td>
            <td><a href="<%= ctx %>/risk?action=view&id=<%= r.get("id") %>"><%= h(r.get("title")) %></a></td>
            <td><%= h(r.get("probability")) %> / 5</td>
            <td><%= h(r.get("impact")) %> / 5</td>
            <td><span class="badge <%= badge %>"><%= h(pm.dao.RiskDao.levelText(lv)) %></span></td>
            <td><%= h(r.get("owner")) %></td>
            <td><%= h(pm.dao.RiskDao.statusText(r.get("status"))) %></td>
            <td class="ops">
                <a class="btn btn-sm" href="<%= ctx %>/risk?action=view&id=<%= r.get("id") %>">查看</a>
                <a class="btn btn-sm" href="<%= ctx %>/risk?action=editForm&id=<%= r.get("id") %>">编辑</a>
            </td>
        </tr>
        <% } %>
        </tbody>
    </table>
    <% } %>
</div>
<%@ include file="/WEB-INF/inc/foot.jspf" %>
