package pm.dao;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class DocDao {
    //项目文档相关查询：项目文档表、项目名称与状态、上传文档的用户名称
// select
//    pm_doc.id,
//    pm_doc.project_id,
//    pm_doc.task_id,
//    pm_doc.name,
//    pm_doc.ext,
//    pm_doc.size,
//    pm_doc.path,
//    pm_doc.version,
//    pm_doc.visibility,
//    pm_doc.uploader_id,
//    pm_doc.create_time,
//    pm_doc.description,
//    pm_doc.tags,
//    pm_doc.category,
//
//    pm_project.name as project_name,
//    pm_project.status as project_status,
//
//    pm_user.user_name as uploader
//
//from pm_doc
//join pm_project on pm_project.id = pm_doc.project_id
//left join pm_user on pm_user.id = pm_doc.uploader_id;可能上传该文档的用户被删除但是文档仍然有用，比如员工离职
    private static final String BASE_SELECT =
            "select d.id, d.project_id, d.task_id, d.name, d.ext, d.size, d.path, d.file_hash, d.version,"
                    + " d.visibility, d.uploader_id, d.create_time, d.description, d.tags, d.category, d.del_flag, d.del_time,"
                    + " p.name as project_name, p.status as project_status, u.user_name as uploader,"
                    + " (select ifnull(group_concat(u2.user_name separator ','),'') from pm_doc_permission dp"
                    + "  join pm_user u2 on u2.id=dp.user_id where dp.doc_id=d.id) as perm_names"
                    + " from pm_doc d join pm_project p on p.id=d.project_id"
                    + " left join pm_user u on u.id=d.uploader_id";

    private static String buildDocWhere(String projectId, String taskId, String status, String keyword,
                                        String isRecycle, String ext, String uploaderScope,
                                        String dateFrom, String dateTo, String hash, String uid, boolean all) {
        List<String> w = new ArrayList<String>();
        boolean isPublicTab = "public".equals(projectId);
        if ("1".equals(isRecycle)) {
            w.add("d.del_flag=1 and p.del_flag=0");
        } else {
            w.add("d.del_flag=0 and p.del_flag=0");
            //判断当前用户能看到哪些版本的文档，只能看到自己权限能看到的最新版本
            String permCondition = "(d2.visibility='PUBLIC' or d2.uploader_id=" + Db.esc(uid);
            if (all) {
                permCondition += " or 1=1";
            } else {
                permCondition += " or (d2.visibility='PROJECT' and exists(select 1 from pm_project_member m where m.project_id=d2.project_id and m.user_id=" + Db.esc(uid) + "))";
                permCondition += " or exists(select 1 from pm_doc_permission dp where dp.doc_id=d2.id and dp.user_id=" + Db.esc(uid) + ")";
            }
            permCondition += ")";
            w.add(" d.version = (SELECT MAX(d2.version) FROM pm_doc d2 WHERE d2.project_id = d.project_id AND d2.task_id = d.task_id AND d2.name = d.name AND d2.del_flag = 0 AND " + permCondition + ") ");
        }
        if (isPublicTab) {
            w.add("d.visibility = 'PUBLIC'");
            w.add("p.id NOT IN (select project_id from pm_project_member where user_id=" + Db.esc(uid) + ") and p.owner_id != " + Db.esc(uid));
        } else {
            if (Db.isId(projectId)) {
                w.add("d.project_id=" + projectId);
                if (Db.isId(taskId)) w.add("d.task_id=" + taskId);
            }
        }
        if (status != null && !status.trim().isEmpty()) w.add("p.status='" + Db.esc(status) + "'");
        if (keyword != null && !keyword.trim().isEmpty()) {
            String k = Db.esc(keyword);
            w.add("(d.name like '%" + k + "%' or d.description like '%" + k + "%' or d.tags like '%" + k + "%')");
        }
        if (ext != null && !ext.trim().isEmpty() && !"ALL".equals(ext)) w.add("d.ext='" + Db.esc(ext) + "'");
        if ("mine".equals(uploaderScope)) w.add("d.uploader_id=" + Db.esc(uid));
        else if ("others".equals(uploaderScope)) w.add("(d.uploader_id is null or d.uploader_id <> " + Db.esc(uid) + ")");
        if (dateFrom != null && dateFrom.matches("\\d{4}-\\d{2}-\\d{2}")) w.add("d.create_time >= '" + dateFrom + " 00:00:00'");
        if (dateTo != null && dateTo.matches("\\d{4}-\\d{2}-\\d{2}")) w.add("d.create_time <= '" + dateTo + " 23:59:59'");
        if (hash != null && !hash.trim().isEmpty()) w.add("d.file_hash='" + Db.esc(hash) + "'");
        String where = " where " + String.join(" and ", w);
        if (!isPublicTab) where += ProjectDao.scope(uid, all);
        return where;
    }

    private static String buildOrder(String orderBy) {
        String order = " order by d.create_time desc, d.id desc";
        if ("name_asc".equals(orderBy)) order = " order by d.name asc, d.id desc";
        else if ("name_desc".equals(orderBy)) order = " order by d.name desc, d.id desc";
        else if ("time_asc".equals(orderBy)) order = " order by d.create_time asc, d.id asc";
        else if ("time_desc".equals(orderBy)) order = " order by d.create_time desc, d.id desc";
        else if ("size_asc".equals(orderBy)) order = " order by d.size asc, d.id desc";
        else if ("size_desc".equals(orderBy)) order = " order by d.size desc, d.id desc";
        else if ("ext_asc".equals(orderBy)) order = " order by d.ext asc, d.id desc";
        else if ("ext_desc".equals(orderBy)) order = " order by d.ext desc, d.id desc";
        else if ("id_desc".equals(orderBy)) order = " order by d.id desc";
        return order;
    }

    //去重时每种非空哈希只保留create_time距今最久的一条
    private static List<Map<String, String>> dedupRows(List<Map<String, String>> rows) {
        Map<String, Map<String, String>> earliest = new HashMap<String, Map<String, String>>();
        for (int i = 0; i < rows.size(); i++) {
            Map<String, String> row = rows.get(i);
            String h = row.get("file_hash");
            if (h == null || h.trim().isEmpty()) continue;
            Map<String, String> cur = earliest.get(h);
            if (cur == null) {
                earliest.put(h, row);
            } else {
                String ct = row.get("create_time");
                String curCt = cur.get("create_time");
                boolean replace = false;
                if (ct != null && curCt != null) {
                    if (ct.compareTo(curCt) < 0) replace = true;
                    else if (ct.equals(curCt)) {
                        try {
                            if (Long.parseLong(row.get("id")) < Long.parseLong(cur.get("id"))) replace = true;
                        } catch (Exception ignore) {}
                    }
                }
                if (replace) earliest.put(h, row);
            }
        }
        Set<String> keepIds = new HashSet<String>();
        for (Map<String, String> r : earliest.values()) keepIds.add(r.get("id"));
        List<Map<String, String>> out = new ArrayList<Map<String, String>>();
        for (int i = 0; i < rows.size(); i++) {
            Map<String, String> row = rows.get(i);
            String h = row.get("file_hash");
            if (h == null || h.trim().isEmpty() || keepIds.contains(row.get("id"))) out.add(row);
        }
        return out;
    }
    public static List<Map<String, String>> queryDocs(String projectId, String taskId, String status, String keyword,
                                                      String orderBy, String isRecycle, String ext, String uploaderScope,
                                                      String dateFrom, String dateTo, String hash, boolean removeDup,
                                                      String uid, boolean all, int page, int size) {
        if (page < 1) page = 1;
        if (size < 1) size = 200;
        String where = buildDocWhere(projectId, taskId, status, keyword, isRecycle, ext, uploaderScope, dateFrom, dateTo, hash, uid, all);
        String order = buildOrder(orderBy);
        if (removeDup) {
            List<Map<String, String>> rows = Db.query(BASE_SELECT + where + order + " limit 5000");
            List<Map<String, String>> filtered = dedupRows(rows);
            int from = (page - 1) * size;
            if (from >= filtered.size()) return new ArrayList<Map<String, String>>();
            int to = from + size;
            if (to > filtered.size()) to = filtered.size();
            return new ArrayList<Map<String, String>>(filtered.subList(from, to));
        } else {
            int offset = (page - 1) * size;
            return Db.query(BASE_SELECT + where + order + " limit " + offset + "," + size);
        }
    }
    //统计当前筛选结果下的总条数(分页用)
    public static long countDocs(String projectId, String taskId, String status, String keyword,
                                 String isRecycle, String ext, String uploaderScope,
                                 String dateFrom, String dateTo, String hash, boolean removeDup,
                                 String uid, boolean all) {
        if (removeDup) {
            String where = buildDocWhere(projectId, taskId, status, keyword, isRecycle, ext, uploaderScope, dateFrom, dateTo, hash, uid, all);
            String order = buildOrder("id_desc");
            List<Map<String, String>> rows = Db.query(BASE_SELECT + where + order + " limit 5000");
            return dedupRows(rows).size();
        } else {
            String where = buildDocWhere(projectId, taskId, status, keyword, isRecycle, ext, uploaderScope, dateFrom, dateTo, hash, uid, all);
            return Db.queryLong("select count(*) from pm_doc d join pm_project p on p.id=d.project_id" + where);
        }
    }
    public static List<Map<String, String>> list(String projectId, String taskId, String status, String keyword,
                                                 String orderBy, String isRecycle, String ext, String uploaderScope,
                                                 String dateFrom, String dateTo, String hash, boolean removeDup,
                                                 String uid, boolean all, int page, int size) {
        return queryDocs(projectId, taskId, status, keyword, orderBy, isRecycle, ext, uploaderScope,
                dateFrom, dateTo, hash, removeDup, uid, all, page, size);
    }
    public static List<Map<String, String>> detailList(String projectId, String taskId, String status, String keyword,
                                                       String orderBy, String ext, String uploaderScope,
                                                       String dateFrom, String dateTo, String hash, boolean removeDup,
                                                       String uid, boolean all) {
        return queryDocs(projectId, taskId, status, keyword, orderBy, "0", ext, uploaderScope,
                dateFrom, dateTo, hash, removeDup, uid, all, 1, 5000);
    }
    public static List<Map<String, String>> exportList(String projectId, String taskId, String status, String keyword,
                                                       String orderBy, String ext, String uploaderScope,
                                                       String dateFrom, String dateTo, String hash, boolean removeDup,
                                                       String uid, boolean all) {
        return queryDocs(projectId, taskId, status, keyword, orderBy, "0", ext, uploaderScope,
                dateFrom, dateTo, hash, removeDup, uid, all, 1, 5000);
    }
    //移交清单显示当前筛选结果下uploader为当前用户的文档
    public static List<Map<String, String>> handoverList(String projectId, String taskId, String status, String keyword,
                                                         String ext, String dateFrom, String dateTo, String hash, boolean removeDup,
                                                         String uid, boolean all) {
        return queryDocs(projectId, taskId, status, keyword, "time_desc", "0", ext, "mine",
                dateFrom, dateTo, hash, removeDup, uid, all, 1, 500);
    }
    public static List<Map<String, String>> listTreeProjects(String uid, boolean all) {
        String sql = "select p.id, p.name, p.status, "//同时提取出状态方便写状态文件夹
                + " (select ifnull(sum(size),0) from pm_doc d where d.project_id = p.id and d.del_flag=0) as total_size, "//文件夹总大小，不计回收站
                + " (select ifnull(max(create_time),'') from pm_doc d where d.project_id = p.id and d.del_flag=0) as last_update "//文件夹最后更新时间
                + " from pm_project p where p.del_flag=0" + ProjectDao.scope(uid, all) + " order by p.id desc";
        return Db.query(sql);
    }

    public static List<Map<String, String>> listTreeTasks(String projectId) {
        String sql = "select t.id, t.title, t.project_id, "//任务文件夹
                + " (select ifnull(sum(size),0) from pm_doc d where d.task_id = t.id and d.del_flag=0) as total_size, "
                + " (select ifnull(max(create_time),'') from pm_doc d where d.task_id = t.id and d.del_flag=0) as last_update "
                + " from pm_task t where t.del_flag=0 and t.project_id=" + projectId + " order by t.id desc";
        return Db.query(sql);
    }

    public static List<Map<String, String>> listProjectMembers(String projectId, String selfUid) {//哪些人有权限可以看到文档
        String sql = "select u.id, u.user_name from pm_user u join pm_project_member m on u.id = m.user_id where m.project_id = " + projectId;
        if (Db.isId(selfUid)) sql += " and u.id != " + selfUid;//上传者自己默认可以看到文档
        return Db.query(sql);
    }

    public static List<Map<String, String>> listTaskMembers(String projectId, String taskId, String selfUid) {
        String sql = "select id, user_name from pm_user where id in ("
                + " select assignee_id from pm_task where id=" + taskId
                + " union select owner_id from pm_project where id=" + projectId + ")";
        if (Db.isId(selfUid)) sql += " and id != " + selfUid;
        return Db.query(sql);
    }

    public static Map<String, String> get(String id) {   //直接通过ID找文档的抓手
        if (!Db.isId(id)) return null;
        return Db.queryOne(BASE_SELECT + " where d.id=" + id);
    }

    public static int nextVersion(String projectId, String taskId, String name) {//上传和编辑改名时的最新版本号
        String finalTaskId = "0";//要求属于同一项目同一任务的才算同名文档需要不同版本号区分(同一项目无所属任务的各个文档也要区分)
        if (taskId != null && !taskId.trim().isEmpty() && !"null".equals(taskId)) {
            finalTaskId = taskId;
        }
        String sql = "select ifnull(max(version), 0) from pm_doc " +
                "where project_id=" + Db.esc(projectId) +
                " and task_id=" + Db.esc(finalTaskId) +
                " and name='" + Db.esc(name) + "'";
        return (int) Db.queryLong(sql) + 1;
    }

    public static void add(String projectId, String taskId, String name, String ext, long size,
                           String path, String visibility, String uploaderId, String description, String tags, String fileHash) {
        int version = nextVersion(projectId, taskId, name);//获取新存入文档应得的版本号
        if (path != null) path = path.replace('\\', '/');// 替换防止数据库内存的路径乱码
        String docTaskId = "0"; //未关联则设置关联任务ID为0方便辨认
        if (Db.isId(taskId)) {  //文档是否关联着一个任务？
            docTaskId = taskId;
        }
        if (fileHash == null) fileHash = "";
        Db.update("insert into pm_doc(project_id,task_id,name,ext,size,path,file_hash,version,visibility,"
                + "uploader_id,create_time,del_flag,description,tags) values(" + Db.esc(projectId) + ","
                + docTaskId + ",'" + Db.esc(name) + "','" + Db.esc(ext) + "',"
                + size + ",'" + Db.esc(path) + "','" + Db.esc(fileHash) + "'," + version + ",'" + Db.esc(visibility) + "',"
                + Db.esc(uploaderId) + ",'" + Db.now() + "',0,'" + Db.esc(description) + "','" + Db.esc(tags) + "')");//now获取当前时间
    }
    //编辑可改name/description/tags/visibility；
    //visibility变更不自动改permission，手动修改allowedUsers后先删后插传入
    public static void updateInfo(String id, String name, String description, String tags, String visibility, String[] allowedUsers) {
        if (Db.isId(id)) {
            Map<String, String> old = get(id);
            if (old != null) {
                int version = Integer.parseInt(old.get("version"));
                //如改名则重新计算版本号
                if (!old.get("name").equals(name)) {
                    version = nextVersion(old.get("project_id"), old.get("task_id"), name);
                }
                //可见范围白名单校验：只允许 PUBLIC/PROJECT/PRIVATE，空则保持原值
                String vis = old.get("visibility");
                if ("PUBLIC".equals(visibility) || "PROJECT".equals(visibility) || "PRIVATE".equals(visibility)) {
                    vis = visibility;
                }
                Db.update("update pm_doc set name='" + Db.esc(name) + "', version=" + version + ", description='" + Db.esc(description)
                        + "', tags='" + Db.esc(tags) + "', visibility='" + Db.esc(vis) + "' where id=" + id); //不修改文件内容，只修改名字、描述、标签、可见范围和对应的版本号
                //PRIVATE 且显式传了 allowedUsers（包括空数组表示清空）才覆盖权限
                if ("PRIVATE".equals(vis) && allowedUsers != null) {
                    Db.update("delete from pm_doc_permission where doc_id=" + id);
                    addPermissions(id, allowedUsers);
                }
            }
        }  //暂定不修改create_time
    }

    public static void delete(String id) {  //进入回收站
        if (Db.isId(id)) Db.update("update pm_doc set del_flag=1, del_time='" + Db.now() + "' where id=" + id);
    }

    public static void forceDelete(String id) {  //彻底删除(暂时只删除数据库记录)
        if (Db.isId(id)) {  //暂时未删除真实文件，可能回滚项目功能会使用？待回滚开发完成
            Db.update("delete from pm_doc where id=" + id);
            Db.update("delete from pm_doc_permission where doc_id=" + id);
        }
    }

    public static void restore(String id) {
        if (Db.isId(id)) Db.update("update pm_doc set del_flag=0, del_time=null where id=" + id);
    }
    //回收站中超过30天的文档彻底删除
    public static List<Map<String, String>> purgeExpired() {
        List<Map<String, String>> expired = Db.query("select id, name from pm_doc where del_flag=1 and del_time is not null and del_time < date_sub(now(), interval 30 day)");
        for (int i = 0; i < expired.size(); i++) {
            String id = expired.get(i).get("id");
            Db.update("delete from pm_doc_permission where doc_id=" + id);
            Db.update("delete from pm_doc where id=" + id);
        }
        return expired;
    }
    //附件引用检测
    public static boolean isReferenced(Map<String, String> d) {
        if (d == null) return false;
        String category = d.get("category");
        if (category == null || category.trim().isEmpty()) return false;
        if ("meetingattachment".equals(category)) {
            long cnt = Db.queryLong("select count(*) from pm_meeting where project_id=" + d.get("project_id")
                    + " and topic='" + Db.esc(d.get("name")) + "'");
            return cnt > 0;
        }
        if ("weeklyattachment".equals(category)) {
            long cnt = Db.queryLong("select count(*) from pm_weekly where project_id=" + d.get("project_id")
                    + " and week_no='" + Db.esc(d.get("name")) + "'");
            return cnt > 0;
        }
        return false;
    }

    public static void addPermissions(String docId, String[] userIds) {  //只允许指定人员查阅
        if (userIds == null) return;  //数组为空，未传入“指定人员”，不执行
        for (int i = 0; i < userIds.length; i++) {
            String uid = userIds[i];
            if (Db.isId(uid)) {  //传入的“指定人员"id合法才写入表
                Db.update("insert ignore into pm_doc_permission(doc_id,user_id) values(" + docId + "," + uid + ")");
            }
        }
    }
    public static boolean hasPermission(String docId, String userId) {  //哪些是”指定人员“
        return Db.queryLong("select count(*) from pm_doc_permission where doc_id=" + docId + " and user_id=" + userId) > 0;
    }

    public static List<Map<String, String>> listHistory(String projectId, String taskId, String name) {//查询历史版本
        String finalTaskId = "0";
        if (taskId != null && !taskId.trim().isEmpty()) {
            finalTaskId = taskId;
        }//不在回收站且属于同一项目同一任务且文件名相同，按版本号倒序排列
        String sql = BASE_SELECT + " where d.del_flag=0 and d.project_id=" + Db.esc(projectId) +
                " and d.task_id=" + Db.esc(finalTaskId) + " and d.name='" + Db.esc(name) + "' order by d.version desc";
        return Db.query(sql);
    }

    public static void rollback(String id) {//回滚
        Map<String, String> d = get(id);
        if (d != null) {
            int nextV = nextVersion(d.get("project_id"), d.get("task_id"), d.get("name"));
            //将旧版本的版本号改为最大值+1，并把创建时间更新为当前时间，使其成为最新版本
            Db.update("update pm_doc set version=" + nextV + ", create_time='" + Db.now() + "' where id=" + id);
        }
    }
    //编辑框指定人员列表
    public static List<Map<String, String>> permissionIds(String docId) {
        if (!Db.isId(docId)) return new ArrayList<Map<String, String>>();
        return Db.query("select user_id from pm_doc_permission where doc_id=" + docId);
    }
    public static List<Map<String, String>> permissionUsers(String docId) {
        if (!Db.isId(docId)) return new ArrayList<Map<String, String>>();
        return Db.query("select dp.user_id as id, u.user_name as name from pm_doc_permission dp"
                + " join pm_user u on u.id=dp.user_id where dp.doc_id=" + docId);
    }
    //导入时找项目
    public static Map<String, String> findProject(String projectNo, String projectName) {
        Map<String, String> p = null;
        if (projectNo != null && !projectNo.trim().isEmpty()) {
            p = Db.queryOne("select id, name from pm_project where del_flag=0 and project_no='" + Db.esc(projectNo) + "'");
        }
        if (p == null && projectName != null && !projectName.trim().isEmpty()) {
            p = Db.queryOne("select id, name from pm_project where del_flag=0 and name='" + Db.esc(projectName) + "' order by id desc");
        }
        return p;
    }
    //找任务
    public static Map<String, String> findTask(String projectId, String title) {
        if (!Db.isId(projectId) || title == null || title.trim().isEmpty()) return null;
        return Db.queryOne("select id, title from pm_task where del_flag=0 and project_id=" + projectId
                + " and title='" + Db.esc(title) + "' order by id desc");
    }
    //找用户
    public static Map<String, String> findUserByName(String userName) {
        if (userName == null || userName.trim().isEmpty()) return null;
        return Db.queryOne("select id, user_name from pm_user where user_name='" + Db.esc(userName) + "'");
    }
}