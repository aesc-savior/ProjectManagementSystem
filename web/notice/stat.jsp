<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,java.util.*" %>
<% String pageTitle = "公告统计"; String active = "notice"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%
    List<Map<String, String>> rows = (List<Map<String, String>>) request.getAttribute("rows");
    if (rows == null) rows = new ArrayList<Map<String, String>>();
    List<Map<String, String>> projects = (List<Map<String, String>>) request.getAttribute("projects");
    if (projects == null) projects = new ArrayList<Map<String, String>>();
    String fProjectId = (String) request.getAttribute("fProjectId");
    String fFrom = (String) request.getAttribute("fFrom");
    String fTo = (String) request.getAttribute("fTo");
    if (fProjectId == null) fProjectId = "";
    if (fFrom == null) fFrom = "";
    if (fTo == null) fTo = "";

    long sumRecipients = 0, sumSigned = 0, sumViewed = 0;
    for (Map<String, String> r : rows) {
        sumRecipients += Long.parseLong(r.get("recipients"));
        sumSigned += Long.parseLong(r.get("signed"));
        sumViewed += Long.parseLong(r.get("viewed"));
    }
    int avgSign = sumRecipients == 0 ? 0 : (int) Math.round(sumSigned * 100.0 / sumRecipients);
    int avgView = sumRecipients == 0 ? 0 : (int) Math.round(sumViewed * 100.0 / sumRecipients);
%>
<style>
    .stat-cards { display: flex; gap: 12px; flex-wrap: wrap; }
    .stat-card { flex: 1 1 150px; background: #fff; border: 1px solid var(--line); border-radius: 8px; padding: 14px 16px; }
    .stat-card .num { font-size: 24px; font-weight: 600; margin-top: 4px; }
    .stat-card .lbl { color: #64748b; font-size: 13px; }
    .rate { display: flex; align-items: center; gap: 8px; min-width: 160px; }
    .rate .track { flex: 1; height: 12px; background: #eef2f7; border-radius: 6px; overflow: hidden; }
    .rate .fill { height: 100%; background: #2563eb; }
    .rate .fill.view { background: #0d9488; }
</style>

<div class="page-title">
    <div>
        <h2>公告统计</h2>
        <div class="sub">签收率 = 已签收 / 范围内人数；阅读率 = 打开过详情的人数 / 范围内人数。数值与“未签收名单”页一致。</div>
    </div>
    <a class="btn" href="<%= ctx %>/notice?action=list">返回公告列表</a>
</div>

<div class="card">
    <form class="filters" method="get" action="<%= ctx %>/notice">
        <input type="hidden" name="action" value="stat">
        <div class="field" style="width:220px">
            <label>项目</label>
            <select name="projectId">
                <option value="">全部</option>
                <% for (Map<String, String> p : projects) { %>
                <option value="<%= p.get("id") %>" <%= p.get("id").equals(fProjectId) ? "selected" : "" %>>
                    <%= h(p.get("name")) %>
                </option>
                <% } %>
            </select>
        </div>
        <div class="field" style="width:160px">
            <label>发布起始</label>
            <input type="date" name="from" value="<%= h(fFrom) %>">
        </div>
        <div class="field" style="width:160px">
            <label>发布截止</label>
            <input type="date" name="to" value="<%= h(fTo) %>">
        </div>
        <div class="field" style="width:100px">
            <label>&nbsp;</label>
            <button class="btn btn-primary" type="submit">查询</button>
        </div>
        <div class="field" style="width:80px">
            <label>&nbsp;</label>
            <a class="btn" href="<%= ctx %>/notice?action=stat">重置</a>
        </div>
    </form>
</div>

<div class="stat-cards">
    <div class="stat-card"><div class="lbl">公告数</div><div class="num"><%= rows.size() %></div></div>
    <div class="stat-card"><div class="lbl">接收人次</div><div class="num"><%= sumRecipients %></div></div>
    <div class="stat-card"><div class="lbl">签收人次</div><div class="num"><%= sumSigned %></div></div>
    <div class="stat-card"><div class="lbl">总体签收率</div><div class="num"><%= avgSign %>%</div></div>
    <div class="stat-card"><div class="lbl">总体阅读率</div><div class="num"><%= avgView %>%</div></div>
</div>

<div class="card mt">
    <% if (rows.isEmpty()) { %>
    <div class="empty">没有符合条件的公告。</div>
    <% } else { %>
    <table class="grid">
        <thead>
        <tr>
            <th>公告标题</th><th style="width:120px">范围</th><th style="width:120px">发布</th>
            <th style="width:70px">接收</th><th style="width:70px">签收</th><th style="width:70px">阅读</th>
            <th style="width:180px">签收率</th><th style="width:180px">阅读率</th>
        </tr>
        </thead>
        <tbody>
        <% for (Map<String, String> r : rows) {
            long recipients = Long.parseLong(r.get("recipients"));
            long signed = Long.parseLong(r.get("signed"));
            long viewed = Long.parseLong(r.get("viewed"));
            int signRate = recipients == 0 ? 0 : (int) Math.round(signed * 100.0 / recipients);
            int viewRate = recipients == 0 ? 0 : (int) Math.round(viewed * 100.0 / recipients);
        %>
        <tr>
            <td><a href="<%= ctx %>/notice?action=view&id=<%= r.get("id") %>"><%= h(r.get("title")) %></a></td>
            <td><%= h(NoticeDao.scopeText(r.get("scope"), r.get("project_name"))) %></td>
            <td class="nowrap"><%= h(r.get("create_time")) %></td>
            <td><%= recipients %></td>
            <td><%= signed %></td>
            <td><%= viewed %></td>
            <td>
                <div class="rate">
                    <div class="track"><div class="fill" style="width:<%= Math.max(signRate, 2) %>%"></div></div>
                    <span><%= signRate %>%</span>
                </div>
            </td>
            <td>
                <div class="rate">
                    <div class="track"><div class="fill view" style="width:<%= Math.max(viewRate, 2) %>%"></div></div>
                    <span><%= viewRate %>%</span>
                </div>
            </td>
        </tr>
        <% } %>
        </tbody>
    </table>
    <% } %>
</div>
<%@ include file="/WEB-INF/inc/foot.jspf" %>
