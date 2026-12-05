<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,java.util.*" %>
<%
  String pageTitle = "讨论详情";
  String active = "discussion";
  Map<String, String> row = (Map<String, String>) request.getAttribute("row");
  if (row == null) {
    response.sendRedirect(request.getContextPath() + "/discussion?action=list");
    return;
  }
  List<Map<String, String>> replies = (List<Map<String, String>>) request.getAttribute("replies");
  if (replies == null) replies = new ArrayList<Map<String, String>>();
  boolean canManage = Boolean.TRUE.equals(request.getAttribute("canManage"));
  boolean canReply = Boolean.TRUE.equals(request.getAttribute("canReply"));
  String uid = (String) session.getAttribute("uid");
  if (uid == null) uid = "";
  String st = row.get("status");
  String taskTitle = row.get("task_title");
  if (taskTitle == null || taskTitle.isEmpty()) taskTitle = "项目板块";
%>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<div class="page-title">
  <div>
    <h2><%= h(row.get("title")) %></h2>
    <div class="sub">
      <%= h(row.get("project_name")) %>　·　<%= h(taskTitle) %>　·　
      <%= h(row.get("creator")) %>　·　<%= h(row.get("create_time")) %>
      <span class="badge <%= "OPEN".equals(st) ? "badge-approved" : "badge-disabled" %>">
                <%= "OPEN".equals(st) ? "讨论中" : "已关闭" %>
            </span>
    </div>
  </div>
  <div class="ops">
    <a class="btn" href="<%= ctx %>/discussion?action=list">返回列表</a>
    <% if (canManage) { %>
    <% if ("OPEN".equals(st)) { %>
    <form method="post" action="<%= ctx %>/discussion?action=close" style="display:inline"
          onsubmit="return confirm('关闭后不能再回复，确认？')">
      <input type="hidden" name="id" value="<%= row.get("id") %>">
      <button class="btn" type="submit">关闭讨论</button>
    </form>
    <% } else { %>
    <form method="post" action="<%= ctx %>/discussion?action=reopen" style="display:inline">
      <input type="hidden" name="id" value="<%= row.get("id") %>">
      <button class="btn" type="submit">重新打开</button>
    </form>
    <% } %>
    <form method="post" action="<%= ctx %>/discussion?action=delete" style="display:inline"
          onsubmit="return confirm('删除后列表不可见，确认？')">
      <input type="hidden" name="id" value="<%= row.get("id") %>">
      <button class="btn btn-danger" type="submit">删除</button>
    </form>
    <% } %>
  </div>
</div>

<div class="card">
  <div class="body-text"><%= h(row.get("content")).replace("\n", "<br>") %></div>
  <% if (!row.get("attach_path").isEmpty()) { %>
  <div class="hint" style="margin-top:12px">
    附件：
    <a href="<%= ctx %>/attachment?action=discussionTopic&id=<%= row.get("id") %>">
      <%= h(row.get("attach_name")) %>
    </a>
  </div>
  <% } %>
</div>

<h3>回复（<%= replies.size() %>）</h3>
<% if (replies.isEmpty()) { %>
<div class="empty">还没有回复。</div>
<% } %>
<% for (Map<String, String> r : replies) { %>
<div class="card" id="r<%= r.get("id") %>">
  <div class="flex">
    <b><%= h(r.get("user_name")) %></b>
    <span class="muted"><%= h(r.get("create_time")) %></span>
  </div>
  <% if (!"0".equals(r.get("parent_id"))) { %>
  <div class="hint">回复 @<%= h(r.get("parent_user")) %>：<%= h(r.get("parent_content")) %></div>
  <% } %>
  <div class="body-text"><%= h(r.get("content")).replace("\n", "<br>") %></div>
  <% if (!r.get("attach_path").isEmpty()) { %>
  <div class="hint">
    附件：
    <a href="<%= ctx %>/attachment?action=discussionReply&id=<%= r.get("id") %>">
      <%= h(r.get("attach_name")) %>
    </a>
  </div>
  <% } %>
  <div class="ops">
    <% if (canReply) { %>
    <button type="button" class="btn btn-sm"
            data-name="<%= h(r.get("user_name")) %>"
            onclick="replyTo('<%= r.get("id") %>', this.dataset.name)">回复</button>
    <% } %>
    <% if (canManage || uid.equals(r.get("user_id"))) { %>
    <form method="post" action="<%= ctx %>/discussion?action=deleteReply" style="display:inline"
          onsubmit="return confirm('删除这条回复？')">
      <input type="hidden" name="id" value="<%= r.get("id") %>">
      <button class="btn btn-sm btn-danger" type="submit">删除</button>
    </form>
    <% } %>
  </div>
</div>
<% } %>

<% if (canReply) { %>
<div class="card">
  <h3>发表回复</h3>
  <form method="post" action="<%= ctx %>/discussion?action=reply" enctype="multipart/form-data">
    <input type="hidden" name="id" value="<%= row.get("id") %>">
    <input type="hidden" name="parentId" id="parentId" value="0">
    <div id="replyHint" class="hint"></div>
    <div class="field full">
      <textarea name="content" rows="4" placeholder="写回复；也可以只传附件"></textarea>
    </div>
    <div class="field full">
      <label>附件（可选）</label>
      <input type="file" name="file">
    </div>
    <button class="btn btn-primary" type="submit">发表回复</button>
  </form>
</div>
<script>
  function replyTo(id, name) {
    document.getElementById('parentId').value = id;
    document.getElementById('replyHint').textContent = '回复 @' + name;
    document.querySelector('textarea[name="content"]').focus();
  }
</script>
<% } %>
<%@ include file="/WEB-INF/inc/foot.jspf" %>