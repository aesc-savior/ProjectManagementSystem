<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,java.util.*" %>
<% String pageTitle = "日志统计"; String active = "log"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%
    Map<String, String> summary = (Map<String, String>) request.getAttribute("summary");
    if (summary == null) summary = new HashMap<String, String>();
    List<Map<String, String>> actions = (List<Map<String, String>>) request.getAttribute("actions");
    if (actions == null) actions = new ArrayList<Map<String, String>>();
    List<Map<String, String>> results = (List<Map<String, String>>) request.getAttribute("results");
    if (results == null) results = new ArrayList<Map<String, String>>();
    List<Map<String, String>> days = (List<Map<String, String>>) request.getAttribute("days");
    if (days == null) days = new ArrayList<Map<String, String>>();
    List<Map<String, String>> users = (List<Map<String, String>>) request.getAttribute("users");
    if (users == null) users = new ArrayList<Map<String, String>>();

    String fUser = (String) request.getAttribute("fUser");
    String fFrom = (String) request.getAttribute("fFrom");
    String fTo = (String) request.getAttribute("fTo");
    if (fUser == null) fUser = "";
    if (fFrom == null) fFrom = "";
    if (fTo == null) fTo = "";

    long total = Long.parseLong(summary.get("total"));
    long failed = Long.parseLong(summary.get("failed"));
    long success = total - failed;
    long loginFail = Long.parseLong(summary.get("login_fail"));
    long login = Long.parseLong(summary.get("login"));
    long logout = Long.parseLong(summary.get("logout"));

    long maxAction = 1;
    for (Map<String, String> r : actions) {
        long n = Long.parseLong(r.get("cnt"));
        if (n > maxAction) maxAction = n;
    }
    long maxDay = 1;
    for (Map<String, String> r : days) {
        long n = Long.parseLong(r.get("cnt"));
        if (n > maxDay) maxDay = n;
    }
    long maxUser = 1;
    for (Map<String, String> r : users) {
        long n = Long.parseLong(r.get("cnt"));
        if (n > maxUser) maxUser = n;
    }
%>
<style>
    .stat-cards { display: flex; gap: 12px; flex-wrap: wrap; }
    .stat-card { flex: 1 1 140px; background: #fff; border: 1px solid var(--line); border-radius: 8px; padding: 14px 16px; }
    .stat-card .num { font-size: 24px; font-weight: 600; margin-top: 4px; }
    .stat-card .lbl { color: #64748b; font-size: 13px; }
    .bar-row { display: flex; align-items: center; gap: 10px; margin: 6px 0; }
    .bar-label { width: 120px; text-align: right; color: #475569; font-size: 13px; }
    .bar-track { flex: 1; background: #eef2f7; border-radius: 6px; height: 16px; overflow: hidden; }
    .bar-fill { height: 100%; background: #2563eb; border-radius: 6px; }
    .bar-fill.fail { background: #dc2626; }
    .bar-value { width: 130px; font-size: 12px; color: #64748b; }
</style>

<div class="page-title">
    <div>
        <h2>日志统计</h2>
        <div class="sub">按时间范围/操作人汇总；动作、结果、按天趋势与操作人排行均来自同一张操作日志表。</div>
    </div>
    <div class="flex">
        <a class="btn" href="<%= ctx %>/log?action=list">返回日志列表</a>
    </div>
</div>

<div class="card">
    <form class="filters" method="get" action="<%= ctx %>/log">
        <input type="hidden" name="action" value="stat">
        <div class="field" style="width:150px">
            <label>开始日期</label>
            <input type="date" name="from" value="<%= h(fFrom) %>">
        </div>
        <div class="field" style="width:150px">
            <label>结束日期</label>
            <input type="date" name="to" value="<%= h(fTo) %>">
        </div>
        <div class="field" style="width:150px">
            <label>操作人</label>
            <input type="text" name="fUser" value="<%= h(fUser) %>" placeholder="姓名">
        </div>
        <div class="field" style="width:100px">
            <label>&nbsp;</label>
            <button class="btn btn-primary" type="submit">查询</button>
        </div>
        <div class="field" style="width:80px">
            <label>&nbsp;</label>
            <a class="btn" href="<%= ctx %>/log?action=stat">重置</a>
        </div>
    </form>
</div>

<div class="stat-cards">
    <div class="stat-card"><div class="lbl">日志总数</div><div class="num"><%= total %></div></div>
    <div class="stat-card"><div class="lbl">成功</div><div class="num" style="color:#059669"><%= success %></div></div>
    <div class="stat-card"><div class="lbl">失败</div><div class="num" style="color:#b91c1c"><%= failed %></div></div>
    <div class="stat-card"><div class="lbl">登录失败</div><div class="num" style="color:#b91c1c"><%= loginFail %></div></div>
    <div class="stat-card"><div class="lbl">登录 / 退出</div><div class="num"><%= login %> / <%= logout %></div></div>
</div>

<div class="card mt">
    <h3>按动作统计</h3>
    <% if (actions.isEmpty()) { %>
    <div class="empty">没有日志数据。</div>
    <% } else { %>
    <table class="grid" style="margin-bottom:12px">
        <thead><tr><th>动作</th><th style="width:90px">次数</th><th style="width:90px">失败</th><th style="width:90px">占比</th></tr></thead>
        <tbody>
        <% for (Map<String, String> r : actions) {
            long n = Long.parseLong(r.get("cnt"));
            long f = Long.parseLong(r.get("failed"));
        %>
        <tr>
            <td><%= h(LogDao.actionText(r.get("action"))) %></td>
            <td><%= n %></td>
            <td><%= f %></td>
            <td><%= total == 0 ? "0" : String.valueOf(Math.round(n * 1000.0 / total) / 10.0) %>%</td>
        </tr>
        <% } %>
        </tbody>
    </table>
    <% for (Map<String, String> r : actions) {
        long n = Long.parseLong(r.get("cnt"));
    %>
    <div class="bar-row">
        <div class="bar-label"><%= h(LogDao.actionText(r.get("action"))) %></div>
        <div class="bar-track"><div class="bar-fill" style="width:<%= Math.max(2, n * 100 / maxAction) %>%"></div></div>
        <div class="bar-value"><%= n %> 次</div>
    </div>
    <% } %>
    <% } %>
</div>

<div class="card">
    <h3>按结果统计</h3>
    <% if (results.isEmpty()) { %>
    <div class="empty">没有日志数据。</div>
    <% } else { %>
    <% for (Map<String, String> r : results) {
        long n = Long.parseLong(r.get("cnt"));
        boolean bad = "FAILED".equals(r.get("result"));
        int pct = total == 0 ? 0 : (int) Math.round(n * 100.0 / total);
    %>
    <div class="bar-row">
        <div class="bar-label"><%= bad ? "失败" : "成功" %></div>
        <div class="bar-track"><div class="bar-fill <%= bad ? "fail" : "" %>" style="width:<%= Math.max(pct, 2) %>%"></div></div>
        <div class="bar-value"><%= n %> 次（<%= pct %>%）</div>
    </div>
    <% } %>
    <% } %>
</div>

<div class="card">
    <h3>按天趋势（最近 14 天）</h3>
    <% if (days.isEmpty()) { %>
    <div class="empty">没有日志数据。</div>
    <% } else { %>
    <% for (Map<String, String> r : days) {
        long n = Long.parseLong(r.get("cnt"));
        long f = Long.parseLong(r.get("failed"));
    %>
    <div class="bar-row">
        <div class="bar-label"><%= h(r.get("d")) %></div>
        <div class="bar-track"><div class="bar-fill" style="width:<%= Math.max(2, n * 100 / maxDay) %>%"></div></div>
        <div class="bar-value"><%= n %> 条<%= f > 0 ? "（失败 " + f + "）" : "" %></div>
    </div>
    <% } %>
    <% } %>
</div>

<div class="card">
    <h3>操作人 Top10</h3>
    <% if (users.isEmpty()) { %>
    <div class="empty">没有日志数据。</div>
    <% } else { %>
    <table class="grid">
        <thead><tr><th>操作人</th><th style="width:90px">操作次数</th><th style="width:110px">其中登录失败</th></tr></thead>
        <tbody>
        <% for (Map<String, String> r : users) {
            long n = Long.parseLong(r.get("cnt"));
            long f = Long.parseLong(r.get("login_fail"));
        %>
        <tr>
            <td><%= h(r.get("user_name")) %></td>
            <td><%= n %></td>
            <td><%= f %></td>
        </tr>
        <% } %>
        </tbody>
    </table>
    <% } %>
</div>
<%@ include file="/WEB-INF/inc/foot.jspf" %>
