<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,java.util.*" %>
<% String pageTitle = "里程碑"; String active = "progress"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%
  Map<String, String> row = (Map<String, String>) request.getAttribute("row");
  if (row == null) row = new HashMap<String, String>();
  String id = row.get("id") == null ? "" : row.get("id");
  String projectId = (String) request.getAttribute("projectId");
  if (projectId == null) projectId = row.get("project_id");
  if (projectId == null) projectId = "";
  List<Map<String, String>> projects =
          (List<Map<String, String>>) request.getAttribute("projects");
  if (projects == null) projects = new ArrayList<Map<String, String>>();
  List<Map<String, String>> users =
          (List<Map<String, String>>) request.getAttribute("users");
  if (users == null) users = new ArrayList<Map<String, String>>();
  String vStatus = row.get("status");
  if (vStatus == null || vStatus.isEmpty()) vStatus = "PENDING";
  String vOwner = row.get("owner_id");
  if (vOwner == null) vOwner = "";
  String vWarn = row.get("warn_days");
  if (vWarn == null || vWarn.isEmpty()) vWarn = "3";
%>

<div class="page-title">
  <div>
    <h2><%= id.isEmpty() ? "新建里程碑" : "编辑里程碑" %></h2>
    <div class="sub">设置项目节点、计划日期、验收标准和完成状态。</div>
  </div>
  <a class="btn" href="<%= ctx %>/progress?action=milestones&projectId=<%= h(projectId) %>">返回列表</a>
</div>

<div class="card">
  <form method="post" action="<%= ctx %>/progress">
    <input type="hidden" name="action" value="saveMilestone">
    <input type="hidden" name="id" value="<%= h(id) %>">
    <div class="form-grid">
      <div class="field">
        <label>项目</label>
        <select name="projectId" required>
          <% for (Map<String, String> p : projects) { %>
          <option value="<%= p.get("id") %>" <%= p.get("id").equals(projectId) ? "selected" : "" %>>
            <%= h(p.get("name")) %>
          </option>
          <% } %>
        </select>
      </div>
      <div class="field">
        <label>里程碑名称</label>
        <input type="text" name="name" required maxlength="255" value="<%= h(row.get("name")) %>">
      </div>
      <div class="field">
        <label>负责人</label>
        <select name="ownerId">
          <option value="">未指定</option>
          <% for (Map<String, String> u : users) { %>
          <option value="<%= u.get("id") %>" <%= u.get("id").equals(vOwner) ? "selected" : "" %>>
            <%= h(u.get("user_name")) %>
          </option>
          <% } %>
        </select>
      </div>
      <div class="field">
        <label>计划完成日期</label>
        <input type="date" name="dueDate" value="<%= h(row.get("due_date")) %>">
      </div>
      <div class="field">
        <label>状态</label>
        <select name="status">
          <option value="PENDING" <%= "PENDING".equals(vStatus) ? "selected" : "" %>>待达成</option>
          <option value="REACHED" <%= "REACHED".equals(vStatus) ? "selected" : "" %>>已达成</option>
          <option value="MISSED" <%= "MISSED".equals(vStatus) ? "selected" : "" %>>未达成</option>
        </select>
      </div>
      <div class="field">
        <label>提前预警天数</label>
        <input type="number" name="warnDays" min="0" max="60" value="<%= h(vWarn) %>">
      </div>
      <div class="field">
        <label>实际完成日期</label>
        <input type="date" name="actualDate" value="<%= h(row.get("actual_date")) %>">
        <div class="hint">状态选“已达成”时，留空表示今天。</div>
      </div>
      <div class="field full">
        <label>描述</label>
        <textarea name="description" rows="3"><%= h(row.get("description")) %></textarea>
      </div>
      <div class="field full">
        <label>验收标准</label>
        <textarea name="acceptance" rows="4"><%= h(row.get("acceptance")) %></textarea>
      </div>
    </div>
    <div class="flex" style="margin-top:16px">
      <button class="btn btn-primary" type="submit">保存</button>
      <a class="btn" href="<%= ctx %>/progress?action=milestones&projectId=<%= h(projectId) %>">取消</a>
    </div>
  </form>
</div>

<%@ include file="/WEB-INF/inc/foot.jspf" %>