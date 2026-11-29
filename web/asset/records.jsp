<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="java.util.*" %>
<% String pageTitle = "领用审批"; String active = "asset"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%
    List<Map<String, String>> rows = (List<Map<String, String>>) request.getAttribute("rows");
    if (rows == null) rows = new ArrayList<Map<String, String>>();
    String fStatus = (String) request.getAttribute("fStatus");
    String assetId = (String) request.getAttribute("assetId");
    if (fStatus == null) fStatus = "";
    if (assetId == null) assetId = "";
    String uid = (String) session.getAttribute("uid");
%>
<div class="page-title">
    <div>
        <h2>资产领用与归还</h2>
        <div class="sub">共 <b><%= rows.size() %></b> 条记录；审批通过后资产状态变为「在用」，归还后自动还原。</div>
    </div>
    <div class="flex">
        <a class="btn" href="<%= ctx %>/asset?action=list">返回台账</a>
        <a class="btn" href="<%= ctx %>/asset?action=records&status=PENDING">待审批</a>
        <a class="btn" href="<%= ctx %>/asset?action=records&status=IN_USE">领用中</a>
        <a class="btn" href="<%= ctx %>/asset?action=records&status=RETURNED">已归还</a>
        <% if (!assetId.isEmpty()) { %>
        <a class="btn" href="<%= ctx %>/asset?action=records">全部</a>
        <% } %>
    </div>
</div>

<div class="card">
    <% if (rows.isEmpty()) { %>
    <div class="empty">没有符合条件的领用记录。</div>
    <% } else { %>
    <table class="grid">
        <thead><tr><th>资产</th><th>领用人</th><th>项目</th><th>数量</th><th>状态</th><th>申请时间</th><th>审批人</th><th>归还时间</th><th>操作</th></tr></thead>
        <tbody>
        <% for (Map<String, String> x : rows) {
            String st = x.get("status");
        %>
        <tr>
            <td><a href="<%= ctx %>/asset?action=view&id=<%= x.get("asset_id") %>"><%= h(x.get("asset_name")) %></a>
                <div class="muted mono" style="font-size:12px"><%= h(x.get("asset_no")) %></div></td>
            <td><%= h(x.get("user_name")) %></td>
            <td><%= h(x.get("project_name")) %></td>
            <td><%= h(x.get("qty")) %> <%= h(x.get("unit")) %></td>
            <td>
                <% if ("PENDING".equals(st)) { %><span class="badge badge-pending">待审批</span>
                <% } else if ("IN_USE".equals(st)) { %><span class="badge badge-borrowed">领用中</span>
                <% } else if ("RETURNED".equals(st)) { %><span class="badge badge-returned">已归还</span>
                <% } else if ("REJECTED".equals(st)) { %><span class="badge badge-rejected">已驳回</span>
                <% } else { %><span class="badge badge-normal">已处理</span><% } %>
            </td>
            <td class="nowrap"><%= h(x.get("apply_time")) %></td>
            <td><%= h(x.get("approver")) %></td>
            <td class="nowrap"><%= h(x.get("return_time")) %></td>
            <td class="ops">
                <% if ("PENDING".equals(st) && isPm) { %>
                <form method="post" action="<%= ctx %>/asset?action=approve&id=<%= x.get("id") %>" style="display:inline">
                    <button class="btn btn-sm btn-primary" type="submit">通过</button>
                </form>
                <form method="post" action="<%= ctx %>/asset?action=reject&id=<%= x.get("id") %>" style="display:inline">
                    <button class="btn btn-sm btn-danger" type="submit">驳回</button>
                </form>
                <% } %>
                <% if ("IN_USE".equals(st) && (uid.equals(x.get("user_id")) || isPm)) { %>
                <form method="post" action="<%= ctx %>/asset?action=giveBack&id=<%= x.get("id") %>" style="display:inline"
                      onsubmit="return confirm('确认登记归还？')">
                    <button class="btn btn-sm" type="submit">登记归还</button>
                </form>
                <% } %>
            </td>
        </tr>
        <% } %>
        </tbody>
    </table>
    <% } %>
</div>
<%@ include file="/WEB-INF/inc/foot.jspf" %>
