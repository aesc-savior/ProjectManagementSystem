<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,pm.util.*,java.util.*" %>
<% String pageTitle = "登录统计"; String active = "security"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%!
    private long n(Map<String, String> r, String k) {
        try {
            return Long.parseLong(r.get(k));
        } catch (Exception e) {
            return 0L;
        }
    }
%>
<%
    String secTab = "stats";
    Map<String, String> summary = (Map<String, String>) request.getAttribute("summary");
    if (summary == null) summary = SecurityDao.statsSummary("", "");
    Map<String, String> accountCounts = (Map<String, String>) request.getAttribute("accountCounts");
    if (accountCounts == null) accountCounts = SecurityDao.accountCounts();
    List<Map<String, String>> days = (List<Map<String, String>>) request.getAttribute("days");
    if (days == null) days = new ArrayList<Map<String, String>>();
    List<Map<String, String>> locations = (List<Map<String, String>>) request.getAttribute("locations");
    if (locations == null) locations = new ArrayList<Map<String, String>>();
    List<Map<String, String>> devices = (List<Map<String, String>>) request.getAttribute("devices");
    if (devices == null) devices = new ArrayList<Map<String, String>>();
    List<Map<String, String>> topUsers = (List<Map<String, String>>) request.getAttribute("topUsers");
    if (topUsers == null) topUsers = new ArrayList<Map<String, String>>();
    List<Map<String, String>> remoteLogins = (List<Map<String, String>>) request.getAttribute("remoteLogins");
    if (remoteLogins == null) remoteLogins = new ArrayList<Map<String, String>>();
    String from = (String) request.getAttribute("from");
    String to = (String) request.getAttribute("to");
    if (from == null) from = "";
    if (to == null) to = "";

    long total = n(summary, "total");
    long success = n(summary, "success");
    long failed = n(summary, "failed");
    long activeUsers = n(summary, "active_users");
    long remoteLoginsCount = n(summary, "remote_logins");
    double failureRate = (success + failed) == 0 ? 0 : failed * 100.0 / (success + failed);
    long maxDay = 1;
    for (Map<String, String> r : days) {
        maxDay = Math.max(maxDay, n(r, "success") + n(r, "failed"));
    }
%>
<style>
    .stat-cards { display:flex; gap:12px; flex-wrap:wrap; }
    .stat-card { flex:1 1 150px; background:#fff; border:1px solid var(--line); border-radius:8px; padding:14px 16px; }
    .stat-card .num { font-size:26px; font-weight:600; margin-top:4px; }
    .stat-card .lbl { color:#64748b; font-size:13px; }
    .bar-row { display:flex; align-items:center; gap:10px; margin:7px 0; }
    .bar-label { width:120px; text-align:right; color:#475569; font-size:13px; }
    .bar-track { flex:1; background:#eef2f7; border-radius:6px; height:16px; overflow:hidden; }
    .bar-fill { height:100%; background:#2563eb; border-radius:6px; }
    .bar-value { width:150px; font-size:12px; color:#64748b; }
</style>
<div class="page-title">
    <div>
        <h2>登录统计</h2>
        <div class="sub">
            口径：活跃账号=统计期内成功登录过的去重账号数；登录失败率=失败次数÷（成功+失败）；
            异地登录=成功登录中 IP 与上次成功登录不同的次数。
        </div>
    </div>
    <div class="flex">
        <a class="btn" href="<%= ctx %>/security?action=logins&from=<%= java.net.URLEncoder.encode(from, "UTF-8") %>&to=<%= java.net.URLEncoder.encode(to, "UTF-8") %>">查看明细</a>
        <a class="btn" href="<%= ctx %>/security?action=policy">安全策略</a>
    </div>
</div>
<%@ include file="/WEB-INF/security/tabs.jspf" %>

<div class="card">
    <form class="filters" method="get" action="<%= ctx %>/security">
        <input type="hidden" name="action" value="stats">
        <div class="field" style="width:150px">
            <label>开始日期</label>
            <input type="date" name="from" value="<%= h(from) %>">
        </div>
        <div class="field" style="width:150px">
            <label>结束日期</label>
            <input type="date" name="to" value="<%= h(to) %>">
        </div>
        <div class="field" style="width:100px">
            <label>&nbsp;</label>
            <button class="btn btn-primary" type="submit">查询</button>
        </div>
        <div class="field" style="width:80px">
            <label>&nbsp;</label>
            <a class="btn" href="<%= ctx %>/security?action=stats">重置</a>
        </div>
        <div class="field grow">
            <span class="muted">不填日期=全部记录；按天趋势最多展示最近 14 天。</span>
        </div>
    </form>
</div>

<div class="stat-cards">
    <div class="stat-card"><div class="lbl">活跃账号数</div><div class="num"><%= activeUsers %></div></div>
    <div class="stat-card"><div class="lbl">登录成功</div><div class="num" style="color:#059669"><%= success %></div></div>
    <div class="stat-card"><div class="lbl">登录失败</div><div class="num" style="color:#b91c1c"><%= failed %></div></div>
    <div class="stat-card"><div class="lbl">登录失败率</div><div class="num" style="color:#b91c1c"><%= String.format(java.util.Locale.ROOT, "%.1f", failureRate) %>%</div></div>
    <div class="stat-card"><div class="lbl">异地登录次数</div><div class="num" style="color:#b45309"><%= remoteLoginsCount %></div></div>
    <div class="stat-card"><div class="lbl">正常 / 停用账号</div><div class="num"><%= h(accountCounts.get("normal")) %> / <%= h(accountCounts.get("disabled")) %></div></div>
    <div class="stat-card"><div class="lbl">已过期账号</div><div class="num" style="color:#b45309"><%= h(accountCounts.get("expired")) %></div></div>
</div>
<div class="muted" style="margin:8px 0 0">
    勾稽：登录尝试总数 <b><%= total %></b> = 成功 <b><%= success %></b> + 失败 <b><%= failed %></b>；
    失败率按 <%= success + failed %> 次有效尝试计算。
</div>

<div class="card mt">
    <h3>按天趋势</h3>
    <% if (days.isEmpty()) { %>
    <div class="empty">统计期内没有登录记录。</div>
    <% } else { %>
    <table class="grid" style="margin-bottom:12px">
        <thead><tr><th>日期</th><th>成功</th><th>失败</th><th>失败率</th><th>异地</th><th>尝试总数</th></tr></thead>
        <tbody>
        <% for (Map<String, String> r : days) {
            long s = n(r, "success");
            long f = n(r, "failed");
            long dtotal = s + f;
        %>
        <tr>
            <td class="nowrap"><%= h(r.get("d")) %></td>
            <td><%= s %></td>
            <td><%= f %></td>
            <td><%= dtotal == 0 ? "0.0" : String.format(java.util.Locale.ROOT, "%.1f", f * 100.0 / dtotal) %>%</td>
            <td><%= n(r, "remote") %></td>
            <td><%= dtotal %></td>
        </tr>
        <% } %>
        </tbody>
    </table>
    <% for (Map<String, String> r : days) {
        long dtotal = n(r, "success") + n(r, "failed");
    %>
    <div class="bar-row">
        <div class="bar-label"><%= h(r.get("d")) %></div>
        <div class="bar-track"><div class="bar-fill" style="width:<%= Math.max(2, dtotal * 100 / maxDay) %>%"></div></div>
        <div class="bar-value"><%= dtotal %> 次（异地 <%= n(r, "remote") %>）</div>
    </div>
    <% } %>
    <% } %>
</div>

<div class="card">
    <h3>按地点分布</h3>
    <% if (locations.isEmpty()) { %>
    <div class="empty">暂无数据。</div>
    <% } else { %>
    <table class="grid">
        <thead><tr><th>地点</th><th>尝试总数</th><th>成功</th><th>失败</th><th>异地</th></tr></thead>
        <tbody>
        <% for (Map<String, String> r : locations) { %>
        <tr>
            <td><%= h(r.get("name")) %></td>
            <td><%= n(r, "total") %></td>
            <td><%= n(r, "success") %></td>
            <td><%= n(r, "failed") %></td>
            <td><%= n(r, "remote") %></td>
        </tr>
        <% } %>
        </tbody>
    </table>
    <% } %>
</div>

<div class="card">
    <h3>设备 Top10</h3>
    <% if (devices.isEmpty()) { %>
    <div class="empty">暂无数据。</div>
    <% } else { %>
    <table class="grid">
        <thead><tr><th>设备</th><th>尝试总数</th><th>成功</th><th>失败</th></tr></thead>
        <tbody>
        <% for (Map<String, String> r : devices) { %>
        <tr>
            <td><%= h(r.get("name")) %></td>
            <td><%= n(r, "total") %></td>
            <td><%= n(r, "success") %></td>
            <td><%= n(r, "failed") %></td>
        </tr>
        <% } %>
        </tbody>
    </table>
    <% } %>
</div>

<div class="card">
    <h3>账号登录排行</h3>
    <% if (topUsers.isEmpty()) { %>
    <div class="empty">暂无数据。</div>
    <% } else { %>
    <table class="grid">
        <thead><tr><th>账号</th><th>姓名</th><th>尝试总数</th><th>成功</th><th>失败</th><th>异地</th></tr></thead>
        <tbody>
        <% for (Map<String, String> r : topUsers) { %>
        <tr>
            <td class="mono"><%= h(r.get("account")) %></td>
            <td><%= h(r.get("user_name")) %></td>
            <td><%= n(r, "total") %></td>
            <td><%= n(r, "success") %></td>
            <td><%= n(r, "failed") %></td>
            <td><%= n(r, "remote") %></td>
        </tr>
        <% } %>
        </tbody>
    </table>
    <% } %>
</div>

<div class="card">
    <h3>异地登录事件</h3>
    <% if (remoteLogins.isEmpty()) { %>
    <div class="empty">统计期内没有异地登录记录。</div>
    <% } else { %>
    <table class="grid">
        <thead><tr><th>时间</th><th>账号</th><th>IP</th><th>地点</th><th>设备</th><th>操作</th></tr></thead>
        <tbody>
        <% for (Map<String, String> r : remoteLogins) { %>
        <tr>
            <td class="nowrap"><%= h(r.get("login_time")) %></td>
            <td class="mono"><%= h(r.get("login_id")) %></td>
            <td class="mono"><%= h(r.get("login_ip")) %></td>
            <td><%= h(r.get("location")) %></td>
            <td><%= h(r.get("device")) %></td>
            <td class="ops"><a class="btn btn-sm" href="<%= ctx %>/security?action=loginDetail&id=<%= h(r.get("id")) %>">详情</a></td>
        </tr>
        <% } %>
        </tbody>
    </table>
    <% } %>
</div>
<%@ include file="/WEB-INF/inc/foot.jspf" %>
