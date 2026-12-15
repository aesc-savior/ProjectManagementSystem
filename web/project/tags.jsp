<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="java.util.*" %>
<% String pageTitle = "标签管理"; String active = "project"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%
    List<Map<String, String>> rows = (List<Map<String, String>>) request.getAttribute("rows");
    if (rows == null) rows = new ArrayList<Map<String, String>>();
%>
<div class="page-title">
    <div>
        <h2>标签管理</h2>
        <div class="sub">共 <b><%= rows.size() %></b> 个标签；删除标签只解除关联，不影响项目本身。</div>
    </div>
    <div class="flex">
        <a class="btn" href="<%= ctx %>/project?action=list">返回项目列表</a>
    </div>
</div>

<div class="card">
    <% if (rows.isEmpty()) { %>
    <div class="empty">还没有标签。到项目详情页给项目打标签时会自动创建。</div>
    <% } else { %>
    <table class="grid">
        <thead><tr><th>标签名</th><th>被项目引用</th><th>操作</th></tr></thead>
        <tbody>
        <% for (Map<String, String> r : rows) { %>
        <tr>
            <td><a href="<%= ctx %>/project?action=list&tag=<%= java.net.URLEncoder.encode(r.get("name"), "UTF-8") %>"><%= h(r.get("name")) %></a></td>
            <td><%= h(r.get("cnt")) %> 个项目</td>
            <td class="ops">
                <% if (isPm) { %>
                <form method="post" action="<%= ctx %>/tag?action=delete" style="display:inline"
                      onsubmit="return confirm('确认删除该标签？只会解除与项目的关联。')">
                    <input type="hidden" name="id" value="<%= r.get("id") %>">
                    <button class="btn btn-sm btn-danger" type="submit">删除</button>
                </form>
                <% } %>
            </td>
        </tr>
        <% } %>
        </tbody>
    </table>
    <% } %>
</div>
<%@ include file="/WEB-INF/inc/foot.jspf" %>
