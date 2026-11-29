<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,java.util.*" %>
<% String pageTitle = "合同详情"; String active = "asset"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%@ include file="/WEB-INF/inc/asset-contract.jspf" %>
<%
    Map<String, String> r = (Map<String, String>) request.getAttribute("row");
    if (r == null) { response.sendRedirect(ctx + "/contract?action=list"); return; }
    List<Map<String, String>> pays = (List<Map<String, String>>) request.getAttribute("pays");
    if (pays == null) pays = new ArrayList<Map<String, String>>();
    List<Map<String, String>> changes = (List<Map<String, String>>) request.getAttribute("changes");
    if (changes == null) changes = new ArrayList<Map<String, String>>();
    boolean readOnly = ContractDao.isReadOnly(r.get("status"));
    long days = 0;
    try { days = Long.parseLong(r.get("days_left")); } catch (Exception ignore) { }
    double amount = ContractDao.parse(r.get("amount"));
    double paid = ContractDao.parse(r.get("paid_total"));
    int paidPct = amount <= 0 ? 0 : (int) Math.round(paid * 100 / amount);
%>
<div class="page-title">
    <div>
        <h2><%= h(r.get("name")) %> <span class="muted mono" style="font-size:14px"><%= h(r.get("contract_no")) %></span></h2>
        <div class="sub">对方单位：<%= h(r.get("party_b")) %>；类型：<%= contractTypeText(r.get("contract_type")) %>
            ；当前版本 v<%= h(r.get("version")) %>
            <% if (!r.get("end_date").isEmpty()) { %>；到期 <%= h(r.get("end_date")) %>（剩余 <%= h(r.get("days_left")) %> 天）<% } %></div>
    </div>
    <div class="flex">
        <a class="btn" href="<%= ctx %>/contract?action=list">返回台账</a>
        <% if (isPm && !readOnly) { %>
        <a class="btn btn-primary" href="<%= ctx %>/contract?action=form&id=<%= r.get("id") %>">编辑</a>
        <form method="post" action="<%= ctx %>/contract?action=archive&id=<%= r.get("id") %>" style="display:inline"
              onsubmit="return confirm('归档后合同转为只读，确认归档？')">
            <button class="btn" type="submit">归档</button>
        </form>
        <form method="post" action="<%= ctx %>/contract?action=void&id=<%= r.get("id") %>" style="display:inline"
              onsubmit="return confirm('确认将该合同作废？')">
            <button class="btn btn-danger" type="submit">作废</button>
        </form>
        <% } %>
    </div>
</div>

<% if (readOnly) { %>
<div class="alert alert-info">该合同状态为「<%= contractStatusText(r.get("status")) %>」，已转为只读，不可编辑、变更或新增付款。</div>
<% } else if (!r.get("end_date").isEmpty() && days >= 0 && days <= 30) { %>
<div class="alert alert-error">该合同将于 <b><%= h(r.get("end_date")) %></b> 到期，剩余 <b><%= days %></b> 天，请及时办理续签或归档。</div>
<% } %>

<div class="stats">
    <div class="stat">
        <div class="label">合同金额</div>
        <div class="value" style="font-size:22px">¥ <%= money(r.get("amount")) %></div>
        <div class="hint"><%= contractStatusText(r.get("status")) %></div>
    </div>
    <div class="stat">
        <div class="label">已付金额</div>
        <div class="value" style="font-size:22px">¥ <%= money(r.get("paid_total")) %></div>
        <div class="hint">占合同 <%= paidPct %>%</div>
    </div>
    <div class="stat">
        <div class="label">付款计划合计</div>
        <div class="value" style="font-size:22px">¥ <%= money(r.get("plan_total")) %></div>
        <div class="hint">不得超过合同金额</div>
    </div>
    <div class="stat">
        <div class="label">待付余额</div>
        <div class="value" style="font-size:22px">¥ <%= money(String.valueOf(amount - paid)) %></div>
        <div class="hint">合同金额 − 已付</div>
    </div>
</div>

<div class="card">
    <h3>基本信息</h3>
    <div class="detail-grid">
        <div class="bar-row"><div class="bar-label">合同编号</div><div class="mono"><%= h(r.get("contract_no")) %></div></div>
        <div class="bar-row"><div class="bar-label">归属项目</div><div><%= r.get("project_name").isEmpty() ? "不关联项目" : h(r.get("project_name")) %></div></div>
        <div class="bar-row"><div class="bar-label">负责人</div><div><%= h(r.get("owner_name")) %></div></div>
        <div class="bar-row"><div class="bar-label">签订日期</div><div><%= h(r.get("sign_date")) %></div></div>
        <div class="bar-row"><div class="bar-label">履行期间</div><div><%= h(r.get("start_date")) %> ~ <%= h(r.get("end_date")) %></div></div>
        <div class="bar-row"><div class="bar-label">附件</div><div><%= r.get("file_name").isEmpty() ? "无" : h(r.get("file_name")) %></div></div>
        <div class="bar-row"><div class="bar-label">备注</div><div><%= h(r.get("remark")) %></div></div>
        <div class="bar-row"><div class="bar-label">登记信息</div><div><%= h(r.get("creator")) %> / <%= h(r.get("create_time")) %></div></div>
    </div>
</div>

<div class="card">
    <h3>付款计划与记录</h3>
    <% if (pays.isEmpty()) { %>
    <div class="empty">还没有付款计划。</div>
    <% } else { %>
    <table class="grid">
        <thead><tr><th>期次</th><th>金额</th><th>计划付款日</th><th>实际付款日</th><th>状态</th><th>方式</th><th>备注</th><th>操作</th></tr></thead>
        <tbody>
        <% for (Map<String, String> p : pays) {
            boolean isPaid = "PAID".equals(p.get("status"));
        %>
        <tr>
            <td>第 <%= h(p.get("seq_no")) %> 期</td>
            <td class="nowrap">¥ <%= money(p.get("amount")) %></td>
            <td><%= h(p.get("plan_date")) %></td>
            <td><%= h(p.get("pay_date")) %></td>
            <td><% if (isPaid) { %><span class="badge badge-archived">已付</span><% } else { %><span class="badge badge-pending">未付</span><% } %></td>
            <td><%= h(p.get("method")) %></td>
            <td><%= h(p.get("remark")) %></td>
            <td class="ops">
                <% if (!isPaid && !readOnly && isPm) { %>
                <form method="post" action="<%= ctx %>/contract?action=pay" style="display:inline" class="flex">
                    <input type="hidden" name="id" value="<%= r.get("id") %>">
                    <input type="hidden" name="payId" value="<%= p.get("id") %>">
                    <input type="date" name="payDate" value="<%= r.get("create_time").isEmpty() ? "" : "" %>" style="padding:3px 6px">
                    <input type="text" name="method" value="转账" style="width:70px;padding:3px 6px">
                    <button class="btn btn-sm btn-primary" type="submit">登记付款</button>
                </form>
                <form method="post" action="<%= ctx %>/contract?action=deletePay" style="display:inline">
                    <input type="hidden" name="id" value="<%= r.get("id") %>">
                    <input type="hidden" name="payId" value="<%= p.get("id") %>">
                    <button class="btn btn-sm btn-danger" type="submit">删除</button>
                </form>
                <% } %>
            </td>
        </tr>
        <% } %>
        </tbody>
    </table>
    <% } %>

    <% if (!readOnly && isPm) { %>
    <form method="post" action="<%= ctx %>/contract?action=addPay" class="filters mt">
        <input type="hidden" name="id" value="<%= r.get("id") %>">
        <div class="field">
            <label>本期金额</label>
            <input type="number" name="amount" min="0.01" step="0.01" required style="width:130px">
        </div>
        <div class="field">
            <label>计划付款日</label>
            <input type="date" name="planDate">
        </div>
        <div class="field">
            <label>立即标记已付</label>
            <select name="payNow">
                <option value="">否</option>
                <option value="PAID">是</option>
            </select>
        </div>
        <div class="field grow">
            <label>备注</label>
            <input type="text" name="remark" placeholder="如：验收后支付尾款">
        </div>
        <div class="field">
            <label>&nbsp;</label>
            <button class="btn btn-primary" type="submit">新增计划</button>
        </div>
    </form>
    <div class="hint mt">付款计划与已付合计不得超过合同金额 ¥<%= money(r.get("amount")) %>，超出会被拒绝。</div>
    <% } %>
</div>

<div class="card">
    <h3>变更历史</h3>
    <% if (changes.isEmpty()) { %>
    <div class="empty">暂无变更记录。</div>
    <% } else { %>
    <table class="grid">
        <thead><tr><th>版本</th><th>金额变化</th><th>到期日变化</th><th>变更原因</th><th>操作人</th><th>时间</th></tr></thead>
        <tbody>
        <% for (Map<String, String> c : changes) { %>
        <tr>
            <td>v<%= h(c.get("version")) %></td>
            <td class="nowrap"><%= money(c.get("old_amount")) %> → <b><%= money(c.get("new_amount")) %></b></td>
            <td class="nowrap"><%= h(c.get("old_end_date")) %> → <%= h(c.get("new_end_date")) %></td>
            <td><%= h(c.get("reason")) %></td>
            <td><%= h(c.get("operator")) %></td>
            <td class="nowrap"><%= h(c.get("create_time")) %></td>
        </tr>
        <% } %>
        </tbody>
    </table>
    <% } %>

    <% if (!readOnly && isPm) { %>
    <form method="post" action="<%= ctx %>/contract?action=change" class="filters mt">
        <input type="hidden" name="id" value="<%= r.get("id") %>">
        <div class="field">
            <label>变更后金额</label>
            <input type="number" name="newAmount" min="0.01" step="0.01" value="<%= h(r.get("amount")) %>" style="width:140px">
        </div>
        <div class="field">
            <label>变更后到期日</label>
            <input type="date" name="newEndDate" value="<%= h(r.get("end_date")) %>">
        </div>
        <div class="field grow">
            <label>变更原因 *</label>
            <input type="text" name="reason" placeholder="如：增加两个二级页面设计，工期顺延" required>
        </div>
        <div class="field">
            <label>&nbsp;</label>
            <button class="btn btn-primary" type="submit">提交变更</button>
        </div>
    </form>
    <div class="hint mt">提交后版本号自动 +1，历史变更保留可追溯；金额不得低于已付金额与已排计划合计。</div>
    <% } %>
</div>

<% if (isPm) { %>
<div class="card">
    <h3>删除</h3>
    <div class="muted mb">已发生付款的合同不可删除，只能作废；删除为逻辑删除，台账中不再显示。</div>
    <form method="post" action="<%= ctx %>/contract?action=delete&id=<%= r.get("id") %>"
          onsubmit="return confirm('确认删除该合同？已发生付款的合同将被拒绝。')">
        <button class="btn btn-danger" type="submit">删除合同</button>
    </form>
</div>
<% } %>
<%@ include file="/WEB-INF/inc/foot.jspf" %>
