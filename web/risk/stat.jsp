<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="java.util.*" %>
<% String pageTitle = "风险等级趋势"; String active = "risk"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%
    List<String> months = (List<String>) request.getAttribute("months");
    String[] levels = (String[]) request.getAttribute("levels");
    Map<String, Map<String, Long>> matrix = (Map<String, Map<String, Long>>) request.getAttribute("matrix");
    if (months == null) months = new ArrayList<String>();
    if (levels == null) levels = new String[]{"HIGH", "MID", "LOW"};
    if (matrix == null) matrix = new LinkedHashMap<String, Map<String, Long>>();
%>
<div class="page-title">
    <div>
        <h2>风险等级数量趋势（按月）</h2>
        <div class="sub">按登记月份 × 风险等级统计风险数量。</div>
    </div>
    <div class="flex">
        <a class="btn" href="<%= ctx %>/risk?action=list">返回风险列表</a>
    </div>
</div>

<div class="card">
    <% if (months.isEmpty()) { %>
    <div class="empty">暂无风险数据。</div>
    <% } else { %>
    <table class="grid">
        <thead>
        <tr><th>月份</th>
            <% for (String lv : levels) { %><th>等级 <%= h(pm.dao.RiskDao.levelText(lv)) %></th><% } %>
            <th>合计</th></tr>
        </thead>
        <tbody>
        <%
            for (String ym : months) {
                Map<String, Long> m = matrix.get(ym);
                long rowSum = 0;
        %>
        <tr>
            <td><b><%= h(ym) %></b></td>
            <% for (String lv : levels) {
                long v = (m == null || m.get(lv) == null) ? 0 : m.get(lv);
                rowSum += v;
            %>
            <td><%= v %></td>
            <% } %>
            <td><b><%= rowSum %></b></td>
        </tr>
        <% } %>
        </tbody>
    </table>
    <% } %>
</div>
<%@ include file="/WEB-INF/inc/foot.jspf" %>
