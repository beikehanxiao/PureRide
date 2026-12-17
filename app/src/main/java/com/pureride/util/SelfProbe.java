package com.pureride.util;

/**
 * 自身作用域判定：LSPosed 是否已经把本模块注入 PureRide 自己这个进程。
 *
 * 用法：在 LSPosed 里启用 PureRide，并把作用域里的「PureRide」自身也勾上。
 * 这样每次打开 PureRide，LSPosed 都会把 Xposed 桥接注入界面进程，界面直接就能读到
 * de.robv.android.xposed.XposedBridge —— 不用先去点小牛电动 / 九号出行。
 *
 * 这是「框架接入」层的判定：只证明 LSPosed 正在把模块加载进 PureRide；
 * 两个目标应用里 hook 是否生效，仍然由它们启动后回报的激活标记决定（HookStatus）。
 *
 * 判定只对当前进程有效、不落盘：取消自身作用域或停用模块后，下一次打开就显示未接入。
 * 两条通道：
 *   1) 本 APK 不打包 Xposed 的任何类（compileOnly），只有被 LSPosed 注入的进程才找得到
 *      XposedBridge，Class.forName 成功即接入；
 *   2) 兜底：被注入时 ModuleMain 会 hook 住 Application.attach 并发一条 SELF 广播，
 *      同进程的 HookReportReceiver 收到后调用 {@link #noteSelfReport()}。
 */
public final class SelfProbe {

    private static volatile boolean sSelfReport = false;
    private static volatile boolean sProbed = false;
    private static volatile boolean sBridge = false;
    private static volatile int sApi = -1;

    private SelfProbe() {
    }

    /** 同进程兜底通道：收到模块自身发出的 SELF 广播。 */
    public static void noteSelfReport() {
        sSelfReport = true;
    }

    private static synchronized void probe() {
        if (sProbed) {
            return;
        }
        sProbed = true;
        try {
            Class<?> c = Class.forName("de.robv.android.xposed.XposedBridge");
            sBridge = true;
            int api = -1;
            // LSPosed / Xposed 不同版本的方法名略有差异，逐个尝试；拿不到就只显示「已接入」。
            String[] names = {"getApiVersion", "getXposedVersion"};
            for (String n : names) {
                try {
                    Object r = c.getMethod(n).invoke(null);
                    if (r instanceof Integer) {
                        api = (Integer) r;
                        break;
                    }
                    if (r instanceof String) {
                        try {
                            api = Integer.parseInt(((String) r).trim());
                            break;
                        } catch (Throwable ignored) {
                        }
                    }
                } catch (Throwable ignored) {
                }
            }
            if (api < 0) {
                try {
                    Object v = c.getField("XPOSED_BRIDGE_VERSION").get(null);
                    if (v instanceof Integer) {
                        api = (Integer) v;
                    }
                } catch (Throwable ignored) {
                }
            }
            sApi = api;
        } catch (Throwable t) {
            sBridge = false;
            sApi = -1;
        }
    }

    /** 当前进程里 LSPosed 是否已注入本模块。 */
    public static boolean connected() {
        probe();
        return sSelfReport || sBridge;
    }

    /** 读到的 Xposed API 版本，-1 表示没读到。 */
    public static int apiVersion() {
        probe();
        return sApi;
    }
}
