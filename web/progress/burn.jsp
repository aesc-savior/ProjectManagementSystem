<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="java.util.*,java.time.*,java.time.temporal.ChronoUnit" %>
<% String pageTitle = "燃尽/燃起图"; String active = "progress"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%!
    private LocalDate burnDate(Object v) {
        if (v == null) return null;
        try { return LocalDate.parse(String.valueOf(v).trim()); } catch (Exception e) { return null; }
    }

    private double burnNum(Object v) {
        if (v == null) return 0;
        try { return Double.parseDouble(String.valueOf(v)); } catch (Exception e) { return 0; }
    }

    private int burnY(double v, double maxY, int top, int plotH) {
        if (v < 0) v = 0;
        if (v > maxY) v = maxY;
        return top + (int) Math.round((maxY - v) / maxY * plotH);
    }

    private int burnX(LocalDate d, LocalDate start, LocalDate end, int days, int left, int plotW) {
        if (days <= 1) return left + plotW / 2;
        long idx = ChronoUnit.DAYS.between(start, d);
        return left + (int) Math.round(idx * 1.0 * plotW / (days - 1));
    }

    private String burnSvg(List<Map<String, String>> snaps, LocalDate start, LocalDate end,
                           double total, boolean up) {
        int W = 760, H = 300, L = 54, R = 22, T = 26, B = 42;
        int plotW = W - L - R, plotH = H - T - B;
        int days = (int) ChronoUnit.DAYS.between(start, end) + 1;
        if (days < 1) days = 1;

        double maxY = total;
        for (Map<String, String> r : snaps) {
            LocalDate d = burnDate(r.get("snap_date"));
            if (d == null || d.isBefore(start) || d.isAfter(end)) continue;
            double v = up ? burnNum(r.get("done_hours")) : burnNum(r.get("remaining_hours"));
            if (v > maxY) maxY = v;
        }
        if (maxY <= 0) maxY = 1;

        StringBuilder sb = new StringBuilder();
        sb.append("<svg width=\"").append(W).append("\" height=\"").append(H)
                .append("\" viewBox=\"0 0 ").append(W).append(" ").append(H)
                .append("\" style=\"display:block;font-family:Arial,'Microsoft YaHei',sans-serif;font-size:11px;\">");
        sb.append("<rect x=\"0\" y=\"0\" width=\"").append(W).append("\" height=\"").append(H)
                .append("\" fill=\"#ffffff\"/>");

        for (int i = 0; i <= 4; i++) {
            double val = maxY * (4 - i) / 4.0;
            int y = (int) Math.round(T + plotH * i / 4.0);
            sb.append("<line x1=\"").append(L).append("\" y1=\"").append(y)
                    .append("\" x2=\"").append(W - R).append("\" y2=\"").append(y)
                    .append("\" stroke=\"#e2e8f0\"/>");
            sb.append("<text x=\"").append(L - 6).append("\" y=\"").append(y + 4)
                    .append("\" text-anchor=\"end\" fill=\"#64748b\">")
                    .append(String.format(Locale.US, "%.1f", val)).append("</text>");
        }

        sb.append("<line x1=\"").append(L).append("\" y1=\"").append(T + plotH)
                .append("\" x2=\"").append(W - R).append("\" y2=\"").append(T + plotH)
                .append("\" stroke=\"#94a3b8\"/>");
        sb.append("<text x=\"").append(L).append("\" y=\"").append(T + plotH + 18)
                .append("\" fill=\"#64748b\">").append(start).append("</text>");
        if (days > 1) {
            LocalDate mid = start.plusDays((days - 1) / 2);
            sb.append("<text x=\"").append(L + plotW / 2).append("\" y=\"").append(T + plotH + 18)
                    .append("\" text-anchor=\"middle\" fill=\"#64748b\">").append(mid).append("</text>");
        }
        sb.append("<text x=\"").append(W - R).append("\" y=\"").append(T + plotH + 18)
                .append("\" text-anchor=\"end\" fill=\"#64748b\">").append(end).append("</text>");

        double ideal0 = up ? 0 : total;
        double ideal1 = up ? total : 0;
        sb.append("<line x1=\"").append(L).append("\" y1=\"")
                .append(burnY(ideal0, maxY, T, plotH)).append("\" x2=\"").append(W - R)
                .append("\" y2=\"").append(burnY(ideal1, maxY, T, plotH))
                .append("\" stroke=\"#94a3b8\" stroke-width=\"1.5\" stroke-dasharray=\"6 4\"/>");

        StringBuilder pts = new StringBuilder();
        for (Map<String, String> r : snaps) {
            LocalDate d = burnDate(r.get("snap_date"));
            if (d == null || d.isBefore(start) || d.isAfter(end)) continue;
            double v = up ? burnNum(r.get("done_hours")) : burnNum(r.get("remaining_hours"));
            int x = burnX(d, start, end, days, L, plotW);
            int y = burnY(v, maxY, T, plotH);
            pts.append(x).append(",").append(y).append(" ");
            sb.append("<circle cx=\"").append(x).append("\" cy=\"").append(y)
                    .append("\" r=\"3\" fill=\"#2563eb\"><title>")
                    .append(d).append("：").append(String.format(Locale.US, "%.1f", v))
                    .append(" h</title></circle>");
        }
        if (pts.length() > 0) {
            sb.append("<polyline points=\"").append(pts)
                    .append("\" fill=\"none\" stroke=\"#2563eb\" stroke-width=\"2\"/>");
        }

        sb.append("<text x=\"").append(L).append("\" y=\"16\" fill=\"#64748b\">虚线：理想趋势</text>");
        sb.append("<text x=\"").append(L + 140).append("\" y=\"16\" fill=\"#2563eb\">实线：快照实际</text>");
        sb.append("</svg>");
        return sb.toString();
    }
%>
<%
    List<Map<String, String>> projects =
            (List<Map<String, String>>) request.getAttribute("projects");
    if (projects == null) projects = new ArrayList<Map<String, String>>();
    List<Map<String, String>> snaps =
            (List<Map<String, String>>) request.getAttribute("snapshots");
    if (snaps == null) snaps = new ArrayList<Map<String, String>>();
    Map<String, String> project =
            (Map<String, String>) request.getAttribute("project");
    Map<String, Object> summary =
            (Map<String, Object>) request.getAttribute("summary");
    String projectId = (String) request.getAttribute("projectId");
    if (projectId == null) projectId = "";
    String empty = (String) request.getAttribute("empty");
    String today = (String) request.getAttribute("today");
    if (today == null) today = "";

    LocalDate start = project == null ? null : burnDate(project.get("start_date"));
    LocalDate end = project == null ? null : burnDate(project.get("end_date"));
    if (!snaps.isEmpty()) {
        LocalDate f = burnDate(snaps.get(0).get("snap_date"));
        LocalDate l = burnDate(snaps.get(snaps.size() - 1).get("snap_date"));
        if (start == null) start = f;
        if (end == null) end = l;
    }
    if (start == null && !today.isEmpty()) start = burnDate(today);
    if (start == null) start = LocalDate.now();
    if (end == null) end = start;
    if (end.isBefore(start)) end = start;

    double total = 0;
    if (!snaps.isEmpty()) {
        total = burnNum(snaps.get(snaps.size() - 1).get("total_hours"));
    }
    if (total <= 0 && summary != null) total = burnNum(summary.get("totalHours"));
%>

<div class="page-title">
    <div>
        <h2>燃尽/燃起图</h2>
        <div class="sub">
            <% if (project != null) { %>
            <%= h(project.get("name")) %>：剩余工时与已完成工时趋势（基于每日快照）
            <% } else { %>
            选择项目查看进度趋势。
            <% } %>
        </div>
    </div>
    <div class="flex">
        <a class="btn" href="<%= ctx %>/progress?action=overview&projectId=<%= h(projectId) %>">返回进度</a>
        <a class="btn" href="<%= ctx %>/progress?action=report&projectId=<%= h(projectId) %>">进度报告</a>
    </div>
</div>

<div class="card">
    <form class="filters" method="get" action="<%= ctx %>/progress">
        <input type="hidden" name="action" value="burn">
        <div class="field grow">
            <label>项目</label>
            <select name="projectId" onchange="this.form.submit()">
                <% for (Map<String, String> p : projects) { %>
                <option value="<%= p.get("id") %>" <%= p.get("id").equals(projectId) ? "selected" : "" %>>
                    <%= h(p.get("name")) %>
                </option>
                <% } %>
            </select>
        </div>
    </form>
</div>

<% if (empty != null) { %>
<div class="card"><div class="empty"><%= h(empty) %></div></div>
<% } else if (snaps.isEmpty()) { %>
<div class="card"><div class="empty">
    暂无进度快照，燃尽/燃起图需要每日快照数据。请项目经理先在“进度报告”页点“生成今日快照”。
</div></div>
<% } else { %>
<div class="card">
    <h3>燃尽图（剩余工时）</h3>
    <div style="overflow-x:auto;"><%= burnSvg(snaps, start, end, total, false) %></div>
</div>
<div class="card">
    <h3>燃起图（已完成工时）</h3>
    <div style="overflow-x:auto;"><%= burnSvg(snaps, start, end, total, true) %></div>
</div>
<% } %>

<%@ include file="/WEB-INF/inc/foot.jspf" %>