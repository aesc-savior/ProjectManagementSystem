<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="java.util.*,java.time.*,java.time.temporal.ChronoUnit" %>
<% String pageTitle = "进度甘特图"; String active = "progress"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%!
    private LocalDate ganttDate(Object v) {
        if (v == null) return null;
        String s = String.valueOf(v).trim();
        if (s.isEmpty()) return null;
        try {
            return LocalDate.parse(s);
        } catch (Exception e) {
            return null;
        }
    }

    private String ganttShort(String s) {
        if (s == null) return "";
        s = s.trim();
        return s.length() > 18 ? s.substring(0, 18) + "…" : s;
    }

    private String ganttFill(String st) {
        if ("DONE".equals(st)) return "#dcfce7";
        if ("DOING".equals(st)) return "#dbeafe";
        if ("PAUSED".equals(st)) return "#fef3c7";
        if ("CANCELED".equals(st)) return "#f1f5f9";
        return "#ffffff";
    }

    private String ganttStroke(String st) {
        if ("DONE".equals(st)) return "#16a34a";
        if ("DOING".equals(st)) return "#2563eb";
        if ("PAUSED".equals(st)) return "#d97706";
        if ("CANCELED".equals(st)) return "#94a3b8";
        return "#cbd5e1";
    }
%>
<%
    List<Map<String, Object>> rows =
            (List<Map<String, Object>>) request.getAttribute("rows");
    List<Map<String, String>> edges =
            (List<Map<String, String>>) request.getAttribute("edges");
    List<Map<String, String>> projects =
            (List<Map<String, String>>) request.getAttribute("projects");
    Map<String, String> project =
            (Map<String, String>) request.getAttribute("project");
    String projectId = (String) request.getAttribute("projectId");
    String today = (String) request.getAttribute("today");
    String empty = (String) request.getAttribute("empty");
    Boolean ganttCanManage = (Boolean) request.getAttribute("canManage");
    Set<String> criticalIds = (Set<String>) request.getAttribute("criticalIds");
    if (criticalIds == null) {
        criticalIds = new HashSet<String>();
    }
    Integer criticalCount = (Integer) request.getAttribute("criticalCount");
    Integer criticalDays = (Integer) request.getAttribute("criticalDays");

    if (rows == null) rows = new ArrayList<Map<String, Object>>();
    if (edges == null) edges = new ArrayList<Map<String, String>>();
    if (projects == null) projects = new ArrayList<Map<String, String>>();
    if (project == null) project = new HashMap<String, String>();
    if (projectId == null) projectId = "";
    if (today == null) today = "";

    LocalDate min = null;
    LocalDate max = null;
    for (Map<String, Object> r : rows) {
        LocalDate s = ganttDate(r.get("start_date"));
        LocalDate e = ganttDate(r.get("due_date"));
        if (s == null && e == null) continue;
        if (s == null) s = e;
        if (e == null) e = s;
        if (e.isBefore(s)) e = s;
        if (min == null || s.isBefore(min)) min = s;
        if (max == null || e.isAfter(max)) max = e;
    }

    int totalDays = min == null ? 0
            : (int) ChronoUnit.DAYS.between(min, max) + 1;
    int dayW = totalDays > 120 ? 12 : (totalDays > 45 ? 18 : 26);
    int chartX = 320;
    int top = 64;
    int rowH = 42;
    int barH = 18;
    int width = chartX + totalDays * dayW + 24;
    int height = top + rows.size() * rowH + 24;

    Map<String, int[]> bars = new HashMap<String, int[]>();
    for (int i = 0; i < rows.size(); i++) {
        Map<String, Object> r = rows.get(i);
        LocalDate s = ganttDate(r.get("start_date"));
        LocalDate e = ganttDate(r.get("due_date"));
        if (s == null && e == null) continue;
        if (s == null) s = e;
        if (e == null) e = s;
        if (e.isBefore(s)) e = s;
        int x = chartX + (int) ChronoUnit.DAYS.between(min, s) * dayW;
        int w = (int) ChronoUnit.DAYS.between(s, e) * dayW + dayW;
        int y = top + i * rowH + (rowH - barH) / 2;
        bars.put(String.valueOf(r.get("id")), new int[]{x, y, w});
    }

    LocalDate todayDate = ganttDate(today);
    int todayIdx = -1;
    if (todayDate != null && min != null
            && !todayDate.isBefore(min) && !todayDate.isAfter(max)) {
        todayIdx = (int) ChronoUnit.DAYS.between(min, todayDate);
    }
%>
<div class="page-title">
    <div>
        <h2>进度甘特图</h2>
        <div class="sub">
            <% if (project.get("name") != null) { %>
            <%= h(project.get("name")) %>：任务时间线、进度与依赖关系（只读）。
            <% } else { %>
            选择项目查看甘特图。
            <% } %>
            <% if (criticalCount != null) { %>
            · 关键路径 <%= criticalCount %> 个任务，总工期 <%= criticalDays %> 天
            <% } %>
        </div>
    </div>
    <a class="btn" href="<%= ctx %>/progress?action=overview&projectId=<%= h(projectId) %>">返回进度</a>
</div>

<div class="card">
    <form class="filters" method="get" action="<%= ctx %>/progress">
        <input type="hidden" name="action" value="gantt">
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
<% } else { %>
<div class="card">
    <% if (rows.isEmpty()) { %>
    <div class="empty">该项目还没有任务</div>
    <% } else if (min == null) { %>
    <div class="empty">任务还没有设置开始/截止日期</div>
    <% } else { %>
    <div class="sub" style="margin-bottom:8px;">
        颜色：待开始 / 进行中 / 暂停 / 已完成 / 已取消；红框 = 延期或关键路径；蓝条 = 实际进度；拖拽叶子任务条调整日期。
    </div>
    <div id="ganttWrap"
         data-project-id="<%= h(projectId) %>"
         data-day-w="<%= dayW %>"
         data-min="<%= min == null ? "" : min.toString() %>"
         data-can-manage="<%= Boolean.TRUE.equals(ganttCanManage) ? "1" : "0" %>"
         style="overflow-x:auto;">
        <svg id="ganttSvg" width="<%= width %>" height="<%= height %>"
             viewBox="0 0 <%= width %> <%= height %>"
             xmlns="http://www.w3.org/2000/svg"
             style="display:block;font-family:Arial,'Microsoft YaHei',sans-serif;font-size:12px;">
            <defs>
                <marker id="ganttArrow" viewBox="0 0 10 10" refX="9" refY="5"
                        markerWidth="7" markerHeight="7" orient="auto-start-reverse">
                    <path d="M 0 0 L 10 5 L 0 10 z" fill="#64748b"/>
                </marker>
            </defs>

            <rect x="0" y="0" width="<%= width %>" height="<%= height %>" fill="#ffffff"/>
            <rect x="0" y="0" width="<%= width %>" height="<%= top %>" fill="#f8fafc"/>

            <%
                for (int i = 0; i < rows.size(); i++) {
                    int y = top + i * rowH;
            %>
            <rect x="0" y="<%= y %>" width="<%= width %>" height="<%= rowH %>"
                  fill="<%= i % 2 == 0 ? "#ffffff" : "#f8fafc" %>"/>
            <line x1="0" y1="<%= y %>" x2="<%= width %>" y2="<%= y %>" stroke="#e2e8f0"/>
            <%
                }
                for (int i = 0; i < totalDays; i++) {
                    LocalDate d = min.plusDays(i);
                    int x = chartX + i * dayW;
                    if (d.getDayOfWeek().getValue() >= 6) {
            %>
            <rect x="<%= x %>" y="<%= top %>" width="<%= dayW %>" height="<%= height - top %>"
                  fill="#f8fafc" opacity="0.7"/>
            <%
                }
                if (dayW >= 18) {
            %>
            <line x1="<%= x %>" y1="<%= top %>" x2="<%= x %>" y2="<%= height %>"
                  stroke="#eef2f7"/>
            <%
            } else if (i % 7 == 0) {
            %>
            <line x1="<%= x %>" y1="<%= top %>" x2="<%= x %>" y2="<%= height %>"
                  stroke="#eef2f7"/>
            <%
                    }
                }
                String lastMonth = "";
                for (int i = 0; i < totalDays; i++) {
                    LocalDate d = min.plusDays(i);
                    String ym = d.getYear() + "-" + String.format("%02d", d.getMonthValue());
                    if (!ym.equals(lastMonth)) {
                        int x = chartX + i * dayW;
                        LocalDate monthEnd = d.withDayOfMonth(d.lengthOfMonth());
                        int span = (int) ChronoUnit.DAYS.between(d, monthEnd) + 1;
                        if (i + span > totalDays) span = totalDays - i;
                        lastMonth = ym;
            %>
            <line x1="<%= x %>" y1="0" x2="<%= x %>" y2="<%= height %>" stroke="#cbd5e1"/>
            <text x="<%= x + 4 %>" y="18" fill="#334155" font-weight="bold">
                <%= d.getYear() %>-<%= String.format("%02d", d.getMonthValue()) %>
            </text>
            <%
                }
                if (dayW >= 18 || i % 7 == 0) {
            %>
            <text x="<%= chartX + i * dayW + dayW / 2 %>" y="48"
                  text-anchor="middle" fill="#64748b">
                <%= d.getDayOfMonth() %>
            </text>
            <%
                    }
                }
                if (todayIdx >= 0) {
                    int tx = chartX + todayIdx * dayW + dayW / 2;
            %>
            <line x1="<%= tx %>" y1="<%= top %>" x2="<%= tx %>" y2="<%= height %>"
                  stroke="#ef4444" stroke-dasharray="4 4"/>
            <text x="<%= tx %>" y="<%= top - 6 %>" text-anchor="middle"
                  fill="#ef4444" font-size="11">今天</text>
            <%
                }
            %>

            <%
                for (Map<String, String> e : edges) {
                    int[] pre = bars.get(e.get("pre_task_id"));
                    int[] cur = bars.get(e.get("task_id"));
                    if (pre == null || cur == null) continue;
                    String type = e.get("dep_type") == null ? "FS" : e.get("dep_type");
                    boolean ss = "SS".equals(type);
                    boolean ff = "FF".equals(type);
                    boolean sf = "SF".equals(type);
                    int sx = (ss || sf) ? pre[0] : pre[0] + pre[2];
                    int ex = (ff || sf) ? cur[0] + cur[2] : cur[0];
                    int sy = pre[1] + barH / 2;
                    int ey = cur[1] + barH / 2;
                    int bend = Math.max(18, Math.abs(ex - sx) / 2);
                    String path = "M " + sx + " " + sy
                            + " C " + (sx + (ex >= sx ? bend : -bend)) + " " + sy + ", "
                            + (ex - (ex >= sx ? bend : -bend)) + " " + ey + ", "
                            + ex + " " + ey;
            %>
            <path d="<%= path %>" fill="none" stroke="#64748b" stroke-width="1.2"
                  marker-end="url(#ganttArrow)" opacity="0.75"/>
            <%
                }
                for (int i = 0; i < rows.size(); i++) {
                    Map<String, Object> r = rows.get(i);
                    String id = String.valueOf(r.get("id"));
                    int level = r.get("level") == null ? 0
                            : ((Integer) r.get("level")).intValue();
                    int y = top + i * rowH;
                    String st = (String) r.get("status");
                    int[] b = bars.get(id);
            %>
            <text x="<%= 10 + level * 14 %>" y="<%= y + 26 %>"
                  fill="#334155" font-size="12">
                <%= h(ganttShort(String.valueOf(r.get("title")))) %>
            </text>
            <%
                if (b == null) {
            %>
            <text x="<%= chartX + 6 %>" y="<%= y + 26 %>" fill="#94a3b8" font-size="11">未设置日期</text>
            <%
            } else {
                double prog = 0;
                Object av = r.get("actual");
                if (av instanceof Number) {
                    prog = ((Number) av).doubleValue();
                }
                if (prog < 0) prog = 0;
                if (prog > 100) prog = 100;
                int overdue = 0;
                Object ov = r.get("overdue");
                if (ov instanceof Number) {
                    overdue = ((Number) ov).intValue();
                }
                int fillW = (int) Math.round(b[2] * prog / 100.0);
                boolean leaf = Boolean.TRUE.equals(r.get("leaf"));
                boolean critical = criticalIds.contains(id);
                LocalDate gs = ganttDate(r.get("start_date"));
                LocalDate ge = ganttDate(r.get("due_date"));
                if (gs == null) gs = ge;
                if (ge == null) ge = gs;
            %>
            <rect class="gantt-bar"
                  data-task-id="<%= id %>"
                  data-start="<%= gs %>"
                  data-due="<%= ge %>"
                  data-leaf="<%= leaf ? "1" : "0" %>"
                  data-orig-x="<%= b[0] %>"
                  x="<%= b[0] %>" y="<%= b[1] %>" width="<%= b[2] %>" height="<%= barH %>"
                  rx="4" fill="<%= ganttFill(st) %>"
                  stroke="<%= (overdue > 0 || critical) ? "#dc2626" : ganttStroke(st) %>"
                  stroke-width="<%= (overdue > 0 || critical) ? 2 : 1 %>"
                  style="cursor:<%= (Boolean.TRUE.equals(ganttCanManage) && leaf) ? "grab" : "default" %>"/>
            <rect x="<%= b[0] %>" y="<%= b[1] %>" width="<%= fillW %>" height="<%= barH %>"
                  rx="4" fill="#2563eb" opacity="0.35" pointer-events="none"/>
            <text x="<%= b[0] + b[2] / 2 %>" y="<%= b[1] + 13 %>"
                  text-anchor="middle" fill="#1e293b" font-size="10" pointer-events="none">
                <%= Math.round(prog) %>%
            </text>
            <%
                    }
                }
            %>
        </svg>
        <script>
            (function () {
                var wrap = document.getElementById('ganttWrap');
                var svg = document.getElementById('ganttSvg');
                if (!wrap || !svg || wrap.getAttribute('data-can-manage') !== '1') return;
                var dayW = parseInt(wrap.getAttribute('data-day-w'), 10);
                var projectId = wrap.getAttribute('data-project-id');
                var drag = null;

                function parseDate(s) {
                    var p = s.split('-');
                    return new Date(Date.UTC(+p[0], +p[1] - 1, +p[2]));
                }
                function addDays(s, n) {
                    var d = parseDate(s);
                    d.setUTCDate(d.getUTCDate() + n);
                    return d.toISOString().slice(0, 10);
                }
                function onMove(ev) {
                    if (!drag) return;
                    var days = Math.round((ev.clientX - drag.startX) / dayW);
                    drag.days = days;
                    drag.bar.setAttribute('x', drag.origX + days * dayW);
                }
                function onUp() {
                    if (!drag) return;
                    document.removeEventListener('mousemove', onMove);
                    document.removeEventListener('mouseup', onUp);
                    var d = drag;
                    drag = null;
                    if (d.days === 0) return;
                    var body = 'action=moveTask&projectId=' + encodeURIComponent(projectId)
                        + '&taskId=' + encodeURIComponent(d.bar.getAttribute('data-task-id'))
                        + '&startDate=' + encodeURIComponent(addDays(d.start, d.days))
                        + '&dueDate=' + encodeURIComponent(addDays(d.due, d.days));
                    var xhr = new XMLHttpRequest();
                    xhr.open('POST', '<%= ctx %>/progress', true);
                    xhr.setRequestHeader('Content-Type', 'application/x-www-form-urlencoded;charset=UTF-8');
                    xhr.setRequestHeader('X-Requested-With', 'XMLHttpRequest');
                    xhr.onreadystatechange = function () {
                        if (xhr.readyState !== 4) return;
                        var res = {};
                        try { res = JSON.parse(xhr.responseText); } catch (e) {}
                        if (!res.ok) {
                            alert(res.msg || '日期保存失败，已恢复');
                        }
                        location.reload();
                    };
                    xhr.send(body);
                }
                function onDown(ev) {
                    var bar = ev.currentTarget;
                    if (bar.getAttribute('data-leaf') !== '1') return;
                    ev.preventDefault();
                    drag = {
                        bar: bar,
                        startX: ev.clientX,
                        origX: parseFloat(bar.getAttribute('data-orig-x')),
                        start: bar.getAttribute('data-start'),
                        due: bar.getAttribute('data-due'),
                        days: 0
                    };
                    document.addEventListener('mousemove', onMove);
                    document.addEventListener('mouseup', onUp);
                }
                var bars = svg.querySelectorAll('rect.gantt-bar');
                for (var i = 0; i < bars.length; i++) {
                    bars[i].addEventListener('mousedown', onDown);
                }
            })();
        </script>
    </div>
    <% } %>
</div>
<% } %>
<%@ include file="/WEB-INF/inc/foot.jspf" %>