<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,pm.util.*,java.util.*" %>
<% String pageTitle = "账号回执"; String active = "security"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%
    String secTab = "receipts";
    List<Map<String, String>> accounts = (List<Map<String, String>>) request.getAttribute("accounts");
    if (accounts == null) accounts = new ArrayList<Map<String, String>>();
    String fKeyword = (String) request.getAttribute("fKeyword");
    if (fKeyword == null) fKeyword = "";
%>
<div class="page-title">
    <div>
        <h2>账号开通回执</h2>
        <div class="sub">打印账号开通回执单（含初始密码信封栏）；系统只保存加盐摘要，无法回显初始密码明文。</div>
    </div>
    <div class="flex">
        <a class="btn" href="<%= ctx %>/security?action=policy">安全策略</a>
    </div>
</div>
<%@ include file="/WEB-INF/security/tabs.jspf" %>

<div class="card">
    <form class="filters" method="get" action="<%= ctx %>/security">
        <input type="hidden" name="action" value="receipts">
        <div class="field grow">
            <label>筛选账号（姓名 / 账号 / 部门）</label>
            <input type="text" name="keyword" value="<%= h(fKeyword) %>">
        </div>
        <div class="field" style="width:100px">
            <label>&nbsp;</label>
            <button class="btn btn-primary" type="submit">查询</button>
        </div>
    </form>
</div>

<div class="card">
    <% if (accounts.isEmpty()) { %>
    <div class="empty">没有符合条件的账号。</div>
    <% } else { %>
    <table class="grid">
        <thead>
        <tr>
            <th>姓名</th><th>账号</th><th>角色</th><th>部门</th><th>状态</th>
            <th>创建时间</th><th>账号有效期至</th><th>操作</th>
        </tr>
        </thead>
        <tbody>
        <% for (Map<String, String> u : accounts) {
            String eff = u.get("effective_expire");
            if (eff == null) eff = "";
        %>
        <tr>
            <td><%= h(u.get("user_name")) %></td>
            <td class="mono"><%= h(u.get("login_id")) %></td>
            <td><%= roleTextOf(u.get("role_code")) %></td>
            <td><%= h(u.get("dept_name")) %></td>
            <td><span class="<%= "NORMAL".equals(u.get("status")) ? "badge badge-normal" : "badge badge-disabled" %>">
                <%= "NORMAL".equals(u.get("status")) ? "正常" : "停用" %></span></td>
            <td class="nowrap"><%= h(u.get("create_time")) %></td>
            <td class="nowrap"><%= eff.isEmpty() ? "长期" : h(eff) %></td>
            <td class="ops">
                <a class="btn btn-sm" target="_blank"
                   href="<%= ctx %>/security?action=receipt&id=<%= h(u.get("id")) %>">打印开通回执单</a>
            </td>
        </tr>
        <% } %>
        </tbody>
    </table>
    <% } %>
</div>
<%@ include file="/WEB-INF/inc/foot.jspf" %>
