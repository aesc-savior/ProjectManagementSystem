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
    List<Map<String, String>> rows = (List<Map<String, String>>) request.getAttribute("rows");
    if (rows == null) rows = new ArrayList<Map<String, String>>();
%>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <meta charset="UTF-8">
    <title>项目成员分工表</title>
    <style>
        body { font-family: "Microsoft YaHei", "PingFang SC", sans-serif; color: #111827; margin: 30px; }
        h1 { text-align: center; font-size: 22px; letter-spacing: 2px; }
        .meta { text-align: center; color: #374151; margin-bottom: 16px; font-size: 13px; }
        table { width: 100%; border-collapse: collapse; font-size: 14px; }
        th, td { border: 1px solid #111827; padding: 8px 10px; text-align: left; }
        th { background: #f3f4f6; }
        .sign { display: flex; justify-content: space-between; margin-top: 40px; font-size: 14px; }
        .btn { margin-bottom: 16px; padding: 8px 16px; cursor: pointer; }
        @media print { .btn { display: none; } body { margin: 12mm; } }
    </style>
</head>
<body>
<button class="btn" onclick="window.print()">打印</button>
<h1>项目成员分工表</h1>
<div class="meta">打印人：<%= h(String.valueOf(request.getAttribute("printer"))) %>
    ｜ 打印时间：<%= h(String.valueOf(request.getAttribute("printTime"))) %>
    ｜ 共 <%= rows.size() %> 人</div>
<table>
    <tr>
        <th>序号</th><th>项目</th><th>姓名</th><th>账号</th><th>部门</th>
        <th>项目角色</th><th>投入比例</th><th>加入日期</th>
    </tr>
    <%
        int i = 0;
        for (Map<String, String> r : rows) {
            i++;
    %>
    <tr>
        <td><%= i %></td>
        <td><%= h(r.get("project_no")) %> <%= h(r.get("project_name")) %></td>
        <td><%= h(r.get("user_name")) %></td>
        <td><%= h(r.get("login_id")) %></td>
        <td><%= h(r.get("dept_name")) %></td>
        <td><%= h(pm.dao.MemberDao.roleText(r.get("role_code"))) %></td>
        <td><%= h(r.get("allocation")) %>%</td>
        <td><%= h(r.get("join_date")) %></td>
    </tr>
    <%
        }
    %>
</table>
<div class="sign">
    <div>制表人签字：____________________</div>
    <div>项目经理签字：____________________</div>
    <div>日期：____________________</div>
</div>
</body>
</html>
