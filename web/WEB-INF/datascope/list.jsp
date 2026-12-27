<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,pm.util.*,java.util.*" %>
<% String pageTitle = "数据权限"; String active = "datascope"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%!
    private String q(String v) {
        try {
            return java.net.URLEncoder.encode(v == null ? "" : v, "UTF-8");
        } catch (Exception e) {
            return "";
        }
    }
%>
<%
    String dsTab = "list";
    List<Map<String, String>> rules = (List<Map<String, String>>) request.getAttribute("rules");
    if (rules == null) rules = new ArrayList<Map<String, String>>();
    List<Map<String, String>> logs = (List<Map<String, String>>) request.getAttribute("logs");
    if (logs == null) logs = new ArrayList<Map<String, String>>();
    String fRole = (String) request.getAttribute("fRole");
    String fDim = (String) request.getAttribute("fDim");
    if (fRole == null) fRole = "";
    if (fDim == null) fDim = "";
%>
<div class="page-title">
    <div>
        <h2>数据权限与行级过滤</h2>
        <div class="sub">
            按“角色 × 维度”配置行级规则，过滤条件由服务端拼进项目/任务/周报/文档等查询；
            未配置规则的角色继续沿用“管理员看全部、其他角色看本人负责/参与项目”的旧口径。
        </div>
    </div>
    <div class="flex">
        <a class="btn btn-primary" href="<%= ctx %>/datascope?action=addForm">+ 新增规则</a>
        <a class="btn" href="<%= ctx %>/datascope?action=importForm">导入授权矩阵</a>
        <a class="btn" href="<%= ctx %>/datascope?action=export&fRole=<%= q(fRole) %>&fDim=<%= q(fDim) %>">导出权限清单</a>
    </div>
</div>
<%@ include file="/WEB-INF/datascope/tabs.jspf" %>

<div class="card">
    <div class="sub" style="margin-bottom:12px">
        同一角色同一维度只能有一条规则；多个生效规则之间取并集。某角色存在规则但当前均未生效时，该角色看不到任何项目。
    </div>
    <form class="filters" method="get" action="<%= ctx %>/datascope">
        <input type="hidden" name="action" value="list">
        <div class="field" style="width:160px">
            <label>角色</label>
            <select name="fRole">
                <option value="">全部</option>
                <option value="ADMIN" <%= "ADMIN".equals(fRole) ? "selected" : "" %>>系统管理员</option>
                <option value="PM" <%= "PM".equals(fRole) ? "selected" : "" %>>项目经理</option>
                <option value="MEMBER" <%= "MEMBER".equals(fRole) ? "selected" : "" %>>项目成员</option>
                <option value="VIEWER" <%= "VIEWER".equals(fRole) ? "selected" : "" %>>查看者</option>
            </select>
        </div>
        <div class="field" style="width:150px">
            <label>维度</label>
            <select name="fDim">
                <option value="">全部</option>
                <option value="DEPT" <%= "DEPT".equals(fDim) ? "selected" : "" %>>部门</option>
                <option value="REGION" <%= "REGION".equals(fDim) ? "selected" : "" %>>区域</option>
                <option value="SELF" <%= "SELF".equals(fDim) ? "selected" : "" %>>本人</option>
                <option value="CUSTOM" <%= "CUSTOM".equals(fDim) ? "selected" : "" %>>自定义项目</option>
            </select>
        </div>
        <div class="field" style="width:100px">
            <label>&nbsp;</label>
            <button class="btn btn-primary" type="submit">查询</button>
        </div>
        <div class="field" style="width:80px">
            <label>&nbsp;</label>
            <a class="btn" href="<%= ctx %>/datascope?action=list">重置</a>
        </div>
    </form>
</div>

<div class="card">
    <% if (rules.isEmpty()) { %>
    <div class="empty">还没有配置数据权限规则；当前所有角色沿用旧口径。</div>
    <% } else { %>
    <table class="grid">
        <thead>
        <tr>
            <th>角色</th><th>维度</th><th>授权范围</th><th>生效时段</th><th>可见字段</th>
            <th>脱敏字段</th><th>状态</th><th>授权人 / 时间</th><th>操作</th>
        </tr>
        </thead>
        <tbody>
        <% for (Map<String, String> r : rules) {
            String status = r.get("status");
            String start = r.get("effect_start");
            String end = r.get("effect_end");
            if (start == null) start = "";
            if (end == null) end = "";
            String vf = r.get("visible_field_text");
            String mf = r.get("masked_field_text");
        %>
        <tr>
            <td><%= h(DataScopeUtil.roleText(r.get("role_code"))) %></td>
            <td><%= h(DataScopeUtil.dimText(r.get("dim_type"))) %></td>
            <td><%= h(r.get("value_text")) %></td>
            <td class="nowrap">
                <%= start.isEmpty() ? "不限" : h(start) %><br>~ <%= end.isEmpty() ? "不限" : h(end) %>
            </td>
            <td><%= vf == null || vf.isEmpty() ? "全部字段" : h(vf) %></td>
            <td><%= mf == null || mf.isEmpty() ? "无" : h(mf) %></td>
            <td><span class="<%= "生效中".equals(status) ? "badge badge-approved"
                    : ("未生效".equals(status) ? "badge badge-pending" : "badge badge-disabled") %>">
                <%= h(status) %></span></td>
            <td><%= h(r.get("creator")) %><br><span class="muted"><%= h(r.get("create_time")) %></span></td>
            <td class="ops">
                <a class="btn btn-sm" href="<%= ctx %>/datascope?action=editForm&id=<%= h(r.get("id")) %>">编辑</a>
                <a class="btn btn-sm" target="_blank"
                   href="<%= ctx %>/datascope?action=print&id=<%= h(r.get("id")) %>">打印通知书</a>
                <form method="post" action="<%= ctx %>/datascope?action=delete&id=<%= h(r.get("id")) %>"
                      style="display:inline" onsubmit="return confirm('确认删除这条数据权限规则？')">
                    <button class="btn btn-sm btn-danger" type="submit">删除</button>
                </form>
            </td>
        </tr>
        <% } %>
        </tbody>
    </table>
    <% } %>
</div>

<div class="card">
    <h3>变更留痕</h3>
    <div class="sub" style="margin-bottom:12px">最近 50 条；新增、修改、删除与打印均留痕，修改会记录改前/改后内容。</div>
    <% if (logs.isEmpty()) { %>
    <div class="empty">暂无数据权限变更记录。</div>
    <% } else { %>
    <table class="grid">
        <thead><tr><th>时间</th><th>操作人</th><th>动作</th><th>对象</th><th>IP</th><th>改前 / 改后</th></tr></thead>
        <tbody>
        <% for (Map<String, String> lg : logs) {
            String before = lg.get("before_value");
            String after = lg.get("after_value");
            if (before == null) before = "";
            if (after == null) after = "";
        %>
        <tr>
            <td class="nowrap"><%= h(lg.get("create_time")) %></td>
            <td><%= h(lg.get("operator_name")) %></td>
            <td><%= h(DataScopeUtil.logActionText(lg.get("action"))) %></td>
            <td class="mono"><%= h(lg.get("target")) %></td>
            <td class="mono"><%= h(lg.get("ip")) %></td>
            <td>
                <details>
                    <summary style="cursor:pointer">查看</summary>
                    <div class="mono" style="white-space:pre-wrap;word-break:break-all;font-size:12px;max-width:520px">
                        <b>改前：</b><br><%= h(before) %><br><br>
                        <b>改后：</b><br><%= h(after) %>
                    </div>
                </details>
            </td>
        </tr>
        <% } %>
        </tbody>
    </table>
    <% } %>
</div>
<%@ include file="/WEB-INF/inc/foot.jspf" %>
