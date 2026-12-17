package com.pureride.util;

import android.content.Context;
import android.content.Intent;

import com.pureride.core.Prefs;

/**
 * 激活标记发送端（模块侧判定，纯模块自己汇报，不用 root）。
 *
 * 三种广播，全部发给模块自己的包（com.pureride），由 HookReportReceiver 在模块进程里收下：
 *
 *   ACTION_ACTIVATED  被 hook 的目标应用（小牛电动 / 九号出行）hook 装好后报「已激活」
 *   ACTION_REPORT     目标应用每命中一次精简（隐藏栏目 / 拦广告 / 关弹窗…）报一条记录
 *   ACTION_SELF       模块被 LSPosed 注入到 PureRide 自身进程时报一声（自身作用域判定）
 *
 * 为什么不用文件：/sdcard/Download 是共享存储，目标应用写出来的文件模块要读还得申请
 * 「所有文件访问」；/data/adb 下的 LSPosed 配置库普通应用读不到，读它得 root。
 * 显式广播两条都不需要：接收方导出、发送方带 FLAG_INCLUDE_STOPPED_PACKAGES。
 *
 * 本类不调用 su，也不读写 /sdcard 或 /data/adb。
 */
public final class ActivationMark {

    public static final String ACTION_ACTIVATED = "com.pureride.ACTIVATED";
    public static final String ACTION_REPORT = "com.pureride.REPORT";
    public static final String ACTION_SELF = "com.pureride.SELF";

    public static final String EXTRA_PKG = "pkg";
    public static final String EXTRA_VER = "ver";
    public static final String EXTRA_CODE = "code";
    public static final String EXTRA_TAG = "tag";
    public static final String EXTRA_KIND = "kind";
    public static final String EXTRA_DESC = "desc";
    public static final String EXTRA_AT = "at";

    /** 目标进程里的 Application 对象（attach 阶段 getApplicationContext 可能为 null，直接用传进来的）。 */
    private static volatile Context sCtx;
    /** 当前进程对应的作用域包名。 */
    private static volatile String sPkg;

    private ActivationMark() {
    }

    /**
     * 由被 hook 的目标应用在 hook 安装成功后调用：报一次「已激活」。
     * 同时记住 Context / 包名，供之后 {@link #report(String, String, String)} 复用。
     */
    public static void touch(Context ctx, String pkg) {
        if (ctx == null || pkg == null) {
            return;
        }
        sCtx = ctx;
        sPkg = pkg;
        try {
            Intent i = new Intent(ACTION_ACTIVATED);
            i.setPackage(Prefs.MODULE_PKG);
            i.putExtra(EXTRA_PKG, pkg);
            i.putExtra(EXTRA_VER, Prefs.VERSION);
            i.putExtra(EXTRA_CODE, Prefs.VERSION_CODE);
            i.putExtra(EXTRA_AT, System.currentTimeMillis());
            i.addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES);
            ctx.sendBroadcast(i);
        } catch (Throwable ignored) {
        }
    }

    /** 由被 hook 的目标应用调用：报一条精简命中记录，供模块的「日志」页展示。 */
    public static void report(String tag, String kind, String desc) {
        Context ctx = sCtx;
        String pkg = sPkg;
        if (ctx == null || pkg == null) {
            return;
        }
        try {
            Intent i = new Intent(ACTION_REPORT);
            i.setPackage(Prefs.MODULE_PKG);
            i.putExtra(EXTRA_PKG, pkg);
            i.putExtra(EXTRA_TAG, tag == null ? "" : tag);
            i.putExtra(EXTRA_KIND, kind == null ? "" : kind);
            i.putExtra(EXTRA_DESC, desc == null ? "" : desc);
            i.putExtra(EXTRA_AT, System.currentTimeMillis());
            i.addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES);
            ctx.sendBroadcast(i);
        } catch (Throwable ignored) {
        }
    }

    /**
     * 自身作用域：LSPosed 把模块注入 PureRide 自己的进程后，由 ModuleMain 在
     * Application.attach 之后调用，给同进程的界面层报一声「框架已注入」。
     * 只用于当前进程的即时判定，不落盘。
     */
    public static void selfLoaded(Context ctx) {
        if (ctx == null) {
            return;
        }
        try {
            Intent i = new Intent(ACTION_SELF);
            i.setPackage(Prefs.MODULE_PKG);
            i.putExtra(EXTRA_VER, Prefs.VERSION);
            i.putExtra(EXTRA_CODE, Prefs.VERSION_CODE);
            i.putExtra(EXTRA_AT, System.currentTimeMillis());
            i.addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES);
            ctx.sendBroadcast(i);
        } catch (Throwable ignored) {
        }
    }
}
