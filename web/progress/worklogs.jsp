<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,java.util.*" %>
<% String pageTitle = "工时统计"; String active = "progress"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%
  List<Map<String, String>> rows = (List<Map<String, String>>) request.getAttribute("rows");
  if (rows == null) rows = new ArrayList<Map<String, String>>();
  List<Map<String, String>> projects =
          (List<Map<String, String>>) request.getAttribute("projects");
  if (projects == null) projects = new ArrayList<Map<String, String>>();
  List<Map<String, String>> tasks =
          (List<Map<String, String>>) request.getAttribute("tasks");
  if (tasks == null) tasks = new ArrayList<Map<String, String>>();
  List<Map<String, String>> users =
          (List<Map<String, String>>) request.getAttribute("users");
  if (users == null) users = new ArrayList<Map<String, String>>();
  Map<String, String> summary =
          (Map<String, String>) request.getAttribute("summary");
  if (summary == null) summary = new HashMap<String, String>();
  String projectId = (String) request.getAttribute("projectId");
  if (projectId == null) projectId = "";
  Map<String, String> project = (Map<String, String>) request.getAttribute("project");
  String empty = (String) request.getAttribute("empty");
  String fTaskId = (String) request.getAttribute("fTaskId");
  String fUserId = (String) request.getAttribute("fUserId");
  String fFrom = (String) request.getAttribute("fFrom");
  String fTo = (String) request.getAttribute("fTo");
  if (fTaskId == null) fTaskId = "";
  if (fUserId == null) fUserId = "";
  if (fFrom == null) fFrom = "";
  if (fTo == null) fTo = "";
  boolean canManage = Boolean.TRUE.equals(request.getAttribute("canManage"));
  String uid = (String) session.getAttribute("uid");
%>

<div class="page-title">
  <div>
    <h2>工时统计</h2>
    <div class="sub">
      <% if (project != null) { %>
      <%= h(project.get("name")) %>：任务计划工时与实际工时偏差。
      <% } else { %>
      选择项目查看工时。
      <% } %>
    </div>
  </div>
  <div class="flex">
    <a class="btn" href="<%= ctx %>/progress?action=overview&projectId=<%= h(projectId) %>">进度总览</a>
    <a class="btn" href="<%= ctx %>/progress?action=milestones&projectId=<%= h(projectId) %>">里程碑</a>
    <a class="btn btn-primary" href="<%= ctx %>/progress?action=worklogs&projectId=<%= h(projectId) %>">工时统计</a>
  </div>
</div>

<div class="card">
  <form class="filters" method="get" action="<%= ctx %>/progress">
    <input type="hidden" name="action" value="worklogs">
    <div class="field grow">
      <label>项目</label>
      <select name="projectId" onchange="this.form.submit()">
        <% for (Map<String, String> p : projects) { %>
        <option value="<%= p.get("id") %>" <%= p.get("id").equals(projectId) ? "selected" : "" %>>
          <%= h(p.get("name")) %>
        </option>
        <% } %>
      </select>
    </div>
    <div class="field">
      <label>任务</label>
      <select name="taskId">
        <option value="">全部</option>
        <% for (Map<String, String> t : tasks) { %>
        <option value="<%= t.get("id") %>" <%= t.get("id").equals(fTaskId) ? "selected" : "" %>>
          <%= h(t.get("title")) %>
        </option>
        <% } %>
      </select>
    </div>
    <div class="field">
      <label>填报人</label>
      <select name="userId">
        <option value="">全部</option>
        <% for (Map<String, String> u : users) { %>
        <option value="<%= u.get("id") %>" <%= u.get("id").equals(fUserId) ? "selected" : "" %>>
          <%= h(u.get("user_name")) %>
        </option>
        <% } %>
      </select>
    </div>
    <div class="field">
      <label>开始日期</label>
      <input type="date" name="from" value="<%= h(fFrom) %>">
    </div>
    <div class="field">
      <label>结束日期</label>
      <input type="date" name="to" value="<%= h(fTo) %>">
    </div>
    <div class="field">
      <label>&nbsp;</label>
      <div class="flex">
        <button class="btn btn-primary" type="submit">查询</button>
        <a class="btn" href="<%= ctx %>/progress?action=worklogs&projectId=<%= h(projectId) %>">重置</a>
      </div>
    </div>
  </form>
</div>

<% if (empty != null) { %>
<div class="card"><div class="empty"><%= h(empty) %></div></div>
<% } else { %>

<div class="stats">
  <div class="stat">
    <div class="label">筛选工时合计</div>
    <div class="value"><%= h(summary.get("total_hours")) %> h</div>
    <div class="hint">共 <%= h(summary.get("cnt")) %> 条工时记录</div>
  </div>
  <div class="stat">
    <div class="label">任务数</div>
    <div class="value"><%= tasks.size() %></div>
    <div class="hint">当前项目任务</div>
  </div>
</div>

<div class="card">
  <div class="flex" style="margin-bottom:12px">
    <% if (!isViewer && Db.isId(projectId)) { %>
    <a class="btn btn-primary"
       href="<%= ctx %>/progress?action=worklogForm&projectId=<%= h(projectId) %>">+ 新增工时记录</a>
    <% } %>
  </div>

  <% if (rows.isEmpty()) { %>
  <div class="empty">暂无工时记录。</div>
  <% } else { %>
  <table class="grid">
    <thead>
    <tr>
      <th>日期</th><th>任务</th><th>填报人</th><th>工时</th><th>说明</th><th>操作</th>
    </tr>
    </thead>
    <tbody>
    <% for (Map<String, String> r : rows) {
      String id = r.get("id");
      boolean canEdit = canManage || uid.equals(r.get("user_id"));
    %>
    <tr>
      <td class="nowrap"><%= h(r.get("work_date")) %></td>
      <td>
        <a href="<%= ctx %>/task?action=editForm&id=<%= r.get("task_id") %>">
          <%= h(r.get("task_title")) %>
        </a>
      </td>
      <td><%= h(r.get("user_display")) %></td>
      <td><%= h(r.get("hours")) %> h</td>
      <td><%= h(r.get("content")) %></td>
      <td class="ops">
        <% if (canEdit) { %>
        <a class="btn btn-sm"
           href="<%= ctx %>/progress?action=worklogForm&id=<%= id %>">编辑</a>
        <form method="post" action="<%= ctx %>/progress" style="display:inline"
              onsubmit="return confirm('确认删除该工时记录？')">
          <input type="hidden" name="action" value="deleteWorklog">
          <input type="hidden" name="id" value="<%= id %>">
          <button class="btn btn-sm" type="submit">删除</button>
        </form>
        <% } %>
      </td>
    </tr>
    <% } %>
    </tbody>
  </table>
  <% } %>
</div>

<% if (!tasks.isEmpty()) { %>
<div class="card">
  <div style="font-weight:600;margin-bottom:10px">任务计划 vs 实际工时</div>
  <table class="grid">
    <thead>
    <tr>
      <th>任务</th><th>计划工时</th><th>实际工时</th><th>偏差</th><th>偏差原因</th>
    </tr>
    </thead>
    <tbody>
    <% for (Map<String, String> t : tasks) {
      double dev = 0;
      try {
        dev = Double.parseDouble(t.get("deviation_hours"));
      } catch (Exception ignore) {
      }
    %>
    <tr>
      <td><a href="<%= ctx %>/task?action=editForm&id=<%= t.get("id") %>"><%= h(t.get("title")) %></a></td>
      <td><%= h(t.get("estimate_hours")) %> h</td>
      <td><%= h(t.get("actual_hours")) %> h</td>
      <td style="color:<%= dev > 0 ? "#c0392b" : (dev < 0 ? "#2e7d32" : "#555") %>">
        <%= h(t.get("deviation_hours")) %> h
      </td>
      <td><%= h(t.get("deviation_reason")) %></td>
    </tr>
    <% } %>
    </tbody>
  </table>
</div>
<% } %>
<% } %>

<%@ include file="/WEB-INF/inc/foot.jspf" %>