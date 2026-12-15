package pm.web;

import pm.dao.TimelineDao;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Map;

// PM-079 任务进展时间线：/timeline?taskId=1&kind=COMMENT|LOG
public class TimelineServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        req.setCharacterEncoding("UTF-8");
        String taskId = Web.p(req, "taskId");
        String kind = Web.p(req, "kind");
        Map<String, String> task = TimelineDao.task(taskId);
        if (task == null) {
            resp.sendRedirect(req.getContextPath() + "/task?action=list&msg="
                    + Web.enc("任务不存在"));
            return;
        }
        req.setAttribute("task", task);
        req.setAttribute("rows", TimelineDao.list(taskId, kind));
        req.setAttribute("fKind", kind);
        req.getRequestDispatcher("/task/timeline.jsp").forward(req, resp);
    }
}
