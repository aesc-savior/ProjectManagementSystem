<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="java.util.*" %>
<% String pageTitle = "进度报告"; String active = "progress"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%!
  private double num(Object v) {
    if (v == null) return 0;
    try { return Double.parseDouble(String.valueOf(v)); } catch (Exception e) { return 0; }
  }

  private String pct(Object v) {
    if (v == null) return "-";
    return String.format("%.1f%%", num(v));
  }

  private String devText(Object v) {
    double d = num(v);
    return (d > 0 ? "+" : "") + String.format("%.1f", d) + " pp";
  }

  private String devColor(Object v) {
    double d = num(v);
    if (d < -15) return "#c0392b";
    if (d < -5) return "#b7791f";
    return "#2e7d32";
  }
%>
<%
  List<Map<String, String>> projects =
          (List<Map<String, String>>) request.getAttribute("projects");
  if (projects == null) projects = new ArrayList<Map<String, String>>();
  List<Map<String, String>> snaps =
          (List<Map<String, String>>) request.getAttribute("snapshots");
  if (snaps == null) snaps = new ArrayList<Map<String, String>>();
  Map<String, String> project =
          (Map<String, String>) request.getAttribute("project");
  String projectId = (String) request.getAttribute("projectId");
  if (projectId == null) projectId = "";
  String type = (String) request.getAttribute("type");
  if (type == null) type = "week";
  String from = (String) request.getAttribute("from");
  String to = (String) request.getAttribute("to");
  String empty = (String) request.getAttribute("empty");
  boolean canManage = Boolean.TRUE.equals(request.getAttribute("canManage"));
  Map<String, String> last = snaps.isEmpty() ? null : snaps.get(snaps.size() - 1);
  String typeLabel = "day".equals(type) ? "日报" : ("month".equals(type) ? "月报" : "周报");
%>

<div class="page-title">
  <div>
    <h2>进度报告</h2>
    <div class="sub">
      <% if (project != null) { %>
      <%= h(project.get("name")) %>：<%= typeLabel %>（<%= h(from) %> ~ <%= h(to) %>）
      <% } else { %>
      选择项目查看进度快照报告。
      <% } %>
    </div>
  </div>
  <div class="flex">
    <a class="btn" href="<%= ctx %>/progress?action=overview&projectId=<%= h(projectId) %>">返回进度</a>
    <a class="btn" href="<%= ctx %>/progress?action=burn&projectId=<%= h(projectId) %>">燃尽/燃起</a>
    <a class="btn" href="javascript:window.print()">打印</a>
  </div>
</div>

<div class="card">
  <form class="filters" method="get" action="<%= ctx %>/progress">
    <input type="hidden" name="action" value="report">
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
      <label>周期</label>
      <select name="type" onchange="this.form.submit()">
        <option value="day" <%= "day".equals(type) ? "selected" : "" %>>日报</option>
        <option value="week" <%= "week".equals(type) ? "selected" : "" %>>周报</option>
        <option value="month" <%= "month".equals(type) ? "selected" : "" %>>月报</option>
      </select>
    </div>
    <div class="field">
      <label>&nbsp;</label>
      <% if (canManage) { %>
      <button class="btn" type="submit"
              formaction="<%= ctx %>/progress?action=snapshot"
              formmethod="post">生成今日快照</button>
      <% } %>
    </div>
  </form>
</div>

<% if (empty != null) { %>
<div class="card"><div class="empty"><%= h(empty) %></div></div>
<% } else if (last != null) { %>
<div class="stats">
  <div class="stat">
    <div class="label">实际进度</div>
    <div class="value"><%= pct(last.get("actual_progress")) %></div>
    <div class="hint">快照日期：<%= h(last.get("snap_date")) %></div>
  </div>
  <div class="stat">
    <div class="label">计划进度</div>
    <div class="value"><%= pct(last.get("planned_progress")) %></div>
    <div class="hint">按日期计算</div>
  </div>
  <div class="stat">
    <div class="label">偏差</div>
    <div class="value" style="color:<%= devColor(last.get("deviation")) %>">
      <%= devText(last.get("deviation")) %>
    </div>
    <div class="hint">实际 - 计划</div>
  </div>
  <div class="stat">
    <div class="label">延期任务</div>
    <div class="value"><%= h(last.get("delayed_tasks")) %></div>
    <div class="hint">共 <%= h(last.get("total_tasks")) %> 个，完成 <%= h(last.get("done_tasks")) %> 个</div>
  </div>
</div>
<% } %>

<div class="card">
  <table class="grid">
    <thead>
    <tr>
      <th>日期</th><th>实际进度</th><th>计划进度</th><th>偏差</th>
      <th>任务总数</th><th>已完成</th><th>延期</th>
      <th>总工时</th><th>已完成工时</th><th>剩余工时</th>
    </tr>
    </thead>
    <tbody>
    <% if (snaps.isEmpty()) { %>
    <tr><td colspan="10" class="empty">
      所选周期暂无进度快照。每天 23:55 自动生成；项目经理也可点“生成今日快照”。
    </td></tr>
    <% } else { for (Map<String, String> s : snaps) { %>
    <tr>
      <td class="nowrap"><%= h(s.get("snap_date")) %></td>
      <td><%= pct(s.get("actual_progress")) %></td>
      <td><%= pct(s.get("planned_progress")) %></td>
      <td style="color:<%= devColor(s.get("deviation")) %>"><%= devText(s.get("deviation")) %></td>
      <td><%= h(s.get("total_tasks")) %></td>
      <td><%= h(s.get("done_tasks")) %></td>
      <td><%= h(s.get("delayed_tasks")) %></td>
      <td><%= h(s.get("total_hours")) %></td>
      <td><%= h(s.get("done_hours")) %></td>
      <td><%= h(s.get("remaining_hours")) %></td>
    </tr>
    <% } } %>
    </tbody>
  </table>
</div>

<%@ include file="/WEB-INF/inc/foot.jspf" %>