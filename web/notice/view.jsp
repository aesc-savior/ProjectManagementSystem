<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,java.util.*" %>
<%
    String pageTitle = "公告详情";
    String active = "notice";
%>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%
    Map<String, String> row = (Map<String, String>) request.getAttribute("row");
    boolean canEdit = Boolean.TRUE.equals(request.getAttribute("canEdit"));
    boolean deleted = Boolean.TRUE.equals(request.getAttribute("deleted"));
    Map<String, String> push = (Map<String, String>) request.getAttribute("push");
    Object viewCountAttr = request.getAttribute("viewCount");
    long viewCount = viewCountAttr == null ? 0L : ((Number) viewCountAttr).longValue();
    Object unsignedAttr = request.getAttribute("unsignedCount");
    long unsignedCount = unsignedAttr == null ? 0L : ((Number) unsignedAttr).longValue();
    if (push == null) push = new HashMap<String, String>();
    if (row == null) {
%>
<div class="card"><div class="alert alert-error">公告不存在</div>
    <a class="btn" href="<%= ctx %>/notice?action=list">返回列表</a></div>
<% } else {
    boolean signed = !"0".equals(row.get("signed"));
    boolean expired = "EXPIRED".equals(row.get("state"));
    String scopeText = NoticeDao.scopeText(row.get("scope"), row.get("project_name"));
    String typeText = NoticeDao.typeText(row.get("notice_type"));
%>
<div class="page-title">
    <div>
        <h2><%= h(row.get("title")) %></h2>
        <div class="sub">
            <%= h(typeText) %>　·　
            <%= h(row.get("publisher")) %> 发布于 <%= h(row.get("create_time")) %>
            　·　<%= h(scopeText) %>
            　·　<%= h(NoticeDao.stateText(row.get("state"))) %>
            　·　已签收 <%= h(row.get("read_count")) %> 人
            　·　阅读 <%= viewCount %> 人
        </div>
    </div>
    <div class="flex">
        <% if (!deleted) { %>
        <a class="btn" href="<%= ctx %>/notice?action=print&id=<%= row.get("id") %>"
           target="_blank">打印</a>
        <% } %>
        <% if (canEdit && !deleted) { %>
        <a class="btn" href="<%= ctx %>/notice?action=unsigned&id=<%= row.get("id") %>">
            未签收名单<%= unsignedCount > 0 ? "（" + unsignedCount + "）" : "" %>
        </a>
        <% } %>
        <% if (canEdit) { %>
        <a class="btn" href="<%= ctx %>/notice?action=editForm&id=<%= row.get("id") %>">编辑</a>
        <form method="post" action="<%= ctx %>/notice?action=delete&id=<%= row.get("id") %>"
              style="display:inline" onsubmit="return confirm('删除后前台不再展示，管理员仍可查。确认删除？')">
            <button class="btn btn-danger" type="submit">删除</button>
        </form>
        <% } %>
        <a class="btn" href="<%= ctx %>/notice?action=list">返回列表</a>
    </div>
</div>

<% if (deleted) { %>
<div class="alert alert-error">该公告已被逻辑删除，前台不再展示，仅管理员可在这里查看。</div>
<% } else if (expired) { %>
<div class="alert alert-info">该公告已过期，首页与列表不再作为有效公告展示。</div>
<% } %>

<div class="card">
    <div><%= h(row.get("content")).replace("\n", "<br>") %></div>

    <% if (row.get("meeting_id") != null
            && !row.get("meeting_id").isEmpty()
            && !"0".equals(row.get("meeting_id"))) { %>
    <div class="hint mt">
        关联会议：
        <a href="<%= ctx %>/meeting?action=view&id=<%= row.get("meeting_id") %>">
            <%= h(row.get("meeting_topic")) %>
        </a>
    </div>
    <% } %>

    <% if (row.get("expire_time") != null && !row.get("expire_time").isEmpty()) { %>
    <div class="hint mt">有效期至：<%= h(row.get("expire_time")) %></div>
    <% } %>

    <% if (row.get("attach_name") != null && !row.get("attach_name").isEmpty()) { %>
    <div class="hint mt">
        附件：
        <a href="<%= ctx %>/notice?action=attach&id=<%= row.get("id") %>"><%= h(row.get("attach_name")) %></a>
    </div>
    <% } %>
</div>

<div class="card">
    <h3>签收</h3>
    <% if (deleted) { %>
    <div class="alert alert-info">已删除的公告不再接受签收。</div>
    <% } else if (signed) { %>
    <div class="alert alert-info">你已签收该公告。</div>
    <% } else { %>
    <form method="post" action="<%= ctx %>/notice?action=sign&id=<%= row.get("id") %>">
        <button class="btn btn-primary" type="submit">确认签收</button>
    </form>
    <% } %>
</div>

<% if (canEdit && !deleted) { %>
<div class="card">
    <h3>微信推送（小程序订阅消息）</h3>
    <div class="sub">发布时自动向范围内已绑定小程序的成员推送；未绑定的人记为失败，绑定后点“重试”即可补发。</div>
    <table class="grid" style="margin-top:10px;max-width:560px">
        <tr>
            <th style="width:110px">推送成功</th><td><%= h(push.get("SENT")) %> 人</td>
            <th style="width:110px">推送失败</th><td><%= h(push.get("FAILED")) %> 人</td>
        </tr>
        <tr>
            <th>覆盖人数</th><td><%= h(push.get("total")) %> 人</td>
            <th>失败原因</th><td>未绑定微信</td>
        </tr>
    </table>
    <form method="post" action="<%= ctx %>/notice?action=push&id=<%= row.get("id") %>" class="mt">
        <button class="btn" type="submit">重试失败推送</button>
        <span class="hint" style="margin-left:8px">只重试之前失败的人，成功数会累加到上面。</span>
    </form>
</div>
<% } %>
<% } %>
<%@ include file="/WEB-INF/inc/foot.jspf" %>
