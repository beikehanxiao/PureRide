package com.pureride.core;

import android.content.Context;

import com.pureride.core.AppDefs;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.util.HashMap;
import java.util.Map;

/**
 * 配置存储（纯文本 key=value）。
 *
 * 为什么不用 SharedPreferences：
 * 目标进程（被 hook 的应用）要读模块配置，跨包需要 MODE_WORLD_READABLE，
 * 而 Android N+ 会直接抛 SecurityException，导致模块加载即崩。
 * 所以统一写到公共路径，双方按绝对路径直读。
 */
public final class Prefs {

    /**
     * 配置文件路径。
     *
     * 放在 /sdcard/Android/data/com.pureride/files/ 下：
     *  - 模块 UI 通过 getExternalFilesDir 写入（分区存储下这是唯一合法写入口）
     *  - 目标进程（被 hook 的应用）按绝对路径直读，不需要运行时权限
     * 之所以不用 App 私有目录，是因为目标进程读不到。
     */
    public static final String CONFIG_PATH =
            "/sdcard/Android/data/com.pureride/files/pureride.conf";
    public static final String REPORT_PATH =
            "/sdcard/Android/data/com.pureride/files/pureride_report.txt";

    /** UI 侧拿到真实可写路径（兼容不同厂商的外部存储挂载点）。 */
    public static String configPathFor(Context ctx) {
        java.io.File dir = ctx.getExternalFilesDir(null);
        if (dir == null) {
            return CONFIG_PATH;
        }
        return new java.io.File(dir, "pureride.conf").getAbsolutePath();
    }

    public static String reportPathFor(Context ctx) {
        java.io.File dir = ctx.getExternalFilesDir(null);
        if (dir == null) {
            return REPORT_PATH;
        }
        return new java.io.File(dir, "pureride_report.txt").getAbsolutePath();
    }

    /** 兜底：UI 侧无法用外部目录时退到私有目录（此时目标进程读不到，仅保证 UI 不崩）。 */
    public static String fallbackConfigPath(Context ctx) {
        return new java.io.File(ctx.getFilesDir(), "pureride.conf").getAbsolutePath();
    }

    /** 把 UI 写好的配置同步一份到目标进程可读的位置（用 root/Shell 不可用时的最后手段）。 */
    public static boolean mirrorForTarget(Context ctx) {
        try {
            java.io.File src = new java.io.File(configPathFor(ctx));
            if (!src.exists()) {
                return false;
            }
            java.io.File dst = new java.io.File(CONFIG_PATH);
            if (src.getAbsolutePath().equals(dst.getAbsolutePath())) {
                return true;
            }
            java.io.File p = dst.getParentFile();
            if (p != null && !p.exists()) {
                p.mkdirs();
            }
            java.io.FileInputStream in = new java.io.FileInputStream(src);
            java.io.FileOutputStream out = new java.io.FileOutputStream(dst);
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
            }
            in.close();
            out.close();
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    /** 模块版本，用于激活标记与界面展示。 */
    public static final String VERSION = "1.0";
    /** 模块编译时对应的 Xposed API 版本。 */
    public static final int API_VERSION = 102;

    private Prefs() {
    }

    // ------------------------------------------------------------ 键定义

    // 九号出行
    public static final String KEY_NINEBOT_ENABLE = "ninebot_enable";
    public static final String KEY_NINEBOT_TABS = "ninebot_tabs";
    public static final String KEY_NINEBOT_ADS = "ninebot_ads";
    public static final String KEY_NINEBOT_GUIDE = "ninebot_guide";
    public static final String KEY_NINEBOT_CARDS = "ninebot_cards";
    public static final String KEY_NINEBOT_PAGE = "ninebot_page";
    public static final String KEY_NINEBOT_ADS_AGGRESSIVE = "ninebot_alert";

    // 小牛电动
    public static final String KEY_NIU_ENABLE = "niu_enable";
    public static final String KEY_NIU_TABS = "niu_tabs";
    public static final String KEY_NIU_ADS = "niu_ads";
    public static final String KEY_NIU_DIALOG = "niu_dialog";

    // 九号默认保留的 tab
    public static final String DEFAULT_NINEBOT_TABS = "device,mine";
    // 小牛默认保留的 tab
    public static final String DEFAULT_NIU_TABS = "state,my_info";

    // ------------------------------------------------------------ 读写

    public static Map<String, String> load(String absPath) {
        Map<String, String> out = new HashMap<>();
        if (absPath == null) {
            return out;
        }
        File f = new File(absPath);
        if (!f.exists()) {
            return out;
        }
        BufferedReader r = null;
        try {
            r = new BufferedReader(new InputStreamReader(new FileInputStream(f), "UTF-8"));
            String line;
            while ((line = r.readLine()) != null) {
                int i = line.indexOf('=');
                if (i <= 0) {
                    continue;
                }
                out.put(line.substring(0, i), line.substring(i + 1));
            }
        } catch (Throwable ignored) {
        } finally {
            close(r);
        }
        return out;
    }

    /**
     * hook 侧配置入口。
     * 读不到文件时直接回退到内置默认值 —— 保证即使 UI 没能把配置写到公共路径，
     * 模块依然按默认策略工作，不会出现「装了但完全没效果」。
     */
    private static volatile Map<String, String> sCache;
    private static volatile long sCacheAt = 0L;
    private static final long CACHE_MS = 1500L;

    /**
     * hook 侧配置入口（带 1.5s 缓存）。
     *
     * 为什么必须缓存：Dialog.show / onGlobalLayout 这类回调触发极频繁，
     * 每次都读文件会拖慢主线程；文件不可读时还会反复抛异常。
     * 缓存只保留 1.5s，用户在界面上改完开关，回到应用即生效。
     */
    public static Map<String, String> loadConfig() {
        long now = System.currentTimeMillis();
        Map<String, String> c = sCache;
        if (c != null && now - sCacheAt < CACHE_MS) {
            return c;
        }
        Map<String, String> m = null;
        try {
            m = load(CONFIG_PATH);
        } catch (Throwable ignored) {
        }
        if (m == null || m.isEmpty()) {
            // 读不到就回退默认值，保证模块永远有可用配置
            m = new java.util.HashMap<>(AppDefs.defaultConfig());
        }
        sCache = m;
        sCacheAt = now;
        return m;
    }

    /** 界面保存后主动失效缓存，让目标进程下次读取即拿到新值。 */
    public static void invalidateCache() {
        sCache = null;
        sCacheAt = 0L;
    }

    public static boolean save(Map<String, String> values) {
        return saveTo(CONFIG_PATH, values);
    }

    /** UI 侧写入：优先外部私有目录（分区存储唯一合法写入口）。 */
    public static boolean saveFor(Context ctx, Map<String, String> values) {
        if (values == null || values.isEmpty()) {
            // 绝不写出空配置：空文件会让 hook 侧回退默认值，
            // 用户关掉某项后表现为「整个模块失效」。
            return false;
        }
        // 权威副本 = 目标进程能读的那个路径
        boolean ok = saveTo(configPathFor(ctx), values);
        if (!ok) {
            ok = saveTo(CONFIG_PATH, values);
        }
        if (!ok) {
            ok = saveTo(fallbackConfigPath(ctx), values);
        }
        return ok;
    }

    public static boolean saveTo(String path, Map<String, String> values) {
        File f = new File(path);
        File dir = f.getParentFile();
        if (dir != null && !dir.exists()) {
            dir.mkdirs();
        }
        FileOutputStream fos = null;
        OutputStreamWriter w = null;
        try {
            fos = new FileOutputStream(f);
            w = new OutputStreamWriter(fos, "UTF-8");
            for (Map.Entry<String, String> e : values.entrySet()) {
                w.write(e.getKey());
                w.write('=');
                w.write(e.getValue() == null ? "" : e.getValue());
                w.write('\n');
            }
            w.flush();
            w.close();
            w = null;
            fos = null;
            return f.exists() && f.length() > 0;
        } catch (Throwable t) {
            lastError = t.getClass().getSimpleName() + ": " + t.getMessage();
            return false;
        } finally {
            close(w);
            close(fos);
        }
    }

    /** 追加一条命中记录（供 UI 展示）。 */
    public static void appendReport(String app, String kind, String desc) {
        File f = new File(REPORT_PATH);
        File dir = f.getParentFile();
        if (dir != null && !dir.exists()) {
            dir.mkdirs();
        }
        OutputStreamWriter w = null;
        try {
            w = new OutputStreamWriter(new FileOutputStream(f, true), "UTF-8");
            w.write(app + "\t" + kind + "\t" + desc + "\n");
            w.flush();
        } catch (Throwable ignored) {
        } finally {
            close(w);
        }
    }

    public static String readReport() {
        return readReport(REPORT_PATH);
    }

    public static String readReport(String path) {
        File f = new File(path);
        if (!f.exists()) {
            return "";
        }
        BufferedReader r = null;
        try {
            r = new BufferedReader(new InputStreamReader(new FileInputStream(f), "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = r.readLine()) != null) {
                sb.append(line).append('\n');
            }
            return sb.toString();
        } catch (Throwable t) {
            return "";
        } finally {
            close(r);
        }
    }

    public static void clearReport() {
        try {
            new File(REPORT_PATH).delete();
        } catch (Throwable ignored) {
        }
    }

    // ------------------------------------------------------------ 便捷读取

    public static boolean getBool(Map<String, String> m, String key, boolean def) {
        String v = m == null ? null : m.get(key);
        if (v == null) {
            return def;
        }
        return "1".equals(v) || "true".equalsIgnoreCase(v);
    }

    public static String getString(Map<String, String> m, String key, String def) {
        String v = m == null ? null : m.get(key);
        return v == null || v.length() == 0 ? def : v;
    }


    /** 调试：把保存失败的异常记下来，便于定位分区存储问题。 */
    public static String lastError = "";
    private static void close(java.io.Closeable c) {
        try {
            if (c != null) {
                c.close();
            }
        } catch (Throwable ignored) {
        }
    }

    /** UI 侧读取：外部目录优先，兜底私有目录。 */
    /**
     * UI 侧读取：读到多少补多少。
     * 关键：即使文件缺失或只有部分 key，也要用默认值补齐，
     * 否则界面保存时会把「缺 key 的配置」写回去，等于把其它开关重置。
     */
    public static Map<String, String> loadFor(Context ctx) {
        java.util.Map<String, String> m = new java.util.HashMap<>(AppDefs.defaultConfig());
        m.putAll(load(configPathFor(ctx)));
        m.putAll(load(CONFIG_PATH));
        m.putAll(load(fallbackConfigPath(ctx)));
        return m;
    }

    public static String readReportFor(Context ctx) {
        String s = readReport(reportPathFor(ctx));
        if (s.length() == 0) {
            s = readReport(REPORT_PATH);
        }
        return s;
    }

    public static void clearReportFor(Context ctx) {
        try {
            new File(reportPathFor(ctx)).delete();
        } catch (Throwable ignored) {
        }
        try {
            new File(REPORT_PATH).delete();
        } catch (Throwable ignored) {
        }
    }
}
