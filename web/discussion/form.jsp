<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,java.util.*" %>
<%
  String pageTitle = "发起讨论";
  String active = "discussion";
  List<Map<String, String>> projects = (List<Map<String, String>>) request.getAttribute("projects");
  if (projects == null) projects = new ArrayList<Map<String, String>>();
  List<Map<String, String>> tasks = (List<Map<String, String>>) request.getAttribute("tasks");
  if (tasks == null) tasks = new ArrayList<Map<String, String>>();
  String fProjectId = (String) request.getAttribute("fProjectId");
  if (fProjectId == null) fProjectId = "";
  String fTaskId = (String) request.getAttribute("fTaskId");
  if (fTaskId == null) fTaskId = "";
%>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<div class="page-title">
  <div>
    <h2>发起讨论</h2>
    <div class="sub">可以只挂项目，也可以挂到具体任务</div>
  </div>
  <div><a class="btn" href="<%= ctx %>/discussion?action=list">返回列表</a></div>
</div>

<form method="post" action="<%= ctx %>/discussion?action=save" enctype="multipart/form-data">
  <div class="card">
    <div class="form-grid">
      <div class="field">
        <label>项目</label>
        <select name="projectId" required
                onchange="location.href='<%= ctx %>/discussion?action=addForm&projectId='+this.value">
          <% for (Map<String, String> p : projects) { %>
          <option value="<%= p.get("id") %>" <%= p.get("id").equals(fProjectId) ? "selected" : "" %>>
            <%= h(p.get("name")) %>
          </option>
          <% } %>
        </select>
      </div>
      <div class="field">
        <label>任务（可选）</label>
        <select name="taskId">
          <option value="0">项目板块（不挂任务）</option>
          <% for (Map<String, String> t : tasks) { %>
          <option value="<%= t.get("id") %>" <%= t.get("id").equals(fTaskId) ? "selected" : "" %>>
            <%= h(t.get("title")) %>
          </option>
          <% } %>
        </select>
      </div>
      <div class="field full">
        <label>主题</label>
        <input type="text" name="title" maxlength="200" required placeholder="一句话说明讨论什么">
      </div>
      <div class="field full">
        <label>内容</label>
        <textarea name="content" rows="8" placeholder="背景、问题、需要谁参与……"></textarea>
      </div>
      <div class="field full">
        <label>附件（可选）</label>
        <input type="file" name="file">
        <div class="hint">支持图片、PDF、Office 文档、压缩包等</div>
      </div>
    </div>
    <div class="ops">
      <button class="btn btn-primary" type="submit">发布讨论</button>
      <a class="btn" href="<%= ctx %>/discussion?action=list">取消</a>
    </div>
  </div>
</form>
<%@ include file="/WEB-INF/inc/foot.jspf" %>