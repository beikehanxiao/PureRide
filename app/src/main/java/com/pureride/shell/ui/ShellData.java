package com.pureride.shell.ui;

import android.content.Context;

import com.pureride.core.AppDefs;
import com.pureride.core.Prefs;
import com.pureride.util.HookStatus;
import com.pureride.util.LsposedStatus;
import com.pureride.util.SelfProbe;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 界面数据层（2.x 起接真实模块）——整个 MIUIX 界面只认这一份数据。
 *
 * 数据来源：
 *   应用 / 栏目 / 精简项结构 ← core/AppDefs（小牛电动在上，九号出行在下）
 *   各开关当前值             ← core/Prefs.loadFor(ctx) 读模块自己的 SharedPreferences
 *   修改开关                 ← 改 cfg 后 core/Prefs.saveFor(ctx, cfg)：落盘 + 显式广播推给两个目标应用
 *   框架是否已接入（自身作用域）← util/SelfProbe：LSPosed 把模块注入 PureRide 界面进程后直接读到的
 *   目标应用是否生效          ← util/HookStatus：被 hook 的应用自己广播回来的激活标记（模块侧判定，不用 root）
 *
 * 开关改动直接生效，不再有「只存在内存里」的占位行为。
 */
public final class ShellData {

    private static ShellData sInst;

    public static synchronized ShellData get() {
        if (sInst == null) {
            sInst = new ShellData();
        }
        return sInst;
    }

    public static final class Tab {
        public final String id;
        public final String label;
        public final boolean keepByDefault;
        public boolean keep;

        Tab(String id, String label, boolean keepByDefault) {
            this.id = id;
            this.label = label;
            this.keepByDefault = keepByDefault;
        }
    }

    public static final class Feature {
        public final String key;
        public final String title;
        public final String summary;
        public final boolean defaultOn;
        public boolean on;

        Feature(String key, String title, String summary, boolean defaultOn) {
            this.key = key;
            this.title = title;
            this.summary = summary;
            this.defaultOn = defaultOn;
            this.on = defaultOn;
        }
    }

    public static final class App {
        public final String pkg;
        public final String name;
        public final String badge;      // 图标里的一个字
        public final int color;         // 图标底色
        public final String tabsKey;    // 对应 Prefs 键
        public final String enableKey;
        public final List<Tab> tabs = new ArrayList<>();
        public final List<Feature> features = new ArrayList<>();
        public boolean enabled = true;

        /** 当前模块版本下是否已收到该应用的激活回报。 */
        public boolean active;
        /** 最近一次激活时间（毫秒，0 = 从未）。 */
        public long activeAt;
        /** 有旧版本的激活记录，但当前版本还没激活过。 */
        public boolean stale;

        App(String pkg, String name, String badge, int color, String enableKey, String tabsKey) {
            this.pkg = pkg;
            this.name = name;
            this.badge = badge;
            this.color = color;
            this.enableKey = enableKey;
            this.tabsKey = tabsKey;
        }

        public int keptCount() {
            int n = 0;
            for (Tab t : tabs) {
                if (t.keep) {
                    n++;
                }
            }
            return n;
        }

        public int featureOnCount() {
            int n = 0;
            for (Feature f : features) {
                if (f.on) {
                    n++;
                }
            }
            return n;
        }
    }

    public final List<App> apps = new ArrayList<>();

    // ---------------------------------------------------------- 自身作用域：LSPosed 是否已注入 PureRide 界面进程
    /** true = LSPosed 已接入（当前进程里读到了 Xposed 接口，或收到了模块自身的 SELF 回报）。 */
    public boolean framework;
    /** 读到的 Xposed API 版本，-1 表示没读到。 */
    public int frameworkApi = -1;

    // ---------------------------------------------------------- 目标应用：模块回报的激活状态
    /** 至少一个作用域应用在当前版本下回报过激活。 */
    public boolean active;
    public int activeApps;
    public int totalApps;
    public String lastPkg;
    public long lastAt;
    /** 只有旧版本激活记录的应用数（模块更新后还没重新激活 / 重新优化）。 */
    public int staleApps;

    // ---------------------------------------------------------- 模块信息
    public final String moduleVersion = Prefs.VERSION;
    public final int moduleVersionCode = Prefs.VERSION_CODE;

    private Context appCtx;
    private Map<String, String> cfg;
    private boolean loaded = false;

    private ShellData() {
    }

    // ---------------------------------------------------------- 读取

    /** 从模块的 Prefs、自身作用域判定与激活状态重新装载。Activity onCreate / onResume 调用。 */
    public synchronized void reload(Context ctx) {
        if (ctx == null) {
            return;
        }
        appCtx = ctx.getApplicationContext() != null ? ctx.getApplicationContext() : ctx;
        cfg = Prefs.loadFor(ctx);
        // first run: persist defaults and push them so target apps get a known config
        try {
            if (ctx.getSharedPreferences(Prefs.PREFS_NAME, Context.MODE_PRIVATE).getAll().isEmpty()) {
                Prefs.saveFor(ctx, cfg);
            }
        } catch (Throwable ignored) {
        }

        framework = SelfProbe.connected();
        frameworkApi = SelfProbe.apiVersion();

        LsposedStatus st = LsposedStatus.query(ctx);
        active = st.connected;
        activeApps = st.activeApps;
        totalApps = st.totalApps;
        lastPkg = st.lastPkg;
        lastAt = st.lastAt;
        staleApps = st.staleApps;

        apps.clear();
        for (AppDefs.AppDef def : AppDefs.APPS) {
            App a = new App(def.pkg, def.name, badgeOf(def), def.iconColor,
                    def.enableKey, def.tabsKey);
            a.enabled = Prefs.getBool(cfg, def.enableKey, true);

            Set<String> kept = keptSet(Prefs.getString(cfg, def.tabsKey, def.defaultTabsCsv()),
                    def.defaultTabsCsv());
            for (AppDefs.TabDef td : def.tabs) {
                Tab tab = new Tab(td.id, td.label, td.keepByDefault);
                tab.keep = kept.contains(td.id);
                a.tabs.add(tab);
            }
            for (AppDefs.FeatureDef fd : def.features) {
                Feature f = new Feature(fd.key, fd.title, fd.summary, fd.defaultOn);
                f.on = Prefs.getBool(cfg, fd.key, fd.defaultOn);
                a.features.add(f);
            }

            HookStatus.Activation ac = HookStatus.activation(ctx, def.pkg);
            a.active = ac.current;
            a.activeAt = ac.at;
            a.stale = ac.stale();

            apps.add(a);
        }
        loaded = true;
    }

    private static Set<String> keptSet(String csv, String defCsv) {
        Set<String> out = parseCsv(csv);
        if (out.isEmpty()) {
            out = parseCsv(defCsv);
        }
        return out;
    }

    private static Set<String> parseCsv(String s) {
        Set<String> out = new LinkedHashSet<>();
        if (s == null) {
            return out;
        }
        for (String p : s.split(",")) {
            String t = p.trim();
            if (t.length() > 0) {
                out.add(t);
            }
        }
        return out;
    }

    private static String badgeOf(AppDefs.AppDef def) {
        if ("com.niu.cloud".equals(def.pkg)) {
            return "牛";
        }
        if ("cn.ninebot.ninebot".equals(def.pkg)) {
            return "九";
        }
        return def.name == null || def.name.length() == 0 ? "?" : def.name.substring(0, 1);
    }

    // ---------------------------------------------------------- 写入

    /**
     * 保存并推送到两个目标应用。
     *
     * @return true = 已写入 Prefs 且两条推送广播都发出去了
     */
    private boolean commit(Context ctx) {
        Context c = ctx != null ? ctx : appCtx;
        if (c == null || cfg == null) {
            return false;
        }
        boolean ok = Prefs.saveFor(c, cfg);
        Prefs.invalidateCache();
        String last = Prefs.lastSave;
        return ok && last != null && last.indexOf("fail") < 0;
    }

    public boolean setAppEnabled(Context ctx, App app, boolean on) {
        if (app == null || cfg == null) {
            return false;
        }
        String old = cfg.get(app.enableKey);
        cfg.put(app.enableKey, on ? "1" : "0");
        boolean ok = commit(ctx);
        if (ok) {
            app.enabled = on;
        } else if (old == null) {
            cfg.remove(app.enableKey);
        } else {
            cfg.put(app.enableKey, old);
        }
        return ok;
    }

    public boolean setTabKeep(Context ctx, App app, Tab tab, boolean keep) {
        if (app == null || tab == null || cfg == null) {
            return false;
        }
        boolean oldKeep = tab.keep;
        String oldCsv = cfg.get(app.tabsKey);
        tab.keep = keep;
        StringBuilder sb = new StringBuilder();
        for (Tab t : app.tabs) {
            if (t.keep) {
                if (sb.length() > 0) {
                    sb.append(',');
                }
                sb.append(t.id);
            }
        }
        cfg.put(app.tabsKey, sb.toString());
        boolean ok = commit(ctx);
        if (!ok) {
            tab.keep = oldKeep;
            if (oldCsv == null) {
                cfg.remove(app.tabsKey);
            } else {
                cfg.put(app.tabsKey, oldCsv);
            }
        }
        return ok;
    }

    public boolean setFeatureOn(Context ctx, App app, Feature f, boolean on) {
        if (app == null || f == null || cfg == null) {
            return false;
        }
        String old = cfg.get(f.key);
        cfg.put(f.key, on ? "1" : "0");
        boolean ok = commit(ctx);
        if (ok) {
            f.on = on;
        } else if (old == null) {
            cfg.remove(f.key);
        } else {
            cfg.put(f.key, old);
        }
        return ok;
    }

    // ---------------------------------------------------------- 查询辅助

    /** 状态签名：变了才说明框架接入 / 激活情况有更新，界面需要重绘。 */
    public String statusSignature() {
        StringBuilder sb = new StringBuilder();
        sb.append(framework).append('#').append(frameworkApi)
                .append('/').append(active).append('/').append(activeApps).append('/').append(lastAt)
                .append('/').append(staleApps);
        for (App a : apps) {
            sb.append('|').append(a.pkg).append(':').append(a.active).append(':')
                    .append(a.stale).append(':').append(a.activeAt);
        }
        return sb.toString();
    }

    public String nameOf(String pkg) {
        if (pkg == null) {
            return "—";
        }
        for (App a : apps) {
            if (a.pkg.equals(pkg)) {
                return a.name;
            }
        }
        AppDefs.AppDef def = AppDefs.byPackage(pkg);
        return def == null ? pkg : def.name;
    }

    public boolean isLoaded() {
        return loaded;
    }

    // ---------------------------------------------------------- 概览统计

    public int enabledAppCount() {
        int n = 0;
        for (App a : apps) {
            if (a.enabled) {
                n++;
            }
        }
        return n;
    }

    public int keptTabCount() {
        int n = 0;
        for (App a : apps) {
            if (a.enabled) {
                n += a.keptCount();
            }
        }
        return n;
    }

    public int activeFeatureCount() {
        int n = 0;
        for (App a : apps) {
            if (a.enabled) {
                n += a.featureOnCount();
            }
        }
        return n;
    }

    public int totalTabCount() {
        int n = 0;
        for (App a : apps) {
            n += a.tabs.size();
        }
        return n;
    }
}
