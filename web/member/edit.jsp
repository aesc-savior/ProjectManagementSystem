<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="java.util.*" %>
<% String pageTitle = "修改成员角色"; String active = "member"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%
    Map<String, String> row = (Map<String, String>) request.getAttribute("row");
    String role = row.get("role_code");
%>
<div class="page-title">
    <div>
        <h2>修改成员角色与投入比例</h2>
        <div class="sub">
            项目 <%= h(row.get("project_no")) %> <%= h(row.get("project_name")) %>
            ｜ 成员 <%= h(row.get("user_name")) %>（<%= h(row.get("login_id")) %>）
        </div>
    </div>
    <div class="flex">
        <a class="btn" href="<%= ctx %>/member?action=list">返回成员列表</a>
    </div>
</div>

<div class="card">
    <form method="post" action="<%= ctx %>/member?action=save">
        <input type="hidden" name="id" value="<%= row.get("id") %>">
        <div class="field">
            <label>项目角色</label>
            <select name="role">
                <option value="MANAGER" <%= "MANAGER".equals(role) ? "selected" : "" %>>负责人</option>
                <option value="MEMBER" <%= "MEMBER".equals(role) ? "selected" : "" %>>成员</option>
                <option value="VIEWER" <%= "VIEWER".equals(role) ? "selected" : "" %>>查看者</option>
            </select>
        </div>
        <div class="field" style="margin-top:12px">
            <label>投入比例（%，0-100）</label>
            <input type="number" name="allocation" min="0" max="100" step="1"
                   value="<%= h(row.get("allocation")) %>" required>
        </div>
        <div class="flex" style="margin-top:16px">
            <button class="btn btn-primary" type="submit">保存</button>
            <a class="btn" href="<%= ctx %>/member?action=list">取消</a>
        </div>
    </form>
</div>
<%@ include file="/WEB-INF/inc/foot.jspf" %>
