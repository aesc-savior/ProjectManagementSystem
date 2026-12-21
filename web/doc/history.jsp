<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="pm.dao.*,java.util.*" %>
<% String pageTitle = "历史版本"; String active = "doc"; %>
<%@ include file="/WEB-INF/inc/head.jspf" %>
<%
    List<Map<String, String>> rows = (List<Map<String, String>>) request.getAttribute("rows");
    if (rows == null) rows = new ArrayList<Map<String, String>>();
    String docName = (String) request.getAttribute("docName");
%>
<div class="page-title" style="display:flex; justify-content:space-between; align-items:center;">
    <div>
        <h2><%= h(docName) %>文档历史版本</h2>
        <div class="sub">共 <b><%= rows.size() %></b> 个版本</div>
    </div>
    <div>
        <a class="btn btn-primary" href="<%= ctx %>/doc?action=list">返回文档管理</a>
    </div>
</div>

<div class="card">
    <table class="grid">
        <thead>
        <tr>
            <th>版本号</th>
            <th>文件名</th>
            <th>说明</th>
            <th>标签</th>
            <th>密级</th>
            <th>大小</th>
            <th>上传时间</th>
            <th>操作</th>
        </tr>
        </thead>
        <tbody>
        <% for (int i = 0; i < rows.size(); i++) {
            Map<String, String> r = rows.get(i);
            long size = 0;
            try { size = Long.parseLong(r.get("size")); } catch (Exception e) { }

            String sizeStr = "";
            if (size > 1024 * 1024) {
                sizeStr = String.format("%.1f MB", size / (1024.0 * 1024.0));
            } else {
                sizeStr = String.format("%.1f KB", size / 1024.0);
            }
            String vis = r.get("visibility");
            String permNames = r.get("perm_names");
            if (permNames == null) permNames = "";
            String visStr = "项目成员可见";
            if ("PUBLIC".equals(vis)) visStr = "公开";
            else if ("PRIVATE".equals(vis)) {
                visStr = "仅指定人员";
                if (!permNames.isEmpty()) visStr += "（" + permNames + "）";
                else visStr += "（无）";
            }
        %>
        <tr>
            <td><strong>v<%= r.get("version") %></strong></td>
            <td><%= h(r.get("name")) %></td>
            <td><%= h(r.get("description")) %></td>
            <td><%= h(r.get("tags")) %></td>
            <td><%= h(visStr) %></td>
            <td><%= sizeStr %></td>
            <td><%= h(r.get("create_time")) %></td>
            <td class="ops">
                <a class="btn btn-sm" href="<%= ctx %>/doc?action=preview&id=<%= r.get("id") %>" target="_blank">预览</a>
                <a class="btn btn-sm" href="<%= ctx %>/doc?action=download&id=<%= r.get("id") %>">下载</a>
                <button class="btn btn-sm" onclick="editDoc('<%= r.get("id") %>', '<%= h(r.get("name")).replace("'","\\'") %>', '<%= h(r.get("description")).replace("'","\\'") %>', '<%= h(r.get("tags")).replace("'","\\'") %>', '<%= vis %>', '<%= r.get("project_id") %>', '<%= r.get("uploader_id") %>')">编辑</button>
                <form method="post" action="<%= ctx %>/doc?action=delete&id=<%= r.get("id") %>" style="display:inline" onsubmit="return confirm('确认移入回收站？')">
                    <input type="hidden" name="returnHistory" value="1">
                    <button class="btn btn-sm btn-danger" type="submit">删除</button>
                </form>
                <form method="post" action="<%= ctx %>/doc?action=rollback&id=<%= r.get("id") %>" style="display:inline" onsubmit="return confirm('确认回滚到该版本吗？回滚后版本号将变为最新。')">
                    <button class="btn btn-sm btn-warning" type="submit">回滚</button>
                </form>
            </td>
        </tr>
        <% } %>
        </tbody>
    </table>
</div>

<form id="editForm" method="post" action="<%= ctx %>/doc?action=updateInfo" style="display:none;">
    <input type="hidden" name="id" id="editId">
    <input type="hidden" name="name" id="editName">
    <input type="hidden" name="description" id="editDesc">
    <input type="hidden" name="tags" id="editTags">
    <input type="hidden" name="visibility" id="editVisibility">
    <input type="hidden" name="returnHistory" value="1"><!--提供returnHistory方便后端改完名后重定向-->
    <div id="allowedHiddenBox"></div>
</form>

<!-- 编辑框 -->
<div id="editModal" style="display:none; position:fixed; left:0; top:0; width:100%; height:100%; background:rgba(0,0,0,0.5); z-index:9999;">
    <div style="position:relative; margin:80px auto; background:#fff; width:520px; padding:20px; border-radius:8px;">
        <h3 style="margin-top:0;">编辑文档</h3>
        <div style="margin-bottom:10px;">
            <label>文件名：</label>
            <input type="text" id="mName" style="width:100%;">
        </div>
        <div style="margin-bottom:10px;">
            <label>说明：</label>
            <input type="text" id="mDesc" style="width:100%;">
        </div>
        <div style="margin-bottom:10px;">
            <label>标签：</label>
            <input type="text" id="mTags" style="width:100%;">
        </div>
        <div style="margin-bottom:15px;">
            <label>密级：</label>
            <select id="mVis" onchange="toggleAllowedBox()" style="width:100%;">
                <option value="PROJECT">项目成员可见</option>
                <option value="PUBLIC">公开</option>
                <option value="PRIVATE">仅指定人员</option>
            </select>
        </div>
        <div id="allowedBox" style="margin-bottom:15px; display:none;">
            <label>指定人员(多选)：</label>
            <select id="allowedSelect" multiple style="width:100%; height:120px;">
            </select>
        </div>
        <div style="text-align:right;">
            <button class="btn" type="button" onclick="document.getElementById('editModal').style.display='none';">取消</button>
            <button class="btn btn-primary" type="button" onclick="submitEdit()">保存</button>
        </div>
    </div>
</div>

<script>
    function toggleAllowedBox() {
        var vis = document.getElementById("mVis").value;
        if (vis === "PRIVATE") {
            document.getElementById("allowedBox").style.display = "block";
        } else {
            document.getElementById("allowedBox").style.display = "none";
        }
    }

    function fillAllowedSelect(projectId, selectedIds, excludeUid) {
        var sel = document.getElementById("allowedSelect");
        sel.innerHTML = "";
        var url = '<%= ctx %>/doc?action=projectMembers&projectId=' + encodeURIComponent(projectId);
        if (excludeUid) url += '&excludeUid=' + encodeURIComponent(excludeUid);
        fetch(url)
            .then(function(r) { return r.json(); })
            .then(function(list) {
                for (var i = 0; i < list.length; i++) {
                    var opt = document.createElement("option");
                    opt.value = list[i].id;
                    opt.text = list[i].name;
                    if (selectedIds.indexOf(list[i].id) >= 0) opt.selected = true;
                    sel.appendChild(opt);
                }
            });
    }

    function editDoc(id, name, desc, tags, visibility, projectId, excludeUid) {
        document.getElementById("editId").value = id;
        document.getElementById("mName").value = name;
        document.getElementById("mDesc").value = desc;
        document.getElementById("mTags").value = tags;
        document.getElementById("mVis").value = visibility;
        toggleAllowedBox();
        if (visibility === "PRIVATE") {
            fetch('<%= ctx %>/doc?action=permissionNames&id=' + id)
                .then(function(r) { return r.json(); })
                .then(function(list) {
                    var ids = [];
                    for (var i = 0; i < list.length; i++) ids.push(list[i].id);
                    fillAllowedSelect(projectId, ids, excludeUid);
                });
        } else {
            fillAllowedSelect(projectId, [], excludeUid);
        }
        document.getElementById("editModal").style.display = "block";
    }

    function submitEdit() {
        document.getElementById("editName").value = document.getElementById("mName").value;
        document.getElementById("editDesc").value = document.getElementById("mDesc").value;
        document.getElementById("editTags").value = document.getElementById("mTags").value;
        var vis = document.getElementById("mVis").value;
        document.getElementById("editVisibility").value = vis;
        var box = document.getElementById("allowedHiddenBox");
        box.innerHTML = "";
        if (vis === "PRIVATE") {
            var sel = document.getElementById("allowedSelect");
            for (var i = 0; i < sel.options.length; i++) {
                if (sel.options[i].selected) {
                    var inp = document.createElement("input");
                    inp.type = "hidden";
                    inp.name = "allowedUsers";
                    inp.value = sel.options[i].value;
                    box.appendChild(inp);
                }
            }
        }
        document.getElementById("editForm").submit();
    }
</script>
<%@ include file="/WEB-INF/inc/foot.jspf" %>