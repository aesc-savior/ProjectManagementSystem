<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,java.util.*,pm.web.Web" %>
<% String pageTitle = "信息明细"; String active = "stat"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%
    //获取从后端传来的内容
    List<Map<String, String>> details = (List<Map<String, String>>) request.getAttribute("details");
    List<String> headers = (List<String>) request.getAttribute("headers");
    String title = (String) request.getAttribute("title");
    String type = request.getParameter("type");
    if (type == null) {
        type = "";
    }
    if (details == null) details = new ArrayList<Map<String, String>>();
    if (headers == null) headers = new ArrayList<String>();
    if (title == null) title = "明细";
    String printUser = Web.uname(request);
    String printTime = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm").format(new java.util.Date());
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
        <h2><%= title %></h2>
        <div>打印人：<%= printUser %> | 时间：<%= printTime %></div>
    </div>
    <div class="print-hide" style="height:20px;"></div>
    <div class="page-title print-hide" style="display:flex; justify-content:space-between; align-items:center;">
        <div>
            <h2><%= title %></h2>
            <div class="sub">共 <b><%= details.size() %></b> 条数据</div>
        </div>
        <div>
            <a class="btn btn-primary" href="<%= ctx %>/stat?action=export&type=<%= type %>" style="background:#28a745; color:#fff;">导出为Excel</a>
            <button class="btn" onclick="window.print()">打印</button>
            <a class="btn" href="<%= ctx %>/stat?action=mydrive">返回个人驾驶舱</a>
        </div>
    </div>
    <div class="card">
        <table class="grid">
            <thead>
            <tr>
                <% for (int i = 0; i < headers.size(); i++) {//循环遍历表头
                    String h = headers.get(i);
                %>
                <th><%= h %></th>
                <% } %>
            </tr>
            </thead>
            <tbody>
            <% for (int i = 0; i < details.size(); i++) {//循环取出每行数据
                Map<String, String> r = details.get(i);
                List<String> rowData = new ArrayList<String>();
                //根据类型按对应的数据顺序装入
                if ("myProjects".equals(type)) {
                    rowData.add(r.get("name"));
                    rowData.add(r.get("budget"));
                    rowData.add(r.get("actual_cost"));
                    rowData.add(r.get("status"));
                    rowData.add(r.get("owner_name"));
                } else if ("myTasks".equals(type)) {
                    rowData.add(r.get("title"));
                    rowData.add(r.get("project_name"));
                    rowData.add(r.get("status"));
                    rowData.add(r.get("due_date"));
                } else if ("delayTasks".equals(type)) {
                    rowData.add(r.get("title"));
                    rowData.add(r.get("project_name"));
                    rowData.add(r.get("latest_due"));
                    rowData.add(r.get("opinion"));
                } else if ("overdueProjects".equals(type)) {
                    rowData.add(r.get("name"));
                    rowData.add(r.get("end_date"));
                    rowData.add(r.get("status"));
                } else if ("overdueTasks".equals(type)) {
                    rowData.add(r.get("title"));
                    rowData.add(r.get("project_name"));
                    rowData.add(r.get("due_date"));
                    rowData.add(r.get("status"));
                }
            %>
            <tr>
                <% for (int j = 0; j < rowData.size(); j++) {//遍历这行的单元格将数据库里存的状态数据转为方便阅读的中文
                    String val = rowData.get(j);             //如果不是状态则直接输出该单元格，是则转为中文后输出该单元格
                    if ("PENDING".equals(val)) val = "待启动";
                    if ("RUNNING".equals(val)) val = "进行中";
                    if ("PAUSED".equals(val)) val = "暂停";
                    if ("DONE".equals(val)) val = "已完成";
                    if ("CANCELED".equals(val)) val = "已取消";
                    if ("ARCHIVED".equals(val)) val = "已归档";
                    if ("TODO".equals(val)) val = "待开始";
                    if ("DOING".equals(val)) val = "进行中";
                %>
                <td><%=h(val)%></td><!--用h()防止内容被当成样式-->
                <% } %>
            </tr>
            <% } %>
            </tbody>
        </table>
        <% if (details.isEmpty()) { %>
        <div class="empty" style="text-align:center; padding:20px;">暂无数据</div>
        <% } %>
    </div>
</div>
<%@ include file="/WEB-INF/inc/foot.jspf" %>