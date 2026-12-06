<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,java.util.*" %>
<% String pageTitle = "任务编辑"; String active = "task"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%
    Map<String, String> row = (Map<String, String>) request.getAttribute("row");
    List<Map<String, String>> projects = (List<Map<String, String>>) request.getAttribute("projects");
    List<Map<String, String>> candidates = (List<Map<String, String>>) request.getAttribute("candidates");
    List<Map<String, String>> members = (List<Map<String, String>>) request.getAttribute("members");
    List<Map<String, String>> skills = (List<Map<String, String>>) request.getAttribute("skills");
    List<Map<String, String>> parents = (List<Map<String, String>>) request.getAttribute("parents");
    List<Map<String, String>> comments = (List<Map<String, String>>) request.getAttribute("comments");
    List<Map<String, String>> mentionUsers = (List<Map<String, String>>) request.getAttribute("mentionUsers");
    if (mentionUsers == null) mentionUsers = new ArrayList<Map<String, String>>();
    if (comments == null) comments = new ArrayList<Map<String, String>>();
    if (projects == null) projects = new ArrayList<Map<String, String>>();
    if (candidates == null) candidates = new ArrayList<Map<String, String>>();
    if (members == null) members = new ArrayList<Map<String, String>>();
    if (skills == null) skills = new ArrayList<Map<String, String>>();
    if (parents == null) parents = new ArrayList<Map<String, String>>();

    boolean canComment = Boolean.TRUE.equals(request.getAttribute("canComment"));
    boolean edit = row != null;
    String id = edit ? row.get("id") : "";
    String vProject = edit ? row.get("project_id") : (String) request.getAttribute("projectId");
    if (vProject == null || vProject.isEmpty()) vProject = projects.isEmpty() ? "" : projects.get(0).get("id");
    String vParent = edit ? row.get("parent_id") : "0";
    String vTitle = edit ? row.get("title") : "";
    String vDesc = edit ? row.get("description") : "";
    String vAssignee = edit ? row.get("assignee_id") : "";
    String vPrio = edit ? row.get("priority") : "MID";
    String vStatus = edit ? row.get("status") : "TODO";
    String vProgress = edit ? row.get("progress") : "0";
    String vStart = edit ? row.get("start_date") : "";
    String vDue = edit ? row.get("due_date") : "";
    String vEstimate = edit ? row.get("estimate_hours") : "0";
    String vActual = edit ? row.get("actual_hours") : "0";
    String vReqRole = edit ? row.get("required_role") : "";
    String vReqSkill = edit ? row.get("required_skill") : "";

    boolean canManage = Boolean.TRUE.equals(request.getAttribute("canManage"));
    boolean canEditContent = Boolean.TRUE.equals(request.getAttribute("canEditContent"));
    boolean canProgress = Boolean.TRUE.equals(request.getAttribute("canProgress"));

    Set<String> selectedMembers = new HashSet<String>();
    StringBuilder memberNames = new StringBuilder();
    for (Map<String, String> m : members) {
        selectedMembers.add(m.get("user_id"));
        if (memberNames.length() > 0) memberNames.append("、");
        memberNames.append(m.get("user_name"));
    }
    String vProjectName = "";
    for (Map<String, String> p : projects) if (p.get("id").equals(vProject)) vProjectName = p.get("name");
    String vParentTitle = "无（顶层任务）";
    for (Map<String, String> p : parents) if (p.get("id").equals(vParent)) vParentTitle = p.get("title");
    String vAssigneeName = "未分配";
    for (Map<String, String> c : candidates) if (c.get("id").equals(vAssignee)) vAssigneeName = c.get("user_name");
    String ro = canEditContent ? "" : "disabled";
%>
<div class="page-title">
    <div>
        <h2><%= edit ? "编辑任务" : "新建任务" %></h2>
        <div class="sub">负责人、参与人、所需角色/技能用于任务分配；父任务进度按子任务平均自动汇总。</div>
    </div>
    <a class="btn" href="<%= ctx %>/task?action=list">返回列表</a>
</div>

<div class="card">
    <form method="post" action="<%= ctx %>/task?action=save">
        <input type="hidden" name="id" value="<%= h(id) %>">
        <div class="form-grid">
            <div class="field">
                <label>所属项目 *</label>
                <% if (canManage) { %>
                <select name="projectId">
                    <% for (Map<String, String> p : projects) { %>
                    <option value="<%= p.get("id") %>" <%= p.get("id").equals(vProject) ? "selected" : "" %>><%= h(p.get("name")) %></option>
                    <% } %>
                </select>
                <% } else { %>
                <div class="readonly"><%= h(vProjectName) %></div>
                <% } %>
            </div>
            <div class="field">
                <label>父任务（WBS）</label>
                <% if (canManage) { %>
                <select name="parentId">
                    <option value="0">无（顶层任务）</option>
                    <% for (Map<String, String> p : parents) { %>
                    <option value="<%= p.get("id") %>" <%= p.get("id").equals(vParent) ? "selected" : "" %>><%= h(p.get("title")) %></option>
                    <% } %>
                </select>
                <% } else { %>
                <div class="readonly"><%= h(vParentTitle) %></div>
                <% } %>
            </div>
            <div class="field full">
                <label>任务标题 *</label>
                <input type="text" name="title" value="<%= h(vTitle) %>" maxlength="200"
                       placeholder="例如：首页视觉设计" <%= ro %>>
            </div>
            <div class="field">
                <label>负责人 *</label>
                <% if (canManage) { %>
                <select name="assigneeId">
                    <option value="">请选择</option>
                    <% for (Map<String, String> u : candidates) { %>
                    <option value="<%= u.get("id") %>" <%= u.get("id").equals(vAssignee) ? "selected" : "" %>>
                        <%= h(u.get("user_name")) %>（<%= h(u.get("role_code")) %>，在手 <%= h(u.get("load_hours")) %>h）
                    </option>
                    <% } %>
                </select>
                <% } else { %>
                <div class="readonly"><%= h(vAssigneeName) %></div>
                <% } %>
            </div>
            <div class="field">
                <label>优先级</label>
                <select name="priority" <%= ro %>>
                    <option value="HIGH" <%= "HIGH".equals(vPrio) ? "selected" : "" %>>高</option>
                    <option value="MID" <%= "MID".equals(vPrio) ? "selected" : "" %>>中</option>
                    <option value="LOW" <%= "LOW".equals(vPrio) ? "selected" : "" %>>低</option>
                </select>
            </div>
            <div class="field">
                <label>状态</label>
                <select name="status" <%= ro %>>
                    <option value="TODO" <%= "TODO".equals(vStatus) ? "selected" : "" %>>待开始</option>
                    <option value="DOING" <%= "DOING".equals(vStatus) ? "selected" : "" %>>进行中</option>
                    <option value="PAUSED" <%= "PAUSED".equals(vStatus) ? "selected" : "" %>>暂停</option>
                    <option value="DONE" <%= "DONE".equals(vStatus) ? "selected" : "" %>>已完成</option>
                    <option value="CANCELED" <%= "CANCELED".equals(vStatus) ? "selected" : "" %>>已取消</option>
                </select>
            </div>
            <div class="field">
                <label>完成百分比</label>
                <input type="number" name="progress" min="0" max="100" value="<%= h(vProgress) %>" <%= ro %>>
            </div>
            <div class="field">
                <label>开始日期</label>
                <input type="date" name="startDate" value="<%= h(vStart) %>" <%= ro %>>
            </div>
            <div class="field">
                <label>截止日期</label>
                <input type="date" name="dueDate" value="<%= h(vDue) %>" <%= ro %>>
            </div>
            <div class="field">
                <label>预估工作量（小时）</label>
                <input type="number" step="0.5" min="0" name="estimateHours" value="<%= h(vEstimate) %>" <%= ro %>>
            </div>
            <div class="field">
                <label>实际工时（小时）</label>
                <input type="number" step="0.5" min="0" name="actualHours" value="<%= h(vActual) %>" <%= ro %>>
            </div>
            <div class="field">
                <label>所需角色</label>
                <% if (canManage) { %>
                <select name="requiredRole">
                    <option value="">不限</option>
                    <option value="MANAGER" <%= "MANAGER".equals(vReqRole) ? "selected" : "" %>>项目经理</option>
                    <option value="MEMBER" <%= "MEMBER".equals(vReqRole) ? "selected" : "" %>>成员</option>
                </select>
                <% } else { %>
                <div class="readonly"><%= h(vReqRole.isEmpty() ? "不限" : vReqRole) %></div>
                <% } %>
            </div>
            <div class="field">
                <label>所需技能</label>
                <% if (canManage) { %>
                <input type="text" name="requiredSkill" list="skillList"
                       value="<%= h(vReqSkill) %>" maxlength="50" placeholder="例如：Java">
                <datalist id="skillList">
                    <% for (Map<String, String> s : skills) { %>
                    <option value="<%= h(s.get("skill_name")) %>"></option>
                    <% } %>
                </datalist>
                <% } else { %>
                <div class="readonly"><%= h(vReqSkill.isEmpty() ? "不限" : vReqSkill) %></div>
                <% } %>
            </div>
            <div class="field full">
                <label>参与人（可多选）</label>
                <% if (canManage) { %>
                <select name="memberIds" multiple size="6">
                    <% for (Map<String, String> u : candidates) { %>
                    <option value="<%= u.get("id") %>" <%= selectedMembers.contains(u.get("id")) ? "selected" : "" %>>
                        <%= h(u.get("user_name")) %>（<%= h(u.get("role_code")) %>，在手 <%= h(u.get("load_hours")) %>h）
                    </option>
                    <% } %>
                </select>
                <div class="hint">负责人会自动加入；只能选项目成员。</div>
                <% } else { %>
                <div class="readonly"><%= h(memberNames.length() == 0 ? "无" : memberNames.toString()) %></div>
                <% } %>
            </div>
            <div class="field full">
                <label>任务描述</label>
                <textarea name="description" placeholder="工作内容、验收标准、依赖说明" <%= ro %>><%= h(vDesc) %></textarea>
            </div>
        </div>
        <div class="mt flex">
            <% if (canEditContent) { %>
            <button class="btn btn-primary" type="submit">保存</button>
            <% } %>
            <a class="btn" href="<%= ctx %>/task?action=list">取消</a>
            <% if (edit && canManage) { %>
            <a class="btn" href="<%= ctx %>/task?action=assignForm&id=<%= id %>">智能分配</a>
            <% } %>
            <% if (edit && canManage) { %>
            <a class="btn" href="<%= ctx %>/task?action=deps&projectId=<%= vProject %>&taskId=<%= id %>">依赖关系</a>
            <% } %>
            <% if (edit && canProgress) { %>
            <a class="btn" href="<%= ctx %>/task?action=progressForm&id=<%= id %>">更新进度</a>
            <% } %>
        </div>
    </form>
</div>
<% if (edit) { %>
<div class="card" id="comments">
    <h3>讨论与回复</h3>

    <% if (comments.isEmpty()) { %>
    <div class="empty"></div>
    <% } %>

    <% for (Map<String, String> c : comments) { %>
    <div class="comment" style="padding:10px 0;border-bottom:1px solid #eee">
        <div>
            <b><%= h(c.get("user_name")) %></b>
            <span class="hint"><%= h(c.get("create_time")) %></span>
            <% if (!c.get("mention_names").isEmpty()) { %>
            <span class="hint">@<%= h(c.get("mention_names")) %></span>
            <% } %>
        </div>

        <% if (!c.get("parent_user").isEmpty()) { %>
        <div class="hint">回复 @<%= h(c.get("parent_user")) %>：<%= h(c.get("parent_content")) %></div>
        <% } %>

        <div class="mt"><%= h(c.get("content")).replace("\n", "<br>") %></div>

        <% if (!c.get("attach_name").isEmpty()) { %>
        <div class="hint">
            附件：
            <a href="<%= ctx %>/attachment?action=taskComment&id=<%= c.get("id") %>">
                <%= h(c.get("attach_name")) %>
            </a>
        </div>
        <% } %>

        <% if (canComment) { %>
        <button type="button" class="btn btn-sm" data-id="<%= c.get("id") %>"
                data-name="<%= h(c.get("user_name")) %>" onclick="replyTo(this)">回复</button>
        <% } %>
    </div>
    <% } %>

    <% if (canComment) { %>
    <form method="post" class="mt" enctype="multipart/form-data"
          action="<%= ctx %>/task?action=comment&id=<%= id %>">
        <input type="hidden" name="parentId" id="parentId" value="0">
        <div class="hint" id="replyHint"></div>

        <div class="field full">
            <label>评论内容</label>
            <textarea name="content" id="commentContent" rows="3" maxlength="2000"
                      placeholder="输入评论；可以点上面某条评论的“回复”，也可以 @ 人"></textarea>
        </div>

        <div class="form-grid">
            <div class="field">
                <label>@ 提及（可多选）</label>
                <select name="mentionIds" multiple size="5">
                    <% for (Map<String, String> u : mentionUsers) { %>
                    <option value="<%= u.get("id") %>"><%= h(u.get("user_name")) %></option>
                    <% } %>
                </select>
            </div>
            <div class="field">
                <label>附件（截图 / 文档）</label>
                <input type="file" name="file"
                       accept="image/*,.pdf,.doc,.docx,.xls,.xlsx,.txt,.zip">
                <div class="hint">单个文件不超过 20MB。</div>
            </div>
        </div>

        <button class="btn btn-primary" type="submit">发表评论</button>
    </form>
    <% } %>
</div>

<script>
    function replyTo(btn) {
        document.getElementById('parentId').value = btn.dataset.id;
        document.getElementById('replyHint').textContent = '回复 @' + btn.dataset.name;
        document.getElementById('commentContent').focus();
    }
</script>
<% } %>
<%@ include file="/WEB-INF/inc/foot.jspf" %>