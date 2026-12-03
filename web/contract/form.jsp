<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="java.util.*" %>
<% String pageTitle = "登记合同"; String active = "asset"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%
    Map<String, String> row = (Map<String, String>) request.getAttribute("row");
    List<Map<String, String>> projects = (List<Map<String, String>>) request.getAttribute("projects");
    if (projects == null) projects = new ArrayList<Map<String, String>>();
    List<Map<String, String>> users = (List<Map<String, String>>) request.getAttribute("users");
    if (users == null) users = new ArrayList<Map<String, String>>();
    boolean edit = row != null;
    String id = edit ? row.get("id") : "";
    String vNo = (String) request.getAttribute("contractNo");
    if (vNo == null) vNo = edit ? row.get("contract_no") : "";
    String vName = edit ? row.get("name") : "";
    String vType = edit ? row.get("contract_type") : "PURCHASE";
    String vParty = edit ? row.get("party_b") : "";
    String vAmount = edit ? row.get("amount") : "";
    String vSign = edit ? row.get("sign_date") : "";
    String vStart = edit ? row.get("start_date") : "";
    String vEnd = edit ? row.get("end_date") : "";
    String vProject = edit ? row.get("project_id") : "0";
    String vOwner = edit ? row.get("owner_id") : "";
    String vStatus = edit ? row.get("status") : "ACTIVE";
    String vFile = edit ? row.get("file_name") : "";
    String vRemark = edit ? row.get("remark") : "";
%>
<div class="page-title">
    <div>
        <h2><%= edit ? "编辑合同" : "登记合同" %></h2>
        <div class="sub">编号唯一；付款计划合计不得超过合同金额；到期前 30 天自动进入提醒清单。</div>
    </div>
    <a class="btn" href="<%= ctx %>/contract?action=list">返回台账</a>
</div>

<div class="card">
    <form method="post" action="<%= ctx %>/contract?action=save">
        <input type="hidden" name="id" value="<%= h(id) %>">
        <div class="form-grid">
            <div class="field">
                <label>合同编号 *</label>
                <input type="text" name="contractNo" value="<%= h(vNo) %>" readonly>
                <span class="hint">按 CT-年份-流水 自动生成，全局唯一</span>
            </div>
            <div class="field">
                <label>合同名称 *</label>
                <input type="text" name="name" value="<%= h(vName) %>" placeholder="如：官网改版设计外包合同" required>
            </div>
            <div class="field">
                <label>合同类型</label>
                <select name="contractType">
                    <option value="PURCHASE" <%= "PURCHASE".equals(vType) ? "selected" : "" %>>采购</option>
                    <option value="SERVICE" <%= "SERVICE".equals(vType) ? "selected" : "" %>>服务</option>
                    <option value="OUTSOURCE" <%= "OUTSOURCE".equals(vType) ? "selected" : "" %>>外包</option>
                    <option value="OTHER" <%= "OTHER".equals(vType) ? "selected" : "" %>>其他</option>
                </select>
            </div>
            <div class="field">
                <label>对方单位 *</label>
                <input type="text" name="partyB" value="<%= h(vParty) %>" placeholder="供应商/合作方全称" required>
            </div>
            <div class="field">
                <label>合同金额（元）*</label>
                <input type="number" name="amount" min="0.01" step="0.01" value="<%= h(vAmount) %>" required>
            </div>
            <div class="field">
                <label>负责人</label>
                <select name="ownerId">
                    <option value="0">未指定</option>
                    <% for (Map<String, String> u : users) { %>
                    <option value="<%= u.get("id") %>" <%= u.get("id").equals(vOwner) ? "selected" : "" %>><%= h(u.get("user_name")) %></option>
                    <% } %>
                </select>
            </div>
            <div class="field">
                <label>签订日期</label>
                <input type="date" name="signDate" value="<%= h(vSign) %>">
            </div>
            <div class="field">
                <label>开始日期</label>
                <input type="date" name="startDate" value="<%= h(vStart) %>">
            </div>
            <div class="field">
                <label>到期日期</label>
                <input type="date" name="endDate" value="<%= h(vEnd) %>">
                <span class="hint">到期前 30 天进入提醒清单</span>
            </div>
            <div class="field">
                <label>归属项目</label>
                <select name="projectId">
                    <option value="0">不关联项目</option>
                    <% for (Map<String, String> p : projects) { %>
                    <option value="<%= p.get("id") %>" <%= p.get("id").equals(vProject) ? "selected" : "" %>><%= h(p.get("name")) %></option>
                    <% } %>
                </select>
            </div>
            <div class="field">
                <label>状态</label>
                <select name="status">
                    <option value="DRAFT" <%= "DRAFT".equals(vStatus) ? "selected" : "" %>>草稿</option>
                    <option value="ACTIVE" <%= "ACTIVE".equals(vStatus) ? "selected" : "" %>>履行中</option>
                    <option value="CHANGED" <%= "CHANGED".equals(vStatus) ? "selected" : "" %>>已变更</option>
                </select>
                <span class="hint">归档与作废请在详情页操作，归档后只读</span>
            </div>
            <div class="field">
                <label>附件文件名</label>
                <input type="text" name="fileName" value="<%= h(vFile) %>" placeholder="如：设计外包合同-签署版.pdf">
                <span class="hint">登记合同扫描件名称，原件请归档到项目文档</span>
            </div>
            <div class="field full">
                <label>备注</label>
                <textarea name="remark" placeholder="付款约定、验收条件等"><%= h(vRemark) %></textarea>
            </div>
        </div>
        <div class="mt flex">
            <button class="btn btn-primary" type="submit">保存</button>
            <a class="btn" href="<%= ctx %>/contract?action=list">取消</a>
        </div>
    </form>
</div>
<%@ include file="/WEB-INF/inc/foot.jspf" %>
