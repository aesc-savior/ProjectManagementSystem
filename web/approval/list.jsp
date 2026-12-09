<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,java.util.*" %>
<% String pageTitle = "审批中心"; String active = "approval"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%
    List<Map<String, String>> pending = (List<Map<String, String>>) request.getAttribute("pending");
    List<Map<String, String>> mine = (List<Map<String, String>>) request.getAttribute("mine");
    List<Map<String, String>> done = (List<Map<String, String>>) request.getAttribute("done");
    if (pending == null) pending = new ArrayList<Map<String, String>>();
    if (mine == null) mine = new ArrayList<Map<String, String>>();
    if (done == null) done = new ArrayList<Map<String, String>>();
    Object pcObj = request.getAttribute("pendingCount");
    long pendingCount = pcObj == null ? pending.size() : (Long) pcObj;
    Object dcObj = request.getAttribute("doneCount");
    long doneCount = dcObj == null ? done.size() : (Long) dcObj;
%>
<div class="page-title">
    <div>
        <h2>审批中心</h2>
        <div class="sub">待我审批 <b><%= pendingCount %></b> 条，已办 <b><%= doneCount %></b> 条；驳回必须填写意见，通过后任务截止日自动更新。</div>
    </div>
</div>

<div class="card">
    <h3>待我审批</h3>
    <% if (pending.isEmpty()) { %>
    <div class="empty">没有待审批事项。</div>
    <% } else { %>
    <% if (pendingCount > pending.size()) { %>
    <div class="alert alert-info">共 <%= pendingCount %> 条待办，当前仅显示最近 <%= pending.size() %> 条。</div>
    <% } %>
    <table class="grid">
        <thead><tr><th>申请</th><th>申请人</th><th>说明</th><th>申请内容</th><th>提交时间</th><th>处理</th></tr></thead>
        <tbody>
        <% for (Map<String, String> r : pending) {
            boolean isFine = "FINE_REDUCE".equals(r.get("biz_type"));
        %>
        <tr>
            <td>
                <%= h(r.get("title")) %>
                <% if (!r.get("project_name").isEmpty()) { %><div class="hint"><%= h(r.get("project_name")) %></div><% } %>
            </td>
            <td><%= h(r.get("applicant")) %></td>
            <td><%= h(r.get("detail")) %></td>
            <td class="nowrap">
                <% if (isFine) { %>
                <span class="badge">罚款减免</span>
                <% } else { %>
                <%= r.get("old_date").isEmpty() ? "—" : h(r.get("old_date")) %> → <b><%= h(r.get("new_date")) %></b>
                <% } %>
            </td>
            <td class="nowrap"><%= h(r.get("create_time")) %></td>
            <td>
                <form class="flex" method="post" action="<%= ctx %>/approval?action=decide&id=<%= r.get("id") %>">
                    <input type="text" name="opinion" placeholder="审批意见" style="width:150px;padding:3px 6px">
                    <button class="btn btn-sm btn-primary" type="submit" name="decision" value="approve">通过</button>
                    <button class="btn btn-sm btn-danger" type="submit" name="decision" value="reject">驳回</button>
                    <div class="hint" style="width:100%;margin-top:4px">
                        快捷意见：
                        <a href="javascript:;" onclick="fillOpinion(this,'同意')">同意</a> ·
                        <a href="javascript:;" onclick="fillOpinion(this,'材料不全，请补充后重新提交')">材料不全</a> ·
                        <a href="javascript:;" onclick="fillOpinion(this,'超出本次范围，请与项目经理确认')">超出范围</a>
                        <% if (isFine) { %>
                        · <a href="javascript:;" onclick="fillOpinion(this,'情况属实，同意减免')">同意减免</a>
                        <% } %>
                    </div>
                </form>
            </td>
        </tr>
        <% } %>
        </tbody>
    </table>
    <% } %>
</div>

<div class="card">
    <h3>我发起的</h3>
    <% if (mine.isEmpty()) { %>
    <div class="empty">你还没有发起过审批。</div>
    <% } else { %>
    <table class="grid">
        <thead><tr><th>申请</th><th>类型</th><th>新截止日</th><th>状态</th><th>审批人</th><th>意见</th><th>审批时间</th></tr></thead>
        <tbody>
        <% for (Map<String, String> r : mine) { %>
        <tr>
            <td><%= h(r.get("title")) %></td>
            <td><%= "FINE_REDUCE".equals(r.get("biz_type")) ? "罚款减免" : "任务延期" %></td>
            <td class="nowrap"><%= h(r.get("new_date")).isEmpty() ? "—" : h(r.get("new_date")) %></td>
            <td><span class="<%= approvalBadge(r.get("status")) %>"><%= approvalText(r.get("status")) %></span></td>
            <td><%= h(r.get("approver_name")) %></td>
            <td><%= h(r.get("opinion")) %></td>
            <td class="nowrap"><%= h(r.get("approve_time")) %></td>
        </tr>
        <% } %>
        </tbody>
    </table>
    <% } %>
</div>

<div class="card">
    <h3>已办 <span class="hint">（共 <%= doneCount %> 条，显示最近 <%= done.size() %> 条）</span></h3>
    <% if (done.isEmpty()) { %>
    <div class="empty">还没有处理过审批事项。</div>
    <% } else { %>
    <table class="grid">
        <thead><tr><th>申请</th><th>类型</th><th>申请人</th><th>结果</th><th>我的意见</th><th>审批时间</th></tr></thead>
        <tbody>
        <% for (Map<String, String> r : done) { %>
        <tr>
            <td><%= h(r.get("title")) %></td>
            <td><%= "FINE_REDUCE".equals(r.get("biz_type")) ? "罚款减免" : "任务延期" %></td>
            <td><%= h(r.get("applicant")) %></td>
            <td><span class="<%= approvalBadge(r.get("status")) %>"><%= approvalText(r.get("status")) %></span></td>
            <td><%= h(r.get("opinion")) %></td>
            <td class="nowrap"><%= h(r.get("approve_time")) %></td>
        </tr>
        <% } %>
        </tbody>
    </table>
    <% } %>
</div>

<script>
    function fillOpinion(el, text) {
        var form = el.form || (el.closest ? el.closest('form') : null);
        if (!form) return;
        var input = form.querySelector('input[name=opinion]');
        if (input) {
            input.value = text;
            input.focus();
        }
    }
</script>
<%@ include file="/WEB-INF/inc/foot.jspf" %>
