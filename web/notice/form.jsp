<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,java.util.*" %>
<%
    Map<String, String> row = (Map<String, String>) request.getAttribute("row");
    boolean edit = row != null;
    String pageTitle = edit ? "编辑公告" : "发布公告";
    String active = "notice";
%>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%
    List<Map<String, String>> projects = (List<Map<String, String>>) request.getAttribute("projects");
    if (projects == null) projects = new ArrayList<Map<String, String>>();
    List<Map<String, String>> users =
            (List<Map<String, String>>) request.getAttribute("users");
    if (users == null) users = new ArrayList<Map<String, String>>();
    List<Map<String, String>> meetings =
            (List<Map<String, String>>) request.getAttribute("meetings");
    if (meetings == null) meetings = new ArrayList<Map<String, String>>();
    List<Map<String, String>> recipients =
            (List<Map<String, String>>) request.getAttribute("recipients");
    if (recipients == null) recipients = new ArrayList<Map<String, String>>();

    String fTitle = edit ? row.get("title") : "";
    String fType = edit ? row.get("notice_type") : "NORMAL";
    String fScope = edit ? row.get("scope") : "ALL";
    String fProjectId = edit ? row.get("project_id") : "0";
    String fMeetingId = edit ? row.get("meeting_id") : "0";
    String fContent = edit ? row.get("content") : "";
    String fExpire = "";
    if (edit && row.get("expire_time") != null && row.get("expire_time").length() >= 16) {
        fExpire = row.get("expire_time").substring(0, 16).replace(' ', 'T');
    }
    Set<String> recipientIds = new HashSet<String>();
    for (Map<String, String> u : recipients) {
        recipientIds.add(u.get("id"));
    }
%>
<div class="page-title">
    <div>
        <h2><%= edit ? "编辑公告" : "发布公告" %></h2>
        <div class="sub">全员公告对所有人生效；项目公告只对项目成员可见。</div>
    </div>
    <a class="btn" href="<%= ctx %>/notice?action=list">返回列表</a>
</div>

<% if (edit) { %>
<div class="alert alert-info">修改只更新标题、正文与可见范围，已签收记录会保留，不会被清空。</div>
<% } %>

<div class="card">
    <form method="post" action="<%= ctx %>/notice?action=<%= edit ? "update" : "save" %>"
          enctype="multipart/form-data">
        <% if (edit) { %>
        <input type="hidden" name="id" value="<%= row.get("id") %>">
        <% } %>
        <div class="form-grid">
            <div class="field full">
                <label>公告标题 *</label>
                <input type="text" name="title" maxlength="200" value="<%= h(fTitle) %>"
                       placeholder="例如：11 月项目例会通知">
            </div>
            <div class="field">
                <label>公告类型</label>
                <select name="noticeType">
                    <option value="NORMAL" <%= "NORMAL".equals(fType) ? "selected" : "" %>>项目通知</option>
                    <option value="MEETING" <%= "MEETING".equals(fType) ? "selected" : "" %>>会议纪要</option>
                    <option value="UPDATE" <%= "UPDATE".equals(fType) ? "selected" : "" %>>重要更新</option>
                </select>
            </div>

            <div class="field">
                <label>可见范围</label>
                <select name="scope">
                    <option value="ALL" <%= "ALL".equals(fScope) ? "selected" : "" %>>全员</option>
                    <option value="PROJECT" <%= "PROJECT".equals(fScope) ? "selected" : "" %>>指定项目</option>
                    <option value="USERS" <%= "USERS".equals(fScope) ? "selected" : "" %>>指定成员</option>
                </select>
            </div>
            <div class="field">
                <label>关联会议（类型=会议纪要时选）</label>
                <select name="meetingId">
                    <option value="0">不关联</option>
                    <% for (Map<String, String> m : meetings) { %>
                    <option value="<%= m.get("id") %>"
                            <%= m.get("id").equals(fMeetingId) ? "selected" : "" %>>
                        <%= h(m.get("topic")) %>（<%= h(m.get("start_time")) %>）
                    </option>
                    <% } %>
                </select>
            </div>

            <div class="field full">
                <label>指定成员（范围=指定成员时多选）</label>
                <select name="userIds" multiple size="6">
                    <% for (Map<String, String> u : users) { %>
                    <option value="<%= u.get("id") %>"
                            <%= recipientIds.contains(u.get("id")) ? "selected" : "" %>>
                        <%= h(u.get("user_name")) %>（<%= h(u.get("dept_name")) %>）
                    </option>
                    <% } %>
                </select>
            </div>
            <div class="field">
                <label>关联项目（范围为“指定项目”时生效）</label>
                <select name="projectId">
                    <option value="0">不关联</option>
                    <% for (Map<String, String> p : projects) { %>
                    <option value="<%= p.get("id") %>"
                            <%= p.get("id").equals(fProjectId) ? "selected" : "" %>>
                        <%= h(p.get("name")) %>
                    </option>
                    <% } %>
                </select>
            </div>
            <div class="field">
                <label>有效期至</label>
                <input type="datetime-local" name="expireTime" value="<%= h(fExpire) %>">
            </div>
            <div class="field">
                <label>附件（≤10MB，可选）</label>
                <input type="file" name="attach">
                <% if (edit && row.get("attach_name") != null && !row.get("attach_name").isEmpty()) { %>
                <div class="hint" style="margin-top:6px">
                    当前附件：
                    <a href="<%= ctx %>/notice?action=attach&id=<%= row.get("id") %>"><%= h(row.get("attach_name")) %></a>
                    <label style="margin-left:10px">
                        <input type="checkbox" name="removeAttach" value="1"> 删除附件
                    </label>
                </div>
                <% } %>
            </div>
            <div class="field full">
                <label>正文 *</label>
                <textarea name="content" rows="6" placeholder="公告正文"><%= h(fContent) %></textarea>
            </div>
        </div>
        <div class="mt flex">
            <button class="btn btn-primary" type="submit"><%= edit ? "保存" : "发布" %></button>
            <a class="btn" href="<%= edit
                    ? ctx + "/notice?action=view&id=" + row.get("id")
                    : ctx + "/notice?action=list" %>">取消</a>
        </div>
    </form>
</div>
<%@ include file="/WEB-INF/inc/foot.jspf" %>
