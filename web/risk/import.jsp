<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<% String pageTitle = "导入风险登记册"; String active = "risk"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<div class="page-title">
    <div>
        <h2>导入风险登记册</h2>
        <div class="sub">下载模板填写后上传 .xlsx；单次最多 500 行，概率与影响须为 1-5 的整数。</div>
    </div>
    <div class="flex">
        <a class="btn" href="<%= ctx %>/risk?action=template">下载导入模板</a>
        <a class="btn" href="<%= ctx %>/risk?action=list">返回风险列表</a>
    </div>
</div>

<div class="card">
    <form method="post" action="<%= ctx %>/risk?action=import" enctype="multipart/form-data">
        <div class="field">
            <label>风险登记册 Excel（.xlsx，≤5MB）</label>
            <input type="file" name="file" accept=".xlsx" required>
        </div>
        <div class="hint" style="margin-top:10px">
            模板列：项目编号｜风险标题｜风险描述｜发生概率(1-5)｜影响程度(1-5)｜责任人账号｜应对措施
        </div>
        <div class="flex" style="margin-top:16px">
            <button class="btn btn-primary" type="submit">开始导入</button>
            <a class="btn" href="<%= ctx %>/risk?action=list">取消</a>
        </div>
    </form>
</div>
<%@ include file="/WEB-INF/inc/foot.jspf" %>
