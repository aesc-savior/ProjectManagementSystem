<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,java.util.*" %>
<% String pageTitle = "配置导入结果"; String active = "stat"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%
    List<Map<String, String>> results = (List<Map<String, String>>) request.getAttribute("importResults");
    if (results == null) results = new ArrayList<Map<String, String>>();
    String total = String.valueOf(request.getAttribute("importTotal"));
    String ok = String.valueOf(request.getAttribute("importOk"));
    String fail = String.valueOf(request.getAttribute("importFail"));
%>
<div class="page-title" style="display:flex; justify-content:space-between; align-items:center;">
    <div>
        <h2>配置导入结果</h2>
        <div class="sub">共 <b><%= total %></b> 条，成功 <b><%= ok %></b>，失败 <b><%= fail %></b></div>
    </div>
    <div>
        <a class="btn btn-primary" href="<%= ctx %>/stat">返回统计报表</a>
    </div>
</div>
<div class="card">
    <table class="grid">
        <thead><tr><th>行号</th><th>状态</th><th>原因</th></tr></thead>
        <tbody>
        <% for (int i = 0; i < results.size(); i++) {
            Map<String, String> r = results.get(i);
            boolean success = "成功".equals(r.get("status"));
            String color = "";
            if (success) {
                color = "green";
            } else {
                color = "#dc3545";
            }
        %>
        <tr>
            <td><%= h(r.get("rowNo")) %></td>
            <td style="color:<%= color %>;"><%= h(r.get("status")) %></td>
            <td><%= h(r.get("reason")) %></td>
        </tr>
        <% } %>
        </tbody>
    </table>
</div>
<%@ include file="/WEB-INF/inc/foot.jspf" %>