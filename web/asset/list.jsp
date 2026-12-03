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
    List<Map<String, String>> lowStock = (List<Map<String, String>>) request.getAttribute("lowStock");
    if (lowStock == null) lowStock = new ArrayList<Map<String, String>>();
    Map<String, String> stats = (Map<String, String>) request.getAttribute("stats");
    if (stats == null) stats = new HashMap<String, String>();
    long total = request.getAttribute("total") == null ? 0 : (Long) request.getAttribute("total");
    int pageNo = request.getAttribute("page") == null ? 1 : (Integer) request.getAttribute("page");
    int pages = request.getAttribute("pages") == null ? 1 : (Integer) request.getAttribute("pages");
    String fKeyword = (String) request.getAttribute("fKeyword");
    String fCategory = (String) request.getAttribute("fCategory");
    String fStatus = (String) request.getAttribute("fStatus");
    String fProjectId = (String) request.getAttribute("fProjectId");
    String fKeeper = (String) request.getAttribute("fKeeper");
    String fLow = (String) request.getAttribute("fLow");
    if (fKeyword == null) fKeyword = "";
    if (fCategory == null) fCategory = "";
    if (fStatus == null) fStatus = "";
    if (fProjectId == null) fProjectId = "";
    if (fKeeper == null) fKeeper = "";
    if (fLow == null) fLow = "";
    String qs = "&keyword=" + java.net.URLEncoder.encode(fKeyword, "UTF-8") + "&category=" + fCategory
            + "&status=" + fStatus + "&projectId=" + fProjectId
            + "&keeper=" + java.net.URLEncoder.encode(fKeeper, "UTF-8") + "&low=" + fLow;
%>
<div class="page-title">
    <div>
        <h2>资产台账</h2>
        <div class="sub">共 <b><%= total %></b> 项资产；库存预警 <b><%= lowStock.size() %></b> 项；合同管理见 <a href="<%= ctx %>/contract?action=list">合同台账</a>。</div>
    </div>
    <div class="flex">
        <a class="btn" href="<%= ctx %>/asset?action=records">领用审批</a>
        <a class="btn" href="<%= ctx %>/asset?action=export<%= qs %>">导出</a>
        <a class="btn" href="<%= ctx %>/asset?action=print<%= qs %>" target="_blank">打印</a>
        <% if (isPm) { %>
        <a class="btn btn-primary" href="<%= ctx %>/asset?action=form">+ 登记资产</a>
        <% } %>
    </div>
</div>

<div class="stats">
    <div class="stat">
        <div class="label">资产种类</div>
        <div class="value"><%= h(stats.get("kinds")) %></div>
        <div class="hint">设备 <%= h(stats.get("in_use_cnt")) %> 项在用</div>
    </div>
    <div class="stat">
        <div class="label">入库总量</div>
        <div class="value"><%= h(stats.get("total_qty")) %></div>
        <div class="hint">在库合计 <%= h(stats.get("avail_qty")) %></div>
    </div>
    <div class="stat">
        <div class="label">待维修 / 报废</div>
        <div class="value"><%= h(stats.get("repair_cnt")) %> / <%= h(stats.get("scrap_cnt")) %></div>
        <div class="hint">闲置 <%= h(stats.get("idle_cnt")) %> 项</div>
    </div>
    <div class="stat">
        <div class="label">低库存预警</div>
        <div class="value"><%= h(stats.get("low_cnt")) %></div>
        <div class="hint">在库 ≤ 阈值</div>
    </div>
</div>

<% if (!lowStock.isEmpty()) { %>
<div class="alert alert-error">
    <b>库存预警：</b>
    <% int i = 0;
       for (Map<String, String> a : lowStock) {
           if (i++ >= 6) { break; } %>
    <span class="tag"><%= h(a.get("asset_no")) %> <%= h(a.get("name")) %> 在库 <%= h(a.get("available_qty")) %><%= h(a.get("unit")) %></span>
    <% } %>
    <% if (lowStock.size() > 6) { %>等 <%= lowStock.size() %> 项<% } %>
    <% if (isPm) { %>
    <form method="post" action="<%= ctx %>/asset?action=remind" style="display:inline;margin-left:6px">
        <button class="btn btn-sm" type="submit">生成提醒</button>
    </form>
    <% } %>
</div>
<% } %>

<div class="card">
    <form class="filters" method="get" action="<%= ctx %>/asset">
        <input type="hidden" name="action" value="list">
        <div class="field">
            <label>关键词</label>
            <input type="text" name="keyword" value="<%= h(fKeyword) %>" placeholder="编号/名称/规格/负责人">
        </div>
        <div class="field">
            <label>类型</label>
            <select name="category">
                <option value="">全部</option>
                <option value="DEVICE" <%= "DEVICE".equals(fCategory) ? "selected" : "" %>>设备</option>
                <option value="MATERIAL" <%= "MATERIAL".equals(fCategory) ? "selected" : "" %>>材料</option>
                <option value="TOOL" <%= "TOOL".equals(fCategory) ? "selected" : "" %>>工具</option>
            </select>
        </div>
        <div class="field">
            <label>状态</label>
            <select name="status">
                <option value="">全部</option>
                <option value="IDLE" <%= "IDLE".equals(fStatus) ? "selected" : "" %>>闲置</option>
                <option value="IN_USE" <%= "IN_USE".equals(fStatus) ? "selected" : "" %>>在用</option>
                <option value="REPAIR" <%= "REPAIR".equals(fStatus) ? "selected" : "" %>>维修</option>
                <option value="SCRAP" <%= "SCRAP".equals(fStatus) ? "selected" : "" %>>报废</option>
            </select>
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
            <label>负责人</label>
            <input type="text" name="keeper" value="<%= h(fKeeper) %>" style="width:110px">
        </div>
        <div class="field">
            <label>仅看预警</label>
            <select name="low">
                <option value="">否</option>
                <option value="1" <%= "1".equals(fLow) ? "selected" : "" %>>是</option>
            </select>
        </div>
        <div class="field">
            <label>&nbsp;</label>
            <div class="flex">
                <button class="btn btn-primary" type="submit">查询</button>
                <a class="btn" href="<%= ctx %>/asset?action=list">重置</a>
            </div>
        </div>
    </form>
</div>

<div class="card">
    <% if (rows.isEmpty()) { %>
    <div class="empty">没有符合条件的资产。</div>
    <% } else { %>
    <table class="grid">
        <thead>
        <tr><th>编号</th><th>名称</th><th>类型</th><th>规格</th><th>库存（在库/总量）</th><th>状态</th><th>存放位置</th><th>负责人</th><th>归属项目</th><th>操作</th></tr>
        </thead>
        <tbody>
        <% for (Map<String, String> r : rows) {
            int avail = AssetDao.intOf(r.get("available_qty"));
            int thr = AssetDao.intOf(r.get("threshold"));
            boolean low = avail <= thr && !"SCRAP".equals(r.get("status"));
        %>
        <tr>
            <td class="mono"><%= h(r.get("asset_no")) %></td>
            <td><a href="<%= ctx %>/asset?action=view&id=<%= r.get("id") %>"><%= h(r.get("name")) %></a></td>
            <td><%= assetCategoryText(r.get("category")) %></td>
            <td><%= h(r.get("spec")) %></td>
            <td class="nowrap">
                <span class="<%= low ? "badge badge-rejected" : "" %>"><%= avail %></span>
                / <%= h(r.get("quantity")) %> <%= h(r.get("unit")) %>
                <% if (low) { %><span class="tag">预警</span><% } %>
            </td>
            <td><span class="<%= assetStatusBadge(r.get("status")) %>"><%= assetStatusText(r.get("status")) %></span></td>
            <td><%= h(r.get("location")) %></td>
            <td><%= h(r.get("keeper")) %></td>
            <td><%= h(r.get("project_name")) %></td>
            <td class="ops">
                <a class="btn btn-sm" href="<%= ctx %>/asset?action=view&id=<%= r.get("id") %>">详情</a>
                <% if (isPm) { %>
                <a class="btn btn-sm" href="<%= ctx %>/asset?action=form&id=<%= r.get("id") %>">编辑</a>
                <form method="post" action="<%= ctx %>/asset?action=delete&id=<%= r.get("id") %>" style="display:inline"
                      onsubmit="return confirm('删除后库存统计将扣减，历史领用记录保留。确认删除？')">
                    <button class="btn btn-sm btn-danger" type="submit">删除</button>
                </form>
                <% } %>
            </td>
        </tr>
        <% } %>
        </tbody>
    </table>
    <div class="pager">
        <span class="info">第 <%= pageNo %> / <%= Math.max(pages, 1) %> 页，共 <%= total %> 条</span>
        <% if (pageNo > 1) { %><a href="<%= ctx %>/asset?action=list&page=<%= pageNo - 1 %><%= qs %>">上一页</a><% } %>
        <% if (pageNo < pages) { %><a href="<%= ctx %>/asset?action=list&page=<%= pageNo + 1 %><%= qs %>">下一页</a><% } %>
    </div>
    <% } %>
</div>
<%@ include file="/WEB-INF/inc/foot.jspf" %>
