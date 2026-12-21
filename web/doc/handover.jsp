<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,java.util.*,pm.web.Web" %>
<% String pageTitle = "文档移交清单"; String active = "doc"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%
  List<Map<String, String>> rows = (List<Map<String, String>>) request.getAttribute("rows");
  if (rows == null) rows = new ArrayList<Map<String, String>>();
  String projectName = (String) request.getAttribute("projectName");
  if (projectName == null) projectName = "";
  String taskTitle = (String) request.getAttribute("taskTitle");
  if (taskTitle == null) taskTitle = "";
  String uname = Web.uname(request);
  String today = new java.text.SimpleDateFormat("yyyy-MM-dd").format(new java.util.Date());

  String projLabel = "";
  if (projectName.isEmpty()) {
    projLabel = "全部项目";
  } else {
    projLabel = projectName;
  }
  String taskPart = "";
  if (!taskTitle.isEmpty()) {
    taskPart = " - " + taskTitle;
  }
  String title = projLabel + taskPart + " 文档移交清单";
%>
<div class="page-title" style="display:flex; justify-content:space-between; align-items:center;">
  <div><h2>文档移交清单</h2></div>
  <div class="print-hide">
    <button class="btn btn-primary" onclick="window.print()">打印</button>
    <a class="btn btn-primary" href="<%= ctx %>/doc?action=list">返回文档管理</a>
  </div>
</div>

<style>
  @media print {
    body * { visibility: hidden; }
    #printArea, #printArea * { visibility: visible; }
    #printArea { position: absolute; left: 0; top: 0; width: 100%; }
    .print-hide { display: none !important; }
    body { background: #fff !important; }
    .card { box-shadow: none !important; border: 1px solid #ddd !important; page-break-inside: avoid; }
  }
  .handover-head { margin-bottom: 15px; line-height: 2; }
  .handover-sign { margin-top: 30px; line-height: 2.2; }
  .handover-note { margin-top: 20px; border: 1px solid #ddd; min-height: 80px; padding: 8px; }
</style>

<div id="printArea">
  <div class="card">
    <h3 style="text-align:center;"><%= h(title) %></h3>
    <div class="handover-head">
      移交项目：<%= h(projLabel) %>
      <% if (!taskTitle.isEmpty()) { %>　任务：<%= h(taskTitle) %><% } %><br>
      移交人：<%= h(uname) %>　接收人：____________________　移交日期：<%= today %>
    </div>
    <table class="grid">
      <thead>
      <tr>
        <th style="width:50px;">序号</th>
        <th>文档名称</th>
        <th>版本</th>
        <th>所属项目</th>
        <th>大小</th>
        <th>上传时间</th>
        <th>说明</th>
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
      %>
      <tr>
        <td><%= i + 1 %></td>
        <td><%= h(r.get("name")) %></td>
        <td>v<%= h(r.get("version")) %></td>
        <td><%= h(r.get("project_name")) %></td>
        <td><%= sizeStr %></td>
        <td><%= h(r.get("create_time")) %></td>
        <td><%= h(r.get("description")) %></td>
      </tr>
      <% } %>
      </tbody>
    </table>
    <div class="handover-note">
      <div style="color:#888;">移交说明：</div>
    </div>
    <div class="handover-sign">
      移交人签字：____________________　　接收人签字：____________________<br>
      盖章处：____________________
    </div>
  </div>
</div>
<%@ include file="/WEB-INF/inc/foot.jspf" %>