<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="java.util.*" %>
<%!
    private String h(Object v) {
        if (v == null) return "";
        String s = v.toString();
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }
%>
<%
    Map<String, String> row = (Map<String, String>) request.getAttribute("row");
    List<Map<String, String>> approvals = (List<Map<String, String>>) request.getAttribute("approvals");
    if (approvals == null) approvals = new ArrayList<Map<String, String>>();
%>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <meta charset="UTF-8">
    <title>立项申请审批单 - <%= row.get("init_no") %></title>
    <style>
        body { font-family: "Microsoft YaHei", "PingFang SC", sans-serif; color: #111827; margin: 30px; }
        h1 { text-align: center; font-size: 22px; letter-spacing: 2px; }
        .no { text-align: center; color: #374151; margin-bottom: 18px; }
        table { width: 100%; border-collapse: collapse; font-size: 14px; }
        th, td { border: 1px solid #111827; padding: 8px 10px; text-align: left; }
        th { background: #f3f4f6; width: 130px; }
        .big { height: 90px; vertical-align: top; }
        .sign { display: flex; justify-content: space-between; margin-top: 40px; font-size: 14px; }
        .btn { margin-bottom: 18px; padding: 8px 16px; cursor: pointer; }
        @media print { .btn { display: none; } body { margin: 12mm; } }
    </style>
</head>
<body>
<button class="btn" onclick="window.print()">打印</button>
<h1>立项申请审批单</h1>
<div class="no"><%= row.get("init_no") %> ｜ 打印人：<%= h(String.valueOf(request.getAttribute("printer"))) %>
    ｜ 打印时间：<%= h(String.valueOf(request.getAttribute("printTime"))) %></div>
<table>
    <tr><th>申请标题</th><td colspan="3"><%= h(row.get("title")) %></td></tr>
    <tr><th>项目类型</th><td><%= h(pm.dao.InitiationDao.typeText(row.get("project_type"))) %></td>
        <th>申请部门</th><td><%= h(row.get("dept")) %></td></tr>
    <tr><th>预算（元）</th><td><%= h(row.get("budget")) %></td>
        <th>申请人</th><td><%= h(row.get("applicant")) %></td></tr>
    <tr><th>申请时间</th><td><%= h(row.get("create_time")) %></td>
        <th>审批状态</th><td><%= h(pm.dao.InitiationDao.statusText(row.get("status"))) %></td></tr>
    <tr><th>立项理由</th><td colspan="3" class="big"><%= h(row.get("reason")) %></td></tr>
    <tr><th>附件</th><td colspan="3"><%= h(row.get("attach_name")) %></td></tr>
</table>

<table style="margin-top:14px">
    <tr><th>审批人</th><td><%= h(row.get("approver")) %></td>
        <th>审批时间</th><td><%= h(row.get("approve_time")) %></td></tr>
    <tr><th>审批意见</th><td colspan="3" class="big"><%= h(row.get("opinion")) %></td></tr>
</table>

<%
    if (!approvals.isEmpty()) {
%>
<table style="margin-top:14px">
    <tr><th colspan="4">审批记录</th></tr>
    <tr><th>时间</th><th>动作</th><th colspan="2">意见</th></tr>
    <%
        for (Map<String, String> a : approvals) {
            String act = a.get("action");
            String actText = "SUBMIT".equals(act) ? "提交"
                    : ("APPROVED".equals(act) ? "通过" : ("REJECTED".equals(act) ? "驳回" : act));
    %>
    <tr><td><%= h(a.get("create_time")) %></td><td><%= h(actText) %></td>
        <td colspan="2"><%= h(a.get("opinion")) %></td></tr>
    <%
        }
    %>
</table>
<%
    }
%>

<div class="sign">
    <div>申请人签字：____________________</div>
    <div>审批人签字：____________________</div>
    <div>日期：____________________</div>
</div>
</body>
</html>
