package com.pureride.hook;

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import com.pureride.core.AppDefs;
import com.pureride.core.Prefs;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedHelpers;

/**
 * 台铃智能（com.tailg.run.intelligence 3.6.3）精简逻辑。
 *
 * 事实依据（3.6.3 解包，T1）：
 *  - 主界面 activity_home_tl.xml 中 RadioGroup rgNav 含 6 个 RadioButton：
 *      rb_circle 圈子 / rb_shop 商城 / rb_control 爱车 /
 *      rb_control_un 爱车(未连车) / rb_service 服务 / rb_mine 我的
 *  - 开屏：com.tailg.run.intelligence.model.splash.activity.SplashActivity
 *      布局 activity_splash：iv_logo、bottom、tv_jump；倒计时 runnable4 延迟 6 秒，
 *      tv_jump 点击直接进首页
 *  - 车辆详情：model.control_evbike_info.activity.EVBikeInfoActivity
 *      布局 activity_evbike_info：TabLayout tl_tab（基本信息 / 保险信息 / 数据消耗）
 *  - 未加固，业务类可正常反射。
 */
public final class TailgHook implements AppHooker {

    static final String TAG = "PureRide-Tailg";
    static final String PKG = "com.tailg.run.intelligence";

    private static final String SPLASH_SUFFIX = "model.splash.activity.SplashActivity";

    /** 开屏页广告控件 id。 */
    private static final String[] SPLASH_AD_IDS = {
            "iv_logo", "bottom", "tv_jump",
    };

    /** 车辆详情页标签（TabLayout 标签文本，按顺序）。 */
    private static final String[] DETAIL_TABS = {
            "基本信息", "保险信息", "数据消耗",
    };
    private static final String DETAIL_KEEP = "基本信息";

    private static boolean sHooked = false;

    @Override
    public String pkg() {
        return PKG;
    }

    @Override
    public String tag() {
        return TAG;
    }

    @Override
    public AppDefs.AppDef app() {
        return AppDefs.TAILG;
    }

    @Override
    public void onApplication(Activity a, View decor, boolean firstScan, Map<String, String> cfg) {
        if (a == null || decor == null || !PKG.equals(a.getPackageName())) {
            return;
        }
        if (!Prefs.getBool(cfg, AppDefs.TAILG.enableKey, true)) {
            return;
        }
        final String cn = a.getClass().getName();

        // 1) 开屏广告：隐藏广告视图，并尝试自动跳过 6 秒倒计时
        if (cn.endsWith(SPLASH_SUFFIX) && Prefs.getBool(cfg, Prefs.KEY_TAILG_ADS, true)) {
            for (String id : SPLASH_AD_IDS) {
                HookUtil.hideByName(decor, id, TAG);
            }
            skipSplash(a, decor);
        }

        // 2) 底部栏目（RadioButton）
        slimTabs(decor, cfg);

        // 3) 车辆详情页 TabLayout 精简
        if (Prefs.getBool(cfg, Prefs.KEY_TAILG_DETAIL_TABS, false)
                && cn.endsWith("control_evbike_info.activity.EVBikeInfoActivity")) {
            slimDetailTabs(decor);
        }
    }

    @Override
    public boolean shouldFinish(Activity a, Map<String, String> cfg) {
        return false;
    }

    // ------------------------------------------------------------ 底栏

    private static void slimTabs(View decor, Map<String, String> cfg) {
        final Set<String> keep = keptTabs(cfg);
        boolean changed = false;
        for (View v : HookUtil.walk(decor)) {
            if (!(v instanceof RadioButton)) {
                continue;
            }
            String id = HookUtil.idName(v);
            if (id == null || !isKnownTab(id)) {
                continue;
            }
            if (keep.contains(id)) {
                if (v.getVisibility() != View.VISIBLE) {
                    v.setVisibility(View.VISIBLE);
                }
                if (!v.isEnabled()) {
                    v.setEnabled(true);
                }
                reweight(v, true);
            } else {
                if (v.getVisibility() != View.GONE) {
                    v.setVisibility(View.GONE);
                    HookUtil.report(TAG, "tab", label(id) + " 底栏入口");
                }
                if (v.isEnabled()) {
                    v.setEnabled(false);
                }
                reweight(v, false);
                changed = true;
            }
        }
        if (changed) {
            decor.requestLayout();
        }
    }

    private static void reweight(View v, boolean keep) {
        android.view.ViewGroup.LayoutParams lp = v.getLayoutParams();
        if (lp instanceof android.widget.LinearLayout.LayoutParams) {
            android.widget.LinearLayout.LayoutParams llp =
                    (android.widget.LinearLayout.LayoutParams) lp;
            if (keep) {
                llp.weight = 1f;
                llp.width = 0;
            } else {
                llp.weight = 0f;
                llp.width = 0;
                llp.height = 0;
            }
            v.setLayoutParams(llp);
        }
    }

    private static boolean isKnownTab(String id) {
        for (AppDefs.TabDef t : AppDefs.TAILG.tabs) {
            if (t.id.equals(id)) {
                return true;
            }
        }
        return false;
    }

    private static String label(String id) {
        for (AppDefs.TabDef t : AppDefs.TAILG.tabs) {
            if (t.id.equals(id)) {
                return t.label;
            }
        }
        return id;
    }

    private static Set<String> keptTabs(Map<String, String> cfg) {
        String csv = Prefs.getString(cfg, AppDefs.TAILG.tabsKey,
                AppDefs.TAILG.defaultTabsCsv());
        Set<String> out = new HashSet<>();
        for (String s : csv.split(",")) {
            String t = s.trim();
            if (t.length() > 0) {
                out.add(t);
            }
        }
        // 兜底：爱车承载控车入口，任何情况下都不允许被隐掉
        out.add("rb_control");
        return out;
    }

    // ------------------------------------------------------------ 车辆详情 TabLayout

    /**
     * 车辆详情页 TabLayout 精简（全部走反射，不静态依赖 material 组件，
     * 避免目标进程类加载失败导致 hook 失效）。
     */
    private static void slimDetailTabs(View decor) {
        try {
            Object tl = null;
            for (View v : HookUtil.walk(decor)) {
                if ("com.google.android.material.tabs.TabLayout".equals(v.getClass().getName())) {
                    tl = v;
                    break;
                }
            }
            if (tl == null) {
                return;
            }
            Class<?> tlCls = tl.getClass();
            int count = ((Integer) tlCls.getMethod("getTabCount").invoke(tl)).intValue();
            if (count <= 1) {
                return;
            }
            // 记录保留项，销毁后重建标签列表（避免 removeTab + 自定义 Tab 的索引错乱）
            int keepIdx = -1;
            for (int i = 0; i < count; i++) {
                Object tab = tlCls.getMethod("getTabAt", int.class).invoke(tl, i);
                if (tab == null) {
                    continue;
                }
                Object text = tab.getClass().getMethod("getText").invoke(tab);
                String label = text == null ? "" : text.toString().trim();
                if (DETAIL_KEEP.equals(label)) {
                    keepIdx = i;
                    continue;
                }
                if (isDetailTab(label)) {
                    HookUtil.report(TAG, "detail-tab", "详情页标签 " + label);
                }
            }
            if (keepIdx < 0) {
                return;
            }
            // 重建前记录另一个 ViewPager 的适配器不受影响：只移除 Tab，不触碰内容
            for (int i = count - 1; i >= 0; i--) {
                if (i == keepIdx) {
                    continue;
                }
                Object tab = tlCls.getMethod("getTabAt", int.class).invoke(tl, i);
                if (tab == null) {
                    continue;
                }
                tlCls.getMethod("removeTabAt", int.class).invoke(tl, i);
            }
            Object keepTab = tlCls.getMethod("getTabAt", int.class).invoke(tl, 0);
            if (keepTab != null) {
                keepTab.getClass().getMethod("select").invoke(keepTab);
            }
        } catch (Throwable t) {
            HookUtil.log(TAG, "detail tabs err: " + t);
        }
    }

    private static boolean isDetailTab(String label) {
        for (String t : DETAIL_TABS) {
            if (t.equals(label)) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------ 可见性守卫

    /**
     * RadioButton.setVisibility(VISIBLE) 时，如果该 tab 不在保留名单里，
     * 直接改成 GONE。防止 App 在数据刷新后重新把隐藏的 tab 显示出来。
     */
    public static void installGuards(ClassLoader cl) {
        if (sHooked) {
            return;
        }
        sHooked = true;
        try {
            XposedHelpers.findAndHookMethod(android.view.View.class, "setVisibility",
                    int.class, new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            try {
                                if (!(param.args[0] instanceof Integer)) {
                                    return;
                                }
                                if (((Integer) param.args[0]).intValue() != View.VISIBLE) {
                                    return;
                                }
                                Object o = param.thisObject;
                                if (!(o instanceof RadioButton)) {
                                    return;
                                }
                                View v = (View) o;
                                if (!PKG.equals(v.getContext().getPackageName())) {
                                    return;
                                }
                                String id = HookUtil.idName(v);
                                if (id == null || !isKnownTab(id)) {
                                    return;
                                }
                                Map<String, String> now = Prefs.loadConfig();
                                if (!Prefs.getBool(now, AppDefs.TAILG.enableKey, true)) {
                                    return;
                                }
                                if (keptTabs(now).contains(id)) {
                                    return;
                                }
                                param.args[0] = View.GONE;
                            } catch (Throwable ignored) {
                            }
                        }
                    });
            HookUtil.log(TAG, "栏目可见性守卫已安装");
        } catch (Throwable t) {
            HookUtil.log(TAG, "栏目可见性守卫安装失败: " + t);
        }
    }

    /** 兼容旧调用：统一入口。 */
    public static void installGuards() {
        installGuards(null);
    }

    /** 让开屏页跳过 6 秒倒计时：直接触发 tv_jump 点击。 */
    private static void skipSplash(final Activity a, final View decor) {
        try {
            final View jump = decor.findViewById(HookUtil.idOf(a, "tv_jump"));
            if (jump != null && jump.getVisibility() == View.VISIBLE) {
                jump.performClick();
                HookUtil.report(TAG, "ad", "开屏倒计时跳过");
            }
        } catch (Throwable ignored) {
        }
    }
}
