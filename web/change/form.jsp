<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,java.util.*" %>
<% String pageTitle = "变更管理"; String active = "change"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%
    String mode = (String) request.getAttribute("mode");
    boolean edit = "edit".equals(mode);

    String error = (String) request.getAttribute("error");
    Map<String, String> row = (Map<String, String>) request.getAttribute("row");
    Map<String, String> form = (Map<String, String>) request.getAttribute("form");
    List<Map<String, String>> projects = (List<Map<String, String>>) request.getAttribute("projects");
    if (projects == null) projects = new ArrayList<Map<String, String>>();

    String vProjectId = "";
    String vTitle = "";
    String vType = "SCOPE";
    String vReason = "";
    String vScope = "";
    String vImpact = "";
    if (edit && row != null) {
        vProjectId = row.get("project_id");
        vTitle = row.get("title");
        vType = row.get("change_type");
        vReason = row.get("reason");
        vScope = row.get("scope_desc");
        vImpact = row.get("impact");
        if (request.getAttribute("formScope") != null) vScope = (String) request.getAttribute("formScope");
        if (request.getAttribute("formImpact") != null) vImpact = (String) request.getAttribute("formImpact");
    } else if (form != null) {
        vProjectId = form.get("projectId") == null ? "" : form.get("projectId");
        vTitle = form.get("title") == null ? "" : form.get("title");
        vType = form.get("changeType") == null || form.get("changeType").isEmpty() ? "SCOPE" : form.get("changeType");
        vReason = form.get("reason") == null ? "" : form.get("reason");
        vScope = form.get("scopeDesc") == null ? "" : form.get("scopeDesc");
        vImpact = form.get("impact") == null ? "" : form.get("impact");
    }
%>
<div class="page-title">
    <div>
        <h2><%= edit ? "修改范围与影响评估" : "新增变更申请" %></h2>
        <div class="sub">
            <%= edit
                    ? "仅白名单字段（变更范围说明、影响评估）可改；保存后自动写入操作留痕。"
                    : "带 * 为必填项；保存后生成变更编号，初始状态为「草稿」，可在草稿阶段修改范围与影响评估。" %>
        </div>
    </div>
    <a class="btn" href="<%= ctx %>/change?action=list">返回变更列表</a>
</div>

<% if (error != null && !error.trim().isEmpty()) { %>
<div class="alert alert-error"><%= h(error) %></div>
<% } %>

<div class="card">
    <% if (edit) { %>
    <form method="post" action="<%= ctx %>/change?action=update">
        <input type="hidden" name="id" value="<%= h(row.get("id")) %>">
        <div class="alert alert-info">
            可改字段白名单：<b>变更范围说明</b>、<b>影响评估</b>。标题、类型、申请原因等其他字段已锁定，前端不提交、后端也不接收。
        </div>
        <div class="form-grid">
            <div class="field">
                <label>变更编号</label>
                <input type="text" value="<%= h(row.get("change_no")) %>" disabled>
            </div>
            <div class="field">
                <label>所属项目</label>
                <input type="text" value="<%= h(row.get("project_no")) %> <%= h(row.get("project_name")) %>" disabled>
            </div>
            <div class="field full">
                <label>变更标题（锁定）</label>
                <input type="text" value="<%= h(vTitle) %>" disabled>
            </div>
            <div class="field">
                <label>变更类型（锁定）</label>
                <input type="text" value="<%= h(ChangeDao.typeText(vType)) %>" disabled>
            </div>
            <div class="field">
                <label>当前状态</label>
                <input type="text" value="<%= h(ChangeDao.statusText(row.get("status"))) %>" disabled>
            </div>
            <div class="field full">
                <label>申请原因（锁定）</label>
                <textarea rows="2" disabled><%= h(vReason) %></textarea>
            </div>
            <div class="field full">
                <label>变更范围说明（可改，最多 1000 字）</label>
                <textarea name="scopeDesc" rows="4" maxlength="1000" placeholder="说明本次变更涉及的范围、边界调整"><%= h(vScope) %></textarea>
            </div>
            <div class="field full">
                <label>影响评估（可改，最多 1000 字）</label>
                <textarea name="impact" rows="4" maxlength="1000" placeholder="说明对进度、成本、资源、质量等的影响"><%= h(vImpact) %></textarea>
            </div>
        </div>
        <div style="margin-top:16px">
            <button class="btn btn-primary" type="submit">保存修改</button>
            <a class="btn" href="<%= ctx %>/change?action=view&id=<%= h(row.get("id")) %>">取消</a>
        </div>
    </form>
    <% } else { %>
    <form method="post" action="<%= ctx %>/change?action=create">
        <div class="form-grid">
            <div class="field">
                <label>所属项目 *</label>
                <select name="projectId" required>
                    <option value="">请选择项目</option>
                    <% for (Map<String, String> p : projects) { %>
                    <option value="<%= h(p.get("id")) %>" <%= p.get("id").equals(vProjectId) ? "selected" : "" %>>
                        <%= h(p.get("project_no")) %> <%= h(p.get("name")) %>
                    </option>
                    <% } %>
                </select>
            </div>
            <div class="field">
                <label>变更类型 *</label>
                <select name="changeType" required>
                    <% for (String[] t : ChangeDao.TYPES) { %>
                    <option value="<%= t[0] %>" <%= t[0].equals(vType) ? "selected" : "" %>><%= t[1] %></option>
                    <% } %>
                </select>
            </div>
            <div class="field full">
                <label>变更标题 *</label>
                <input type="text" name="title" value="<%= h(vTitle) %>" maxlength="200" required
                       placeholder="例如：官网首页改版范围增加移动端适配">
            </div>
            <div class="field full">
                <label>申请原因 *</label>
                <textarea name="reason" rows="3" maxlength="500" required
                          placeholder="说明为什么需要变更，例如客户新需求、工期压缩、范围调整等"><%= h(vReason) %></textarea>
            </div>
            <div class="field full">
                <label>变更范围说明</label>
                <textarea name="scopeDesc" rows="3" maxlength="1000"
                          placeholder="可先留空，保存草稿后在「修改范围与影响评估」中补充"><%= h(vScope) %></textarea>
                <span class="hint">可选。保存后可对「变更范围说明」「影响评估」两项继续修改并留痕。</span>
            </div>
            <div class="field full">
                <label>影响评估</label>
                <textarea name="impact" rows="3" maxlength="1000"
                          placeholder="说明对进度、成本、资源、质量等的影响"><%= h(vImpact) %></textarea>
            </div>
        </div>
        <div style="margin-top:16px">
            <button class="btn btn-primary" type="submit">保存为草稿</button>
            <a class="btn" href="<%= ctx %>/change?action=list">取消</a>
        </div>
    </form>
    <% } %>
</div>
<%@ include file="/WEB-INF/inc/foot.jspf" %>
