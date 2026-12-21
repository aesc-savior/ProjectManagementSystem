<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,java.util.*" %>
<%!
    private String e(Object o) {
        if (o == null) return "";
        return String.valueOf(o).replace("&", "&amp;").replace("<", "&lt;")
                .replace(">", "&gt;").replace("\"", "&quot;");
    }
%>
<%
    List<Map<String, String>> rows = (List<Map<String, String>>) request.getAttribute("rows");
    if (rows == null) rows = new ArrayList<Map<String, String>>();
    String fAction = (String) request.getAttribute("fAction");
    String fResult = (String) request.getAttribute("fResult");
    String fUser = (String) request.getAttribute("fUser");
    String fKeyword = (String) request.getAttribute("fKeyword");
    String fFrom = (String) request.getAttribute("fFrom");
    String fTo = (String) request.getAttribute("fTo");
    if (fAction == null) fAction = "";
    if (fResult == null) fResult = "";
    if (fUser == null) fUser = "";
    if (fKeyword == null) fKeyword = "";
    if (fFrom == null) fFrom = "";
    if (fTo == null) fTo = "";
    String printer = (String) request.getAttribute("printer");
    String printTime = (String) request.getAttribute("printTime");
    if (printer == null) printer = "";
    if (printTime == null) printTime = "";
    Object totalAttr = request.getAttribute("total");
    long total = totalAttr == null ? rows.size() : ((Number) totalAttr).longValue();
    int failed = 0;
    for (Map<String, String> r : rows) {
        if ("FAILED".equals(r.get("result"))) failed++;
    }
%>
<!DOCTYPE html>
<html>
<head>
    <meta charset="UTF-8">
    <title>操作日志</title>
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
        .meta { color: #555; font-size: 12px; margin-bottom: 12px; line-height: 1.8; }
        table { width: 100%; border-collapse: collapse; font-size: 11px; }
        th, td { border: 1px solid #999; padding: 5px 6px; text-align: left; vertical-align: top; }
        th { background: #f0f0f0; white-space: nowrap; }
        td.t { white-space: nowrap; }
        .failed { color: #b91c1c; }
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
    <a href="<%= request.getContextPath() %>/log?action=list">返回列表</a>
</div>
<div class="sheet">
    <h1>操作日志</h1>
    <div class="meta">
        共 <%= total %> 条（成功 <%= total - failed %>，失败 <%= failed %>）　
        动作：<%= e(fAction.isEmpty() ? "全部" : LogDao.actionText(fAction)) %>　
        结果：<%= e(fResult.isEmpty() ? "全部" : ("FAILED".equals(fResult) ? "失败" : "成功")) %>　
        操作人：<%= e(fUser.isEmpty() ? "全部" : fUser) %>　
        关键词：<%= e(fKeyword.isEmpty() ? "无" : fKeyword) %>　
        时间：<%= e(fFrom.isEmpty() ? "不限" : fFrom) %> ~ <%= e(fTo.isEmpty() ? "不限" : fTo) %><br>
        打印人：<%= e(printer) %>　|　打印时间：<%= e(printTime) %>
    </div>
    <table>
        <thead>
        <tr>
            <th style="width:130px">时间</th>
            <th style="width:90px">操作人</th>
            <th style="width:70px">动作</th>
            <th style="width:50px">结果</th>
            <th style="width:130px">对象</th>
            <th>说明</th>
            <th style="width:100px">IP</th>
        </tr>
        </thead>
        <tbody>
        <% for (Map<String, String> r : rows) {
            boolean bad = "FAILED".equals(r.get("result"));
        %>
        <tr>
            <td class="t"><%= e(r.get("create_time")) %></td>
            <td><%= e(r.get("user_name")) %></td>
            <td><%= e(LogDao.actionText(r.get("action"))) %></td>
            <td class="<%= bad ? "failed" : "" %>"><%= bad ? "失败" : "成功" %></td>
            <td><%= e(r.get("target")) %></td>
            <td><%= e(r.get("detail")) %></td>
            <td><%= e(r.get("ip")) %></td>
        </tr>
        <% } %>
        </tbody>
    </table>
</div>
</body>
</html>
