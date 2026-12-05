package com.pureride.hook;

import android.app.Activity;
import android.app.Application;
import android.app.Dialog;
import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import com.pureride.core.AppDefs;
import com.pureride.core.Prefs;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

/**
 * 小牛电动（com.niu.cloud）精简逻辑。
 *
 * 事实依据（5.20.8 解包，来自原 niu-lite 模块）：
 *  - 底栏 layout/activity_main_new.xml 的 BottomBarLayout 含四个 BottomBarTextView：
 *      main_buttom_state 车况 / main_buttom_bbs 社区 / main_buttom_mall 牛市 / main_buttom_my_info 我的
 *  - 开屏：com.niu.cloud.launch.WelComeActivity，广告控件 adsImgView / skipAdsBtn
 *  - 首页弹窗：main_story_dialog、main_treasure_luck_dialog、
 *              main_treasure_surprise_dialog、main_image_dialog
 *  - 社区 banner：bbsGroupHomeAdsBanner*
 *  - 无第三方广告 SDK，广告全走自家接口，只能运行时拦截。
 */
public final class NiuHook implements AppHooker {

    static final String TAG = "PureRide-Niu";
    static final String PKG = "com.niu.cloud";

    /** 广告控件 id。 */
    private static final String[] AD_VIEW_IDS = {
            "adsImgView", "skipAdsBtn",
            "bbsGroupHomeAdsBanner", "bbsGroupHomeAdsBannerLayout", "bbsGroupHomeAdsContainer",
            "giftTreasureIv", "storyImage", "main_image_dialog_thumb",
    };

    /** 弹窗类名特征。 */
    private static final String[] DIALOG_HINTS = {
            "StoryDialog", "TreasureDialog", "MainImageDialog",
            "AdDialog", "AdvertDialog", "PopupDialog", "ActiveDialog",
    };

    private static boolean sDialogHooked = false;

    @Override
    public String pkg() {
        return PKG;
    }

    @Override
    public String tag() {
        return TAG;
    }

    @Override
    public void onApplication(Activity a, View decor, boolean firstScan, Map<String, String> cfg) {
        // 注意：这里的处理必须幂等，且每次都执行。
        // 小牛退出重进时 Activity 可能是复用的实例，视图树会被重新填充，
        // 依赖 firstScan 只在第一次处理会导致「重进后失效」。
        if (a == null || decor == null || !PKG.equals(a.getPackageName())) {
            return;
        }
        if (!Prefs.getBool(cfg, AppDefs.NIU.enableKey, true)) {
            return;
        }

        boolean adsOn = Prefs.getBool(cfg, Prefs.KEY_NIU_ADS, true);

        // 1) 底栏
        ViewGroup bar = findBottomBar(decor);
        if (bar != null) {
            slimBottomBar(bar, cfg);
        } else if (sDiag < 4 && a.getClass().getName().contains("Main")) {
            sDiag++;
            HookUtil.log(TAG, "诊断: " + a.getClass().getSimpleName()
                    + " 未找到 BottomBarLayout，视图树=" + dumpIds(decor));
        }

        // 2) 广告控件：每次布局变化都重新清理一遍。
        //    广告是异步插入的，只在 onResume 扫一次会漏掉后到的控件，
        //    表现为「有时生效有时不生效」。
        if (adsOn) {
            for (String name : AD_VIEW_IDS) {
                HookUtil.hideByName(decor, name, TAG);
            }
        }
    }

    @Override
    public boolean shouldFinish(final Activity a, Map<String, String> cfg) {
        final String cn = a.getClass().getName();
        boolean adsOn = Prefs.getBool(cfg, Prefs.KEY_NIU_ADS, true);
        if (!adsOn) {
            return false;
        }
        if (!cn.contains("WelComeActivity") && !cn.contains("WelcomeActivity")) {
            return false;
        }
        // 开屏页广告是异步加载的：onResume 时往往还没有广告控件，
        // 所以不能只看当下一眼，要在开屏页存活期间持续清理。
        final android.os.Handler h = new android.os.Handler(android.os.Looper.getMainLooper());
        final int[] round = {0};
        h.post(new Runnable() {
            @Override
            public void run() {
                try {
                    if (a.isFinishing()) {
                        return;
                    }
                    View decor = HookUtil.decor(a);
                    if (decor != null) {
                        for (String name : AD_VIEW_IDS) {
                            HookUtil.hideByName(decor, name, TAG);
                        }
                    }
                    // 开屏页最多盯 5 秒（20 × 250ms），之后不再干预，
                    // 避免广告接口慢时把正常启动流程一起拖住。
                    if (++round[0] < 20) {
                        h.postDelayed(this, 250);
                    }
                } catch (Throwable ignored) {
                }
            }
        });
        return false;
    }

    /**
     * 弹窗拦截：
     * 不依赖界面扫描，而是在 Dialog.show 时判断类名与内部控件，
     * 命中推广特征就直接不显示。
     */
    public static void installDialogHook(ClassLoader cl) {
        if (sDialogHooked) {
            return;
        }
        sDialogHooked = true;
        try {
            // 用 findAndHookMethod（签名稳定）；hookAllMethods 的返回类型在不同
            // LSPosed 版本间存在差异，容易触发 NoSuchMethodError。
            XposedBridge.hookAllMethods(XposedHelpers.findClass("android.app.Dialog", cl), "show", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    try {
                        Map<String, String> now = Prefs.loadConfig();
                        if (!Prefs.getBool(now, AppDefs.NIU.enableKey, true)) {
                            return;
                        }
                        if (!Prefs.getBool(now, Prefs.KEY_NIU_DIALOG, true)) {
                            return;
                        }
                        Dialog d = (Dialog) param.thisObject;
                        if (d == null) {
                            return;
                        }
                        String cn = d.getClass().getName();
                        boolean hit = false;
                        for (String hint : DIALOG_HINTS) {
                            if (cn.contains(hint)) {
                                hit = true;
                                break;
                            }
                        }
                        if (!hit) {
                            Context c = d.getContext();
                            if (c != null) {
                                View root = d.getWindow() == null
                                        ? null : d.getWindow().getDecorView();
                                if (root != null) {
                                    for (String name : AD_VIEW_IDS) {
                                        int vid = HookUtil.idOf(c, name);
                                        if (vid != 0 && root.findViewById(vid) != null) {
                                            hit = true;
                                            break;
                                        }
                                    }
                                }
                            }
                        }
                        if (hit) {
                            // 不拦截 show()：直接 setResult 会让 Dialog 状态错乱，
                            // 部分机型上后续所有弹窗都起不来。改为显示后立刻关闭。
                            final Dialog fd = d;
                            HookUtil.report(TAG, "dialog", "推广弹窗 " + cn);
                            try {
                                fd.setOnShowListener(new android.content.DialogInterface.OnShowListener() {
                                    @Override
                                    public void onShow(android.content.DialogInterface dialog) {
                                        try {
                                            fd.dismiss();
                                        } catch (Throwable ignored) {
                                        }
                                    }
                                });
                            } catch (Throwable ignored) {
                            }
                        }
                    } catch (Throwable t) {
                        HookUtil.log(TAG, "dialog hook err: " + t);
                    }
                }
            });
            HookUtil.log(TAG, "Dialog.show hook installed");

            // 兜底 1：PopupWindow 形式的运营弹层
            try {
                XposedBridge.hookAllMethods(android.widget.PopupWindow.class, "showAtLocation",
                        new XC_MethodHook() {
                            @Override
                            protected void afterHookedMethod(MethodHookParam param) {
                                try {
                                    Object pw = param.thisObject;
                                    if (!(pw instanceof android.widget.PopupWindow)) {
                                        return;
                                    }
                                    java.lang.reflect.Method gm =
                                            android.widget.PopupWindow.class.getMethod("getContentView");
                                    Object cv = gm.invoke(pw);
                                    if (!(cv instanceof View)) {
                                        return;
                                    }
                                    View root = (View) cv;
                                    Map<String, String> now = Prefs.loadConfig();
                                    if (!Prefs.getBool(now, Prefs.KEY_NIU_DIALOG, true)) {
                                        return;
                                    }
                                    for (String name : AD_VIEW_IDS) {
                                        String n = HookUtil.idName(root);
                                        if (name.equals(n)) {
                                            ((android.widget.PopupWindow) pw).dismiss();
                                            HookUtil.report(TAG, "popup", "运营浮层 " + name);
                                            return;
                                        }
                                    }
                                } catch (Throwable ignored) {
                                }
                            }
                        });
                HookUtil.log(TAG, "PopupWindow hook installed");
            } catch (Throwable t) {
                HookUtil.log(TAG, "PopupWindow hook skip: " + t);
            }

            // 兜底 2：每次 Activity.onCreate 后按 id 精确清理（原版验证过的方式）
            XposedBridge.hookAllMethods(XposedHelpers.findClass("android.app.Activity", cl), "onCreate", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    try {
                        Object o = param.thisObject;
                        if (!(o instanceof Activity)) {
                            return;
                        }
                        Activity act = (Activity) o;
                        if (!PKG.equals(act.getPackageName())) {
                            return;
                        }
                        Map<String, String> now = Prefs.loadConfig();
                        if (!Prefs.getBool(now, AppDefs.NIU.enableKey, true)) {
                            return;
                        }
                        if (!Prefs.getBool(now, Prefs.KEY_NIU_ADS, true)) {
                            return;
                        }
                        View root = HookUtil.decor(act);
                        if (root == null) {
                            return;
                        }
                        stripByResId(act, root);
                    } catch (Throwable ignored) {
                    }
                }
            });

            // 兜底 3：布局 inflate 出来就立刻清理，覆盖异步插入的广告视图
            XposedBridge.hookAllMethods(XposedHelpers.findClass("android.view.LayoutInflater", cl), "inflate", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    try {
                        Object res = param.getResult();
                        if (!(res instanceof View)) {
                            return;
                        }
                        View root = (View) res;
                        Context c = root.getContext();
                        if (c == null || !PKG.equals(c.getPackageName())) {
                            return;
                        }
                        Map<String, String> now = Prefs.loadConfig();
                        if (!Prefs.getBool(now, Prefs.KEY_NIU_ADS, true)) {
                            return;
                        }
                        for (String name : AD_VIEW_IDS) {
                            int vid = HookUtil.idOf(c, name);
                            if (vid == 0) {
                                continue;
                            }
                            View t = root.findViewById(vid);
                            if (t != null && t.getVisibility() != View.GONE) {
                                t.setVisibility(View.GONE);
                                HookUtil.report(TAG, "ad", name);
                            }
                        }
                    } catch (Throwable ignored) {
                    }
                }
            });
            HookUtil.log(TAG, "inflate + onCreate ad hooks installed");

            // 兜底 4：BottomBarTextView 的 setVisibility 强制 GONE。
            // 小牛主界面会在数据加载完成后重新 setVisibility(VISIBLE)，
            // 只在布局回调里改会被覆盖，必须在 setter 层拦住。
            try {
                Class<?> bbCls = XposedHelpers.findClass(
                        "com.niu.cloud.main.bottombar.BottomBarTextView", cl);
                XposedBridge.hookAllMethods(bbCls, "setVisibility", new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        try {
                            Object arg = param.args[0];
                            if (!(arg instanceof Integer) || (Integer) arg != View.VISIBLE) {
                                return;
                            }
                            View v = (View) param.thisObject;
                            String id = HookUtil.idName(v);
                            if (id == null) {
                                return;
                            }
                            Map<String, String> now = Prefs.loadConfig();
                            if (!Prefs.getBool(now, AppDefs.NIU.enableKey, true)) {
                                return;
                            }
                            if (keptTabs(now).contains(id)) {
                                return;
                            }
                            // 目标 tab 不允许重新显示
                            param.args[0] = View.GONE;
                        } catch (Throwable ignored) {
                        }
                    }
                });
                HookUtil.log(TAG, "BottomBarTextView.setVisibility guard installed");

                // 兜底 5：隐藏的 tab 若被点击，吞掉事件
                Class<?> barCls = XposedHelpers.findClass(
                        "com.niu.cloud.main.bottombar.BottomBarLayout", cl);
                for (java.lang.reflect.Method m : barCls.getDeclaredMethods()) {
                    if (m.getParameterTypes().length != 1
                            || m.getParameterTypes()[0] != View.class) {
                        continue;
                    }
                    XposedBridge.hookMethod(m, new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            try {
                                View v = (View) param.args[0];
                                if (v != null && v.getVisibility() == View.GONE) {
                                    param.setResult(null);
                                }
                            } catch (Throwable ignored) {
                            }
                        }
                    });
                }
                HookUtil.log(TAG, "BottomBarLayout click guard installed");
            } catch (Throwable t) {
                HookUtil.log(TAG, "BottomBarTextView guard skip: " + t);
            }
        } catch (Throwable t) {
            HookUtil.log(TAG, "Dialog.show hook failed: " + t);
        }
    }

    private static int sDiag = 0;

    /** dump 视图树里的 id 名 + 类名，用于定位底栏容器。 */
    private static String dumpIds(View root) {
        StringBuilder sb = new StringBuilder();
        int n = 0;
        for (View v : HookUtil.walk(root)) {
            String id = HookUtil.idName(v);
            String cls = v.getClass().getSimpleName();
            if (sb.length() > 1800 || n > 90) {
                break;
            }
            if (sb.length() > 0) {
                sb.append(',');
            }
            sb.append(id == null ? cls : id);
            n++;
        }
        return sb.length() == 0 ? "(空)" : sb.toString();
    }

    /** 当前配置下要保留的 tab 集合。 */
    private static Set<String> keptTabs(Map<String, String> cfg) {
        Set<String> keep = new HashSet<>();
        String csv = Prefs.getString(cfg, AppDefs.NIU.tabsKey, AppDefs.NIU.defaultTabsCsv());
        for (String s : csv.split(",")) {
            if (s.trim().length() > 0) {
                keep.add(s.trim());
            }
        }
        // 车况与我的永远保留
        keep.add("main_buttom_state");
        keep.add("main_buttom_my_info");
        return keep;
    }

    /** 按资源名精确隐藏广告控件（原版 niu-lite 验证过的方式）。 */
    private static void stripByResId(Activity act, View root) {
        for (String name : AD_VIEW_IDS) {
            int vid = HookUtil.idOf(act, name);
            if (vid == 0) {
                continue;
            }
            View v = root.findViewById(vid);
            if (v != null && v.getVisibility() != View.GONE) {
                v.setVisibility(View.GONE);
                ViewGroup.LayoutParams lp = v.getLayoutParams();
                if (lp != null) {
                    lp.height = 0;
                    v.setLayoutParams(lp);
                }
                HookUtil.report(TAG, "ad", name);
            }
        }
    }

    // ------------------------------------------------------------ 底栏

    private static ViewGroup findBottomBar(View root) {
        for (View v : HookUtil.walk(root)) {
            if (v instanceof ViewGroup
                    && v.getClass().getName().endsWith("BottomBarLayout")) {
                return (ViewGroup) v;
            }
        }
        return null;
    }

    private static void slimBottomBar(ViewGroup bar, Map<String, String> cfg) {
        Set<String> keep = keptTabs(cfg);

        for (int i = 0; i < bar.getChildCount(); i++) {
            View c = bar.getChildAt(i);
            String id = HookUtil.idName(c);
            if (id == null || !isKnownTab(id)) {
                continue;
            }
            if (keep.contains(id)) {
                if (c.getVisibility() != View.VISIBLE) {
                    c.setVisibility(View.VISIBLE);
                }
                reweight(c);
            } else {
                if (c.getVisibility() != View.GONE) {
                    c.setVisibility(View.GONE);
                    HookUtil.report(TAG, "tab", label(id) + " 底栏入口");
                }
                c.setEnabled(false);
                // GONE 之外还要把尺寸清零：部分布局在 GONE 后仍按 minWidth 占位
                ViewGroup.LayoutParams lp = c.getLayoutParams();
                if (lp != null) {
                    if (lp instanceof android.widget.LinearLayout.LayoutParams) {
                        ((android.widget.LinearLayout.LayoutParams) lp).weight = 0f;
                    }
                    lp.width = 0;
                    lp.height = 0;
                    c.setLayoutParams(lp);
                }
            }
        }
        bar.requestLayout();
    }

    private static boolean isKnownTab(String id) {
        for (AppDefs.TabDef t : AppDefs.NIU.tabs) {
            if (t.id.equals(id)) {
                return true;
            }
        }
        return false;
    }

    private static String label(String id) {
        for (AppDefs.TabDef t : AppDefs.NIU.tabs) {
            if (t.id.equals(id)) {
                return t.label;
            }
        }
        return id;
    }

    private static void reweight(View v) {
        ViewGroup.LayoutParams lp = v.getLayoutParams();
        if (lp instanceof android.widget.LinearLayout.LayoutParams) {
            ((android.widget.LinearLayout.LayoutParams) lp).weight = 1f;
            v.setLayoutParams(lp);
        }
    }
}
