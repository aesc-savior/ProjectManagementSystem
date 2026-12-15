<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,java.util.*" %>
<% String pageTitle = "批量导入用户"; String active = "user"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%
    Object totalAttr = request.getAttribute("total");
    boolean result = totalAttr != null;
    int total = result ? ((Number) totalAttr).intValue() : 0;
    int success = request.getAttribute("success") == null ? 0
            : ((Number) request.getAttribute("success")).intValue();
    String error = (String) request.getAttribute("error");
    if (error == null) error = "";
    String fileName = (String) request.getAttribute("fileName");
    if (fileName == null) fileName = "";
    List<Map<String, String>> fails = (List<Map<String, String>>) request.getAttribute("fails");
    if (fails == null) fails = new ArrayList<Map<String, String>>();
%>
<div class="page-title">
    <div>
        <h2><%= result ? "导入结果" : "批量导入用户" %></h2>
        <div class="sub">按模板填写后上传，一次最多 500 行；账号重复、缺姓名、角色无法识别的行会被跳过并给出行号。</div>
    </div>
    <a class="btn" href="<%= ctx %>/user?action=list">返回用户列表</a>
</div>

<% if (result) { %>

<div class="card">
    <% if (!error.isEmpty()) { %>
    <div class="alert alert-error"><%= h(error) %></div>
    <% } else { %>
    <div class="alert alert-ok">
        文件 <b><%= h(fileName) %></b> 导入完成：共处理 <b><%= total %></b> 行，
        成功 <b><%= success %></b> 行，失败 <b><%= fails.size() %></b> 行。
    </div>
    <% } %>

    <% if (!fails.isEmpty()) { %>
    <table class="grid">
        <thead><tr><th style="width:90px">Excel 行号</th><th style="width:180px">登录账号</th><th>失败原因</th></tr></thead>
        <tbody>
        <% for (Map<String, String> f : fails) { %>
        <tr>
            <td><%= h(f.get("row")) %></td>
            <td class="mono"><%= h(f.get("loginId")) %></td>
            <td><%= h(f.get("reason")) %></td>
        </tr>
        <% } %>
        </tbody>
    </table>
    <% } else if (error.isEmpty()) { %>
    <div class="empty">全部导入成功，没有失败行。</div>
    <% } %>
</div>

<div class="card">
    <a class="btn btn-primary" href="<%= ctx %>/user?action=importForm">继续导入</a>
    <a class="btn" href="<%= ctx %>/user?action=list">查看用户列表</a>
</div>

<% } else { %>

<div class="card">
    <h3>操作步骤</h3>
    <ol class="hint" style="line-height:1.9;padding-left:20px">
        <li>下载模板（.xlsx），第 1 行是表头，不要改动。</li>
        <li>从第 2 行开始，每行填一个用户：登录账号、姓名必填；角色可填 系统管理员/项目经理/项目成员/查看者，也可填 ADMIN/PM/MEMBER/VIEWER。</li>
        <li>初始密码留空时默认 <b>123456</b>；账号已存在、缺姓名、角色无法识别的行会失败并给出行号。</li>
    </ol>
    <div class="mt flex">
        <a class="btn" href="<%= ctx %>/user?action=template">下载导入模板</a>
        <a class="btn" href="<%= ctx %>/user?action=list">返回列表</a>
    </div>
</div>

<div class="card">
    <h3>示例（模板第 2 行的填法）</h3>
    <table class="grid">
        <thead>
        <tr><th>登录账号</th><th>姓名</th><th>角色</th><th>部门</th><th>手机</th><th>邮箱</th><th>初始密码</th></tr>
        </thead>
        <tbody>
        <tr>
            <td class="mono">zhangsan</td><td>张三</td><td>项目成员</td><td>研发部</td>
            <td>13800000000</td><td>zhangsan@example.com</td><td>123456</td>
        </tr>
        </tbody>
    </table>
</div>

<div class="card">
    <form method="post" action="<%= ctx %>/user?action=import" enctype="multipart/form-data">
        <div class="field">
            <label>选择 Excel 文件（.xlsx，≤ 5MB）</label>
            <input type="file" name="file" accept=".xlsx" required>
        </div>
        <div class="mt flex">
            <button class="btn btn-primary" type="submit">开始导入</button>
            <a class="btn" href="<%= ctx %>/user?action=list">取消</a>
        </div>
    </form>
</div>

<% } %>
<%@ include file="/WEB-INF/inc/foot.jspf" %>
