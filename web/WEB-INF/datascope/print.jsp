<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,pm.util.*,java.util.*" %>
<%!
    private String e(Object o) {
        if (o == null) return "";
        return String.valueOf(o).replace("&", "&amp;").replace("<", "&lt;")
                .replace(">", "&gt;").replace("\"", "&quot;");
    }
%>
<%
    Map<String, String> r = (Map<String, String>) request.getAttribute("rule");
    if (r == null) {
        response.sendRedirect(request.getContextPath() + "/datascope?action=list");
        return;
    }
    String noticeNo = (String) request.getAttribute("noticeNo");
    String printTime = (String) request.getAttribute("printTime");
    String printer = (String) request.getAttribute("printer");
    if (noticeNo == null) noticeNo = "";
    if (printTime == null) printTime = "";
    if (printer == null) printer = "";
    String start = r.get("effect_start");
    String end = r.get("effect_end");
    if (start == null) start = "";
    if (end == null) end = "";
    String visible = r.get("visible_field_text");
    String masked = r.get("masked_field_text");
%>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <meta charset="UTF-8">
    <title>数据权限授予通知书</title>
    <style>
        * { box-sizing: border-box; }
        body { margin: 0; background: #f2f4f7; font-family: "Microsoft YaHei", Arial, sans-serif; color: #111; }
        .toolbar { padding: 10px 16px; background: #fff; border-bottom: 1px solid #ddd; }
        .toolbar button, .toolbar a {
            display: inline-block; margin-right: 8px; padding: 6px 14px; border: 1px solid #ccc;
            border-radius: 4px; background: #fff; color: #333; text-decoration: none; cursor: pointer;
        }
        .toolbar button:hover, .toolbar a:hover { background: #f5f5f5; }
        .sheet { margin: 16px auto; padding: 26px 30px; background: #fff; box-shadow: 0 0 8px rgba(0,0,0,.08); width: 210mm; min-height: 290mm; }
        h1 { text-align: center; font-size: 22px; letter-spacing: 4px; margin: 0 0 6px; }
        .no { text-align: right; font-size: 12px; color: #555; margin-bottom: 12px; }
        .meta { font-size: 12px; color: #555; margin-bottom: 12px; line-height: 1.8; }
        table { width: 100%; border-collapse: collapse; font-size: 13px; }
        th, td { border: 1px solid #444; padding: 8px 10px; text-align: left; vertical-align: top; }
        th { background: #f3f4f6; width: 130px; white-space: nowrap; font-weight: 600; }
        .note { font-size: 12px; color: #444; line-height: 1.8; margin-top: 14px; }
        .sign { width: 100%; border-collapse: collapse; margin-top: 22px; }
        .sign td { height: 64px; width: 50%; }
        .stamp { margin-top: 20px; text-align: right; font-size: 13px; color: #444; }
        .foot { margin-top: 18px; font-size: 11px; color: #666; border-top: 1px solid #ccc; padding-top: 8px; }
        @media print {
            body { background: #fff; }
            .toolbar { display: none; }
            .sheet { margin: 0; padding: 0; box-shadow: none; width: auto; min-height: 0; }
            @page { size: A4 portrait; margin: 16mm 14mm; }
        }
    </style>
</head>
<body>
<div class="toolbar">
    <button onclick="window.print()">打印</button>
    <a href="<%= request.getContextPath() %>/datascope?action=list">返回规则列表</a>
</div>
<div class="sheet">
    <h1>数据权限授予通知书</h1>
    <div class="no">通知书编号：<%= e(noticeNo) %></div>
    <div class="meta">
        根据数据权限与行级过滤管理规定，现对下列角色授予项目数据访问权限。本通知书自生效日起执行，到期或撤销后按系统规则失效。
    </div>

    <table>
        <tr>
            <th>被授权角色</th><td><%= e(DataScopeUtil.roleText(r.get("role_code"))) %></td>
            <th>授权维度</th><td><%= e(DataScopeUtil.dimText(r.get("dim_type"))) %></td>
        </tr>
        <tr>
            <th>授权范围</th><td colspan="3"><%= e(r.get("value_text")) %></td>
        </tr>
        <tr>
            <th>生效日期</th><td><%= start.isEmpty() ? "未设置（立即生效）" : e(start) %></td>
            <th>失效日期</th><td><%= end.isEmpty() ? "未设置（长期有效）" : e(end) %></td>
        </tr>
        <tr>
            <th>可见字段</th><td colspan="3"><%= visible == null || visible.isEmpty() ? "全部字段" : e(visible) %></td>
        </tr>
        <tr>
            <th>脱敏字段</th><td colspan="3"><%= masked == null || masked.isEmpty() ? "无" : e(masked) %></td>
        </tr>
        <tr>
            <th>授权人</th><td><%= e(r.get("creator")) %></td>
            <th>授权日期</th><td><%= e(r.get("create_time")) %></td>
        </tr>
        <tr>
            <th>规则当前状态</th><td><%= e(r.get("status")) %></td>
            <th>最近修改</th><td><%= e(r.get("update_time")) %> <%= e(r.get("updater")) %></td>
        </tr>
        <tr>
            <th>备注</th><td colspan="3"><%= e(r.get("remark")) %></td>
        </tr>
    </table>

    <div class="note">
        说明：数据权限过滤条件由服务端拼入查询，前端隐藏不算数；同一角色多条生效规则取并集。
        授权人应确认授权范围、生效时段与字段脱敏策略符合最小权限原则。本通知书打印后由授权人与安全管理员签字确认并归档。
    </div>

    <table class="sign">
        <tr>
            <td>授权人（签字）：<br><br></td>
            <td>安全管理员 / 复核人（签字）：<br><br></td>
        </tr>
        <tr>
            <td>接收人（签字）：<br><br></td>
            <td>日期：<br><br></td>
        </tr>
    </table>
    <div class="stamp">（单位盖章处）</div>

    <div class="foot">
        打印时间：<%= e(printTime) %>　|　打印人：<%= e(printer) %>　|　系统：项目管理系统
        <br>本通知书一式两联：授权人存档、安全管理员留存。规则变更与打印均已纳入数据权限留痕。
    </div>
</div>
</body>
</html>
