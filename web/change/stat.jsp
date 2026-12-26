<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,java.util.*" %>
<% String pageTitle = "变更统计"; String active = "change"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%
    List<Map<String, String>> stats = (List<Map<String, String>>) request.getAttribute("stats");
    if (stats == null) stats = new ArrayList<Map<String, String>>();
    long total = request.getAttribute("total") == null ? 0L : ((Number) request.getAttribute("total")).longValue();

    long sumCnt = 0, impacted = 0, refs = 0, activeTypes = 0;
    long maxCnt = 1;
    for (Map<String, String> r : stats) {
        long n = 0;
        try { n = Long.parseLong(r.get("cnt")); } catch (Exception ignore) {}
        sumCnt += n;
        if (n > 0) activeTypes++;
        if (n > maxCnt) maxCnt = n;
        try { impacted += Long.parseLong(r.get("impact_cnt")); } catch (Exception ignore) {}
        try { refs += Long.parseLong(r.get("refs")); } catch (Exception ignore) {}
    }
    boolean tie = (sumCnt == total);
%>
<style>
    .stat-cards { display: flex; gap: 12px; flex-wrap: wrap; }
    .stat-card { flex: 1 1 160px; background: #fff; border: 1px solid var(--line); border-radius: 8px; padding: 14px 16px; }
    .stat-card .num { font-size: 26px; font-weight: 600; margin-top: 4px; }
    .stat-card .lbl { color: #64748b; font-size: 13px; }
    .bar-row { display: flex; align-items: center; gap: 10px; margin: 7px 0; }
    .bar-label { width: 120px; text-align: right; color: #475569; font-size: 13px; }
    .bar-track { flex: 1; background: #eef2f7; border-radius: 6px; height: 18px; overflow: hidden; }
    .bar-fill { height: 100%; background: #2563eb; border-radius: 6px; }
    .bar-value { width: 130px; font-size: 12px; color: #64748b; }
</style>

<div class="page-title">
    <div>
        <h2>变更统计分析</h2>
        <div class="sub">
            统计口径：当前登录用户可见且未删除的变更申请，按变更类型分组；
            「影响」以涉及项目数、已填写影响评估条数、被引用次数衡量；各类型数量之和应与变更总数一致。
        </div>
    </div>
    <div class="flex">
        <a class="btn" href="<%= ctx %>/change?action=export">导出全部</a>
        <a class="btn" href="<%= ctx %>/change?action=list">返回变更列表</a>
    </div>
</div>

<div class="stat-cards">
    <div class="stat-card"><div class="lbl">变更总数</div><div class="num"><%= total %></div></div>
    <div class="stat-card"><div class="lbl">有变更的类型数</div><div class="num" style="color:#2563eb"><%= activeTypes %> / <%= stats.size() %></div></div>
    <div class="stat-card"><div class="lbl">已填写影响评估</div><div class="num" style="color:#059669"><%= impacted %></div></div>
    <div class="stat-card"><div class="lbl">被引用合计（次）</div><div class="num" style="color:#b45309"><%= refs %></div></div>
</div>

<div class="card mt">
    <h3>按类型统计变更数量与影响</h3>
    <% if (stats.isEmpty()) { %>
    <div class="empty">暂无变更申请数据。</div>
    <% } else { %>
    <table class="grid" style="margin-bottom:14px">
        <thead>
        <tr>
            <th>变更类型</th>
            <th style="width:80px">变更数量</th>
            <th style="width:70px">占比</th>
            <th style="width:90px">涉及项目数</th>
            <th style="width:60px">草稿</th>
            <th style="width:70px">已提交</th>
            <th style="width:70px">已通过</th>
            <th style="width:70px">已驳回</th>
            <th style="width:110px">已填写影响评估</th>
            <th style="width:90px">被引用次数</th>
        </tr>
        </thead>
        <tbody>
        <%
            long tProjects = 0, tDraft = 0, tSubmitted = 0, tApproved = 0, tRejected = 0;
            for (Map<String, String> r : stats) {
                long n = 0, projects = 0, draft = 0, submitted = 0, approved = 0, rejected = 0, imp = 0, rfs = 0;
                try {
                    n = Long.parseLong(r.get("cnt"));
                    projects = Long.parseLong(r.get("projects"));
                    draft = Long.parseLong(r.get("draft_cnt"));
                    submitted = Long.parseLong(r.get("submitted_cnt"));
                    approved = Long.parseLong(r.get("approved_cnt"));
                    rejected = Long.parseLong(r.get("rejected_cnt"));
                    imp = Long.parseLong(r.get("impact_cnt"));
                    rfs = Long.parseLong(r.get("refs"));
                } catch (Exception ignore) {}
                tProjects += projects;
                tDraft += draft;
                tSubmitted += submitted;
                tApproved += approved;
                tRejected += rejected;
        %>
        <tr>
            <td><%= h(r.get("type_text")) %></td>
            <td><b><%= n %></b></td>
            <td><%= total == 0 ? "0" : String.valueOf(Math.round(n * 1000.0 / total) / 10.0) %>%</td>
            <td><%= projects %></td>
            <td><%= draft %></td>
            <td><%= submitted %></td>
            <td><%= approved %></td>
            <td><%= rejected %></td>
            <td><%= imp %></td>
            <td><%= rfs %></td>
        </tr>
        <% } %>
        </tbody>
        <tfoot>
        <tr>
            <td>合计</td>
            <td><b><%= sumCnt %></b></td>
            <td><%= total == 0 ? "0" : "100" %>%</td>
            <td><%= tProjects %></td>
            <td><%= tDraft %></td>
            <td><%= tSubmitted %></td>
            <td><%= tApproved %></td>
            <td><%= tRejected %></td>
            <td><%= impacted %></td>
            <td><%= refs %></td>
        </tr>
        </tfoot>
    </table>

    <div class="alert <%= tie ? "alert-ok" : "alert-error" %>">
        勾稽校验：各类型数量合计 <b><%= sumCnt %></b> 条，变更总数 <b><%= total %></b> 条，
        <%= tie ? "口径一致（合计 = 总数）" : "口径不一致，请检查是否存在未知类型数据" %>。
        「涉及项目数」按类型分别去重，同一项目跨类型会重复计入合计，仅作影响范围参考。
    </div>

    <% for (Map<String, String> r : stats) {
        long n = 0;
        try { n = Long.parseLong(r.get("cnt")); } catch (Exception ignore) {}
    %>
    <div class="bar-row">
        <div class="bar-label"><%= h(r.get("type_text")) %></div>
        <div class="bar-track"><div class="bar-fill" style="width:<%= n == 0 ? 0 : Math.max(2, n * 100 / maxCnt) %>%"></div></div>
        <div class="bar-value"><%= n %> 条 · 影响项目 <%= h(r.get("projects")) %> 个</div>
    </div>
    <% } %>
    <% } %>
</div>
<%@ include file="/WEB-INF/inc/foot.jspf" %>
