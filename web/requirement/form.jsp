<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="java.util.*" %>
<% String pageTitle = "需求表单"; String active = "requirement"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%
    Map<String, String> row = (Map<String, String>) request.getAttribute("row");
    List<Map<String, String>> projects = (List<Map<String, String>>) request.getAttribute("projects");
    if (projects == null) projects = new ArrayList<Map<String, String>>();
    boolean edit = row != null;
%>
<div class="page-title">
    <div>
        <h2><%= edit ? "编辑需求" : "新增需求" %></h2>
        <div class="sub"><%= edit ? "修改需求描述与验收标准，保存后自动写入变更记录。" : "填写需求条目并设置优先级。" %></div>
    </div>
    <div class="flex">
        <a class="btn" href="<%= ctx %>/requirement?action=list">返回需求列表</a>
    </div>
</div>

<div class="card">
    <form method="post" action="<%= ctx %>/requirement?action=save">
        <% if (edit) { %>
        <input type="hidden" name="id" value="<%= row.get("id") %>">
        <div class="field">
            <label>编号</label>
            <input type="text" value="<%= h(row.get("req_no")) %>" readonly>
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
            <label>需求标题 *</label>
            <input type="text" name="title" maxlength="200" required
                   value="<%= edit ? h(row.get("title")) : "" %>" placeholder="例如：首页信息架构改版">
        </div>
        <div class="field" style="margin-top:12px">
            <label>需求描述</label>
            <textarea name="description" rows="4" maxlength="2000"
                      placeholder="需求的业务背景与功能描述"><%= edit ? h(row.get("description")) : "" %></textarea>
        </div>
        <div class="field" style="margin-top:12px">
            <label>验收标准</label>
            <textarea name="acceptance" rows="3" maxlength="2000"
                      placeholder="可验证的验收条件"><%= edit ? h(row.get("acceptance")) : "" %></textarea>
        </div>
        <div class="flex" style="margin-top:12px">
            <div class="field">
                <label>优先级</label>
                <select name="priority">
                    <option value="HIGH" <%= edit && "HIGH".equals(row.get("priority")) ? "selected" : "" %>>高</option>
                    <option value="MID" <%= !edit || "MID".equals(row.get("priority")) ? "selected" : "" %>>中</option>
                    <option value="LOW" <%= edit && "LOW".equals(row.get("priority")) ? "selected" : "" %>>低</option>
                </select>
            </div>
            <div class="field">
                <label>状态</label>
                <select name="status">
                    <%
                        String st = edit ? row.get("status") : "DRAFT";
                        String[][] stat = {{"DRAFT", "草稿"}, {"REVIEWING", "评审中"}, {"APPROVED", "已批准"},
                                {"REJECTED", "已拒绝"}, {"IMPLEMENTED", "已实现"}, {"REVOKED", "已撤销"}};
                        for (String[] s2 : stat) {
                    %>
                    <option value="<%= s2[0] %>" <%= s2[0].equals(st) ? "selected" : "" %>><%= s2[1] %></option>
                    <% } %>
                </select>
            </div>
        </div>
        <div class="flex" style="margin-top:16px">
            <button class="btn btn-primary" type="submit">保存</button>
            <a class="btn" href="<%= ctx %>/requirement?action=list">取消</a>
        </div>
    </form>
</div>
<%@ include file="/WEB-INF/inc/foot.jspf" %>
