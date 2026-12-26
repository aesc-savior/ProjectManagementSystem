<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,java.util.*" %>
<% String pageTitle = "缺陷详情"; String active = "defect"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%
  Map<String, String> row = (Map<String, String>) request.getAttribute("row");
  List<Map<String, String>> files =
          (List<Map<String, String>>) request.getAttribute("files");
  if (files == null) files = new ArrayList<Map<String, String>>();
  String vId = row.get("id");
  boolean canEdit = Boolean.TRUE.equals(request.getAttribute("canEdit"));
  boolean canDelete = Boolean.TRUE.equals(request.getAttribute("canDelete"));
%>
<div class="page-title">
  <div>
    <h2><%= h(row.get("title")) %></h2>
    <div class="sub">
      缺陷 #<%= vId %> ·
      <%= h(DefectDao.severityText(row.get("severity"))) %> ·
      <%= h(DefectDao.statusText(row.get("status"))) %>
    </div>
  </div>
  <div class="flex">
    <% if (canEdit) { %>
    <a class="btn" href="<%= ctx %>/defect?action=editForm&id=<%= vId %>">编辑</a>
    <% } %>
    <a class="btn" href="<%= ctx %>/defect?action=list">返回</a>
  </div>
</div>

<div class="card">
  <h3>基本信息</h3>
  <table class="grid">
    <tr><th style="width:120px">所属项目</th><td><%= h(row.get("project_name")) %></td></tr>
    <tr><th>严重程度</th><td><%= h(DefectDao.severityText(row.get("severity"))) %></td></tr>
    <tr><th>状态</th><td><%= h(DefectDao.statusText(row.get("status"))) %></td></tr>
    <tr><th>负责人</th><td><%= h(row.get("assignee")) %></td></tr>
    <tr><th>提交人</th><td><%= h(row.get("creator")) %></td></tr>
    <tr><th>提交时间</th><td><%= h(row.get("create_time")) %></td></tr>
    <tr><th>更新时间</th><td><%= h(row.get("update_time")) %></td></tr>
  </table>
</div>

<div class="card">
  <h3>问题描述</h3>
  <div style="white-space:pre-wrap"><%= h(row.get("description")) %></div>
</div>
<div class="card">
  <h3>复现步骤</h3>
  <div style="white-space:pre-wrap"><%= h(row.get("repro_steps")) %></div>
</div>
<div class="card">
  <h3>期望结果 / 实际结果</h3>
  <div style="white-space:pre-wrap">
    期望：<%= h(row.get("expected_result")) %>
    实际：<%= h(row.get("actual_result")) %>
  </div>
</div>
<div class="card">
  <h3>环境信息</h3>
  <div style="white-space:pre-wrap"><%= h(row.get("environment")) %></div>
</div>
<% if (row.get("fix_note") != null && !row.get("fix_note").isEmpty()) { %>
<div class="card">
  <h3>修复说明</h3>
  <div style="white-space:pre-wrap"><%= h(row.get("fix_note")) %></div>
</div>
<% } %>

<div class="card">
  <h3>复现步骤截图</h3>
  <% if (files.isEmpty()) { %>
  <div class="empty">暂无截图</div>
  <% } else { %>
  <div class="flex" style="flex-wrap:wrap;gap:12px">
    <% for (Map<String, String> f : files) { %>
    <a href="<%= ctx %>/defect?action=file&id=<%= f.get("id") %>" target="_blank">
      <img src="<%= ctx %>/defect?action=file&id=<%= f.get("id") %>"
           style="max-width:260px;max-height:200px;border:1px solid #ddd">
    </a>
    <% } %>
  </div>
  <% } %>
</div>

<% if (canDelete) { %>
<form method="post" action="<%= ctx %>/defect?action=delete"
      onsubmit="return confirm('确定删除这个缺陷单？')">
  <input type="hidden" name="id" value="<%= vId %>">
  <button class="btn btn-danger" type="submit">删除缺陷单</button>
</form>
<% } %>

<%@ include file="/WEB-INF/inc/foot.jspf" %>