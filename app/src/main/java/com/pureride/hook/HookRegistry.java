package com.pureride.hook;

import java.util.ArrayList;
import java.util.List;

/**
 * Hook 注册表。
 *
 * 新增应用支持：在这里 add 一个 AppHooker 实现即可，
 * 主入口 ModuleMain 会自动把配置分发给它。
 */
public final class HookRegistry {

    private HookRegistry() {
    }

    private static final List<AppHooker> HOOKERS = new ArrayList<>();

    static {
        HOOKERS.add(new NinebotHook());
        HOOKERS.add(new NiuHook());
        HOOKERS.add(new TailgHook());
    }

    public static AppHooker byPackage(String pkg) {
        for (AppHooker h : HOOKERS) {
            if (h.pkg().equals(pkg)) {
                return h;
            }
        }
        return null;
    }

    public static List<AppHooker> all() {
        return HOOKERS;
    }
}
