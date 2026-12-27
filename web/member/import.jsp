<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<% String pageTitle = "导入成员名单"; String active = "member"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<div class="page-title">
    <div>
        <h2>导入成员名单</h2>
        <div class="sub">下载模板填写后上传 .xlsx；同一项目同一账号已存在时，按新角色和投入比例覆盖更新。</div>
    </div>
    <div class="flex">
        <a class="btn" href="<%= ctx %>/member?action=template">下载导入模板</a>
        <a class="btn" href="<%= ctx %>/member?action=list">返回成员列表</a>
    </div>
</div>

<div class="card">
    <form method="post" action="<%= ctx %>/member?action=import" enctype="multipart/form-data">
        <div class="field">
            <label>成员名单 Excel（.xlsx，≤5MB，最多 500 行）</label>
            <input type="file" name="file" accept=".xlsx" required>
        </div>
        <div class="hint" style="margin-top:10px">
            模板列：项目编号｜账号｜项目角色｜投入比例(%)<br>
            项目角色支持：负责人 / 成员 / 查看者（或 MANAGER / MEMBER / VIEWER）。投入比例留空默认 100%。
        </div>
        <div class="flex" style="margin-top:16px">
            <button class="btn btn-primary" type="submit">开始导入</button>
            <a class="btn" href="<%= ctx %>/member?action=list">取消</a>
        </div>
    </form>
</div>
<%@ include file="/WEB-INF/inc/foot.jspf" %>
