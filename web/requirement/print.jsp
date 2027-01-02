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
%>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <meta charset="UTF-8">
    <title>需求规格确认单 - <%= row.get("req_no") %></title>
    <style>
        body { font-family: "Microsoft YaHei", "PingFang SC", sans-serif; color: #111827; margin: 30px; }
        h1 { text-align: center; font-size: 22px; letter-spacing: 2px; }
        .meta { text-align: center; color: #374151; margin-bottom: 16px; font-size: 13px; }
        table { width: 100%; border-collapse: collapse; font-size: 14px; }
        th, td { border: 1px solid #111827; padding: 8px 10px; text-align: left; }
        th { background: #f3f4f6; width: 130px; }
        .big { height: 80px; vertical-align: top; }
        .sign { display: flex; justify-content: space-between; margin-top: 40px; font-size: 14px; }
        .btn { margin-bottom: 16px; padding: 8px 16px; cursor: pointer; }
        @media print { .btn { display: none; } body { margin: 12mm; } }
    </style>
</head>
<body>
<button class="btn" onclick="window.print()">打印</button>
<h1>需求规格确认单</h1>
<div class="meta"><%= h(row.get("req_no")) %> ｜ 项目：<%= h(row.get("project_no")) %> <%= h(row.get("project_name")) %></div>
<table>
    <tr><th>需求标题</th><td><%= h(row.get("title")) %></td></tr>
    <tr><th>优先级</th><td><%= h(pm.dao.RequirementDao.priorityText(row.get("priority"))) %></td></tr>
    <tr><th>状态</th><td><%= h(pm.dao.RequirementDao.statusText(row.get("status"))) %></td></tr>
    <tr><th>提出人 / 日期</th><td><%= h(row.get("proposer")) %> ／ <%= h(row.get("propose_date")) %></td></tr>
    <tr><th>需求描述</th><td class="big"><%= h(row.get("description")) %></td></tr>
    <tr><th>验收标准</th><td class="big"><%= h(row.get("acceptance")) %></td></tr>
</table>
<div class="sign">
    <div>需求方签字：____________________</div>
    <div>项目方签字：____________________</div>
    <div>日期：____________________</div>
</div>
</body>
</html>
