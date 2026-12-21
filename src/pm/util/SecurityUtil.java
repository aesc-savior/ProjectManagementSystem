package pm.util;

import jakarta.servlet.http.HttpServletRequest;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 模块 19 账号与登录安全：密码策略校验、登录白名单匹配、登录设备/地点解析。
 *
 * 白名单语法：每行（或用逗号/空格分隔）一个条目，支持
 *   192.168.1.10        精确 IPv4
 *   192.168.1.*         IPv4 通配（逐段匹配）
 *   192.168.0.0/16      IPv4 / IPv6 CIDR
 *   2001:db8::1         精确 IPv6
 * 空名单 = 不限制。登录入口只信任 remoteAddr；设置 pm.trust.proxy=true 后才采信 X-Forwarded-For。
 */
public final class SecurityUtil {

    public static final String K_MIN_LEN = "password_min_length";
    public static final String K_UPPER = "require_upper";
    public static final String K_LOWER = "require_lower";
    public static final String K_DIGIT = "require_digit";
    public static final String K_SPECIAL = "require_special";
    public static final String K_PWD_EXPIRE = "password_expire_days";
    public static final String K_ACC_VALID = "account_valid_days";
    public static final String K_WHITELIST = "login_whitelist";

    public static final String[] POLICY_KEYS = new String[]{
            K_MIN_LEN, K_UPPER, K_LOWER, K_DIGIT, K_SPECIAL,
            K_PWD_EXPIRE, K_ACC_VALID, K_WHITELIST
    };

    private static final Pattern IPV4_LIKE = Pattern.compile("^\\d{1,3}(\\.\\d{1,3}){3}$");

    private SecurityUtil() {
    }

    // ---------------- 策略默认值与格式化 ----------------

    public static Map<String, String> defaultPolicy() {
        Map<String, String> p = new LinkedHashMap<String, String>();
        p.put(K_MIN_LEN, "6");
        p.put(K_UPPER, "0");
        p.put(K_LOWER, "0");
        p.put(K_DIGIT, "0");
        p.put(K_SPECIAL, "0");
        p.put(K_PWD_EXPIRE, "0");
        p.put(K_ACC_VALID, "0");
        p.put(K_WHITELIST, "");
        return p;
    }

    public static int intOf(String value, int def) {
        try {
            return Integer.parseInt(value == null ? "" : value.trim());
        } catch (Exception e) {
            return def;
        }
    }

    public static boolean boolOf(String value) {
        String v = value == null ? "" : value.trim();
        return "1".equals(v) || "true".equalsIgnoreCase(v) || "yes".equalsIgnoreCase(v);
    }

    /** 按固定字段顺序输出中文策略，用于变更留痕和页面提示。 */
    public static String policyText(Map<String, String> p) {
        if (p == null) {
            p = defaultPolicy();
        }
        StringBuilder sb = new StringBuilder();
        sb.append("密码最小长度=").append(intOf(p.get(K_MIN_LEN), 6)).append("\n");
        sb.append("必须含大写字母=").append(yn(boolOf(p.get(K_UPPER)))).append("\n");
        sb.append("必须含小写字母=").append(yn(boolOf(p.get(K_LOWER)))).append("\n");
        sb.append("必须含数字=").append(yn(boolOf(p.get(K_DIGIT)))).append("\n");
        sb.append("必须含特殊字符=").append(yn(boolOf(p.get(K_SPECIAL)))).append("\n");
        sb.append("密码有效期（天，0=永不过期）=").append(intOf(p.get(K_PWD_EXPIRE), 0)).append("\n");
        sb.append("账号默认有效期（天，0=永久）=").append(intOf(p.get(K_ACC_VALID), 0)).append("\n");
        String wl = p.get(K_WHITELIST) == null ? "" : p.get(K_WHITELIST).trim();
        sb.append("登录白名单=").append(wl.isEmpty() ? "（空=不限制）" : "\n" + wl);
        return sb.toString();
    }

    private static String yn(boolean b) {
        return b ? "是" : "否";
    }

    // ---------------- 密码策略 ----------------

    /**
     * 校验密码是否满足当前策略。通过返回 null，不通过返回可直接展示的中文原因。
     * 调用方负责先 trim（与 UserDao 现有落库逻辑一致）。
     */
    public static String passwordError(String password, Map<String, String> policy) {
        if (policy == null) {
            policy = defaultPolicy();
        }
        String p = password == null ? "" : password.trim();
        if (p.isEmpty()) {
            return "密码不能为空";
        }
        int min = intOf(policy.get(K_MIN_LEN), 6);
        if (min < 6) {
            min = 6;
        }
        if (p.length() < min) {
            return "密码长度不能少于 " + min + " 位";
        }
        if (p.length() > 128) {
            return "密码长度不能超过 128 位";
        }
        boolean upper = false;
        boolean lower = false;
        boolean digit = false;
        boolean special = false;
        for (int i = 0; i < p.length(); i++) {
            char c = p.charAt(i);
            if (Character.isUpperCase(c)) {
                upper = true;
            } else if (Character.isLowerCase(c)) {
                lower = true;
            } else if (Character.isDigit(c)) {
                digit = true;
            } else if (!Character.isWhitespace(c)) {
                special = true;
            }
        }
        if (boolOf(policy.get(K_UPPER)) && !upper) {
            return "密码必须包含大写字母";
        }
        if (boolOf(policy.get(K_LOWER)) && !lower) {
            return "密码必须包含小写字母";
        }
        if (boolOf(policy.get(K_DIGIT)) && !digit) {
            return "密码必须包含数字";
        }
        if (boolOf(policy.get(K_SPECIAL)) && !special) {
            return "密码必须包含特殊字符（字母、数字以外的字符）";
        }
        return null;
    }

    // ---------------- 登录白名单 ----------------

    public static class WhitelistResult {
        public final String text;
        public final String error;

        private WhitelistResult(String text, String error) {
            this.text = text;
            this.error = error;
        }
    }

    /**
     * 去重、去掉空行与 # 注释，并校验每一条。返回规范化文本或错误。
     */
    public static WhitelistResult normalizeWhitelist(String raw) {
        LinkedHashSet<String> entries = new LinkedHashSet<String>();
        if (raw != null) {
            String[] lines = raw.replace("\r", "").split("\n");
            for (String line : lines) {
                String s = line == null ? "" : line.trim();
                if (s.isEmpty()) {
                    continue;
                }
                int hash = s.indexOf('#');
                if (hash >= 0) {
                    s = s.substring(0, hash).trim();
                }
                if (s.isEmpty()) {
                    continue;
                }
                String[] tokens = s.split("[,;，；\\s]+");
                for (String token : tokens) {
                    String t = token == null ? "" : token.trim();
                    if (t.isEmpty()) {
                        continue;
                    }
                    if (t.length() > 64) {
                        return new WhitelistResult("", "白名单条目过长（最多 64 个字符）：" + t.substring(0, 20) + "…");
                    }
                    if (!isWhitelistEntry(t)) {
                        return new WhitelistResult("", "白名单格式不正确：" + t
                                + "（支持 IPv4、IPv4 通配、IPv4/IPv6 CIDR、IPv6）");
                    }
                    entries.add(t);
                    if (entries.size() > 200) {
                        return new WhitelistResult("", "登录白名单条目不能超过 200 条");
                    }
                }
            }
        }
        StringBuilder sb = new StringBuilder();
        for (String e : entries) {
            if (sb.length() > 0) {
                sb.append("\n");
            }
            sb.append(e);
        }
        return new WhitelistResult(sb.toString(), null);
    }

    public static boolean isWhitelistEntry(String entry) {
        if (entry == null) {
            return false;
        }
        String e = entry.trim();
        if (e.isEmpty()) {
            return false;
        }
        if (e.contains("/")) {
            String[] pair = e.split("/", -1);
            if (pair.length != 2) {
                return false;
            }
            byte[] bytes = parseIpBytes(pair[0]);
            if (bytes == null) {
                return false;
            }
            int prefix;
            try {
                prefix = Integer.parseInt(pair[1]);
            } catch (Exception ex) {
                return false;
            }
            return prefix >= 0 && prefix <= bytes.length * 8;
        }
        if (e.contains("*")) {
            return isWildcardMask(e);
        }
        return parseIpBytes(e) != null;
    }

    /** 白名单为空表示不限制。 */
    public static boolean ipAllowed(String whitelist, String ip) {
        if (whitelist == null || whitelist.trim().isEmpty()) {
            return true;
        }
        if (ip == null || ip.trim().isEmpty()) {
            return false;
        }
        String client = normalizeIp(ip);
        for (String line : whitelist.replace("\r", "").split("\n")) {
            String s = line == null ? "" : line.trim();
            if (s.isEmpty() || s.startsWith("#")) {
                continue;
            }
            int hash = s.indexOf('#');
            if (hash >= 0) {
                s = s.substring(0, hash).trim();
            }
            for (String token : s.split("[,;，；\\s]+")) {
                String e = token == null ? "" : token.trim();
                if (e.isEmpty()) {
                    continue;
                }
                if (entryMatches(e, client)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean entryMatches(String entry, String ip) {
        if (entry.contains("/")) {
            return cidrMatches(entry, ip);
        }
        if (entry.contains("*")) {
            return wildcardMatches(entry, ip);
        }
        return normalizeIp(entry).equals(ip);
    }

    private static boolean cidrMatches(String entry, String ip) {
        String[] pair = entry.split("/", -1);
        if (pair.length != 2) {
            return false;
        }
        byte[] net = parseIpBytes(pair[0]);
        byte[] addr = parseIpBytes(ip);
        if (net == null || addr == null || net.length != addr.length) {
            return false;
        }
        int prefix;
        try {
            prefix = Integer.parseInt(pair[1]);
        } catch (Exception e) {
            return false;
        }
        if (prefix < 0 || prefix > net.length * 8) {
            return false;
        }
        int full = prefix / 8;
        int rest = prefix % 8;
        for (int i = 0; i < full; i++) {
            if (net[i] != addr[i]) {
                return false;
            }
        }
        if (rest == 0) {
            return true;
        }
        int mask = (0xFF << (8 - rest)) & 0xFF;
        return (net[full] & mask) == (addr[full] & mask);
    }

    private static boolean wildcardMatches(String entry, String ip) {
        if (!ip.contains(".")) {
            return false;
        }
        String[] pat = entry.split("\\.", -1);
        String[] parts = ip.split("\\.", -1);
        if (pat.length != 4 || parts.length != 4) {
            return false;
        }
        for (int i = 0; i < 4; i++) {
            if ("*".equals(pat[i])) {
                continue;
            }
            if (!pat[i].equals(parts[i])) {
                return false;
            }
        }
        return true;
    }

    private static boolean isWildcardMask(String entry) {
        String[] parts = entry.split("\\.", -1);
        if (parts.length != 4) {
            return false;
        }
        boolean any = false;
        for (String p : parts) {
            if ("*".equals(p)) {
                any = true;
            } else if (!isOctet(p)) {
                return false;
            }
        }
        return any;
    }

    // ---------------- IP 解析 ----------------

    /** 归一化客户端地址：去端口/中括号/zone id，IPv4 映射与 IPv6 回环统一成 127.0.0.1。 */
    public static String normalizeIp(String ip) {
        if (ip == null) {
            return "";
        }
        String s = ip.trim();
        if (s.isEmpty()) {
            return "";
        }
        if (s.startsWith("[")) {
            int end = s.indexOf(']');
            if (end > 0) {
                s = s.substring(1, end);
            }
        }
        int zone = s.indexOf('%');
        if (zone >= 0) {
            s = s.substring(0, zone);
        }
        if (parseIpv4(s) != null) {
            return s;
        }
        if (s.contains(":")) {
            try {
                InetAddress a = InetAddress.getByName(s);
                if (a instanceof Inet4Address) {
                    return a.getHostAddress();
                }
                String h = a.getHostAddress();
                if ("0:0:0:0:0:0:0:1".equals(h) || "::1".equals(h)) {
                    return "127.0.0.1";
                }
                return h;
            } catch (Exception ignore) {
                // 非法地址按原串返回，后续匹配自然不命中
            }
        }
        return s;
    }

    private static byte[] parseIpBytes(String ip) {
        String s = normalizeIp(ip);
        int[] v4 = parseIpv4(s);
        if (v4 != null) {
            return new byte[]{(byte) v4[0], (byte) v4[1], (byte) v4[2], (byte) v4[3]};
        }
        if (!s.contains(":") || !s.matches("[0-9a-fA-F:.]+")) {
            return null;
        }
        try {
            InetAddress a = InetAddress.getByName(s);
            if (a instanceof Inet4Address) {
                return a.getAddress();
            }
            return a.getAddress();
        } catch (Exception e) {
            return null;
        }
    }

    private static int[] parseIpv4(String s) {
        if (s == null || !IPV4_LIKE.matcher(s).matches()) {
            return null;
        }
        String[] parts = s.split("\\.", -1);
        int[] out = new int[4];
        for (int i = 0; i < 4; i++) {
            if (!isOctet(parts[i])) {
                return null;
            }
            out[i] = Integer.parseInt(parts[i]);
        }
        return out;
    }

    private static boolean isOctet(String s) {
        if (s == null || s.isEmpty() || s.length() > 3) {
            return false;
        }
        for (int i = 0; i < s.length(); i++) {
            if (!Character.isDigit(s.charAt(i))) {
                return false;
            }
        }
        try {
            int n = Integer.parseInt(s);
            return n >= 0 && n <= 255;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * 取客户端 IP。默认只看 remoteAddr，防止伪造 X-Forwarded-For 绕过白名单；
     * 只有显式配置 pm.trust.proxy=true（或环境变量 PM_TRUST_PROXY=true）才采信代理头。
     */
    public static String clientIp(HttpServletRequest req) {
        String remote = normalizeIp(req == null ? "" : req.getRemoteAddr());
        boolean trustProxy = Conf.getBool("pm.trust.proxy", "PM_TRUST_PROXY", false);
        if (trustProxy && req != null) {
            String xff = req.getHeader("X-Forwarded-For");
            if (xff != null) {
                String[] parts = xff.split(",");
                for (String part : parts) {
                    String cand = normalizeIp(part);
                    if (!cand.isEmpty()) {
                        return cand;
                    }
                }
            }
            String real = req.getHeader("X-Real-IP");
            if (real != null && !real.trim().isEmpty()) {
                return normalizeIp(real);
            }
        }
        return remote;
    }

    // ---------------- 设备与地点 ----------------

    public static String browserOf(String ua) {
        if (ua == null || ua.trim().isEmpty()) {
            return "未知";
        }
        Matcher m;
        if ((m = Pattern.compile("Edg/(\\d+)").matcher(ua)).find()) {
            return "Edge " + m.group(1);
        }
        if ((m = Pattern.compile("Chrome/(\\d+)").matcher(ua)).find()) {
            return "Chrome " + m.group(1);
        }
        if ((m = Pattern.compile("Firefox/(\\d+)").matcher(ua)).find()) {
            return "Firefox " + m.group(1);
        }
        if ((m = Pattern.compile("Version/(\\d+)(?:\\.[\\d]+)?.*Safari/").matcher(ua)).find()) {
            return "Safari " + m.group(1);
        }
        if (ua.contains("MSIE") || ua.contains("Trident/")) {
            return "IE";
        }
        if (ua.startsWith("curl/")) {
            return "curl";
        }
        return "未知浏览器";
    }

    public static String osOf(String ua) {
        if (ua == null || ua.trim().isEmpty()) {
            return "未知";
        }
        Matcher m;
        if (ua.contains("Windows NT 10.0")) {
            return "Windows 10/11";
        }
        if (ua.contains("Windows NT 6.3")) {
            return "Windows 8.1";
        }
        if (ua.contains("Windows NT 6.1")) {
            return "Windows 7";
        }
        if (ua.contains("Windows")) {
            return "Windows";
        }
        if ((m = Pattern.compile("Android (\\d+(?:\\.\\d+)?)").matcher(ua)).find()) {
            return "Android " + m.group(1);
        }
        if ((m = Pattern.compile("(?:iPhone )?OS (\\d+(?:_\\d+)?) like Mac OS X").matcher(ua)).find()) {
            return "iOS " + m.group(1).replace('_', '.');
        }
        if (ua.contains("Mac OS X")) {
            return "macOS";
        }
        if (ua.contains("Linux")) {
            return "Linux";
        }
        return "未知系统";
    }

    public static String deviceTypeOf(String ua) {
        if (ua == null || ua.trim().isEmpty()) {
            return "未知设备";
        }
        if (ua.contains("iPad") || ua.contains("Tablet")) {
            return "平板";
        }
        if (ua.contains("Mobile") || ua.contains("iPhone") || ua.contains("Android")) {
            return "移动端";
        }
        return "PC";
    }

    public static String deviceLabel(String ua) {
        if (ua == null || ua.trim().isEmpty()) {
            return "未知设备";
        }
        return deviceTypeOf(ua) + " · " + browserOf(ua) + " · " + osOf(ua);
    }

    /**
     * 登录地点。默认只区分本机 / 内网 / 公网（未解析）；反向代理可透传 X-Geo-Location 头，
     * 但同样只在 pm.trust.proxy=true 时采信。
     */
    public static String locationFor(String ip, HttpServletRequest req) {
        boolean trustProxy = Conf.getBool("pm.trust.proxy", "PM_TRUST_PROXY", false);
        if (trustProxy && req != null) {
            String geo = req.getHeader("X-Geo-Location");
            if (geo != null && !geo.trim().isEmpty()) {
                String g = geo.trim().replaceAll("[\\r\\n\\t]", " ");
                if (g.length() > 100) {
                    g = g.substring(0, 100);
                }
                return g;
            }
        }
        String s = normalizeIp(ip);
        if ("127.0.0.1".equals(s) || "::1".equals(s)) {
            return "本机";
        }
        if (isPrivateIp(s)) {
            return "内网";
        }
        return "公网（未解析）";
    }

    private static boolean isPrivateIp(String ip) {
        int[] v4 = parseIpv4(ip);
        if (v4 != null) {
            return v4[0] == 10
                    || (v4[0] == 172 && v4[1] >= 16 && v4[1] <= 31)
                    || (v4[0] == 192 && v4[1] == 168)
                    || (v4[0] == 169 && v4[1] == 254)
                    || v4[0] == 127;
        }
        if (ip != null) {
            String s = ip.toLowerCase();
            return s.startsWith("fc") || s.startsWith("fd") || s.startsWith("fe80") || s.startsWith("::1");
        }
        return false;
    }

    // ---------------- 留痕动作文案 ----------------

    public static String auditActionText(String action) {
        if ("POLICY_UPDATE".equals(action)) {
            return "修改安全策略";
        }
        if ("ACCOUNT_EXPIRE".equals(action)) {
            return "修改账号有效期";
        }
        if ("PASSWORD_CHANGE".equals(action)) {
            return "修改密码";
        }
        if ("RECEIPT_PRINT".equals(action)) {
            return "打印账号开通回执";
        }
        return action == null ? "" : action;
    }
}
