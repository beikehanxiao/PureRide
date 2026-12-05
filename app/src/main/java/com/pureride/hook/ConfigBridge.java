package com.pureride.hook;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.os.Build;

import com.pureride.core.Prefs;

import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * 目标进程侧的配置桥。
 *
 * 解决的核心问题：模块 UI 里改了设置，被修改的应用必须真的按新设置执行。
 * 只依赖 LSPosed 的跨进程 pref（XSharedPreferences）时，部分机型上读不到，
 * 于是目标应用永远跑在默认配置上 —— 底栏停在默认几项、怎么调都没反应。
 *
 * 三条通道：
 *  1. 本地缓存：上次收到的配置存在目标应用自己的 pref 里，重启不丢；
 *  2. 主动推送：模块每次保存设置就发显式广播过来，立即生效；
 *  3. 启动拉取：冷启动时向模块要一份最新配置。
 *
 * 注意：{@link #init(Context)} 是在 Application.attach 之后立刻调用的，
 * 那一刻 getApplicationContext() 仍然是 null（LoadedApk 要等 attach 返回后
 * 才把 Application 记下来），必须直接用传进来的 Application 对象当 Context，
 * 否则三条通道全部会抛 NullPointerException。
 */
public final class ConfigBridge {

    private ConfigBridge() {
    }

    /** 配置变化回调（在调用线程上触发，实现方自己切主线程）。 */
    public interface Listener {
        void onConfig(Map<String, String> cfg);
    }

    private static volatile Context sCtx;
    private static volatile boolean sStarted = false;
    private static volatile Listener sListener;

    public static void setListener(Listener l) {
        sListener = l;
    }

    /** 在目标进程启动时调用一次。 */
    public static void init(Context ctx) {
        if (ctx == null || sStarted) {
            return;
        }
        sStarted = true;
        // 关键：attach 阶段 getApplicationContext() 还是 null，直接用传进来的对象。
        sCtx = ctx;

        // 1) 本地缓存：上一次推送成功的配置
        try {
            SharedPreferences sp = sCtx.getSharedPreferences(Prefs.LOCAL_NAME,
                    Context.MODE_PRIVATE);
            String s = sp.getString(Prefs.LOCAL_KEY, null);
            if (s != null && s.length() > 0) {
                Map<String, String> m = Prefs.decode(s);
                if (!m.isEmpty()) {
                    Prefs.bridge = m;
                    Prefs.invalidateCache();
                    HookUtil.log("PureRide-Bridge", "从本地缓存载入配置（" + m.size() + " 项）");
                }
            }
        } catch (Throwable t) {
            HookUtil.log("PureRide-Bridge", "读本地缓存失败: " + t);
        }

        // 2) 实时推送
        try {
            IntentFilter f = new IntentFilter(Prefs.ACTION_PUSH);
            if (Build.VERSION.SDK_INT >= 33) {
                sCtx.registerReceiver(sPush, f, Context.RECEIVER_EXPORTED);
            } else {
                sCtx.registerReceiver(sPush, f);
            }
            HookUtil.log("PureRide-Bridge", "已接收模块推送");
        } catch (Throwable t) {
            HookUtil.log("PureRide-Bridge", "注册推送接收器失败: " + t);
        }

        // 3) 主动拉一次最新配置（重试两次，模块进程冷启动可能较慢）
        try {
            new Thread(new Runnable() {
                @Override
                public void run() {
                    for (int i = 0; i < 3; i++) {
                        if (fetch()) {
                            return;
                        }
                        try {
                            Thread.sleep(1200);
                        } catch (Throwable ignored) {
                        }
                    }
                }
            }, "pureride-config").start();
        } catch (Throwable ignored) {
        }
    }

    private static final BroadcastReceiver sPush = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            try {
                if (intent == null) {
                    return;
                }
                String s = intent.getStringExtra(Prefs.EXTRA_CFG);
                if (s != null) {
                    accept(s, "推送");
                }
            } catch (Throwable ignored) {
            }
        }
    };

    /** 向模块要一份配置（有序广播，同步回填）。返回是否拿到。 */
    private static boolean fetch() {
        final String[] out = {null};
        final CountDownLatch latch = new CountDownLatch(1);
        BroadcastReceiver reply = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                try {
                    out[0] = getResultData();
                } catch (Throwable ignored) {
                }
                latch.countDown();
            }
        };
        Context ctx = sCtx;
        if (ctx == null) {
            return false;
        }
        try {
            Intent i = new Intent(Prefs.ACTION_GET);
            i.setPackage(Prefs.MODULE_PKG);
            ctx.sendOrderedBroadcast(i, null, reply, null, 0, null, null);
            latch.await(4000, TimeUnit.MILLISECONDS);
        } catch (Throwable t) {
            HookUtil.log("PureRide-Bridge", "拉取配置失败: " + t);
            return false;
        }
        if (out[0] != null && out[0].length() > 0) {
            accept(out[0], "拉取");
            return true;
        }
        HookUtil.log("PureRide-Bridge", "模块未回应拉取请求");
        return false;
    }

    /** 收下一份配置：写本地缓存、刷新内存、通知调用方重新应用。 */
    private static void accept(String payload, String from) {
        Map<String, String> m = Prefs.decode(payload);
        if (m.isEmpty()) {
            return;
        }
        Prefs.bridge = m;
        Prefs.invalidateCache();
        Context ctx = sCtx;
        if (ctx != null) {
            try {
                ctx.getSharedPreferences(Prefs.LOCAL_NAME, Context.MODE_PRIVATE)
                        .edit().putString(Prefs.LOCAL_KEY, payload).commit();
            } catch (Throwable ignored) {
            }
        }
        HookUtil.log("PureRide-Bridge", "收到配置（" + from + "，" + m.size() + " 项）");
        Listener l = sListener;
        if (l != null) {
            try {
                l.onConfig(m);
            } catch (Throwable ignored) {
            }
        }
    }
}
