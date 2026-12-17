package com.pureride;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.pureride.core.AppDefs;
import com.pureride.util.ActivationMark;
import com.pureride.util.HookStatus;
import com.pureride.util.SelfProbe;

/**
 * 接收模块自己发回来的广播（模块侧判定入口）。
 *
 *  ACTION_SELF       自身作用域：模块被 LSPosed 注入到 PureRide 界面进程时，标记当前进程「框架已接入」
 *  ACTION_ACTIVATED  目标应用 hook 装好后的激活回报（只认作用域内两个包名）
 *  ACTION_REPORT     目标应用的精简命中记录（只认作用域内两个包名）
 *
 * 目标应用的数据写进模块自己的私有存储，不落 /sdcard，不需要任何权限或 root。
 */
public class HookReportReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        try {
            if (context == null || intent == null || intent.getAction() == null) {
                return;
            }
            String action = intent.getAction();
            if (ActivationMark.ACTION_SELF.equals(action)) {
                // 同进程：HookReportReceiver 与界面都加载自本 APK，共享 SelfProbe 的静态标记
                SelfProbe.noteSelfReport();
                return;
            }
            String pkg = intent.getStringExtra(ActivationMark.EXTRA_PKG);
            if (pkg == null || AppDefs.byPackage(pkg) == null) {
                return;
            }
            long at = intent.getLongExtra(ActivationMark.EXTRA_AT, System.currentTimeMillis());
            if (ActivationMark.ACTION_ACTIVATED.equals(action)) {
                String ver = intent.getStringExtra(ActivationMark.EXTRA_VER);
                int code = intent.getIntExtra(ActivationMark.EXTRA_CODE, 0);
                HookStatus.recordActivated(context, pkg, ver, code, at);
            } else if (ActivationMark.ACTION_REPORT.equals(action)) {
                HookStatus.recordReport(context, pkg,
                        intent.getStringExtra(ActivationMark.EXTRA_TAG),
                        intent.getStringExtra(ActivationMark.EXTRA_KIND),
                        intent.getStringExtra(ActivationMark.EXTRA_DESC),
                        at);
            }
        } catch (Throwable ignored) {
        }
    }
}
