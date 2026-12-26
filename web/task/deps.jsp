<!-- 任务依赖 -->
<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="java.util.*" %>
<% String pageTitle = "任务依赖"; String active = "task"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%!
    private String depShort(String s) {
        if (s == null) return "";
        s = s.trim();
        return s.length() > 12 ? s.substring(0, 12) + "…" : s;
    }
    private String depFill(String st) {
        if ("DONE".equals(st)) return "#dcfce7";
        if ("DOING".equals(st)) return "#dbeafe";
        if ("PAUSED".equals(st)) return "#fef3c7";
        if ("CANCELED".equals(st)) return "#f1f5f9";
        return "#ffffff";
    }
    private String depStroke(String st) {
        if ("DONE".equals(st)) return "#16a34a";
        if ("DOING".equals(st)) return "#2563eb";
        if ("PAUSED".equals(st)) return "#d97706";
        if ("CANCELED".equals(st)) return "#94a3b8";
        return "#cbd5e1";
    }
%>
<%
    List<Map<String, String>> nodes =
            (List<Map<String, String>>) request.getAttribute("nodes");
    List<Map<String, String>> edges =
            (List<Map<String, String>>) request.getAttribute("edges");
    List<Map<String, String>> parallel =
            (List<Map<String, String>>) request.getAttribute("parallel");
    List<Map<String, String>> projects =
            (List<Map<String, String>>) request.getAttribute("projects");
    Map<String, String> project =
            (Map<String, String>) request.getAttribute("project");
    String projectId = (String) request.getAttribute("projectId");
    String taskId = (String) request.getAttribute("taskId");
    boolean canManage = Boolean.TRUE.equals(request.getAttribute("canManage"));
    if (nodes == null) nodes = new ArrayList<Map<String, String>>();
    if (edges == null) edges = new ArrayList<Map<String, String>>();
    if (parallel == null) parallel = new ArrayList<Map<String, String>>();
    if (projects == null) projects = new ArrayList<Map<String, String>>();
    if (project == null) project = new HashMap<String, String>();
    if (projectId == null) projectId = "";
    if (taskId == null) taskId = "";

    String projectName = project.get("name") == null ? "" : project.get("name");
    String selectedTitle = "";
    for (Map<String, String> n : nodes) {
        if (n.get("id").equals(taskId)) selectedTitle = n.get("title");
    }

    // 按 level 分组，同一层横向排；同层无连线即可并行
    Map<Integer, List<Map<String, String>>> byLevel =
            new TreeMap<Integer, List<Map<String, String>>>();
    for (Map<String, String> n : nodes) {
        int lv = 0;
        try {
            lv = Integer.parseInt(n.get("level"));
        } catch (Exception ignored) {
        }
        List<Map<String, String>> list = byLevel.get(lv);
        if (list == null) {
            list = new ArrayList<Map<String, String>>();
            byLevel.put(lv, list);
        }
        list.add(n);
    }

    int nodeW = 170, nodeH = 48, gapX = 76, gapY = 24, pad = 28;
    int cols = byLevel.size();
    int maxRows = 1;
    for (List<Map<String, String>> list : byLevel.values()) {
        if (list.size() > maxRows) maxRows = list.size();
    }
    int width = pad * 2 + cols * nodeW + Math.max(0, cols - 1) * gapX;
    int height = pad * 2 + maxRows * nodeH + Math.max(0, maxRows - 1) * gapY + 10;

    Map<String, int[]> pos = new HashMap<String, int[]>();
    int col = 0;
    for (Map.Entry<Integer, List<Map<String, String>>> en : byLevel.entrySet()) {
        int row = 0;
        for (Map<String, String> n : en.getValue()) {
            int x = pad + col * (nodeW + gapX);
            int y = pad + row * (nodeH + gapY);
            pos.put(n.get("id"), new int[]{x, y});
            row++;
        }
        col++;
    }
%>
<div class="page-title">
    <div>
        <h2>任务依赖</h2>
        <div class="sub">
            <%= h(projectName) %>：共 <b><%= nodes.size() %></b> 个任务、
            <b><%= edges.size() %></b> 条依赖；箭头从“前置”指向“后置”。
        </div>
    </div>
    <a class="btn" href="<%= ctx %>/task?action=list&projectId=<%= h(projectId) %>">返回任务</a>
</div>

<div class="card">
    <form class="filters" method="get" action="<%= ctx %>/task">
        <input type="hidden" name="action" value="deps">
        <div class="field grow">
            <label>切换项目</label>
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

<div class="card">
    <div class="flex" style="justify-content:space-between;align-items:center">
        <h3>依赖关系图</h3>
        <span class="hint">同一层、没有连线的任务可并行；点击节点进入任务</span>
    </div>
    <% if (nodes.isEmpty()) { %>
    <div class="empty"></div>
    <% } else { %>
    <div style="overflow:auto;border:1px solid #e5e7eb;border-radius:8px;background:#fafafa">
        <svg width="<%= width %>" height="<%= height %>"
             viewBox="0 0 <%= width %> <%= height %>"
             style="min-width:100%;display:block">
            <defs>
                <marker id="depArrow" viewBox="0 0 10 10" refX="9" refY="5"
                        markerWidth="7" markerHeight="7" orient="auto-start-reverse">
                    <path d="M 0 0 L 10 5 L 0 10 z" fill="#64748b"/>
                </marker>
            </defs>

            <% for (Map<String, String> e : edges) {
                int[] a = pos.get(e.get("pre_task_id"));
                int[] b = pos.get(e.get("task_id"));
                if (a == null || b == null) continue;
                int x1 = a[0] + nodeW, y1 = a[1] + nodeH / 2;
                int x2 = b[0], y2 = b[1] + nodeH / 2;
                int mx = (x1 + x2) / 2;
            %>
            <path d="M <%= x1 %> <%= y1 %> C <%= mx %> <%= y1 %>, <%= mx %> <%= y2 %>, <%= x2 %> <%= y2 %>"
                  fill="none" stroke="#64748b" stroke-width="1.5" marker-end="url(#depArrow)"/>
            <text x="<%= mx %>" y="<%= (y1 + y2) / 2 - 6 %>"
                  text-anchor="middle" font-size="11" fill="#64748b">
                <%= h(e.get("dep_type")) %>
            </text>
            <% } %>

            <% for (Map<String, String> n : nodes) {
                int[] p = pos.get(n.get("id"));
                if (p == null) continue;
                String st = n.get("status");
            %>
            <a href="<%= ctx %>/task?action=editForm&amp;id=<%= n.get("id") %>">
                <rect x="<%= p[0] %>" y="<%= p[1] %>" width="<%= nodeW %>" height="<%= nodeH %>"
                      rx="8" fill="<%= depFill(st) %>" stroke="<%= depStroke(st) %>" stroke-width="1.5"/>
                <text x="<%= p[0] + 12 %>" y="<%= p[1] + 19 %>"
                      font-size="12" font-weight="600" fill="#111827">
                    <%= h(depShort(n.get("title"))) %>
                </text>
                <text x="<%= p[0] + 12 %>" y="<%= p[1] + 36 %>"
                      font-size="11" fill="#475569">
                    <%= h(n.get("assignee")) %> · <%= h(taskStatusText(st)) %>
                </text>
            </a>
            <% } %>
        </svg>
    </div>
    <% } %>
</div>

<div class="card">
    <h3>设置前置任务</h3>
    <% if (!canManage) { %>
    <div class="hint">只有项目经理/管理员可以维护依赖，成员可查看。</div>
    <% } else { %>
    <form method="post" action="<%= ctx %>/task?action=addDep" class="filters">
        <input type="hidden" name="projectId" value="<%= h(projectId) %>">
        <div class="field grow">
            <label>前置任务 *</label>
            <select name="preTaskId" required>
                <option value="">请选择</option>
                <% for (Map<String, String> n : nodes) { %>
                <option value="<%= n.get("id") %>"><%= h(n.get("title")) %></option>
                <% } %>
            </select>
        </div>
        <div class="field grow">
            <label>后置任务 *</label>
            <select name="taskId" required>
                <option value="">请选择</option>
                <% for (Map<String, String> n : nodes) { %>
                <option value="<%= n.get("id") %>" <%= n.get("id").equals(taskId) ? "selected" : "" %>>
                    <%= h(n.get("title")) %>
                </option>
                <% } %>
            </select>
        </div>
        <div class="field">
            <label>类型</label>
            <select name="depType">
                <option value="FS">完成-开始 FS</option>
                <option value="SS">开始-开始 SS</option>
                <option value="FF">完成-完成 FF</option>
                <option value="SF">开始-完成 SF</option>
            </select>
        </div>
        <div class="field">
            <label>滞后天数</label>
            <input type="number" name="lagDays" value="0" min="0" max="365">
        </div>
        <button class="btn btn-primary" type="submit">添加依赖</button>
    </form>
    <div class="hint">默认 FS：前置完成后，后置才能开始；类型目前只记录展示，不自动改日期。</div>
    <% } %>
</div>

<div class="card">
    <h3>依赖清单</h3>
    <% if (edges.isEmpty()) { %>
    <div class="empty"></div>
    <% } else { %>
    <table class="grid">
        <thead>
        <tr>
            <th>前置任务</th>
            <th>后置任务</th>
            <th>类型</th>
            <th>滞后</th>
            <th>创建人</th>
            <th>操作</th>
        </tr>
        </thead>
        <tbody>
        <% for (Map<String, String> e : edges) { %>
        <tr>
            <td><%= h(e.get("pre_title")) %></td>
            <td><%= h(e.get("task_title")) %></td>
            <td><span class="badge badge-normal"><%= h(e.get("dep_type")) %></span></td>
            <td><%= h(e.get("lag_days")) %> 天</td>
            <td><%= h(e.get("creator")) %></td>
            <td class="ops">
                <% if (canManage) { %>
                <form method="post" action="<%= ctx %>/task?action=removeDep"
                      onsubmit="return confirm('删除这条依赖？')">
                    <input type="hidden" name="projectId" value="<%= h(projectId) %>">
                    <input type="hidden" name="depId" value="<%= e.get("id") %>">
                    <button class="btn btn-sm btn-danger" type="submit">删除</button>
                </form>
                <% } else { %>
                <span class="muted">只读</span>
                <% } %>
            </td>
        </tr>
        <% } %>
        </tbody>
    </table>
    <% } %>
</div>

<div class="card">
    <h3>并行任务</h3>
    <form method="get" action="<%= ctx %>/task" class="filters">
        <input type="hidden" name="action" value="deps">
        <input type="hidden" name="projectId" value="<%= h(projectId) %>">
        <div class="field grow">
            <label>选择任务，查看与它没有依赖关系的任务</label>
            <select name="taskId">
                <option value="">请选择</option>
                <% for (Map<String, String> n : nodes) { %>
                <option value="<%= n.get("id") %>" <%= n.get("id").equals(taskId) ? "selected" : "" %>>
                    <%= h(n.get("title")) %>
                </option>
                <% } %>
            </select>
        </div>
        <button class="btn" type="submit">查看可并行任务</button>
    </form>

    <% if (taskId.isEmpty()) { %>
    <div class="hint">选择任务后，这里列出与它没有直接/间接依赖、可以并行安排的任务。</div>
    <% } else if (parallel.isEmpty()) { %>
    <div class="hint">《<%= h(selectedTitle) %>》暂时没有可并行任务：其他任务都与它有依赖关系。</div>
    <% } else { %>
    <div class="hint">《<%= h(selectedTitle) %>》可并行任务：</div>
    <table class="grid">
        <thead>
        <tr><th>任务</th><th>负责人</th><th>状态</th><th>截止日期</th></tr>
        </thead>
        <tbody>
        <% for (Map<String, String> n : parallel) { %>
        <tr>
            <td><a href="<%= ctx %>/task?action=editForm&amp;id=<%= n.get("id") %>"><%= h(n.get("title")) %></a></td>
            <td><%= h(n.get("assignee")) %></td>
            <td><span class="<%= taskStatusBadge(n.get("status")) %>"><%= h(taskStatusText(n.get("status"))) %></span></td>
            <td><%= h(n.get("due_date")) %></td>
        </tr>
        <% } %>
        </tbody>
    </table>
    <% } %>
</div>