<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="java.util.*" %>
<% String pageTitle = "风险表单"; String active = "risk"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%
    Map<String, String> row = (Map<String, String>) request.getAttribute("row");
    List<Map<String, String>> projects = (List<Map<String, String>>) request.getAttribute("projects");
    if (projects == null) projects = new ArrayList<Map<String, String>>();
    List<Map<String, String>> users = (List<Map<String, String>>) request.getAttribute("users");
    if (users == null) users = new ArrayList<Map<String, String>>();
    boolean edit = row != null;
%>
<div class="page-title">
    <div>
        <h2><%= edit ? "编辑风险" : "新增风险" %></h2>
        <div class="sub"><%= edit ? "修改概率/影响会重新计算风险等级，并写入跟踪记录。" : "填写概率与影响（1-5），系统自动计算风险等级。" %></div>
    </div>
    <div class="flex">
        <a class="btn" href="<%= ctx %>/risk?action=list">返回风险列表</a>
    </div>
</div>

<div class="card">
    <form method="post" action="<%= ctx %>/risk?action=save">
        <% if (edit) { %>
        <input type="hidden" name="id" value="<%= row.get("id") %>">
        <div class="field">
            <label>编号</label>
            <input type="text" value="<%= h(row.get("risk_no")) %>" readonly>
        </div>
        <% } %>
        <% if (!edit) { %>
        <div class="field">
            <label>所属项目</label>
            <select name="projectId" required>
                <% for (Map<String, String> p : projects) { %>
                <option value="<%= p.get("id") %>"><%= h(p.get("project_no")) %> <%= h(p.get("name")) %></option>
                <% } %>
            </select>
        </div>
        <% } %>
        <div class="field" style="margin-top:12px">
            <label>风险标题 *</label>
            <input type="text" name="title" maxlength="200" required
                   value="<%= edit ? h(row.get("title")) : "" %>" placeholder="例如：供应商交付延期">
        </div>
        <div class="field" style="margin-top:12px">
            <label>风险描述</label>
            <textarea name="description" rows="3" maxlength="2000"><%= edit ? h(row.get("description")) : "" %></textarea>
        </div>
        <div class="flex" style="margin-top:12px">
            <div class="field">
                <label>发生概率（1-5）</label>
                <input type="number" name="probability" min="1" max="5" step="1" required
                       value="<%= edit ? h(row.get("probability")) : "3" %>">
            </div>
            <div class="field">
                <label>影响程度（1-5）</label>
                <input type="number" name="impact" min="1" max="5" step="1" required
                       value="<%= edit ? h(row.get("impact")) : "3" %>">
            </div>
            <div class="field">
                <label>责任人</label>
                <select name="ownerId">
                    <option value="">未指定</option>
                    <% for (Map<String, String> u : users) { %>
                    <option value="<%= u.get("id") %>" <%= edit && u.get("id").equals(row.get("owner_id")) ? "selected" : "" %>>
                        <%= h(u.get("user_name")) %>
                    </option>
                    <% } %>
                </select>
            </div>
            <% if (edit) { %>
            <div class="field">
                <label>状态</label>
                <select name="status">
                    <option value="OPEN" <%= "OPEN".equals(row.get("status")) ? "selected" : "" %>>未关闭</option>
                    <option value="TRACKING" <%= "TRACKING".equals(row.get("status")) ? "selected" : "" %>>跟踪中</option>
                    <option value="CLOSED" <%= "CLOSED".equals(row.get("status")) ? "selected" : "" %>>已关闭</option>
                </select>
            </div>
            <% } %>
        </div>
        <div class="field" style="margin-top:12px">
            <label>应对措施与应对计划</label>
            <textarea name="measure" rows="3" maxlength="2000"><%= edit ? h(row.get("measure")) : "" %></textarea>
        </div>
        <div class="flex" style="margin-top:16px">
            <button class="btn btn-primary" type="submit">保存</button>
            <a class="btn" href="<%= ctx %>/risk?action=list">取消</a>
        </div>
    </form>
</div>
<%@ include file="/WEB-INF/inc/foot.jspf" %>
