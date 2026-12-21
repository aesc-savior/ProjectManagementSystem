<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,java.util.*" %>
<% String pageTitle = "操作日志"; String active = "log"; %>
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
    List<Map<String, String>> rows = (List<Map<String, String>>) request.getAttribute("rows");
    if (rows == null) rows = new ArrayList<Map<String, String>>();
    long total = request.getAttribute("total") == null ? 0 : (Long) request.getAttribute("total");
    int pageNo = request.getAttribute("page") == null ? 1 : (Integer) request.getAttribute("page");
    int pages = request.getAttribute("pages") == null ? 1 : (Integer) request.getAttribute("pages");
    String fAction = (String) request.getAttribute("fAction");
    String fResult = (String) request.getAttribute("fResult");
    String fUser = (String) request.getAttribute("fUser");
    String fKeyword = (String) request.getAttribute("fKeyword");
    String fFrom = (String) request.getAttribute("fFrom");
    String fTo = (String) request.getAttribute("fTo");
    if (fAction == null) fAction = "";
    if (fResult == null) fResult = "";
    if (fUser == null) fUser = "";
    if (fKeyword == null) fKeyword = "";
    if (fFrom == null) fFrom = "";
    if (fTo == null) fTo = "";
    String qs = "&fAction=" + q(fAction) + "&fResult=" + q(fResult) + "&fUser=" + q(fUser)
            + "&keyword=" + q(fKeyword) + "&from=" + q(fFrom) + "&to=" + q(fTo);
%>
<div class="page-title">
    <div>
        <h2>操作日志</h2>
        <div class="sub">共 <b><%= total %></b> 条；登录（含失败）、增删改、审批、上传下载、支付、导出、导入都会留痕。</div>
    </div>
    <div class="flex">
        <a class="btn" href="<%= ctx %>/log?action=export<%= qs %>">导出 Excel</a>
        <a class="btn" href="<%= ctx %>/log?action=print<%= qs %>" target="_blank">打印</a>
        <a class="btn" href="<%= ctx %>/log?action=stat&from=<%= q(fFrom) %>&to=<%= q(fTo) %>&fUser=<%= q(fUser) %>">统计</a>
    </div>
</div>

<div class="card">
    <form class="filters" method="get" action="<%= ctx %>/log">
        <input type="hidden" name="action" value="list">
        <div class="field" style="width:150px">
            <label>动作</label>
            <select name="fAction">
                <option value="">全部</option>
                <option value="LOGIN" <%= "LOGIN".equals(fAction) ? "selected" : "" %>>登录</option>
                <option value="LOGIN_FAIL" <%= "LOGIN_FAIL".equals(fAction) ? "selected" : "" %>>登录失败</option>
                <option value="LOGOUT" <%= "LOGOUT".equals(fAction) ? "selected" : "" %>>退出</option>
                <option value="ADD" <%= "ADD".equals(fAction) ? "selected" : "" %>>新增</option>
                <option value="UPDATE" <%= "UPDATE".equals(fAction) ? "selected" : "" %>>修改</option>
                <option value="DELETE" <%= "DELETE".equals(fAction) ? "selected" : "" %>>删除</option>
                <option value="ARCHIVE" <%= "ARCHIVE".equals(fAction) ? "selected" : "" %>>归档</option>
                <option value="SUBMIT" <%= "SUBMIT".equals(fAction) ? "selected" : "" %>>提交</option>
                <option value="APPROVE" <%= "APPROVE".equals(fAction) ? "selected" : "" %>>审批</option>
                <option value="UPLOAD" <%= "UPLOAD".equals(fAction) ? "selected" : "" %>>上传</option>
                <option value="DOWNLOAD" <%= "DOWNLOAD".equals(fAction) ? "selected" : "" %>>下载</option>
                <option value="PAY" <%= "PAY".equals(fAction) ? "selected" : "" %>>支付</option>
                <option value="EXPORT" <%= "EXPORT".equals(fAction) ? "selected" : "" %>>导出</option>
                <option value="IMPORT" <%= "IMPORT".equals(fAction) ? "selected" : "" %>>导入</option>
            </select>
        </div>
        <div class="field" style="width:110px">
            <label>结果</label>
            <select name="fResult">
                <option value="">全部</option>
                <option value="SUCCESS" <%= "SUCCESS".equals(fResult) ? "selected" : "" %>>成功</option>
                <option value="FAILED" <%= "FAILED".equals(fResult) ? "selected" : "" %>>失败</option>
            </select>
        </div>
        <div class="field" style="width:140px">
            <label>操作人</label>
            <input type="text" name="fUser" value="<%= h(fUser) %>" placeholder="姓名">
        </div>
        <div class="field" style="width:150px">
            <label>开始日期</label>
            <input type="date" name="from" value="<%= h(fFrom) %>">
        </div>
        <div class="field" style="width:150px">
            <label>结束日期</label>
            <input type="date" name="to" value="<%= h(fTo) %>">
        </div>
        <div class="field grow">
            <label>关键词（操作人 / 对象 / 说明）</label>
            <input type="text" name="keyword" value="<%= h(fKeyword) %>">
        </div>
        <div class="field" style="width:100px">
            <label>&nbsp;</label>
            <button class="btn btn-primary" type="submit">查询</button>
        </div>
        <div class="field" style="width:80px">
            <label>&nbsp;</label>
            <a class="btn" href="<%= ctx %>/log?action=list">重置</a>
        </div>
    </form>
</div>

<div class="card">
    <% if (rows.isEmpty()) { %>
    <div class="empty">没有日志记录。</div>
    <% } else { %>
    <table class="grid">
        <thead><tr><th>时间</th><th>操作人</th><th>动作</th><th>结果</th><th>对象</th><th>说明</th><th>IP</th></tr></thead>
        <tbody>
        <% for (Map<String, String> r : rows) {
            boolean failed = "FAILED".equals(r.get("result"));
        %>
        <tr>
            <td class="nowrap"><%= h(r.get("create_time")) %></td>
            <td><%= h(r.get("user_name")) %></td>
            <td><%= h(LogDao.actionText(r.get("action"))) %></td>
            <td><span class="<%= failed ? "badge badge-rejected" : "badge badge-approved" %>">
                <%= failed ? "失败" : "成功" %></span></td>
            <td class="mono"><%= h(r.get("target")) %></td>
            <td><%= h(r.get("detail")) %></td>
            <td><%= h(r.get("ip")) %></td>
        </tr>
        <% } %>
        </tbody>
    </table>
    <div class="pager">
        <span class="info">第 <%= pageNo %> / <%= Math.max(pages, 1) %> 页，共 <%= total %> 条</span>
        <% if (pageNo > 1) { %>
        <a href="<%= ctx %>/log?action=list&page=<%= pageNo - 1 %><%= qs %>">上一页</a>
        <% } %>
        <% if (pageNo < pages) { %>
        <a href="<%= ctx %>/log?action=list&page=<%= pageNo + 1 %><%= qs %>">下一页</a>
        <% } %>
    </div>
    <% } %>
</div>
<%@ include file="/WEB-INF/inc/foot.jspf" %>
