<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="java.util.*" %>
<% String pageTitle = "需求统计"; String active = "requirement"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%
    Map<String, Map<String, Long>> matrix = (Map<String, Map<String, Long>>) request.getAttribute("matrix");
    String[] statuses = (String[]) request.getAttribute("statuses");
    String[] priorities = (String[]) request.getAttribute("priorities");
    if (matrix == null) matrix = new LinkedHashMap<String, Map<String, Long>>();
    if (statuses == null) statuses = new String[]{"DRAFT", "REVIEWING", "APPROVED", "REJECTED", "IMPLEMENTED", "REVOKED"};
    if (priorities == null) priorities = new String[]{"HIGH", "MID", "LOW"};
    long total = request.getAttribute("total") == null ? 0 : (Long) request.getAttribute("total");
%>
<div class="page-title">
    <div>
        <h2>需求统计（按状态与优先级）</h2>
        <div class="sub">共 <b><%= total %></b> 条需求；按状态 × 优先级汇总数量。</div>
    </div>
    <div class="flex">
        <a class="btn" href="<%= ctx %>/requirement?action=list">返回需求列表</a>
    </div>
</div>

<div class="card">
    <table class="grid">
        <thead>
        <tr><th>状态</th>
            <% for (String p : priorities) { %><th>优先级 <%= h(pm.dao.RequirementDao.priorityText(p)) %></th><% } %>
            <th>合计</th></tr>
        </thead>
        <tbody>
        <%
            long grand = 0;
            for (String st : statuses) {
                Map<String, Long> m = matrix.get(st);
                long rowSum = 0;
        %>
        <tr>
            <td><b><%= h(pm.dao.RequirementDao.statusText(st)) %></b></td>
            <% for (String p : priorities) {
                long v = (m == null || m.get(p) == null) ? 0 : m.get(p);
                rowSum += v;
            %>
            <td><%= v %></td>
            <% } %>
            <td><b><%= rowSum %></b></td>
        </tr>
        <% grand += rowSum; } %>
        <tr><td><b>合计</b></td>
            <% for (String p : priorities) {
                long sum = 0;
                for (String st : statuses) {
                    Map<String, Long> m = matrix.get(st);
                    if (m != null && m.get(p) != null) sum += m.get(p);
                }
            %>
            <td><b><%= sum %></b></td>
            <% } %>
            <td><b><%= grand %></b></td>
        </tr>
        </tbody>
    </table>
</div>
<%@ include file="/WEB-INF/inc/foot.jspf" %>
