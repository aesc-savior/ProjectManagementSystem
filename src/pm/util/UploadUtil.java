package pm.util;

import jakarta.servlet.http.Part;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

// 评论/讨论区附件：保存到 pm.upload.dir 下，数据库只存相对路径
public class UploadUtil {

    private static final Set<String> ALLOWED = new HashSet<String>(Arrays.asList(
            "jpg", "jpeg", "png", "gif", "webp",
            "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx",
            "txt", "md", "zip", "rar"));

    // 返回 {原始文件名, 相对路径, 字节数}；没选文件返回 null
    public static String[] save(Part part, String subDir) throws IOException {
        if (part == null || part.getSize() == 0) {
            return null;
        }
        String submitted = part.getSubmittedFileName();
        if (submitted == null || submitted.trim().isEmpty()) {
            return null;
        }
        submitted = new File(submitted).getName();

        int dot = submitted.lastIndexOf('.');
        String ext = dot > -1 ? submitted.substring(dot + 1).toLowerCase() : "";
        if (!ALLOWED.contains(ext)) {
            throw new IllegalArgumentException("不支持的文件类型：" + ext);
        }

        File dir = new File(root(), subDir);
        if (!dir.exists() && !dir.mkdirs()) {
            throw new IOException("无法创建上传目录");
        }
        String store = UUID.randomUUID().toString().replace("-", "") + "." + ext;
        File target = new File(dir, store);

        try (InputStream in = part.getInputStream();
             OutputStream out = new FileOutputStream(target)) {
            byte[] buf = new byte[8192];
            int len;
            while ((len = in.read(buf)) != -1) {
                out.write(buf, 0, len);
            }
        }
        return new String[]{submitted, subDir + "/" + store, String.valueOf(part.getSize())};
    }

    // 下载时把相对路径还原成文件，并防止 ../ 路径穿越
    public static File resolve(String relative) throws IOException {
        if (relative == null || relative.trim().isEmpty()) {
            return null;
        }
        File base = root().getCanonicalFile();
        File f = new File(base, relative).getCanonicalFile();
        if (!f.getPath().startsWith(base.getPath() + File.separator)) {
            throw new IOException("非法附件路径");
        }
        return f;
    }

    private static File root() {
        return new File(Conf.get("pm.upload.dir", "PM_UPLOAD_DIR",
                System.getProperty("java.io.tmpdir") + File.separator + "pm-upload"));
    }
}