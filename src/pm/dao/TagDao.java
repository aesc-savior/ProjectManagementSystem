package pm.dao;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// PM-007 项目自定义标签
public class TagDao {

    public static List<Map<String, String>> listAll() {
        return Db.query("select t.id, t.name,"
                + " (select count(*) from pm_project_tag pt where pt.tag_id=t.id) as cnt"
                + " from pm_tag t order by t.name");
    }

    public static List<Map<String, String>> byProject(String projectId) {
        if (!Db.isId(projectId)) {
            return new ArrayList<Map<String, String>>();
        }
        return Db.query("select t.id, t.name from pm_tag t join pm_project_tag pt on pt.tag_id=t.id"
                + " where pt.project_id=" + projectId + " order by t.id");
    }

    // 给项目打标签（标签不存在就新建）；返回错误提示，成功返回 null
    public static String add(String projectId, String tagName) {
        if (!Db.isId(projectId)) {
            return "项目不存在";
        }
        if (tagName == null || tagName.trim().isEmpty()) {
            return "标签名不能为空";
        }
        String name = tagName.trim();
        if (name.length() > 30) {
            return "标签名不能超过 30 个字";
        }
        long exist = Db.queryLong("select count(*) from pm_tag where name='" + Db.esc(name) + "'");
        if (exist == 0) {
            Db.update("insert into pm_tag(name) values('" + Db.esc(name) + "')");
        }
        Map<String, String> tag = Db.queryOne("select id from pm_tag where name='" + Db.esc(name) + "'");
        if (tag == null) {
            return "标签创建失败";
        }
        String tagId = tag.get("id");
        long linked = Db.queryLong("select count(*) from pm_project_tag where project_id="
                + projectId + " and tag_id=" + tagId);
        if (linked > 0) {
            return "该项目已有这个标签";
        }
        Db.update("insert into pm_project_tag(project_id,tag_id) values("
                + projectId + "," + tagId + ")");
        return null;
    }

    public static void remove(String projectId, String tagId) {
        if (Db.isId(projectId) && Db.isId(tagId)) {
            Db.update("delete from pm_project_tag where project_id=" + projectId
                    + " and tag_id=" + tagId);
        }
    }

    // 删除标签：只删标签与关联，项目本身不受影响
    public static void deleteTag(String tagId) {
        if (!Db.isId(tagId)) {
            return;
        }
        Db.update("delete from pm_project_tag where tag_id=" + tagId);
        Db.update("delete from pm_tag where id=" + tagId);
    }
}
