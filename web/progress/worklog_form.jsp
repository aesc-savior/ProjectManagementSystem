<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,java.util.*" %>
<% String pageTitle = "工时记录"; String active = "progress"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%
  Map<String, String> row = (Map<String, String>) request.getAttribute("row");
  if (row == null) row = new HashMap<String, String>();
  String id = row.get("id") == null ? "" : row.get("id");
  String projectId = (String) request.getAttribute("projectId");
  if (projectId == null) projectId = row.get("project_id");
  if (projectId == null) projectId = "";
  List<Map<String, String>> tasks =
          (List<Map<String, String>>) request.getAttribute("tasks");
  if (tasks == null) tasks = new ArrayList<Map<String, String>>();
  String vTaskId = row.get("task_id");
  if (vTaskId == null) vTaskId = "";
  String vHours = row.get("hours");
  if (vHours == null || vHours.isEmpty()) vHours = "1.0";
%>

<div class="page-title">
  <div>
    <h2><%= id.isEmpty() ? "新增工时记录" : "编辑工时记录" %></h2>
    <div class="sub">保存后会自动把该任务所有工时汇总回写任务实际工时。</div>
  </div>
  <a class="btn" href="<%= ctx %>/progress?action=worklogs&projectId=<%= h(projectId) %>">返回工时统计</a>
</div>

<div class="card">
  <% if (tasks.isEmpty()) { %>
  <div class="empty">该项目还没有任务，请先到任务管理创建任务。</div>
  <% } else { %>
  <form method="post" action="<%= ctx %>/progress">
    <input type="hidden" name="action" value="saveWorklog">
    <input type="hidden" name="id" value="<%= h(id) %>">
    <input type="hidden" name="projectId" value="<%= h(projectId) %>">
    <div class="form-grid">
      <div class="field full">
        <label>任务</label>
        <select name="taskId" required>
          <% for (Map<String, String> t : tasks) { %>
          <option value="<%= t.get("id") %>" <%= t.get("id").equals(vTaskId) ? "selected" : "" %>>
            <%= h(t.get("title")) %>（计划 <%= h(t.get("estimate_hours")) %> h）
          </option>
          <% } %>
        </select>
      </div>
      <div class="field">
        <label>工作日期</label>
        <input type="date" name="workDate" required value="<%= h(row.get("work_date")) %>">
      </div>
      <div class="field">
        <label>工时（小时）</label>
        <input type="number" name="hours" min="0.1" max="24" step="0.1" required
               value="<%= h(vHours) %>">
      </div>
      <div class="field full">
        <label>工作内容</label>
        <textarea name="content" rows="4" maxlength="1000"><%= h(row.get("content")) %></textarea>
      </div>
    </div>
    <div class="flex" style="margin-top:16px">
      <button class="btn btn-primary" type="submit">保存</button>
      <a class="btn" href="<%= ctx %>/progress?action=worklogs&projectId=<%= h(projectId) %>">取消</a>
    </div>
  </form>
  <% } %>
</div>

<%@ include file="/WEB-INF/inc/foot.jspf" %>