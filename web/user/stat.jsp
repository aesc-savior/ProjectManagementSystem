<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,java.util.*" %>
<% String pageTitle = "用户统计"; String active = "user"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%
    long total = request.getAttribute("total") == null ? 0L
            : ((Number) request.getAttribute("total")).longValue();
    long normal = request.getAttribute("normal") == null ? 0L
            : ((Number) request.getAttribute("normal")).longValue();
    long disabled = request.getAttribute("disabled") == null ? 0L
            : ((Number) request.getAttribute("disabled")).longValue();
    List<Map<String, String>> roles = (List<Map<String, String>>) request.getAttribute("roles");
    if (roles == null) roles = new ArrayList<Map<String, String>>();
    List<Map<String, String>> depts = (List<Map<String, String>>) request.getAttribute("depts");
    if (depts == null) depts = new ArrayList<Map<String, String>>();

    long maxRole = 1;
    for (Map<String, String> r : roles) {
        long n = Long.parseLong(r.get("total"));
        if (n > maxRole) maxRole = n;
    }
    long maxDept = 1;
    for (Map<String, String> d : depts) {
        long n = Long.parseLong(d.get("total"));
        if (n > maxDept) maxDept = n;
    }
%>
<style>
    .stat-cards { display: flex; gap: 12px; flex-wrap: wrap; }
    .stat-card { flex: 1 1 160px; background: #fff; border: 1px solid var(--line); border-radius: 8px; padding: 14px 16px; }
    .stat-card .num { font-size: 26px; font-weight: 600; margin-top: 4px; }
    .stat-card .lbl { color: #64748b; font-size: 13px; }
    .bar-row { display: flex; align-items: center; gap: 10px; margin: 7px 0; }
    .bar-label { width: 120px; text-align: right; color: #475569; font-size: 13px; }
    .bar-track { flex: 1; background: #eef2f7; border-radius: 6px; height: 18px; overflow: hidden; }
    .bar-fill { height: 100%; background: #2563eb; border-radius: 6px; }
    .bar-fill.dept { background: #0d9488; }
    .bar-value { width: 130px; font-size: 12px; color: #64748b; }
</style>

<div class="page-title">
    <div>
        <h2>用户统计</h2>
        <div class="sub">统计口径与用户列表一致：只统计未删除账号（停用账号计入总数）。</div>
    </div>
    <div class="flex">
        <a class="btn" href="<%= ctx %>/user?action=export">导出 Excel</a>
        <a class="btn" href="<%= ctx %>/user?action=print" target="_blank">打印清单</a>
        <a class="btn" href="<%= ctx %>/user?action=list">返回列表</a>
    </div>
</div>

<div class="stat-cards">
    <div class="stat-card"><div class="lbl">账号总数</div><div class="num"><%= total %></div></div>
    <div class="stat-card"><div class="lbl">正常</div><div class="num" style="color:#059669"><%= normal %></div></div>
    <div class="stat-card"><div class="lbl">停用</div><div class="num" style="color:#b45309"><%= disabled %></div></div>
</div>

<div class="card mt">
    <h3>按角色统计</h3>
    <% if (roles.isEmpty()) { %>
    <div class="empty">暂无数据。</div>
    <% } else { %>
    <table class="grid" style="margin-bottom:14px">
        <thead><tr><th>角色</th><th style="width:90px">账号数</th><th style="width:90px">正常</th><th style="width:90px">停用</th><th style="width:90px">占比</th></tr></thead>
        <tbody>
        <% for (Map<String, String> r : roles) {
            long n = Long.parseLong(r.get("total"));
            long a = Long.parseLong(r.get("active"));
        %>
        <tr>
            <td><%= h(roleTextOf(r.get("name"))) %></td>
            <td><%= n %></td>
            <td><%= a %></td>
            <td><%= n - a %></td>
            <td><%= total == 0 ? "0" : String.valueOf(Math.round(n * 1000.0 / total) / 10.0) %>%</td>
        </tr>
        <% } %>
        </tbody>
    </table>
    <% for (Map<String, String> r : roles) {
        long n = Long.parseLong(r.get("total"));
    %>
    <div class="bar-row">
        <div class="bar-label"><%= h(roleTextOf(r.get("name"))) %></div>
        <div class="bar-track"><div class="bar-fill" style="width:<%= Math.max(2, n * 100 / maxRole) %>%"></div></div>
        <div class="bar-value"><%= n %> 人</div>
    </div>
    <% } %>
    <% } %>
</div>

<div class="card">
    <h3>按部门统计</h3>
    <% if (depts.isEmpty()) { %>
    <div class="empty">暂无数据。</div>
    <% } else { %>
    <table class="grid" style="margin-bottom:14px">
        <thead><tr><th>部门</th><th style="width:90px">账号数</th><th style="width:90px">正常</th><th style="width:90px">停用</th><th style="width:90px">占比</th></tr></thead>
        <tbody>
        <% for (Map<String, String> d : depts) {
            long n = Long.parseLong(d.get("total"));
            long a = Long.parseLong(d.get("active"));
        %>
        <tr>
            <td><%= h(d.get("name")) %></td>
            <td><%= n %></td>
            <td><%= a %></td>
            <td><%= n - a %></td>
            <td><%= total == 0 ? "0" : String.valueOf(Math.round(n * 1000.0 / total) / 10.0) %>%</td>
        </tr>
        <% } %>
        </tbody>
    </table>
    <% for (Map<String, String> d : depts) {
        long n = Long.parseLong(d.get("total"));
    %>
    <div class="bar-row">
        <div class="bar-label"><%= h(d.get("name")) %></div>
        <div class="bar-track"><div class="bar-fill dept" style="width:<%= Math.max(2, n * 100 / maxDept) %>%"></div></div>
        <div class="bar-value"><%= n %> 人</div>
    </div>
    <% } %>
    <% } %>
</div>
<%@ include file="/WEB-INF/inc/foot.jspf" %>
