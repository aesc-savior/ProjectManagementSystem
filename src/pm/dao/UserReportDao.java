package pm.dao;

import java.util.List;
import java.util.Map;

// 用户统计（PM-099）：按角色、部门汇总账号数，统计口径与用户列表一致（del_flag=0）
public class UserReportDao {

    public static long total() {
        return Db.queryLong("select count(*) from pm_user where del_flag=0");
    }

    public static long total(String status) {
        return Db.queryLong("select count(*) from pm_user where del_flag=0 and status='"
                + Db.esc(status) + "'");
    }

    // name 是角色代码，页面和导出再转中文
    public static List<Map<String, String>> byRole() {
        return Db.query("select role_code as name, count(*) as total,"
                + " sum(case when status='NORMAL' then 1 else 0 end) as active"
                + " from pm_user where del_flag=0 group by role_code order by total desc, role_code");
    }

    // 没填部门的归到“未填部门”，保证各分组人数之和等于总数
    public static List<Map<String, String>> byDept() {
        return Db.query("select if(dept_name='' or dept_name is null,'未填部门',dept_name) as name,"
                + " count(*) as total,"
                + " sum(case when status='NORMAL' then 1 else 0 end) as active"
                + " from pm_user where del_flag=0 group by name order by total desc, name");
    }
}
