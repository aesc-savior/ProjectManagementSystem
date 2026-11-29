<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,java.util.*" %>
<% String pageTitle = "会议详情"; String active = "meeting"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%
  String uid = (String) session.getAttribute("uid");
  if (uid == null) uid = "";
  Map<String, String> row = (Map<String, String>) request.getAttribute("row");
  List<Map<String, String>> attendees =
          (List<Map<String, String>>) request.getAttribute("attendees");
  if (attendees == null) attendees = new ArrayList<Map<String, String>>();

  String vId = row.get("id");
  String st = MeetingDao.statusText(row);
  boolean canceled = "CANCELED".equals(row.get("status"));
  boolean ended = "已结束".equals(st);
  String myReply = row.get("my_reply") == null ? "" : row.get("my_reply");
  String myReplyReason = row.get("my_reply_reason") == null ? "" : row.get("my_reply_reason");

  boolean canEdit = !canceled
          && (isAdmin || uid.equals(row.get("organizer_id"))
          || (isPm && ProjectDao.canManage(row.get("project_id"), uid, curRole, false)));
  boolean canReply = "PENDING".equals(myReply) && !canceled && !ended
          && row.get("end_time").compareTo(Db.now()) >= 0;
%>
<%
  Map<String, String> minute = (Map<String, String>) request.getAttribute("minute");
  List<Map<String, String>> todos =
          (List<Map<String, String>>) request.getAttribute("todos");
  if (todos == null) todos = new ArrayList<Map<String, String>>();
  boolean canEditMinute = Boolean.TRUE.equals(request.getAttribute("canEditMinute"));
  boolean canSyncTask = Boolean.TRUE.equals(request.getAttribute("canSyncTask"));
%>
<div class="page-title">
  <div>
    <h2><%= h(row.get("topic")) %></h2>
    <div class="sub">
      <span class="<%= meetingBadge(st) %>"><%= st %></span>
      <span class="muted">　<%= h(row.get("start_time")) %> ~ <%= h(row.get("end_time")) %></span>
    </div>
  </div>
  <div class="flex">
    <% if (canEdit) { %>
    <a class="btn" href="<%= ctx %>/meeting?action=editForm&id=<%= vId %>">编辑</a>
    <% } %>
    <a class="btn" href="<%= ctx %>/meeting?action=print&id=<%= vId %>" target="_blank">打印</a>
    <a class="btn" href="<%= ctx %>/meeting?action=list">返回</a>
  </div>
</div>

<% if (canceled) { %>
<div class="alert alert-error">
  <b>会议已取消。</b>
  理由：<%= h(row.get("cancel_reason")) %>　
  时间：<%= h(row.get("cancel_time")) %>
</div>
<% } %>

<div class="card">
  <h3>基本信息</h3>
  <table class="grid">
    <tr><th style="width:120px">关联项目</th><td><%= h(row.get("project_name")) %></td></tr>
    <tr><th>组织人</th><td><%= h(row.get("organizer")) %></td></tr>
    <tr><th>地点</th><td><%= h(row.get("location")) %></td></tr>
    <tr><th>参会人数</th>
      <td>应到 <%= h(row.get("attendee_count")) %>，
        同意 <%= h(row.get("accepted_count")) %>，
        请假 <%= h(row.get("declined_count")) %></td></tr>
    <tr><th>附件</th>
      <td>
        <% if (row.get("attach_name") != null && !row.get("attach_name").isEmpty()) { %>
        <a href="<%= ctx %>/meeting?action=attach&id=<%= vId %>"><%= h(row.get("attach_name")) %></a>
        <% } else { %>
        <span class="muted">无</span>
        <% } %>
      </td></tr>
  </table>
</div>

<div class="card">
  <h3>会议议程</h3>
  <div style="white-space:pre-wrap"><%= h(row.get("agenda")) %></div>
</div>
<div class="card">
  <div class="flex" style="justify-content:space-between">
    <h3>会议纪要</h3>
    <div class="flex">
      <% if (canEditMinute) { %>
      <a class="btn btn-sm" href="<%= ctx %>/meeting?action=minuteForm&id=<%= vId %>">
        <%= minute == null ? "记录纪要" : "编辑纪要" %>
      </a>
      <% } %>
      <% if (minute != null) { %>
      <a class="btn btn-sm" href="<%= ctx %>/meeting?action=print&id=<%= vId %>" target="_blank">打印</a>
      <% } %>
    </div>
  </div>

  <% if (minute == null) { %>
  <div class="empty">暂无会议纪要。</div>
  <% } else { %>
  <div class="muted" style="margin-bottom:6px">
    记录人：<%= h(minute.get("recorder")) %>
    · 状态：<%= "PUBLISHED".equals(minute.get("status")) ? "已发布" : "草稿" %>
  </div>

  <h4>会议内容</h4>
  <div style="white-space:pre-wrap"><%= h(minute.get("content")) %></div>

  <h4>决议事项</h4>
  <div style="white-space:pre-wrap"><%= h(minute.get("resolution")) %></div>

  <h4>待办任务</h4>
  <% if (todos.isEmpty()) { %>
  <div class="empty">暂无待办。</div>
  <% } else { %>
  <table class="grid">
    <thead>
    <tr><th>待办</th><th>负责人</th><th>截止</th><th>状态</th><th>操作</th></tr>
    </thead>
    <tbody>
    <% for (Map<String, String> td : todos) {
      String tdStatus = td.get("show_status");
      String tdText = "DONE".equals(tdStatus) ? "已完成"
              : ("CANCELED".equals(tdStatus) ? "已取消" : "未完成");
      String tdBadge = "DONE".equals(tdStatus) ? "badge badge-approved"
              : ("CANCELED".equals(tdStatus) ? "badge badge-destroyed" : "badge badge-pending");
      boolean linked = !"0".equals(td.get("task_id")); %>
    <tr>
      <td><%= h(td.get("content")) %></td>
      <td><%= h(td.get("owner")) %></td>
      <td><%= h(td.get("due_date")) %></td>
      <td><span class="<%= tdBadge %>"><%= tdText %></span></td>
      <td class="ops">
        <% if (!"DONE".equals(tdStatus) && !"CANCELED".equals(tdStatus)
                && (canEditMinute || uid.equals(td.get("owner_id")))) { %>
        <form method="post" action="<%= ctx %>/meeting?action=todoDone" style="display:inline">
          <input type="hidden" name="todoId" value="<%= td.get("id") %>">
          <button class="btn btn-sm">完成</button>
        </form>
        <% } %>
        <% if (linked) { %>
        <a class="btn btn-sm"
           href="<%= ctx %>/task?action=editForm&id=<%= td.get("task_id") %>">查看任务</a>
        <% } else if (canSyncTask) { %>
        <form method="post" action="<%= ctx %>/meeting?action=todoSync" style="display:inline">
          <input type="hidden" name="todoId" value="<%= td.get("id") %>">
          <button class="btn btn-sm">转任务</button>
        </form>
        <% } %>
      </td>
    </tr>
    <% } %>
    </tbody>
  </table>
  <% } %>
  <% } %>
</div>
<div class="card">
  <h3>参会人回执</h3>
  <table class="grid">
    <thead>
    <tr><th>参会人</th><th>部门</th><th>回执</th><th>理由</th><th>回执时间</th></tr>
    </thead>
    <tbody>
    <% for (Map<String, String> a : attendees) { %>
    <tr>
      <td><%= h(a.get("user_name")) %></td>
      <td><%= h(a.get("dept_name")) %></td>
      <td><span class="<%= replyBadge(a.get("reply_status")) %>"><%= replyText(a.get("reply_status")) %></span></td>
      <td><%= h(a.get("reply_reason")) %></td>
      <td class="nowrap"><%= h(a.get("reply_time")) %></td>
    </tr>
    <% } %>
    </tbody>
  </table>
</div>

<% if (canReply) { %>
<div class="card">
  <h3>会议回执</h3>
  <form method="post" action="<%= ctx %>/meeting?action=reply&id=<%= vId %>" class="filters">
    <div class="field grow">
      <label>请假理由（请假必填）</label>
      <input type="text" name="reason" maxlength="200">
    </div>
    <button class="btn btn-primary" type="submit" name="decision" value="accept">参加</button>
    <button class="btn btn-danger" type="submit" name="decision" value="decline">请假</button>
  </form>
</div>
<% } else if ("ACCEPTED".equals(myReply)) { %>
<div class="alert alert-ok">你已回执：参加</div>
<% } else if ("DECLINED".equals(myReply)) { %>
<div class="alert alert-info">你已回执：请假（<%= h(myReplyReason) %>）</div>
<% } %>

<% if (canEdit) { %>
<div class="card">
  <h3>取消会议</h3>
  <form method="post" action="<%= ctx %>/meeting?action=cancel&id=<%= vId %>"
        class="filters" onsubmit="return confirm('取消后不可恢复，确定？')">
    <div class="field grow">
      <label>取消理由 *</label>
      <input type="text" name="reason" required maxlength="200">
    </div>
    <button class="btn btn-danger" type="submit">取消会议</button>
  </form>
</div>
<% } %>