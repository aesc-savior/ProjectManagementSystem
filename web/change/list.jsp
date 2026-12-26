<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,java.util.*" %>
<% String pageTitle = "变更管理"; String active = "change"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%
    List<Map<String, String>> rows = (List<Map<String, String>>) request.getAttribute("rows");
    if (rows == null) rows = new ArrayList<Map<String, String>>();
    List<Map<String, String>> projects = (List<Map<String, String>>) request.getAttribute("projects");
    if (projects == null) projects = new ArrayList<Map<String, String>>();
    String myUid = (String) session.getAttribute("uid");
    if (myUid == null) myUid = "";

    long total = request.getAttribute("total") == null ? rows.size() : (Long) request.getAttribute("total");
    int pageNo = request.getAttribute("page") == null ? 1 : (Integer) request.getAttribute("page");
    int pages = request.getAttribute("pages") == null ? 1 : (Integer) request.getAttribute("pages");
    String fProjectId = (String) request.getAttribute("fProjectId");
    String fType = (String) request.getAttribute("fType");
    String fStatus = (String) request.getAttribute("fStatus");
    if (fProjectId == null) fProjectId = "";
    if (fType == null) fType = "";
    if (fStatus == null) fStatus = "";

    boolean filtered = !fProjectId.isEmpty() || !fType.isEmpty() || !fStatus.isEmpty();
    String qs = "&projectId=" + java.net.URLEncoder.encode(fProjectId, "UTF-8")
            + "&changeType=" + java.net.URLEncoder.encode(fType, "UTF-8")
            + "&status=" + java.net.URLEncoder.encode(fStatus, "UTF-8");
%>
<div class="page-title">
    <div>
        <h2>变更管理</h2>
        <div class="sub">
            共 <b><%= total %></b> 条变更申请<%= filtered ? "（当前为筛选结果）" : "" %>，第 <%= pageNo %> / <%= pages %> 页；
            仅未提交的草稿可以修改范围/影响评估或删除，已提交的不可删除。
        </div>
    </div>
    <div class="flex">
        <a class="btn" href="<%= ctx %>/home/index.jsp">返回首页</a>
        <a class="btn" href="<%= ctx %>/change?action=export<%= qs %>">导出</a>
        <a class="btn" href="<%= ctx %>/change?action=stat">统计</a>
        <% if (!isViewer) { %>
        <a class="btn" href="<%= ctx %>/change?action=importForm">导入</a>
        <a class="btn btn-primary" href="<%= ctx %>/change?action=addForm">+ 新增变更申请</a>
        <% } %>
    </div>
</div>

<div class="card">
    <form class="filters" method="get" action="<%= ctx %>/change">
        <input type="hidden" name="action" value="list">
        <div class="field">
            <label>所属项目</label>
            <select name="projectId">
                <option value="">全部项目</option>
                <% for (Map<String, String> p : projects) { %>
                <option value="<%= h(p.get("id")) %>" <%= p.get("id").equals(fProjectId) ? "selected" : "" %>><%= h(p.get("project_no")) %> <%= h(p.get("name")) %></option>
                <% } %>
            </select>
        </div>
        <div class="field">
            <label>变更类型</label>
            <select name="changeType">
                <option value="">全部类型</option>
                <% for (String[] t : ChangeDao.TYPES) { %>
                <option value="<%= t[0] %>" <%= t[0].equals(fType) ? "selected" : "" %>><%= h(t[1]) %></option>
                <% } %>
            </select>
        </div>
        <div class="field">
            <label>审批状态</label>
            <select name="status">
                <option value="">全部状态</option>
                <% for (String[] s : ChangeDao.STATUS_OPTIONS) { %>
                <option value="<%= s[0] %>" <%= s[0].equals(fStatus) ? "selected" : "" %>><%= h(s[1]) %></option>
                <% } %>
            </select>
        </div>
        <div class="field">
            <label>&nbsp;</label>
            <button class="btn btn-primary" type="submit">查询</button>
        </div>
        <div class="field">
            <label>&nbsp;</label>
            <a class="btn" href="<%= ctx %>/change?action=list">重置</a>
        </div>
    </form>
</div>

<div class="card">
    <% if (rows.isEmpty()) { %>
    <div class="empty">
        <% if (filtered) { %>
        没有符合当前筛选条件的变更申请，可调整项目/类型/状态后重新查询，或点击「重置」查看全部。
        <% } else { %>
        还没有变更申请。点击右上角「新增变更申请」发起第一条变更。
        <% } %>
    </div>
    <% } else { %>
    <table class="grid">
        <thead>
        <tr>
            <th>变更编号</th>
            <th>变更标题</th>
            <th>所属项目</th>
            <th>类型</th>
            <th>状态</th>
            <th>申请人</th>
            <th>创建时间</th>
            <th>操作</th>
        </tr>
        </thead>
        <tbody>
        <%
            for (Map<String, String> r : rows) {
                boolean canEditRow = isPm || myUid.equals(r.get("applicant_id"));
                boolean draft = "DRAFT".equals(r.get("status"));
                long refs = 0;
                try { refs = Long.parseLong(r.get("ref_count")); } catch (Exception ignore) {}
        %>
        <tr>
            <td><%= h(r.get("change_no")) %></td>
            <td><a href="<%= ctx %>/change?action=view&id=<%= h(r.get("id")) %>"><%= h(r.get("title")) %></a></td>
            <td><%= h(r.get("project_name")) %></td>
            <td><%= h(ChangeDao.typeText(r.get("change_type"))) %></td>
            <td>
                <span class="<%= ChangeDao.statusBadge(r.get("status")) %>"><%= h(ChangeDao.statusText(r.get("status"))) %></span>
                <% if (refs > 0) { %><span class="badge badge-disabled" title="已被其他单据引用，草稿不可删除">引用 <%= refs %></span><% } %>
            </td>
            <td><%= h(r.get("applicant_name")) %></td>
            <td><%= h(r.get("create_time")) %></td>
            <td class="ops">
                <a class="btn btn-sm" href="<%= ctx %>/change?action=view&id=<%= h(r.get("id")) %>">查看</a>
                <a class="btn btn-sm" href="<%= ctx %>/change?action=print&id=<%= h(r.get("id")) %>" target="_blank">打印</a>
                <% if (draft && canEditRow) { %>
                <a class="btn btn-sm" href="<%= ctx %>/change?action=editForm&id=<%= h(r.get("id")) %>">编辑</a>
                <% } %>
                <% if (draft && canEditRow) { %>
                <form method="post" action="<%= ctx %>/change?action=delete" style="display:inline"
                      onsubmit="return confirm('确认删除该变更草稿？只有未提交且未被引用的草稿可以删除。')">
                    <input type="hidden" name="id" value="<%= h(r.get("id")) %>">
                    <button class="btn btn-sm btn-danger" type="submit">删除</button>
                </form>
                <% } %>
            </td>
        </tr>
        <% } %>
        </tbody>
    </table>
    <div class="pager">
        <span class="info">第 <%= pageNo %> / <%= pages %> 页，共 <%= total %> 条</span>
        <% if (pageNo > 1) { %><a href="<%= ctx %>/change?action=list&page=<%= pageNo - 1 %><%= qs %>">上一页</a><% } %>
        <% if (pageNo < pages) { %><a href="<%= ctx %>/change?action=list&page=<%= pageNo + 1 %><%= qs %>">下一页</a><% } %>
    </div>
    <% } %>
</div>
<%@ include file="/WEB-INF/inc/foot.jspf" %>
