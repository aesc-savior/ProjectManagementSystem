<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,java.util.*" %>
<% String pageTitle = "资产详情"; String active = "asset"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%@ include file="/WEB-INF/inc/asset-contract.jspf" %>
<%
    Map<String, String> r = (Map<String, String>) request.getAttribute("row");
    if (r == null) { response.sendRedirect(ctx + "/asset?action=list"); return; }
    List<Map<String, String>> records = (List<Map<String, String>>) request.getAttribute("records");
    if (records == null) records = new ArrayList<Map<String, String>>();
    List<Map<String, String>> projects = (List<Map<String, String>>) request.getAttribute("projects");
    if (projects == null) projects = new ArrayList<Map<String, String>>();
    int avail = AssetDao.intOf(r.get("available_qty"));
    int thr = AssetDao.intOf(r.get("threshold"));
    boolean low = avail <= thr && !"SCRAP".equals(r.get("status"));
    String uid = (String) session.getAttribute("uid");
%>
<div class="page-title">
    <div>
        <h2><%= h(r.get("name")) %> <span class="muted mono" style="font-size:14px"><%= h(r.get("asset_no")) %></span></h2>
        <div class="sub">类型：<%= assetCategoryText(r.get("category")) %>；规格：<%= h(r.get("spec")) %>；存放：<%= h(r.get("location")) %></div>
    </div>
    <div class="flex">
        <a class="btn" href="<%= ctx %>/asset?action=list">返回台账</a>
        <% if (isPm) { %>
        <a class="btn btn-primary" href="<%= ctx %>/asset?action=form&id=<%= r.get("id") %>">编辑</a>
        <% } %>
    </div>
</div>

<% if (low) { %>
<div class="alert alert-error">该资产在库 <%= avail %> <%= h(r.get("unit")) %>，已低于预警阈值 <%= thr %>，请及时补货或回收。</div>
<% } %>

<div class="stats">
    <div class="stat">
        <div class="label">入库总量</div>
        <div class="value"><%= h(r.get("quantity")) %></div>
        <div class="hint"><%= h(r.get("unit")) %></div>
    </div>
    <div class="stat">
        <div class="label">在库可借</div>
        <div class="value"><%= h(r.get("available_qty")) %></div>
        <div class="hint">预警阈值 <%= h(r.get("threshold")) %></div>
    </div>
    <div class="stat">
        <div class="label">在外借出</div>
        <div class="value"><%= h(r.get("lent_qty")) %></div>
        <div class="hint">归还后自动回补在库</div>
    </div>
    <div class="stat">
        <div class="label">当前状态</div>
        <div class="value" style="font-size:20px"><span class="<%= assetStatusBadge(r.get("status")) %>"><%= assetStatusText(r.get("status")) %></span></div>
        <div class="hint">变更需留记录</div>
    </div>
</div>

<div class="card">
    <h3>基本信息</h3>
    <div class="detail-grid">
        <div class="bar-row"><div class="bar-label">资产编号</div><div class="mono"><%= h(r.get("asset_no")) %></div></div>
        <div class="bar-row"><div class="bar-label">归属项目</div><div><%= h(r.get("project_name")) %></div></div>
        <div class="bar-row"><div class="bar-label">负责人</div><div><%= h(r.get("keeper")) %></div></div>
        <div class="bar-row"><div class="bar-label">单价</div><div>¥ <%= money(r.get("price")) %></div></div>
        <div class="bar-row"><div class="bar-label">购入日期</div><div><%= h(r.get("purchase_date")) %></div></div>
        <div class="bar-row"><div class="bar-label">登记时间</div><div><%= h(r.get("create_time")) %></div></div>
        <div class="bar-row"><div class="bar-label">备注</div><div><%= h(r.get("remark")) %></div></div>
    </div>
</div>

<% if (!isViewer && !"SCRAP".equals(r.get("status")) && avail > 0) { %>
<div class="card">
    <h3>领用申请</h3>
    <form method="post" action="<%= ctx %>/asset?action=apply&id=<%= r.get("id") %>" class="filters">
        <div class="field">
            <label>领用数量</label>
            <input type="number" name="qty" min="1" max="<%= avail %>" value="1" style="width:90px">
        </div>
        <div class="field">
            <label>用于项目</label>
            <select name="projectId">
                <option value="0">不关联项目</option>
                <% for (Map<String, String> p : projects) { %>
                <option value="<%= p.get("id") %>"><%= h(p.get("name")) %></option>
                <% } %>
            </select>
        </div>
        <div class="field grow">
            <label>用途说明</label>
            <input type="text" name="remark" placeholder="如：机房验收使用">
        </div>
        <div class="field">
            <label>&nbsp;</label>
            <button class="btn btn-primary" type="submit">提交申请</button>
        </div>
    </form>
    <div class="hint mt">申请提交后由管理员或项目经理审批，通过后资产状态变更为「在用」，在库数量相应扣减。</div>
</div>
<% } %>

<% if (isPm) { %>
<div class="card">
    <h3>状态变更</h3>
    <form method="post" action="<%= ctx %>/asset?action=changeStatus&id=<%= r.get("id") %>" class="filters">
        <div class="field">
            <label>目标状态</label>
            <select name="status">
                <option value="IDLE" <%= "IDLE".equals(r.get("status")) ? "selected" : "" %>>闲置</option>
                <option value="IN_USE" <%= "IN_USE".equals(r.get("status")) ? "selected" : "" %>>在用</option>
                <option value="REPAIR" <%= "REPAIR".equals(r.get("status")) ? "selected" : "" %>>维修</option>
                <option value="SCRAP" <%= "SCRAP".equals(r.get("status")) ? "selected" : "" %>>报废</option>
            </select>
        </div>
        <div class="field grow">
            <label>变更原因</label>
            <input type="text" name="remark" placeholder="如：屏幕老化，转维修">
        </div>
        <div class="field">
            <label>&nbsp;</label>
            <button class="btn btn-primary" type="submit">保存状态</button>
        </div>
    </form>
</div>
<% } %>

<div class="card">
    <div class="flex" style="justify-content:space-between">
        <h3 style="margin:0">领用与归还记录</h3>
        <a class="btn btn-sm" href="<%= ctx %>/asset?action=records&assetId=<%= r.get("id") %>">只看该资产</a>
    </div>
    <% if (records.isEmpty()) { %>
    <div class="empty">还没有领用记录。</div>
    <% } else { %>
    <table class="grid mt">
        <thead><tr><th>领用人</th><th>数量</th><th>动作</th><th>状态</th><th>申请时间</th><th>审批人</th><th>归还时间</th><th>备注</th><th>操作</th></tr></thead>
        <tbody>
        <% for (Map<String, String> x : records) {
            String st = x.get("status");
        %>
        <tr>
            <td><%= h(x.get("user_name")) %></td>
            <td><%= h(x.get("qty")) %> <%= h(x.get("unit")) %></td>
            <td><%= "STATUS".equals(x.get("action")) ? "状态变更"
                    : ("RETURN".equals(x.get("action")) ? "归还" : "领用") %></td>
            <td>
                <% if ("PENDING".equals(st)) { %><span class="badge badge-pending">待审批</span>
                <% } else if ("IN_USE".equals(st)) { %><span class="badge badge-borrowed">领用中</span>
                <% } else if ("RETURNED".equals(st)) { %><span class="badge badge-returned">已归还</span>
                <% } else if ("REJECTED".equals(st)) { %><span class="badge badge-rejected">已驳回</span>
                <% } else { %><span class="badge badge-normal">已处理</span><% } %>
                <% if (!x.get("from_status").isEmpty()) { %>
                <div class="muted" style="font-size:12px"><%= assetStatusText(x.get("from_status")) %> → <%= assetStatusText(x.get("to_status")) %></div>
                <% } %>
            </td>
            <td class="nowrap"><%= h(x.get("apply_time")) %></td>
            <td><%= h(x.get("approver")) %></td>
            <td class="nowrap"><%= h(x.get("return_time")) %></td>
            <td><%= h(x.get("remark")) %></td>
            <td class="ops">
                <% if ("PENDING".equals(st) && isPm) { %>
                <form method="post" action="<%= ctx %>/asset?action=approve&id=<%= x.get("id") %>" style="display:inline">
                    <button class="btn btn-sm btn-primary" type="submit">通过</button>
                </form>
                <form method="post" action="<%= ctx %>/asset?action=reject&id=<%= x.get("id") %>" style="display:inline">
                    <button class="btn btn-sm btn-danger" type="submit">驳回</button>
                </form>
                <% } %>
                <% if ("IN_USE".equals(st) && (uid.equals(x.get("user_id")) || isPm)) { %>
                <form method="post" action="<%= ctx %>/asset?action=giveBack&id=<%= x.get("id") %>" style="display:inline"
                      onsubmit="return confirm('确认登记归还？')">
                    <button class="btn btn-sm" type="submit">归还</button>
                </form>
                <% } %>
            </td>
        </tr>
        <% } %>
        </tbody>
    </table>
    <% } %>
</div>
<%@ include file="/WEB-INF/inc/foot.jspf" %>
