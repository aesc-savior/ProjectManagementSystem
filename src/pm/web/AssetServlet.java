package pm.web;

import pm.dao.AssetDao;
import pm.dao.LogDao;
import pm.dao.ProjectDao;
import pm.dao.RemindDao;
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

// 资产台账：列表、新增编辑、领用审批、归还、库存预警、导出打印
// 注解注册访问路径，避免改动 web.xml（模块以增量方式接入）
@WebServlet("/asset")
public class AssetServlet extends HttpServlet {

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
                redirect(req, resp, "/asset?action=list", "只有管理员或项目经理可以维护资产");
                return;
            }
            Map<String, String> row = AssetDao.get(Web.p(req, "id"));
            req.setAttribute("row", row);
            req.setAttribute("assetNo", row == null ? AssetDao.nextNo() : row.get("asset_no"));
            req.setAttribute("projects", ProjectDao.forSelect(uid, Web.isAdmin(req)));
            req.getRequestDispatcher("/asset/form.jsp").forward(req, resp);
            return;
        }

        if ("view".equals(action)) {
            Map<String, String> row = AssetDao.get(Web.p(req, "id"));
            if (row == null) {
                redirect(req, resp, "/asset?action=list", "资产不存在");
                return;
            }
            req.setAttribute("row", row);
            req.setAttribute("records", AssetDao.records(row.get("id"), ""));
            req.setAttribute("projects", ProjectDao.forSelect(uid, Web.isAdmin(req)));
            req.getRequestDispatcher("/asset/view.jsp").forward(req, resp);
            return;
        }

        if ("records".equals(action)) {
            String status = Web.p(req, "status");
            req.setAttribute("rows", AssetDao.records(Web.p(req, "assetId"), status));
            req.setAttribute("fStatus", status);
            req.setAttribute("assetId", Web.p(req, "assetId"));
            req.getRequestDispatcher("/asset/records.jsp").forward(req, resp);
            return;
        }

        if ("export".equals(action)) {
            String[] f = filters(req);
            List<Map<String, String>> rows = AssetDao.listAll(f[0], f[1], f[2], f[3], f[4], "1".equals(f[5]));
            resp.setContentType("text/csv;charset=UTF-8");
            resp.setHeader("Content-Disposition", "attachment; filename=\"assets.csv\"; filename*=UTF-8''"
                    + URLEncoder.encode("资产台账-" + new SimpleDateFormat("yyyyMMdd").format(new Date()) + ".csv",
                    "UTF-8").replace("+", "%20"));
            PrintWriter w = resp.getWriter();
            w.write('\ufeff');
            w.println("资产编号,名称,类型,规格,总量,在库,借出,单位,状态,预警阈值,存放位置,负责人,归属项目,单价,购入日期");
            for (Map<String, String> r : rows) {
                w.println(String.join(",", csv(r.get("asset_no")), csv(r.get("name")), csv(categoryText(r.get("category"))),
                        csv(r.get("spec")), csv(r.get("quantity")), csv(r.get("available_qty")), csv(r.get("lent_qty")),
                        csv(r.get("unit")), csv(statusText(r.get("status"))), csv(r.get("threshold")),
                        csv(r.get("location")), csv(r.get("keeper")), csv(r.get("project_name")),
                        csv(r.get("price")), csv(r.get("purchase_date"))));
            }
            w.flush();
            LogDao.write(uid, Web.uname(req), "EXPORT", "asset:list", "导出资产台账 " + rows.size() + " 条", Web.ip(req));
            return;
        }

        if ("print".equals(action)) {
            String[] f = filters(req);
            List<Map<String, String>> rows = AssetDao.listAll(f[0], f[1], f[2], f[3], f[4], "1".equals(f[5]));
            req.setAttribute("rows", rows);
            req.setAttribute("printTime", new SimpleDateFormat("yyyy-MM-dd HH:mm").format(new Date()));
            req.getRequestDispatcher("/asset/print.jsp").forward(req, resp);
            return;
        }

        // 列表
        String[] f = filters(req);
        int page = Math.max(1, Web.i(req, "page", 1));
        long total = AssetDao.count(f[0], f[1], f[2], f[3], f[4], "1".equals(f[5]));
        req.setAttribute("rows", AssetDao.list(f[0], f[1], f[2], f[3], f[4], "1".equals(f[5]), page, PAGE_SIZE));
        req.setAttribute("total", total);
        req.setAttribute("page", page);
        req.setAttribute("pages", (int) Math.ceil(total / (double) PAGE_SIZE));
        req.setAttribute("stats", AssetDao.stats());
        req.setAttribute("lowStock", AssetDao.lowStock());
        req.setAttribute("projects", ProjectDao.forSelect(uid, Web.isAdmin(req)));
        req.setAttribute("fKeyword", f[0]);
        req.setAttribute("fCategory", f[1]);
        req.setAttribute("fStatus", f[2]);
        req.setAttribute("fProjectId", f[3]);
        req.setAttribute("fKeeper", f[4]);
        req.setAttribute("fLow", f[5]);
        req.getRequestDispatcher("/asset/list.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        req.setCharacterEncoding("UTF-8");
        String action = Web.p(req, "action");
        String id = Web.p(req, "id");
        String uid = Web.uid(req);
        String uname = Web.uname(req);
        boolean canEdit = Web.isPm(req);

        if ("save".equals(action)) {
            if (!canEdit) {
                redirect(req, resp, "/asset?action=list", "没有权限");
                return;
            }
            String name = Web.p(req, "name");
            String qty = Web.p(req, "quantity");
            if (name.isEmpty()) {
                redirect(req, resp, "/asset?action=list", "资产名称不能为空");
                return;
            }
            if (!qty.matches("\\d{1,6}") || Integer.parseInt(qty) <= 0) {
                redirect(req, resp, "/asset?action=list", "数量必须是大于 0 的整数");
                return;
            }
            String assetNo = Web.p(req, "assetNo");
            if (assetNo.isEmpty()) {
                assetNo = AssetDao.nextNo();
            }
            if (AssetDao.noExists(assetNo, id)) {
                redirect(req, resp, "/asset?action=list", "资产编号已存在：" + assetNo);
                return;
            }
            Map<String, String> p = new HashMap<String, String>();
            p.put("assetNo", assetNo);
            p.put("name", name);
            p.put("category", Web.p(req, "category"));
            p.put("spec", Web.p(req, "spec"));
            p.put("unit", Web.p(req, "unit"));
            p.put("quantity", qty);
            p.put("threshold", Web.p(req, "threshold"));
            p.put("status", Web.p(req, "status"));
            p.put("location", Web.p(req, "location"));
            p.put("keeper", Web.p(req, "keeper"));
            p.put("projectId", Web.p(req, "projectId"));
            p.put("price", Web.p(req, "price"));
            p.put("purchaseDate", Web.p(req, "purchaseDate"));
            p.put("remark", Web.p(req, "remark"));
            p.put("creator", uname);
            String saved = AssetDao.save(id, p);
            LogDao.write(uid, uname, id.isEmpty() ? "ADD" : "UPDATE", "asset:" + saved,
                    (id.isEmpty() ? "登记资产：" : "修改资产：") + name + "（" + assetNo + "）", Web.ip(req));
            redirect(req, resp, "/asset?action=view&id=" + saved, "保存成功");
        } else if ("delete".equals(action)) {
            if (!canEdit) {
                redirect(req, resp, "/asset?action=list", "没有权限");
                return;
            }
            Map<String, String> a = AssetDao.get(id);
            if (a == null) {
                redirect(req, resp, "/asset?action=list", "资产不存在");
                return;
            }
            AssetDao.delete(id);
            LogDao.write(uid, uname, "DELETE", "asset:" + id,
                    "删除资产：" + a.get("name") + "，库存统计已扣减", Web.ip(req));
            redirect(req, resp, "/asset?action=list", "已删除，历史领用记录保留");
        } else if ("changeStatus".equals(action)) {
            if (!canEdit) {
                redirect(req, resp, "/asset?action=list", "没有权限");
                return;
            }
            String to = Web.p(req, "status");
            AssetDao.changeStatus(id, to, uname, Web.p(req, "remark"));
            LogDao.write(uid, uname, "UPDATE", "asset:" + id, "资产状态变更为 " + statusText(to), Web.ip(req));
            redirect(req, resp, "/asset?action=view&id=" + id, "状态已更新");
        } else if ("apply".equals(action)) {
            if (Web.isViewer(req)) {
                redirect(req, resp, "/asset?action=list", "查看者不能申请领用");
                return;
            }
            Map<String, String> a = AssetDao.get(id);
            if (a == null) {
                redirect(req, resp, "/asset?action=list", "资产不存在");
                return;
            }
            int qty = Math.max(1, Web.i(req, "qty", 1));
            if (qty > AssetDao.intOf(a.get("available_qty"))) {
                redirect(req, resp, "/asset?action=list", "在库数量不足，当前可借 " + a.get("available_qty"));
                return;
            }
            AssetDao.apply(id, uid, uname, Web.p(req, "projectId"), qty, Web.p(req, "remark"));
            LogDao.write(uid, uname, "ADD", "asset:" + id,
                    "提交领用申请：" + a.get("name") + " ×" + qty, Web.ip(req));
            redirect(req, resp, "/asset?action=view&id=" + id, "领用申请已提交，等待管理员审批");
        } else if ("approve".equals(action) || "reject".equals(action)) {
            if (!canEdit) {
                redirect(req, resp, "/asset?action=records", "只有管理员或项目经理可以审批");
                return;
            }
            if ("approve".equals(action)) {
                boolean ok = AssetDao.approve(id, uname);
                LogDao.write(uid, uname, "APPROVE", "assetRecord:" + id,
                        ok ? "领用审批通过，状态变更为在用" : "领用审批失败：库存不足或状态不符", Web.ip(req));
                redirect(req, resp, "/asset?action=records&status=PENDING",
                        ok ? "已通过，资产状态变更为在用" : "审批失败：在库数量不足");
            } else {
                AssetDao.reject(id, uname, Web.p(req, "remark"));
                LogDao.write(uid, uname, "REJECT", "assetRecord:" + id, "领用申请驳回", Web.ip(req));
                redirect(req, resp, "/asset?action=records&status=PENDING", "已驳回");
            }
        } else if ("giveBack".equals(action)) {
            Map<String, String> r = AssetDao.record(id);
            if (r == null) {
                redirect(req, resp, "/asset?action=list", "领用记录不存在");
                return;
            }
            boolean owner = uid.equals(r.get("user_id"));
            if (!owner && !canEdit) {
                redirect(req, resp, "/asset?action=records", "只能归还自己领用的资产");
                return;
            }
            boolean ok = AssetDao.giveBack(id, uname);
            LogDao.write(uid, uname, "UPDATE", "assetRecord:" + id,
                    ok ? "资产归还：" + r.get("asset_name") : "归还失败", Web.ip(req));
            redirect(req, resp, "/asset?action=view&id=" + r.get("asset_id"),
                    ok ? "已登记归还，资产状态已还原" : "归还失败：该记录不在领用中");
        } else if ("remind".equals(action)) {
            if (!canEdit) {
                redirect(req, resp, "/asset?action=list", "没有权限");
                return;
            }
            List<Map<String, String>> low = AssetDao.lowStock();
            int sent = 0;
            for (Map<String, String> mgr : RemindDao.managers()) {
                for (Map<String, String> a : low) {
                    RemindDao.add(mgr.get("id"), mgr.get("user_name"), "STOCK",
                            "库存预警 " + a.get("asset_no"),
                            a.get("name") + " 在库 " + a.get("available_qty") + a.get("unit")
                                    + "，低于阈值 " + a.get("threshold") + a.get("unit") + "，请及时补货。",
                            "/asset?action=view&id=" + a.get("id"));
                    sent++;
                }
            }
            LogDao.write(uid, uname, "REMIND", "asset:stock",
                    "发起库存预警提醒 " + low.size() + " 项", Web.ip(req));
            redirect(req, resp, "/asset?action=list&low=1",
                    "已为 " + low.size() + " 项低库存资产生成预警提醒");
        } else {
            resp.sendRedirect(req.getContextPath() + "/asset?action=list");
        }
    }

    private String[] filters(HttpServletRequest req) {
        return new String[]{Web.p(req, "keyword"), Web.p(req, "category"), Web.p(req, "status"),
                Web.p(req, "projectId"), Web.p(req, "keeper"), Web.p(req, "low")};
    }

    static String categoryText(String v) {
        if ("MATERIAL".equals(v)) {
            return "材料";
        }
        if ("TOOL".equals(v)) {
            return "工具";
        }
        return "设备";
    }

    static String statusText(String v) {
        if ("IN_USE".equals(v)) {
            return "在用";
        }
        if ("REPAIR".equals(v)) {
            return "维修";
        }
        if ("SCRAP".equals(v)) {
            return "报废";
        }
        return "闲置";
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
