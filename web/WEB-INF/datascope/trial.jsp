<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,pm.util.*,java.util.*" %>
<% String pageTitle = "可见数据试算"; String active = "datascope"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%
    String dsTab = "trial";
    List<Map<String, String>> users = (List<Map<String, String>>) request.getAttribute("users");
    if (users == null) users = new ArrayList<Map<String, String>>();
    Map<String, String> user = (Map<String, String>) request.getAttribute("user");
    List<Map<String, String>> rules = (List<Map<String, String>>) request.getAttribute("rules");
    if (rules == null) rules = new ArrayList<Map<String, String>>();
    Map<String, String> fieldPolicy = (Map<String, String>) request.getAttribute("fieldPolicy");
    if (fieldPolicy == null) fieldPolicy = new LinkedHashMap<String, String>();
    List<Map<String, String>> projects = (List<Map<String, String>>) request.getAttribute("projects");
    if (projects == null) projects = new ArrayList<Map<String, String>>();
    String fUserId = (String) request.getAttribute("fUserId");
    if (fUserId == null) fUserId = "";
    String error = (String) request.getAttribute("error");
    if (error == null) error = "";
    String hitCount = (String) request.getAttribute("hitCount");
    boolean hasActiveRule = Boolean.TRUE.equals(request.getAttribute("hasActiveRule"));
%>
<div class="page-title">
    <div>
        <h2>可见数据试算</h2>
        <div class="sub">选择一个用户，查看其最终可见项目（行级规则命中多少条）以及各字段的可见/脱敏状态。</div>
    </div>
    <div class="flex">
        <a class="btn" href="<%= ctx %>/datascope?action=stats">角色统计</a>
    </div>
</div>
<%@ include file="/WEB-INF/datascope/tabs.jspf" %>

<% if (!error.isEmpty()) { %>
<div class="alert alert-error"><%= h(error) %></div>
<% } %>

<div class="card">
    <form class="filters" method="get" action="<%= ctx %>/datascope">
        <input type="hidden" name="action" value="trial">
        <div class="field grow">
            <label>选择用户</label>
            <select name="userId">
                <option value="">请选择用户</option>
                <% for (Map<String, String> u : users) { %>
                <option value="<%= h(u.get("id")) %>" <%= h(u.get("id")).equals(fUserId) ? "selected" : "" %>>
                    <%= h(u.get("user_name")) %>（<%= h(u.get("login_id")) %>，<%= h(DataScopeUtil.roleText(u.get("role_code"))) %>，<%= h(u.get("dept_name")) %>）
                </option>
                <% } %>
            </select>
        </div>
        <div class="field" style="width:100px">
            <label>&nbsp;</label>
            <button class="btn btn-primary" type="submit">开始试算</button>
        </div>
    </form>
</div>

<% if (user != null) { %>
<div class="stats">
    <div class="stat"><div class="label">最终可见项目</div><div class="value"><%= h(hitCount) %></div></div>
    <div class="stat"><div class="label">用户</div><div class="value" style="font-size:18px"><%= h(user.get("user_name")) %></div>
        <div class="hint"><%= h(user.get("login_id")) %></div></div>
    <div class="stat"><div class="label">角色 / 部门</div><div class="value" style="font-size:16px">
        <%= h(DataScopeUtil.roleText(user.get("role_code"))) %></div>
        <div class="hint"><%= h(user.get("dept_name")) %></div></div>
    <div class="stat"><div class="label">生效规则</div><div class="value"><%= hasActiveRule ? "有" : "无" %></div>
        <div class="hint"><%= rules.isEmpty() ? "沿用旧口径" : (hasActiveRule ? "按规则并集" : "有规则但均未生效") %></div></div>
</div>

<div class="card">
    <h3>命中的规则</h3>
    <% if (rules.isEmpty()) { %>
    <div class="empty">该角色尚未配置数据权限规则，行级过滤沿用旧口径（管理员看全部，其他角色看负责人/成员项目）。</div>
    <% } else { %>
    <table class="grid">
        <thead><tr><th>维度</th><th>授权范围</th><th>生效时段</th><th>可见字段</th><th>脱敏字段</th><th>状态</th></tr></thead>
        <tbody>
        <% for (Map<String, String> r : rules) {
            String start = r.get("effect_start") == null ? "" : r.get("effect_start");
            String end = r.get("effect_end") == null ? "" : r.get("effect_end");
            String vt = r.get("visible_field_text");
            String mt = r.get("masked_field_text");
        %>
        <tr>
            <td><%= h(DataScopeUtil.dimText(r.get("dim_type"))) %></td>
            <td><%= h(r.get("value_text")) %></td>
            <td class="nowrap"><%= start.isEmpty() ? "不限" : h(start) %><br>~ <%= end.isEmpty() ? "不限" : h(end) %></td>
            <td><%= vt == null || vt.isEmpty() ? "全部字段" : h(vt) %></td>
            <td><%= mt == null || mt.isEmpty() ? "无" : h(mt) %></td>
            <td><span class="<%= "生效中".equals(r.get("status")) ? "badge badge-approved" : "badge badge-disabled" %>">
                <%= h(r.get("status")) %></span></td>
        </tr>
        <% } %>
        </tbody>
    </table>
    <% } %>
</div>

<div class="card">
    <h3>字段可见性</h3>
    <div class="sub" style="margin-bottom:12px">受限字段在下方试算表中按“不可见”或“脱敏”显示；未列出的字段按可见处理。</div>
    <table class="grid">
        <thead><tr><th>字段</th><th>最终策略</th></tr></thead>
        <tbody>
        <% for (String f : DataScopeUtil.FIELDS) {
            String p = fieldPolicy.get(f);
            if (p == null) p = "VISIBLE";
        %>
        <tr>
            <td><%= h(DataScopeUtil.fieldText(f)) %> <span class="muted mono"><%= f %></span></td>
            <td><span class="<%= "VISIBLE".equals(p) ? "badge badge-approved"
                    : ("MASK".equals(p) ? "badge badge-pending" : "badge badge-disabled") %>">
                <%= "VISIBLE".equals(p) ? "可见" : ("MASK".equals(p) ? "脱敏" : "隐藏") %></span></td>
        </tr>
        <% } %>
        </tbody>
    </table>
</div>

<div class="card">
    <h3>最终可见项目明细</h3>
    <div class="sub" style="margin-bottom:12px">
        命中 <b><%= h(hitCount) %></b> 条；明细最多展示前 500 条。当前页面字段值已按字段策略处理。
    </div>
    <% if (projects.isEmpty()) { %>
    <div class="empty">该用户当前没有任何可见项目。</div>
    <% } else { %>
    <table class="grid">
        <thead>
        <tr>
            <th>ID</th><th>编号</th><th>名称</th><th>类型</th><th>优先级</th><th>状态</th>
            <th>开始</th><th>结束</th><th>负责人</th><th>预算</th><th>部门</th><th>区域</th>
            <th>描述</th><th>进度</th>
        </tr>
        </thead>
        <tbody>
        <% for (Map<String, String> p : projects) { %>
        <tr>
            <td><%= h(p.get("id")) %></td>
            <td class="mono"><%= h(p.get("project_no")) %></td>
            <td><%= h(p.get("name")) %></td>
            <td><%= h(ProjectDao.typeText(p.get("project_type"))) %></td>
            <td><%= h(ProjectDao.priorityText(p.get("priority"))) %></td>
            <td><%= h(ProjectDao.statusText(p.get("status"))) %></td>
            <td class="nowrap"><%= h(p.get("start_date")) %></td>
            <td class="nowrap"><%= h(p.get("end_date")) %></td>
            <td><%= h(p.get("owner_name")) %></td>
            <td><%= h(p.get("budget")) %></td>
            <td><%= h(p.get("dept_name")) %></td>
            <td><%= h(p.get("region_name")) %></td>
            <td><%= h(p.get("description")) %></td>
            <td><%= h(p.get("progress")) %></td>
        </tr>
        <% } %>
        </tbody>
    </table>
    <% } %>
</div>
<% } %>
<%@ include file="/WEB-INF/inc/foot.jspf" %>
