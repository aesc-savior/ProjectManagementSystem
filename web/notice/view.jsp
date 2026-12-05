<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,java.util.*" %>
<%
    String pageTitle = "公告详情";
    String active = "notice";
%>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%
    Map<String, String> row = (Map<String, String>) request.getAttribute("row");
    if (row == null) {
%>
<div class="card"><div class="alert alert-error">公告不存在</div>
    <a class="btn" href="<%= ctx %>/notice?action=list">返回列表</a></div>
<% } else {
    boolean signed = !"0".equals(row.get("signed"));
    String scopeText = "ALL".equals(row.get("scope")) ? "全员"
            : ("PROJECT".equals(row.get("scope"))
            ? "项目：" + h(row.get("project_name")) : "指定人员");
    String typeText = "MEETING".equals(row.get("notice_type")) ? "会议纪要"
            : ("UPDATE".equals(row.get("notice_type")) ? "重要更新" : "通知");
%>
<div class="page-title">
    <div>
        <h2><%= h(row.get("title")) %></h2>
        <div class="sub">
            <%= typeText %>　·　
            <%= h(row.get("publisher")) %> 发布于 <%= h(row.get("create_time")) %>
            　·　<%= scopeText %>
            　·　已签收 <%= h(row.get("read_count")) %> 人
        </div>
    </div>
    <a class="btn" href="<%= ctx %>/notice?action=list">返回列表</a>
</div>

<div class="card">
    <div><%= h(row.get("content")).replace("\n", "<br>") %></div>

    <% if (row.get("meeting_id") != null
            && !row.get("meeting_id").isEmpty()
            && !"0".equals(row.get("meeting_id"))) { %>
    <div class="hint mt">
        关联会议：
        <a href="<%= ctx %>/meeting?action=view&id=<%= row.get("meeting_id") %>">
            <%= h(row.get("meeting_topic")) %>
        </a>
    </div>
    <% } %>

    <% if (!row.get("expire_time").isEmpty()) { %>
    <div class="hint mt">有效期至：<%= h(row.get("expire_time")) %></div>
    <% } %>
</div>

<div class="card">
    <h3>签收</h3>
    <% if (signed) { %>
    <div class="alert alert-info">你已签收该公告。</div>
    <% } else { %>
    <form method="post" action="<%= ctx %>/notice?action=sign&id=<%= row.get("id") %>">
        <button class="btn btn-primary" type="submit">确认签收</button>
    </form>
    <% } %>
</div>
<% } %>
<%@ include file="/WEB-INF/inc/foot.jspf" %>
