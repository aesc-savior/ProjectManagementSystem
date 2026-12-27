<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="java.util.*" %>
<% String pageTitle = "成员角色统计"; String active = "member"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%
    List<Map<String, String>> rows = (List<Map<String, String>>) request.getAttribute("rows");
    if (rows == null) rows = new ArrayList<Map<String, String>>();
    long people = request.getAttribute("people") == null ? 0 : (Long) request.getAttribute("people");
    double hours = request.getAttribute("hours") == null ? 0 : (Double) request.getAttribute("hours");
%>
<div class="page-title">
    <div>
        <h2>按角色统计人数与投入工时</h2>
        <div class="sub">共 <b><%= people %></b> 人次，折算周工时 <b><%= String.format("%.1f", hours) %></b> 小时（按 40 小时/周 × 投入比例）。</div>
    </div>
    <div class="flex">
        <a class="btn" href="<%= ctx %>/member?action=list">返回成员列表</a>
    </div>
</div>

<div class="stats">
    <div class="stat">
        <div class="label">成员人次</div>
        <div class="value"><%= people %></div>
        <div class="hint">按项目-人去重(同一项目内账号唯一)</div>
    </div>
    <div class="stat">
        <div class="label">折算周工时</div>
        <div class="value"><%= String.format("%.1f", hours) %></div>
        <div class="hint">小时 / 周</div>
    </div>
</div>

<div class="card">
    <% if (rows.isEmpty()) { %>
    <div class="empty">暂无成员数据。</div>
    <% } else { %>
    <table class="grid">
        <thead><tr><th>项目角色</th><th>人数</th><th>投入比例合计</th><th>折算周工时</th><th>占比</th></tr></thead>
        <tbody>
        <% for (Map<String, String> r : rows) {
            long cnt = 0;
            try { cnt = Long.parseLong(r.get("cnt")); } catch (Exception ignore) { }
            int pct = people == 0 ? 0 : (int) Math.round(cnt * 100.0 / people);
        %>
        <tr>
            <td><span class="badge badge-borrowed"><%= h(pm.dao.MemberDao.roleText(r.get("role_code"))) %></span></td>
            <td><%= h(r.get("cnt")) %></td>
            <td><%= h(r.get("total_alloc")) %>%</td>
            <td><%= h(r.get("hours")) %> h</td>
            <td><div class="progress"><i style="width:<%= pct %>%"></i></div><div class="hint"><%= pct %>%</div></td>
        </tr>
        <% } %>
        </tbody>
    </table>
    <% } %>
</div>
<%@ include file="/WEB-INF/inc/foot.jspf" %>
