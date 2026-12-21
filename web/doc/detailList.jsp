<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,java.util.*" %>
<% String pageTitle = "文档详情"; String active = "doc"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%
  List<Map<String, String>> rows = (List<Map<String, String>>) request.getAttribute("rows");
  if (rows == null) rows = new ArrayList<Map<String, String>>();
  boolean hasAttachment = false;
  for (int i = 0; i < rows.size(); i++) {
    String cat = rows.get(i).get("category");
    if ("meetingattachment".equals(cat) || "weeklyattachment".equals(cat)) {
      hasAttachment = true;
      break;
    }
  }
%>
<div class="page-title" style="display:flex; justify-content:space-between; align-items:center;">
  <div>
    <h2>文档详情</h2>
    <div class="sub">共 <b><%= rows.size() %></b> 条</div>
  </div>
  <div>
    <a class="btn btn-primary" href="<%= ctx %>/doc?action=list">返回文档管理</a>
  </div>
</div>

<div class="card">
  <table class="grid">
    <thead>
    <tr>
      <th>文件名</th>
      <th>说明</th>
      <th>标签</th>
      <th>大小</th>
      <th>所属项目</th>
      <th>上传者</th>
      <th>上传时间</th>
      <th>哈希</th>
      <% if (hasAttachment) { %>
      <th>引用位置</th>
      <% } %>
      <th>操作</th>
    </tr>
    </thead>
    <tbody>
    <% for (int i = 0; i < rows.size(); i++) {
      Map<String, String> r = rows.get(i);
      long size = 0;
      try { size = Long.parseLong(r.get("size")); } catch (Exception e) { }
      String sizeStr = "";
      if (size > 1024 * 1024) {
        sizeStr = String.format("%.1f MB", size / (1024.0 * 1024.0));
      } else {
        sizeStr = String.format("%.1f KB", size / 1024.0);
      }
      String cat = r.get("category");
      boolean isAttach = false;
      if ("meetingattachment".equals(cat) || "weeklyattachment".equals(cat)) {
        isAttach = true;
      }
    %>
    <tr>
      <td><%= h(r.get("name")) %></td>
      <td><%= h(r.get("description")) %></td>
      <td><%= h(r.get("tags")) %></td>
      <td><%= sizeStr %></td>
      <td><%= h(r.get("project_name")) %></td>
      <td><%= h(r.get("uploader")) %></td>
      <td><%= h(r.get("create_time")) %></td>
      <td style="word-break:break-all;"><%= h(r.get("file_hash")) %></td>
      <% if (hasAttachment) { %>
      <td>
        <% if (isAttach) { %>
        <%= h(r.get("name")) %>
        <% } else { %>
        -
        <% } %>
      </td>
      <% } %>
      <td>
        <a class="btn btn-sm" href="<%= ctx %>/doc?action=preview&id=<%= r.get("id") %>" target="_blank">预览</a>
      </td>
    </tr>
    <% } %>
    </tbody>
  </table>
</div>
<%@ include file="/WEB-INF/inc/foot.jspf" %>
