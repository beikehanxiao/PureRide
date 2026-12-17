package com.pureride.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 支持的应用定义与功能开关。
 *
 * 扩展新应用只需：
 *   1) 在 APPS 里加一条 AppDef
 *   2) 在 HookRegistry 注册对应的 Hooker
 *   UI 与配置读写会自动跟着走，无需改动界面代码。
 */
public final class AppDefs {

    private AppDefs() {
    }

    /** 一个可精简的底部 tab。 */
    public static final class TabDef {
        public final String id;      // 资源 id 名
        public final String label;   // 展示名
        public final boolean keepByDefault;

        public TabDef(String id, String label, boolean keepByDefault) {
            this.id = id;
            this.label = label;
            this.keepByDefault = keepByDefault;
        }
    }

    /** 一个功能开关。 */
    public static final class FeatureDef {
        public final String key;          // 配置键
        public final String title;        // 标题
        public final String summary;      // 说明
        public final boolean defaultOn;

        public FeatureDef(String key, String title, String summary, boolean defaultOn) {
            this.key = key;
            this.title = title;
            this.summary = summary;
            this.defaultOn = defaultOn;
        }
    }

    /** 一个被支持的应用。 */
    public static final class AppDef {
        public final String pkg;
        public final String name;
        public final String enableKey;
        public final String tabsKey;
        public final List<TabDef> tabs;
        public final List<FeatureDef> features;
        public final int iconColor;

        public AppDef(String pkg, String name, String enableKey, String tabsKey,
                      List<TabDef> tabs, List<FeatureDef> features, int iconColor) {
            this.pkg = pkg;
            this.name = name;
            this.enableKey = enableKey;
            this.tabsKey = tabsKey;
            this.tabs = tabs;
            this.features = features;
            this.iconColor = iconColor;
        }

        /** 默认保留的 tab（逗号分隔）。 */
        public String defaultTabsCsv() {
            StringBuilder sb = new StringBuilder();
            for (TabDef t : tabs) {
                if (t.keepByDefault) {
                    if (sb.length() > 0) {
                        sb.append(',');
                    }
                    sb.append(t.id);
                }
            }
            return sb.toString();
        }
    }

    // ---------------------------------------------------------------- 九号出行

    public static final AppDef NINEBOT = new AppDef(
            "cn.ninebot.ninebot",
            "九号出行",
            Prefs.KEY_NINEBOT_ENABLE,
            Prefs.KEY_NINEBOT_TABS,
            Arrays.asList(
                    new TabDef("device", "设备", true),
                    new TabDef("moment", "发现", false),
                    new TabDef("shop", "商城", false),
                    new TabDef("service", "服务", false),
                    new TabDef("mine", "我的", true)
            ),
            Arrays.asList(
                    new FeatureDef(Prefs.KEY_NINEBOT_GUIDE,
                            "隐藏新手引导", "只处理引导遮罩与「发现」跳转角标", true),
                    new FeatureDef(Prefs.KEY_NINEBOT_PAGE,
                            "拦截运营页面", "问卷/话题推广、权益中心等页面直接跳过", true),
                    new FeatureDef(Prefs.KEY_NINEBOT_ADS,
                            "跳过开屏广告", "进入启动广告页后立即跳过", true)
            ),
            0xFF6C7BFF
    );

    // ---------------------------------------------------------------- 小牛电动

    public static final AppDef NIU = new AppDef(
            "com.niu.cloud",
            "小牛电动",
            Prefs.KEY_NIU_ENABLE,
            Prefs.KEY_NIU_TABS,
            Arrays.asList(
                    new TabDef("main_buttom_state", "车况", true),
                    new TabDef("main_buttom_bbs", "社区", false),
                    new TabDef("main_buttom_mall", "牛市", false),
                    new TabDef("main_buttom_my_info", "我的", true)
            ),
            Arrays.asList(
                    new FeatureDef(Prefs.KEY_NIU_ADS,
                            "移除广告", "开屏广告、社区 Banner 等", true),
                    new FeatureDef(Prefs.KEY_NIU_DIALOG,
                            "拦截推广弹窗", "首页活动弹窗、抽奖/惊喜弹窗", true)
            ),
            0xFF16B98A
    );

    // ---------------------------------------------------------------- 台铃智能

    public static final AppDef TAILG = new AppDef(
            "com.tailg.run.intelligence",
            "台铃智能",
            Prefs.KEY_TAILG_ENABLE,
            Prefs.KEY_TAILG_TABS,
            Arrays.asList(
                    new TabDef("rb_control", "爱车", true),
                    new TabDef("rb_control_un", "爱车(未连车)", true),
                    new TabDef("rb_service", "服务", false),
                    new TabDef("rb_mine", "我的", true),
                    new TabDef("rb_shop", "商城", false),
                    new TabDef("rb_circle", "圈子", false)
            ),
            Arrays.asList(
                    new FeatureDef(Prefs.KEY_TAILG_ADS,
                            "跳过开屏广告", "开屏页 3 秒广告倒计时直接跳过", true),
                    new FeatureDef(Prefs.KEY_TAILG_DETAIL_TABS,
                            "精简车辆详情页标签", "车辆详情页只保留「基本信息」", false)
            ),
            0xFFE8502E
    );

    /** 界面展示顺序：小牛在上，九号在下，台铃最后。 */
    public static final List<AppDef> APPS = Arrays.asList(NIU, NINEBOT, TAILG);

    public static AppDef byPackage(String pkg) {
        for (AppDef a : APPS) {
            if (a.pkg.equals(pkg)) {
                return a;
            }
        }
        return null;
    }

    /** 默认配置（首次运行时写入）。 */
    public static Map<String, String> defaultConfig() {
        Map<String, String> m = new LinkedHashMap<>();
        for (AppDef a : APPS) {
            m.put(a.enableKey, "1");
            m.put(a.tabsKey, a.defaultTabsCsv());
            for (FeatureDef f : a.features) {
                m.put(f.key, f.defaultOn ? "1" : "0");
            }
        }
        return m;
    }

    /** 所有作用域包名（用于 LSPosed scope 声明）。 */
    public static List<String> scopePackages() {
        List<String> out = new ArrayList<>();
        for (AppDef a : APPS) {
            out.add(a.pkg);
        }
        return out;
    }
}
