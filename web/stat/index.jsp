<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,java.util.*,pm.web.Web" %>
<% String pageTitle = "统计报表"; String active = "stat"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%
    //当前用户id
    String uid = Web.uid(request);
    //是否为管理员
    boolean all = Web.isAdmin(request);
    long projectTotal = ProjectDao.countAll(uid, all);//项目总数
    long taskTotal = StatDao.countMyTasks(uid);//任务总数
    long taskDone = StatDao.countMyDoneTasks(uid);//已完成任务数
    long unpaidFine = FineDao.sumUnpaid(uid, all);//未缴纳罚款总额
    long pendingApproval = ApprovalDao.countPending(uid, all);//待审批申请数
    long delayTaskCount = StatDao.myDelayTasks(uid).size();//延期任务数
    long overdueProjCount = StatDao.myOverdueProjects(uid, all).size();//超期项目数
    long overdueTaskCount = StatDao.myOverdueTasks(uid).size();//超期任务数
    //总预算(防止金额过大，存为字符串)
    String budgetStr = "0";
    if (request.getAttribute("budget") != null) {
        budgetStr = String.valueOf(request.getAttribute("budget"));
    }
    List<Map<String, String>> projectStatus = ProjectDao.countByStatus(uid, all);//个人(uid)项目状态
    List<Map<String, String>> taskStatus = StatDao.myTaskStatus(uid, all);//个人任务状态
    List<Map<String, String>> weeklyStatus = StatDao.weeklyStatusByUser(uid, all);//个人周报状态
    List<Map<String, String>> monthly = StatDao.monthlyNewProjects(uid, all);//近6月新增项目
    //自定义报表
    String customType = request.getParameter("type");
    if (customType == null) customType = "project";//默认选择维度为项目、全部状态
    String customStatus = request.getParameter("status");
    if (customStatus == null) customStatus = "";
    //自定义报表数据
    List<Map<String, String>> customData = (List<Map<String, String>>) request.getAttribute("reportData");
    if (customData == null) customData = new ArrayList<Map<String, String>>();
    if (projectStatus == null) projectStatus = new ArrayList<Map<String, String>>();
    if (taskStatus == null) taskStatus = new ArrayList<Map<String, String>>();
    if (weeklyStatus == null) weeklyStatus = new ArrayList<Map<String, String>>();
    if (monthly == null) monthly = new ArrayList<Map<String, String>>();
    //任务百分比完成率
    int doneRate = 0;
    if (taskTotal > 0) { doneRate = (int) Math.round(taskDone * 100.0 / taskTotal); }
    //统计报表快照列表
    List<Map<String, String>> snapshotList = StatDao.listSnapshots(uid);
    if (snapshotList == null) snapshotList = new ArrayList<Map<String, String>>();
%>
<!--打印样式：去除按钮和自定义报表-->
<style>
    @media print {
        body * { visibility: hidden; }
        #printArea, #printArea * { visibility: visible; }
        #printArea { position: absolute; left: 0; top: 0; width: 100%; }
        .print-hide { display: none !important; }
        .card {border: 1px solid #ddd !important; page-break-inside: avoid; margin-bottom: 10px; }
    }
</style>
<div id="printArea"><!--打印可见区域-->
    <div style="display: none; text-align: center; margin-bottom: 20px; padding-top: 20px;">
        <h2>统计报表</h2>
        <div>打印人：<%= Web.uname(request) %> | 时间：<%= new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm").format(new java.util.Date()) %></div>
    </div>
    <div class="print-hide" style="height:20px;"></div>

    <div class="page-title print-hide" style="display:flex; justify-content:space-between; align-items:center;">
        <div>
            <h2>统计报表</h2>
        </div>
        <div>
            <a class="btn" href="<%= ctx %>/stat?action=export&type=all" style="background:#28a745; color:#fff;">导出统计报表Excel</a>
            <button class="btn" onclick="window.print()">导出PDF</button>
        </div>
    </div>

    <div class="stats" style="display:flex; flex-wrap:wrap; gap:15px; margin-bottom:20px;">
        <div class="stat" style="width: calc(25% - 15px); cursor:default;">
            <div class="label">项目总数</div><div class="value"><%= projectTotal %></div><div class="hint">预算合计 <%= money(budgetStr) %> 元</div>
        </div>
        <div class="stat" style="width: calc(25% - 15px); cursor:default;">
            <div class="label">任务完成率</div><div class="value"><%= doneRate %>%</div><div class="hint"><%= taskDone %> / <%= taskTotal %> 个任务</div>
        </div>
        <div class="stat" style="width: calc(25% - 15px); cursor:default;">
            <div class="label">待我审批</div><div class="value"><%= pendingApproval %></div><div class="hint"><a href="<%= ctx %>/approval?action=list" style="color:#007bff; text-decoration:none;">去处理 →</a></div>
        </div>
        <div class="stat" style="width: calc(25% - 15px); cursor:default;">
            <div class="label">未缴罚款</div><div class="value"><%= money(String.valueOf(unpaidFine)) %></div><div class="hint">元</div>
        </div>
        <div class="stat" style="width: calc(25% - 15px); cursor:default;">
            <div class="label">延时任务数</div><div class="value"><%= delayTaskCount %></div><div class="hint">延期任务未完成</div>
        </div>
        <!--超期标红警告-->
        <div class="stat" style="width: calc(25% - 15px); cursor:default;">
            <div class="label">超期项目数</div><div class="value" style="color:#dc3545;"><%= overdueProjCount %></div><div class="hint">已过截止日期</div>
        </div>
        <div class="stat" style="width: calc(25% - 15px); cursor:default;">
            <div class="label">超期任务数</div><div class="value" style="color:#dc3545;"><%= overdueTaskCount %></div><div class="hint">已过截止日期</div>
        </div>
        <div class="stat print-hide" style="width: calc(25% - 15px); display:flex; flex-direction:column; justify-content:center; align-items:center; background:#f8f9fa; border:1px dashed #007bff; cursor:default;">
            <a class="btn btn-primary" href="<%= ctx %>/stat?action=mydrive" target="_blank" style="margin-bottom:10px;">个人驾驶舱</a>
            <a class="btn btn-success" href="<%= ctx %>/stat?action=teamdrive" target="_blank">团队驾驶舱</a>
        </div>
    </div>
    <!--比较不同状态项目的数量，按数量从上到下排序，最多的状态状态条占满100%宽度并基于此给其他状态条安排宽度-->
    <div class="card">
        <h3>项目状态分布</h3>
        <% if (projectStatus.isEmpty()) { %><div class="empty">暂无数据</div><% } else {
        long max = 1;
        for (int i = 0; i < projectStatus.size(); i++) {
            try { max = Math.max(max, Long.parseLong(projectStatus.get(i).get("cnt"))); } catch (Exception ignore) { }
        }
        for (int i = 0; i < projectStatus.size(); i++) {
            Map<String, String> r = projectStatus.get(i);
            long c = 0; try { c = Long.parseLong(r.get("cnt")); } catch (Exception ignore) { }
            int pct = (int) Math.round(c * 100.0 / max);
    %>
        <div class="bar-row">
            <div class="bar-label"><%= projStatusText(r.get("status")) %></div>
            <div class="bar-track"><div class="bar-fill" style="width:<%= Math.max(pct, 3) %>%"></div></div>
            <div class="bar-num"><%= c %></div>
        </div>
        <% } } %>
    </div>

    <div class="card">
        <h3>任务状态分布</h3>
        <% if (taskStatus.isEmpty()) { %><div class="empty">暂无数据</div><% } else {
        long max = 1;
        for (int i = 0; i < taskStatus.size(); i++) {
            try { max = Math.max(max, Long.parseLong(taskStatus.get(i).get("cnt"))); } catch (Exception ignore) { }
        }
        for (int i = 0; i < taskStatus.size(); i++) {
            Map<String, String> r = taskStatus.get(i);
            long c = 0; try { c = Long.parseLong(r.get("cnt")); } catch (Exception ignore) { }
            int pct = (int) Math.round(c * 100.0 / max);
    %>
        <div class="bar-row">
            <div class="bar-label"><%= taskStatusText(r.get("status")) %></div>
            <div class="bar-track"><div class="bar-fill" style="width:<%= Math.max(pct, 3) %>%"></div></div>
            <div class="bar-num"><%= c %></div>
        </div>
        <% } } %>
    </div>

    <div class="card">
        <h3>周报状态分布</h3>
        <% if (weeklyStatus.isEmpty()) { %><div class="empty">暂无数据</div><% } else {
        long max = 1;
        for (int i = 0; i < weeklyStatus.size(); i++) {
            try { max = Math.max(max, Long.parseLong(weeklyStatus.get(i).get("cnt"))); } catch (Exception ignore) { }
        }
        for (int i = 0; i < weeklyStatus.size(); i++) {
            Map<String, String> r = weeklyStatus.get(i);
            long c = 0; try { c = Long.parseLong(r.get("cnt")); } catch (Exception ignore) { }
            int pct = (int) Math.round(c * 100.0 / max);
    %>
        <div class="bar-row">
            <div class="bar-label"><%= weekStatusText(r.get("status")) %></div>
            <div class="bar-track"><div class="bar-fill" style="width:<%= Math.max(pct, 3) %>%"></div></div>
            <div class="bar-num"><%= c %></div>
        </div>
        <% } } %>
    </div>

    <div class="card">
        <h3>近 6 个月新增项目</h3>
        <% if (monthly.isEmpty()) { %><div class="empty">近 6 个月没有新增项目。</div><% } else { %>
        <table class="grid">
            <thead><tr><th>月份</th><th>新增项目数</th></tr></thead>
            <tbody>
            <% for (int i = 0; i < monthly.size(); i++) {
                Map<String, String> r = monthly.get(i);
            %>
            <tr><td><%= h(r.get("m")) %></td><td><%= h(r.get("cnt")) %></td></tr>
            <% } %>
            </tbody>
        </table>
        <% } %>
    </div>
</div>

<div class="card print-hide">
    <h3>自定义报表</h3>
    <form action="<%= ctx %>/stat" method="get" style="display:flex; gap:15px; align-items:center; margin-bottom:15px;">
        <input type="hidden" name="action" value="custom">
        <label>维度：
            <select name="type" id="customTypeSelect" onchange="changeStatusOptions()">
                <option value="project" <% if ("project".equals(customType)) { %>selected<% } %>>项目报表</option>
                <option value="task" <% if ("task".equals(customType)) { %>selected<% } %>>任务报表</option>
            </select>
        </label>
        <label>状态：
            <select name="status" id="customStatusSelect">
            </select>
        </label>
        <!--进行提交-->
        <button class="btn btn-primary" type="submit">生成并查看</button>
        <a class="btn" href="<%= ctx %>/stat?action=export&type=custom&customType=<%= customType %>&status=<%= customStatus %>" style="background:#28a745; color:#fff;">导出自定义报表Excel</a>
    </form>
    <!--如果查到了数据-->
    <% if (!customData.isEmpty()) { %>
    <table class="grid">
        <thead>
        <tr>
            <%
                Map<String, String> first = customData.get(0);//表头
                java.util.Iterator<String> it = first.keySet().iterator();
                while (it.hasNext()) {
                    String key = it.next();
            %>
            <th><%= key %></th>
            <% } %>
        </tr>
        </thead>
        <tbody>
        <% for (int i = 0; i < customData.size(); i++) {//遍历获取数据内容
            Map<String, String> row = customData.get(i);
        %>
        <tr>
            <%
                java.util.Iterator<String> valIt = row.values().iterator();
                while (valIt.hasNext()) {
                    String val = valIt.next();
            %>
            <td><%= h(val) %></td><!--用h防止内容被当成样式-->
            <% } %>
        </tr>
        <% } %>
        </tbody>
    </table>
    <% } %>
</div>
<!--统计快照-->
<div class="card print-hide">
    <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:15px;">
        <h3 style="margin:0;">统计快照</h3>
        <form action="<%= ctx %>/stat" method="post" style="margin:0;">
            <input type="hidden" name="action" value="saveSnapshot">
            <button class="btn btn-primary" type="submit">保存统计快照</button>
        </form>
    </div>
    <% if (snapshotList.isEmpty()) { %>
    <div class="empty" style="text-align:center; padding:20px;">暂无快照</div>
    <% } else { %>
    <table class="grid">
        <thead>
        <tr>
            <th>快照名称</th>
            <th style="width:180px;">创建时间</th>
            <th style="width:280px;">操作</th>
        </tr>
        </thead>
        <tbody>
        <% for (int i = 0; i < snapshotList.size(); i++) {
            Map<String, String> s = snapshotList.get(i);
        %>
        <tr>
            <td><%= h(s.get("name")) %></td>
            <td><%= h(s.get("create_time")) %></td>
            <td>
                <button type="button" class="btn btn-sm" onclick="previewSnapshot('<%= s.get("id") %>')">预览</button>
                <a class="btn btn-sm btn-primary" href="<%= ctx %>/stat?action=downloadSnapshot&id=<%= s.get("id") %>">下载</a>
                <button type="button" class="btn btn-sm" onclick="renameSnapshot('<%= s.get("id") %>','<%= h(s.get("name")).replace("'","\\'") %>')">改名</button>
                <form action="<%= ctx %>/stat" method="post" style="display:inline;" onsubmit="return confirm('确定删除该快照吗？');">
                    <input type="hidden" name="action" value="deleteSnapshot">
                    <input type="hidden" name="id" value="<%= s.get("id") %>">
                    <button type="submit" class="btn btn-sm" style="color:#dc3545;">删除</button>
                </form>
            </td>
        </tr>
        <% } %>
        </tbody>
    </table>
    <% } %>
</div>
<!--统计快照预览-->
<div id="snapshotPreviewModal" style="display:none; position:fixed; left:0; top:0; width:100%; height:100%; background:rgba(0,0,0,0.5); z-index:9999;">
    <div style="position:relative; margin:60px auto; background:#fff; width:80%; max-height:80%; overflow:auto; padding:20px; border-radius:8px;">
        <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:15px;">
            <h3 style="margin:0;">快照预览</h3>
            <button type="button" class="btn btn-sm" onclick="document.getElementById('snapshotPreviewModal').style.display='none';">关闭</button>
        </div>
        <div id="snapshotPreviewBody"></div>
    </div>
</div>

<script>
    var currentStatus = "<%= customStatus %>";
    //根据维度更新自定义报表状态下拉框
    function changeStatusOptions() {
        var type = document.getElementById("customTypeSelect").value;
        var statusSelect = document.getElementById("customStatusSelect");
        statusSelect.innerHTML = "";
        var optAll = document.createElement("option");
        optAll.value = "";
        optAll.text = "全部";
        statusSelect.appendChild(optAll);
        var pairs;
        if (type === "project") {
            pairs = [
                ["PENDING",  "待启动"],
                ["RUNNING",  "进行中"],
                ["PAUSED",   "暂停"],
                ["DONE",     "已完成"],
                ["CANCELED", "已取消"],
                ["ARCHIVED", "已归档"]
            ];
        } else {
            pairs = [
                ["TODO",     "待开始"],
                ["DOING",    "进行中"],
                ["PAUSED",   "暂停"],
                ["DONE",     "已完成"],
                ["CANCELED", "已取消"]
            ];
        }
        //塞进下拉框
        for (var i = 0; i < pairs.length; i++) {
            var opt = document.createElement("option");
            opt.value = pairs[i][0];
            opt.text  = pairs[i][1];
            statusSelect.appendChild(opt);
        }
        //如果选项的值等于之前保存的当前状态就让下拉框默认选中这个选项
        for (var i = 0; i < statusSelect.options.length; i++) {
            if (statusSelect.options[i].value === currentStatus) {
                statusSelect.selectedIndex = i;
            }
        }
    }
    function escapeHtml(s) {//转换特殊字符
        if (s === null || s === undefined) return '';
        return String(s).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;');
    }
    //快照预览
    function previewSnapshot(id) {
        fetch('<%= ctx %>/stat?action=previewSnapshot&id=' + id)
            .then(function(r) { return r.json(); })
            .then(function(data) {
                var html = '<table class="grid"><thead><tr>';//快照表格html
                (data.headers || []).forEach(function(h) { html += '<th>' + escapeHtml(h) + '</th>'; });
                html += '</tr></thead><tbody>';//结束表头
                (data.rows || []).forEach(function(row) {//遍历每一行
                    html += '<tr>';
                    row.forEach(function(cell) { html += '<td>' + escapeHtml(cell) + '</td>'; });
                    html += '</tr>';
                });
                html += '</tbody></table>';
                document.getElementById('snapshotPreviewBody').innerHTML = html;
                document.getElementById('snapshotPreviewModal').style.display = 'block';
            });
    }
    function renameSnapshot(id, oldName) {//修改快照名称
        var newName = prompt('请输入新的快照名称', oldName);
        if (newName === null) return;
        newName = newName.trim();
        if (newName === '') { alert('名称不能为空'); return; }
        var form = document.createElement('form');
        form.method = 'POST';
        form.action = '<%= ctx %>/stat';
        var f1 = document.createElement('input'); f1.type='hidden'; f1.name='action'; f1.value='renameSnapshot';
        var f2 = document.createElement('input'); f2.type='hidden'; f2.name='id'; f2.value=id;
        var f3 = document.createElement('input'); f3.type='hidden'; f3.name='name'; f3.value=newName;
        form.appendChild(f1); form.appendChild(f2); form.appendChild(f3);
        document.body.appendChild(form);
        form.submit();
    }

    window.onload = function() {
        changeStatusOptions();
    };
</script>
<%@ include file="/WEB-INF/inc/foot.jspf" %>