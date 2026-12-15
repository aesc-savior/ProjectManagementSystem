<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,java.util.*,pm.web.Web" %>
<% String pageTitle = "团队驾驶舱"; String active = "stat"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%
    String uid = Web.uid(request);
    boolean all = Web.isAdmin(request);
    //个人驾驶舱呈现的数据内容
    String currentProjectId = request.getParameter("projectId");
    if (currentProjectId == null) currentProjectId = "";
    long teamOverdueProj = StatDao.myOverdueProjects(uid, all).size();
    long teamOverdueTask = StatDao.myOverdueTasks(uid).size();
    long teamDelayTask = StatDao.myDelayTasks(uid).size();
    List<Map<String, String>> teamProjects = StatDao.teamProjectSelect(uid, all);//选择团队(实际上项目)的下拉框列表
    Map<String, String> projectInfo = null;
    Map<String, String> hours = null;
    Map<String, String> cost = null;//项目预算与实际成本
    List<Map<String, String>> resourceLoad = new ArrayList<Map<String, String>>();
    List<Map<String, String>> taskStatus = new ArrayList<Map<String, String>>();
    List<Map<String, String>> weeklyStatus = new ArrayList<Map<String, String>>();
    String projectName = "";//选中的项目名
    long memberCount = 0;//项目成员数
    if (!currentProjectId.isEmpty()) {//选择了具体团队(项目)后读取团队驾驶舱所需相关数据
        projectInfo = ProjectDao.get(currentProjectId);
        if (projectInfo != null) { projectName = projectInfo.get("name"); }
        hours = StatDao.projectHours(currentProjectId);
        cost = StatDao.projectCost(currentProjectId);
        resourceLoad = StatDao.resourceLoad(currentProjectId);
        taskStatus = StatDao.taskStatusByProject(currentProjectId);
        weeklyStatus = StatDao.weeklyStatusByProject(currentProjectId);
        memberCount = StatDao.memberCountByProject(currentProjectId);
    }
    if (teamProjects == null) teamProjects = new ArrayList<Map<String, String>>();
    if (resourceLoad == null) resourceLoad = new ArrayList<Map<String, String>>();
    if (taskStatus == null) taskStatus = new ArrayList<Map<String, String>>();
    if (weeklyStatus == null) weeklyStatus = new ArrayList<Map<String, String>>();
    long totalTasks = 0;//项目内任务数
    long doneTasks = 0;//项目内完成任务数
    for (int i = 0; i < taskStatus.size(); i++) {
        Map<String, String> r = taskStatus.get(i);
        long c = 0; try { c = Long.parseLong(r.get("cnt")); } catch(Exception e){}
        totalTasks += c;
        if ("DONE".equals(r.get("status"))) { doneTasks = c; }
    }
    int taskDoneRate = 0;
    if (totalTasks > 0) { taskDoneRate = (int)Math.round(doneTasks * 100.0 / totalTasks); }
%>
<!--打印样式-->
<style>
    .print-header {
        display: none;
        text-align: center;
        margin-bottom: 20px;
        padding-top: 20px;
    }
    @media print {
        body * { visibility: hidden; }
        #printArea, #printArea * { visibility: visible; }
        #printArea { position: absolute; left: 0; top: 0; width: 100%; }
        .print-hide { display: none !important; }
        .card {border: 1px solid #ddd !important; page-break-inside: avoid; margin-bottom: 10px; }
        .print-header { display: block !important; }
    }
</style>

<div id="printArea">
    <div class="print-header">
        <h2>团队驾驶舱</h2>
        <div>团队：<%= projectName %>项目开发团队 | 打印人：<%= Web.uname(request) %> | 时间：<%= new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm").format(new java.util.Date()) %></div>
    </div>

    <div class="page-title print-hide" style="display:flex; justify-content:space-between; align-items:center;">
        <div><h2>团队驾驶舱</h2><div class="sub">查看项目团队整体情况</div></div>
        <div>
            <button class="btn" onclick="window.print()">导出PDF</button>
            <a class="btn" href="<%= ctx %>/stat">返回统计报表首页</a>
        </div>
    </div>

    <div class="card print-hide" style="margin-bottom:20px;">
        <form method="get" action="<%= ctx %>/stat">
            <input type="hidden" name="action" value="teamdrive">
            请选择项目：
            <select name="projectId" onchange="this.form.submit()">
                <option value="">-- 请选择 --</option>
                <% for (int i = 0; i < teamProjects.size(); i++) {//逐个项目与当前选择核对
                    Map<String, String> p = teamProjects.get(i);
                    String selected = "";
                    if (p.get("id").equals(currentProjectId)) { selected = "selected"; }//正在被选中
                %>
                <option value="<%= p.get("id") %>" <%= selected %>><%= h(p.get("name")) %></option>
                <% } %>
            </select>
        </form>
    </div>
    <!--选择了项目后渲染内容-->
    <% if (projectInfo != null) { %>
    <div id="teamContainer">
        <div style="display:flex; flex-wrap:wrap; gap:15px; margin-bottom:20px;">
            <div class="stat" style="width: calc(33% - 15px);">
                <div class="label">项目团队任务完成率</div>
                <div class="value"><%= taskDoneRate %>%</div>
                <div class="bar-track" style="margin-top:10px;"><div class="bar-fill" style="width:<%= taskDoneRate %>%"></div></div>
            </div>
            <div class="stat" style="width: calc(33% - 15px);">
                <div class="label">项目成员数</div>
                <div class="value"><%= memberCount %></div>
            </div>
            <div class="stat" style="width: calc(33% - 15px);">
                <div class="label">项目截止日期</div>
                <div class="value" style="font-size:20px;"><%= h(projectInfo.get("end_date")) %></div>
            </div>
            <div class="stat" style="width: calc(33% - 15px);">
                <div class="label">延期任务数</div>
                <div class="value"><%= teamDelayTask %></div>
            </div>
            <div class="stat" style="width: calc(33% - 15px);">
                <div class="label">超期任务数</div>
                <div class="value" style="color:#dc3545;"><%= teamOverdueTask %></div>
            </div>
            <div class="stat" style="width: calc(33% - 15px);">
                <div class="label">项目团队工时统计</div>
                <%
                    String estStr = "0"; String actStr = "0";
                    if (hours != null && hours.get("est") != null) { estStr = hours.get("est"); }
                    if (hours != null && hours.get("act") != null) { actStr = hours.get("act"); }
                %>
                <div class="value" style="font-size:18px;">预估 <%= estStr %></div>
                <div class="value" style="font-size:18px;">实际 <%= actStr %></div>
            </div>
        </div>
        <div class="card">
            <!--超出标红否则为绿，超出时进度条也只到100%-->
            <h3>超支/节约分析</h3>
            <%
                double bud = 0, actCost = 0;
                if (cost != null) {
                    try { bud = Double.parseDouble(cost.get("budget")); } catch(Exception e){}
                    try { actCost = Double.parseDouble(cost.get("actual_cost")); } catch(Exception e){}
                }
                double diff = actCost - bud;
                String color;
                String text;
                if (diff > 0) {
                    color = "red";
                    text = "超支";
                } else {
                    color = "green";
                    text = "节约";
                }
                //成本相对预算比例
                int actRate = 0;
                if (bud > 0) {
                    actRate = (int)Math.round(actCost / bud * 100);
                }
                //进度条宽度上限100%避免溢出
                int actBarWidth = actRate;
                if (actBarWidth > 100) { actBarWidth = 100; }
            %>
            <div style="font-size:18px; color:<%= color %>; font-weight:bold;">
                <%= text %>金额：<%= String.format("%.2f", Math.abs(diff)) %> 元
            </div>
            <div class="bar-row" style="margin-top:10px;">
                <div class="bar-label">实际成本</div>
                <div class="bar-track"><div class="bar-fill" style="width:<%= actBarWidth %>%; background:<%= color %>;"></div></div>
                <div class="bar-num"><%= actCost %></div>
            </div>
            <div class="bar-row">
                <div class="bar-label">预算</div>
                <div class="bar-track"><div class="bar-fill" style="width:100%; background:#007bff;"></div></div>
                <div class="bar-num"><%= bud %></div>
            </div>
        </div>

        <div class="card">
            <!--超出标红否则为绿，超出时进度条也只到100%-->
            <h3>资源负载统计</h3>
            <table class="grid">
                <thead><tr><th>成员</th><th>预估工时</th><th>实际工时</th><th>负载率</th></tr></thead>
                <tbody>
                <% for (int i = 0; i < resourceLoad.size(); i++) {
                    Map<String, String> r = resourceLoad.get(i);
                    double personEst = 0, personAct = 0;
                    try { personEst = Double.parseDouble(r.get("est")); } catch(Exception e){}
                    try { personAct = Double.parseDouble(r.get("act")); } catch(Exception e){}
                    int rate = 0; if (personEst > 0) { rate = (int)Math.round(personAct / personEst * 100); }
                    String barColor = "green"; if (rate > 100) { barColor = "red"; }
                %>
                <tr>
                    <td><%= h(r.get("user_name")) %></td>
                    <td><%= personEst %></td>
                    <td><%= personAct %></td>
                    <td>
                        <div class="bar-track"><div class="bar-fill" style="width:<%= Math.min(rate, 100) %>%; background:<%= barColor %>;"></div></div>
                        <span style="font-size:12px; color:<%= barColor %>;"><%= rate %>%</span>
                    </td>
                </tr>
                <% } %>
                </tbody>
            </table>
        </div>

        <div style="display:flex; gap:15px;">
            <div class="card" style="flex:1;">
                <h3>任务状态分布</h3>
                <% for (int i = 0; i < taskStatus.size(); i++) {
                    Map<String, String> r = taskStatus.get(i);
                    long c = 0; try { c = Long.parseLong(r.get("cnt")); } catch(Exception e){}
                %>
                <div class="bar-row">
                    <div class="bar-label"><%= taskStatusText(r.get("status")) %></div>
                    <div class="bar-track"><div class="bar-fill" style="width:<%= Math.max(c * 5, 5) %>%"></div></div>
                    <div class="bar-num"><%= c %></div>
                </div>
                <% } %>
            </div>
            <div class="card" style="flex:1;">
                <h3>周报状态分布</h3>
                <% for (int i = 0; i < weeklyStatus.size(); i++) {
                    Map<String, String> r = weeklyStatus.get(i);
                    long c = 0; try { c = Long.parseLong(r.get("cnt")); } catch(Exception ignore){}
                %>
                <div class="bar-row">
                    <div class="bar-label"><%= weekStatusText(r.get("status")) %></div>
                    <div class="bar-track"><div class="bar-fill" style="width:<%= Math.max(c * 5, 5) %>%"></div></div>
                    <div class="bar-num"><%= c %></div>
                </div>
                <% } %>
            </div>
        </div>
    </div>
    <% } %>
</div>
<!--团队(项目)留言-->
<% if (projectInfo != null) { %>
<div class="card print-hide">
    <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:15px;">
        <h3 style="margin:0;">团队留言</h3>
        <button class="btn btn-primary" type="button" onclick="openMessageEditor()">新增留言</button>
    </div>
    <div id="messageList"></div>
</div>
<!--留言详情-->
<div id="messageDetailModal" style="display:none; position:fixed; left:0; top:0; width:100%; height:100%; background:rgba(0,0,0,0.5); z-index:9999;">
    <div style="position:relative; margin:80px auto; background:#fff; width:60%; max-height:70%; overflow:auto; padding:20px; border-radius:8px;">
        <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:10px;">
            <h3 id="messageDetailTitle" style="margin:0;"></h3>
            <button type="button" class="btn btn-sm" onclick="document.getElementById('messageDetailModal').style.display='none';">关闭</button>
        </div>
        <div style="color:#888; font-size:12px; margin-bottom:15px;" id="messageDetailMeta"></div>
        <div id="messageDetailContent" style="white-space:pre-wrap;"></div>
    </div>
</div>
<!--新建编辑框-->
<div id="messageEditorModal" style="display:none; position:fixed; left:0; top:0; width:100%; height:100%; background:rgba(0,0,0,0.5); z-index:9999;">
    <div style="position:relative; margin:80px auto; background:#fff; width:60%; padding:20px; border-radius:8px;">
        <h3 style="margin-top:0;">新增留言</h3>
        <div style="margin-bottom:10px;">
            <label>标题：</label>
            <input type="text" id="messageTitleInput" style="width:100%;" maxlength="200">
        </div>
        <div style="margin-bottom:15px;">
            <label>内容：</label>
            <textarea id="messageContentInput" style="width:100%; height:200px;"></textarea>
        </div>
        <div style="text-align:right;">
            <button class="btn" type="button" onclick="document.getElementById('messageEditorModal').style.display='none';">取消</button>
            <button class="btn btn-primary" type="button" onclick="saveMessage()">保存</button>
        </div>
    </div>
</div>
<script>
    var CURRENT_PROJECT_ID = '<%= currentProjectId %>';
    function escapeHtml(s) {//转义
        if (s === null || s === undefined) return '';
        return String(s).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;');
    }
    function loadMessages() {//获取留言列表
        fetch('<%= ctx %>/stat?action=listTeamMessages&projectId=' + encodeURIComponent(CURRENT_PROJECT_ID))
            .then(function(r) { return r.json(); })
            .then(function(data) {
                var list = document.getElementById('messageList');
                if (!data || data.length === 0) {
                    list.innerHTML = '<div class="empty" style="text-align:center; padding:20px;">暂无留言</div>';
                    return;
                }
                var html = '<table class="grid"><thead><tr><th>标题</th><th style="width:120px;">留言人</th><th style="width:180px;">时间</th><th style="width:100px;">操作</th></tr></thead><tbody>';
                data.forEach(function(m) {
                    html += '<tr>';
                    html += '<td><a href="javascript:void(0);" onclick="viewMessage(\'' + m.id + '\')" style="color:#007bff;">' + escapeHtml(m.title) + '</a></td>';
                    html += '<td>' + escapeHtml(m.user_name) + '</td>';
                    html += '<td>' + escapeHtml(m.create_time) + '</td>';
                    html += '<td><button class="btn btn-sm" type="button" onclick="deleteMessage(\'' + m.id + '\')" style="color:#dc3545;">删除</button></td>';
                    html += '</tr>';
                });
                html += '</tbody></table>';
                list.innerHTML = html;
            });
    }
    function viewMessage(id) {//详情
        fetch('<%= ctx %>/stat?action=getTeamMessage&id=' + id)
            .then(function(r) { return r.json(); })
            .then(function(data) {
                if (!data.ok) { alert('留言不存在'); return; }
                document.getElementById('messageDetailTitle').innerText = data.title;
                document.getElementById('messageDetailMeta').innerText = '留言人：' + data.user_name + ' | 时间：' + data.create_time;
                document.getElementById('messageDetailContent').innerText = data.content;
                document.getElementById('messageDetailModal').style.display = 'block';
            });
    }
    function openMessageEditor() {//新增
        document.getElementById('messageTitleInput').value = '';
        document.getElementById('messageContentInput').value = '';
        document.getElementById('messageEditorModal').style.display = 'block';
    }
    function saveMessage() {//存
        var title = document.getElementById('messageTitleInput').value.trim();
        var content = document.getElementById('messageContentInput').value;
        if (title === '') { alert('请填写标题'); return; }
        fetch('<%= ctx %>/stat', {
            method: 'POST',
            headers: {'Content-Type': 'application/x-www-form-urlencoded'},
            body: 'action=addTeamMessage&projectId=' + encodeURIComponent(CURRENT_PROJECT_ID) +
                '&title=' + encodeURIComponent(title) + '&content=' + encodeURIComponent(content)
        }).then(function(r) { return r.json(); }).then(function(data) {
            if (data.ok) {
                document.getElementById('messageEditorModal').style.display = 'none';
                loadMessages();
            } else {
                alert(data.msg || '保存失败');
            }
        });
    }
    function deleteMessage(id) {//删除
        if (!confirm('确定删除该留言吗？')) return;
        fetch('<%= ctx %>/stat', {
            method: 'POST',
            headers: {'Content-Type': 'application/x-www-form-urlencoded'},
            body: 'action=deleteTeamMessage&id=' + id
        }).then(function(r) { return r.json(); }).then(function(data) {
            if (data.ok) {
                loadMessages();
            } else {
                alert('删除失败');
            }
        });
    }

    loadMessages();
</script>
<% } %>

<script>
    setTimeout(function(){ location.reload(); }, 30000);//每30秒自动刷新整个页面获取最新数据
</script>
<%@ include file="/WEB-INF/inc/foot.jspf" %>