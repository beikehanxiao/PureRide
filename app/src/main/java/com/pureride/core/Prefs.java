package com.pureride.core;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import java.net.URLDecoder;
import java.net.URLEncoder;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import de.robv.android.xposed.XSharedPreferences;

/**
 * 配置存储。
 *
 * 三条通道，按可靠性排序：
 *  1. 目标进程本地缓存（被修改的应用自己存一份，重启也还在）—— 见 ConfigBridge；
 *  2. 模块主动推送：UI 保存时向两个目标应用发一条显式广播，携带完整配置；
 *  3. XSharedPreferences：LSPosed 的跨进程 pref 读取，作为最后兜底。
 *
 * 关键约定：读不到配置时不再假装"默认值就是用户的设置"。
 * {@link #isKnown()} 为 false 时，调用方（底栏精简）应当什么都不做，
 * 让应用保持它自己的样子 —— 而不是按默认值把栏目藏掉一半。
 */
public final class Prefs {

    /** SharedPreferences 文件名（UI 写、目标进程读，两端同名）。 */
    public static final String PREFS_NAME = "pureride_prefs";

    /** 目标进程本地缓存的 pref 名。 */
    public static final String LOCAL_NAME = "pureride_gate";

    /** 目标进程本地缓存里存整份配置的键。 */
    public static final String LOCAL_KEY = "cfg";

    /** 推送 / 拉取配置用的广播。 */
    public static final String ACTION_GET = "com.pureride.GET";
    public static final String ACTION_PUSH = "com.pureride.PUSH";
    public static final String EXTRA_CFG = "cfg";

    /** 模块包名（推送目标）。 */
    public static final String MODULE_PKG = "com.pureride";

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

    /** 模块版本，用于激活标记与界面展示。 */
    public static final String VERSION = "v2.1.r3";

    /** module versionCode, keep in sync with build.gradle. */
    public static final int VERSION_CODE = 13;

    /** 模块编译时对应的 Xposed API 版本。 */
    public static final int API_VERSION = 102;

    // Tailg smart (com.tailg.run.intelligence)
    public static final String KEY_TAILG_ENABLE = "tailg_enable";
    public static final String KEY_TAILG_TABS = "tailg_tabs";
    public static final String KEY_TAILG_ADS = "tailg_ads";
    public static final String KEY_TAILG_DETAIL_TABS = "tailg_detail_tabs";


    /** 调试：保存失败的异常记下来。 */
    public static volatile String lastError = "";

    /** 最近一次保存 / 推送的结果。 */
    public static volatile String lastSave = "";

    // ------------------------------------------------------------ 编解码

    public static String encode(Map<String, String> m) {
        StringBuilder sb = new StringBuilder();
        if (m == null) {
            return "";
        }
        for (Map.Entry<String, String> e : m.entrySet()) {
            String k = e.getKey();
            if (k == null) {
                continue;
            }
            if (sb.length() > 0) {
                sb.append('\n');
            }
            sb.append(enc(k)).append('=').append(enc(e.getValue() == null ? "" : e.getValue()));
        }
        return sb.toString();
    }

    public static Map<String, String> decode(String s) {
        Map<String, String> m = new LinkedHashMap<>();
        if (s == null || s.length() == 0) {
            return m;
        }
        for (String line : s.split("\n")) {
            int i = line.indexOf('=');
            if (i <= 0) {
                continue;
            }
            m.put(dec(line.substring(0, i)), dec(line.substring(i + 1)));
        }
        return m;
    }

    private static String enc(String s) {
        try {
            return URLEncoder.encode(s, "UTF-8");
        } catch (Throwable t) {
            return s;
        }
    }

    private static String dec(String s) {
        try {
            return URLDecoder.decode(s, "UTF-8");
        } catch (Throwable t) {
            return s;
        }
    }

    // ------------------------------------------------------------ 推送

    /**
     * 把配置推给被修改的应用（显式广播，只有它们收得到）。
     */
    public static void push(Context ctx, Map<String, String> values) {
        if (ctx == null || values == null || values.isEmpty()) {
            return;
        }
        String payload = encode(values);
        StringBuilder r = new StringBuilder();
        for (AppDefs.AppDef app : AppDefs.APPS) {
            try {
                Intent i = new Intent(ACTION_PUSH);
                i.setPackage(app.pkg);
                i.putExtra(EXTRA_CFG, payload);
                ctx.sendBroadcast(i);
                r.append(app.pkg).append(" ok; ");
            } catch (Throwable t) {
                r.append(app.pkg).append(" fail:").append(t.getClass().getSimpleName()).append("; ");
            }
        }
        lastSave = r.toString();
    }

    // ------------------------------------------------------------ UI 进程（写）

    public static Map<String, String> loadFor(Context ctx) {
        Map<String, String> m = new HashMap<>();
        try {
            SharedPreferences sp = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
            Map<String, ?> all = sp.getAll();
            for (Map.Entry<String, ?> e : all.entrySet()) {
                Object v = e.getValue();
                if (v != null) {
                    m.put(e.getKey(), String.valueOf(v));
                }
            }
        } catch (Throwable t) {
            lastError = t.getClass().getSimpleName() + ": " + t.getMessage();
        }
        if (m.isEmpty()) {
            m = new HashMap<>(AppDefs.defaultConfig());
        }
        return m;
    }

    public static boolean saveFor(Context ctx, Map<String, String> values) {
        if (values == null || values.isEmpty()) {
            return false;
        }
        try {
            SharedPreferences sp = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
            SharedPreferences.Editor ed = sp.edit();
            ed.clear();
            for (Map.Entry<String, String> e : values.entrySet()) {
                ed.putString(e.getKey(), e.getValue() == null ? "" : e.getValue());
            }
            boolean ok = ed.commit();
            if (!ok) {
                lastError = "commit 返回 false";
                return false;
            }
            makeWorldReadable(ctx);
            invalidateCache();
            // 主动推送，不等 LSPosed 的跨进程 pref
            push(ctx, values);
            return true;
        } catch (Throwable t) {
            lastError = t.getClass().getSimpleName() + ": " + t.getMessage();
            return false;
        }
    }

    private static void makeWorldReadable(Context ctx) {
        try {
            java.io.File f = new java.io.File(ctx.getApplicationInfo().dataDir,
                    "shared_prefs/" + PREFS_NAME + ".xml");
            if (f.exists()) {
                f.setReadable(true, false);
                java.io.File dir = f.getParentFile();
                if (dir != null) {
                    dir.setExecutable(true, false);
                    dir.setReadable(true, false);
                }
            }
        } catch (Throwable ignored) {
        }
    }

    // ------------------------------------------------------------ 目标进程（读）

    /** 目标进程内的配置来源（由 ConfigBridge 维护），非空时优先用它。 */
    public static volatile Map<String, String> bridge;

    private static volatile Map<String, String> sCache;
    private static volatile long sCacheAt = 0L;
    private static final long CACHE_MS = 1500L;

    /** 是否真的拿到了配置（而不是回退出来的默认值）。 */
    private static volatile boolean sKnown = false;

    private static volatile boolean sEmptyLogged = false;

    /** 配置是否可信。false 时调用方不要按配置去改应用界面。 */
    public static boolean isKnown() {
        return sKnown;
    }

    public static Map<String, String> loadConfig() {
        long now = System.currentTimeMillis();
        Map<String, String> b = bridge;
        if (b != null && !b.isEmpty()) {
            sKnown = true;
            sCache = b;
            sCacheAt = now;
            return b;
        }
        Map<String, String> c = sCache;
        if (c != null && now - sCacheAt < CACHE_MS) {
            return c;
        }
        Map<String, String> m = new HashMap<>();
        try {
            XSharedPreferences xsp = new XSharedPreferences(MODULE_PKG, PREFS_NAME);
            xsp.reload();
            Map<String, ?> all = xsp.getAll();
            for (Map.Entry<String, ?> e : all.entrySet()) {
                Object v = e.getValue();
                if (v != null) {
                    m.put(e.getKey(), String.valueOf(v));
                }
            }
        } catch (Throwable t) {
            lastError = t.getClass().getSimpleName() + ": " + t.getMessage();
        }
        if (m.isEmpty()) {
            m = new HashMap<>(AppDefs.defaultConfig());
            if (!sEmptyLogged) {
                sEmptyLogged = true;
                try {
                    de.robv.android.xposed.XposedBridge.log("PureRide: 暂无配置"
                            + (lastError.length() == 0 ? "" : "（" + lastError + "）")
                            + "，先不动目标应用，等模块推送");
                } catch (Throwable ignored) {
                }
            }
        } else {
            sKnown = true;
        }
        sCache = m;
        sCacheAt = now;
        return m;
    }

    public static void invalidateCache() {
        sCache = null;
        sCacheAt = 0L;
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

    // ------------------------------------------------------------ 命中去重报告

    public static void appendReport(String tag, String kind, String desc) {
        try {
            de.robv.android.xposed.XposedBridge.log(tag + " [" + kind + "] " + desc);
        } catch (Throwable ignored) {
        }
    }
}
