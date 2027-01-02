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
    long[] cnt = new long[3];
    for (Map<String, String> r : rows) {
        String lv = r.get("risk_level");
        if ("HIGH".equals(lv)) cnt[0]++;
        else if ("MID".equals(lv)) cnt[1]++;
        else cnt[2]++;
    }
%>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <meta charset="UTF-8">
    <title>项目风险周报</title>
    <style>
        body { font-family: "Microsoft YaHei", "PingFang SC", sans-serif; color: #111827; margin: 30px; }
        h1 { text-align: center; font-size: 22px; letter-spacing: 2px; }
        .meta { text-align: center; color: #374151; margin-bottom: 14px; font-size: 13px; }
        .sum { margin: 12px 0; font-size: 14px; }
        table { width: 100%; border-collapse: collapse; font-size: 13px; }
        th, td { border: 1px solid #111827; padding: 6px 8px; text-align: left; }
        th { background: #f3f4f6; }
        .sign { display: flex; justify-content: space-between; margin-top: 36px; font-size: 14px; }
        .btn { margin-bottom: 16px; padding: 8px 16px; cursor: pointer; }
        @media print { .btn { display: none; } body { margin: 12mm; } }
    </style>
</head>
<body>
<button class="btn" onclick="window.print()">打印</button>
<h1>项目风险周报</h1>
<div class="meta">生成时间：<%= h(new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm").format(new java.util.Date())) %></div>
<div class="sum">风险总数：<b><%= rows.size() %></b> 条 ｜ 高：<b><%= cnt[0] %></b> ｜ 中：<b><%= cnt[1] %></b> ｜ 低：<b><%= cnt[2] %></b></div>
<table>
    <tr>
        <th>序号</th><th>编号</th><th>项目</th><th>风险标题</th><th>概率</th><th>影响</th>
        <th>等级</th><th>责任人</th><th>状态</th><th>应对措施</th>
    </tr>
    <%
        int i = 0;
        for (Map<String, String> r : rows) {
            i++;
    %>
    <tr>
        <td><%= i %></td>
        <td><%= h(r.get("risk_no")) %></td>
        <td><%= h(r.get("project_no")) %></td>
        <td><%= h(r.get("title")) %></td>
        <td><%= h(r.get("probability")) %></td>
        <td><%= h(r.get("impact")) %></td>
        <td><%= h(pm.dao.RiskDao.levelText(r.get("risk_level"))) %></td>
        <td><%= h(r.get("owner")) %></td>
        <td><%= h(pm.dao.RiskDao.statusText(r.get("status"))) %></td>
        <td><%= h(r.get("measure")) %></td>
    </tr>
    <%
        }
    %>
</table>
<div class="sign">
    <div>编制人：____________________</div>
    <div>项目经理：____________________</div>
    <div>日期：____________________</div>
</div>
</body>
</html>
