<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,pm.util.*,java.util.*" %>
<% String pageTitle = "登录明细"; String active = "security"; %>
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
    String secTab = "logins";
    List<Map<String, String>> rows = (List<Map<String, String>>) request.getAttribute("rows");
    if (rows == null) rows = new ArrayList<Map<String, String>>();
    long total = request.getAttribute("total") == null ? 0L : ((Number) request.getAttribute("total")).longValue();
    int pageNo = request.getAttribute("page") == null ? 1 : ((Number) request.getAttribute("page")).intValue();
    int pages = request.getAttribute("pages") == null ? 1 : ((Number) request.getAttribute("pages")).intValue();
    String fAccount = (String) request.getAttribute("fAccount");
    String fResult = (String) request.getAttribute("fResult");
    String fRemote = (String) request.getAttribute("fRemote");
    String fFrom = (String) request.getAttribute("fFrom");
    String fTo = (String) request.getAttribute("fTo");
    String fKeyword = (String) request.getAttribute("fKeyword");
    if (fAccount == null) fAccount = "";
    if (fResult == null) fResult = "";
    if (fRemote == null) fRemote = "";
    if (fFrom == null) fFrom = "";
    if (fTo == null) fTo = "";
    if (fKeyword == null) fKeyword = "";
    String qs = "&fAccount=" + q(fAccount) + "&fResult=" + q(fResult) + "&fRemote=" + q(fRemote)
            + "&from=" + q(fFrom) + "&to=" + q(fTo) + "&keyword=" + q(fKeyword);
%>
<div class="page-title">
    <div>
        <h2>登录明细</h2>
        <div class="sub">共 <b><%= total %></b> 条登录尝试；成功与失败都记录设备、IP、地点、失败原因与会话。</div>
    </div>
    <div class="flex">
        <a class="btn" href="<%= ctx %>/security?action=stats&from=<%= q(fFrom) %>&to=<%= q(fTo) %>">登录统计</a>
        <a class="btn" href="<%= ctx %>/security?action=policy">安全策略</a>
    </div>
</div>
<%@ include file="/WEB-INF/security/tabs.jspf" %>

<div class="card">
    <form class="filters" method="get" action="<%= ctx %>/security">
        <input type="hidden" name="action" value="logins">
        <div class="field" style="width:160px">
            <label>账号 / 姓名</label>
            <input type="text" name="fAccount" value="<%= h(fAccount) %>">
        </div>
        <div class="field" style="width:120px">
            <label>结果</label>
            <select name="fResult">
                <option value="">全部</option>
                <option value="SUCCESS" <%= "SUCCESS".equals(fResult) ? "selected" : "" %>>成功</option>
                <option value="FAILED" <%= "FAILED".equals(fResult) ? "selected" : "" %>>失败</option>
            </select>
        </div>
        <div class="field" style="width:120px">
            <label>异地登录</label>
            <select name="fRemote">
                <option value="">全部</option>
                <option value="1" <%= "1".equals(fRemote) ? "selected" : "" %>>是</option>
                <option value="0" <%= "0".equals(fRemote) ? "selected" : "" %>>否</option>
            </select>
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
            <label>关键词（IP / 地点 / 设备 / 失败原因）</label>
            <input type="text" name="keyword" value="<%= h(fKeyword) %>">
        </div>
        <div class="field" style="width:100px">
            <label>&nbsp;</label>
            <button class="btn btn-primary" type="submit">查询</button>
        </div>
        <div class="field" style="width:80px">
            <label>&nbsp;</label>
            <a class="btn" href="<%= ctx %>/security?action=logins">重置</a>
        </div>
    </form>
</div>

<div class="card">
    <% if (rows.isEmpty()) { %>
    <div class="empty">没有符合条件的登录记录。</div>
    <% } else { %>
    <table class="grid">
        <thead>
        <tr>
            <th>登录时间</th><th>账号</th><th>姓名</th><th>结果</th><th>失败原因</th>
            <th>IP</th><th>地点</th><th>设备</th><th>异地</th><th>退出时间</th><th>操作</th>
        </tr>
        </thead>
        <tbody>
        <% for (Map<String, String> r : rows) {
            boolean failed = "FAILED".equals(r.get("result"));
            boolean remote = "1".equals(r.get("remote_login"));
            String logout = r.get("logout_time");
            if (logout == null) logout = "";
        %>
        <tr>
            <td class="nowrap"><%= h(r.get("login_time")) %></td>
            <td class="mono"><%= h(r.get("login_id")) %></td>
            <td><%= h(r.get("user_name")) %></td>
            <td><span class="<%= failed ? "badge badge-rejected" : "badge badge-approved" %>">
                <%= failed ? "失败" : "成功" %></span></td>
            <td><%= h(r.get("fail_reason")) %></td>
            <td class="mono"><%= h(r.get("login_ip")) %></td>
            <td><%= h(r.get("location")) %></td>
            <td><%= h(r.get("device")) %></td>
            <td><span class="<%= remote ? "badge badge-pending" : "badge badge-archived" %>">
                <%= remote ? "是" : "否" %></span></td>
            <td class="nowrap"><%= failed ? "—" : (logout.isEmpty() ? "未注销" : h(logout)) %></td>
            <td class="ops">
                <a class="btn btn-sm" href="<%= ctx %>/security?action=loginDetail&id=<%= h(r.get("id")) %>">详情</a>
            </td>
        </tr>
        <% } %>
        </tbody>
    </table>
    <div class="pager">
        <span class="info">第 <%= pageNo %> / <%= Math.max(pages, 1) %> 页，共 <%= total %> 条</span>
        <% if (pageNo > 1) { %>
        <a href="<%= ctx %>/security?action=logins&page=<%= pageNo - 1 %><%= qs %>">上一页</a>
        <% } %>
        <% if (pageNo < pages) { %>
        <a href="<%= ctx %>/security?action=logins&page=<%= pageNo + 1 %><%= qs %>">下一页</a>
        <% } %>
    </div>
    <% } %>
</div>
<%@ include file="/WEB-INF/inc/foot.jspf" %>
