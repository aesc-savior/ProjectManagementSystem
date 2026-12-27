<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="java.util.*" %>
<% String pageTitle = "立项统计"; String active = "initiation"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%
    List<String> years = (List<String>) request.getAttribute("years");
    String[] types = (String[]) request.getAttribute("types");
    Map<String, Map<String, Long>> matrix = (Map<String, Map<String, Long>>) request.getAttribute("matrix");
    if (years == null) years = new ArrayList<String>();
    if (types == null) types = new String[]{"RND", "BUILD", "SERVICE", "OTHER"};
    if (matrix == null) matrix = new LinkedHashMap<String, Map<String, Long>>();
    long grand = 0;
    for (String y : years) {
        Map<String, Long> m = matrix.get(y);
        if (m != null) for (Long v : m.values()) grand += v == null ? 0 : v;
    }
%>
<div class="page-title">
    <div>
        <h2>立项统计（按项目类型与年度）</h2>
        <div class="sub">共 <b><%= grand %></b> 条立项申请；按年度 × 类型汇总数量。</div>
    </div>
    <div class="flex">
        <a class="btn" href="<%= ctx %>/initiation?action=list">返回立项列表</a>
    </div>
</div>

<div class="card">
    <% if (years.isEmpty()) { %>
    <div class="empty">暂无立项数据。</div>
    <% } else { %>
    <table class="grid">
        <thead>
        <tr><th>年度</th>
            <% for (String t : types) { %><th><%= typeText(t) %></th><% } %>
            <th>合计</th></tr>
        </thead>
        <tbody>
        <%
            for (String y : years) {
                Map<String, Long> m = matrix.get(y);
                long rowSum = 0;
        %>
        <tr>
            <td class="nowrap"><b><%= h(y) %></b></td>
            <%
                for (String t : types) {
                    long v = (m == null || m.get(t) == null) ? 0 : m.get(t);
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

<div class="card">
    <h3>年度合计</h3>
    <%
        for (String y : years) {
            Map<String, Long> m = matrix.get(y);
            long sum = 0;
            if (m != null) for (Long v : m.values()) sum += v == null ? 0 : v;
            int pct = grand == 0 ? 0 : (int) Math.round(sum * 100.0 / grand);
    %>
    <div class="bar-row">
        <div class="bar-label"><%= h(y) %></div>
        <div class="bar-track"><div class="bar-fill" style="width:<%= Math.max(pct, 2) %>%"></div></div>
        <div class="bar-num"><%= sum %></div>
    </div>
    <% } %>
</div>
<%@ include file="/WEB-INF/inc/foot.jspf" %>
