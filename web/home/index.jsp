<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,java.util.*,java.text.DecimalFormat,pm.web.Web" %>
<% String pageTitle = "首页概览"; String active = "home"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%
    String uid = (String) session.getAttribute("uid");
    boolean all = isAdmin;
    long projCount = ProjectDao.countAll(uid, all);
    long taskTodo = Db.queryLong("select count(*) from pm_task t join pm_project p on p.id=t.project_id"
            + " where t.del_flag=0 and p.del_flag=0 and t.assignee_id=" + Db.esc(uid)
            + " and t.status in ('TODO','DOING')");
    long approvalPending = Db.queryLong("select count(*) from pm_approval where approver_id="
            + Db.esc(uid) + " and status='PENDING'");
    long fineUnpaid = Db.queryLong("select count(*) from pm_fine where user_id="
            + Db.esc(uid) + " and status='UNPAID'");
    long todoOpen = TodoDao.countOpen(uid);
    List<Map<String, String>> recent = ProjectDao.list("", "", "", "", "new", 1, 6, uid, all);
    List<Map<String, String>> notices = NoticeDao.latest(uid, all, 5);
    List<Map<String, String>> overdue = Db.query(
            "select t.id,t.title,t.due_date,t.progress,p.name as project_name from pm_task t"
                    + " join pm_project p on p.id=t.project_id"
                    + " where t.del_flag=0 and p.del_flag=0 and t.status not in ('DONE','CANCELED')"
                    + " and t.due_date is not null and t.due_date < curdate() and t.assignee_id=" + Db.esc(uid)
                    + " order by t.due_date limit 6");
    List<Map<String, String>> statusRows = ProjectDao.countByStatus(uid, all);
    long maxStatus = 1;
    for (int si = 0; si < statusRows.size(); si++) {
        Map<String, String> sr = statusRows.get(si);
        try { maxStatus = Math.max(maxStatus, Long.parseLong(sr.get("cnt"))); } catch (Exception ignore) { }
    }
    //权限
    boolean allDrive = Web.isAdmin(request);
    //个人驾驶舱呈现的数据内容
    long projectTotal = ProjectDao.countAll(uid, allDrive);
    long taskTotal = StatDao.countMyTasks(uid);
    long taskDone = StatDao.countMyDoneTasks(uid);
    long delayTaskCount = StatDao.myDelayTasks(uid).size();
    long overdueProjCount = StatDao.myOverdueProjects(uid, allDrive).size();
    long overdueTaskCount = StatDao.myOverdueTasks(uid).size();
    Map<String, String> myHours = StatDao.myHours(uid);
    if (myHours == null) myHours = new HashMap<String, String>();
    double est = 0, act = 0;
    try { est = Double.parseDouble(myHours.get("est")); } catch(Exception e){}//个人预估工时est
    try { act = Double.parseDouble(myHours.get("act")); } catch(Exception e){}//个人实际工时act
    int hourRate = 0;
    if (est > 0) hourRate = (int)Math.round(act / est * 100);
    int doneRate = 0;
    if (taskTotal > 0) { doneRate = (int) Math.round(taskDone * 100.0 / taskTotal); }
    String budgetStr = "0";
    if (request.getAttribute("budget") != null) {
        budgetStr = String.valueOf(request.getAttribute("budget"));
    }
    List<Map<String, String>> projectStatus = ProjectDao.countByStatus(uid, allDrive);
    List<Map<String, String>> taskStatus = StatDao.myTaskStatus(uid, allDrive);
    if (projectStatus == null) projectStatus = new ArrayList<Map<String, String>>();
    if (taskStatus == null) taskStatus = new ArrayList<Map<String, String>>();
%>
<div class="page-title" style="display:flex; justify-content:space-between; align-items:center;">
    <div>
        <h2>你好，<%= h(curName) %></h2>
        <div class="sub">个人驾驶舱 · 点击卡片以查看详情</div>
    </div>
    <div>
        <% if (isPm) { %>
        <a class="btn btn-primary" href="<%= ctx %>/project?action=addForm">+ 新建项目</a>
        <% } %>
        <a class="btn btn-success" href="<%= ctx %>/stat?action=teamdrive" target="_blank">团队驾驶舱</a>
    </div>
</div>
<div class="stats" style="display:flex; flex-wrap:wrap; gap:15px; margin-bottom:20px;">
    <div class="stat" style="width: calc(20% - 15px); cursor:pointer;" onclick="location.href='<%= ctx %>/stat?action=detail&type=myProjects'">
        <div class="label">项目总数</div><div class="value" id="card-projectTotal"><%= projectTotal %></div><div class="hint">参与的项目</div>
    </div>
    <div class="stat" style="width: calc(20% - 15px); cursor:pointer;" onclick="location.href='<%= ctx %>/stat?action=detail&type=myTasks'">
        <div class="label">任务完成率</div><div class="value" id="card-doneRate"><%= doneRate %>%</div><div class="hint"><span id="card-taskDone"><%= taskDone %></span> / <span id="card-taskTotal"><%= taskTotal %></span> 个任务</div>
    </div>
    <div class="stat" style="width: calc(20% - 15px); cursor:pointer;" onclick="location.href='<%= ctx %>/stat?action=detail&type=delayTasks'">
        <div class="label">延期任务数</div><div class="value" id="card-delayTaskCount"><%= delayTaskCount %></div><div class="hint">延期任务未完成</div>
    </div>
    <div class="stat" style="width: calc(20% - 15px); cursor:pointer;" onclick="location.href='<%= ctx %>/stat?action=detail&type=overdueProjects'">
        <div class="label">超期项目数</div><div class="value" id="card-overdueProjCount" style="color:#dc3545;"><%= overdueProjCount %></div><div class="hint">已过截止日期</div>
    </div>
    <div class="stat" style="width: calc(20% - 15px); cursor:pointer;" onclick="location.href='<%= ctx %>/stat?action=detail&type=overdueTasks'">
        <div class="label">超期任务数</div><div class="value" id="card-overdueTaskCount" style="color:#dc3545;"><%= overdueTaskCount %></div><div class="hint">已过截止日期</div>
    </div>
</div>
<div class="stats">
    <div class="stat">
        <div class="label">待办任务</div>
        <div class="value"><%= taskTodo %></div>
        <div class="hint"><a href="<%= ctx %>/task?action=list&assigneeId=<%= h(uid) %>">去处理 →</a></div>
    </div>
    <div class="stat">
        <div class="label">待办事项</div>
        <div class="value"><%= todoOpen %></div>
        <div class="hint"><a href="<%= ctx %>/todo?action=list">去处理 →</a></div>
    </div>
    <div class="stat">
        <div class="label">待我审批</div>
        <div class="value"><%= approvalPending %></div>
        <div class="hint"><a href="<%= ctx %>/approval?action=list">去审批 →</a></div>
    </div>
    <div class="stat">
        <div class="label">未缴罚款</div>
        <div class="value"><%= fineUnpaid %></div>
        <div class="hint"><a href="<%= ctx %>/fine?action=list">查看罚款 →</a></div>
    </div>
</div>
<div style="display:flex; gap:15px; margin-bottom:20px;">
    <div class="card" style="flex:1;">
        <h3>项目状态分布</h3>
        <% if (projectStatus.isEmpty()) { %><div class="empty">暂无数据</div><% } else {
        long max = 1;
        for (int i = 0; i < projectStatus.size(); i++) {
            try { max = Math.max(max, Long.parseLong(projectStatus.get(i).get("cnt"))); } catch (Exception ignore) { }
        }
        for (int i = 0; i < projectStatus.size(); i++) {
            Map<String, String> pr = projectStatus.get(i);
            long c = 0; try { c = Long.parseLong(pr.get("cnt")); } catch (Exception ignore) { }
            int pct = (int) Math.round(c * 100.0 / max);
    %>
        <div class="bar-row">
            <div class="bar-label"><%= projStatusText(pr.get("status")) %></div>
            <div class="bar-track"><div class="bar-fill" style="width:<%= Math.max(pct, 3) %>%"></div></div>
            <div class="bar-num"><%= c %></div>
        </div>
        <% } } %>
    </div>
    <div class="card" style="flex:1;">
        <h3>任务状态分布</h3>
        <% if (taskStatus.isEmpty()) { %><div class="empty">暂无数据</div><% } else {
        long max = 1;
        for (int i = 0; i < taskStatus.size(); i++) {
            try { max = Math.max(max, Long.parseLong(taskStatus.get(i).get("cnt"))); } catch (Exception ignore) { }
        }
        for (int i = 0; i < taskStatus.size(); i++) {
            Map<String, String> tr = taskStatus.get(i);
            long c = 0; try { c = Long.parseLong(tr.get("cnt")); } catch (Exception ignore) { }
            int pct = (int) Math.round(c * 100.0 / max);
    %>
        <div class="bar-row">
            <div class="bar-label"><%= taskStatusText(tr.get("status")) %></div>
            <div class="bar-track"><div class="bar-fill" style="width:<%= Math.max(pct, 3) %>%"></div></div>
            <div class="bar-num"><%= c %></div>
        </div>
        <% } } %>
    </div>
</div>
<div class="card">
    <h3>个人工时统计</h3>
    <div class="bar-row" style="margin-top:10px;">
        <div class="bar-label">预估工时</div>
        <div class="bar-track"><div class="bar-fill" style="width:100%; background:#007bff;"></div></div>
        <div class="bar-num" id="card-est"><%= est %></div>
    </div>
    <div class="bar-row">
        <div class="bar-label">实际工时</div>
        <div class="bar-track"><div class="bar-fill" id="bar-act-fill" style="width:<%= Math.min(hourRate, 100) %>%; background:#007bff;"></div></div>
        <div class="bar-num" id="card-act"><%= act %></div>
    </div>
</div>

<!--操作项目成本-->
<div class="card">
    <h3>项目成本与预算</h3>
    <table class="grid" id="costTable">
        <thead><tr><th>项目名称</th><th>预算</th><th>已用成本(元)</th><th class="print-hide">额外追加成本(元)</th></tr></thead>
        <!--有表头，表内容后续填充-->
        <tbody id="costBody">
        </tbody>
    </table>
</div>
<div class="card print-hide">
    <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:15px;">
        <h3 style="margin:0;">我的备忘录</h3>
        <button class="btn btn-primary" type="button" onclick="openMemoEditor()">新增备忘录</button>
    </div>
    <div id="memoList"></div>
</div>
<!--备忘录详情-->
<div id="memoDetailModal" style="display:none; position:fixed; left:0; top:0; width:100%; height:100%; background:rgba(0,0,0,0.5); z-index:9999;">
    <div style="position:relative; margin:80px auto; background:#fff; width:60%; max-height:70%; overflow:auto; padding:20px; border-radius:8px;">
        <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:10px;">
            <h3 id="memoDetailTitle" style="margin:0;"></h3>
            <button type="button" class="btn btn-sm" onclick="document.getElementById('memoDetailModal').style.display='none';">关闭</button>
        </div>
        <div style="color:#888; font-size:12px; margin-bottom:15px;" id="memoDetailTime"></div>
        <div id="memoDetailContent" style="white-space:pre-wrap;"></div>
    </div>
</div>
<!--备忘录编辑框-->
<div id="memoEditorModal" style="display:none; position:fixed; left:0; top:0; width:100%; height:100%; background:rgba(0,0,0,0.5); z-index:9999;">
    <div style="position:relative; margin:80px auto; background:#fff; width:60%; padding:20px; border-radius:8px;">
        <h3 style="margin-top:0;">新增备忘录</h3>
        <div style="margin-bottom:10px;">
            <label>标题：</label>
            <input type="text" id="memoTitleInput" style="width:100%;" maxlength="200">
        </div>
        <div style="margin-bottom:15px;">
            <label>内容：</label>
            <textarea id="memoContentInput" style="width:100%; height:200px;"></textarea>
        </div>
        <div style="text-align:right;">
            <button class="btn" type="button" onclick="document.getElementById('memoEditorModal').style.display='none';">取消</button>
            <button class="btn btn-primary" type="button" onclick="saveMemo()">保存</button>
        </div>
    </div>
</div>
<div class="card">
    <h3>最新公告</h3>
    <% if (notices.isEmpty()) { %>
    <div class="empty">暂无有效公告。</div>
    <% } else { %>
    <table class="grid">
        <thead><tr><th>标题</th><th>类型</th><th>发布人</th><th>发布时间</th><th>签收</th></tr></thead>
        <tbody>
        <%
            for (int ni = 0; ni < notices.size(); ni++) {
                Map<String, String> n = notices.get(ni);
                boolean signed = !"0".equals(n.get("signed"));
                String signedText = "";
                if (signed) {
                    signedText = "已签收";
                } else {
                    signedText = "待签收";
                }
        %>
        <tr>
            <td><a href="<%= ctx %>/notice?action=view&id=<%= n.get("id") %>"><%= h(n.get("title")) %></a></td>
            <td><%= h(NoticeDao.typeText(n.get("notice_type"))) %></td>
            <td><%= h(n.get("publisher")) %></td>
            <td class="nowrap"><%= h(n.get("create_time")) %></td>
            <td><%= signedText %></td>
        </tr>
        <% } %>
        </tbody>
    </table>
    <div class="hint mt"><a href="<%= ctx %>/notice?action=list">查看全部公告 →</a></div>
    <% } %>
</div>
<div class="card">
    <h3>最近项目</h3>
    <% if (recent.isEmpty()) { %>
    <div class="empty">还没有项目，<% if (isPm) { %>点“新建项目”开始<% } else { %>等待项目经理创建<% } %>。</div>
    <% } else { %>
    <table class="grid">
        <thead>
        <tr><th>编号</th><th>项目名称</th><th>类型</th><th>优先级</th><th>状态</th><th>进度</th><th>截止</th></tr>
        </thead>
        <tbody>
        <%
            for (int ri = 0; ri < recent.size(); ri++) {
                Map<String, String> rc = recent.get(ri);
                int prog = 0;
                try { prog = Integer.parseInt(rc.get("progress")); } catch (Exception ignore) { }
        %>
        <tr>
            <td class="nowrap mono"><%= h(rc.get("project_no")) %></td>
            <td><a href="<%= ctx %>/project?action=view&id=<%= rc.get("id") %>"><%= h(rc.get("name")) %></a></td>
            <td><%= typeText(rc.get("project_type")) %></td>
            <td><span class="<%= prioBadge(rc.get("priority")) %>"><%= prioText(rc.get("priority")) %></span></td>
            <td><span class="<%= projStatusBadge(rc.get("status")) %>"><%= projStatusText(rc.get("status")) %></span></td>
            <td><div class="progress"><i style="width:<%= prog %>%"></i></div></td>
            <td class="nowrap"><%= h(rc.get("end_date")) %></td>
        </tr>
        <% } %>
        </tbody>
    </table>
    <% } %>
</div>
<div class="card">
    <h3>我的逾期任务</h3>
    <% if (overdue.isEmpty()) { %>
    <div class="empty">没有逾期任务，保持住。</div>
    <% } else { %>
    <table class="grid">
        <thead><tr><th>任务</th><th>项目</th><th>截止</th><th>进度</th></tr></thead>
        <tbody>
        <%
            for (int oi = 0; oi < overdue.size(); oi++) {
                Map<String, String> od = overdue.get(oi);
                int prog = 0;
                try { prog = Integer.parseInt(od.get("progress")); } catch (Exception ignore) { }
        %>
        <tr>
            <td><a href="<%= ctx %>/task?action=editForm&id=<%= od.get("id") %>"><%= h(od.get("title")) %></a></td>
            <td><%= h(od.get("project_name")) %></td>
            <td class="nowrap"><%= h(od.get("due_date")) %></td>
            <td><div class="progress"><i style="width:<%= prog %>%"></i></div></td>
        </tr>
        <% } %>
        </tbody>
    </table>
    <% } %>
</div>

<script>
    //        if ("ajaxMyDriveTable".equals(action)) {
    //resp.setContentType("application/json;charset=UTF-8");
    //PrintWriter out = resp.getWriter();
    //List<Map<String, String>> budgetList = StatDao.projectBudgetStatus(uid, all);
    //StringBuilder json = new StringBuilder("[");
    //for (int i = 0; i < budgetList.size(); i++) {
    //  Map<String, String> r = budgetList.get(i);
    //  if (i > 0) json.append(",");
    //  json.append("{\"id\":\"").append(r.get("id")).append("\",")
    //          .append("\"name\":\"").append(r.get("name")).append("\",")
    //          .append("\"budget\":\"").append(r.get("budget")).append("\",")
    //          .append("\"actual_cost\":\"").append(r.get("actual_cost")).append("\"}");
    //}
    //json.append("]");
    //out.print(json.toString());
    //out.flush();
    //return;
    function loadCostTable() {
        fetch('<%= ctx %>/stat?action=ajaxMyDriveTable')//请求数据
            .then(response => response.json())//后端已经把数据拼接json可以读懂的数组格式了
            .then(data => {
                let tbody = document.getElementById('costBody');
                tbody.innerHTML = "";
                //向空白的内容处填充成本与预算表的内容
                if (data.length === 0) {
                    tbody.innerHTML = "<tr><td colspan='4' style='text-align:center;'>暂无数据</td></tr>";//colspan='4'占满4个表头下的区域
                    return;
                }
                data.forEach(r => {//数组逐行提取
                    let bud = parseFloat(r.budget) || 0;//预算
                    let act = parseFloat(r.actual_cost) || 0;//成本
                    let color = "green";//如果成本>预算则成本标红，否则成本显示为绿色
                    if (act > bud) {
                        color = "red";
                    }
                    let tr = document.createElement("tr");//将提取出的该行数据暂存
                    let tdName = document.createElement("td");//按表头顺序存入单元格
                    tdName.innerText = r.name;
                    tr.appendChild(tdName);
                    let tdBud = document.createElement("td");
                    tdBud.innerText = bud.toFixed(2);//保留两位小数
                    tr.appendChild(tdBud);
                    let tdAct = document.createElement("td");
                    tdAct.innerText = act.toFixed(2);//保留两位小数
                    tdAct.style.color = color;
                    tr.appendChild(tdAct);
                    let tdAction = document.createElement("td");//成本操作
                    tdAction.className = "print-hide";
                    tdAction.innerHTML = '<input type="number" id="add_' + r.id + '" step="0.01" placeholder="成本增加金额" style="width:100px; display:inline-block; margin-right:5px;">' +
                        '<button type="button" class="btn btn-sm btn-primary" onclick="addCost(\'' + r.id + '\')">追加</button>';//addCost按钮
                    tr.appendChild(tdAction);
                    tbody.appendChild(tr);//整行存入表
                });
            });
    }
    function addCost(projectId) {
        let costVal = document.getElementById('add_' + projectId).value;//找到对应行的输入框获取金额值
        if (costVal === "" || costVal === null) {
            alert("请填写金额");
            return;
        }
        fetch('<%= ctx %>/stat', {//向后端发起更新请求
            method: 'POST',
            headers: {'Content-Type': 'application/x-www-form-urlencoded'},
            body: 'action=updateCost&projectId=' + projectId + '&cost=' + costVal
        }).then(res => res.text()).then(res => {
            if(res === 'success') {//请求成功
                document.getElementById('add_' + projectId).value = "";
                loadCostTable();//重新渲染成本预算表格
            } else {
                alert('成本更新失败');
            }
        });
    }
    //        if ("ajaxMyDriveCards".equals(action)) {
    //resp.setContentType("application/json;charset=UTF-8");
    //PrintWriter out = resp.getWriter();
    //long taskTotal = StatDao.countMyTasks(uid);
    //long taskDone = StatDao.countMyDoneTasks(uid);
    //long delayTaskCount = StatDao.myDelayTasks(uid).size();
    //long overdueProjCount = StatDao.myOverdueProjects(uid, all).size();
    //long overdueTaskCount = StatDao.myOverdueTasks(uid).size();
    //Map<String, String> myHours = StatDao.myHours(uid);
    //String est = "0";
    //String act = "0";
    //if (myHours != null) {
    //  if (myHours.get("est") != null) est = myHours.get("est");
    //  if (myHours.get("act") != null) act = myHours.get("act");
    //}
    //StringBuilder json = new StringBuilder("{");
    //json.append("\"taskTotal\":").append(taskTotal).append(",");
    //json.append("\"taskDone\":").append(taskDone).append(",");
    //json.append("\"delayTaskCount\":").append(delayTaskCount).append(",");
    //json.append("\"overdueProjCount\":").append(overdueProjCount).append(",");
    //json.append("\"overdueTaskCount\":").append(overdueTaskCount).append(",");
    //json.append("\"est\":").append(est).append(",");
    //json.append("\"act\":").append(act);
    //json.append("}");
    //out.print(json.toString());
    //out.flush();
    //return;
    function refreshDashboard() {
        fetch('<%= ctx %>/stat?action=ajaxMyDriveCards')
            .then(response => response.json())
            .then(data => {
                document.getElementById('card-projectTotal').innerText = data.projectTotal;
                document.getElementById('card-doneRate').innerText = data.doneRate + '%';
                document.getElementById('card-taskDone').innerText = data.taskDone;
                document.getElementById('card-taskTotal').innerText = data.taskTotal;
                document.getElementById('card-delayTaskCount').innerText = data.delayTaskCount;
                document.getElementById('card-overdueProjCount').innerText = data.overdueProjCount;
                document.getElementById('card-overdueTaskCount').innerText = data.overdueTaskCount;
                document.getElementById('card-est').innerText = data.est;
                document.getElementById('card-act').innerText = data.act;
                var hourRate = 0;
                if (parseFloat(data.est) > 0) {
                    hourRate = Math.round(parseFloat(data.act) / parseFloat(data.est) * 100);
                }
                document.getElementById('bar-act-fill').style.width = Math.min(hourRate, 100) + '%';
            });
    }

    // ========== 备忘录交互 ==========
    function escapeHtml(s) {
        if (s === null || s === undefined) return '';
        return String(s).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;');
    }
    function loadMemos() {
        fetch('<%= ctx %>/stat?action=listMemos')
            .then(function(r) { return r.json(); })
            .then(function(data) {
                var list = document.getElementById('memoList');
                if (!data || data.length === 0) {
                    list.innerHTML = '<div class="empty" style="text-align:center; padding:20px;">暂无备忘录</div>';
                    return;
                }
                var html = '<table class="grid"><thead><tr><th>标题</th><th style="width:180px;">创建时间</th><th style="width:100px;">操作</th></tr></thead><tbody>';
                data.forEach(function(m) {
                    html += '<tr>';
                    html += '<td><a href="javascript:void(0);" onclick="viewMemo(\'' + m.id + '\')" style="color:#007bff;">' + escapeHtml(m.title) + '</a></td>';
                    html += '<td>' + escapeHtml(m.create_time) + '</td>';
                    html += '<td><button class="btn btn-sm" type="button" onclick="deleteMemo(\'' + m.id + '\')" style="color:#dc3545;">删除</button></td>';
                    html += '</tr>';
                });
                html += '</tbody></table>';
                list.innerHTML = html;
            });
    }
    function viewMemo(id) {
        fetch('<%= ctx %>/stat?action=getMemo&id=' + id)
            .then(function(r) { return r.json(); })
            .then(function(data) {
                if (!data.ok) { alert('备忘录不存在'); return; }
                document.getElementById('memoDetailTitle').innerText = data.title;
                document.getElementById('memoDetailTime').innerText = '创建时间：' + data.create_time;
                document.getElementById('memoDetailContent').innerText = data.content;
                document.getElementById('memoDetailModal').style.display = 'block';
            });
    }
    function openMemoEditor() {
        document.getElementById('memoTitleInput').value = '';
        document.getElementById('memoContentInput').value = '';
        document.getElementById('memoEditorModal').style.display = 'block';
    }
    function saveMemo() {
        var title = document.getElementById('memoTitleInput').value.trim();
        var content = document.getElementById('memoContentInput').value;
        if (title === '') { alert('请填写标题'); return; }
        fetch('<%= ctx %>/stat', {
            method: 'POST',
            headers: {'Content-Type': 'application/x-www-form-urlencoded'},
            body: 'action=addMemo&title=' + encodeURIComponent(title) + '&content=' + encodeURIComponent(content)
        }).then(function(r) { return r.json(); }).then(function(data) {
            if (data.ok) {
                document.getElementById('memoEditorModal').style.display = 'none';
                loadMemos();
            } else {
                alert(data.msg || '保存失败');
            }
        });
    }
    function deleteMemo(id) {
        if (!confirm('确定删除该备忘录吗？')) return;
        fetch('<%= ctx %>/stat', {
            method: 'POST',
            headers: {'Content-Type': 'application/x-www-form-urlencoded'},
            body: 'action=deleteMemo&id=' + id
        }).then(function(r) { return r.json(); }).then(function(data) {
            if (data.ok) {
                loadMemos();
            } else {
                alert('删除失败');
            }
        });
    }

    window.onload = function() {
        refreshDashboard();
        loadCostTable();
        loadMemos();
        setInterval(function() {
            refreshDashboard();
            loadCostTable();
        }, 30000);//每30秒自动更新整个驾驶舱
    };
</script>
<%@ include file="/WEB-INF/inc/foot.jspf" %>