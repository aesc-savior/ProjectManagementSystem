<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="java.util.*" %>
<% String pageTitle = "项目立项"; String active = "initiation"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%
    List<Map<String, String>> rows = (List<Map<String, String>>) request.getAttribute("rows");
    if (rows == null) rows = new ArrayList<Map<String, String>>();
    String fKeyword = (String) request.getAttribute("fKeyword");
    String fType = (String) request.getAttribute("fType");
    String fStatus = (String) request.getAttribute("fStatus");
    String fYear = (String) request.getAttribute("fYear");
    if (fKeyword == null) fKeyword = "";
    if (fType == null) fType = "";
    if (fStatus == null) fStatus = "";
    if (fYear == null) fYear = "";
%>
<div class="page-title">
    <div>
        <h2>项目立项</h2>
        <div class="sub">共 <b><%= rows.size() %></b> 条立项申请；新建立项进入待审批，审批记录在详情页。</div>
    </div>
    <div class="flex">
        <a class="btn btn-primary" href="<%= ctx %>/initiation?action=addForm">+ 新立项申请</a>
        <a class="btn" href="<%= ctx %>/initiation?action=stat">类型与年度统计</a>
    </div>
</div>

<div class="card">
    <form class="filters" method="get" action="<%= ctx %>/initiation">
        <input type="hidden" name="action" value="list">
        <div class="field grow">
            <label>关键词（标题 / 编号 / 申请人）</label>
            <input type="text" name="keyword" value="<%= h(fKeyword) %>" placeholder="例如 官网">
        </div>
        <div class="field">
            <label>项目类型</label>
            <select name="type">
                <option value="">全部</option>
                <option value="RND" <%= "RND".equals(fType) ? "selected" : "" %>>研发</option>
                <option value="BUILD" <%= "BUILD".equals(fType) ? "selected" : "" %>>建设</option>
                <option value="SERVICE" <%= "SERVICE".equals(fType) ? "selected" : "" %>>服务</option>
                <option value="OTHER" <%= "OTHER".equals(fType) ? "selected" : "" %>>其他</option>
            </select>
        </div>
        <div class="field">
            <label>状态</label>
            <select name="status">
                <option value="">全部</option>
                <option value="PENDING" <%= "PENDING".equals(fStatus) ? "selected" : "" %>>待审批</option>
                <option value="APPROVED" <%= "APPROVED".equals(fStatus) ? "selected" : "" %>>已通过</option>
                <option value="REJECTED" <%= "REJECTED".equals(fStatus) ? "selected" : "" %>>已驳回</option>
            </select>
        </div>
        <div class="field" style="min-width:100px">
            <label>年度</label>
            <input type="text" name="year" value="<%= h(fYear) %>" placeholder="如 2026" maxlength="4">
        </div>
        <div class="field" style="width:100px">
            <label>&nbsp;</label>
            <button class="btn btn-primary" type="submit">查询</button>
        </div>
    </form>
</div>

<div class="card">
    <% if (rows.isEmpty()) { %>
    <div class="empty">暂无立项申请。</div>
    <% } else { %>
    <table class="grid">
        <thead>
        <tr><th>编号</th><th>标题</th><th>类型</th><th>预算</th><th>申请人</th><th>状态</th><th>申请时间</th><th>操作</th></tr>
        </thead>
        <tbody>
        <% for (Map<String, String> r : rows) {
            String st = r.get("status");
            String badge = "APPROVED".equals(st) ? "badge-approved"
                    : ("REJECTED".equals(st) ? "badge-rejected" : "badge-pending");
        %>
        <tr>
            <td class="nowrap"><%= h(r.get("init_no")) %></td>
            <td><a href="<%= ctx %>/initiation?action=view&id=<%= r.get("id") %>"><%= h(r.get("title")) %></a></td>
            <td><%= h(typeText(r.get("project_type"))) %></td>
            <td class="nowrap"><%= h(r.get("budget")) %> 元</td>
            <td><%= h(r.get("applicant")) %></td>
            <td><span class="badge <%= badge %>"><%= h(pm.dao.InitiationDao.statusText(st)) %></span></td>
            <td class="nowrap"><%= h(r.get("create_time")) %></td>
            <td class="ops">
                <a class="btn btn-sm" href="<%= ctx %>/initiation?action=view&id=<%= r.get("id") %>">查看</a>
                <a class="btn btn-sm" href="<%= ctx %>/initiation?action=print&id=<%= r.get("id") %>" target="_blank">打印</a>
            </td>
        </tr>
        <% } %>
        </tbody>
    </table>
    <% } %>
</div>
<%@ include file="/WEB-INF/inc/foot.jspf" %>
