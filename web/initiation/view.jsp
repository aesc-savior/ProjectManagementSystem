<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="java.util.*" %>
<% String pageTitle = "立项详情"; String active = "initiation"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%
    Map<String, String> row = (Map<String, String>) request.getAttribute("row");
    List<Map<String, String>> approvals = (List<Map<String, String>>) request.getAttribute("approvals");
    if (approvals == null) approvals = new ArrayList<Map<String, String>>();
    boolean canApprove = Boolean.TRUE.equals(request.getAttribute("canApprove"));
    String st = row.get("status");
    String badge = "APPROVED".equals(st) ? "badge-approved"
            : ("REJECTED".equals(st) ? "badge-rejected" : "badge-pending");
%>
<div class="page-title">
    <div>
        <h2><%= h(row.get("init_no")) %> <%= h(row.get("title")) %>
            <span class="badge <%= badge %>"><%= h(pm.dao.InitiationDao.statusText(st)) %></span>
        </h2>
        <div class="sub">
            <%= typeText(row.get("project_type")) %> · 申请部门 <%= h(row.get("dept")) %>
            · 申请人 <%= h(row.get("applicant")) %> · <%= h(row.get("create_time")) %>
        </div>
    </div>
    <div class="flex">
        <a class="btn" href="<%= ctx %>/initiation?action=list">返回列表</a>
        <a class="btn" href="<%= ctx %>/initiation?action=print&id=<%= row.get("id") %>" target="_blank">打印审批单</a>
    </div>
</div>

<div class="stats">
    <div class="stat">
        <div class="label">预算</div>
        <div class="value"><%= h(row.get("budget")) %></div>
        <div class="hint">元</div>
    </div>
    <div class="stat">
        <div class="label">项目类型</div>
        <div class="value" style="font-size:20px"><%= h(typeText(row.get("project_type"))) %></div>
        <div class="hint">按类型与年度统计见列表页入口</div>
    </div>
    <div class="stat">
        <div class="label">审批记录</div>
        <div class="value"><%= approvals.size() %></div>
        <div class="hint">含提交与审批</div>
    </div>
</div>

<div class="card">
    <h3>基本信息</h3>
    <table class="grid">
        <tbody>
        <tr><th style="width:120px">立项编号</th><td><%= h(row.get("init_no")) %></td>
            <th style="width:120px">申请时间</th><td><%= h(row.get("create_time")) %></td></tr>
        <tr><th>项目类型</th><td><%= h(typeText(row.get("project_type"))) %></td>
            <th>申请部门</th><td><%= h(row.get("dept")) %></td></tr>
        <tr><th>预算</th><td><%= h(row.get("budget")) %> 元</td>
            <th>申请人</th><td><%= h(row.get("applicant")) %></td></tr>
        <tr><th>审批状态</th><td><%= h(pm.dao.InitiationDao.statusText(st)) %></td>
            <th>附件</th><td>
                <% if (row.get("attach_name") != null && !row.get("attach_name").isEmpty()) { %>
                <a href="<%= ctx %>/initiation?action=attach&id=<%= row.get("id") %>"><%= h(row.get("attach_name")) %></a>
                <% } else { %>无<% } %>
            </td></tr>
        <tr><th>审批人</th><td><%= h(row.get("approver")) %></td>
            <th>审批时间</th><td><%= h(row.get("approve_time")) %></td></tr>
        <tr><th>审批意见</th><td colspan="3"><%= h(row.get("opinion")) %></td></tr>
        </tbody>
    </table>
    <div class="hint" style="margin-top:10px">立项理由：<%= h(row.get("reason")) %></div>
</div>

<div class="card">
    <h3>审批记录（<%= approvals.size() %>）</h3>
    <% if (approvals.isEmpty()) { %>
    <div class="empty">暂无审批记录。</div>
    <% } else { %>
    <table class="grid">
        <thead><tr><th>时间</th><th>动作</th><th>意见</th><th>操作人</th></tr></thead>
        <tbody>
        <% for (Map<String, String> a : approvals) {
            String act = a.get("action");
            String actText = "SUBMIT".equals(act) ? "提交"
                    : ("APPROVED".equals(act) ? "通过" : ("REJECTED".equals(act) ? "驳回" : act));
        %>
        <tr>
            <td class="nowrap"><%= h(a.get("create_time")) %></td>
            <td><%= h(actText) %></td>
            <td><%= h(a.get("opinion")) %></td>
            <td><%= h(a.get("operator")) %></td>
        </tr>
        <% } %>
        </tbody>
    </table>
    <% } %>
</div>

<% if (canApprove) { %>
<div class="card">
    <h3>审批</h3>
    <form method="post" action="<%= ctx %>/initiation?action=approve">
        <input type="hidden" name="id" value="<%= row.get("id") %>">
        <div class="field">
            <label>审批结论</label>
            <select name="decision">
                <option value="APPROVED">通过</option>
                <option value="REJECTED">驳回</option>
            </select>
        </div>
        <div class="field" style="margin-top:10px">
            <label>审批意见</label>
            <textarea name="opinion" rows="3" maxlength="500" placeholder="填写审批意见"></textarea>
        </div>
        <div class="flex" style="margin-top:10px">
            <button class="btn btn-primary" type="submit">提交审批</button>
        </div>
    </form>
</div>
<% } %>
<%@ include file="/WEB-INF/inc/foot.jspf" %>
