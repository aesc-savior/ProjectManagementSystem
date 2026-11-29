<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,java.util.*" %>
<% String pageTitle = "资产与合同"; String active = "asset"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%@ include file="/WEB-INF/inc/asset-contract.jspf" %>
<%
    List<Map<String, String>> rows = (List<Map<String, String>>) request.getAttribute("rows");
    if (rows == null) rows = new ArrayList<Map<String, String>>();
    List<Map<String, String>> projects = (List<Map<String, String>>) request.getAttribute("projects");
    if (projects == null) projects = new ArrayList<Map<String, String>>();
    List<Map<String, String>> expiring = (List<Map<String, String>>) request.getAttribute("expiring");
    if (expiring == null) expiring = new ArrayList<Map<String, String>>();
    Map<String, String> stats = (Map<String, String>) request.getAttribute("stats");
    if (stats == null) stats = new HashMap<String, String>();
    long total = request.getAttribute("total") == null ? 0 : (Long) request.getAttribute("total");
    int pageNo = request.getAttribute("page") == null ? 1 : (Integer) request.getAttribute("page");
    int pages = request.getAttribute("pages") == null ? 1 : (Integer) request.getAttribute("pages");
    String fKeyword = (String) request.getAttribute("fKeyword");
    String fProjectId = (String) request.getAttribute("fProjectId");
    String fType = (String) request.getAttribute("fType");
    String fStatus = (String) request.getAttribute("fStatus");
    String fExpiring = (String) request.getAttribute("fExpiring");
    String fMin = (String) request.getAttribute("fMin");
    String fMax = (String) request.getAttribute("fMax");
    if (fKeyword == null) fKeyword = "";
    if (fProjectId == null) fProjectId = "";
    if (fType == null) fType = "";
    if (fStatus == null) fStatus = "";
    if (fExpiring == null) fExpiring = "";
    if (fMin == null) fMin = "";
    if (fMax == null) fMax = "";
    String qs = "&keyword=" + java.net.URLEncoder.encode(fKeyword, "UTF-8") + "&projectId=" + fProjectId
            + "&type=" + fType + "&status=" + fStatus + "&expiring=" + fExpiring
            + "&minAmount=" + fMin + "&maxAmount=" + fMax;
%>
<div class="page-title">
    <div>
        <h2>合同台账</h2>
        <div class="sub">共 <b><%= total %></b> 份合同；30 天内到期 <b><%= expiring.size() %></b> 份；资产管理见 <a href="<%= ctx %>/asset?action=list">资产台账</a>。</div>
    </div>
    <div class="flex">
        <a class="btn" href="<%= ctx %>/contract?action=export<%= qs %>">导出</a>
        <a class="btn" href="<%= ctx %>/contract?action=print<%= qs %>" target="_blank">打印</a>
        <% if (isPm) { %>
        <a class="btn btn-primary" href="<%= ctx %>/contract?action=form">+ 登记合同</a>
        <% } %>
    </div>
</div>

<div class="stats">
    <div class="stat">
        <div class="label">合同总数</div>
        <div class="value"><%= h(stats.get("total")) %></div>
        <div class="hint">履行中 <%= h(stats.get("active_cnt")) %> 份</div>
    </div>
    <div class="stat">
        <div class="label">合同总额</div>
        <div class="value" style="font-size:22px">¥ <%= money(stats.get("amount_sum")) %></div>
        <div class="hint">含已归档</div>
    </div>
    <div class="stat">
        <div class="label">已付金额</div>
        <div class="value" style="font-size:22px">¥ <%= money(stats.get("paid_sum")) %></div>
        <div class="hint">按付款记录累计</div>
    </div>
    <div class="stat">
        <div class="label">30 天内到期</div>
        <div class="value"><%= expiring.size() %></div>
        <div class="hint">到期前 30 天提醒</div>
    </div>
</div>

<% if (!expiring.isEmpty()) { %>
<div class="alert alert-error">
    <b>到期提醒：</b>
    <% int i = 0;
       for (Map<String, String> c : expiring) {
           if (i++ >= 5) { break; } %>
    <span class="tag"><a href="<%= ctx %>/contract?action=view&id=<%= c.get("id") %>"><%= h(c.get("contract_no")) %></a> 剩余 <%= h(c.get("days_left")) %> 天</span>
    <% } %>
    <% if (expiring.size() > 5) { %>等 <%= expiring.size() %> 份<% } %>
    <% if (isPm) { %>
    <form method="post" action="<%= ctx %>/contract?action=remind" style="display:inline;margin-left:6px"
          onsubmit="return confirm('将给合同负责人与项目经理生成到期提醒，确认发送？')">
        <button class="btn btn-sm" type="submit">生成到期提醒</button>
    </form>
    <% } %>
</div>
<% } %>

<div class="card">
    <form class="filters" method="get" action="<%= ctx %>/contract">
        <input type="hidden" name="action" value="list">
        <div class="field">
            <label>关键词</label>
            <input type="text" name="keyword" value="<%= h(fKeyword) %>" placeholder="编号/名称/对方单位">
        </div>
        <div class="field">
            <label>归属项目</label>
            <select name="projectId">
                <option value="">全部</option>
                <% for (Map<String, String> p : projects) { %>
                <option value="<%= p.get("id") %>" <%= p.get("id").equals(fProjectId) ? "selected" : "" %>><%= h(p.get("name")) %></option>
                <% } %>
            </select>
        </div>
        <div class="field">
            <label>类型</label>
            <select name="type">
                <option value="">全部</option>
                <option value="PURCHASE" <%= "PURCHASE".equals(fType) ? "selected" : "" %>>采购</option>
                <option value="SERVICE" <%= "SERVICE".equals(fType) ? "selected" : "" %>>服务</option>
                <option value="OUTSOURCE" <%= "OUTSOURCE".equals(fType) ? "selected" : "" %>>外包</option>
                <option value="OTHER" <%= "OTHER".equals(fType) ? "selected" : "" %>>其他</option>
            </select>
        </div>
        <div class="field">
            <label>状态</label>
            <select name="status">
                <option value="">全部</option>
                <option value="DRAFT" <%= "DRAFT".equals(fStatus) ? "selected" : "" %>>草稿</option>
                <option value="ACTIVE" <%= "ACTIVE".equals(fStatus) ? "selected" : "" %>>履行中</option>
                <option value="CHANGED" <%= "CHANGED".equals(fStatus) ? "selected" : "" %>>已变更</option>
                <option value="ARCHIVED" <%= "ARCHIVED".equals(fStatus) ? "selected" : "" %>>已归档</option>
                <option value="VOID" <%= "VOID".equals(fStatus) ? "selected" : "" %>>已作废</option>
            </select>
        </div>
        <div class="field">
            <label>到期</label>
            <select name="expiring">
                <option value="">全部</option>
                <option value="1" <%= "1".equals(fExpiring) ? "selected" : "" %>>30 天内到期</option>
            </select>
        </div>
        <div class="field">
            <label>金额区间</label>
            <div class="flex">
                <input type="number" name="minAmount" value="<%= h(fMin) %>" placeholder="最低" style="width:96px">
                <input type="number" name="maxAmount" value="<%= h(fMax) %>" placeholder="最高" style="width:96px">
            </div>
        </div>
        <div class="field">
            <label>&nbsp;</label>
            <div class="flex">
                <button class="btn btn-primary" type="submit">查询</button>
                <a class="btn" href="<%= ctx %>/contract?action=list">重置</a>
            </div>
        </div>
    </form>
</div>

<div class="card">
    <% if (rows.isEmpty()) { %>
    <div class="empty">没有符合条件的合同。</div>
    <% } else { %>
    <table class="grid">
        <thead>
        <tr><th>合同编号</th><th>名称</th><th>类型</th><th>对方单位</th><th>金额</th><th>已付/计划</th><th>到期日</th><th>归属项目</th><th>负责人</th><th>状态</th><th>操作</th></tr>
        </thead>
        <tbody>
        <% for (Map<String, String> r : rows) {
            long days = 0;
            try { days = Long.parseLong(r.get("days_left")); } catch (Exception ignore) { }
            boolean near = !r.get("end_date").isEmpty() && days >= 0 && days <= 30
                    && ("ACTIVE".equals(r.get("status")) || "CHANGED".equals(r.get("status")));
            boolean overdue = !r.get("end_date").isEmpty() && days < 0
                    && ("ACTIVE".equals(r.get("status")) || "CHANGED".equals(r.get("status")));
        %>
        <tr>
            <td class="mono"><a href="<%= ctx %>/contract?action=view&id=<%= r.get("id") %>"><%= h(r.get("contract_no")) %></a></td>
            <td><%= h(r.get("name")) %> <% if (ContractDao.parse(r.get("version")) > 1) { %><span class="tag">v<%= h(r.get("version")) %></span><% } %></td>
            <td><%= contractTypeText(r.get("contract_type")) %></td>
            <td><%= h(r.get("party_b")) %></td>
            <td class="nowrap">¥ <%= money(r.get("amount")) %></td>
            <td class="nowrap"><%= money(r.get("paid_total")) %> / <%= money(r.get("plan_total")) %></td>
            <td class="nowrap">
                <%= h(r.get("end_date")) %>
                <% if (overdue) { %><span class="badge badge-rejected">逾期 <%= -days %> 天</span>
                <% } else if (near) { %><span class="badge badge-pending">剩 <%= days %> 天</span><% } %>
            </td>
            <td><%= h(r.get("project_name")) %></td>
            <td><%= h(r.get("owner_name")) %></td>
            <td><span class="<%= contractStatusBadge(r.get("status")) %>"><%= contractStatusText(r.get("status")) %></span></td>
            <td class="ops">
                <a class="btn btn-sm" href="<%= ctx %>/contract?action=view&id=<%= r.get("id") %>">详情</a>
                <% if (isPm && !ContractDao.isReadOnly(r.get("status"))) { %>
                <a class="btn btn-sm" href="<%= ctx %>/contract?action=form&id=<%= r.get("id") %>">编辑</a>
                <% } %>
            </td>
        </tr>
        <% } %>
        </tbody>
    </table>
    <div class="pager">
        <span class="info">第 <%= pageNo %> / <%= Math.max(pages, 1) %> 页，共 <%= total %> 条</span>
        <% if (pageNo > 1) { %><a href="<%= ctx %>/contract?action=list&page=<%= pageNo - 1 %><%= qs %>">上一页</a><% } %>
        <% if (pageNo < pages) { %><a href="<%= ctx %>/contract?action=list&page=<%= pageNo + 1 %><%= qs %>">下一页</a><% } %>
    </div>
    <% } %>
</div>
<%@ include file="/WEB-INF/inc/foot.jspf" %>
