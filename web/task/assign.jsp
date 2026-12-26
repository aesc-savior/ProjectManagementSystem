<!-- 任务分配-->
<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,java.util.*" %>
<% String pageTitle = "任务分配"; String active = "task"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%
    Map<String, String> row = (Map<String, String>) request.getAttribute("row");
    List<Map<String, String>> candidates = (List<Map<String, String>>) request.getAttribute("candidates");
    List<Map<String, String>> members = (List<Map<String, String>>) request.getAttribute("members");
    List<Map<String, String>> skills = (List<Map<String, String>>) request.getAttribute("skills");
    if (candidates == null) candidates = new ArrayList<Map<String, String>>();
    if (members == null) members = new ArrayList<Map<String, String>>();
    if (skills == null) skills = new ArrayList<Map<String, String>>();
    String id = row.get("id");
    String assigneeId = row.get("assignee_id");
    String fRole = (String) request.getAttribute("fRole");
    String fSkill = (String) request.getAttribute("fSkill");
    if (fRole == null) fRole = "";
    if (fSkill == null) fSkill = "";
    Set<String> selectedMembers = new HashSet<String>();
    for (Map<String, String> m : members) selectedMembers.add(m.get("user_id"));
%>
<div class="page-title">
    <div>
        <h2>任务分配：<%= h(row.get("title")) %></h2>
        <div class="sub">按项目角色、技能筛选，结合在手任务和在手工时选择负责人。</div>
    </div>
    <a class="btn" href="<%= ctx %>/task?action=editForm&id=<%= id %>">返回任务</a>
</div>

<div class="card">
    <form class="filters" method="get" action="<%= ctx %>/task">
        <input type="hidden" name="action" value="assignForm">
        <input type="hidden" name="id" value="<%= id %>">
        <div class="field">
            <label>角色</label>
            <select name="requiredRole">
                <option value="">全部</option>
                <option value="MANAGER" <%= "MANAGER".equals(fRole) ? "selected" : "" %>>项目经理</option>
                <option value="MEMBER" <%= "MEMBER".equals(fRole) ? "selected" : "" %>>成员</option>
            </select>
        </div>
        <div class="field">
            <label>技能</label>
            <input type="text" name="requiredSkill" list="skillList" value="<%= h(fSkill) %>" placeholder="例如：Java">
            <datalist id="skillList">
                <% for (Map<String, String> s : skills) { %>
                <option value="<%= h(s.get("skill_name")) %>"></option>
                <% } %>
            </datalist>
        </div>
        <div class="field">
            <label>&nbsp;</label>
            <button class="btn btn-primary" type="submit">匹配成员</button>
        </div>
    </form>
</div>

<div class="card">
    <% if (candidates.isEmpty()) { %>
    <div class="empty">没有匹配的项目成员；检查项目成员、角色和技能数据。</div>
    <% } else { %>
    <form method="post" action="<%= ctx %>/task?action=assign">
        <input type="hidden" name="id" value="<%= id %>">
        <input type="hidden" name="requiredRole" value="<%= h(fRole) %>">
        <input type="hidden" name="requiredSkill" value="<%= h(fSkill) %>">
        <table class="grid">
            <thead>
            <tr>
                <th>负责人</th><th>参与</th><th>成员</th><th>项目角色</th>
                <th>技能</th><th>在手任务</th><th>在手工时</th>
            </tr>
            </thead>
            <tbody>
            <% for (Map<String, String> c : candidates) { %>
            <tr>
                <td><input type="radio" name="assigneeId" value="<%= c.get("id") %>"
                    <%= c.get("id").equals(assigneeId) ? "checked" : "" %>></td>
                <td><input type="checkbox" name="memberIds" value="<%= c.get("id") %>"
                    <%= selectedMembers.contains(c.get("id")) ? "checked" : "" %>></td>
                <td><%= h(c.get("user_name")) %></td>
                <td><%= h(c.get("role_code")) %></td>
                <td><%= h(c.get("skills")) %></td>
                <td><%= h(c.get("open_tasks")) %></td>
                <td><%= h(c.get("load_hours")) %> h</td>
            </tr>
            <% } %>
            </tbody>
        </table>
        <div class="form-grid mt">
            <div class="field">
                <label>本任务预估工作量（小时）</label>
                <input type="number" step="0.5" min="0" name="estimateHours"
                       value="<%= h(row.get("estimate_hours")) %>">
            </div>
        </div>
        <div class="mt flex">
            <button class="btn btn-primary" type="submit">保存分配</button>
            <a class="btn" href="<%= ctx %>/task?action=editForm&id=<%= id %>">取消</a>
        </div>
    </form>
    <% } %>
</div>
<%@ include file="/WEB-INF/inc/foot.jspf" %>