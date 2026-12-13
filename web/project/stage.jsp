<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,java.util.*" %>
<% String pageTitle = "生命周期看板"; String active = "project"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%
    Map<String, Long> cnt = (Map<String, Long>) request.getAttribute("cnt");
    if (cnt == null) cnt = new LinkedHashMap<String, Long>();
    long total = request.getAttribute("total") == null ? 0 : (Long) request.getAttribute("total");
    long cStart = cnt.get("PENDING") == null ? 0 : cnt.get("PENDING");
    long cRun = cnt.get("RUNNING") == null ? 0 : cnt.get("RUNNING");
    long cPause = cnt.get("PAUSED") == null ? 0 : cnt.get("PAUSED");
    long cDone = cnt.get("DONE") == null ? 0 : cnt.get("DONE");
    long cCancel = cnt.get("CANCELED") == null ? 0 : cnt.get("CANCELED");
    long cArch = cnt.get("ARCHIVED") == null ? 0 : cnt.get("ARCHIVED");
    long cClose = cDone + cCancel;
%>
<div class="page-title">
    <div>
        <h2>项目生命周期看板</h2>
        <div class="sub">
            共 <b><%= total %></b> 个项目，按「启动 → 执行 → 监控 → 收尾」汇总；点数字可下钻到对应列表。
        </div>
    </div>
    <div class="flex">
        <a class="btn" href="<%= ctx %>/project?action=list">返回项目列表</a>
    </div>
</div>

<div class="stats">
    <div class="stat">
        <div class="label">启动</div>
        <div class="value"><%= cStart %></div>
        <div class="hint"><a href="<%= ctx %>/project?action=list&status=PENDING">待启动项目 →</a></div>
    </div>
    <div class="stat">
        <div class="label">规划</div>
        <div class="value">—</div>
        <div class="hint">当前状态模型无独立"规划"态</div>
    </div>
    <div class="stat">
        <div class="label">执行</div>
        <div class="value"><%= cRun %></div>
        <div class="hint"><a href="<%= ctx %>/project?action=list&status=RUNNING">进行中项目 →</a></div>
    </div>
    <div class="stat">
        <div class="label">监控</div>
        <div class="value"><%= cPause %></div>
        <div class="hint"><a href="<%= ctx %>/project?action=list&status=PAUSED">暂停项目 →</a></div>
    </div>
    <div class="stat">
        <div class="label">收尾</div>
        <div class="value"><%= cClose %></div>
        <div class="hint">
            <a href="<%= ctx %>/project?action=list&status=DONE">已完成 <%= cDone %></a>
            ·
            <a href="<%= ctx %>/project?action=list&status=CANCELED">已取消 <%= cCancel %></a>
        </div>
    </div>
</div>

<div class="card">
    <h3>阶段占比</h3>
    <%
        long max = Math.max(1, Math.max(Math.max(cStart, cRun), Math.max(cPause, Math.max(cClose, cArch))));
        String[][] bars = {
            {"启动", String.valueOf(cStart)},
            {"执行", String.valueOf(cRun)},
            {"监控", String.valueOf(cPause)},
            {"收尾", String.valueOf(cClose)},
            {"归档", String.valueOf(cArch)}
        };
        for (String[] b : bars) {
            long v = 0;
            try { v = Long.parseLong(b[1]); } catch (Exception ignore) { }
            int pct = (int) Math.round(v * 100.0 / max);
    %>
    <div class="bar-row">
        <div class="bar-label"><%= b[0] %></div>
        <div class="bar-track"><div class="bar-fill" style="width:<%= Math.max(pct, 2) %>%"></div></div>
        <div class="bar-num"><%= v %></div>
    </div>
    <% } %>
    <div class="hint" style="margin-top:12px">
        归档项目单独统计（<%= cArch %> 个），不参与"启动/执行/监控/收尾"四阶段占比。
        <a href="<%= ctx %>/project?action=list&status=ARCHIVED">查看归档项目 →</a>
    </div>
</div>
<%@ include file="/WEB-INF/inc/foot.jspf" %>
