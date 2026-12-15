<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="java.util.*" %>
<% String pageTitle = "任务进展时间线"; String active = "task"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%
    Map<String, String> task = (Map<String, String>) request.getAttribute("task");
    List<Map<String, String>> rows = (List<Map<String, String>>) request.getAttribute("rows");
    if (rows == null) rows = new ArrayList<Map<String, String>>();
    String fKind = (String) request.getAttribute("fKind");
    if (fKind == null) fKind = "";
    String tid = task == null ? "" : task.get("id");
%>
<div class="page-title">
    <div>
        <h2>任务进展时间线</h2>
        <div class="sub">
            任务：<b><%= task == null ? "" : h(task.get("title")) %></b>
            ；共 <b><%= rows.size() %></b> 条记录，按时间倒序。
        </div>
    </div>
    <div class="flex">
        <a class="btn" href="<%= ctx %>/timeline?taskId=<%= tid %>">全部</a>
        <a class="btn" href="<%= ctx %>/timeline?taskId=<%= tid %>&kind=COMMENT">只看评论</a>
        <a class="btn" href="<%= ctx %>/timeline?taskId=<%= tid %>&kind=LOG">只看操作</a>
        <a class="btn" href="<%= ctx %>/task?action=list">返回任务列表</a>
    </div>
</div>

<div class="card">
    <% if (rows.isEmpty()) { %>
    <div class="empty">这个任务还没有进展记录。</div>
    <% } else { %>
    <table class="grid">
        <thead><tr><th>时间</th><th>类型</th><th>内容</th><th>操作人</th></tr></thead>
        <tbody>
        <% for (Map<String, String> r : rows) {
            boolean isComment = "COMMENT".equals(r.get("kind"));
        %>
        <tr>
            <td class="nowrap"><%= h(r.get("t")) %></td>
            <td><span class="<%= isComment ? "badge badge-borrowed" : "badge badge-pending" %>"><%= isComment ? "评论" : "操作" %></span></td>
            <td><%= h(r.get("text")) %></td>
            <td><%= h(r.get("who")) %></td>
        </tr>
        <% } %>
        </tbody>
    </table>
    <% } %>
</div>
<%@ include file="/WEB-INF/inc/foot.jspf" %>
