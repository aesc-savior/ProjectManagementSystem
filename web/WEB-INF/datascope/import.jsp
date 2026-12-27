<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,pm.util.*,java.util.*" %>
<% String pageTitle = "导入授权矩阵"; String active = "datascope"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%
    String dsTab = "import";
    List<Map<String, String>> rows = (List<Map<String, String>>) request.getAttribute("rows");
    if (rows == null) rows = new ArrayList<Map<String, String>>();
    List<String> importHeaders = (List<String>) request.getAttribute("importHeaders");
    if (importHeaders == null) importHeaders = new ArrayList<String>();
    String error = (String) request.getAttribute("error");
    if (error == null) error = "";
    String fileName = (String) request.getAttribute("fileName");
    if (fileName == null) fileName = "";
    long total = request.getAttribute("total") == null ? 0L : ((Number) request.getAttribute("total")).longValue();
    long success = request.getAttribute("success") == null ? 0L : ((Number) request.getAttribute("success")).longValue();
    long conflict = request.getAttribute("conflict") == null ? 0L : ((Number) request.getAttribute("conflict")).longValue();
    long fail = request.getAttribute("fail") == null ? 0L : ((Number) request.getAttribute("fail")).longValue();
%>
<div class="page-title">
    <div>
        <h2>导入授权矩阵</h2>
        <div class="sub">Excel 授权矩阵按角色 × 维度导入；同一角色同一维度已存在或导入文件内重复的行按冲突处理，冲突行标红且不覆盖已有规则。</div>
    </div>
    <div class="flex">
        <a class="btn" href="<%= ctx %>/datascope?action=template">下载导入模板</a>
        <a class="btn" href="<%= ctx %>/datascope?action=list">返回规则列表</a>
    </div>
</div>
<%@ include file="/WEB-INF/datascope/tabs.jspf" %>

<% if (!error.isEmpty()) { %>
<div class="alert alert-error"><%= h(error) %></div>
<% } %>

<div class="card">
    <h3>上传授权矩阵</h3>
    <div class="sub" style="margin-bottom:12px">
        表头必须为：<%= h(String.join("、", importHeaders)) %>。
        角色可填 ADMIN/PM/MEMBER/VIEWER 或中文角色名；维度可填 DEPT/REGION/SELF/CUSTOM 或中文维度名。
        可见字段/脱敏字段可填字段中文名或字段名，多个用逗号分隔；留空表示全部字段可见。日期格式 yyyy-MM-dd。
        单次最多 500 行，文件不超过 5MB，只支持 .xlsx。
    </div>
    <form method="post" action="<%= ctx %>/datascope?action=import" enctype="multipart/form-data">
        <div class="field">
            <label>选择授权矩阵 Excel 文件</label>
            <input type="file" name="file" accept=".xlsx">
        </div>
        <div class="mt flex">
            <button class="btn btn-primary" type="submit">开始导入</button>
            <a class="btn" href="<%= ctx %>/datascope?action=template">下载模板</a>
        </div>
    </form>
</div>

<% if (!rows.isEmpty() || !fileName.isEmpty() || total > 0) { %>
<div class="card">
    <h3>导入回执</h3>
    <div class="sub" style="margin-bottom:12px">
        文件：<b><%= h(fileName.isEmpty() ? "（未上传）" : fileName) %></b>；
        共 <b><%= total %></b> 行，成功 <b style="color:#059669"><%= success %></b> 行，
        冲突 <b style="color:#b91c1c"><%= conflict %></b> 行，失败 <b style="color:#b91c1c"><%= fail %></b> 行。
    </div>
    <% if (!rows.isEmpty()) { %>
    <table class="grid">
        <thead><tr><th>行号</th><th>角色</th><th>维度</th><th>范围值</th><th>生效时段</th><th>状态</th><th>原因 / 结果</th></tr></thead>
        <tbody>
        <% for (Map<String, String> r : rows) {
            boolean bad = "1".equals(r.get("conflict")) || !"成功".equals(r.get("status"));
        %>
        <tr style="<%= bad ? "background:#fee2e2" : "" %>">
            <td><%= h(r.get("row")) %></td>
            <td><%= h(r.get("role")) %></td>
            <td><%= h(r.get("dim")) %></td>
            <td><%= h(r.get("value")) %></td>
            <td class="nowrap"><%= h(r.get("period")) %></td>
            <td><span class="<%= "成功".equals(r.get("status")) ? "badge badge-approved" : "badge badge-rejected" %>">
                <%= h(r.get("status")) %></span></td>
            <td><%= h(r.get("reason")) %></td>
        </tr>
        <% } %>
        </tbody>
    </table>
    <% } %>
</div>
<% } %>
<%@ include file="/WEB-INF/inc/foot.jspf" %>
