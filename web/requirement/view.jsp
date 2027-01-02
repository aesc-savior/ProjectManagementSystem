<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="java.util.*" %>
<% String pageTitle = "需求详情"; String active = "requirement"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%
    Map<String, String> row = (Map<String, String>) request.getAttribute("row");
    List<Map<String, String>> changes = (List<Map<String, String>>) request.getAttribute("changes");
    if (changes == null) changes = new ArrayList<Map<String, String>>();
    String st = row.get("status");
    String badge = "APPROVED".equals(st) || "IMPLEMENTED".equals(st) ? "badge-approved"
            : ("REJECTED".equals(st) ? "badge-rejected"
            : ("REVOKED".equals(st) ? "badge-disabled" : "badge-pending"));
%>
<div class="page-title">
    <div>
        <h2><%= h(row.get("req_no")) %> <%= h(row.get("title")) %>
            <span class="badge <%= badge %>"><%= h(pm.dao.RequirementDao.statusText(st)) %></span>
        </h2>
        <div class="sub">
            项目 <%= h(row.get("project_no")) %> <%= h(row.get("project_name")) %>
            · 优先级 <%= h(pm.dao.RequirementDao.priorityText(row.get("priority"))) %>
            · 提出人 <%= h(row.get("proposer")) %> · <%= h(row.get("propose_date")) %>
        </div>
    </div>
    <div class="flex">
        <a class="btn" href="<%= ctx %>/requirement?action=list">返回列表</a>
        <a class="btn" href="<%= ctx %>/requirement?action=editForm&id=<%= row.get("id") %>">编辑</a>
        <a class="btn" href="<%= ctx %>/requirement?action=print&id=<%= row.get("id") %>" target="_blank">打印确认单</a>
    </div>
</div>

<div class="card">
    <h3>需求信息</h3>
    <table class="grid">
        <tbody>
        <tr><th style="width:120px">需求描述</th><td><%= h(row.get("description")) %></td></tr>
        <tr><th>验收标准</th><td><%= h(row.get("acceptance")) %></td></tr>
        <tr><th>优先级</th><td><%= h(pm.dao.RequirementDao.priorityText(row.get("priority"))) %></td></tr>
        <tr><th>状态</th><td><%= h(pm.dao.RequirementDao.statusText(st)) %></td></tr>
        <tr><th>提出人</th><td><%= h(row.get("proposer")) %></td></tr>
        <tr><th>提出日期</th><td><%= h(row.get("propose_date")) %></td></tr>
        </tbody>
    </table>
</div>

<div class="card">
    <h3>需求变更记录（<%= changes.size() %>）</h3>
    <% if (changes.isEmpty()) { %>
    <div class="empty">暂无变更记录。</div>
    <% } else { %>
    <table class="grid">
        <thead><tr><th>时间</th><th>动作</th><th>字段</th><th>旧值</th><th>新值</th><th>操作人</th></tr></thead>
        <tbody>
        <% for (Map<String, String> c : changes) { %>
        <tr>
            <td class="nowrap"><%= h(c.get("create_time")) %></td>
            <td><%= h(c.get("action")) %></td>
            <td><%= h(c.get("field_name")) %></td>
            <td><%= h(c.get("old_value")) %></td>
            <td><%= h(c.get("new_value")) %></td>
            <td><%= h(c.get("operator")) %></td>
        </tr>
        <% } %>
        </tbody>
    </table>
    <% } %>
</div>

<div class="card">
    <div class="flex">
        <% if (!"REVOKED".equals(st) && !isViewer) { %>
        <form method="post" action="<%= ctx %>/requirement?action=revoke" style="display:inline"
              onsubmit="return confirm('确认撤销该需求？撤销后可用于删除。')">
            <input type="hidden" name="id" value="<%= row.get("id") %>">
            <button class="btn" type="submit">撤销需求</button>
        </form>
        <% } %>
        <% if ("REVOKED".equals(st) && !isViewer) { %>
        <form method="post" action="<%= ctx %>/requirement?action=delete" style="display:inline"
              onsubmit="return confirm('确认删除该已撤销需求？')">
            <input type="hidden" name="id" value="<%= row.get("id") %>">
            <button class="btn btn-danger" type="submit">删除需求</button>
        </form>
        <% } %>
    </div>
    <div class="hint" style="margin-top:8px">只能删除「已撤销」的需求条目；删除会做软删除，不物理清除。</div>
</div>
<%@ include file="/WEB-INF/inc/foot.jspf" %>
