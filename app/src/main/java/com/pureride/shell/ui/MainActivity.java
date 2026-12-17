package com.pureride.shell.ui;

import android.app.Activity;
import android.content.Intent;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.Window;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.Toast;

/**
 * PureRide · MIUIX 风格界面（2.x 起就是模块本体）。
 *
 * 结构：
 *   根布局 = [ 内容区（weight 1） / 悬浮胶囊底栏 ]
 *   4 个 tab：主页 / 应用 / 日志 / 设置
 *   应用详情页是全屏子页面（隐藏底栏），返回键或左上角返回。
 *
 * 界面代码不直接碰 Hook，只读 ShellData；ShellData 再读写 core/Prefs、SelfProbe 与 HookStatus。
 */
public class MainActivity extends Activity {

    public static final int TAB_HOME = 0;
    public static final int TAB_APPS = 1;
    public static final int TAB_LOGS = 2;
    public static final int TAB_SETTINGS = 3;

    /** 当前主题（页面共用）。 */
    Theme t;

    private FrameLayout content;
    private FrameLayout barHost;
    private BottomBar bar;
    private int tab = TAB_HOME;
    private int detail = -1;
    private boolean built = false;

    private final Handler statusHandler = new Handler(Looper.getMainLooper());

    /** 自身作用域的 SELF 广播是异步送达的：稍等片刻再读一次状态，接入成功后自动把灰色头部换成蓝色。 */
    private final Runnable selfRecheck = new Runnable() {
        @Override
        public void run() {
            ShellData d = ShellData.get();
            String before = d.statusSignature();
            d.reload(MainActivity.this);
            if (!before.equals(d.statusSignature())) {
                showCurrent(false);
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (savedInstanceState != null) {
            tab = savedInstanceState.getInt("tab", TAB_HOME);
            detail = savedInstanceState.getInt("detail", -1);
        }
        t = Theme.get(this);
        ShellData.get().reload(this);
        applyWindow(t);
        buildRoot();
        showCurrent(false);
        built = true;
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!built) {
            return;
        }
        // 从被精简的应用切回来时，模块回报的激活标记 / 日志可能已经变了：
        // 只在状态签名变化时重绘，没变化就不动，避免丢滚动位置。
        ShellData d = ShellData.get();
        String before = d.statusSignature();
        d.reload(this);
        boolean logsTab = tab == TAB_LOGS && detail < 0;
        if (logsTab || !before.equals(d.statusSignature())) {
            showCurrent(false);
        }
        statusHandler.removeCallbacks(selfRecheck);
        statusHandler.postDelayed(selfRecheck, 700);
    }

    @Override
    protected void onDestroy() {
        statusHandler.removeCallbacks(selfRecheck);
        super.onDestroy();
    }

    private void applyWindow(Theme theme) {
        Window w = getWindow();
        w.setBackgroundDrawable(new ColorDrawable(theme.bg));
        w.setStatusBarColor(theme.bg);
        w.setNavigationBarColor(theme.bg);
        int flags = 0;
        if (!theme.dark) {
            flags = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        }
        w.getDecorView().setSystemUiVisibility(flags);
    }

    private void buildRoot() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(t.bg);

        LinearLayout column = Ui.col(this);

        content = new FrameLayout(this);
        column.addView(content, Ui.lp(Ui.match(), 0, 1f));

        barHost = new FrameLayout(this);
        barHost.setPadding(Ui.dp(this, 24), 0, Ui.dp(this, 24), Ui.dp(this, 12));
        bar = new BottomBar(this, t, new BottomBar.OnSelect() {
            @Override
            public void onSelect(int index) {
                switchTab(index);
            }
        });
        barHost.addView(bar, new FrameLayout.LayoutParams(Ui.match(), Ui.dp(this, 66)));
        column.addView(barHost, Ui.lp(Ui.match(), Ui.wrap()));

        root.addView(column, new FrameLayout.LayoutParams(Ui.match(), Ui.match()));
        setContentView(root);
    }

    private void showCurrent(boolean animate) {
        View v;
        if (detail >= 0 && detail < ShellData.get().apps.size()) {
            v = new AppDetailPage(this, ShellData.get().apps.get(detail)).build();
        } else {
            detail = -1;
            if (tab == TAB_APPS) {
                v = new AppsPage(this).build();
            } else if (tab == TAB_LOGS) {
                v = new LogsPage(this).build();
            } else if (tab == TAB_SETTINGS) {
                v = new SettingsPage(this).build();
            } else {
                tab = TAB_HOME;
                v = new HomePage(this).build();
            }
        }

        content.removeAllViews();
        content.addView(v, new FrameLayout.LayoutParams(Ui.match(), Ui.match()));

        barHost.setVisibility(detail < 0 ? View.VISIBLE : View.GONE);
        bar.setSelected(tab);

        if (animate) {
            v.setAlpha(0f);
            v.setTranslationY(Ui.dp(this, 14));
            v.animate().alpha(1f).translationY(0f).setDuration(220)
                    .setInterpolator(new DecelerateInterpolator()).start();
        }
    }

    // ------------------------------------------------------------ 导航

    void switchTab(int index) {
        if (tab == index && detail < 0) {
            return;
        }
        tab = index;
        detail = -1;
        showCurrent(true);
    }

    void openApp(int index) {
        detail = index;
        showCurrent(true);
    }

    void closeDetail() {
        detail = -1;
        showCurrent(true);
    }

    /** 原地重建当前 tab，不带动画。 */
    void reloadTab() {
        detail = -1;
        showCurrent(false);
    }

    // ------------------------------------------------------------ 小工具

    void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    void openUrl(String url) {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            startActivity(i);
        } catch (Throwable e) {
            toast("无法打开链接");
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt("tab", tab);
        outState.putInt("detail", detail);
    }

    @Override
    public void onBackPressed() {
        if (detail >= 0) {
            closeDetail();
            return;
        }
        super.onBackPressed();
    }
}
