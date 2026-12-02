<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.ContractDao,java.util.*" %>
<%!
    private String pe(Object v) {
        if (v == null) return "";
        String s = v.toString();
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }
    private String ct(Object v) {
        String s = v == null ? "" : v.toString();
        if ("SERVICE".equals(s)) return "服务";
        if ("OUTSOURCE".equals(s)) return "外包";
        if ("OTHER".equals(s)) return "其他";
        return "采购";
    }
    private String cs(Object v) {
        String s = v == null ? "" : v.toString();
        if ("ACTIVE".equals(s)) return "履行中";
        if ("CHANGED".equals(s)) return "已变更";
        if ("ARCHIVED".equals(s)) return "已归档";
        if ("VOID".equals(s)) return "已作废";
        return "草稿";
    }
    private String money2(Object v) {
        try {
            return String.format("%,.2f", Double.parseDouble(v == null ? "" : v.toString()));
        } catch (Exception e) {
            return "0.00";
        }
    }
%>
<%
    List<Map<String, String>> rows = (List<Map<String, String>>) request.getAttribute("rows");
    if (rows == null) rows = new ArrayList<Map<String, String>>();
    String printTime = (String) request.getAttribute("printTime");
    if (printTime == null) printTime = "";
    String ctx = request.getContextPath();
    double amountSum = 0, paidSum = 0;
    for (Map<String, String> r : rows) {
        amountSum += ContractDao.parse(r.get("amount"));
        paidSum += ContractDao.parse(r.get("paid_total"));
    }
%>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <meta charset="UTF-8">
    <title>合同台账打印</title>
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
    <a href="<%= ctx %>/contract?action=list">返回台账</a>
    <a href="<%= ctx %>/contract?action=export">导出 CSV</a>
    <button onclick="window.print()">打印</button>
</div>
<div class="sheet">
    <h1>合同台账</h1>
    <div class="meta">打印时间：<%= pe(printTime) %>　|　共 <%= rows.size() %> 份，合同总额 ¥<%= String.format("%,.2f", amountSum) %>，已付 ¥<%= String.format("%,.2f", paidSum) %></div>
    <table>
        <thead>
        <tr>
            <th>序号</th><th>合同编号</th><th>名称</th><th>类型</th><th>对方单位</th>
            <th>合同金额</th><th>已付</th><th>签订日期</th><th>到期日期</th><th>归属项目</th><th>负责人</th><th>状态</th>
        </tr>
        </thead>
        <tbody>
        <% int i = 1;
           for (Map<String, String> r : rows) { %>
        <tr>
            <td><%= i++ %></td>
            <td><%= pe(r.get("contract_no")) %></td>
            <td><%= pe(r.get("name")) %></td>
            <td><%= ct(r.get("contract_type")) %></td>
            <td><%= pe(r.get("party_b")) %></td>
            <td><%= money2(r.get("amount")) %></td>
            <td><%= money2(r.get("paid_total")) %></td>
            <td><%= pe(r.get("sign_date")) %></td>
            <td><%= pe(r.get("end_date")) %></td>
            <td><%= pe(r.get("project_name")) %></td>
            <td><%= pe(r.get("owner_name")) %></td>
            <td><%= cs(r.get("status")) %></td>
        </tr>
        <% } %>
        </tbody>
        <tfoot>
        <tr><td colspan="5">合计</td><td><%= String.format("%,.2f", amountSum) %></td><td><%= String.format("%,.2f", paidSum) %></td><td colspan="5"></td></tr>
        </tfoot>
    </table>
</div>
</body>
</html>
