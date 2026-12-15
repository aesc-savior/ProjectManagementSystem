<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="java.util.*" %>
<% String pageTitle = "消息收发记录"; String active = "remind"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%
    List<Map<String, String>> rows = (List<Map<String, String>>) request.getAttribute("rows");
    if (rows == null) rows = new ArrayList<Map<String, String>>();
    String fType = (String) request.getAttribute("fType");
    String fState = (String) request.getAttribute("fState");
    String fFrom = (String) request.getAttribute("fFrom");
    String fTo = (String) request.getAttribute("fTo");
    if (fType == null) fType = "";
    if (fState == null) fState = "";
    if (fFrom == null) fFrom = "";
    if (fTo == null) fTo = "";
%>
<div class="page-title">
    <div>
        <h2>消息收发记录</h2>
        <div class="sub">
            共 <b><%= rows.size() %></b> 条；可按类型、状态、时间筛选。失败消息标红，可点「重发」。
        </div>
    </div>
    <div class="flex">
        <a class="btn" href="<%= ctx %>/remind?action=list">返回站内提醒</a>
    </div>
</div>

<div class="card">
    <form class="filters" method="get" action="<%= ctx %>/remind">
        <input type="hidden" name="action" value="records">
        <div class="field">
            <label>类型</label>
            <select name="type">
                <option value="">全部</option>
                <option value="WEEKLY" <%= "WEEKLY".equals(fType) ? "selected" : "" %>>周报催交</option>
                <option value="MEETING" <%= "MEETING".equals(fType) ? "selected" : "" %>>会议</option>
                <option value="TASK" <%= "TASK".equals(fType) ? "selected" : "" %>>任务评论@</option>
                <option value="TODO" <%= "TODO".equals(fType) ? "selected" : "" %>>待办</option>
                <option value="PROJECT" <%= "PROJECT".equals(fType) ? "selected" : "" %>>项目</option>
            </select>
        </div>
        <div class="field">
            <label>状态</label>
            <select name="state">
                <option value="">全部</option>
                <option value="0" <%= "0".equals(fState) ? "selected" : "" %>>未读</option>
                <option value="1" <%= "1".equals(fState) ? "selected" : "" %>>已读</option>
                <option value="FAILED" <%= "FAILED".equals(fState) ? "selected" : "" %>>失败 / 待发送</option>
            </select>
        </div>
        <div class="field">
            <label>开始日期</label>
            <input type="date" name="from" value="<%= h(fFrom) %>">
        </div>
        <div class="field">
            <label>结束日期</label>
            <input type="date" name="to" value="<%= h(fTo) %>">
        </div>
        <div class="field" style="width:100px">
            <label>&nbsp;</label>
            <button class="btn btn-primary" type="submit">查询</button>
        </div>
    </form>
</div>

<div class="card">
    <% if (rows.isEmpty()) { %>
    <div class="empty">没有符合条件的消息记录。</div>
    <% } else { %>
    <table class="grid">
        <thead>
        <tr><th>时间</th><th>类型</th><th>标题</th><th>内容</th><th>站内</th><th>渠道状态</th><th>操作</th></tr>
        </thead>
        <tbody>
        <% for (Map<String, String> r : rows) {
            String type = r.get("type");
            String typeText = "WEEKLY".equals(type) ? "周报催交"
                    : ("MEETING".equals(type) ? "会议"
                    : ("TASK".equals(type) ? "任务@"
                    : ("TODO".equals(type) ? "待办"
                    : ("PROJECT".equals(type) ? "项目" : type))));
            boolean read = "1".equals(r.get("read_flag"));
            String st = r.get("wechat_status");
            boolean failed = "FAILED".equals(st);
            String stText = "SENT".equals(st) ? "已发送"
                    : ("SKIPPED".equals(st) ? "已跳过"
                    : ("PENDING".equals(st) ? "待发送" : st));
        %>
        <tr>
            <td class="nowrap"><%= h(r.get("create_time")) %></td>
            <td><%= h(typeText) %></td>
            <td><%= h(r.get("title")) %></td>
            <td><%= h(r.get("content")) %></td>
            <td><%= read ? "已读" : "未读" %></td>
            <td><span class="<%= failed ? "badge badge-rejected" : "badge badge-normal" %>"><%= h(stText) %></span></td>
            <td class="ops">
                <% if (failed) { %>
                <form method="post" action="<%= ctx %>/remind?action=resend" style="display:inline">
                    <input type="hidden" name="id" value="<%= r.get("id") %>">
                    <button class="btn btn-sm btn-primary" type="submit">重发</button>
                </form>
                <% } else { %>—<% } %>
            </td>
        </tr>
        <% } %>
        </tbody>
    </table>
    <% } %>
</div>
<%@ include file="/WEB-INF/inc/foot.jspf" %>
