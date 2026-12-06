<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,java.util.*" %>
<% String pageTitle = "待办事项"; String active = "todo"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%
    List<Map<String, String>> rows = (List<Map<String, String>>) request.getAttribute("rows");
    if (rows == null) rows = new ArrayList<Map<String, String>>();
    String box = (String) request.getAttribute("box");
    if (box == null) box = "mine";
    String fStatus = (String) request.getAttribute("fStatus");
    if (fStatus == null) fStatus = "";
    String fKeyword = (String) request.getAttribute("fKeyword");
    if (fKeyword == null) fKeyword = "";
%>
<div class="page-title">
    <div>
        <h2>待办事项</h2>
        <div class="sub">共 <b><%= rows.size() %></b> 条；未完成的排在前面，完成后会记录时间。</div>
    </div>
    <a class="btn btn-primary" href="<%= ctx %>/todo?action=addForm">+ 下发待办</a>
</div>

<div class="card">
    <form class="filters" method="get" action="<%= ctx %>/todo">
        <input type="hidden" name="action" value="list">
        <div class="field">
            <label>范围</label>
            <select name="box">
                <option value="mine" <%= "mine".equals(box) ? "selected" : "" %>>我收到的</option>
                <option value="sent" <%= "sent".equals(box) ? "selected" : "" %>>我下发的</option>
            </select>
        </div>
        <div class="field">
            <label>状态</label>
            <select name="status">
                <option value="">全部</option>
                <option value="OPEN" <%= "OPEN".equals(fStatus) ? "selected" : "" %>>未完成</option>
                <option value="DONE" <%= "DONE".equals(fStatus) ? "selected" : "" %>>已完成</option>
            </select>
        </div>
        <div class="field grow">
            <label>关键词</label>
            <input type="text" name="keyword" value="<%= h(fKeyword) %>" placeholder="标题 / 内容">
        </div>
        <div class="field" style="width:100px">
            <label>&nbsp;</label>
            <button class="btn btn-primary" type="submit">查询</button>
        </div>
    </form>
</div>

<div class="card">
    <% if (rows.isEmpty()) { %>
    <div class="empty">没有待办。点右上角"下发待办"可以指派给别人。</div>
    <% } else { %>
    <table class="grid">
        <thead>
        <tr><th>标题</th><th>下发人</th><th>接收人</th><th>关联项目</th><th>要求完成</th><th>状态</th><th>操作</th></tr>
        </thead>
        <tbody>
        <% for (Map<String, String> r : rows) {
            boolean done = "DONE".equals(r.get("status"));
            boolean isMine = "mine".equals(box);
        %>
        <tr>
            <td><%= h(r.get("title")) %></td>
            <td><%= h(r.get("from_name")) %></td>
            <td><%= h(r.get("to_name")) %></td>
            <td><%= h(r.get("project_name")) %></td>
            <td class="nowrap"><%= h(r.get("due_date")) %></td>
            <td><span class="<%= done ? "badge badge-archived" : "badge badge-pending" %>"><%= done ? "已完成" : "未完成" %></span></td>
            <td class="ops">
                <% if (isMine && !done) { %>
                <form method="post" action="<%= ctx %>/todo?action=finish&id=<%= r.get("id") %>" style="display:inline">
                    <button class="btn btn-sm btn-primary" type="submit">标记完成</button>
                </form>
                <% } else if (done) { %>
                <span class="hint"><%= h(r.get("finish_time")) %></span>
                <% } %>
            </td>
        </tr>
        <% } %>
        </tbody>
    </table>
    <% } %>
</div>
<%@ include file="/WEB-INF/inc/foot.jspf" %>
