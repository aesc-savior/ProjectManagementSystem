<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,java.util.*" %>
<%!
    private String e(Object o) {
        if (o == null) return "";
        return String.valueOf(o).replace("&", "&amp;").replace("<", "&lt;")
                .replace(">", "&gt;").replace("\"", "&quot;");
    }

    private String roleText(String v) {
        if ("ADMIN".equals(v)) return "系统管理员";
        if ("PM".equals(v)) return "项目经理";
        if ("VIEWER".equals(v)) return "查看者";
        return "项目成员";
    }
%>
<%
    List<Map<String, String>> rows = (List<Map<String, String>>) request.getAttribute("rows");
    if (rows == null) rows = new ArrayList<Map<String, String>>();
    String fKeyword = (String) request.getAttribute("fKeyword");
    if (fKeyword == null) fKeyword = "";
    String printer = (String) request.getAttribute("printer");
    if (printer == null) printer = "";
    String printTime = (String) request.getAttribute("printTime");
    if (printTime == null) printTime = "";
    int normal = 0;
    for (Map<String, String> r : rows) {
        if ("NORMAL".equals(r.get("status"))) normal++;
    }
%>
<!DOCTYPE html>
<html>
<head>
    <meta charset="UTF-8">
    <title>用户清单</title>
    <style>
        * { box-sizing: border-box; }
        body { margin: 0; background: #f2f4f7; font-family: "Microsoft YaHei", Arial, sans-serif; color: #222; }
        .toolbar { padding: 10px 16px; background: #fff; border-bottom: 1px solid #ddd; }
        .toolbar button, .toolbar a {
            display: inline-block; margin-right: 8px; padding: 6px 14px; border: 1px solid #ccc;
            border-radius: 4px; background: #fff; color: #333; text-decoration: none; cursor: pointer;
        }
        .toolbar button:hover, .toolbar a:hover { background: #f5f5f5; }
        .sheet { margin: 16px; padding: 20px; background: #fff; box-shadow: 0 0 8px rgba(0,0,0,.08); }
        h1 { font-size: 20px; margin: 0 0 6px; }
        .meta { color: #555; font-size: 12px; margin-bottom: 12px; }
        table { width: 100%; border-collapse: collapse; font-size: 12px; }
        th, td { border: 1px solid #999; padding: 6px 7px; text-align: left; vertical-align: top; }
        th { background: #f0f0f0; }
        @media print {
            body { background: #fff; }
            .toolbar { display: none; }
            .sheet { margin: 0; padding: 0; box-shadow: none; }
            @page { size: A4 landscape; margin: 10mm; }
            thead { display: table-header-group; }
        }
    </style>
</head>
<body>
<div class="toolbar">
    <button onclick="window.print()">打印</button>
    <a href="<%= request.getContextPath() %>/user?action=list">返回列表</a>
</div>
<div class="sheet">
    <h1>用户清单</h1>
    <div class="meta">
        共 <%= rows.size() %> 个账号（正常 <%= normal %>，停用 <%= rows.size() - normal %>）　
        关键词：<%= e(fKeyword.isEmpty() ? "无" : fKeyword) %>　
        打印人：<%= e(printer) %>　
        打印时间：<%= e(printTime) %>
    </div>
    <table>
        <thead>
        <tr>
            <th style="width:50px">序号</th>
            <th>姓名</th>
            <th>账号</th>
            <th>角色</th>
            <th>部门</th>
            <th>状态</th>
            <th>创建时间</th>
        </tr>
        </thead>
        <tbody>
        <% int i = 1;
           for (Map<String, String> r : rows) { %>
        <tr>
            <td><%= i++ %></td>
            <td><%= e(r.get("user_name")) %></td>
            <td><%= e(r.get("login_id")) %></td>
            <td><%= e(roleText(r.get("role_code"))) %></td>
            <td><%= e(r.get("dept_name")) %></td>
            <td><%= "NORMAL".equals(r.get("status")) ? "正常" : "停用" %></td>
            <td><%= e(r.get("create_time")) %></td>
        </tr>
        <% } %>
        </tbody>
    </table>
</div>
</body>
</html>
