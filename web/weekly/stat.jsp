<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,java.util.*,java.text.DecimalFormat" %>
<% String pageTitle = "周报提交统计"; String active = "weekly"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%!
    /* SVG 坐标统一保留一位小数，避免浮点长尾撑大页面 */
    private String pz(double v) {
        return String.format(java.util.Locale.ROOT, "%.1f", v);
    }
%>
<%
    List<Map<String, String>> statRows = (List<Map<String, String>>) request.getAttribute("statRows");
    if (statRows == null) statRows = new ArrayList<Map<String, String>>();
    List<Map<String, String>> missing = (List<Map<String, String>>) request.getAttribute("missing");
    if (missing == null) missing = new ArrayList<Map<String, String>>();
    List<Map<String, String>> trend = (List<Map<String, String>>) request.getAttribute("trend");
    if (trend == null) trend = new ArrayList<Map<String, String>>();
    String weekNo = (String) request.getAttribute("weekNo");
    if (weekNo == null) weekNo = WeeklyDao.currentWeek();

    long dueAll = 0, doneAll = 0;
    for (Map<String, String> r : statRows) {
        try { dueAll += Long.parseLong(r.get("due_cnt")); } catch (Exception ignore) { }
        try { doneAll += Long.parseLong(r.get("done_cnt")); } catch (Exception ignore) { }
    }
    long missAll = Math.max(0, dueAll - doneAll);
    double rate = dueAll == 0 ? 0 : doneAll * 100.0 / dueAll;
    DecimalFormat df = new DecimalFormat("0.0");

    // 项目完成度（期中评估）：只汇总组长已填报的值，未上报的项目不计入平均
    List<Map<String, String>> progressRows = (List<Map<String, String>>) request.getAttribute("progressRows");
    if (progressRows == null) progressRows = new ArrayList<Map<String, String>>();
    int prFilled = 0;
    double prSum = 0;
    for (Map<String, String> x : progressRows) {
        String s = x.get("progress");
        if (s == null || s.trim().isEmpty()) continue;
        try {
            double v = Double.parseDouble(s);
            if (v >= 0 && v <= 100) { prFilled++; prSum += v; }
        } catch (Exception ignore) { }
    }
    double prAvg = prFilled == 0 ? 0 : prSum / prFilled;
    int prMissing = progressRows.size() - prFilled;

    // ---------- 完成度周次趋势：服务端生成 SVG，不依赖任何前端图表库 ----------
    List<Map<String, String>> pTrend = (List<Map<String, String>>) request.getAttribute("progressTrend");
    if (pTrend == null) pTrend = new ArrayList<Map<String, String>>();
    List<Map<String, String>> pOpts = (List<Map<String, String>>) request.getAttribute("projects");
    if (pOpts == null) pOpts = new ArrayList<Map<String, String>>();
    String trendPid = (String) request.getAttribute("trendPid");
    if (trendPid == null) trendPid = "";
    int trendWeeks = request.getAttribute("trendWeeks") == null
            ? 12 : ((Integer) request.getAttribute("trendWeeks")).intValue();

    String trendName = "全部项目（算术平均）";
    for (Map<String, String> pe : pOpts) {
        if (trendPid.equals(pe.get("id"))) {
            trendName = pe.get("project_no") + " " + pe.get("name");
        }
    }

    int pFilled = 0;
    double pLast = 0;
    String pLastWeek = "";
    int tn = pTrend.size();
    double PL = 46, PR = 704, PT = 18, PB = 208;   // 绘图区左/右/上/下边界

    StringBuilder pGridY = new StringBuilder();
    StringBuilder pGridX = new StringBuilder();
    StringBuilder pLabelsY = new StringBuilder();
    for (int g = 0; g <= 4; g++) {
        double gy = PB - (g * 25) / 100.0 * (PB - PT);
        pGridY.append("<line x1=\"").append(pz(PL)).append("\" y1=\"").append(pz(gy))
                .append("\" x2=\"").append(pz(PR)).append("\" y2=\"").append(pz(gy))
                .append("\" stroke=\"#eef2f7\" stroke-width=\"1\"/>");
        pLabelsY.append("<text x=\"").append(pz(PL - 6)).append("\" y=\"").append(pz(gy + 3.5))
                .append("\" text-anchor=\"end\" font-size=\"10\" fill=\"#94a3b8\">")
                .append(g * 25).append("%</text>");
    }

    StringBuilder pSolid = new StringBuilder();
    StringBuilder pDashed = new StringBuilder();
    StringBuilder pDots = new StringBuilder();
    StringBuilder pLabelsX = new StringBuilder();
    StringBuilder pPath = new StringBuilder();

    int prevI = -1;
    double prevX = 0, prevY = 0, firstX = 0, firstY = 0, lastX = 0, lastY = 0;
    boolean gap = false;

    for (int i = 0; i < tn; i++) {
        Map<String, String> pt = pTrend.get(i);
        String ps = pt.get("progress") == null ? "" : pt.get("progress").trim();
        String wk = pt.get("week_no") == null ? "" : pt.get("week_no");
        double cx = tn <= 1 ? (PL + PR) / 2 : PL + i * (PR - PL) / (tn - 1);

        // 缺数据的周也占 X 轴刻度，保证时间轴等距连续
        pGridX.append("<line x1=\"").append(pz(cx)).append("\" y1=\"").append(pz(PT))
                .append("\" x2=\"").append(pz(cx)).append("\" y2=\"").append(pz(PB))
                .append("\" stroke=\"#f1f5f9\" stroke-width=\"1\"/>");
        boolean showLbl = tn <= 13 || i % 2 == 0 || i == tn - 1;
        if (showLbl && wk.length() >= 3) {
            pLabelsX.append("<text x=\"").append(pz(cx))
                    .append("\" y=\"230\" text-anchor=\"middle\" font-size=\"10\" fill=\"#94a3b8\">")
                    .append(wk.substring(wk.lastIndexOf('-') + 1)).append("</text>");
        }

        if (ps.isEmpty()) {
            continue;
        }
        double v;
        try {
            v = Double.parseDouble(ps);
        } catch (Exception ignore) {
            continue;
        }
        if (v < 0) v = 0;
        if (v > 100) v = 100;
        double cy = PB - v / 100.0 * (PB - PT);

        pFilled++;
        pLast = v;
        pLastWeek = wk;

        if (prevI >= 0) {
            String seg = "M " + pz(prevX) + " " + pz(prevY) + " L " + pz(cx) + " " + pz(cy) + " ";
            if (i == prevI + 1) {
                pSolid.append(seg);
            } else {
                pDashed.append(seg);
                gap = true;
            }
        } else {
            firstX = cx;
            firstY = cy;
        }
        pPath.append("L ").append(pz(cx)).append(" ").append(pz(cy)).append(" ");
        pDots.append("<circle cx=\"").append(pz(cx)).append("\" cy=\"").append(pz(cy))
                .append("\" r=\"3.6\" fill=\"#2563eb\">")
                .append("<title>").append(wk).append(" 完成度 ").append(pz(v))
                .append("%（").append(pt.get("projects") == null ? "0" : pt.get("projects"))
                .append(" 个项目填报）</title></circle>");

        prevI = i;
        prevX = cx;
        prevY = cy;
        lastX = cx;
        lastY = cy;
    }

    // 面积填充只在曲线完全连续时绘制，避免把缺口上方的三角区误读成累计增量
    StringBuilder pArea = new StringBuilder();
    if (pFilled >= 2 && !gap) {
        pArea.append("<path d=\"M ").append(pz(firstX)).append(" ").append(pz(PB)).append(" ")
                .append(pPath)
                .append("L ").append(pz(lastX)).append(" ").append(pz(PB))
                .append(" Z\" fill=\"url(#pgFill)\"/>");
    }
%>
<div class="page-title">
    <div>
        <h2>周报提交统计</h2>
        <div class="sub">周次 <b><%= h(weekNo) %></b>；应交 <b><%= dueAll %></b> 人，已交 <b><%= doneAll %></b> 人，未交 <b><%= missAll %></b> 人。</div>
    </div>
    <div class="flex">
        <a class="btn" href="<%= ctx %>/weekly?action=list&weekNo=<%= h(weekNo) %>">返回列表</a>
        <a class="btn" href="<%= ctx %>/weekly?action=export&scope=missing&weekNo=<%= h(weekNo) %>">导出未交名单</a>
        <% if (isPm) { %>
        <form method="post" action="<%= ctx %>/weekly?action=remind" style="display:inline"
              onsubmit="return confirm('将给未交成员与项目经理各生成一条站内提醒，确认发送？')">
            <input type="hidden" name="weekNo" value="<%= h(weekNo) %>">
            <button class="btn btn-primary" type="submit">一键催交</button>
        </form>
        <% } %>
    </div>
</div>

<div class="stats">
    <div class="stat">
        <div class="label">应交人数</div>
        <div class="value"><%= dueAll %></div>
        <div class="hint">进行中/暂停项目的成员（不含查看者）</div>
    </div>
    <div class="stat">
        <div class="label">已交人数</div>
        <div class="value"><%= doneAll %></div>
        <div class="hint">已提交或已审核</div>
    </div>
    <div class="stat">
        <div class="label">未交人数</div>
        <div class="value"><%= missAll %></div>
        <div class="hint">需催交</div>
    </div>
    <div class="stat">
        <div class="label">提交率</div>
        <div class="value"><%= df.format(rate) %>%</div>
        <div class="hint"><%= "≥ 90% 视为达标" %></div>
    </div>
    <div class="stat">
        <div class="label">平均完成度</div>
        <div class="value"><%= prFilled == 0 ? "—" : df.format(prAvg) + "%" %></div>
        <div class="hint">已上报 <%= prFilled %> 个项目，未上报 <%= prMissing %> 个</div>
    </div>
</div>

<div class="card">
    <h3>按项目提交情况</h3>
    <% if (statRows.isEmpty()) { %>
    <div class="empty">当前没有进行中的项目。</div>
    <% } else { %>
    <% for (Map<String, String> r : statRows) {
        long due = 0, done = 0;
        try { due = Long.parseLong(r.get("due_cnt")); } catch (Exception ignore) { }
        try { done = Long.parseLong(r.get("done_cnt")); } catch (Exception ignore) { }
        int pct = due == 0 ? 0 : (int) Math.min(100, Math.round(done * 100.0 / due));
    %>
    <div class="bar-row">
        <div class="bar-label" title="<%= h(r.get("project_name")) %>"><%= h(r.get("project_no")) %></div>
        <div class="bar-track"><div class="bar-fill" style="width:<%= pct %>%"></div></div>
        <div class="bar-num"><%= done %>/<%= due %></div>
        <div style="width:76px;text-align:right">
            <a class="btn btn-sm" href="<%= ctx %>/weekly?action=list&projectId=<%= r.get("project_id") %>&weekNo=<%= h(weekNo) %>">明细</a>
        </div>
    </div>
    <% } %>
    <% } %>
</div>

<div class="card">
    <h3>项目完成度（期中评估）</h3>
    <div class="muted mb" style="font-size:12px">
        完成度取自组长在周报中填报的「本周累计完成度」，系统按项目最新一周的填报生成，不对周报正文做任何推断；
        任务完成率由任务台账自动统计，仅作口径对照，不参与完成度计算。
    </div>
    <% if (progressRows.isEmpty()) { %>
    <div class="empty">当前没有进行中或暂停的项目。</div>
    <% } else { %>
    <table class="grid">
        <thead>
        <tr>
            <th>项目编号</th><th>项目名称</th><th>负责人</th><th>完成度</th>
            <th>任务完成率</th><th>偏差</th><th>上报周次</th><th>上报人</th>
        </tr>
        </thead>
        <tbody>
        <% for (Map<String, String> x : progressRows) {
            String prS = x.get("progress") == null ? "" : x.get("progress");
            double own = -1;
            try { if (!prS.trim().isEmpty()) own = Double.parseDouble(prS); } catch (Exception ignore) { }
            long tAll = 0, tDone = 0;
            try { tAll = Long.parseLong(x.get("task_all")); } catch (Exception ignore) { }
            try { tDone = Long.parseLong(x.get("task_done")); } catch (Exception ignore) { }
            double taskRate = tAll == 0 ? -1 : tDone * 100.0 / tAll;
        %>
        <tr>
            <td class="mono"><%= h(x.get("project_no")) %></td>
            <td><a href="<%= ctx %>/project?action=view&id=<%= x.get("project_id") %>"><%= h(x.get("project_name")) %></a></td>
            <td><%= h(x.get("owner_name")) %></td>
            <td class="nowrap">
                <% if (own < 0) { %>
                <span class="badge badge-rejected">未上报</span>
                <% } else { %>
                <div class="bar-track" style="width:70px;display:inline-block;vertical-align:middle"><div class="bar-fill" style="width:<%= (int) Math.min(100, own) %>%"></div></div>
                <span class="mono" style="margin-left:6px"><%= df.format(own) %>%</span>
                <% } %>
            </td>
            <td class="nowrap">
                <% if (taskRate < 0) { %>
                <span class="muted">无任务</span>
                <% } else { %>
                <%= (int) Math.round(taskRate) %>% <span class="muted">（<%= tDone %>/<%= tAll %>）</span>
                <% } %>
            </td>
            <td class="nowrap">
                <% if (own < 0 || taskRate < 0) { %>
                <span class="muted">—</span>
                <% } else {
                    double dv = own - taskRate;
                %>
                <span class="<%= Math.abs(dv) >= 20 ? "tag" : "" %>"><%= dv > 0 ? "+" : "" %><%= df.format(dv) %> pp</span>
                <% } %>
            </td>
            <td class="mono"><%= own < 0 ? "—" : h(x.get("last_week")) %></td>
            <td><%= own < 0 ? "—" : h(x.get("reporter_name")) %></td>
        </tr>
        <% } %>
        </tbody>
    </table>
    <% } %>
</div>

<div class="card" id="progressTrend">
    <div class="flex" style="justify-content:space-between;align-items:flex-start;gap:12px;flex-wrap:wrap">
        <div style="flex:1 1 420px;min-width:0">
            <h3 style="margin:0">完成度周次趋势</h3>
            <div class="muted" style="font-size:12px;margin-top:4px">
                按周报填报的「本周累计完成度」绘制，仅取已提交/已审核记录；同周同项目只计一次（负责人优先）。
                灰色虚线表示中间周次无填报，仅作位置连接，不代表实测值。本图不做项目状态过滤，已完成项目的历史填报同样计入，
                因此与上方「期中评估」表（仅统计在办项目）口径略有差异；全局平均的参与项目数也可能逐周变化，
                请结合悬停提示中的项目数判断可比性。
            </div>
        </div>
        <form method="get" action="<%= ctx %>/weekly" class="flex" style="gap:8px;align-items:center;flex:none">
            <input type="hidden" name="action" value="stat">
            <input type="hidden" name="weekNo" value="<%= h(weekNo) %>">
            <select name="trendPid" class="btn" style="height:32px;padding:0 6px" onchange="this.form.submit()">
                <option value=""<%= trendPid.isEmpty() ? " selected" : "" %>>全部项目（算术平均）</option>
                <% for (Map<String, String> pe : pOpts) { %>
                <option value="<%= h(pe.get("id")) %>"<%= pe.get("id").equals(trendPid) ? " selected" : "" %>><%= h(pe.get("project_no")) %> <%= h(pe.get("name")) %></option>
                <% } %>
            </select>
            <select name="trendWeeks" class="btn" style="height:32px;padding:0 6px" onchange="this.form.submit()">
                <option value="6"<%= trendWeeks == 6 ? " selected" : "" %>>近 6 周</option>
                <option value="12"<%= trendWeeks == 12 ? " selected" : "" %>>近 12 周</option>
                <option value="26"<%= trendWeeks == 26 ? " selected" : "" %>>近 26 周</option>
            </select>
        </form>
    </div>

    <div class="muted" style="font-size:12px;margin:10px 0 0">
        当前口径：<b><%= h(trendName) %></b>；
        近 <%= trendWeeks %> 周内有填报 <b><%= pFilled %></b> 周<% if (pFilled > 0) { %>，
        最新 <b><%= h(pLastWeek) %></b> 为 <b><%= df.format(pLast) %>%</b><% } %>。
    </div>

    <% if (pFilled == 0) { %>
    <div class="empty">所选范围内没有已提交的完成度填报，趋势图暂无可绘制数据。</div>
    <% } else { %>
    <svg viewBox="0 0 720 252" style="width:100%;height:auto;display:block;margin-top:6px" role="img"
         aria-label="完成度随周次变化的趋势图">
        <defs>
            <linearGradient id="pgFill" x1="0" y1="0" x2="0" y2="1">
                <stop offset="0%" stop-color="#2563eb" stop-opacity="0.18"/>
                <stop offset="100%" stop-color="#2563eb" stop-opacity="0.01"/>
            </linearGradient>
        </defs>
        <%= pGridY %>
        <%= pGridX %>
        <%= pArea %>
        <path d="<%= pSolid %>" fill="none" stroke="#2563eb" stroke-width="2.2"
              stroke-linejoin="round" stroke-linecap="round"/>
        <path d="<%= pDashed %>" fill="none" stroke="#93b4f5" stroke-width="2" stroke-dasharray="5 4"/>
        <%= pDots %>
        <%= pLabelsY %>
        <%= pLabelsX %>
    </svg>
    <% } %>
</div>

<div class="card">
    <h3>近 6 周提交趋势</h3>
    <% if (trend.isEmpty()) { %>
    <div class="empty">暂无数据。</div>
    <% } else { %>
    <% for (Map<String, String> t : trend) {
        long done = 0, tot = 0;
        try { done = Long.parseLong(t.get("done_cnt")); } catch (Exception ignore) { }
        try { tot = Long.parseLong(t.get("due_cnt")); } catch (Exception ignore) { }
        int pct = tot == 0 ? 0 : (int) Math.min(100, Math.round(done * 100.0 / tot));
    %>
    <div class="bar-row">
        <div class="bar-label mono"><%= h(t.get("week_no")) %></div>
        <div class="bar-track"><div class="bar-fill" style="width:<%= pct %>%"></div></div>
        <div class="bar-num"><%= done %>/<%= tot %></div>
    </div>
    <% } %>
    <% } %>
</div>

<div class="card">
    <h3>未交名单（<%= missing.size() %> 人）</h3>
    <% if (missing.isEmpty()) { %>
    <div class="empty">该周全部成员均已提交。</div>
    <% } else { %>
    <table class="grid">
        <thead><tr><th>项目编号</th><th>项目名称</th><th>应交人</th><th>周次</th><th>状态</th><th>操作</th></tr></thead>
        <tbody>
        <% for (Map<String, String> m : missing) { %>
        <tr>
            <td class="mono"><%= h(m.get("project_no")) %></td>
            <td><%= h(m.get("project_name")) %></td>
            <td><%= h(m.get("user_name")) %></td>
            <td class="mono"><%= h(weekNo) %></td>
            <td><span class="badge badge-rejected">未交</span></td>
            <td class="ops">
                <a class="btn btn-sm" href="<%= ctx %>/weekly?action=list&projectId=<%= m.get("project_id") %>&userId=<%= m.get("user_id") %>&weekNo=<%= h(weekNo) %>">查看记录</a>
            </td>
        </tr>
        <% } %>
        </tbody>
    </table>
    <% } %>
</div>
<%@ include file="/WEB-INF/inc/foot.jspf" %>
