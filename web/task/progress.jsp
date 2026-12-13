<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,java.util.*" %>
<% String pageTitle = "更新进度"; String active = "task"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%
    Map<String, String> row = (Map<String, String>) request.getAttribute("row");
    String id = row.get("id");
%>
<div class="page-title">
    <div>
        <h2>更新进度：<%= h(row.get("title")) %></h2>
        <div class="sub">负责人、参与人或项目经理可以更新；100% 会自动置为“已完成”。</div>
    </div>
    <a class="btn" href="<%= ctx %>/task?action=editForm&id=<%= id %>">返回任务</a>
</div>

<div class="card">
    <form method="post" action="<%= ctx %>/task?action=progress&id=<%= id %>">
        <div class="form-grid">
            <div class="field">
                <label>完成百分比</label>
                <input type="number" name="progress" min="0" max="100"
                       value="<%= h(row.get("progress")) %>">
            </div>
            <div class="field">
                <label>实际工时（小时）</label>
                <input type="number" step="0.5" min="0" name="actualHours"
                       value="<%= h(row.get("actual_hours")) %>">
            </div>
            <div class="field full">
                <label>变更说明</label>
                <input name="reason" maxlength="500" placeholder="例如：完成接口联调，进度更新">
            </div>
        </div>
        <div class="mt flex">
            <button class="btn btn-primary" type="submit">保存</button>
            <a class="btn" href="<%= ctx %>/task?action=editForm&id=<%= id %>">取消</a>
        </div>
    </form>
</div>
<%@ include file="/WEB-INF/inc/foot.jspf" %>