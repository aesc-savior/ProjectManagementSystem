<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,java.util.*" %>
<%!
    private String pe(Object v) {
        if (v == null) return "";
        String s = v.toString();
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }
    private String st(Object v) {
        String s = v == null ? "" : v.toString();
        if ("IN_USE".equals(s)) return "在用";
        if ("REPAIR".equals(s)) return "维修";
        if ("SCRAP".equals(s)) return "报废";
        return "闲置";
    }
    private String ct(Object v) {
        String s = v == null ? "" : v.toString();
        if ("MATERIAL".equals(s)) return "材料";
        if ("TOOL".equals(s)) return "工具";
        return "设备";
    }
%>
<%
    List<Map<String, String>> rows = (List<Map<String, String>>) request.getAttribute("rows");
    if (rows == null) rows = new ArrayList<Map<String, String>>();
    String printTime = (String) request.getAttribute("printTime");
    if (printTime == null) printTime = "";
    String ctx = request.getContextPath();
    long totalQty = 0;
    for (Map<String, String> r : rows) totalQty += AssetDao.intOf(r.get("quantity"));
%>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <meta charset="UTF-8">
    <title>资产台账打印</title>
    <style>
        body { margin: 0; padding: 24px; background: #eef2f7; font-family: "Microsoft YaHei", SimSun, sans-serif; font-size: 12px; color: #0f172a; }
        .sheet { background: #fff; padding: 28px 32px; box-shadow: 0 6px 24px rgba(15,23,42,.12); width: 1080px; margin: 0 auto; }
        h1 { text-align: center; font-size: 19px; margin: 0 0 6px; letter-spacing: 3px; }
        .meta { text-align: center; color: #64748b; font-size: 11px; margin-bottom: 14px; }
        table { width: 100%; border-collapse: collapse; }
        th, td { border: 1px solid #94a3b8; padding: 5px 6px; text-align: left; }
        th { background: #f1f5f9; font-weight: 600; }
        tfoot td { background: #f8fafc; font-weight: 600; }
        .toolbar { width: 1080px; margin: 0 auto 10px; text-align: right; }
        .toolbar a, .toolbar button { padding: 6px 14px; border: 1px solid #cbd5e1; border-radius: 6px; background: #fff; font-size: 12px; cursor: pointer; text-decoration: none; color: #0f172a; }
        .toolbar button { background: #2563eb; border-color: #2563eb; color: #fff; }
        @media print {
            body { background: #fff; padding: 0; }
            .sheet { width: auto; box-shadow: none; padding: 0; }
            .toolbar { display: none; }
            th { -webkit-print-color-adjust: exact; print-color-adjust: exact; }
        }
    </style>
</head>
<body>
<div class="toolbar">
    <a href="<%= ctx %>/asset?action=list">返回台账</a>
    <a href="<%= ctx %>/asset?action=export">导出 CSV</a>
    <button onclick="window.print()">打印</button>
</div>
<div class="sheet">
    <h1>资产台账</h1>
    <div class="meta">打印时间：<%= pe(printTime) %>　|　共 <%= rows.size() %> 项，入库总量 <%= totalQty %></div>
    <table>
        <thead>
        <tr>
            <th>序号</th><th>资产编号</th><th>名称</th><th>类型</th><th>规格</th>
            <th>在库</th><th>总量</th><th>单位</th><th>状态</th><th>存放位置</th><th>负责人</th><th>归属项目</th>
        </tr>
        </thead>
        <tbody>
        <% int i = 1;
           for (Map<String, String> r : rows) { %>
        <tr>
            <td><%= i++ %></td>
            <td><%= pe(r.get("asset_no")) %></td>
            <td><%= pe(r.get("name")) %></td>
            <td><%= ct(r.get("category")) %></td>
            <td><%= pe(r.get("spec")) %></td>
            <td><%= pe(r.get("available_qty")) %></td>
            <td><%= pe(r.get("quantity")) %></td>
            <td><%= pe(r.get("unit")) %></td>
            <td><%= st(r.get("status")) %></td>
            <td><%= pe(r.get("location")) %></td>
            <td><%= pe(r.get("keeper")) %></td>
            <td><%= pe(r.get("project_name")) %></td>
        </tr>
        <% } %>
        </tbody>
        <tfoot>
        <tr><td colspan="6">合计</td><td><%= totalQty %></td><td colspan="5"></td></tr>
        </tfoot>
    </table>
</div>
</body>
</html>
