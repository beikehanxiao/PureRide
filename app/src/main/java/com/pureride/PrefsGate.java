package com.pureride;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.pureride.core.Prefs;

/**
 * 设置应答口。
 *
 * 被修改的应用（九号出行 / 小牛电动）启动时会发一条有序广播来要配置，
 * 这里把当前设置回给对方。不走 LSPosed 的跨进程 pref，
 * 因此不受各机型 / 安装时序的影响。
 */
public class PrefsGate extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        try {
            if (intent == null || !Prefs.ACTION_GET.equals(intent.getAction())) {
                return;
            }
            String payload = Prefs.encode(Prefs.loadFor(context));
            if (payload.length() == 0) {
                return;
            }
            if (isOrderedBroadcast()) {
                setResultData(payload);
            }
        } catch (Throwable ignored) {
        }
    }
}
