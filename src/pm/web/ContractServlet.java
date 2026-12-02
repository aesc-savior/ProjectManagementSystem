package pm.web;

import pm.dao.ContractDao;
import pm.dao.LogDao;
import pm.dao.ProjectDao;
import pm.dao.RemindDao;
import pm.dao.UserDao;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.io.PrintWriter;
import java.net.URLEncoder;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// 合同：列表、草稿、付款、变更、归档、到期提醒、导出打印
// 覆盖 PM-068～PM-072
// 注解注册访问路径，避免改动 web.xml（模块以增量方式接入）
@WebServlet("/contract")
public class ContractServlet extends HttpServlet {

    private static final int PAGE_SIZE = 12;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        req.setCharacterEncoding("UTF-8");
        String action = Web.p(req, "action");
        if (action.isEmpty()) {
            action = "list";
        }
        String uid = Web.uid(req);
        boolean canEdit = Web.isPm(req);

        if ("form".equals(action)) {
            if (!canEdit) {
                redirect(req, resp, "/contract?action=list", "只有管理员或项目经理可以维护合同");
                return;
            }
            Map<String, String> row = ContractDao.get(Web.p(req, "id"));
            req.setAttribute("row", row);
            req.setAttribute("contractNo", row == null ? ContractDao.nextNo() : row.get("contract_no"));
            req.setAttribute("projects", ProjectDao.forSelect(uid, Web.isAdmin(req)));
            req.setAttribute("users", UserDao.activeUsers());
            req.getRequestDispatcher("/contract/form.jsp").forward(req, resp);
            return;
        }

        if ("view".equals(action)) {
            Map<String, String> row = ContractDao.get(Web.p(req, "id"));
            if (row == null) {
                redirect(req, resp, "/contract?action=list", "合同不存在");
                return;
            }
            req.setAttribute("row", row);
            req.setAttribute("pays", ContractDao.pays(row.get("id")));
            req.setAttribute("changes", ContractDao.changes(row.get("id")));
            req.getRequestDispatcher("/contract/view.jsp").forward(req, resp);
            return;
        }

        if ("export".equals(action)) {
            String[] f = filters(req);
            List<Map<String, String>> rows = ContractDao.listAll(f[0], f[1], f[2], f[3], f[4], f[5], f[6]);
            resp.setContentType("text/csv;charset=UTF-8");
            resp.setHeader("Content-Disposition", "attachment; filename=\"contracts.csv\"; filename*=UTF-8''"
                    + URLEncoder.encode("合同台账-" + new SimpleDateFormat("yyyyMMdd").format(new Date()) + ".csv",
                    "UTF-8").replace("+", "%20"));
            PrintWriter w = resp.getWriter();
            w.write('\ufeff');
            w.println("合同编号,合同名称,类型,对方单位,合同金额,已付金额,付款计划合计,签订日期,开始日期,到期日期,剩余天数,归属项目,负责人,状态,版本");
            for (Map<String, String> r : rows) {
                w.println(String.join(",", csv(r.get("contract_no")), csv(r.get("name")),
                        csv(typeText(r.get("contract_type"))), csv(r.get("party_b")), csv(r.get("amount")),
                        csv(r.get("paid_total")), csv(r.get("plan_total")), csv(r.get("sign_date")),
                        csv(r.get("start_date")), csv(r.get("end_date")), csv(r.get("days_left")),
                        csv(r.get("project_name")), csv(r.get("owner_name")),
                        csv(statusText(r.get("status"))), csv(r.get("version"))));
            }
            w.flush();
            LogDao.write(uid, Web.uname(req), "EXPORT", "contract:list", "导出合同台账 " + rows.size() + " 条", Web.ip(req));
            return;
        }

        if ("print".equals(action)) {
            String[] f = filters(req);
            req.setAttribute("rows", ContractDao.listAll(f[0], f[1], f[2], f[3], f[4], f[5], f[6]));
            req.setAttribute("printTime", new SimpleDateFormat("yyyy-MM-dd HH:mm").format(new Date()));
            req.getRequestDispatcher("/contract/print.jsp").forward(req, resp);
            return;
        }

        String[] f = filters(req);
        int page = Math.max(1, Web.i(req, "page", 1));
        long total = ContractDao.count(f[0], f[1], f[2], f[3], f[4], f[5], f[6]);
        req.setAttribute("rows", ContractDao.list(f[0], f[1], f[2], f[3], f[4], f[5], f[6], page, PAGE_SIZE));
        req.setAttribute("total", total);
        req.setAttribute("page", page);
        req.setAttribute("pages", (int) Math.ceil(total / (double) PAGE_SIZE));
        req.setAttribute("stats", ContractDao.stats());
        req.setAttribute("expiring", ContractDao.expiring(30));
        req.setAttribute("projects", ProjectDao.forSelect(uid, Web.isAdmin(req)));
        req.setAttribute("fKeyword", f[0]);
        req.setAttribute("fProjectId", f[1]);
        req.setAttribute("fType", f[2]);
        req.setAttribute("fStatus", f[3]);
        req.setAttribute("fExpiring", f[4]);
        req.setAttribute("fMin", f[5]);
        req.setAttribute("fMax", f[6]);
        req.getRequestDispatcher("/contract/list.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        req.setCharacterEncoding("UTF-8");
        String action = Web.p(req, "action");
        String id = Web.p(req, "id");
        String uid = Web.uid(req);
        String uname = Web.uname(req);
        boolean canEdit = Web.isPm(req);

        if (!canEdit) {
            redirect(req, resp, "/contract?action=list", "只有管理员或项目经理可以维护合同");
            return;
        }

        if ("save".equals(action)) {
            String name = Web.p(req, "name");
            String partyB = Web.p(req, "partyB");
            String amount = Web.p(req, "amount");
            if (name.isEmpty() || partyB.isEmpty()) {
                redirect(req, resp, "/contract?action=list", "合同名称与对方单位不能为空");
                return;
            }
            if (ContractDao.parse(amount) <= 0) {
                redirect(req, resp, "/contract?action=list", "合同金额必须大于 0");
                return;
            }
            if (!id.isEmpty()) {
                Map<String, String> old = ContractDao.get(id);
                if (old == null) {
                    redirect(req, resp, "/contract?action=list", "合同不存在");
                    return;
                }
                if (ContractDao.isReadOnly(old.get("status"))) {
                    redirect(req, resp, "/contract?action=list", "已归档或已作废的合同只读，不可修改");
                    return;
                }
                if (ContractDao.parse(amount) + 0.001 < ContractDao.parse(old.get("plan_total"))) {
                    redirect(req, resp, "/contract?action=list", "合同金额不能小于已排付款计划合计");
                    return;
                }
            }
            String no = Web.p(req, "contractNo");
            if (no.isEmpty()) {
                no = ContractDao.nextNo();
            }
            if (ContractDao.noExists(no, id)) {
                redirect(req, resp, "/contract?action=list", "合同编号已存在：" + no);
                return;
            }
            Map<String, String> p = new HashMap<String, String>();
            p.put("contractNo", no);
            p.put("name", name);
            p.put("contractType", Web.p(req, "contractType"));
            p.put("partyB", partyB);
            p.put("amount", amount);
            p.put("signDate", Web.p(req, "signDate"));
            p.put("startDate", Web.p(req, "startDate"));
            p.put("endDate", Web.p(req, "endDate"));
            p.put("projectId", Web.p(req, "projectId"));
            p.put("ownerId", Web.p(req, "ownerId"));
            String ownerName = Web.p(req, "ownerName");
            if (ownerName.isEmpty() && Web.p(req, "ownerId").matches("\\d{1,18}")) {
                ownerName = UserDao.name(Web.p(req, "ownerId"));
            }
            p.put("ownerName", ownerName);
            p.put("status", Web.p(req, "status"));
            p.put("fileName", Web.p(req, "fileName"));
            p.put("remark", Web.p(req, "remark"));
            p.put("creator", uname);
            String saved = ContractDao.save(id, p);
            LogDao.write(uid, uname, id.isEmpty() ? "ADD" : "UPDATE", "contract:" + saved,
                    (id.isEmpty() ? "登记合同：" : "修改合同：") + name + "（" + no + "）", Web.ip(req));
            redirect(req, resp, "/contract?action=view&id=" + saved, "保存成功");
        } else if ("delete".equals(action)) {
            Map<String, String> c = ContractDao.get(id);
            if (c == null) {
                redirect(req, resp, "/contract?action=list", "合同不存在");
                return;
            }
            if (!ContractDao.canDelete(id)) {
                redirect(req, resp, "/contract?action=view&id=" + id, "已发生付款的合同不可删除，请改为作废");
                return;
            }
            ContractDao.delete(id);
            LogDao.write(uid, uname, "DELETE", "contract:" + id, "删除合同：" + c.get("name"), Web.ip(req));
            redirect(req, resp, "/contract?action=list", "已删除");
        } else if ("void".equals(action)) {
            ContractDao.voidIt(id);
            LogDao.write(uid, uname, "UPDATE", "contract:" + id, "合同作废", Web.ip(req));
            redirect(req, resp, "/contract?action=view&id=" + id, "已作废");
        } else if ("archive".equals(action)) {
            Map<String, String> c = ContractDao.get(id);
            if (c == null) {
                redirect(req, resp, "/contract?action=list", "合同不存在");
                return;
            }
            ContractDao.archive(id);
            LogDao.write(uid, uname, "ARCHIVE", "contract:" + id, "合同归档：" + c.get("name"), Web.ip(req));
            redirect(req, resp, "/contract?action=view&id=" + id, "已归档，合同转为只读");
        } else if ("addPay".equals(action)) {
            Map<String, String> c = ContractDao.get(id);
            if (c == null) {
                redirect(req, resp, "/contract?action=list", "合同不存在");
                return;
            }
            if (ContractDao.isReadOnly(c.get("status"))) {
                redirect(req, resp, "/contract?action=view&id=" + id, "已归档或已作废的合同不可新增付款");
                return;
            }
            Map<String, String> p = new HashMap<String, String>();
            p.put("amount", Web.p(req, "amount"));
            p.put("planDate", Web.p(req, "planDate"));
            p.put("status", Web.p(req, "payNow"));
            p.put("method", Web.p(req, "method"));
            p.put("remark", Web.p(req, "remark"));
            p.put("operator", uname);
            String err = ContractDao.addPay(id, p);
            if (err != null) {
                redirect(req, resp, "/contract?action=view&id=" + id, err);
                return;
            }
            LogDao.write(uid, uname, "ADD", "contract:" + id, "新增付款计划 " + Web.p(req, "amount"), Web.ip(req));
            redirect(req, resp, "/contract?action=view&id=" + id, "付款计划已保存");
        } else if ("pay".equals(action)) {
            String payId = Web.p(req, "payId");
            boolean ok = ContractDao.doPay(payId, Web.p(req, "payDate"), Web.p(req, "method"), uname);
            LogDao.write(uid, uname, "PAY", "contractPay:" + payId, ok ? "登记付款" : "付款登记失败", Web.ip(req));
            redirect(req, resp, "/contract?action=view&id=" + id, ok ? "已登记付款，已付金额已累加" : "该笔付款已完成或不存在");
        } else if ("deletePay".equals(action)) {
            ContractDao.deletePay(Web.p(req, "payId"));
            redirect(req, resp, "/contract?action=view&id=" + id, "已删除未付计划行");
        } else if ("change".equals(action)) {
            String err = ContractDao.addChange(id, Web.p(req, "newAmount"), Web.p(req, "newEndDate"),
                    Web.p(req, "reason"), uname);
            if (err != null) {
                redirect(req, resp, "/contract?action=view&id=" + id, err);
                return;
            }
            LogDao.write(uid, uname, "UPDATE", "contract:" + id, "合同变更：" + Web.p(req, "reason"), Web.ip(req));
            redirect(req, resp, "/contract?action=view&id=" + id, "变更已记录，版本号已递增");
        } else if ("remind".equals(action)) {
            List<Map<String, String>> list = ContractDao.expiring(30);
            int sent = 0;
            for (Map<String, String> c : list) {
                String title = "合同到期提醒 " + c.get("contract_no");
                String content = "「" + c.get("name") + "」将于 " + c.get("end_date") + " 到期，剩余 "
                        + c.get("days_left") + " 天，对方单位 " + c.get("party_b") + "。";
                String url = "/contract?action=view&id=" + c.get("id");
                if (c.get("owner_id") != null && !c.get("owner_id").isEmpty()
                        && !"0".equals(c.get("owner_id"))) {
                    RemindDao.add(c.get("owner_id"), c.get("owner_name"), "CONTRACT", title, content, url);
                    sent++;
                }
                for (Map<String, String> mgr : RemindDao.managers()) {
                    RemindDao.add(mgr.get("id"), mgr.get("user_name"), "CONTRACT", title, content, url);
                    sent++;
                }
            }
            LogDao.write(uid, uname, "REMIND", "contract:expire",
                    "发起合同到期提醒 " + list.size() + " 份", Web.ip(req));
            redirect(req, resp, "/contract?action=list&expiring=1",
                    "已为 " + list.size() + " 份到期合同生成提醒");
        } else {
            resp.sendRedirect(req.getContextPath() + "/contract?action=list");
        }
    }

    private String[] filters(HttpServletRequest req) {
        return new String[]{Web.p(req, "keyword"), Web.p(req, "projectId"), Web.p(req, "type"),
                Web.p(req, "status"), Web.p(req, "expiring"), Web.p(req, "minAmount"), Web.p(req, "maxAmount")};
    }

    static String typeText(String v) {
        if ("SERVICE".equals(v)) {
            return "服务";
        }
        if ("OUTSOURCE".equals(v)) {
            return "外包";
        }
        if ("OTHER".equals(v)) {
            return "其他";
        }
        return "采购";
    }

    static String statusText(String v) {
        if ("ACTIVE".equals(v)) {
            return "履行中";
        }
        if ("CHANGED".equals(v)) {
            return "已变更";
        }
        if ("ARCHIVED".equals(v)) {
            return "已归档";
        }
        if ("VOID".equals(v)) {
            return "已作废";
        }
        return "草稿";
    }

    private static String csv(String v) {
        String s = v == null ? "" : v.replace("\r", " ").replace("\n", " ");
        if (s.contains(",") || s.contains("\"")) {
            return "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }

    private void redirect(HttpServletRequest req, HttpServletResponse resp,
                          String path, String msg) throws IOException {
        String sep = path.contains("?") ? "&" : "?";
        resp.sendRedirect(req.getContextPath() + path + sep + "msg=" + URLEncoder.encode(msg, "UTF-8"));
    }
}
