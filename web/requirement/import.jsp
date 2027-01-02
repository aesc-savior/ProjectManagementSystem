<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<% String pageTitle = "导入需求清单"; String active = "requirement"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<div class="page-title">
    <div>
        <h2>导入需求清单</h2>
        <div class="sub">下载模板填写后上传 .xlsx，单次最多 500 行；导入的需求默认为「草稿」状态。</div>
    </div>
    <div class="flex">
        <a class="btn" href="<%= ctx %>/requirement?action=template">下载导入模板</a>
        <a class="btn" href="<%= ctx %>/requirement?action=list">返回需求列表</a>
    </div>
</div>

<div class="card">
    <form method="post" action="<%= ctx %>/requirement?action=import" enctype="multipart/form-data">
        <div class="field">
            <label>需求清单 Excel（.xlsx，≤5MB）</label>
            <input type="file" name="file" accept=".xlsx" required>
        </div>
        <div class="hint" style="margin-top:10px">
            模板列：项目编号｜需求标题｜需求描述｜验收标准｜优先级（高/中/低）｜提出人
        </div>
        <div class="flex" style="margin-top:16px">
            <button class="btn btn-primary" type="submit">开始导入</button>
            <a class="btn" href="<%= ctx %>/requirement?action=list">取消</a>
        </div>
    </form>
</div>
<%@ include file="/WEB-INF/inc/foot.jspf" %>
