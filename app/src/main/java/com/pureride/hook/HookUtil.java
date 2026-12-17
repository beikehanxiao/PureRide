package com.pureride.hook;

import android.app.Activity;
import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import de.robv.android.xposed.XposedBridge;

/**
 * Hook 公共工具：日志、视图遍历、按 id 名解析、上报。
 *
 * 两个应用共用这一层，避免各自重复实现。
 */
public final class HookUtil {

    private static final Set<String> REPORTED = new HashSet<>();

    private HookUtil() {
    }

    public static void log(String tag, String msg) {
        try {
            XposedBridge.log(tag + ": " + msg);
        } catch (Throwable ignored) {
        }
    }

    /** 广度优先收集整棵视图树。 */
    public static List<View> walk(View root) {
        List<View> out = new ArrayList<>();
        if (root == null) {
            return out;
        }
        List<View> stack = new ArrayList<>();
        stack.add(root);
        int guard = 0;
        while (!stack.isEmpty() && guard++ < 30000) {
            View v = stack.remove(stack.size() - 1);
            if (v == null) {
                continue;
            }
            out.add(v);
            if (v instanceof ViewGroup) {
                ViewGroup g = (ViewGroup) v;
                for (int i = 0; i < g.getChildCount(); i++) {
                    View c = g.getChildAt(i);
                    if (c != null) {
                        stack.add(c);
                    }
                }
            }
        }
        return out;
    }

    /** 把 View 的 id 数字反查成资源名（类名混淆也不受影响）。 */
    public static String idName(View v) {
        try {
            int id = v.getId();
            if (id == View.NO_ID || id == 0) {
                return null;
            }
            return v.getResources().getResourceEntryName(id);
        } catch (Throwable t) {
            return null;
        }
    }

    /** 通过资源名拿 id 数字。 */
    public static int idOf(Context ctx, String name) {
        try {
            return ctx.getResources().getIdentifier(name, "id", ctx.getPackageName());
        } catch (Throwable t) {
            return 0;
        }
    }

    /** 按资源名隐藏控件（连同 0 高度处理，避免留白）。 */
    public static boolean hideByName(View root, String name, String tag) {
        final boolean[] hit = {false};
        for (View v : walk(root)) {
            String n = idName(v);
            if (name.equals(n) && v.getVisibility() != View.GONE) {
                v.setVisibility(View.GONE);
                hit[0] = true;
                report(tag, "hide", name);
            }
        }
        return hit[0];
    }

    /** 向上找卡片类容器，便于整块隐藏而不是只藏文字。 */
    public static View cardHost(View v) {
        ViewParent p = v.getParent();
        int guard = 0;
        while (p instanceof View && guard++ < 6) {
            View pv = (View) p;
            String id = idName(pv);
            if (id != null && (id.contains("card") || id.contains("Card")
                    || id.contains("tips") || id.contains("dialog")
                    || id.endsWith("Container") && id.toLowerCase().contains("card"))) {
                return pv;
            }
            p = pv.getParent();
        }
        return v;
    }

    /** 记录一条命中（去重后写日志与文件）。 */
    public static void report(String tag, String kind, String desc) {
        // 日志限流：同一条只记第一次，避免高频回调刷屏。
        // 但隐藏动作本身不受影响 —— 每次扫描都会重新执行。
        String key = tag + "|" + kind + "|" + desc;
        if (!REPORTED.add(key)) {
            return;
        }
        log(tag, "[" + kind + "] " + desc);
        try {
            com.pureride.core.Prefs.appendReport(tag, kind, desc);
        } catch (Throwable ignored) {
        }
        // module-side report: send this hit back to the module app (explicit broadcast, no root)
        try {
            com.pureride.util.ActivationMark.report(tag, kind, desc);
        } catch (Throwable ignored) {
        }
    }

    /** 当前 Activity 的 decorView。 */
    public static View decor(Activity a) {
        try {
            return a.getWindow() == null ? null : a.getWindow().getDecorView();
        } catch (Throwable t) {
            return null;
        }
    }
}
