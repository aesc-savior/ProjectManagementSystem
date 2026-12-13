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
    List<Map<String, String>> checks = (List<Map<String, String>>) request.getAttribute("checks");
    List<Map<String, String>> links = (List<Map<String, String>>) request.getAttribute("links");
    List<Map<String, String>> statusLogs = (List<Map<String, String>>) request.getAttribute("statusLogs");
    List<Map<String, String>> docs = (List<Map<String, String>>) request.getAttribute("docs");
    if (checks == null) checks = new ArrayList<Map<String, String>>();
    if (links == null) links = new ArrayList<Map<String, String>>();
    if (statusLogs == null) statusLogs = new ArrayList<Map<String, String>>();
    if (docs == null) docs = new ArrayList<Map<String, String>>();

    int checkTotal = request.getAttribute("checkTotal") == null ? 0
            : ((Integer) request.getAttribute("checkTotal")).intValue();
    int checkDone = request.getAttribute("checkDone") == null ? 0
            : ((Integer) request.getAttribute("checkDone")).intValue();
    String proposedDue = (String) request.getAttribute("proposedDue");
    if (proposedDue == null) proposedDue = "";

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
    boolean paused = "PAUSED".equals(vStatus);
    boolean closed = "DONE".equals(vStatus) || "CANCELED".equals(vStatus);
    String vProgress = edit ? row.get("progress") : "0";
    String vMode = edit ? row.get("progress_mode") : "MANUAL";
    if (vMode == null || vMode.isEmpty()) vMode = "MANUAL";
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
                <label>当前状态</label>
                <div style="padding:9px 12px;border:1px solid #e5e7eb;border-radius:8px;background:#f8fafc">
                    <%= taskStatusText(vStatus) %>
                </div>
            </div>
            <div class="field">
                <label>完成进度</label>
                <div style="padding:9px 12px;border:1px solid #e5e7eb;border-radius:8px;background:#f8fafc">
                    <%= h(vProgress) %>%（<%= "CHECKLIST".equals(vMode) ? "检查项自动" : "手动" %>）
                </div>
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
<div class="card">
    <h3>状态、暂停与恢复</h3>

    <div class="flex" style="gap:8px;flex-wrap:wrap;align-items:center">
        <form method="post" action="<%= ctx %>/task?action=status&id=<%= id %>">
            <select name="status">
                <option value="TODO" <%= "TODO".equals(vStatus) ? "selected" : "" %>>待开始</option>
                <option value="DOING" <%= "DOING".equals(vStatus) ? "selected" : "" %>>进行中</option>
                <option value="DONE" <%= "DONE".equals(vStatus) ? "selected" : "" %>>已完成</option>
                <option value="CANCELED" <%= "CANCELED".equals(vStatus) ? "selected" : "" %>>已取消</option>
            </select>
            <input name="reason" placeholder="变更原因（取消必填）" style="width:220px">
            <button class="btn btn-primary" type="submit">更新状态</button>
        </form>

        <% if (!paused && !closed) { %>
        <form method="post" action="<%= ctx %>/task?action=pause&id=<%= id %>">
            <input name="reason" required placeholder="暂停原因（必填）" style="width:220px">
            <button class="btn" type="submit">暂停任务</button>
        </form>
        <% } %>

        <% if (paused) { %>
        <form method="post" action="<%= ctx %>/task?action=resume&id=<%= id %>">
            <input type="date" name="newDue" value="<%= h(proposedDue) %>">
            <input name="reason" placeholder="恢复说明" style="width:180px">
            <button class="btn btn-primary" type="submit">恢复任务</button>
        </form>
        <span class="muted">默认按暂停天数顺延，可手动改日期</span>
        <% } %>

        <% if (!closed) { %>
        <a class="btn" href="<%= ctx %>/approval?action=applyForm&taskId=<%= id %>">申请延期</a>
        <% } %>
    </div>

    <% if (paused) { %>
    <div class="alert" style="margin-top:10px">
        暂停原因：<%= h(row.get("pause_reason")) %>；
        暂停时间：<%= h(row.get("pause_time")) %>
    </div>
    <% } %>
</div>
<% } %>
<% if (edit) { %>
<div class="card" id="checks">
    <h3>检查项
        <span class="muted"><%= checkDone %>/<%= checkTotal %></span>
    </h3>

    <% for (Map<String, String> c : checks) { %>
    <div class="flex" style="gap:8px;align-items:center;padding:6px 0;border-bottom:1px solid #f1f5f9">
        <form method="post" action="<%= ctx %>/task?action=checkToggle&id=<%= id %>" style="margin:0">
            <input type="hidden" name="checkId" value="<%= c.get("id") %>">
            <label style="display:flex;gap:6px;align-items:center;margin:0">
                <input type="checkbox" name="checked" value="1"
                       onchange="this.form.submit()"
                    <%= "1".equals(c.get("done_flag")) ? "checked" : "" %>>
                <span style="<%= "1".equals(c.get("done_flag")) ? "text-decoration:line-through;color:#94a3b8" : "" %>">
                    <%= h(c.get("item")) %>
                </span>
            </label>
        </form>

        <form method="post" action="<%= ctx %>/task?action=checkDelete&id=<%= id %>" style="margin:0">
            <input type="hidden" name="checkId" value="<%= c.get("id") %>">
            <button class="btn btn-sm btn-danger" type="submit"
                    onclick="return confirm('删除这个检查项？')">删除</button>
        </form>
    </div>
    <% } %>

    <% if (checks.isEmpty()) { %>
    <div class="empty">暂无检查项，添加后勾选可自动计算进度</div>
    <% } %>

    <form method="post" action="<%= ctx %>/task?action=checkAdd&id=<%= id %>"
          class="flex" style="gap:8px;margin-top:10px">
        <input name="item" required maxlength="255"
               placeholder="新增检查项，例如：完成接口联调" style="flex:1">
        <button class="btn btn-primary" type="submit">添加</button>
    </form>
</div>
<% } %>
<% if (edit) { %>
<div class="card">
    <h3>关联文档 / 附件 / 风险 / 问题</h3>

    <form method="post" action="<%= ctx %>/task?action=linkAdd&id=<%= id %>"
          enctype="multipart/form-data" class="form-grid">
        <div class="field">
            <label>类型</label>
            <select name="linkType">
                <option value="DOC">项目文档</option>
                <option value="ATTACHMENT">上传附件</option>
                <option value="RISK">风险</option>
                <option value="ISSUE">问题</option>
            </select>
        </div>
        <div class="field">
            <label>选择文档（类型=文档时）</label>
            <select name="refId">
                <option value="">不选</option>
                <% for (Map<String, String> d : docs) { %>
                <option value="<%= d.get("id") %>"><%= h(d.get("name")) %></option>
                <% } %>
            </select>
        </div>
        <div class="field">
            <label>标题</label>
            <input name="title" maxlength="255" placeholder="风险/问题标题；选文档可留空">
        </div>
        <div class="field">
            <label>上传附件</label>
            <input type="file" name="file">
        </div>
        <div class="field full">
            <label>备注</label>
            <input name="remark" maxlength="500" placeholder="可选">
        </div>
        <div class="field full">
            <button class="btn btn-primary" type="submit">添加关联</button>
        </div>
    </form>

    <% for (Map<String, String> l : links) { %>
    <div class="flex" style="gap:8px;align-items:center;padding:8px 0;border-bottom:1px solid #f1f5f9">
        <b><%= h(l.get("title")) %></b>
        <span class="badge"><%= h(l.get("link_type")) %></span>
        <span class="muted"><%= h(l.get("remark")) %></span>
        <% if ("ATTACHMENT".equals(l.get("link_type"))) { %>
        <a class="btn btn-sm" href="<%= ctx %>/attachment?action=taskLink&id=<%= l.get("id") %>">下载</a>
        <% } else if ("DOC".equals(l.get("link_type"))) { %>
        <a class="btn btn-sm" href="<%= ctx %>/doc?action=download&id=<%= l.get("ref_id") %>">打开</a>
        <% } %>
        <form method="post" action="<%= ctx %>/task?action=linkDelete&id=<%= id %>" style="margin:0">
            <input type="hidden" name="linkId" value="<%= l.get("id") %>">
            <button class="btn btn-sm btn-danger" type="submit"
                    onclick="return confirm('删除这个关联？')">删除</button>
        </form>
    </div>
    <% } %>

    <% if (links.isEmpty()) { %>
    <div class="empty"></div>
    <% } %>
</div>
<% } %>
<% if (edit) { %>
<div class="card">
    <h3>状态 / 进度变更记录</h3>
    <% for (Map<String, String> log : statusLogs) { %>
    <div style="padding:8px 0;border-bottom:1px solid #f1f5f9">
        <span class="muted"><%= h(log.get("create_time")) %></span>
        <b><%= h(log.get("operator_name")) %></b>
        <span><%= h(log.get("action")) %></span>
        <span><%= h(log.get("from_status")) %> → <%= h(log.get("to_status")) %></span>
        <span><%= h(log.get("progress")) %>%</span>
        <span class="muted"><%= h(log.get("reason")) %></span>
    </div>
    <% } %>
    <% if (statusLogs.isEmpty()) { %>
    <div class="empty"></div>
    <% } %>
</div>
<% } %>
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