<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,pm.util.*,java.util.*" %>
<% String pageTitle = "账号安全"; String active = "security"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%
    String secTab = "password";
    Map<String, String> me = (Map<String, String>) request.getAttribute("me");
    Map<String, String> policy = (Map<String, String>) request.getAttribute("policy");
    if (policy == null) policy = SecurityDao.policy();
    String force = (String) request.getAttribute("force");
    if (force == null) force = "";
    boolean pwdExpired = "1".equals(String.valueOf(session.getAttribute("pwdExpired")));
    int minLen = SecurityUtil.intOf(policy.get(SecurityUtil.K_MIN_LEN), 6);
    StringBuilder rules = new StringBuilder();
    rules.append("至少 ").append(minLen).append(" 位");
    if (SecurityUtil.boolOf(policy.get(SecurityUtil.K_UPPER))) rules.append("、含大写字母");
    if (SecurityUtil.boolOf(policy.get(SecurityUtil.K_LOWER))) rules.append("、含小写字母");
    if (SecurityUtil.boolOf(policy.get(SecurityUtil.K_DIGIT))) rules.append("、含数字");
    if (SecurityUtil.boolOf(policy.get(SecurityUtil.K_SPECIAL))) rules.append("、含特殊字符");
    int pwdDays = SecurityUtil.intOf(policy.get(SecurityUtil.K_PWD_EXPIRE), 0);
    String lastIp = me == null ? "" : me.get("last_login_ip");
    if (lastIp == null) lastIp = "";
%>
<div class="page-title">
    <div>
        <h2>账号安全</h2>
        <div class="sub">查看本人账号状态并修改登录密码；修改动作会进入安全留痕。</div>
    </div>
    <div class="flex">
        <a class="btn" href="<%= ctx %>/auth?action=logout">退出登录</a>
    </div>
</div>
<%@ include file="/WEB-INF/security/tabs.jspf" %>

<% if ("1".equals(force) || pwdExpired) { %>
<div class="alert alert-error">
    您的密码已过期，必须修改密码后才能继续使用系统。
</div>
<% } %>

<div class="card">
    <h3>当前账号</h3>
    <% if (me == null) { %>
    <div class="empty">账号信息不存在。</div>
    <% } else { %>
    <table class="grid">
        <tbody>
        <tr><th style="width:150px">姓名</th><td><%= h(me.get("user_name")) %></td>
            <th style="width:150px">登录账号</th><td class="mono"><%= h(me.get("login_id")) %></td></tr>
        <tr><th>角色</th><td><%= roleTextOf(me.get("role_code")) %></td>
            <th>部门</th><td><%= h(me.get("dept_name")) %></td></tr>
        <tr><th>账号状态</th><td><%= "NORMAL".equals(me.get("status")) ? "正常" : "停用" %></td>
            <th>账号有效期至</th>
            <td><%= (me.get("effective_expire") == null || me.get("effective_expire").isEmpty())
                    ? "长期" : h(me.get("effective_expire")) %></td></tr>
        <tr><th>最近成功登录</th><td><%= h(me.get("last_login_time")) %></td>
            <th>最近登录 IP</th><td class="mono"><%= h(lastIp) %></td></tr>
        <tr><th>最近登录地点</th><td><%= h(me.get("last_login_location")) %></td>
            <th>最近登录设备</th><td><%= h(me.get("last_login_device")) %></td></tr>
        </tbody>
    </table>
    <% } %>
</div>

<div class="card">
    <h3>修改登录密码</h3>
    <div class="sub" style="margin-bottom:12px">
        当前密码策略：<b><%= h(rules.toString()) %></b><%= pwdDays > 0 ? "；密码有效期 " + pwdDays + " 天" : "；密码长期有效" %>。
        新密码不能与当前密码相同。
    </div>
    <form method="post" action="<%= ctx %>/security?action=changePassword">
        <div class="form-grid">
            <div class="field">
                <label>当前密码 *</label>
                <input type="password" name="currentPassword" autocomplete="current-password">
            </div>
            <div class="field">
                <label>新密码 *</label>
                <input type="password" name="newPassword" autocomplete="new-password">
            </div>
            <div class="field">
                <label>确认新密码 *</label>
                <input type="password" name="confirmPassword" autocomplete="new-password">
            </div>
        </div>
        <div class="mt flex">
            <button class="btn btn-primary" type="submit">保存新密码</button>
            <a class="btn" href="<%= ctx %>/home/index.jsp">返回首页</a>
        </div>
    </form>
</div>
<%@ include file="/WEB-INF/inc/foot.jspf" %>
