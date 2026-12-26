<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,java.util.*" %>
<% String pageTitle = "变更申请详情"; String active = "change"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%!
    private String changeActionText(String a) {
        if ("ADD".equals(a)) return "新增";
        if ("UPDATE".equals(a)) return "修改";
        if ("DELETE".equals(a)) return "删除";
        return a;
    }
%>
<%
    Map<String, String> row = (Map<String, String>) request.getAttribute("row");
    if (row == null) {
        response.sendRedirect(ctx + "/change?action=list");
        return;
    }
    List<Map<String, String>> logs = (List<Map<String, String>>) request.getAttribute("logs");
    if (logs == null) logs = new ArrayList<Map<String, String>>();
    List<Map<String, String>> chain = (List<Map<String, String>>) request.getAttribute("chain");
    if (chain == null) chain = new ArrayList<Map<String, String>>();
    String myUid = (String) session.getAttribute("uid");
    if (myUid == null) myUid = "";

    String status = row.get("status");
    boolean draft = "DRAFT".equals(status);
    boolean canEditRow = isPm || myUid.equals(row.get("applicant_id"));
    long refs = 0;
    try { refs = Long.parseLong(row.get("ref_count")); } catch (Exception ignore) {}

    String scope = row.get("scope_desc") == null ? "" : row.get("scope_desc");
    String impact = row.get("impact") == null ? "" : row.get("impact");

    String chainHint = "审批链尚未生成";
    if (!chain.isEmpty()) {
        boolean hasCurrent = false;
        for (Map<String, String> c : chain) {
            if ("CURRENT".equals(c.get("status"))) {
                String an = c.get("approver_name") == null ? "" : c.get("approver_name");
                chainHint = "当前环节：" + c.get("node_name") + (an.isEmpty() ? "" : "（" + an + "）");
                hasCurrent = true;
            }
        }
        if (!hasCurrent) {
            if ("APPROVED".equals(status)) chainHint = "审批链已完成，变更已归档生效";
            else if ("REJECTED".equals(status)) chainHint = "审批链已终止：审批驳回";
            else if (draft) chainHint = "当前环节：草稿待提交";
            else chainHint = "审批链进行中";
        }
    }
%>
<div class="page-title">
    <div>
        <h2>变更申请详情</h2>
        <div class="sub">
            编号 <b><%= h(row.get("change_no")) %></b> ·
            <span class="<%= ChangeDao.statusBadge(status) %>"><%= h(ChangeDao.statusText(status)) %></span>
            <% if (!draft) { %> · 已提交的变更不可修改、不可删除<% } %>
        </div>
    </div>
    <div class="flex">
        <a class="btn" href="<%= ctx %>/change?action=list">返回变更列表</a>
        <a class="btn" href="<%= ctx %>/change?action=print&id=<%= h(row.get("id")) %>" target="_blank">打印审批单</a>
        <% if (draft && canEditRow) { %>
        <a class="btn btn-primary" href="<%= ctx %>/change?action=editForm&id=<%= h(row.get("id")) %>">修改范围/影响评估</a>
        <% } %>
        <% if (draft && canEditRow) { %>
        <form method="post" action="<%= ctx %>/change?action=delete" style="display:inline"
              onsubmit="return confirm('确认删除该变更草稿？只有未提交且未被引用的草稿可以删除。')">
            <input type="hidden" name="id" value="<%= h(row.get("id")) %>">
            <button class="btn btn-danger" type="submit">删除草稿</button>
        </form>
        <% } %>
    </div>
</div>

<div class="card">
    <table class="grid">
        <tbody>
        <tr>
            <th style="width:130px">变更编号</th>
            <td><%= h(row.get("change_no")) %></td>
            <th style="width:130px">当前状态</th>
            <td>
                <span class="<%= ChangeDao.statusBadge(status) %>"><%= h(ChangeDao.statusText(status)) %></span>
                <% if (refs > 0) { %>
                <span class="badge badge-disabled" title="已被其他单据引用，草稿不可删除">已被引用 <%= refs %> 次</span>
                <% } %>
            </td>
        </tr>
        <tr>
            <th>所属项目</th>
            <td><%= h(row.get("project_no")) %> <%= h(row.get("project_name")) %></td>
            <th>变更类型</th>
            <td><%= h(ChangeDao.typeText(row.get("change_type"))) %></td>
        </tr>
        <tr>
            <th>变更标题</th>
            <td colspan="3"><%= h(row.get("title")) %></td>
        </tr>
        <tr>
            <th>申请原因</th>
            <td colspan="3"><div style="white-space:pre-wrap"><%= h(row.get("reason")) %></div></td>
        </tr>
        <tr>
            <th>变更范围说明</th>
            <td colspan="3">
                <% if (scope.trim().isEmpty()) { %><span class="hint">未填写（可在草稿阶段点「修改范围/影响评估」补充）</span>
                <% } else { %><div style="white-space:pre-wrap"><%= h(scope) %></div><% } %>
            </td>
        </tr>
        <tr>
            <th>影响评估</th>
            <td colspan="3">
                <% if (impact.trim().isEmpty()) { %><span class="hint">未填写</span>
                <% } else { %><div style="white-space:pre-wrap"><%= h(impact) %></div><% } %>
            </td>
        </tr>
        <tr>
            <th>申请人</th>
            <td><%= h(row.get("applicant_name")) %></td>
            <th>创建时间</th>
            <td><%= h(row.get("create_time")) %></td>
        </tr>
        <tr>
            <th>最后修改</th>
            <td><%= h(row.get("update_time")) %></td>
            <th>提交时间</th>
            <td><%= h(row.get("submit_time")) %></td>
        </tr>
        </tbody>
    </table>
</div>

<div class="card">
    <h3 style="margin:0 0 10px;font-size:15px">
        审批链
        <span class="hint" style="font-weight:400;font-size:12px;margin-left:8px"><%= h(chainHint) %></span>
    </h3>
    <% if (chain.isEmpty()) { %>
    <div class="empty">暂无审批链节点</div>
    <% } else { %>
    <table class="grid">
        <thead>
        <tr>
            <th style="width:70px">环节</th>
            <th style="width:140px">审批节点</th>
            <th style="width:130px">审批人</th>
            <th style="width:100px">状态</th>
            <th style="width:170px">处理时间</th>
            <th>审批意见 / 说明</th>
        </tr>
        </thead>
        <tbody>
        <% for (Map<String, String> c : chain) {
            String approver = c.get("approver_name") == null ? "" : c.get("approver_name");
            String handleTime = c.get("handle_time") == null ? "" : c.get("handle_time");
            String opinion = c.get("opinion") == null ? "" : c.get("opinion");
        %>
        <tr>
            <td>第 <%= h(c.get("step_no")) %> 步</td>
            <td><%= h(c.get("node_name")) %></td>
            <td><%= approver.isEmpty() ? "—" : h(approver) %></td>
            <td><span class="<%= ChangeDao.approvalBadge(c.get("status")) %>"><%= h(ChangeDao.approvalStatusText(c.get("status"))) %></span></td>
            <td><%= handleTime.isEmpty() ? "—" : h(handleTime) %></td>
            <td><%= opinion.isEmpty() ? "—" : h(opinion) %></td>
        </tr>
        <% } %>
        </tbody>
    </table>
    <% } %>
</div>

<div class="card">
    <h3 style="margin:0 0 10px;font-size:15px">操作留痕</h3>
    <% if (logs.isEmpty()) { %>
    <div class="empty">暂无留痕记录</div>
    <% } else { %>
    <table class="grid">
        <thead>
        <tr>
            <th style="width:160px">时间</th>
            <th style="width:110px">操作人</th>
            <th style="width:70px">动作</th>
            <th style="width:70px">结果</th>
            <th>详情</th>
        </tr>
        </thead>
        <tbody>
        <% for (Map<String, String> l : logs) {
            boolean failed = "FAILED".equals(l.get("result"));
        %>
        <tr>
            <td><%= h(l.get("create_time")) %></td>
            <td><%= h(l.get("user_name")) %></td>
            <td><%= h(changeActionText(l.get("action"))) %></td>
            <td><span class="<%= failed ? "badge badge-rejected" : "badge badge-approved" %>"><%= failed ? "失败" : "成功" %></span></td>
            <td><%= h(l.get("detail")) %></td>
        </tr>
        <% } %>
        </tbody>
    </table>
    <% } %>
</div>
<%@ include file="/WEB-INF/inc/foot.jspf" %>
