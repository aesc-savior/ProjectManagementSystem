<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="java.util.*" %>
<% String pageTitle = "登记资产"; String active = "asset"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%
    Map<String, String> row = (Map<String, String>) request.getAttribute("row");
    List<Map<String, String>> projects = (List<Map<String, String>>) request.getAttribute("projects");
    if (projects == null) projects = new ArrayList<Map<String, String>>();
    boolean edit = row != null;
    String id = edit ? row.get("id") : "";
    String vNo = (String) request.getAttribute("assetNo");
    if (vNo == null) vNo = edit ? row.get("asset_no") : "";
    String vName = edit ? row.get("name") : "";
    String vCategory = edit ? row.get("category") : "DEVICE";
    String vSpec = edit ? row.get("spec") : "";
    String vUnit = edit ? row.get("unit") : "台";
    String vQty = edit ? row.get("quantity") : "1";
    String vThreshold = edit ? row.get("threshold") : "0";
    String vStatus = edit ? row.get("status") : "IDLE";
    String vLocation = edit ? row.get("location") : "";
    String vKeeper = edit ? row.get("keeper") : "";
    String vProject = edit ? row.get("project_id") : "0";
    String vPrice = edit ? row.get("price") : "0";
    String vDate = edit ? row.get("purchase_date") : "";
    String vRemark = edit ? row.get("remark") : "";
%>
<div class="page-title">
    <div>
        <h2><%= edit ? "编辑资产" : "登记资产" %></h2>
        <div class="sub">编号唯一；登记后在库数量自动计入库存统计，数量变更会同步调整在库量。</div>
    </div>
    <a class="btn" href="<%= ctx %>/asset?action=list">返回台账</a>
</div>

<div class="card">
    <form method="post" action="<%= ctx %>/asset?action=save">
        <input type="hidden" name="id" value="<%= h(id) %>">
        <div class="form-grid">
            <div class="field">
                <label>资产编号 *</label>
                <input type="text" name="assetNo" value="<%= h(vNo) %>" readonly>
                <span class="hint">按 AST-年份-流水 自动生成，全局唯一</span>
            </div>
            <div class="field">
                <label>资产名称 *</label>
                <input type="text" name="name" value="<%= h(vName) %>" placeholder="如：开发用笔记本" required>
            </div>
            <div class="field">
                <label>类型 *</label>
                <select name="category">
                    <option value="DEVICE" <%= "DEVICE".equals(vCategory) ? "selected" : "" %>>设备</option>
                    <option value="MATERIAL" <%= "MATERIAL".equals(vCategory) ? "selected" : "" %>>材料</option>
                    <option value="TOOL" <%= "TOOL".equals(vCategory) ? "selected" : "" %>>工具</option>
                </select>
            </div>
            <div class="field">
                <label>规格型号</label>
                <input type="text" name="spec" value="<%= h(vSpec) %>" placeholder="如：ThinkPad T14 / i7 / 32G">
            </div>
            <div class="field">
                <label>数量 *</label>
                <input type="number" name="quantity" min="1" step="1" value="<%= h(vQty) %>" required>
            </div>
            <div class="field">
                <label>计量单位</label>
                <input type="text" name="unit" value="<%= h(vUnit) %>" placeholder="台 / 包 / 套">
            </div>
            <div class="field">
                <label>状态</label>
                <select name="status">
                    <option value="IDLE" <%= "IDLE".equals(vStatus) ? "selected" : "" %>>闲置</option>
                    <option value="IN_USE" <%= "IN_USE".equals(vStatus) ? "selected" : "" %>>在用</option>
                    <option value="REPAIR" <%= "REPAIR".equals(vStatus) ? "selected" : "" %>>维修</option>
                    <option value="SCRAP" <%= "SCRAP".equals(vStatus) ? "selected" : "" %>>报废</option>
                </select>
            </div>
            <div class="field">
                <label>库存预警阈值</label>
                <input type="number" name="threshold" min="0" step="1" value="<%= h(vThreshold) %>">
                <span class="hint">在库数量 ≤ 该值触发预警</span>
            </div>
            <div class="field">
                <label>存放位置</label>
                <input type="text" name="location" value="<%= h(vLocation) %>" placeholder="如：A 座 3 层器材室">
            </div>
            <div class="field">
                <label>负责人</label>
                <input type="text" name="keeper" value="<%= h(vKeeper) %>">
            </div>
            <div class="field">
                <label>归属项目</label>
                <select name="projectId">
                    <option value="0">公共资产</option>
                    <% for (Map<String, String> p : projects) { %>
                    <option value="<%= p.get("id") %>" <%= p.get("id").equals(vProject) ? "selected" : "" %>><%= h(p.get("name")) %></option>
                    <% } %>
                </select>
            </div>
            <div class="field">
                <label>单价（元）</label>
                <input type="number" name="price" min="0" step="0.01" value="<%= h(vPrice) %>">
            </div>
            <div class="field">
                <label>购入日期</label>
                <input type="date" name="purchaseDate" value="<%= h(vDate) %>">
            </div>
            <div class="field full">
                <label>备注</label>
                <textarea name="remark" placeholder="用途、保管要求等"><%= h(vRemark) %></textarea>
            </div>
        </div>
        <div class="mt flex">
            <button class="btn btn-primary" type="submit">保存</button>
            <a class="btn" href="<%= ctx %>/asset?action=list">取消</a>
        </div>
    </form>
</div>
<%@ include file="/WEB-INF/inc/foot.jspf" %>
