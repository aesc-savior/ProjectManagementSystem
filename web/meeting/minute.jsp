<!-- 会议纪要 -->
<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,java.util.*" %>
<% String pageTitle = "会议纪要"; String active = "meeting"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%
  String uid = (String) session.getAttribute("uid");
  if (uid == null) uid = "";

  Map<String, String> row = (Map<String, String>) request.getAttribute("row");
  if (row == null) {
    response.sendRedirect(request.getContextPath() + "/meeting?action=list");
    return;
  }
  String vId = row.get("id");

  Map<String, String> minute = (Map<String, String>) request.getAttribute("minute");
  List<Map<String, String>> todos =
          (List<Map<String, String>>) request.getAttribute("todos");
  if (todos == null) todos = new ArrayList<Map<String, String>>();

  List<Map<String, String>> attendees =
          (List<Map<String, String>>) request.getAttribute("attendees");
  if (attendees == null) attendees = new ArrayList<Map<String, String>>();
%>

<div class="page-title">
  <div>
    <h2>会议纪要</h2>
    <div class="sub"><%= h(row.get("topic")) %> · <%= h(row.get("start_time")) %></div>
  </div>
  <div class="flex">
    <a class="btn" href="<%= ctx %>/meeting?action=view&id=<%= vId %>">返回</a>
  </div>
</div>
<form method="post" action="<%= ctx %>/meeting?action=saveMinute&id=<%= vId %>">
  <div class="card">
    <div class="flex" style="justify-content:space-between">
      <h3>会议纪要</h3>
      <span class="muted">记录人：<%= h(curName) %></span>
    </div>

    <div class="field full">
      <label>会议内容</label>
      <textarea name="content" rows="10" maxlength="60000"
                placeholder="会议讨论过程、关键结论..."><%= h(minute == null ? "" : minute.get("content")) %></textarea>
    </div>

    <div class="field full">
      <label>决议事项</label>
      <textarea name="resolution" rows="6" maxlength="20000"
                placeholder="逐条写明确决议..."><%= h(minute == null ? "" : minute.get("resolution")) %></textarea>
    </div>
  </div>

  <div class="card">
    <div class="flex" style="justify-content:space-between">
      <h3>待办任务</h3>
      <button type="button" class="btn btn-sm" onclick="addTodo()">+ 添加待办</button>
    </div>

    <table class="grid" id="todoTable">
      <thead>
      <tr><th>待办内容</th><th>负责人</th><th>截止日期</th><th>状态</th></tr>
      </thead>
      <tbody>
      <% for (Map<String, String> td : todos) {
        boolean linked = !"0".equals(td.get("task_id")); %>
      <tr>
        <td>
          <input type="hidden" name="todoId" value="<%= td.get("id") %>">
          <input type="text" name="todoContent" maxlength="500"
                 value="<%= h(td.get("content")) %>" <%= linked ? "readonly" : "" %>>
        </td>
        <td>
          <% if (linked) { %>
          <input type="hidden" name="todoOwnerId" value="<%= h(td.get("owner_id")) %>">
          <input type="text" value="<%= h(td.get("owner")) %>" readonly>
          <% } else { %>
          <select name="todoOwnerId">
            <option value="">未指定</option>
            <% for (Map<String, String> u : attendees) { %>
            <option value="<%= u.get("user_id") %>"
                    <%= u.get("user_id").equals(td.get("owner_id")) ? "selected" : "" %>>
              <%= h(u.get("user_name")) %>
            </option>
            <% } %>
          </select>
          <% } %>
        </td>
        <td>
          <input type="date" name="todoDue" value="<%= h(td.get("due_date")) %>"
            <%= linked ? "readonly" : "" %>>
        </td>
        <td>
          <% if (linked) { %>
          <input type="hidden" name="todoStatus" value="<%= h(td.get("status")) %>">
          <span class="badge badge-borrowed">已转任务</span>
          <% } else { %>
          <select name="todoStatus">
            <option value="PENDING" <%= "PENDING".equals(td.get("status")) ? "selected" : "" %>>未完成</option>
            <option value="DONE" <%= "DONE".equals(td.get("status")) ? "selected" : "" %>>已完成</option>
            <option value="CANCELED" <%= "CANCELED".equals(td.get("status")) ? "selected" : "" %>>已取消</option>
          </select>
          <% } %>
        </td>
      </tr>
      <% } %>
      </tbody>
    </table>

    <template id="todoTpl">
      <tr>
        <td><input type="hidden" name="todoId"><input type="text" name="todoContent" maxlength="500"></td>
        <td>
          <select name="todoOwnerId">
            <option value="">未指定</option>
            <% for (Map<String, String> u : attendees) { %>
            <option value="<%= u.get("user_id") %>"><%= h(u.get("user_name")) %></option>
            <% } %>
          </select>
        </td>
        <td><input type="date" name="todoDue"></td>
        <td>
          <select name="todoStatus">
            <option value="PENDING">未完成</option>
            <option value="DONE">已完成</option>
          </select>
        </td>
      </tr>
    </template>

    <div class="flex" style="margin-top:12px">
      <button type="submit" name="publish" value="0" class="btn btn-primary">保存草稿/修改</button>
      <button type="submit" name="publish" value="1" class="btn btn-primary">保存并发布</button>
      <a class="btn" href="<%= ctx %>/meeting?action=view&id=<%= vId %>">返回</a>
    </div>
  </div>
</form>

<script>
  function addTodo() {
    var tpl = document.getElementById('todoTpl');
    document.querySelector('#todoTable tbody').appendChild(tpl.content.cloneNode(true));
  }
</script>