package com.pureride;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewTreeObserver;

import com.pureride.core.Prefs;
import com.pureride.hook.AppHooker;
import com.pureride.hook.ConfigBridge;
import com.pureride.hook.HookRegistry;
import com.pureride.hook.HookUtil;
import com.pureride.hook.NiuHook;
import com.pureride.hook.TabSlim;

import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.IXposedHookZygoteInit;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * PureRide（净骋）模块入口。
 *
 * 路远心净，风起即骋。
 *
 * 设计要点：
 *  1. 只做一次通用注入：监听 Application.attach → 注册 Activity 生命周期回调
 *     → 每个 Activity 的 decorView 挂 OnGlobalLayoutListener，视图树变化即扫描。
 *     这样不依赖任何具体应用的挂载方式（Fragment / Compose / addContentView 都能覆盖）。
 *  2. 加固应用（如九号出行的网易易盾）会延迟解密业务 dex，
 *     所以 hook 安装前先轮询等待目标类可加载。
 *  3. 配置由 ConfigBridge 负责：本地缓存 + 模块推送 + 启动时主动拉取，
 *     不再单靠 LSPosed 的跨进程 pref，改完设置即时生效。
 *  4. 具体应用的清理逻辑全部收在 AppHooker 里，本类不含任何业务规则。
 */
public class ModuleMain implements IXposedHookZygoteInit, IXposedHookLoadPackage {

    private static final String LOG_TAG = "PureRide";

    private static final Set<String> SUPPORTED = new java.util.HashSet<>();

    static {
        for (AppHooker h : HookRegistry.all()) {
            SUPPORTED.add(h.pkg());
        }
    }

    /** 已注册过生命周期的进程包名。每个进程只注册一次，用包名区分多应用。 */
    private static final Set<String> REGISTERED =
            Collections.synchronizedSet(new java.util.HashSet<String>());
    private static Application sApp;
    private static String sModulePath;

    /** 当前在前台的 Activity，收到新配置时直接对它重新应用。 */
    private static volatile Activity sCurrent;

    /** 已挂监听且已做过首次扫描的 Activity。 */
    private static final Set<Activity> sWatched =
            Collections.newSetFromMap(new WeakHashMap<Activity, Boolean>());

    @Override
    public void initZygote(StartupParam startupParam) {
        try {
            if (startupParam != null && startupParam.modulePath != null) {
                sModulePath = startupParam.modulePath;
            }
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) {
        if (lpparam == null || lpparam.packageName == null) {
            return;
        }
        // Self scope: LSPosed injected this module into PureRide itself -> report framework connected
        if (com.pureride.core.Prefs.MODULE_PKG.equals(lpparam.packageName)) {
            installSelfProbe(lpparam.classLoader);
            return;
        }
        final AppHooker hooker = HookRegistry.byPackage(lpparam.packageName);
        if (hooker == null) {
            return;
        }
        final ClassLoader cl = lpparam.classLoader;

        try {
            // 与已验证可用的九号模块保持完全一致的调用方式
            XposedHelpers.findAndHookMethod(Application.class, "attach", Context.class,
                    new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) {
                            try {
                                Object self = param.thisObject;
                                if (!(self instanceof Application)) {
                                    return;
                                }
                                sApp = (Application) self;
                                install(hooker, cl);
                            } catch (Throwable t) {
                                HookUtil.log(LOG_TAG, "install failed: " + t);
                            }
                        }
                    });
            HookUtil.log(hooker.tag(), "Application.attach hooked via findAndHookMethod");
        } catch (Throwable t) {
            HookUtil.log(LOG_TAG, "hook Application.attach failed: " + t);
        }
    }

    /**
     * Self scope: when LSPosed injects this module into PureRide's own process, hook Application.attach
     * and report "framework connected" back to the UI process (same process, in-memory only).
     */
    private static void installSelfProbe(ClassLoader cl) {
        try {
            XposedHelpers.findAndHookMethod(Application.class, "attach", Context.class,
                    new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) {
                            try {
                                Object self = param.thisObject;
                                if (self instanceof Context) {
                                    com.pureride.util.ActivationMark.selfLoaded((Context) self);
                                }
                            } catch (Throwable ignored) {
                            }
                        }
                    });
            HookUtil.log(LOG_TAG, "self probe hook installed (PureRide in own scope)");
        } catch (Throwable t) {
            HookUtil.log(LOG_TAG, "self probe hook failed: " + t);
        }
    }
    private static void install(final AppHooker hooker, final ClassLoader cl) {
        final String key = hooker.pkg();
        if (!REGISTERED.add(key)) {
            return;
        }

        // 小牛：弹窗拦截需要在 Dialog 层做，先装上
        if (hooker instanceof NiuHook) {
            NiuHook.installDialogHook(cl);
        }

        // 立即注册，不能延迟：
        // 实测延迟 200ms 会错过 MainActivityNew 的 onResume，
        // 表现为「第一次进有效、退出重进失效」。
        // registerActivityLifecycleCallbacks 在 attach 阶段调用完全安全，
        // 加固应用的业务类即使还没解密，也不影响回调注册。
        // Tailg: dedicated RadioButton visibility guard
        if (hooker instanceof com.pureride.hook.TailgHook) {
            com.pureride.hook.TailgHook.installGuards(cl);
        }

        registerLifecycle(hooker, cl);

        // 底栏栏目的可见性守卫：拦住应用自己把已关掉的栏目重新显示出来
        if (!(hooker instanceof com.pureride.hook.TailgHook)) {
            TabSlim.installVisibilityGuard(cl, hooker.app(), hooker.tag());
        }

        // 配置通道：本地缓存 + 模块推送 + 启动拉取
        ConfigBridge.setListener(new ConfigBridge.Listener() {
            @Override
            public void onConfig(final Map<String, String> cfg) {
                final Activity a = sCurrent;
                if (a == null) {
                    return;
                }
                new Handler(Looper.getMainLooper()).post(new Runnable() {
                    @Override
                    public void run() {
                        try {
                            if (a.isFinishing()) {
                                return;
                            }
                            View d = HookUtil.decor(a);
                            if (d != null) {
                                hooker.onApplication(a, d, false, cfg);
                            }
                        } catch (Throwable ignored) {
                        }
                    }
                });
            }
        });
        if (sApp != null) {
            ConfigBridge.init(sApp);
        }

        HookUtil.log(hooker.tag(), "install done, pkg=" + hooker.pkg());
        // module-side activation mark: report back to the module app after hooks are really installed (explicit broadcast, no root, no file)
        try {
            com.pureride.util.ActivationMark.touch(sApp, hooker.pkg());
        } catch (Throwable ignored) {
        }
    }

    private static void registerLifecycle(final AppHooker hooker, final ClassLoader cl) {
        if (sApp == null) {
            HookUtil.log(LOG_TAG, "Application 为空，无法注册生命周期");
            return;
        }
        try {
            sApp.registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
                @Override
                public void onActivityCreated(Activity activity, Bundle savedInstanceState) {
                    try {
                        HookUtil.log(hooker.tag(), "onActivityCreated "
                                + (activity == null ? "null" : activity.getClass().getSimpleName()));
                        watch(hooker, activity);
                    } catch (Throwable t) {
                        HookUtil.log(hooker.tag(), "onActivityCreated err: " + t);
                    }
                }

                @Override
                public void onActivityStarted(Activity activity) {
                }

                @Override
                public void onActivityResumed(Activity activity) {
                    sCurrent = activity;
                    watch(hooker, activity);
                    try {
                        Map<String, String> cfg = Prefs.loadConfig();
                        if (hooker.shouldFinish(activity, cfg)) {
                            activity.finish();
                            return;
                        }
                        View decor = HookUtil.decor(activity);
                        if (decor != null) {
                            hooker.onApplication(activity, decor, !sWatched.contains(activity), cfg);
                        }
                    } catch (Throwable t) {
                        HookUtil.log(hooker.tag(), "onActivityResumed err: " + t);
                    }
                }

                @Override
                public void onActivityPaused(Activity activity) {
                }

                @Override
                public void onActivityStopped(Activity activity) {
                }

                @Override
                public void onActivitySaveInstanceState(Activity activity, Bundle outState) {
                }

                @Override
                public void onActivityDestroyed(Activity activity) {
                    if (sCurrent == activity) {
                        sCurrent = null;
                    }
                }
            });
            HookUtil.log(hooker.tag(), "ActivityLifecycleCallbacks registered");

            // 兜底：直接 hook Activity.onCreate / onResume，
            // 防止某些 ROM 上 registerActivityLifecycleCallbacks 失效
            try {
            Class<?> activityCls = XposedHelpers.findClass("android.app.Activity", cl);
            XposedBridge.hookAllMethods(activityCls, "onCreate", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    try {
                        Object o = param.thisObject;
                        if (!(o instanceof Activity)) {
                            return;
                        }
                        Activity a = (Activity) o;
                        if (!hooker.pkg().equals(a.getPackageName())) {
                            return;
                        }
                        watch(hooker, a);
                    } catch (Throwable ignored) {
                    }
                }
            });
            XposedBridge.hookAllMethods(activityCls, "onResume", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    try {
                        Object o = param.thisObject;
                        if (!(o instanceof Activity)) {
                            return;
                        }
                        Activity a = (Activity) o;
                        if (!hooker.pkg().equals(a.getPackageName())) {
                            return;
                        }
                        sCurrent = a;
                        Map<String, String> cfg = Prefs.loadConfig();
                        if (hooker.shouldFinish(a, cfg)) {
                            a.finish();
                            return;
                        }
                        watch(hooker, a);
                        View decor = HookUtil.decor(a);
                        if (decor != null) {
                            hooker.onApplication(a, decor, false, cfg);
                        }
                    } catch (Throwable t) {
                        HookUtil.log(hooker.tag(), "onResume hook err: " + t);
                    }
                }
            });
            HookUtil.log(hooker.tag(), "Activity.onCreate/onResume hooked");
            } catch (Throwable t) {
                HookUtil.log(hooker.tag(), "hookAllMethods FAILED: " + t);
            }
        } catch (Throwable t) {
            HookUtil.log(LOG_TAG, "registerActivityLifecycleCallbacks failed: " + t);
        }
    }

    /** 给 Activity 的 decorView 挂全局布局监听，视图变化即重新扫描。 */
    private static void watch(final AppHooker hooker, Activity a) {
        if (a == null || !hooker.pkg().equals(a.getPackageName())) {
            return;
        }
        if (sWatched.contains(a)) {
            return;
        }
        View decor = HookUtil.decor(a);
        if (decor == null) {
            return;
        }
        sWatched.add(a);
        try {
            decor.getViewTreeObserver().addOnGlobalLayoutListener(
                    new ViewTreeObserver.OnGlobalLayoutListener() {
                        @Override
                        public void onGlobalLayout() {
                            try {
                                if (a.isFinishing()) {
                                    return;
                                }
                                View d = HookUtil.decor(a);
                                if (d == null) {
                                    return;
                                }
                                Map<String, String> cfg = Prefs.loadConfig();
                                hooker.onApplication(a, d, false, cfg);
                            } catch (Throwable ignored) {
                            }
                        }
                    });
            HookUtil.log(hooker.tag(), "watching " + a.getClass().getSimpleName());
        } catch (Throwable t) {
            HookUtil.log(LOG_TAG, "watch failed: " + t);
        }
    }
}
