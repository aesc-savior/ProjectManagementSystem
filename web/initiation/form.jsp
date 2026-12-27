<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<% String pageTitle = "新建立项申请"; String active = "initiation"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<div class="page-title">
    <div>
        <h2>新建立项申请</h2>
        <div class="sub">填写立项基本信息、预算与附件；提交后进入待审批状态。</div>
    </div>
    <div class="flex">
        <a class="btn" href="<%= ctx %>/initiation?action=list">返回列表</a>
    </div>
</div>

<div class="card">
    <form method="post" action="<%= ctx %>/initiation?action=save" enctype="multipart/form-data">
        <div class="form-grid">
            <div class="field">
                <label>申请标题 *</label>
                <input type="text" name="title" maxlength="200" required placeholder="例如：2026 年官网改版立项申请">
            </div>
            <div class="field">
                <label>项目类型</label>
                <select name="projectType">
                    <option value="RND">研发</option>
                    <option value="BUILD">建设</option>
                    <option value="SERVICE">服务</option>
                    <option value="OTHER">其他</option>
                </select>
            </div>
            <div class="field">
                <label>预算（元）</label>
                <input type="number" name="budget" step="0.01" min="0" value="0">
            </div>
            <div class="field">
                <label>申请部门</label>
                <input type="text" name="dept" maxlength="64" placeholder="例如：研发部">
            </div>
        </div>
        <div class="field" style="margin-top:12px">
            <label>立项理由与范围说明</label>
            <textarea name="reason" rows="4" maxlength="1000" placeholder="项目背景、目标、范围等"></textarea>
        </div>
        <div class="field" style="margin-top:12px">
            <label>附件（可选，支持 pdf/doc/xls/ppt/zip 等）</label>
            <input type="file" name="file">
        </div>
        <div class="flex" style="margin-top:16px">
            <button class="btn btn-primary" type="submit">提交立项申请</button>
            <a class="btn" href="<%= ctx %>/initiation?action=list">取消</a>
        </div>
    </form>
</div>
<%@ include file="/WEB-INF/inc/foot.jspf" %>
