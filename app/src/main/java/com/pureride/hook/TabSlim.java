package com.pureride.hook;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.LinearLayout;

import com.pureride.core.AppDefs;
import com.pureride.core.Prefs;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;

/**
 * 底栏栏目精简（九号出行 / 小牛电动共用）。
 *
 * 三条硬规则：
 *  1. 配置没拿到就什么都不做 —— 绝不按默认值把栏目藏掉一半。
 *     （以前的实现读不到配置就回退默认值，表现是底栏死死停在默认两项，
 *       界面上怎么调都没反应，看起来像「开关失效」。）
 *  2. 不写死任何「必须保留」的栏目 —— 每个开关真的控制一个栏目。
 *  3. 隐藏前记录原始布局参数，重新打开时按原值还原。
 */
public final class TabSlim {

    private TabSlim() {
    }

    /** 被我们改过的条目 -> 原始布局参数。 */
    private static final Map<View, Snapshot> ORIG =
            Collections.synchronizedMap(new WeakHashMap<View, Snapshot>());

    /** 包名 -> (资源 id -> 栏目 id 名)。 */
    private static final Map<String, Map<Integer, String>> IDS = new HashMap<>();

    private static final Set<String> LOGGED =
            Collections.synchronizedSet(new HashSet<String>());

    private static final class Snapshot {
        final int width;
        final int height;
        final float weight;
        final boolean enabled;

        Snapshot(int width, int height, float weight, boolean enabled) {
            this.width = width;
            this.height = height;
            this.weight = weight;
            this.enabled = enabled;
        }
    }

    // ------------------------------------------------------------ 配置

    public static Set<String> kept(Map<String, String> cfg, AppDefs.AppDef app) {
        Set<String> out = csv(Prefs.getString(cfg, app.tabsKey, app.defaultTabsCsv()));
        if (out.isEmpty()) {
            out = csv(app.defaultTabsCsv());
        }
        return out;
    }

    private static Set<String> csv(String s) {
        Set<String> out = new LinkedHashSet<String>();
        if (s == null) {
            return out;
        }
        for (String p : s.split(",")) {
            if (p.trim().length() > 0) {
                out.add(p.trim());
            }
        }
        return out;
    }

    // ------------------------------------------------------------ 主流程

    /** 把配置应用到当前界面的底栏。幂等：可以每次布局都调用。 */
    public static void apply(View decor, AppDefs.AppDef app, String tag,
                             Map<String, String> cfg) {
        if (decor == null || app == null) {
            return;
        }
        // 还没拿到真实配置：保持应用原样，不猜
        if (!Prefs.isKnown()) {
            return;
        }
        Map<Integer, String> ids = ids(decor.getContext(), app);
        if (ids.isEmpty()) {
            return;
        }
        Set<String> keep = kept(cfg, app);

        ViewGroup bar = findBar(decor);
        Map<String, View> items = new LinkedHashMap<String, View>();
        if (bar != null) {
            collect(bar, ids, items);
        }
        if (items.isEmpty()) {
            collect(decor, ids, items);
        }
        if (items.isEmpty()) {
            if (LOGGED.add(app.pkg + "|" + decor.getClass().getName())) {
                HookUtil.log(tag, "未找到底栏栏目，视图树中无 "
                        + app.tabs.size() + " 个已知 id 中的任何一个");
            }
            return;
        }

        boolean changed = false;
        for (Map.Entry<String, View> e : items.entrySet()) {
            String name = e.getKey();
            View host = hostOf(e.getValue(), bar);
            if (keep.contains(name)) {
                if (show(host)) {
                    changed = true;
                }
            } else {
                if (hide(host)) {
                    changed = true;
                    HookUtil.report(tag, "tab", label(app, name) + " 底栏入口");
                }
            }
        }
        if (changed) {
            if (bar != null) {
                bar.requestLayout();
            } else {
                decor.requestLayout();
            }
        }
    }

    private static ViewGroup findBar(View root) {
        for (View v : HookUtil.walk(root)) {
            if (v instanceof ViewGroup
                    && v.getClass().getName().endsWith("BottomBarLayout")) {
                return (ViewGroup) v;
            }
        }
        return null;
    }

    private static void collect(View root, Map<Integer, String> ids, Map<String, View> out) {
        for (View v : HookUtil.walk(root)) {
            String name = ids.get(v.getId());
            if (name == null || out.containsKey(name)) {
                continue;
            }
            out.put(name, v);
        }
    }

    private static View hostOf(View v, ViewGroup bar) {
        if (bar != null) {
            View cur = v;
            ViewParent p = cur.getParent();
            int guard = 0;
            while (p instanceof View && guard++ < 16) {
                if (p == bar) {
                    return cur;
                }
                cur = (View) p;
                p = cur.getParent();
            }
        }
        View cur = v;
        ViewParent p = cur.getParent();
        int guard = 0;
        while (p instanceof View && guard++ < 6) {
            View pv = (View) p;
            if (pv.isClickable()) {
                return pv;
            }
            cur = pv;
            p = pv.getParent();
        }
        return v;
    }

    // ------------------------------------------------------------ 藏 / 显

    private static void snapshot(View v) {
        if (ORIG.containsKey(v)) {
            return;
        }
        ViewGroup.LayoutParams lp = v.getLayoutParams();
        int w = lp == null ? -1 : lp.width;
        int h = lp == null ? -1 : lp.height;
        float weight = lp instanceof LinearLayout.LayoutParams
                ? ((LinearLayout.LayoutParams) lp).weight : -1f;
        ORIG.put(v, new Snapshot(w, h, weight, v.isEnabled()));
    }

    private static boolean hide(View v) {
        if (v == null) {
            return false;
        }
        snapshot(v);
        boolean changed = false;
        ViewGroup.LayoutParams lp = v.getLayoutParams();
        if (lp != null) {
            boolean mod = false;
            if (lp instanceof LinearLayout.LayoutParams) {
                LinearLayout.LayoutParams l = (LinearLayout.LayoutParams) lp;
                if (l.weight != 0f) {
                    l.weight = 0f;
                    mod = true;
                }
            }
            if (lp.width != 0 || lp.height != 0) {
                lp.width = 0;
                lp.height = 0;
                mod = true;
            }
            if (mod) {
                v.setLayoutParams(lp);
                changed = true;
            }
        }
        if (v.getVisibility() != View.GONE) {
            v.setVisibility(View.GONE);
            changed = true;
        }
        if (v.isEnabled()) {
            v.setEnabled(false);
            changed = true;
        }
        return changed;
    }

    private static boolean show(View v) {
        if (v == null) {
            return false;
        }
        boolean changed = false;
        Snapshot s = ORIG.get(v);
        if (s != null) {
            ViewGroup.LayoutParams lp = v.getLayoutParams();
            if (lp != null) {
                boolean mod = false;
                if (lp instanceof LinearLayout.LayoutParams && s.weight >= 0f
                        && ((LinearLayout.LayoutParams) lp).weight != s.weight) {
                    ((LinearLayout.LayoutParams) lp).weight = s.weight;
                    mod = true;
                }
                if (s.width >= 0 && lp.width != s.width) {
                    lp.width = s.width;
                    mod = true;
                }
                if (s.height >= 0 && lp.height != s.height) {
                    lp.height = s.height;
                    mod = true;
                }
                if (mod) {
                    v.setLayoutParams(lp);
                    changed = true;
                }
            }
            if (s.enabled && !v.isEnabled()) {
                v.setEnabled(true);
                changed = true;
            }
        }
        if (v.getVisibility() != View.VISIBLE) {
            v.setVisibility(View.VISIBLE);
            changed = true;
        }
        return changed;
    }

    // ------------------------------------------------------------ 可见性守卫

    /**
     * 拦住目标应用主动把已关掉的栏目重新显示出来。
     * 配置没拿到时一律放行 —— 不知道用户的设置就不要干预。
     */
    public static void installVisibilityGuard(ClassLoader cl, final AppDefs.AppDef app,
                                              final String tag) {
        if (app == null) {
            return;
        }
        try {
            XposedBridge.hookAllMethods(View.class, "setVisibility", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    try {
                        Object a0 = param.args != null && param.args.length > 0
                                ? param.args[0] : null;
                        if (!(a0 instanceof Integer)
                                || ((Integer) a0).intValue() != View.VISIBLE) {
                            return;
                        }
                        Object self = param.thisObject;
                        if (!(self instanceof View)) {
                            return;
                        }
                        View v = (View) self;
                        int vid = v.getId();
                        if (vid == View.NO_ID) {
                            return;
                        }
                        Map<Integer, String> map = ids(v.getContext(), app);
                        String name = map.get(vid);
                        if (name == null) {
                            return;
                        }
                        if (!Prefs.isKnown()) {
                            return;
                        }
                        Map<String, String> cfg = Prefs.loadConfig();
                        if (!Prefs.getBool(cfg, app.enableKey, true)) {
                            return;
                        }
                        if (kept(cfg, app).contains(name)) {
                            return;
                        }
                        param.args[0] = View.GONE;
                    } catch (Throwable ignored) {
                    }
                }
            });
            HookUtil.log(tag, "栏目可见性守卫已安装");
        } catch (Throwable t) {
            HookUtil.log(tag, "栏目可见性守卫安装失败: " + t);
        }
    }

    // ------------------------------------------------------------ 工具

    private static Map<Integer, String> ids(Context ctx, AppDefs.AppDef app) {
        Map<Integer, String> m = IDS.get(app.pkg);
        if (m != null && !m.isEmpty()) {
            return m;
        }
        m = new LinkedHashMap<Integer, String>();
        try {
            android.content.res.Resources r = ctx.getResources();
            for (AppDefs.TabDef t : app.tabs) {
                int id = r.getIdentifier(t.id, "id", app.pkg);
                if (id != 0) {
                    m.put(id, t.id);
                }
            }
        } catch (Throwable ignored) {
        }
        if (!m.isEmpty()) {
            IDS.put(app.pkg, m);
        }
        return m;
    }

    private static String label(AppDefs.AppDef app, String id) {
        for (AppDefs.TabDef t : app.tabs) {
            if (t.id.equals(id)) {
                return t.label;
            }
        }
        return id;
    }
}
