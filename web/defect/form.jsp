<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,java.util.*" %>
<% String pageTitle = "缺陷表单"; String active = "defect"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%!
  private String nvl(String v) {
    return v == null ? "" : v;
  }
%>
<%
  Map<String, String> row = (Map<String, String>) request.getAttribute("row");
  boolean edit = row != null;
  String vId = edit ? nvl(row.get("id")) : "";
  String vTitle = edit ? nvl(row.get("title")) : "";
  String vProjectId = edit ? nvl(row.get("project_id")) : "";
  String vRepro = edit ? nvl(row.get("repro_steps")) : "";
  String vSeverity = edit ? nvl(row.get("severity")) : "MEDIUM";
  String vStatus = edit ? nvl(row.get("status")) : "OPEN";

  List<Map<String, String>> projects =
          (List<Map<String, String>>) request.getAttribute("projects");
  if (projects == null) projects = new ArrayList<Map<String, String>>();
  List<Map<String, String>> files =
          (List<Map<String, String>>) request.getAttribute("files");
  if (files == null) files = new ArrayList<Map<String, String>>();
%>
<div class="page-title">
  <div>
    <h2><%= edit ? "编辑缺陷单" : "新建缺陷单" %></h2>
    <div class="sub">填写复现步骤，可上传多张截图</div>
  </div>
  <div class="flex">
    <a class="btn" href="<%= ctx %>/defect?action=list">返回列表</a>
  </div>
</div>

<form method="post" action="<%= ctx %>/defect?action=save" enctype="multipart/form-data">
  <input type="hidden" name="id" value="<%= h(vId) %>">
  <div class="form-grid">
    <div class="field full">
      <label>缺陷标题 *</label>
      <input type="text" name="title" required maxlength="200" value="<%= h(vTitle) %>">
    </div>
    <div class="field">
      <label>所属项目 *</label>
      <select name="projectId" required>
        <option value="">请选择项目</option>
        <% for (Map<String, String> p : projects) { %>
        <option value="<%= p.get("id") %>" <%= p.get("id").equals(vProjectId) ? "selected" : "" %>>
          <%= h(p.get("name")) %>
        </option>
        <% } %>
      </select>
    </div>
    <div class="field">
      <label>严重程度</label>
      <select name="severity">
        <option value="LOW" <%= "LOW".equals(vSeverity) ? "selected" : "" %>>轻微</option>
        <option value="MEDIUM" <%= "MEDIUM".equals(vSeverity) ? "selected" : "" %>>一般</option>
        <option value="HIGH" <%= "HIGH".equals(vSeverity) ? "selected" : "" %>>严重</option>
        <option value="CRITICAL" <%= "CRITICAL".equals(vSeverity) ? "selected" : "" %>>致命</option>
      </select>
    </div>
    <div class="field">
      <label>状态</label>
      <select name="status">
        <option value="OPEN" <%= "OPEN".equals(vStatus) ? "selected" : "" %>>待处理</option>
        <option value="IN_PROGRESS" <%= "IN_PROGRESS".equals(vStatus) ? "selected" : "" %>>处理中</option>
        <option value="FIXED" <%= "FIXED".equals(vStatus) ? "selected" : "" %>>已修复</option>
        <option value="VERIFIED" <%= "VERIFIED".equals(vStatus) ? "selected" : "" %>>已验证</option>
        <option value="CLOSED" <%= "CLOSED".equals(vStatus) ? "selected" : "" %>>已关闭</option>
        <option value="REJECTED" <%= "REJECTED".equals(vStatus) ? "selected" : "" %>>已驳回</option>
      </select>
    </div>
    <div class="field full">
      <label>复现步骤 *</label>
      <textarea name="reproSteps" rows="6" required placeholder="1. 打开...&#10;2. 点击...&#10;3. 出现..."><%= h(vRepro) %></textarea>
    </div>
    <div class="field full">
      <label>复现步骤截图</label>
      <input type="file" name="screenshots" multiple accept=".png,.jpg,.jpeg,.gif,.webp"
             onchange="if(this.files.length>4){alert('一次最多选择 4 张截图');this.value='';}">
      <div class="hint">一次最多 4 张；单张不超过 20MB，仅支持图片。</div>
    </div>
  </div>
  <div class="flex" style="margin-top:16px">
    <button class="btn btn-primary" type="submit">保存</button>
    <a class="btn" href="<%= ctx %>/defect?action=list">取消</a>
  </div>
</form>

<% if (edit && !files.isEmpty()) { %>
<div class="card">
  <h3>已有截图</h3>
  <table class="grid">
    <% for (Map<String, String> f : files) { %>
    <tr>
      <td style="width:160px">
        <a href="<%= ctx %>/defect?action=file&id=<%= f.get("id") %>" target="_blank">
          <img src="<%= ctx %>/defect?action=file&id=<%= f.get("id") %>"
               style="max-width:140px;max-height:100px;border:1px solid #ddd">
        </a>
      </td>
      <td><%= h(f.get("file_name")) %></td>
      <td>
        <form method="post" action="<%= ctx %>/defect?action=deleteFile"
              onsubmit="return confirm('确定删除这张截图？')">
          <input type="hidden" name="defectId" value="<%= h(vId) %>">
          <input type="hidden" name="fileId" value="<%= f.get("id") %>">
          <button class="btn btn-sm btn-danger" type="submit">删除</button>
        </form>
      </td>
    </tr>
    <% } %>
  </table>
</div>
<% } %>

<%@ include file="/WEB-INF/inc/foot.jspf" %>