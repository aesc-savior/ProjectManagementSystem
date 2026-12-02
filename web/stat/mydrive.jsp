<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,java.util.*,java.text.DecimalFormat,pm.web.Web" %>
<% String pageTitle = "个人驾驶舱"; String active = "stat"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%
  //权限
  String uid = Web.uid(request);
  boolean all = Web.isAdmin(request);
  //个人驾驶舱呈现的数据内容
  long projectTotal = ProjectDao.countAll(uid, all);
  long taskTotal = StatDao.countMyTasks(uid);
  long taskDone = StatDao.countMyDoneTasks(uid);
  long delayTaskCount = StatDao.myDelayTasks(uid).size();
  long overdueProjCount = StatDao.myOverdueProjects(uid, all).size();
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
  List<Map<String, String>> projectStatus = ProjectDao.countByStatus(uid, all);
  List<Map<String, String>> taskStatus = StatDao.myTaskStatus(uid, all);
  if (projectStatus == null) projectStatus = new ArrayList<Map<String, String>>();
  if (taskStatus == null) taskStatus = new ArrayList<Map<String, String>>();
%>
<!--打印样式-->
<style>
  @media print {
    body * { visibility: hidden; }
    #printArea, #printArea * { visibility: visible; }
    #printArea { position: absolute; left: 0; top: 0; width: 100%; }
    .print-hide { display: none !important; }
    .card {border: 1px solid #ddd !important; page-break-inside: avoid; margin-bottom: 10px; }
  }
</style>
<div id="printArea">
  <div style="display: none; text-align: center; margin-bottom: 20px; padding-top: 20px;">
    <h2>个人驾驶舱</h2>
    <div>打印人：<%= Web.uname(request) %> | 时间：<%= new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm").format(new java.util.Date()) %></div>
  </div>
  <div class="print-hide" style="height:20px;"></div>
  <div class="page-title print-hide" style="display:flex; justify-content:space-between; align-items:center;">
    <div><h2>个人驾驶舱</h2><div class="sub">点击卡片以查看详情</div></div>
    <div>
      <button class="btn" onclick="window.print()">导出PDF</button>
      <a class="btn" href="<%= ctx %>/stat">返回统计报表首页</a>
    </div>
  </div>
  <!--5个卡片，内容同首页-->
  <!--在个人驾驶舱中，5个卡片增加为按钮，点击可跳转查看明细并可以导出excel或PDF-->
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
  <!--与首页做出差异性：去掉对完成任务作用不大的周报状态统计，增添对工作作用大的个人工时统计并凸出:项目、任务状态并排而工时独占一行-->
  <div style="display:flex; gap:15px; margin-bottom:20px;">
    <div class="card" style="flex:1;">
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
    <div class="card" style="flex:1;">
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
  window.onload = function() {
    refreshDashboard();
    loadCostTable();
    setInterval(function() {
      refreshDashboard();
      loadCostTable();
    }, 30000);//每30秒自动更新整个驾驶舱
  };
</script>
<%@ include file="/WEB-INF/inc/foot.jspf" %>