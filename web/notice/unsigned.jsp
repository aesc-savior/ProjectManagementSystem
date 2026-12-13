<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,java.util.*" %>
<%
    Map<String, String> row = (Map<String, String>) request.getAttribute("row");
    String pageTitle = row == null ? "未签收名单" : "未签收名单";
    String active = "notice";
%>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%
    if (row == null) {
%>
<div class="card"><div class="alert alert-error">公告不存在</div>
    <a class="btn" href="<%= ctx %>/notice?action=list">返回列表</a></div>
<% } else {
    List<Map<String, String>> unsignedRows =
            (List<Map<String, String>>) request.getAttribute("unsignedRows");
    if (unsignedRows == null) unsignedRows = new ArrayList<Map<String, String>>();
    List<Map<String, String>> signedRows =
            (List<Map<String, String>>) request.getAttribute("signedRows");
    if (signedRows == null) signedRows = new ArrayList<Map<String, String>>();
    Object rc = request.getAttribute("recipientCount");
    int recipientCount = rc == null ? 0 : ((Number) rc).intValue();
    int signedCount = signedRows.size();
    int unsignedCount = unsignedRows.size();
    int rate = recipientCount == 0 ? 0 : (int) Math.round(signedCount * 100.0 / recipientCount);
%>
<div class="page-title">
    <div>
        <h2>未签收名单 · <%= h(row.get("title")) %></h2>
        <div class="sub">
            范围：<%= h(NoticeDao.scopeText(row.get("scope"), row.get("project_name"))) %>
            　·　范围内 <b><%= recipientCount %></b> 人
            　·　已签收 <b><%= signedCount %></b> 人
            　·　未签收 <b><%= unsignedCount %></b> 人
            　·　签收率 <%= rate %>%
        </div>
    </div>
    <div class="flex">
        <a class="btn" href="<%= ctx %>/notice?action=unsignedExport&id=<%= row.get("id") %>">导出未签收名单</a>
        <form method="post" action="<%= ctx %>/notice?action=remind&id=<%= row.get("id") %>"
              style="display:inline" onsubmit="return confirm('向未签收的 <%= unsignedCount %> 人发送站内提醒？')">
            <button class="btn btn-primary" type="submit">再次提醒</button>
        </form>
        <a class="btn" href="<%= ctx %>/notice?action=view&id=<%= row.get("id") %>">返回详情</a>
    </div>
</div>

<div class="card">
    <h3>未签收（<%= unsignedCount %> 人）</h3>
    <% if (unsignedRows.isEmpty()) { %>
    <div class="alert alert-ok">范围内所有人都已签收。</div>
    <% } else { %>
    <table class="grid">
        <thead><tr><th style="width:70px">序号</th><th>姓名</th><th>部门</th></tr></thead>
        <tbody>
        <% int i = 1;
           for (Map<String, String> u : unsignedRows) { %>
        <tr>
            <td><%= i++ %></td>
            <td><%= h(u.get("user_name")) %></td>
            <td><%= h(u.get("dept_name")) %></td>
        </tr>
        <% } %>
        </tbody>
    </table>
    <% } %>
</div>

<div class="card">
    <h3>已签收（<%= signedCount %> 人）</h3>
    <% if (signedRows.isEmpty()) { %>
    <div class="empty">还没有人签收。</div>
    <% } else { %>
    <table class="grid">
        <thead><tr><th>姓名</th><th>部门</th><th>签收时间</th><th>设备</th></tr></thead>
        <tbody>
        <% for (Map<String, String> s : signedRows) { %>
        <tr>
            <td><%= h(s.get("user_name")) %></td>
            <td><%= h(s.get("dept_name")) %></td>
            <td class="nowrap"><%= h(s.get("read_time")) %></td>
            <td><%= "MP".equals(s.get("device")) ? "小程序" : "PC" %></td>
        </tr>
        <% } %>
        </tbody>
    </table>
    <% } %>
</div>
<% } %>
<%@ include file="/WEB-INF/inc/foot.jspf" %>
