<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="java.util.*" %>
<% String pageTitle = "风险详情"; String active = "risk"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%
    Map<String, String> row = (Map<String, String>) request.getAttribute("row");
    List<Map<String, String>> tracks = (List<Map<String, String>>) request.getAttribute("tracks");
    if (tracks == null) tracks = new ArrayList<Map<String, String>>();
    String lv = row.get("risk_level");
    String badge = "HIGH".equals(lv) ? "badge-rejected" : ("LOW".equals(lv) ? "badge-disabled" : "badge-pending");
%>
<div class="page-title">
    <div>
        <h2><%= h(row.get("risk_no")) %> <%= h(row.get("title")) %>
            <span class="badge <%= badge %>">等级 <%= h(pm.dao.RiskDao.levelText(lv)) %></span>
        </h2>
        <div class="sub">
            项目 <%= h(row.get("project_no")) %> <%= h(row.get("project_name")) %>
            · 概率 <%= h(row.get("probability")) %> × 影响 <%= h(row.get("impact")) %>
            · 责任人 <%= h(row.get("owner")) %>
        </div>
    </div>
    <div class="flex">
        <a class="btn" href="<%= ctx %>/risk?action=list">返回列表</a>
        <a class="btn" href="<%= ctx %>/risk?action=editForm&id=<%= row.get("id") %>">编辑</a>
        <% if ("CLOSED".equals(row.get("status")) && !isViewer) { %>
        <form method="post" action="<%= ctx %>/risk?action=delete" style="display:inline"
              onsubmit="return confirm('确认删除该已关闭风险？')">
            <input type="hidden" name="id" value="<%= row.get("id") %>">
            <button class="btn btn-danger" type="submit">删除</button>
        </form>
        <% } %>
    </div>
</div>

<div class="card">
    <h3>风险信息</h3>
    <table class="grid">
        <tbody>
        <tr><th style="width:120px">风险描述</th><td><%= h(row.get("description")) %></td></tr>
        <tr><th>发生概率 / 影响</th><td><%= h(row.get("probability")) %> / 5 ｜ <%= h(row.get("impact")) %> / 5</td></tr>
        <tr><th>风险等级</th><td><%= h(pm.dao.RiskDao.levelText(lv)) %></td></tr>
        <tr><th>责任人</th><td><%= h(row.get("owner")) %></td></tr>
        <tr><th>状态</th><td><%= h(pm.dao.RiskDao.statusText(row.get("status"))) %></td></tr>
        <tr><th>应对措施</th><td><%= h(row.get("measure")) %></td></tr>
        <tr><th>登记时间</th><td><%= h(row.get("create_time")) %></td></tr>
        </tbody>
    </table>
</div>

<div class="card">
    <h3>跟踪记录（<%= tracks.size() %>）</h3>
    <% if (tracks.isEmpty()) { %>
    <div class="empty">暂无跟踪记录。</div>
    <% } else { %>
    <table class="grid">
        <thead><tr><th>时间</th><th>跟踪内容</th><th>操作人</th></tr></thead>
        <tbody>
        <% for (Map<String, String> t : tracks) { %>
        <tr>
            <td class="nowrap"><%= h(t.get("create_time")) %></td>
            <td><%= h(t.get("content")) %></td>
            <td><%= h(t.get("operator")) %></td>
        </tr>
        <% } %>
        </tbody>
    </table>
    <% } %>
</div>

<% if (!isViewer) { %>
<div class="card">
    <h3>添加跟踪记录</h3>
    <form method="post" action="<%= ctx %>/risk?action=track">
        <input type="hidden" name="id" value="<%= row.get("id") %>">
        <div class="field">
            <label>跟踪内容</label>
            <textarea name="content" rows="3" maxlength="1000" required
                      placeholder="填写本次跟踪情况、措施进展等"></textarea>
        </div>
        <div class="flex" style="margin-top:10px">
            <button class="btn btn-primary" type="submit">添加</button>
        </div>
    </form>
</div>
<% } %>
<%@ include file="/WEB-INF/inc/foot.jspf" %>
