package pm.util;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

// 只读 .xlsx 的第一个工作表，返回字符串二维表。
// xlsx 本质是 zip + XML，这里不引 POI，用正则取 <c> 单元格，够批量导入模板用。
public final class XlsxReader {

    private static final Pattern ROW = Pattern.compile("<row[^>]*>(.*?)</row>", Pattern.DOTALL);
    private static final Pattern CELL =
            Pattern.compile("<c\\b([^>]*?)(?:/>|>(.*?)</c>)", Pattern.DOTALL);
    private static final Pattern VALUE = Pattern.compile("<v>(.*?)</v>", Pattern.DOTALL);
    private static final Pattern TEXT = Pattern.compile("<t[^>]*>(.*?)</t>", Pattern.DOTALL);
    private static final Pattern SHARED = Pattern.compile("<si>(.*?)</si>", Pattern.DOTALL);
    private static final Pattern REF = Pattern.compile("r=\"([A-Z]+)\\d+\"");

    private static final long MAX_UNZIP = 50L * 1024 * 1024;
    private static final int MAX_ROWS = 2000;
    private static final int MAX_COLS = 30;

    private XlsxReader() {
    }

    public static List<List<String>> read(InputStream in) throws IOException {
        Map<String, byte[]> entries = unzip(in);
        return parse(firstSheet(entries), sharedStrings(entries));
    }

    private static Map<String, byte[]> unzip(InputStream in) throws IOException {
        Map<String, byte[]> entries = new TreeMap<String, byte[]>();
        long total = 0;
        ZipInputStream zip = new ZipInputStream(in);
        ZipEntry entry;
        byte[] buf = new byte[8192];
        while ((entry = zip.getNextEntry()) != null) {
            if (entry.isDirectory()) {
                continue;
            }
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            int len;
            while ((len = zip.read(buf)) != -1) {
                bos.write(buf, 0, len);
                total += len;
                if (total > MAX_UNZIP) {
                    throw new IOException("文件解压后过大");
                }
            }
            entries.put(entry.getName(), bos.toByteArray());
        }
        return entries;
    }

    // 取第一个工作表：xl/worksheets/sheet*.xml 里按名字排序的第一个
    private static byte[] firstSheet(Map<String, byte[]> entries) throws IOException {
        for (Map.Entry<String, byte[]> e : entries.entrySet()) {
            String name = e.getKey();
            if (name.startsWith("xl/worksheets/") && name.endsWith(".xml")) {
                return e.getValue();
            }
        }
        throw new IOException("不是有效的 Excel 文件（缺少工作表）");
    }

    // 共享字符串表：<si> 里可能有多段 <t>，拼起来算一个单元格文本
    private static List<String> sharedStrings(Map<String, byte[]> entries) {
        List<String> list = new ArrayList<String>();
        byte[] bytes = entries.get("xl/sharedStrings.xml");
        if (bytes == null) {
            return list;
        }
        Matcher si = SHARED.matcher(new String(bytes, StandardCharsets.UTF_8));
        while (si.find()) {
            StringBuilder sb = new StringBuilder();
            Matcher t = TEXT.matcher(si.group(1));
            while (t.find()) {
                sb.append(t.group(1));
            }
            list.add(unescape(sb.toString()));
        }
        return list;
    }

    private static List<List<String>> parse(byte[] sheet, List<String> shared) {
        List<List<String>> rows = new ArrayList<List<String>>();
        Matcher rowMatcher = ROW.matcher(new String(sheet, StandardCharsets.UTF_8));
        while (rowMatcher.find() && rows.size() < MAX_ROWS) {
            List<String> cells = new ArrayList<String>();
            int auto = 0;
            Matcher cellMatcher = CELL.matcher(rowMatcher.group(1));
            while (cellMatcher.find()) {
                String attrs = cellMatcher.group(1) == null ? "" : cellMatcher.group(1);
                String body = cellMatcher.group(2) == null ? "" : cellMatcher.group(2);

                int col = auto;
                Matcher ref = REF.matcher(attrs);
                if (ref.find()) {
                    col = colIndex(ref.group(1));
                }
                auto = col + 1;
                if (col >= MAX_COLS) {
                    continue;
                }

                String text = "";
                if (attrs.contains("t=\"s\"")) {
                    Matcher v = VALUE.matcher(body);
                    if (v.find()) {
                        int idx = index(v.group(1));
                        if (idx >= 0 && idx < shared.size()) {
                            text = shared.get(idx);
                        }
                    }
                } else if (attrs.contains("t=\"inlineStr\"") || body.contains("<is>")) {
                    StringBuilder sb = new StringBuilder();
                    Matcher t = TEXT.matcher(body);
                    while (t.find()) {
                        sb.append(t.group(1));
                    }
                    text = unescape(sb.toString());
                } else {
                    Matcher v = VALUE.matcher(body);
                    if (v.find()) {
                        text = unescape(v.group(1));
                    }
                }

                while (cells.size() < col) {
                    cells.add("");
                }
                if (cells.size() == col) {
                    cells.add(text.trim());
                } else {
                    cells.set(col, text.trim());
                }
            }
            rows.add(cells);
        }
        return rows;
    }

    private static int colIndex(String letters) {
        int n = 0;
        for (int i = 0; i < letters.length(); i++) {
            n = n * 26 + (letters.charAt(i) - 'A' + 1);
        }
        return n - 1;
    }

    private static int index(String v) {
        try {
            return Integer.parseInt(v.trim());
        } catch (Exception e) {
            return -1;
        }
    }

    private static String unescape(String s) {
        if (s == null || s.indexOf('&') < 0) {
            return s == null ? "" : s;
        }
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c != '&') {
                sb.append(c);
                continue;
            }
            int end = s.indexOf(';', i);
            if (end < 0) {
                sb.append(c);
                continue;
            }
            String ent = s.substring(i + 1, end);
            if ("amp".equals(ent)) {
                sb.append('&');
            } else if ("lt".equals(ent)) {
                sb.append('<');
            } else if ("gt".equals(ent)) {
                sb.append('>');
            } else if ("quot".equals(ent)) {
                sb.append('"');
            } else if ("apos".equals(ent)) {
                sb.append('\'');
            } else if (ent.startsWith("#")) {
                try {
                    int code = ent.startsWith("#x") || ent.startsWith("#X")
                            ? Integer.parseInt(ent.substring(2), 16)
                            : Integer.parseInt(ent.substring(1));
                    sb.appendCodePoint(code);
                } catch (Exception e) {
                    sb.append('&').append(ent).append(';');
                }
            } else {
                sb.append('&').append(ent).append(';');
            }
            i = end;
        }
        return sb.toString();
    }
}
