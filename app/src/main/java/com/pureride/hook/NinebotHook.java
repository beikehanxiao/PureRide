package com.pureride.hook;

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;

import com.pureride.core.AppDefs;
import com.pureride.core.Prefs;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedHelpers;

/**
 * 九号出行（cn.ninebot.ninebot）精简逻辑。
 *
 * 关键事实（6.10.14 实测）：
 *  - 应用是网易易盾加固，业务 dex 运行时解密，hook 必须延迟安装；
 *  - 主界面不走 Activity.setContentView(View)，底栏靠 ViewTreeObserver 全局监听捕捉；
 *  - 底栏布局 activity_main_bottom.xml，容器 BottomBarLayout，
 *    条目 id：device / moment / shop / service / mine。
 */
public final class NinebotHook implements AppHooker {

    static final String TAG = "PureRide-Ninebot";
    static final String PKG = "cn.ninebot.ninebot";

    private static final Set<String> REPORTED = new HashSet<>();

    /**
     * 纯引导遮罩（安全项）。
     *
     * 只处理「新手引导」这种一次性遮罩：它盖在设备页上方，
     * 不承载任何车辆信息，隐藏后不会影响功能展示。
     */
    private static final String[][] SAFE_IDS = {
            {"startGuideTipsView", "新手引导遮罩"},
            {"ivTipsbg", "引导提示背景"},
            {"btnNext", "引导「下一步」"},
            {"tvSkip", "引导「跳过」"},
            {"container_discover_hint", "发现页引导角标"},
            {"tv_discover_hint", "发现页引导文案"},
    };

    /** 运营页面（进入即关闭）。 */
    private static final String[] PAGE_PREFIX = {
            "cn.ninebot.moment.question.",
    };
    private static final String[] PAGE_SUFFIX = {
            ".mainshell.AdDisplayActivity",
            ".moment.tab.TabAdjustActivity",
            ".account.accountmanager.UserRightsCenterActivity",
    };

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
        if (a == null || decor == null || !PKG.equals(a.getPackageName())) {
            return;
        }
        if (!Prefs.getBool(cfg, AppDefs.NINEBOT.enableKey, true)) {
            return;
        }

        // 1) 底栏
        ViewGroup bar = findBottomBar(decor);
        if (bar != null) {
            slimBottomBar(bar, cfg);
        }

        // 2) 引导 / 红点
        if (Prefs.getBool(cfg, Prefs.KEY_NINEBOT_GUIDE, true)) {
            hideAll(decor, SAFE_IDS, "guide");
        }
    }

    @Override
    public boolean shouldFinish(Activity a, Map<String, String> cfg) {
        String name = a.getClass().getName();
        if (Prefs.getBool(cfg, Prefs.KEY_NINEBOT_PAGE, true)) {
            for (String pre : PAGE_PREFIX) {
                if (name.startsWith(pre)) {
                    HookUtil.report(TAG, "page", "问卷/话题推广页 " + name);
                    return true;
                }
            }
            String[] suffix = PAGE_SUFFIX;
            if (Prefs.getBool(cfg, Prefs.KEY_NINEBOT_ADS, true)) {
                // 广告页单独由 ad 开关控制
                if (name.endsWith(PAGE_SUFFIX[0])) {
                    HookUtil.report(TAG, "page", "启动广告页 " + name);
                    return true;
                }
                suffix = Arrays.copyOfRange(PAGE_SUFFIX, 1, PAGE_SUFFIX.length);
            }
            for (String suf : suffix) {
                if (name.endsWith(suf)) {
                    HookUtil.report(TAG, "page", "运营页 " + name);
                    return true;
                }
            }
        }
        return false;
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
        Set<String> keep = new HashSet<>();
        String csv = Prefs.getString(cfg, AppDefs.NINEBOT.tabsKey,
                AppDefs.NINEBOT.defaultTabsCsv());
        for (String s : csv.split(",")) {
            if (s.trim().length() > 0) {
                keep.add(s.trim());
            }
        }
        if (keep.isEmpty()) {
            keep.add("device");
            keep.add("mine");
        }
        // 兜底：设备与我的承载控车/账号入口，任何情况下都不允许被隐掉
        keep.add("device");
        keep.add("mine");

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
            } else if (c.getVisibility() != View.GONE) {
                c.setVisibility(View.GONE);
                HookUtil.report(TAG, "tab", tabLabel(id) + " 底栏入口");
            }
        }
        bar.requestLayout();
    }

    private static boolean isKnownTab(String id) {
        for (AppDefs.TabDef t : AppDefs.NINEBOT.tabs) {
            if (t.id.equals(id)) {
                return true;
            }
        }
        return false;
    }

    private static String tabLabel(String id) {
        for (AppDefs.TabDef t : AppDefs.NINEBOT.tabs) {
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
            lp.width = 0;
            v.setLayoutParams(lp);
        }
    }

    // ------------------------------------------------------------ 通用隐藏

    private static void hideAll(View root, String[][] rules, String kind) {
        for (View v : HookUtil.walk(root)) {
            String n = HookUtil.idName(v);
            if (n == null) {
                continue;
            }
            for (String[] r : rules) {
                if (!r[0].equals(n)) {
                    continue;
                }
                View target = HookUtil.cardHost(v);
                if (target.getVisibility() != View.GONE) {
                    target.setVisibility(View.GONE);
                    String key = kind + ":" + n;
                    if (REPORTED.add(key)) {
                        HookUtil.report(TAG, kind, r[1]);
                    }
                }
                break;
            }
        }
    }
}
