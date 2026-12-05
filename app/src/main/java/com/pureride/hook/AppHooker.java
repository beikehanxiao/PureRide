package com.pureride.hook;

import android.app.Activity;
import android.view.View;

import com.pureride.core.AppDefs;

import java.util.Map;

/**
 * 单个应用的 Hook 实现接口。
 *
 * 新增支持一个应用 = 实现本接口 + 在 HookRegistry 注册 + 在 AppDefs 加定义，
 * 主框架（生命周期监听、配置分发、上报）全部复用。
 */
public interface AppHooker {

    /** 目标应用包名。 */
    String pkg();

    /** 日志 TAG。 */
    String tag();

    /** 对应的应用定义（栏目、开关、配置键）。 */
    AppDefs.AppDef app();

    /**
     * 每次界面布局稳定后回调。
     *
     * @param a         当前 Activity
     * @param decor     decorView
     * @param firstScan 是否该 Activity 的首次扫描
     * @param cfg       当前配置
     */
    void onApplication(Activity a, View decor, boolean firstScan, Map<String, String> cfg);

    /** 是否需要直接结束该 Activity（广告页 / 运营页拦截）。 */
    boolean shouldFinish(Activity a, Map<String, String> cfg);
}
