<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="java.util.*" %>
<% String pageTitle = "成员与角色"; String active = "member"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%
    List<Map<String, String>> rows = (List<Map<String, String>>) request.getAttribute("rows");
    if (rows == null) rows = new ArrayList<Map<String, String>>();
    List<Map<String, String>> projects = (List<Map<String, String>>) request.getAttribute("projects");
    if (projects == null) projects = new ArrayList<Map<String, String>>();
    String fProjectId = (String) request.getAttribute("fProjectId");
    String fRole = (String) request.getAttribute("fRole");
    String fKeyword = (String) request.getAttribute("fKeyword");
    if (fProjectId == null) fProjectId = "";
    if (fRole == null) fRole = "";
    if (fKeyword == null) fKeyword = "";
    String qs = "&projectId=" + java.net.URLEncoder.encode(fProjectId, "UTF-8")
            + "&role=" + fRole + "&keyword=" + java.net.URLEncoder.encode(fKeyword, "UTF-8");
%>
<div class="page-title">
    <div>
        <h2>成员与角色</h2>
        <div class="sub">共 <b><%= rows.size() %></b> 条成员记录；可修改角色与投入比例、导入 / 导出 / 打印花名册、按角色统计。</div>
    </div>
    <div class="flex">
        <% if (!isViewer) { %>
        <a class="btn btn-primary" href="<%= ctx %>/member?action=importForm">导入成员</a>
        <% } %>
        <a class="btn" href="<%= ctx %>/member?action=export<%= qs %>">导出花名册</a>
        <a class="btn" href="<%= ctx %>/member?action=print<%= qs %>" target="_blank">打印分工表</a>
        <a class="btn" href="<%= ctx %>/member?action=stat">按角色统计</a>
    </div>
</div>

<div class="card">
    <form class="filters" method="get" action="<%= ctx %>/member">
        <input type="hidden" name="action" value="list">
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
            <label>项目角色</label>
            <select name="role">
                <option value="">全部</option>
                <option value="MANAGER" <%= "MANAGER".equals(fRole) ? "selected" : "" %>>负责人</option>
                <option value="MEMBER" <%= "MEMBER".equals(fRole) ? "selected" : "" %>>成员</option>
                <option value="VIEWER" <%= "VIEWER".equals(fRole) ? "selected" : "" %>>查看者</option>
            </select>
        </div>
        <div class="field grow">
            <label>关键词（项目 / 姓名 / 账号 / 部门）</label>
            <input type="text" name="keyword" value="<%= h(fKeyword) %>" placeholder="例如 官网">
        </div>
        <div class="field" style="width:100px">
            <label>&nbsp;</label>
            <button class="btn btn-primary" type="submit">查询</button>
        </div>
    </form>
</div>

<div class="card">
    <% if (rows.isEmpty()) { %>
    <div class="empty">暂无成员记录。</div>
    <% } else { %>
    <table class="grid">
        <thead>
        <tr><th>项目</th><th>姓名</th><th>账号</th><th>部门</th><th>项目角色</th><th>投入比例</th><th>加入日期</th><th>操作</th></tr>
        </thead>
        <tbody>
        <% for (Map<String, String> r : rows) {
            String role = r.get("role_code");
            String badge = "MANAGER".equals(role) ? "badge-borrowed"
                    : ("VIEWER".equals(role) ? "badge-disabled" : "badge-normal");
        %>
        <tr>
            <td><a href="<%= ctx %>/project?action=view&id=<%= r.get("project_id") %>"><%= h(r.get("project_no")) %> <%= h(r.get("project_name")) %></a></td>
            <td><%= h(r.get("user_name")) %></td>
            <td><%= h(r.get("login_id")) %></td>
            <td><%= h(r.get("dept_name")) %></td>
            <td><span class="badge <%= badge %>"><%= h(pm.dao.MemberDao.roleText(role)) %></span></td>
            <td><%= h(r.get("allocation")) %>%</td>
            <td class="nowrap"><%= h(r.get("join_date")) %></td>
            <td class="ops">
                <a class="btn btn-sm" href="<%= ctx %>/member?action=editForm&id=<%= r.get("id") %>">修改角色/投入</a>
            </td>
        </tr>
        <% } %>
        </tbody>
    </table>
    <% } %>
</div>
<%@ include file="/WEB-INF/inc/foot.jspf" %>
