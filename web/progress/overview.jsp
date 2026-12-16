<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,java.util.*" %>
<% String pageTitle = "进度管理"; String active = "progress"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%!
  private String pct(Object v) {
    if (v == null) return "-";
    return String.format("%.1f%%", ((Number) v).doubleValue());
  }

  private String devText(Object v) {
    if (v == null) return "-";
    double d = ((Number) v).doubleValue();
    return (d > 0 ? "+" : "") + String.format("%.1f", d) + " pp";
  }

  private String devColor(Object v) {
    double d = v == null ? 0 : ((Number) v).doubleValue();
    if (d < -15) return "#c0392b";
    if (d < -5) return "#b7791f";
    return "#2e7d32";
  }
%>
<%
  List<Map<String, String>> projects =
          (List<Map<String, String>>) request.getAttribute("projects");
  String projectId = (String) request.getAttribute("projectId");
  if (projectId == null) projectId = "";
  Map<String, String> project = (Map<String, String>) request.getAttribute("project");
  Map<String, Object> summary = (Map<String, Object>) request.getAttribute("summary");
  List<Map<String, Object>> rows = summary == null
          ? new ArrayList<Map<String, Object>>()
          : (List<Map<String, Object>>) summary.get("rows");
  String empty = (String) request.getAttribute("empty");
%>

<div class="page-title">
  <div>
    <h2>进度管理</h2>
    <div class="sub">
      <% if (project != null) { %>
      <%= h(project.get("name")) %>：实际进度 vs 计划进度，按任务、阶段、项目三级汇总。
      <% } else { %>
      选择项目查看进度偏差。
      <% } %>
    </div>
  </div>
  <div class="flex">
    <a class="btn" href="<%= ctx %>/progress?action=milestones&projectId=<%= h(projectId) %>">里程碑</a>
    <a class="btn" href="<%= ctx %>/progress?action=worklogs&projectId=<%= h(projectId) %>">工时统计</a>
    <a class="btn" href="<%= ctx %>/progress?action=gantt&projectId=<%= h(projectId) %>">甘特图</a>
    <a class="btn" href="<%= ctx %>/progress?action=report&projectId=<%= h(projectId) %>">进度报告</a>
    <a class="btn" href="<%= ctx %>/progress?action=burn&projectId=<%= h(projectId) %>">燃尽/燃起</a>
  </div>
</div>

<div class="card">
  <form class="filters" method="get" action="<%= ctx %>/progress">
    <input type="hidden" name="action" value="overview">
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
  </form>
</div>

<% if (empty != null) { %>
<div class="card"><div class="empty"><%= h(empty) %></div></div>
<% } else if (summary != null) { %>

<div class="stats">
  <div class="stat">
    <div class="label">实际进度</div>
    <div class="value"><%= pct(summary.get("actual")) %></div>
    <div class="hint">按叶子任务工时加权</div>
  </div>
  <div class="stat">
    <div class="label">计划进度</div>
    <div class="value"><%= pct(summary.get("planned")) %></div>
    <div class="hint">按起止日期计算</div>
  </div>
  <div class="stat">
    <div class="label">偏差</div>
    <div class="value" style="color:<%= devColor(summary.get("deviation")) %>">
      <%= devText(summary.get("deviation")) %>
    </div>
    <div class="hint">实际 - 计划，负数为落后</div>
  </div>
  <div class="stat">
    <div class="label">延期任务</div>
    <div class="value"><%= summary.get("delayed") %></div>
    <div class="hint">共 <%= summary.get("total") %> 个叶子任务，已完成 <%= summary.get("done") %> 个</div>
  </div>
</div>
<%
  List<Map<String, Object>> alerts = summary == null ? null
          : (List<Map<String, Object>>) summary.get("alerts");
  if (alerts == null) alerts = new ArrayList<Map<String, Object>>();
%>
<div class="sub" style="margin:6px 0 10px;">
  关键路径：<%= summary.get("criticalCount") == null ? 0 : summary.get("criticalCount") %> 个任务，总工期 <%= summary.get("criticalDays") == null ? 0 : summary.get("criticalDays") %> 天
</div>
<% if (!alerts.isEmpty()) { %>
<div class="card">
  <h3>进度预警</h3>
  <table class="grid">
    <thead>
    <tr><th>任务</th><th>负责人</th><th>截止日期</th><th>延期</th><th>状态</th></tr>
    </thead>
    <tbody>
    <% for (Map<String, Object> a : alerts) { %>
    <tr>
      <td><a href="<%= ctx %>/task?action=editForm&id=<%= a.get("id") %>"><%= h(a.get("title")) %></a></td>
      <td><%= h(a.get("assignee")) %></td>
      <td><%= h(a.get("due_date")) %></td>
      <td>
        <% int od = ((Integer) a.get("overdue")).intValue(); %>
        <%= od > 0 ? "延期 " + od + " 天" : "即将到期" %>
      </td>
      <td><span class="<%= taskStatusBadge(String.valueOf(a.get("status"))) %>">
        <%= taskStatusText(String.valueOf(a.get("status"))) %></span></td>
    </tr>
    <% } %>
    </tbody>
  </table>
</div>
<% } %>
<div class="card">
  <table class="grid">
    <thead>
    <tr>
      <th>对象</th><th>负责人</th><th>计划开始</th><th>计划完成</th>
      <th>实际进度</th><th>计划进度</th><th>偏差</th><th>状态</th><th>延期</th>
    </tr>
    </thead>
    <tbody>
    <% for (Map<String, Object> r : rows) {
      int level = ((Integer) r.get("level")).intValue();
      boolean leaf = Boolean.TRUE.equals(r.get("leaf"));
      int overdue = ((Integer) r.get("overdue")).intValue();
      String status = String.valueOf(r.get("status"));
      StringBuilder indent = new StringBuilder();
      for (int i = 0; i < level; i++) indent.append("&nbsp;&nbsp;&nbsp;");
    %>
    <tr>
      <td>
        <%= indent.toString() %>
        <% if (level == 0 && !leaf) { %><span class="badge badge-normal">阶段</span> <% } %>
        <a href="<%= ctx %>/task?action=editForm&id=<%= r.get("id") %>"><%= h(r.get("title")) %></a>
      </td>
      <td><%= h(r.get("assignee")) %></td>
      <td class="nowrap"><%= h(r.get("start_date")) %></td>
      <td class="nowrap"><%= h(r.get("due_date")) %></td>
      <td>
        <div class="progress"><i style="width:<%= r.get("actual") %>%"></i></div>
        <span class="hint"><%= pct(r.get("actual")) %></span>
      </td>
      <td><%= pct(r.get("planned")) %></td>
      <td style="color:<%= devColor(r.get("deviation")) %>"><%= devText(r.get("deviation")) %></td>
      <td><span class="<%= taskStatusBadge(status) %>"><%= taskStatusText(status) %></span></td>
      <td>
        <% if (overdue > 0) { %>
        <span style="color:#c0392b">延期 <%= overdue %> 天</span>
        <% } else { %>-<% } %>
      </td>
    </tr>
    <% } %>
    </tbody>
  </table>
</div>
<% } %>

<%@ include file="/WEB-INF/inc/foot.jspf" %>