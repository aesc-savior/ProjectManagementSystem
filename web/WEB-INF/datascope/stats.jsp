<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,pm.util.*,java.util.*" %>
<% String pageTitle = "数据权限统计"; String active = "datascope"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%!
    private long n(Map<String, String> r, String k) {
        try {
            return Long.parseLong(r.get(k));
        } catch (Exception e) {
            return 0L;
        }
    }
%>
<%
    String dsTab = "stats";
    List<Map<String, String>> roleStats = (List<Map<String, String>>) request.getAttribute("roleStats");
    if (roleStats == null) roleStats = new ArrayList<Map<String, String>>();
    List<Map<String, String>> intercepts = (List<Map<String, String>>) request.getAttribute("intercepts");
    if (intercepts == null) intercepts = new ArrayList<Map<String, String>>();
    long totalUsers = 0, totalVisible = 0, totalIntercepts = 0, totalRules = 0, activeRules = 0;
    for (Map<String, String> r : roleStats) {
        totalUsers += n(r, "users");
        totalVisible += n(r, "visible_sum");
        totalIntercepts += n(r, "intercepts");
        totalRules += n(r, "total_rules");
        activeRules += n(r, "active_rules");
    }
    long projectTotal = Db.queryLong("select count(*) from pm_project where del_flag=0");
%>
<div class="page-title">
    <div>
        <h2>数据权限统计</h2>
        <div class="sub">
            口径：平均可见项目数 = 该角色未删除账号可见项目数之和 ÷ 该角色未删除账号数；
            越权拦截次数 = 通过 ProjectDao 访问不可见项目详情/操作时被行级规则拒绝的次数。
        </div>
    </div>
    <div class="flex">
        <a class="btn" href="<%= ctx %>/datascope?action=export">导出权限清单</a>
        <a class="btn" href="<%= ctx %>/datascope?action=trial">可见性试算</a>
    </div>
</div>
<%@ include file="/WEB-INF/datascope/tabs.jspf" %>

<div class="stats">
    <div class="stat"><div class="label">账号总数（未删除）</div><div class="value"><%= totalUsers %></div></div>
    <div class="stat"><div class="label">可见项目命中合计</div><div class="value"><%= totalVisible %></div></div>
    <div class="stat"><div class="label">越权拦截总次数</div><div class="value"><%= totalIntercepts %></div></div>
    <div class="stat"><div class="label">项目总数</div><div class="value"><%= projectTotal %></div></div>
</div>

<div class="card">
    <h3>各角色统计</h3>
    <div class="sub" style="margin-bottom:12px">
        当前共 <%= totalRules %> 条规则，其中生效中 <%= activeRules %> 条；
        未配置规则的角色沿用旧口径，平均可见项目数同样按现有口径计算。
    </div>
    <% if (roleStats.isEmpty()) { %>
    <div class="empty">暂无角色统计。</div>
    <% } else { %>
    <table class="grid">
        <thead>
        <tr>
            <th>角色</th><th>账号数</th><th>可见项目合计</th><th>平均可见项目数</th>
            <th>生效规则</th><th>规则总数</th><th>越权拦截次数</th>
        </tr>
        </thead>
        <tbody>
        <% for (Map<String, String> r : roleStats) { %>
        <tr>
            <td><%= h(r.get("role_text")) %></td>
            <td><%= n(r, "users") %></td>
            <td><%= n(r, "visible_sum") %></td>
            <td><b><%= h(r.get("avg")) %></b></td>
            <td><%= n(r, "active_rules") %></td>
            <td><%= n(r, "total_rules") %></td>
            <td style="<%= n(r, "intercepts") > 0 ? "color:#b91c1c;font-weight:600" : "" %>">
                <%= n(r, "intercepts") %></td>
        </tr>
        <% } %>
        </tbody>
    </table>
    <div class="muted" style="margin-top:8px">
        勾稽：角色账号数合计 <b><%= totalUsers %></b>，可见项目命中合计 <b><%= totalVisible %></b>，
        越权拦截合计 <b><%= totalIntercepts %></b>。
    </div>
    <% } %>
</div>

<div class="card">
    <h3>最近越权拦截</h3>
    <% if (intercepts.isEmpty()) { %>
    <div class="empty">暂无越权拦截记录。</div>
    <% } else { %>
    <table class="grid">
        <thead><tr><th>时间</th><th>用户</th><th>角色</th><th>项目</th><th>动作</th><th>说明</th></tr></thead>
        <tbody>
        <% for (Map<String, String> r : intercepts) { %>
        <tr>
            <td class="nowrap"><%= h(r.get("create_time")) %></td>
            <td><%= h(r.get("user_name")) %></td>
            <td><%= h(DataScopeUtil.roleText(r.get("role_code"))) %></td>
            <td>
                <span class="mono"><%= h(r.get("project_no")) %></span>
                <%= h(r.get("project_name")) %>
            </td>
            <td><%= h(r.get("action")) %></td>
            <td><%= h(r.get("detail")) %></td>
        </tr>
        <% } %>
        </tbody>
    </table>
    <% } %>
</div>
<%@ include file="/WEB-INF/inc/foot.jspf" %>
