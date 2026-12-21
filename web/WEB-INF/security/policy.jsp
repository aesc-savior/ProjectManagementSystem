<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,pm.util.*,java.util.*" %>
<% String pageTitle = "账号与登录安全"; String active = "security"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%!
    private String datePart(String s) {
        return s == null || s.length() < 10 ? "" : s.substring(0, 10);
    }
%>
<%
    String secTab = "policy";
    Map<String, String> policy = (Map<String, String>) request.getAttribute("policy");
    if (policy == null) policy = SecurityDao.policy();
    List<Map<String, String>> accounts = (List<Map<String, String>>) request.getAttribute("accounts");
    if (accounts == null) accounts = new ArrayList<Map<String, String>>();
    List<Map<String, String>> audits = (List<Map<String, String>>) request.getAttribute("audits");
    if (audits == null) audits = new ArrayList<Map<String, String>>();
    String fKeyword = (String) request.getAttribute("fKeyword");
    if (fKeyword == null) fKeyword = "";
    String currentIp = (String) request.getAttribute("currentIp");
    if (currentIp == null) currentIp = "";
    String wl = policy.get(SecurityUtil.K_WHITELIST);
    if (wl == null) wl = "";
    String myUid = String.valueOf(session.getAttribute("uid"));
    boolean minUpper = SecurityUtil.boolOf(policy.get(SecurityUtil.K_UPPER));
    boolean minLower = SecurityUtil.boolOf(policy.get(SecurityUtil.K_LOWER));
    boolean minDigit = SecurityUtil.boolOf(policy.get(SecurityUtil.K_DIGIT));
    boolean minSpecial = SecurityUtil.boolOf(policy.get(SecurityUtil.K_SPECIAL));
%>
<div class="page-title">
    <div>
        <h2>账号与登录安全</h2>
        <div class="sub">
            密码策略、账号有效期与登录白名单在这里统一配置；所有修改都会记录改前值、改后值、操作人与 IP。
        </div>
    </div>
    <div class="flex">
        <span class="badge badge-borrowed">当前访问 IP：<%= h(currentIp) %></span>
        <a class="btn" href="<%= ctx %>/security?action=logins">登录明细</a>
    </div>
</div>
<%@ include file="/WEB-INF/security/tabs.jspf" %>

<div class="card">
    <h3>密码策略与登录白名单</h3>
    <div class="sub" style="margin-bottom:12px">
        可修改字段仅限本表单中的密码最小长度、复杂度要求、密码有效期、账号默认有效期与登录白名单；
        其它请求参数一律忽略。密码策略只影响新设置/修改的密码，不会追溯改动历史密码。
    </div>
    <form method="post" action="<%= ctx %>/security?action=savePolicy">
        <div class="form-grid">
            <div class="field">
                <label>密码最小长度（6~64）</label>
                <input type="number" name="passwordMinLength" min="6" max="64"
                       value="<%= h(policy.get(SecurityUtil.K_MIN_LEN)) %>">
            </div>
            <div class="field">
                <label>密码有效期（天，0=永不过期）</label>
                <input type="number" name="passwordExpireDays" min="0" max="3650"
                       value="<%= h(policy.get(SecurityUtil.K_PWD_EXPIRE)) %>">
            </div>
            <div class="field">
                <label>账号默认有效期（天，0=永久）</label>
                <input type="number" name="accountValidDays" min="0" max="3650"
                       value="<%= h(policy.get(SecurityUtil.K_ACC_VALID)) %>">
                <span class="muted">从账号创建时间起算；仅对“未单独指定到期日”的账号生效。</span>
            </div>
            <div class="field">
                <label>密码复杂度要求</label>
                <div style="display:flex;flex-wrap:wrap;gap:14px;padding:6px 0">
                    <label style="font-weight:400;display:flex;gap:5px;align-items:center">
                        <input type="checkbox" name="requireUpper" value="1" <%= minUpper ? "checked" : "" %>> 大写字母
                    </label>
                    <label style="font-weight:400;display:flex;gap:5px;align-items:center">
                        <input type="checkbox" name="requireLower" value="1" <%= minLower ? "checked" : "" %>> 小写字母
                    </label>
                    <label style="font-weight:400;display:flex;gap:5px;align-items:center">
                        <input type="checkbox" name="requireDigit" value="1" <%= minDigit ? "checked" : "" %>> 数字
                    </label>
                    <label style="font-weight:400;display:flex;gap:5px;align-items:center">
                        <input type="checkbox" name="requireSpecial" value="1" <%= minSpecial ? "checked" : "" %>> 特殊字符
                    </label>
                </div>
            </div>
            <div class="field" style="grid-column:1/-1">
                <label>登录白名单（留空=不限制；每行一个条目，支持 IPv4、192.168.1.*、192.168.0.0/16、IPv6）</label>
                <textarea id="loginWhitelist" name="loginWhitelist" rows="6"
                          style="font-family:Consolas,monospace"
                          placeholder="127.0.0.1&#10;192.168.1.0/24"><%= h(wl) %></textarea>
                <div class="flex" style="margin-top:8px;align-items:center">
                    <button type="button" class="btn btn-sm" onclick="addCurrentIp()">把当前 IP 加入白名单</button>
                    <span class="muted">
                        登录校验使用服务器看到的真实来源地址；只有配置 pm.trust.proxy=true 后才采信 X-Forwarded-For。
                        非空白名单必须包含当前管理端 IP，否则保存会被拦截，避免把自己锁在门外。
                    </span>
                </div>
            </div>
        </div>
        <div class="mt flex">
            <button class="btn btn-primary" type="submit">保存安全策略</button>
            <a class="btn" href="<%= ctx %>/security?action=policy">重置</a>
        </div>
    </form>
</div>

<div class="card">
    <h3>账号有效期</h3>
    <div class="sub" style="margin-bottom:12px">
        到期日留空表示跟随全局策略；填写后以“当天 23:59:59”为到期时间并覆盖全局策略。
        当前登录管理员如果把账号设到过去会被拦截。
    </div>
    <form class="filters" method="get" action="<%= ctx %>/security">
        <input type="hidden" name="action" value="policy">
        <div class="field grow">
            <label>筛选账号（姓名 / 账号 / 部门）</label>
            <input type="text" name="keyword" value="<%= h(fKeyword) %>">
        </div>
        <div class="field" style="width:100px">
            <label>&nbsp;</label>
            <button class="btn btn-primary" type="submit">查询</button>
        </div>
    </form>
    <% if (accounts.isEmpty()) { %>
    <div class="empty">没有符合条件的账号。</div>
    <% } else { %>
    <table class="grid" style="margin-top:12px">
        <thead>
        <tr>
            <th>姓名</th><th>账号</th><th>角色</th><th>状态</th><th>创建时间</th>
            <th>生效的到期时间</th><th>到期状态</th><th style="width:250px">设置到期日</th><th>操作</th>
        </tr>
        </thead>
        <tbody>
        <% for (Map<String, String> u : accounts) {
            boolean mine = myUid.equals(u.get("id"));
            boolean expired = "1".equals(u.get("expired"));
            String eff = u.get("effective_expire");
            if (eff == null) eff = "";
            String explicit = u.get("expire_time");
            if (explicit == null) explicit = "";
            String st = u.get("status");
        %>
        <tr>
            <td><%= h(u.get("user_name")) %> <% if (mine) { %><span class="badge badge-borrowed">当前</span><% } %></td>
            <td class="mono"><%= h(u.get("login_id")) %></td>
            <td><%= roleTextOf(u.get("role_code")) %></td>
            <td><span class="<%= "NORMAL".equals(st) ? "badge badge-normal" : "badge badge-disabled" %>">
                <%= "NORMAL".equals(st) ? "正常" : "停用" %></span></td>
            <td class="nowrap"><%= h(u.get("create_time")) %></td>
            <td class="nowrap">
                <%= eff.isEmpty() ? "长期" : h(eff) %><br>
                <span class="muted"><%= h(u.get("expire_source")) %></span>
            </td>
            <td>
                <span class="<%= expired ? "badge badge-rejected" : (eff.isEmpty() ? "badge badge-archived" : "badge badge-normal") %>">
                    <%= expired ? "已过期" : (eff.isEmpty() ? "长期" : "有效") %>
                </span>
            </td>
            <td>
                <form method="post" action="<%= ctx %>/security?action=saveExpire"
                      style="display:flex;gap:6px;align-items:center">
                    <input type="hidden" name="id" value="<%= h(u.get("id")) %>">
                    <input type="hidden" name="keyword" value="<%= h(fKeyword) %>">
                    <input type="date" name="expireDate" value="<%= h(datePart(explicit)) %>" style="width:140px">
                    <button class="btn btn-sm" type="submit">保存</button>
                </form>
            </td>
            <td class="ops">
                <a class="btn btn-sm" href="<%= ctx %>/security?action=receipt&id=<%= h(u.get("id")) %>" target="_blank">打印回执</a>
            </td>
        </tr>
        <% } %>
        </tbody>
    </table>
    <% } %>
</div>

<div class="card">
    <h3>安全变更留痕</h3>
    <div class="sub" style="margin-bottom:12px">最近 100 条；密码策略/白名单/账号有效期/改密/打印回执均留痕。</div>
    <% if (audits.isEmpty()) { %>
    <div class="empty">暂无安全变更记录。</div>
    <% } else { %>
    <table class="grid">
        <thead>
        <tr>
            <th>时间</th><th>操作人</th><th>动作</th><th>对象</th><th>说明</th><th>IP</th><th>改前 / 改后</th>
        </tr>
        </thead>
        <tbody>
        <% for (Map<String, String> a : audits) {
            String before = a.get("before_value");
            String after = a.get("after_value");
            if (before == null) before = "";
            if (after == null) after = "";
            boolean hasChange = !before.isEmpty() || !after.isEmpty();
        %>
        <tr>
            <td class="nowrap"><%= h(a.get("create_time")) %></td>
            <td><%= h(a.get("operator_name")) %></td>
            <td><%= h(SecurityUtil.auditActionText(a.get("action"))) %></td>
            <td class="mono"><%= h(a.get("target")) %></td>
            <td><%= h(a.get("detail")) %></td>
            <td class="mono"><%= h(a.get("ip")) %></td>
            <td>
                <% if (hasChange) { %>
                <details>
                    <summary style="cursor:pointer">查看</summary>
                    <div class="mono" style="white-space:pre-wrap;word-break:break-all;font-size:12px;max-width:460px">
                        <div><b>改前：</b></div><div><%= h(before) %></div>
                        <div style="margin-top:6px"><b>改后：</b></div><div><%= h(after) %></div>
                    </div>
                </details>
                <% } else { %>—<% } %>
            </td>
        </tr>
        <% } %>
        </tbody>
    </table>
    <% } %>
</div>
<script>
    function addCurrentIp() {
        var myIp = '<%= h(currentIp) %>';
        var t = document.getElementById('loginWhitelist');
        if (!t || !myIp) return;
        var lines = (t.value || '').split(/\r?\n/);
        for (var i = 0; i < lines.length; i++) {
            if (lines[i].trim() === myIp) return;
        }
        t.value = (t.value && t.value.replace(/\s+$/, '') !== '' ? t.value.replace(/\s+$/, '') + '\n' : '') + myIp;
    }
</script>
<%@ include file="/WEB-INF/inc/foot.jspf" %>
