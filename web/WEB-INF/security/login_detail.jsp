<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,pm.util.*,java.util.*" %>
<% String pageTitle = "登录详情"; String active = "security"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%
    String secTab = "logins";
    Map<String, String> row = (Map<String, String>) request.getAttribute("row");
    List<Map<String, String>> history = (List<Map<String, String>>) request.getAttribute("history");
    if (history == null) history = new ArrayList<Map<String, String>>();
    boolean failed = row != null && "FAILED".equals(row.get("result"));
    boolean remote = row != null && "1".equals(row.get("remote_login"));
%>
<div class="page-title">
    <div>
        <h2>登录详情</h2>
        <div class="sub">设备、IP、地点、失败原因与历史会话来自同一条登录记录及其账号会话记录。</div>
    </div>
    <div class="flex">
        <a class="btn" href="<%= ctx %>/security?action=logins">返回登录明细</a>
        <% if (row != null) { %>
        <a class="btn" href="<%= ctx %>/security?action=logins&fAccount=<%= java.net.URLEncoder.encode(row.get("login_id") == null ? "" : row.get("login_id"), "UTF-8") %>">同账号记录</a>
        <% } %>
    </div>
</div>
<%@ include file="/WEB-INF/security/tabs.jspf" %>

<% if (row == null) { %>
<div class="card"><div class="empty">登录记录不存在。</div></div>
<% } else { %>
<div class="card">
    <h3>本次登录</h3>
    <table class="grid">
        <tbody>
        <tr><th style="width:180px">登录时间</th><td><%= h(row.get("login_time")) %></td>
            <th style="width:180px">结果</th>
            <td><span class="<%= failed ? "badge badge-rejected" : "badge badge-approved" %>">
                <%= failed ? "失败" : "成功" %></span></td></tr>
        <tr><th>账号</th><td class="mono"><%= h(row.get("login_id")) %></td>
            <th>姓名</th><td><%= h(row.get("user_name")) %></td></tr>
        <tr><th>IP</th><td class="mono"><%= h(row.get("login_ip")) %></td>
            <th>地点</th><td><%= h(row.get("location")) %></td></tr>
        <tr><th>设备</th><td><%= h(row.get("device")) %></td>
            <th>浏览器 / 系统</th><td><%= h(row.get("browser")) %> / <%= h(row.get("os")) %></td></tr>
        <tr><th>异地登录</th><td><span class="<%= remote ? "badge badge-pending" : "badge badge-archived" %>">
                <%= remote ? "是（与上次成功登录 IP 不同）" : "否" %></span></td>
            <th>失败原因</th><td><%= failed ? h(row.get("fail_reason")) : "—" %></td></tr>
        <tr><th>会话 ID</th><td class="mono"><%= h(row.get("session_id")) %></td>
            <th>退出时间</th><td><%= h(row.get("logout_time")) %></td></tr>
        <tr><th>退出方式</th><td><%= h(row.get("logout_type")) %></td>
            <th>用户代理（UA）</th><td class="mono" style="word-break:break-all"><%= h(row.get("user_agent")) %></td></tr>
        </tbody>
    </table>
</div>

<div class="card">
    <h3>历史会话</h3>
    <div class="sub" style="margin-bottom:12px">该账号最近 50 次成功登录；每条成功登录即一次会话。</div>
    <% if (history.isEmpty()) { %>
    <div class="empty">该账号暂无历史会话记录。</div>
    <% } else { %>
    <table class="grid">
        <thead>
        <tr>
            <th>登录时间</th><th>IP</th><th>地点</th><th>设备</th><th>异地</th>
            <th>退出时间</th><th>会话时长（分钟）</th><th>操作</th>
        </tr>
        </thead>
        <tbody>
        <% for (Map<String, String> hrow : history) {
            boolean hr = "1".equals(hrow.get("remote_login"));
            String logout = hrow.get("logout_time");
            if (logout == null) logout = "";
        %>
        <tr>
            <td class="nowrap"><%= h(hrow.get("login_time")) %></td>
            <td class="mono"><%= h(hrow.get("login_ip")) %></td>
            <td><%= h(hrow.get("location")) %></td>
            <td><%= h(hrow.get("device")) %></td>
            <td><span class="<%= hr ? "badge badge-pending" : "badge badge-archived" %>">
                <%= hr ? "是" : "否" %></span></td>
            <td class="nowrap"><%= logout.isEmpty() ? "未注销" : h(logout) %></td>
            <td><%= h(hrow.get("duration_minutes")) %></td>
            <td class="ops">
                <a class="btn btn-sm" href="<%= ctx %>/security?action=loginDetail&id=<%= h(hrow.get("id")) %>">详情</a>
            </td>
        </tr>
        <% } %>
        </tbody>
    </table>
    <% } %>
</div>
<% } %>
<%@ include file="/WEB-INF/inc/foot.jspf" %>
