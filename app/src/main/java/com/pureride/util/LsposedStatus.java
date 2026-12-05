package com.pureride.util;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 读取 LSPosed 的实时状态。
 *
 * 数据来源优先级：
 *   1) lspctl --json status（需要 root；本机 LSPosed 自带该命令）
 *   2) /data/adb/modules/zygisk_lsposed/module.prop（需要 root，读版本号）
 *   3) hook 侧写出的激活标记与配置快照（无需 root）
 *
 * 全部失败时返回「未连接」，界面据此显示灰色头部。
 */
public final class LsposedStatus {

    /** 快照文件：hook 侧写入，UI 无需 root 也能读。 */
    public static final String SNAP = "/sdcard/Download/PureRide/lsposed.txt";

    public final boolean connected;
    public final String versionName;
    public final int versionCode;
    public final int apiVersion;
    public final int installedModules;
    public final int enabledModules;
    public final String activatedBy;   // 最近激活本模块的应用包名

    private LsposedStatus(boolean connected, String versionName, int versionCode,
                          int apiVersion, int installed, int enabled, String activatedBy) {
        this.connected = connected;
        this.versionName = versionName;
        this.versionCode = versionCode;
        this.apiVersion = apiVersion;
        this.installedModules = installed;
        this.enabledModules = enabled;
        this.activatedBy = activatedBy;
    }

    public static final LsposedStatus OFFLINE =
            new LsposedStatus(false, "-", 0, 0, 0, 0, null);

    /** 采集一次实时状态。 */
    /** 结果缓存秒数。su 调用有数百毫秒开销，不能每次刷新都跑。 */
    private static final long CACHE_MS = 10000L;
    private static volatile LsposedStatus sCache;
    private static volatile long sCacheAt = 0L;
    /** 是否拿到过真实结果（用于区分「首次查询中」与「确实不可用」）。 */
    private static volatile boolean sEverResolved = false;

    /** 是否已经至少成功查询过一次。 */
    public static boolean hasResolved() {
        return sEverResolved;
    }

    /** 作废缓存，强制下次重查。 */
    public static void invalidate() {
        sCache = null;
        sCacheAt = 0L;
    }

    public static LsposedStatus query() {
        return query(false);
    }

    /**
     * 采集状态。
     *
     * @param force 忽略缓存强制重查（下拉刷新、手动刷新用）
     */
    public static LsposedStatus query(boolean force) {
        long now = System.currentTimeMillis();
        LsposedStatus c = sCache;
        if (!force && c != null && now - sCacheAt < CACHE_MS) {
            return c;
        }
        LsposedStatus r = queryOnce();
        sCache = r;
        sCacheAt = now;
        sEverResolved = true;
        return r;
    }

    private static LsposedStatus queryOnce() {
        Map<String, String> st = lspctlStatus();
        Map<String, String> snap = snapshot();

        String activatedBy = snap.get("activated_by");

        if (st != null && "true".equals(st.get("daemonRunning"))) {
            return new LsposedStatus(
                    true,
                    val(st.get("versionName"), "LSPosed"),
                    num(st.get("versionCode")),
                    num(st.get("apiVersion")),
                    num(st.get("installedModules")),
                    num(st.get("enabledModuleStates")),
                    activatedBy);
        }

        // root 不可用时，用 hook 侧缓存兜底
        if (!snap.isEmpty() && "1".equals(snap.get("active"))) {
            return new LsposedStatus(
                    true,
                    val(snap.get("lsposed_version"), "LSPosed"),
                    num(snap.get("lsposed_version_code")),
                    num(snap.get("api_version")),
                    num(snap.get("installed_modules")),
                    num(snap.get("enabled_modules")),
                    activatedBy);
        }
        return new LsposedStatus(false, "-", 0, 0, 0, 0, activatedBy);
    }

    // ------------------------------------------------------------ 数据源

    /** 执行 lspctl --json status，解析出字段。 */
    private static Map<String, String> lspctlStatus() {
        Map<String, String> out = new LinkedHashMap<>();
        try {
            Process p = Runtime.getRuntime().exec(new String[]{
                    "su", "-c", "/data/adb/modules/zygisk_lsposed/lspctl --json status"});
            // su 首次调用可能弹授权，最长等 3 秒；超时直接放弃，避免卡住查询线程
            final Process fp = p;
            new Thread(new Runnable() {
                @Override
                public void run() {
                    try {
                        Thread.sleep(3000);
                        fp.destroy();
                    } catch (Throwable ignored) {
                    }
                }
            }).start();
            BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()));
            String line = r.readLine();
            r.close();
            p.waitFor();
            if (line == null) {
                return null;
            }
            // 极简 JSON 取值：只要扁平的 key:value
            out.put("daemonRunning", pick(line, "daemonRunning"));
            out.put("versionName", pick(line, "versionName"));
            out.put("versionCode", pick(line, "versionCode"));
            out.put("apiVersion", pick(line, "apiVersion"));
            out.put("installedModules", pick(line, "installedModules"));
            out.put("enabledModuleStates", pick(line, "enabledModuleStates"));
            return out;
        } catch (Throwable t) {
            return null;
        }
    }

    /** 读取 hook 侧写出的快照。 */
    private static Map<String, String> snapshot() {
        Map<String, String> out = new LinkedHashMap<>();
        BufferedReader r = null;
        try {
            r = new BufferedReader(new InputStreamReader(
                    new java.io.FileInputStream(SNAP), "UTF-8"));
            String line;
            while ((line = r.readLine()) != null) {
                int i = line.indexOf('=');
                if (i > 0) {
                    out.put(line.substring(0, i).trim(), line.substring(i + 1).trim());
                }
            }
        } catch (Throwable ignored) {
        } finally {
            try {
                if (r != null) {
                    r.close();
                }
            } catch (Throwable ignored) {
            }
        }
        return out;
    }

    private static String pick(String json, String key) {
        int i = json.indexOf("\"" + key + "\":");
        if (i < 0) {
            return null;
        }
        int p = i + key.length() + 3;
        while (p < json.length() && json.charAt(p) == ' ') {
            p++;
        }
        int e = p;
        if (p < json.length() && json.charAt(p) == '"') {
            p++;
            e = json.indexOf('"', p);
            return e > p ? json.substring(p, e) : null;
        }
        while (e < json.length() && ",}\n".indexOf(json.charAt(e)) < 0) {
            e++;
        }
        return json.substring(p, e).trim();
    }

    private static String val(String s, String def) {
        return s == null || s.length() == 0 ? def : s;
    }

    private static int num(String s) {
        try {
            return Integer.parseInt(s.trim());
        } catch (Throwable t) {
            return 0;
        }
    }
}
