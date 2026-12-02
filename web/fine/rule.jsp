<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,java.util.*" %>
<% String pageTitle = "罚则设置"; String active = "fine"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%
    Map<String, String> rule = (Map<String, String>) request.getAttribute("rule");
    if (rule == null) rule = FineDao.rule();
    int current = FineDao.perDay();
%>
<div class="page-title">
    <div>
        <h2>罚则设置</h2>
        <div class="sub">当前单价 <b><%= current %></b> 元/天；只影响之后新生成的罚款单，已生成的金额不变。</div>
    </div>
    <a class="btn" href="<%= ctx %>/fine?action=list">返回罚款台账</a>
</div>

<div class="card">
    <form method="post" action="<%= ctx %>/fine?action=saveRule">
        <div class="form-grid">
            <div class="field">
                <label>超期单价（元/天）*</label>
                <input type="number" name="perDay" required min="1" max="10000" step="1"
                       value="<%= current %>">
                <div class="hint">1 ~ 10000 的整数。按当前单价，超期 3 天罚款 <%= 3 * current %> 元，超期 7 天 <%= 7 * current %> 元。</div>
            </div>
            <div class="field full">
                <label>变更说明</label>
                <input type="text" name="remark" maxlength="100"
                       value="<%= h(rule.get("remark")) %>"
                       placeholder="例如：按 2026 年新考核办法调整">
            </div>
        </div>
        <div class="mt flex">
            <button class="btn btn-primary" type="submit">保存单价</button>
            <a class="btn" href="<%= ctx %>/fine?action=list">取消</a>
        </div>
    </form>
</div>

<div class="card">
    <h3>最近一次修改</h3>
    <table class="grid">
        <tbody>
        <tr><th style="width:110px">操作人</th><td><%= h(rule.get("update_by")) %></td></tr>
        <tr><th>修改时间</th><td class="mono"><%= h(rule.get("update_time")) %></td></tr>
        <tr><th>说明</th><td><%= h(rule.get("remark")) %></td></tr>
        </tbody>
    </table>
    <div class="hint mt">未执行 <span class="mono">sql/upgrade_fine_rule.sql</span> 时会显示默认单价 100 元/天，保存后自动建配置行。</div>
</div>
<%@ include file="/WEB-INF/inc/foot.jspf" %>
