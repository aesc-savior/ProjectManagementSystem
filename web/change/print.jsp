<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,java.util.*" %>
<%!
    private String esc(Object v) {
        if (v == null) return "";
        String s = v.toString();
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }
%>
<%
    Map<String, String> r = (Map<String, String>) request.getAttribute("row");
    if (r == null) {
        response.sendRedirect(request.getContextPath() + "/change?action=list");
        return;
    }
    List<Map<String, String>> chain = (List<Map<String, String>>) request.getAttribute("chain");
    if (chain == null) chain = new ArrayList<Map<String, String>>();
    String printTime = (String) request.getAttribute("printTime");
    if (printTime == null) printTime = "";
    String printer = (String) request.getAttribute("printer");
    if (printer == null) printer = "";
    String ctx = request.getContextPath();

    String status = r.get("status");
    String scope = r.get("scope_desc") == null ? "" : r.get("scope_desc");
    String impact = r.get("impact") == null ? "" : r.get("impact");
    String submitTime = r.get("submit_time") == null || r.get("submit_time").isEmpty() ? "—" : r.get("submit_time");
    String refCount = r.get("ref_count") == null || r.get("ref_count").isEmpty() ? "0" : r.get("ref_count");
    String chainHint = "未生成";
    boolean hasCurrent = false;
    for (Map<String, String> c : chain) {
        if ("CURRENT".equals(c.get("status"))) {
            String an = c.get("approver_name") == null ? "" : c.get("approver_name");
            chainHint = "待「" + c.get("node_name") + "」处理" + (an.isEmpty() ? "" : "（" + an + "）");
            hasCurrent = true;
        }
    }
    if (!hasCurrent && !chain.isEmpty()) {
        if ("APPROVED".equals(status)) chainHint = "审批链已完成，已归档生效";
        else if ("REJECTED".equals(status)) chainHint = "审批链已终止（驳回）";
        else if ("DRAFT".equals(status)) chainHint = "草稿待提交";
        else chainHint = "审批链进行中";
    }
%>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <meta charset="UTF-8">
    <title>变更申请审批单 · <%= esc(r.get("change_no")) %></title>
    <style>
        * { box-sizing: border-box; }
        body {
            margin: 0; padding: 28px 32px; background: #eef2f7; color: #0f172a;
            font-family: "Microsoft YaHei", "PingFang SC", SimSun, sans-serif; font-size: 13px; line-height: 1.7;
        }
        .sheet {
            width: 794px; min-height: 1000px; margin: 0 auto; background: #fff; padding: 40px 44px;
            box-shadow: 0 8px 28px rgba(15, 23, 42, .12);
        }
        h1 { text-align: center; font-size: 22px; margin: 0 0 6px; letter-spacing: 4px; }
        .meta-line { text-align: center; color: #64748b; font-size: 12px; margin-bottom: 20px; }
        h2 { font-size: 14px; margin: 22px 0 8px; padding-bottom: 5px; border-bottom: 1px solid #e2e8f0; color: #1e293b; }
        table { width: 100%; border-collapse: collapse; }
        table.info th, table.info td { border: 1px solid #cbd5e1; padding: 7px 9px; font-size: 13px; text-align: left; vertical-align: top; }
        table.info th { background: #f8fafc; color: #475569; font-weight: 600; width: 96px; white-space: nowrap; }
        table.chain th, table.chain td { border: 1px solid #cbd5e1; padding: 6px 8px; font-size: 12px; text-align: left; }
        table.chain th { background: #f8fafc; color: #475569; font-weight: 600; }
        .body-box {
            border: 1px solid #cbd5e1; border-radius: 4px; padding: 9px 11px; min-height: 52px;
            white-space: pre-wrap; word-break: break-word; margin-bottom: 10px; font-size: 13px;
        }
        .body-label { font-weight: 600; color: #475569; margin-bottom: 4px; font-size: 12px; }
        .muted { color: #94a3b8; }
        .sign-row { display: flex; gap: 12px; margin-top: 10px; }
        .sign-box { flex: 1; border: 1px solid #cbd5e1; border-radius: 4px; padding: 10px 12px; min-height: 140px; font-size: 12px; color: #334155; }
        .sign-box .title { font-weight: 600; margin-bottom: 12px; color: #1e293b; }
        .sign-line { margin-top: 28px; color: #475569; }
        .stamp-slot { margin-top: 26px; height: 64px; border: 1px dashed #cbd5e1; border-radius: 4px; display: flex; align-items: center; justify-content: center; color: #94a3b8; font-size: 12px; }
        .foot-note { margin-top: 18px; color: #94a3b8; font-size: 11px; text-align: center; }
        .toolbar { width: 794px; margin: 0 auto 12px; display: flex; gap: 10px; justify-content: flex-end; }
        .toolbar a, .toolbar button {
            padding: 7px 16px; border: 1px solid #cbd5e1; border-radius: 7px; background: #fff;
            color: #0f172a; font-size: 13px; cursor: pointer; text-decoration: none;
        }
        .toolbar button.primary { background: #2563eb; border-color: #2563eb; color: #fff; }
        @media print {
            body { background: #fff; padding: 0; }
            .sheet { width: auto; min-height: auto; box-shadow: none; padding: 0; }
            .toolbar { display: none; }
            h2 { break-after: avoid; page-break-after: avoid; }
            .body-box, .sign-box, table.chain tr { break-inside: avoid; page-break-inside: avoid; }
        }
    </style>
</head>
<body>
<div class="toolbar">
    <a href="<%= ctx %>/change?action=view&id=<%= esc(r.get("id")) %>">返回详情</a>
    <a href="<%= ctx %>/change?action=list">返回列表</a>
    <button class="primary" onclick="window.print()">打印审批单</button>
</div>
<div class="sheet">
    <h1>变更申请审批单</h1>
    <div class="meta-line">
        编号：<%= esc(r.get("change_no")) %>　|　当前状态：<%= esc(ChangeDao.statusText(status)) %>　|　打印时间：<%= esc(printTime) %>　|　打印人：<%= esc(printer) %>
    </div>

    <h2>一、基本信息</h2>
    <table class="info">
        <tr>
            <th>变更编号</th>
            <td><%= esc(r.get("change_no")) %></td>
            <th>当前状态</th>
            <td><%= esc(ChangeDao.statusText(status)) %></td>
        </tr>
        <tr>
            <th>所属项目</th>
            <td><%= esc(r.get("project_no")) %>　<%= esc(r.get("project_name")) %></td>
            <th>变更类型</th>
            <td><%= esc(ChangeDao.typeText(r.get("change_type"))) %></td>
        </tr>
        <tr>
            <th>变更标题</th>
            <td colspan="3"><%= esc(r.get("title")) %></td>
        </tr>
        <tr>
            <th>申请人</th>
            <td><%= esc(r.get("applicant_name")) %></td>
            <th>创建时间</th>
            <td><%= esc(r.get("create_time")) %></td>
        </tr>
        <tr>
            <th>提交时间</th>
            <td><%= esc(submitTime) %></td>
            <th>最后修改</th>
            <td><%= esc(r.get("update_time")) %></td>
        </tr>
        <tr>
            <th>被引用次数</th>
            <td><%= esc(refCount) %> 次</td>
            <th>审批流转</th>
            <td><%= esc(chainHint) %></td>
        </tr>
    </table>

    <h2>二、变更内容</h2>
    <div class="body-label">申请原因</div>
    <div class="body-box"><%= esc(r.get("reason")) %></div>
    <div class="body-label">变更范围说明</div>
    <div class="body-box"><% if (scope.trim().isEmpty()) { %><span class="muted">（未填写）</span><% } else { %><%= esc(scope) %><% } %></div>
    <div class="body-label">影响评估</div>
    <div class="body-box"><% if (impact.trim().isEmpty()) { %><span class="muted">（未填写）</span><% } else { %><%= esc(impact) %><% } %></div>

    <h2>三、审批链</h2>
    <% if (chain.isEmpty()) { %>
    <div class="body-box muted">暂无审批链节点</div>
    <% } else { %>
    <table class="chain">
        <thead>
        <tr>
            <th style="width:52px">环节</th>
            <th style="width:110px">审批节点</th>
            <th style="width:100px">审批人</th>
            <th style="width:76px">状态</th>
            <th style="width:140px">处理时间</th>
            <th>审批意见 / 说明</th>
        </tr>
        </thead>
        <tbody>
        <% for (Map<String, String> c : chain) {
            String approver = c.get("approver_name") == null ? "" : c.get("approver_name");
            String handleTime = c.get("handle_time") == null ? "" : c.get("handle_time");
            String opinion = c.get("opinion") == null ? "" : c.get("opinion");
        %>
        <tr>
            <td>第 <%= esc(c.get("step_no")) %> 步</td>
            <td><%= esc(c.get("node_name")) %></td>
            <td><%= approver.isEmpty() ? "—" : esc(approver) %></td>
            <td><%= esc(ChangeDao.approvalStatusText(c.get("status"))) %></td>
            <td><%= handleTime.isEmpty() ? "—" : esc(handleTime) %></td>
            <td><%= opinion.isEmpty() ? "—" : esc(opinion) %></td>
        </tr>
        <% } %>
        </tbody>
    </table>
    <% } %>

    <h2>四、审批与签章</h2>
    <div class="sign-row">
        <div class="sign-box">
            <div class="title">申请人（签字）</div>
            <div>本人确认以上变更内容及影响评估属实。</div>
            <div class="sign-line">签字：__________________</div>
            <div class="sign-line">日期：______年____月____日</div>
        </div>
        <div class="sign-box">
            <div class="title">项目经理审批意见</div>
            <div>（审核变更范围、进度与资源影响）</div>
            <div class="sign-line">签字：__________________</div>
            <div class="sign-line">日期：______年____月____日</div>
        </div>
        <div class="sign-box">
            <div class="title">归口部门审批意见</div>
            <div class="stamp-slot">盖章处</div>
            <div class="sign-line">日期：______年____月____日</div>
        </div>
    </div>

    <div class="foot-note">
        本审批单由项目管理系统自动生成 · 审批链共 <%= chain.size() %> 个环节 · 打印时间 <%= esc(printTime) %>
    </div>
</div>
</body>
</html>
