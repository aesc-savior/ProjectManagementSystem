<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,java.util.*" %>
<% String pageTitle = "导入变更申请清单"; String active = "change"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%
    Object totalAttr = request.getAttribute("total");
    boolean result = totalAttr != null;
    int total = result ? ((Number) totalAttr).intValue() : 0;
    int success = request.getAttribute("success") == null ? 0 : ((Number) request.getAttribute("success")).intValue();
    int fail = request.getAttribute("fail") == null ? 0 : ((Number) request.getAttribute("fail")).intValue();
    String error = (String) request.getAttribute("error");
    if (error == null) error = "";
    String fileName = (String) request.getAttribute("fileName");
    if (fileName == null) fileName = "";
    List<Map<String, String>> receipts = (List<Map<String, String>>) request.getAttribute("receipts");
    if (receipts == null) receipts = new ArrayList<Map<String, String>>();
%>
<div class="page-title">
    <div>
        <h2><%= result ? "导入回执" : "导入变更申请清单" %></h2>
        <div class="sub">
            按模板填写后上传，单次最多 500 行；每行独立校验并给出回执，成功的行保存为草稿并生成 BG 编号，失败的行不影响其余行。
        </div>
    </div>
    <div class="flex">
        <a class="btn" href="<%= ctx %>/change?action=list">返回变更列表</a>
        <a class="btn" href="<%= ctx %>/change?action=stat">统计</a>
    </div>
</div>

<% if (result) { %>

<div class="card">
    <% if (!error.isEmpty()) { %>
    <div class="alert alert-error"><%= h(error) %></div>
    <% } else { %>
    <div class="alert alert-ok">
        文件 <b><%= h(fileName) %></b> 导入完成：共处理 <b><%= total %></b> 行，
        成功 <b><%= success %></b> 行，失败 <b><%= fail %></b> 行。
    </div>
    <% } %>
</div>

<% if (!receipts.isEmpty()) { %>
<div class="card">
    <h3 style="margin:0 0 10px;font-size:15px">逐行回执</h3>
    <table class="grid">
        <thead>
        <tr>
            <th style="width:90px">Excel 行号</th>
            <th style="width:160px">项目编号</th>
            <th style="width:100px">变更类型</th>
            <th>变更标题</th>
            <th style="width:80px">结果</th>
            <th style="width:130px">变更编号</th>
            <th>回执说明</th>
        </tr>
        </thead>
        <tbody>
        <% for (Map<String, String> r : receipts) {
            boolean ok = "SUCCESS".equals(r.get("result"));
        %>
        <tr>
            <td><%= h(r.get("row")) %></td>
            <td class="mono"><%= h(r.get("project")) %></td>
            <td><%= h(r.get("type")) %></td>
            <td><%= h(r.get("title")) %></td>
            <td><span class="<%= ok ? "badge badge-approved" : "badge badge-rejected" %>"><%= ok ? "成功" : "失败" %></span></td>
            <td class="mono"><%= h(r.get("changeNo")) %></td>
            <td><%= h(r.get("message")) %></td>
        </tr>
        <% } %>
        </tbody>
    </table>
</div>
<% } %>

<div class="card">
    <a class="btn btn-primary" href="<%= ctx %>/change?action=importForm">继续导入</a>
    <a class="btn" href="<%= ctx %>/change?action=list">查看变更列表</a>
</div>

<% } else { %>

<div class="card">
    <h3>操作步骤</h3>
    <ol class="hint" style="line-height:1.9;padding-left:20px">
        <li>下载导入模板（.xlsx），第 1 行表头固定为 6 列，不要改动列名或顺序。</li>
        <li>从第 2 行起每行填写一条变更申请：<b>项目编号</b>（可填项目编号或项目名称）、<b>变更类型</b>（范围变更/进度变更/需求变更/预算变更/其他，或 SCOPE/SCHEDULE/REQUIREMENT/COST/OTHER）、<b>变更标题</b>、<b>申请原因</b> 为必填。</li>
        <li><b>变更范围说明</b>、<b>影响评估</b> 可留空；标题不超过 200 字，申请原因不超过 500 字，范围说明与影响评估各不超过 1000 字。</li>
        <li>导入成功后每行保存为草稿并生成编号（BG-年份-四位流水），同时生成审批链节点；失败行给出 Excel 行号与原因，不影响其他行。</li>
    </ol>
    <div class="mt flex">
        <a class="btn" href="<%= ctx %>/change?action=template">下载导入模板</a>
        <a class="btn" href="<%= ctx %>/change?action=list">返回变更列表</a>
    </div>
</div>

<div class="card">
    <h3>示例（模板第 2 行的填法）</h3>
    <table class="grid">
        <thead>
        <tr><th>项目编号</th><th>变更类型</th><th>变更标题</th><th>申请原因</th><th>变更范围说明</th><th>影响评估</th></tr>
        </thead>
        <tbody>
        <tr>
            <td class="mono">PM-2026-0001</td>
            <td>范围变更</td>
            <td>首页增加客户案例展示区</td>
            <td>市场部提出官网改版需要补充案例</td>
            <td>新增案例列表与详情 2 个区块</td>
            <td>增加约 3 人日，不影响上线节点</td>
        </tr>
        </tbody>
    </table>
</div>

<div class="card">
    <form method="post" action="<%= ctx %>/change?action=import" enctype="multipart/form-data">
        <div class="field">
            <label>选择 Excel 文件（.xlsx，≤ 5MB，≤ 500 行）</label>
            <input type="file" name="file" accept=".xlsx" required>
        </div>
        <div class="mt flex">
            <button class="btn btn-primary" type="submit">开始导入</button>
            <a class="btn" href="<%= ctx %>/change?action=list">取消</a>
        </div>
    </form>
</div>

<% } %>
<%@ include file="/WEB-INF/inc/foot.jspf" %>
