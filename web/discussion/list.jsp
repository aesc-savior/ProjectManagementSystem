<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,java.util.*" %>
<%
  String pageTitle = "讨论区";
  String active = "discussion";
  List<Map<String, String>> rows = (List<Map<String, String>>) request.getAttribute("rows");
  if (rows == null) rows = new ArrayList<Map<String, String>>();
  List<Map<String, String>> projects = (List<Map<String, String>>) request.getAttribute("projects");
  if (projects == null) projects = new ArrayList<Map<String, String>>();
  List<Map<String, String>> tasks = (List<Map<String, String>>) request.getAttribute("tasks");
  if (tasks == null) tasks = new ArrayList<Map<String, String>>();
  String fProjectId = (String) request.getAttribute("fProjectId");
  if (fProjectId == null) fProjectId = "";
  String fTaskId = (String) request.getAttribute("fTaskId");
  if (fTaskId == null) fTaskId = "";
  String fKeyword = (String) request.getAttribute("fKeyword");
  if (fKeyword == null) fKeyword = "";
  String fStatus = (String) request.getAttribute("fStatus");
  if (fStatus == null) fStatus = "";
%>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<div class="page-title">
  <div>
    <h2>讨论区</h2>
    <div class="sub">按项目 / 任务发起主题讨论，回复支持文件共享</div>
  </div>
  <div>
    <a class="btn btn-primary" href="<%= ctx %>/discussion?action=addForm">发起讨论</a>
  </div>
</div>

<form class="filters" method="get" action="<%= ctx %>/discussion">
  <input type="hidden" name="action" value="list">
  <div class="field">
    <label>项目</label>
    <select name="projectId" onchange="this.form.submit()">
      <option value="">全部项目</option>
      <% for (Map<String, String> p : projects) { %>
      <option value="<%= p.get("id") %>" <%= p.get("id").equals(fProjectId) ? "selected" : "" %>>
        <%= h(p.get("name")) %>
      </option>
      <% } %>
    </select>
  </div>
  <div class="field">
    <label>任务</label>
    <select name="taskId">
      <option value="">全部</option>
      <option value="0" <%= "0".equals(fTaskId) ? "selected" : "" %>>项目板块</option>
      <% for (Map<String, String> t : tasks) { %>
      <option value="<%= t.get("id") %>" <%= t.get("id").equals(fTaskId) ? "selected" : "" %>>
        <%= h(t.get("title")) %>
      </option>
      <% } %>
    </select>
  </div>
  <div class="field">
    <label>状态</label>
    <select name="status">
      <option value="">全部</option>
      <option value="OPEN" <%= "OPEN".equals(fStatus) ? "selected" : "" %>>讨论中</option>
      <option value="CLOSED" <%= "CLOSED".equals(fStatus) ? "selected" : "" %>>已关闭</option>
    </select>
  </div>
  <div class="field grow">
    <label>关键词</label>
    <input type="text" name="keyword" value="<%= h(fKeyword) %>" placeholder="主题或内容">
  </div>
  <div class="field">
    <label>&nbsp;</label>
    <button class="btn btn-primary" type="submit">查询</button>
  </div>
</form>

<div class="card">
  <table class="grid">
    <thead>
    <tr>
      <th>主题</th>
      <th>项目</th>
      <th>任务</th>
      <th>发起人</th>
      <th>回复</th>
      <th>最后回复</th>
      <th>状态</th>
      <th>操作</th>
    </tr>
    </thead>
    <tbody>
    <% if (rows.isEmpty()) { %>
    <tr><td colspan="8"><div class="empty">还没有讨论，点右上角“发起讨论”。</div></td></tr>
    <% } %>
    <% for (Map<String, String> r : rows) {
      String st = r.get("status");
      String taskTitle = r.get("task_title");
      if (taskTitle == null || taskTitle.isEmpty()) taskTitle = "项目板块";
    %>
    <tr>
      <td><a href="<%= ctx %>/discussion?action=view&id=<%= r.get("id") %>"><%= h(r.get("title")) %></a></td>
      <td><%= h(r.get("project_name")) %></td>
      <td><%= h(taskTitle) %></td>
      <td><%= h(r.get("creator")) %></td>
      <td><%= h(r.get("reply_count")) %></td>
      <td><%= h(r.get("last_reply_time")) %></td>
      <td>
                <span class="badge <%= "OPEN".equals(st) ? "badge-approved" : "badge-disabled" %>">
                    <%= "OPEN".equals(st) ? "讨论中" : "已关闭" %>
                </span>
      </td>
      <td><a class="btn btn-sm" href="<%= ctx %>/discussion?action=view&id=<%= r.get("id") %>">查看</a></td>
    </tr>
    <% } %>
    </tbody>
  </table>
</div>
<%@ include file="/WEB-INF/inc/foot.jspf" %>