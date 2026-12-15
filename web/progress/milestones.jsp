<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,java.util.*" %>
<% String pageTitle = "里程碑"; String active = "progress"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%
    List<Map<String, String>> rows = (List<Map<String, String>>) request.getAttribute("rows");
    if (rows == null) rows = new ArrayList<Map<String, String>>();
    List<Map<String, String>> projects =
            (List<Map<String, String>>) request.getAttribute("projects");
    if (projects == null) projects = new ArrayList<Map<String, String>>();
    String projectId = (String) request.getAttribute("projectId");
    if (projectId == null) projectId = "";
    Map<String, String> project = (Map<String, String>) request.getAttribute("project");
    String empty = (String) request.getAttribute("empty");
    String fStatus = (String) request.getAttribute("fStatus");
    String fKeyword = (String) request.getAttribute("fKeyword");
    if (fStatus == null) fStatus = "";
    if (fKeyword == null) fKeyword = "";
    boolean canManage = Boolean.TRUE.equals(request.getAttribute("canManage"));
%>

<div class="page-title">
    <div>
        <h2>里程碑</h2>
        <div class="sub">
            <% if (project != null) { %>
            <%= h(project.get("name")) %>：项目节点、验收标准与完成状态。
            <% } else { %>
            选择项目查看里程碑。
            <% } %>
        </div>
    </div>
    <div class="flex">
        <a class="btn" href="<%= ctx %>/progress?action=overview&projectId=<%= h(projectId) %>">进度总览</a>
        <a class="btn btn-primary" href="<%= ctx %>/progress?action=milestones&projectId=<%= h(projectId) %>">里程碑</a>
        <a class="btn" href="<%= ctx %>/progress?action=worklogs&projectId=<%= h(projectId) %>">工时统计</a>
    </div>
</div>

<div class="card">
    <form class="filters" method="get" action="<%= ctx %>/progress">
        <input type="hidden" name="action" value="milestones">
        <div class="field grow">
            <label>项目</label>
            <select name="projectId" onchange="this.form.submit()">
                <% for (Map<String, String> p : projects) { %>
                <option value="<%= p.get("id") %>" <%= p.get("id").equals(projectId) ? "selected" : "" %>>
                    <%= h(p.get("name")) %>
                </option>
                <% } %>
            </select>
        </div>
        <div class="field">
            <label>状态</label>
            <select name="status">
                <option value="">全部</option>
                <option value="PENDING" <%= "PENDING".equals(fStatus) ? "selected" : "" %>>待达成</option>
                <option value="REACHED" <%= "REACHED".equals(fStatus) ? "selected" : "" %>>已达成</option>
                <option value="MISSED" <%= "MISSED".equals(fStatus) ? "selected" : "" %>>未达成</option>
            </select>
        </div>
        <div class="field grow">
            <label>关键词</label>
            <input type="text" name="keyword" value="<%= h(fKeyword) %>" placeholder="名称 / 描述 / 验收标准">
        </div>
        <div class="field">
            <label>&nbsp;</label>
            <div class="flex">
                <button class="btn btn-primary" type="submit">查询</button>
                <a class="btn" href="<%= ctx %>/progress?action=milestones&projectId=<%= h(projectId) %>">重置</a>
            </div>
        </div>
    </form>
</div>

<% if (empty != null) { %>
<div class="card"><div class="empty"><%= h(empty) %></div></div>
<% } else { %>

<div class="card">
    <div class="flex" style="margin-bottom:12px">
        <% if (canManage && Db.isId(projectId)) { %>
        <a class="btn btn-primary"
           href="<%= ctx %>/progress?action=milestoneForm&projectId=<%= h(projectId) %>">+ 新建里程碑</a>
        <% } %>
        <span class="hint">共 <%= ((Long) request.getAttribute("total")) %> 个里程碑</span>
    </div>

    <% if (rows.isEmpty()) { %>
    <div class="empty">暂无里程碑。</div>
    <% } else { %>
    <table class="grid">
        <thead>
        <tr>
            <th>里程碑</th><th>负责人</th><th>计划完成</th><th>状态</th>
            <th>预警</th><th>验收标准</th><th>操作</th>
        </tr>
        </thead>
        <tbody>
        <% for (Map<String, String> r : rows) {
            String id = r.get("id");
            String status = r.get("status");
            String badge = "REACHED".equals(status)
                    ? "badge badge-archived"
                    : ("MISSED".equals(status) ? "badge badge-rejected" : "badge badge-pending");

            int daysLeft = 0;
            boolean hasDays = false;
            try {
                daysLeft = Integer.parseInt(r.get("days_left"));
                hasDays = true;
            } catch (Exception ignore) {
            }
            int warnDays = 3;
            try {
                warnDays = Integer.parseInt(r.get("warn_days"));
            } catch (Exception ignore) {
            }
            String warn = "-";
            if ("PENDING".equals(status) && hasDays) {
                if (daysLeft < 0) {
                    warn = "<span style=\"color:#c0392b\">已逾期 " + (-daysLeft) + " 天</span>";
                } else if (daysLeft <= warnDays) {
                    warn = "<span style=\"color:#b7791f\">还有 " + daysLeft + " 天</span>";
                }
            }
        %>
        <tr>
            <td>
                <a href="<%= ctx %>/progress?action=milestoneForm&id=<%= id %>"><%= h(r.get("name")) %></a>
                <div class="hint"><%= h(r.get("description")) %></div>
            </td>
            <td><%= h(r.get("owner_name")) %></td>
            <td class="nowrap"><%= h(r.get("due_date")) %></td>
            <td>
                <span class="<%= badge %>"><%= MilestoneDao.statusText(status) %></span>
                <% if (!r.get("actual_date").isEmpty()) { %>
                <div class="hint">实际：<%= h(r.get("actual_date")) %></div>
                <% } %>
            </td>
            <td><%= warn %></td>
            <td><%= h(r.get("acceptance")) %></td>
            <td class="ops">
                <% if (canManage) { %>
                <a class="btn btn-sm" href="<%= ctx %>/progress?action=milestoneForm&id=<%= id %>">编辑</a>
                <% if ("PENDING".equals(status)) { %>
                <form method="post" action="<%= ctx %>/progress" style="display:inline"
                      onsubmit="return confirm('确认将该里程碑标记为已达成？')">
                    <input type="hidden" name="action" value="reachMilestone">
                    <input type="hidden" name="id" value="<%= id %>">
                    <button class="btn btn-sm" type="submit">达成</button>
                </form>
                <% } %>
                <form method="post" action="<%= ctx %>/progress" style="display:inline"
                      onsubmit="return confirm('确认删除该里程碑？')">
                    <input type="hidden" name="action" value="deleteMilestone">
                    <input type="hidden" name="id" value="<%= id %>">
                    <button class="btn btn-sm" type="submit">删除</button>
                </form>
                <% } %>
            </td>
        </tr>
        <% } %>
        </tbody>
    </table>
    <% } %>
</div>
<% } %>

<%@ include file="/WEB-INF/inc/foot.jspf" %>