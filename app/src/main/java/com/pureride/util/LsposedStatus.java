package com.pureride.util;

import android.content.Context;

import com.pureride.core.AppDefs;

/**
 * 模块生效状态 —— 只按「模块自己的判定」来，不再使用 root。
 *
 * 旧实现先跑 `su -c lspctl --json status` 读 LSPosed 的守护进程，再读 /data/adb 下的
 * module.prop 与 /sdcard 快照；没有 root 就一律显示未连接。现在整条 root 路径都删了：
 *
 *   被 hook 的应用（小牛电动 / 九号出行）在 hook 真正装好后会回调
 *   {@link ActivationMark#touch(Context, String)} 把激活标记报回模块本体，之后每条精简记录
 *   也报回来。界面读 {@link HookStatus}：
 *     connected  至少一个作用域应用在当前模块版本下回报过激活
 *     activeApps 当前版本下已激活的作用域应用数
 *     lastPkg    最近一次回报激活的应用
 *     lastAt     该次激活时间
 *     staleApps  有旧版本激活记录、但还没在新版本下激活的应用数
 *
 * 所以「已生效」代表模块确实在目标应用里跑起来了，而不是 LSPosed 管理器在线。
 * 模块更新后若某应用状态一直是「待激活」，在 LSPosed 里对作用域应用重新优化后再打开即可。
 */
public final class LsposedStatus {

    public final boolean connected;
    public final int activeApps;
    public final int totalApps;
    public final String lastPkg;
    public final long lastAt;
    public final int staleApps;

    private LsposedStatus(boolean connected, int activeApps, int totalApps,
                          String lastPkg, long lastAt, int staleApps) {
        this.connected = connected;
        this.activeApps = activeApps;
        this.totalApps = totalApps;
        this.lastPkg = lastPkg;
        this.lastAt = lastAt;
        this.staleApps = staleApps;
    }

    public static final LsposedStatus OFFLINE = new LsposedStatus(false, 0, 0, null, 0L, 0);

    /** 读一次当前状态（只读模块自己的私有存储，很轻，可直接在主线程调用）。 */
    public static LsposedStatus query(Context ctx) {
        if (ctx == null) {
            return OFFLINE;
        }
        int active = 0;
        int stale = 0;
        String lastPkg = null;
        long last = 0L;
        for (AppDefs.AppDef a : AppDefs.APPS) {
            HookStatus.Activation ac = HookStatus.activation(ctx, a.pkg);
            if (ac.current) {
                active++;
                if (ac.at > last) {
                    last = ac.at;
                    lastPkg = a.pkg;
                }
            } else if (ac.stale()) {
                stale++;
            }
        }
        return new LsposedStatus(active > 0, active, AppDefs.APPS.size(), lastPkg, last, stale);
    }

    /** 某个作用域应用当前是否已激活（当前模块版本）。 */
    public static boolean isActive(Context ctx, String pkg) {
        return HookStatus.activation(ctx, pkg).current;
    }

    /** 状态签名，用于界面判断是否需要重绘。 */
    public String signature() {
        return connected + "/" + activeApps + "/" + lastPkg + "/" + lastAt + "/" + staleApps;
    }
}
