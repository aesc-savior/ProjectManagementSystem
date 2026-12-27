<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,pm.util.*,java.util.*" %>
<% String pageTitle = "数据权限规则"; String active = "datascope"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%!
    private String datePart(String s) {
        return s == null || s.length() < 10 ? "" : s.substring(0, 10);
    }
%>
<%
    String dsTab = "list";
    Map<String, String> rule = (Map<String, String>) request.getAttribute("rule");
    boolean edit = Boolean.TRUE.equals(request.getAttribute("edit"));
    List<Map<String, String>> projects = (List<Map<String, String>>) request.getAttribute("projects");
    if (projects == null) projects = new ArrayList<Map<String, String>>();
    String role = edit ? rule.get("role_code") : "MEMBER";
    String dim = edit ? rule.get("dim_type") : "DEPT";
    String value = edit ? rule.get("dim_value") : "";
    if (value == null) value = "";
    String start = edit ? datePart(rule.get("effect_start")) : "";
    String end = edit ? datePart(rule.get("effect_end")) : "";
    String remark = edit ? rule.get("remark") : "";
    if (remark == null) remark = "";
    Set<String> visible = new HashSet<String>();
    Set<String> masked = new HashSet<String>();
    if (edit) {
        String vf = rule.get("visible_fields");
        String mf = rule.get("masked_fields");
        if (vf != null && !vf.isEmpty()) visible.addAll(Arrays.asList(vf.split(",")));
        if (mf != null && !mf.isEmpty()) masked.addAll(Arrays.asList(mf.split(",")));
    }
%>
<div class="page-title">
    <div>
        <h2><%= edit ? "编辑数据权限规则" : "新增数据权限规则" %></h2>
        <div class="sub">
            <%= edit ? "角色与维度不可修改；可改范围值、生效时段、可见/脱敏字段与备注，保存后记录改前/改后。" 
                     : "同一角色同一维度只能有一条规则；多个生效规则取并集。" %>
        </div>
    </div>
    <a class="btn" href="<%= ctx %>/datascope?action=list">返回规则列表</a>
</div>
<%@ include file="/WEB-INF/datascope/tabs.jspf" %>

<div class="card">
    <form method="post" action="<%= ctx %>/datascope?action=<%= edit ? "update" : "create" %>">
        <% if (edit) { %>
        <input type="hidden" name="id" value="<%= h(rule.get("id")) %>">
        <% } %>
        <div class="form-grid">
            <div class="field">
                <label>角色 *</label>
                <% if (edit) { %>
                <input type="text" value="<%= h(DataScopeUtil.roleText(role)) %>" readonly>
                <% } else { %>
                <select name="roleCode">
                    <option value="ADMIN" <%= "ADMIN".equals(role) ? "selected" : "" %>>系统管理员</option>
                    <option value="PM" <%= "PM".equals(role) ? "selected" : "" %>>项目经理</option>
                    <option value="MEMBER" <%= "MEMBER".equals(role) ? "selected" : "" %>>项目成员</option>
                    <option value="VIEWER" <%= "VIEWER".equals(role) ? "selected" : "" %>>查看者</option>
                </select>
                <% } %>
            </div>
            <div class="field">
                <label>维度 *</label>
                <% if (edit) { %>
                <input type="text" value="<%= h(DataScopeUtil.dimText(dim)) %>" readonly>
                <% } else { %>
                <select name="dimType">
                    <option value="DEPT" <%= "DEPT".equals(dim) ? "selected" : "" %>>部门</option>
                    <option value="REGION" <%= "REGION".equals(dim) ? "selected" : "" %>>区域</option>
                    <option value="SELF" <%= "SELF".equals(dim) ? "selected" : "" %>>本人</option>
                    <option value="CUSTOM" <%= "CUSTOM".equals(dim) ? "selected" : "" %>>自定义项目</option>
                </select>
                <% } %>
            </div>
            <div class="field full">
                <label>授权范围 *</label>
                <input type="text" name="dimValue" value="<%= h(value) %>"
                       placeholder="部门/区域填名称，多个用逗号分隔；本人可留空；自定义填项目编号或项目ID，多个用逗号分隔">
                <span class="muted">
                    当前项目：
                    <% for (int i = 0; i < projects.size(); i++) {
                        Map<String, String> p = projects.get(i);
                        if (i > 0) { %>、<% } %><%= h(p.get("project_no")) %>（<%= h(p.get("name")) %>）<% } %>
                </span>
            </div>
            <div class="field">
                <label>生效开始（留空=立即）</label>
                <input type="date" name="effectStart" value="<%= h(start) %>">
            </div>
            <div class="field">
                <label>生效结束（留空=长期）</label>
                <input type="date" name="effectEnd" value="<%= h(end) %>">
            </div>
            <div class="field">
                <label>可见字段（可多选；不选=全部字段可见）</label>
                <select name="visibleFields" multiple size="9">
                    <% for (String f : DataScopeUtil.FIELDS) { %>
                    <option value="<%= f %>" <%= visible.contains(f) ? "selected" : "" %>><%= h(DataScopeUtil.fieldText(f)) %></option>
                    <% } %>
                </select>
            </div>
            <div class="field">
                <label>脱敏字段（可多选；须同时出现在可见字段中）</label>
                <select name="maskedFields" multiple size="9">
                    <% for (String f : DataScopeUtil.FIELDS) { %>
                    <option value="<%= f %>" <%= masked.contains(f) ? "selected" : "" %>><%= h(DataScopeUtil.fieldText(f)) %></option>
                    <% } %>
                </select>
                <span class="muted">可见字段留空但选了脱敏字段时，系统按“全部字段可见、但所选字段脱敏”处理。</span>
            </div>
            <div class="field full">
                <label>备注</label>
                <input type="text" name="remark" value="<%= h(remark) %>" maxlength="500">
            </div>
        </div>
        <div class="mt flex">
            <button class="btn btn-primary" type="submit">保存规则</button>
            <a class="btn" href="<%= ctx %>/datascope?action=list">取消</a>
        </div>
    </form>
</div>
<%@ include file="/WEB-INF/inc/foot.jspf" %>
