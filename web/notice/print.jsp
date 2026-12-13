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
    Map<String, String> row = (Map<String, String>) request.getAttribute("row");
    if (row == null) {
        response.sendRedirect(request.getContextPath() + "/notice?action=list");
        return;
    }
    String scopeText = NoticeDao.scopeText(row.get("scope"), row.get("project_name"));
    String typeText = NoticeDao.typeText(row.get("notice_type"));
    String stateText = NoticeDao.stateText(row.get("state"));
    String expire = row.get("expire_time");
    if (expire == null || expire.isEmpty()) expire = "长期有效";
%>
<!DOCTYPE html>
<html>
<head>
    <meta charset="UTF-8">
    <title>公告 - <%= e(row.get("title")) %></title>
    <style>
        * { box-sizing: border-box; }
        body { margin: 0; background: #f2f4f7; font-family: "Microsoft YaHei", Arial, sans-serif; color: #222; }
        .toolbar { padding: 10px 16px; background: #fff; border-bottom: 1px solid #ddd; }
        .toolbar button, .toolbar a {
            display: inline-block; margin-right: 8px; padding: 6px 14px; border: 1px solid #ccc;
            border-radius: 4px; background: #fff; color: #333; text-decoration: none; cursor: pointer;
        }
        .toolbar button:hover, .toolbar a:hover { background: #f5f5f5; }
        .sheet { width: 794px; min-height: 1000px; margin: 16px auto; padding: 40px 46px;
            background: #fff; box-shadow: 0 0 8px rgba(0,0,0,.08); }
        h1 { text-align: center; font-size: 22px; margin: 0 0 8px; }
        .sub { text-align: center; color: #666; font-size: 12px; margin-bottom: 22px; }
        table { width: 100%; border-collapse: collapse; font-size: 13px; }
        th, td { border: 1px solid #bbb; padding: 7px 8px; text-align: left; vertical-align: top; }
        th { background: #f5f5f5; width: 100px; font-weight: normal; }
        .section-title { margin: 20px 0 8px; font-size: 15px; font-weight: bold; }
        .body-text { border: 1px solid #bbb; padding: 12px; min-height: 220px;
            white-space: pre-wrap; font-size: 13px; line-height: 1.8; }
        .sign { margin-top: 34px; display: flex; justify-content: space-between; font-size: 13px; }
        @media print {
            body { background: #fff; }
            .toolbar { display: none; }
            .sheet { width: auto; min-height: auto; margin: 0; padding: 0; box-shadow: none; }
            @page { size: A4 portrait; margin: 14mm; }
        }
    </style>
</head>
<body>
<div class="toolbar">
    <button onclick="window.print()">打印</button>
    <a href="<%= request.getContextPath() %>/notice?action=view&id=<%= row.get("id") %>">返回详情</a>
</div>
<div class="sheet">
    <h1>通知公告</h1>
    <div class="sub">打印人：<%= e(request.getAttribute("printer")) %>　|　打印时间：<%= e(request.getAttribute("printTime")) %></div>

    <table>
        <tr><th>标题</th><td colspan="3"><%= e(row.get("title")) %></td></tr>
        <tr>
            <th>发布人</th><td><%= e(row.get("publisher")) %></td>
            <th>发布时间</th><td><%= e(row.get("create_time")) %></td>
        </tr>
        <tr>
            <th>公告类型</th><td><%= e(typeText) %></td>
            <th>可见范围</th><td><%= e(scopeText) %></td>
        </tr>
        <tr>
            <th>有效期至</th><td><%= e(expire) %></td>
            <th>状态</th><td><%= e(stateText) %></td>
        </tr>
        <tr>
            <th>关联项目</th><td><%= e(row.get("project_name")) %></td>
            <th>已签收</th><td><%= e(row.get("read_count")) %> 人</td>
        </tr>
        <% if (row.get("meeting_id") != null && !"0".equals(row.get("meeting_id"))
                && !row.get("meeting_id").isEmpty()) { %>
        <tr><th>关联会议</th><td colspan="3"><%= e(row.get("meeting_topic")) %></td></tr>
        <% } %>
    </table>

    <div class="section-title">正文</div>
    <div class="body-text"><%= e(row.get("content")) %></div>

    <div class="sign">
        <span>发布部门（盖章）：________________</span>
        <span>日期：________________</span>
    </div>
</div>
</body>
</html>
