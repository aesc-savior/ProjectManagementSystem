<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,pm.util.*,java.util.*" %>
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
    Map<String, String> u = (Map<String, String>) request.getAttribute("account");
    if (u == null) {
        response.sendRedirect(request.getContextPath() + "/security?action=receipts");
        return;
    }
    String receiptNo = (String) request.getAttribute("receiptNo");
    String printTime = (String) request.getAttribute("printTime");
    String printer = (String) request.getAttribute("printer");
    if (receiptNo == null) receiptNo = "";
    if (printTime == null) printTime = "";
    if (printer == null) printer = "";
    String eff = u.get("effective_expire");
    if (eff == null) eff = "";
    String creator = u.get("creator");
    if (creator == null || creator.trim().isEmpty()) creator = "系统管理员";
%>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <meta charset="UTF-8">
    <title>账号开通回执单</title>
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
        .no { text-align: right; font-size: 12px; color: #555; margin-bottom: 10px; }
        .meta { font-size: 12px; color: #555; margin-bottom: 12px; line-height: 1.8; }
        table { width: 100%; border-collapse: collapse; font-size: 13px; }
        th, td { border: 1px solid #444; padding: 8px 10px; text-align: left; vertical-align: middle; }
        th { background: #f3f4f6; width: 130px; white-space: nowrap; font-weight: 600; }
        .section-title { font-size: 14px; font-weight: 600; margin: 18px 0 8px; }
        .envelope { border: 2px dashed #333; padding: 14px 18px; margin-top: 10px; }
        .envelope h2 { font-size: 15px; margin: 0 0 10px; }
        .line { margin: 12px 0; font-size: 13px; }
        .underline { display: inline-block; border-bottom: 1px solid #333; min-width: 220px; height: 18px; vertical-align: bottom; }
        .note { font-size: 12px; color: #444; line-height: 1.8; margin-top: 10px; }
        .sign { width: 100%; border-collapse: collapse; margin-top: 18px; }
        .sign td { height: 58px; width: 50%; }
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
    <a href="<%= request.getContextPath() %>/security?action=receipts">返回账号列表</a>
</div>
<div class="sheet">
    <h1>账号开通回执单</h1>
    <div class="no">回执编号：<%= e(receiptNo) %></div>
    <div class="meta">
        本回执用于确认账号已开通及交付范围。请妥善保管，领用人应现场核对账号信息与初始密码信封。
    </div>

    <table>
        <tr>
            <th>姓名</th><td><%= e(u.get("user_name")) %></td>
            <th>登录账号</th><td><%= e(u.get("login_id")) %></td>
        </tr>
        <tr>
            <th>角色</th><td><%= e(roleText(u.get("role_code"))) %></td>
            <th>所属部门</th><td><%= e(u.get("dept_name")) %></td>
        </tr>
        <tr>
            <th>手机</th><td><%= e(u.get("phone")) %></td>
            <th>邮箱</th><td><%= e(u.get("email")) %></td>
        </tr>
        <tr>
            <th>账号状态</th><td><%= "NORMAL".equals(u.get("status")) ? "正常" : "停用" %></td>
            <th>开通时间</th><td><%= e(u.get("create_time")) %></td>
        </tr>
        <tr>
            <th>账号有效期至</th>
            <td><%= eff.isEmpty() ? "长期有效" : e(eff) %></td>
            <th>有效期来源</th><td><%= e(u.get("expire_source")) %></td>
        </tr>
        <tr>
            <th>开户经办人</th><td><%= e(creator) %></td>
            <th>回执打印人</th><td><%= e(printer) %></td>
        </tr>
    </table>

    <div class="section-title">初始密码信封栏</div>
    <div class="envelope">
        <h2>初始密码信封</h2>
        <div class="line">信封编号：<span class="underline"></span></div>
        <div class="line">初始密码：<span class="underline" style="min-width:360px"></span>（由经办人现场填写后密封，本单不打印明文）</div>
        <div class="line">封口日期：<span class="underline" style="min-width:180px"></span>
            　封口签章：<span class="underline" style="min-width:180px"></span></div>
        <div class="note">
            说明：系统仅保存初始密码的加盐摘要，无法查看或重新打印明文。初始密码由系统管理员在开通账号时一次性设置，
            经办人应在本栏现场填写并装入信封密封；领用人首次登录后应立即修改密码。
        </div>
    </div>

    <div class="section-title">交付与确认</div>
    <table class="sign">
        <tr>
            <td>经办人（签字）：<br><br><span class="underline" style="min-width:180px"></span></td>
            <td>复核人（签字）：<br><br><span class="underline" style="min-width:180px"></span></td>
        </tr>
        <tr>
            <td>领用人（签字）：<br><br><span class="underline" style="min-width:180px"></span></td>
            <td>日期：<br><br><span class="underline" style="min-width:180px"></span></td>
        </tr>
    </table>
    <div class="stamp">（单位盖章处）</div>

    <div class="foot">
        打印时间：<%= e(printTime) %>　|　打印人：<%= e(printer) %>　|　系统：项目管理系统
        <br>本回执一式两联：经办人存档、领用人留存。账号开通与回执打印均已纳入安全留痕。
    </div>
</div>
</body>
</html>
