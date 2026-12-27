<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,pm.util.*,java.util.*" %>
<% String pageTitle = "项目区域"; String active = "datascope"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%
    String dsTab = "regions";
    List<Map<String, String>> projects = (List<Map<String, String>>) request.getAttribute("projects");
    if (projects == null) projects = new ArrayList<Map<String, String>>();
    String fKeyword = (String) request.getAttribute("fKeyword");
    if (fKeyword == null) fKeyword = "";
%>
<div class="page-title">
    <div>
        <h2>项目区域</h2>
        <div class="sub">
            “区域”维度按项目上的 region_name 过滤；未设置区域的项目不会命中区域规则。区域值建议与规则的授权范围保持一致。
        </div>
    </div>
    <div class="flex">
        <a class="btn" href="<%= ctx %>/datascope?action=list">返回规则列表</a>
    </div>
</div>
<%@ include file="/WEB-INF/datascope/tabs.jspf" %>

<div class="card">
    <form class="filters" method="get" action="<%= ctx %>/datascope">
        <input type="hidden" name="action" value="regions">
        <div class="field grow">
            <label>筛选项目（名称 / 编号 / 部门）</label>
            <input type="text" name="keyword" value="<%= h(fKeyword) %>">
        </div>
        <div class="field" style="width:100px">
            <label>&nbsp;</label>
            <button class="btn btn-primary" type="submit">查询</button>
        </div>
    </form>
</div>

<div class="card">
    <% if (projects.isEmpty()) { %>
    <div class="empty">没有符合条件的项目。</div>
    <% } else { %>
    <table class="grid">
        <thead><tr><th>项目编号</th><th>项目名称</th><th>所属部门</th><th style="width:340px">所属区域</th></tr></thead>
        <tbody>
        <% for (Map<String, String> p : projects) { %>
        <tr>
            <td class="mono"><%= h(p.get("project_no")) %></td>
            <td><%= h(p.get("name")) %></td>
            <td><%= h(p.get("dept_name")) %></td>
            <td>
                <form method="post" action="<%= ctx %>/datascope?action=saveRegion"
                      style="display:flex;gap:6px;align-items:center">
                    <input type="hidden" name="id" value="<%= h(p.get("id")) %>">
                    <input type="hidden" name="keyword" value="<%= h(fKeyword) %>">
                    <input type="text" name="regionName" value="<%= h(p.get("region_name")) %>"
                           placeholder="例如：华东" maxlength="64" style="width:190px">
                    <button class="btn btn-sm" type="submit">保存</button>
                </form>
            </td>
        </tr>
        <% } %>
        </tbody>
    </table>
    <% } %>
</div>
<%@ include file="/WEB-INF/inc/foot.jspf" %>
