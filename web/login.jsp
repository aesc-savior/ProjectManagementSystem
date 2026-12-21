<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%
    String ctx = request.getContextPath();
    if (session.getAttribute("uid") != null) {
        response.sendRedirect(ctx + "/home/index.jsp");
        return;
    }
%>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>登录 · 项目管理系统</title>
    <link rel="stylesheet" href="<%= ctx %>/assets/css/app.css">
</head>
<body>
<div class="login-page">
    <div class="login-card">
        <h1>项目管理系统</h1>
        <div class="sub">项目 · 任务 · 周报 · 审批 · 统计</div>

        <% if ("1".equals(request.getParameter("error"))) { %>
        <div class="alert alert-error">账号或密码错误，或被停用。</div>
        <% } else if ("timeout".equals(request.getParameter("error"))) { %>
        <div class="alert alert-error">登录已过期，请重新登录。</div>
        <% } else if ("ip".equals(request.getParameter("error"))) { %>
        <div class="alert alert-error">当前访问 IP 不在系统登录白名单内，请联系管理员。</div>
        <% } else if ("expired".equals(request.getParameter("error"))) { %>
        <div class="alert alert-error">账号已过期，请联系管理员。</div>
        <% } %>
        <% if (request.getParameter("msg") != null) { %>
        <div class="alert alert-info"><%= request.getParameter("msg") %></div>
        <% } %>

        <form method="post" action="<%= ctx %>/auth?action=login">
            <div class="field">
                <label>登录账号</label>
                <input type="text" name="loginId" >
            </div>
            <div class="field">
                <label>登录密码</label>
                <input type="password" name="password" >
            </div>
            <button class="btn btn-primary" type="submit">登 录</button>
        </form>

    </div>
</div>
</body>
</html>
