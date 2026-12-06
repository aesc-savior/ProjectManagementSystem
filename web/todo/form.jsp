<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,java.util.*" %>
<% String pageTitle = "下发待办"; String active = "todo"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%
    List<Map<String, String>> users = (List<Map<String, String>>) request.getAttribute("users");
    if (users == null) users = new ArrayList<Map<String, String>>();
    List<Map<String, String>> projects = (List<Map<String, String>>) request.getAttribute("projects");
    if (projects == null) projects = new ArrayList<Map<String, String>>();
%>
<div class="page-title">
    <div>
        <h2>下发待办</h2>
        <div class="sub">选择接收人，接收人会在首页看到待办数量，并在消息中心收到通知。</div>
    </div>
</div>

<div class="card">
    <form method="post" action="<%= ctx %>/todo?action=save">
        <div class="filters">
            <div class="field grow">
                <label>标题 *</label>
                <input type="text" name="title" required maxlength="255">
            </div>
            <div class="field">
                <label>接收人 *</label>
                <select name="toUserId" required>
                    <option value="">请选择</option>
                    <% for (Map<String, String> u : users) { %>
                    <option value="<%= u.get("id") %>"><%= h(u.get("user_name")) %></option>
                    <% } %>
                </select>
            </div>
        </div>
        <div class="filters">
            <div class="field grow">
                <label>关联项目</label>
                <select name="projectId">
                    <option value="">不关联</option>
                    <% for (Map<String, String> p : projects) { %>
                    <option value="<%= p.get("id") %>"><%= h(p.get("project_no")) %> <%= h(p.get("name")) %></option>
                    <% } %>
                </select>
            </div>
            <div class="field">
                <label>要求完成日期</label>
                <input type="date" name="dueDate">
            </div>
        </div>
        <div class="field" style="margin-top:10px">
            <label>说明</label>
            <textarea name="content" rows="4" style="width:100%"></textarea>
        </div>
        <div style="margin-top:16px">
            <button class="btn btn-primary" type="submit">下发</button>
            <a class="btn" href="<%= ctx %>/todo?action=list">取消</a>
        </div>
    </form>
</div>
<%@ include file="/WEB-INF/inc/foot.jspf" %>
