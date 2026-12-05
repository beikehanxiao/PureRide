package com.pureride.ui;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.pureride.core.AppDefs;
import com.pureride.core.Prefs;

import java.util.Map;

/**
 * PureRide 主界面（Rain 风格）。
 *
 * 版式：顶部大标题区（随 LSPosed 连接状态变色）→ 参数卡片 → 内容区 → 底部三 tab。
 */
public class MainActivity extends Activity {

    /** 作者与项目链接。改这里即可换成自己的地址。 */
    private static final String GITHUB_URL = "https://github.com/beikehanxiao";
    private static final String COOLAPK_URL = "https://www.coolapk.com/u/40130568";
    private static final String REPO_URL = "https://github.com/beikehanxiao/PureRide";

    private static final int TAB_HOME = 0;
    private static final int TAB_APPS = 1;
    private static final int TAB_SETTINGS = 2;

    private MonetPalette p;
    private Map<String, String> cfg;
    private int tab = TAB_HOME;

    private FrameLayout root;
    private LinearLayout headerBox;
    private FrameLayout contentBox;
    private ScrollView scrollView;
    private LinearLayout tabBar;
    private com.pureride.util.LsposedStatus status = com.pureride.util.LsposedStatus.OFFLINE;
    private boolean activated = false;
    private boolean detecting = true;
    private final Handler refreshHandler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // 去掉系统标题栏（避免顶部出现类名），同时让内容延伸到状态栏下方
        try {
            requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        } catch (Throwable ignored) {
        }
        if (getActionBar() != null) {
            getActionBar().hide();
        }
        p = MonetPalette.of(this);
        cfg = Prefs.loadFor(this);
        if (cfg.isEmpty()) {
            cfg = AppDefs.defaultConfig();
        }
        Prefs.saveFor(MainActivity.this, cfg);
        buildRoot();
        render();
        probeActivation();
        logIconState();
    }

    /** 诊断：把图标/名称的解析结果写进 logcat，便于确认系统是否读到资源。 */
    private void logIconState() {
        try {
            int mipmapId = getResources().getIdentifier("ic_launcher", "mipmap", getPackageName());
            int drawableId = getResources().getIdentifier("ic_launcher", "drawable", getPackageName());
            android.content.pm.ApplicationInfo ai = getApplicationInfo();
            android.util.Log.i("PureRide", "iconRes(mipmap)=" + Integer.toHexString(mipmapId)
                    + " iconRes(drawable)=" + Integer.toHexString(drawableId)
                    + " appInfo.icon=" + Integer.toHexString(ai.icon)
                    + " label=" + getString(ai.labelRes));
        } catch (Throwable t) {
            android.util.Log.i("PureRide", "logIconState err: " + t);
        }
    }

    // ------------------------------------------------------------ 骨架

    private void buildRoot() {
        root = new FrameLayout(this);
        root.setBackgroundColor(p.background);

        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        // header 自己承担状态栏高度，让绿色区域延伸到状态栏下方
        root.addView(column, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        headerBox = new LinearLayout(this);
        headerBox.setOrientation(LinearLayout.VERTICAL);
        column.addView(headerBox);

        contentBox = new FrameLayout(this);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        column.addView(contentBox, clp);

        tabBar = new LinearLayout(this);
        tabBar.setOrientation(LinearLayout.HORIZONTAL);
        tabBar.setGravity(Gravity.CENTER_VERTICAL);
        tabBar.setWeightSum(3f);
        android.graphics.drawable.GradientDrawable tbg = new android.graphics.drawable.GradientDrawable();
        tbg.setColor(p.surface);
        tabBar.setBackground(tbg);
        tabBar.setPadding(0, p.dp(this, 10), 0, p.dp(this, 12));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, p.dp(this, 66));
        column.addView(tabBar, tlp);

        setContentView(root);
    }

    private void render() {
        render(false);
    }

    /**
     * 閲嶅缓鐣岄潰銆俙n     *
     * @param keepScroll 淇濈暀鍐呭鍖烘粴鍔ㄤ綅缃€傛嫧寮€鍏炽€佺姸鎬佸埛鏂颁紶 true 鈥斺€擿n     *                   鏁撮〉閲嶅缓浼氭妸 ScrollView 鎹㈡帀锛屾粴鍔ㄤ綅缃繀椤绘樉寮忚繕鍘燂紝
     *                   鍚﹀垯姣忓姩涓€涓嬪紑鍏冲氨琚脊鍥炴渶涓婃柟銆傚垏鎹㈠簳閮?tab 浼?false銆俙n     */
    private void render(boolean keepScroll) {
        int keepY = 0;
        if (keepScroll && scrollView != null) {
            keepY = scrollView.getScrollY();
        }
        headerBox.removeAllViews();
        headerBox.addView(buildHeader());
        contentBox.removeAllViews();
        contentBox.addView(buildContent());
        buildTabBar();
        if (keepY > 0 && scrollView != null) {
            final int y = keepY;
            scrollView.post(new Runnable() {
                @Override
                public void run() {
                    if (scrollView != null) {
                        scrollView.scrollTo(0, y);
                    }
                }
            });
        }
    }

    // ------------------------------------------------------------ 顶部

    private View buildHeader() {
        int bg = activated ? 0xFF1FBF6B : p.surfaceHigh;

        LinearLayout h = new LinearLayout(this);
        h.setOrientation(LinearLayout.VERTICAL);
        h.setBackgroundColor(bg);
        int px = p.dp(this, 22);
        int top = statusBarHeight() + p.dp(this, 16);
        h.setPadding(px, top, px, p.dp(this, 20));

        // ---- 顶头：Logo + 大标题
        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);

        android.widget.ImageView logo = new android.widget.ImageView(this);
        logo.setScaleType(android.widget.ImageView.ScaleType.FIT_XY);
        // 图标在 mipmap 里，找不到再退回 drawable
        int iconId = getResources().getIdentifier(
                "ic_launcher", "mipmap", getPackageName());
        if (iconId == 0) {
            iconId = getResources().getIdentifier(
                    "ic_launcher", "drawable", getPackageName());
        }
        if (iconId != 0) {
            logo.setImageResource(iconId);
        }
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                p.dp(this, 44), p.dp(this, 44));
        llp.rightMargin = p.dp(this, 13);
        titleRow.addView(logo, llp);

        TextView title = new TextView(this);
        title.setText("PureRide");
        title.setTextSize(30);
        title.setTypeface(title.getTypeface(), android.graphics.Typeface.BOLD);
        title.setTextColor(activated ? 0xFFFFFFFF : p.textPrimary);
        title.setIncludeFontPadding(false);
        titleRow.addView(title);
        h.addView(titleRow);

        // ---- 标题下方：标语
        TextView sub = new TextView(this);
        sub.setText("路远心净，风起即骋。");
        sub.setTextSize(13);
        sub.setTextColor(activated ? 0xCCFFFFFF : p.textSecondary);
        sub.setPadding(0, p.dp(this, 10), 0, 0);
        h.addView(sub);

        // ---- 标语下方：连接状态
        LinearLayout status = new LinearLayout(this);
        status.setOrientation(LinearLayout.HORIZONTAL);
        status.setGravity(Gravity.CENTER_VERTICAL);
        status.setPadding(0, p.dp(this, 12), 0, 0);

        View dot = new View(this);
        android.graphics.drawable.GradientDrawable dg =
                new android.graphics.drawable.GradientDrawable();
        dg.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        dg.setColor(activated ? 0xFFFFFFFF : p.textSecondary);
        dot.setBackground(dg);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                p.dp(this, 7), p.dp(this, 7));
        dlp.rightMargin = p.dp(this, 7);
        status.addView(dot, dlp);

        TextView st = new TextView(this);
        if (detecting) {
            st.setText("正在检测 LSPosed…");
        } else {
            st.setText(activated ? "LSPosed 已连接" : "LSPosed 未激活");
        }
        st.setTextSize(12.5f);
        st.setTextColor(activated ? 0xE6FFFFFF : p.textSecondary);
        status.addView(st);
        h.addView(status);

        return h;
    }

    // ------------------------------------------------------------ 内容

    private View buildContent() {
        ScrollView sv = new ScrollView(this);
        scrollView = sv;
        sv.setFillViewport(true);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        sv.setClipToPadding(false);
        int pad = p.dp(this, 16);
        sv.setPadding(pad, p.dp(this, 14), pad, p.dp(this, 24));

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        sv.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        if (tab == TAB_HOME) {
            homePage(col);
        } else if (tab == TAB_APPS) {
            appsPage(col);
        } else {
            settingsPage(col);
        }
        return sv;
    }

    // ---- 概览页

    private void homePage(LinearLayout col) {
        LinearLayout card = card();
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(p.dp(this, 18), p.dp(this, 14), p.dp(this, 14), p.dp(this, 2));

        TextView label = new TextView(this);
        label.setText("运行信息");
        label.setTextSize(12.5f);
        label.setTextColor(p.textSecondary);
        label.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(label);

        TextView refresh = new TextView(this);
        refresh.setText("刷新");
        refresh.setTextSize(12.5f);
        refresh.setTextColor(p.accent);
        refresh.setPadding(p.dp(this, 8), 0, p.dp(this, 4), 0);
        refresh.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                com.pureride.util.LsposedStatus.invalidate();
                detecting = true;
                render(true);
                queryAsync();
            }
        });
        head.addView(refresh);
        card.addView(head);

        kv(card, "LSPosed", detecting ? "检测中…" : (activated ? "已连接" : "未连接"), activated);
        kv(card, "框架版本", activated ? status.versionName : "-", false);
        kv(card, "框架 API", activated ? String.valueOf(status.apiVersion) : "-", false);
        kv(card, "已装模块", activated ? status.installedModules + " 个" : "-", false);
        kv(card, "已启用模块", activated ? status.enabledModules + " 个" : "-", false);
        if (status.activatedBy != null) {
            kv(card, "最近激活", status.activatedBy, false);
        }
        kv(card, "模块版本", Prefs.VERSION, false);
        col.addView(card);

        LinearLayout card2 = card();
        sectionLabel(card2, "精简概览");
        kv(card2, "支持应用", AppDefs.APPS.size() + " 个", false);
        kv(card2, "已启用", enabledCount() + " 个", false);
        kv(card2, "保留栏目", totalKeptTabs() + " 项", false);
        col.addView(card2);

        LinearLayout card3 = card();
        sectionLabel(card3, "设备信息");
        kv(card3, "Android", Build.VERSION.RELEASE, false);
        kv(card3, "设备型号", Build.MODEL, false);
        col.addView(card3);

        LinearLayout card4 = card();
        sectionLabel(card4, "使用说明");
        body(card4, "1. 在 LSPosed 中启用 PureRide，作用域勾选九号出行与小牛电动。");
        body(card4, "2. 打开 PureRide，在「应用」页选择要保留的底部栏目。");
        body(card4, "3. 修改后重新打开被精简的应用，改动即生效。");
        col.addView(card4);
    }

    // ---- 应用页

    private void appsPage(LinearLayout col) {
        for (final AppDefs.AppDef app : AppDefs.APPS) {
            col.addView(appCard(app));
        }
    }

    private View appCard(final AppDefs.AppDef app) {
        final boolean enabled = Prefs.getBool(cfg, app.enableKey, true);

        LinearLayout card = card();

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(p.dp(this, 18), p.dp(this, 14), p.dp(this, 14), p.dp(this, 10));

        LinearLayout col2 = new LinearLayout(this);
        col2.setOrientation(LinearLayout.VERTICAL);
        col2.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView name = new TextView(this);
        name.setText(app.name);
        name.setTextSize(17);
        name.setTypeface(name.getTypeface(), android.graphics.Typeface.BOLD);
        name.setTextColor(enabled ? p.textPrimary : p.textSecondary);
        col2.addView(name);

        TextView pkg = new TextView(this);
        pkg.setText(app.pkg);
        pkg.setTextSize(11.5f);
        pkg.setTextColor(p.textSecondary);
        pkg.setPadding(0, p.dp(this, 2), 0, 0);
        col2.addView(pkg);
        head.addView(col2);

        final Widgets.Switch sw = new Widgets.Switch(this, p);
        sw.setChecked(enabled);
        sw.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sw.toggle();
                cfg.put(app.enableKey, sw.isChecked() ? "1" : "0");
                // 鎬诲紑鍏充細澧炲噺鏁村潡琛岋紝蹇呴』閲嶅缓
                commitAndRender();
            }
        });
        head.addView(sw);
        card.addView(head);

        if (enabled) {
            divider(card);
            sectionLabel(card, "保留的底部栏目");
            for (AppDefs.TabDef t : app.tabs) {
                final String id = t.id;
                final boolean on = keptTabs(app).contains(id);
                card.addView(row(t.label, null, on, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        toggleTab(app, id);
                    }
                }, null));
            }
            if (!app.features.isEmpty()) {
                divider(card);
                sectionLabel(card, "精简项");
                for (final AppDefs.FeatureDef f : app.features) {
                    final boolean on = Prefs.getBool(cfg, f.key, f.defaultOn);
                    card.addView(row(f.title, f.summary, on, new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            cfg.put(f.key, Prefs.getBool(cfg, f.key, true) ? "0" : "1");
                            commit();
                        }
                    }, null));
                }
            }
        }
        return card;
    }

    // ---- 设置页

    private void settingsPage(LinearLayout col) {
        LinearLayout card = card();
        sectionLabel(card, "外观");
        kv(card, "主题", p.dynamic ? "跟随系统（莫奈）" : "默认绿色", false);
        kv(card, "深色模式", p.dark ? "已开启" : "已关闭", false);
        col.addView(card);

        LinearLayout about = card();
        sectionLabel(about, "关于");
        about.addView(row("GitHub", GITHUB_URL, false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openUrl(GITHUB_URL);
            }
        }, ""));
        about.addView(row("酷安", COOLAPK_URL, false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openUrl(COOLAPK_URL);
            }
        }, ""));
        about.addView(row("开源仓库", REPO_URL, false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openUrl(REPO_URL);
            }
        }, ""));
        about.addView(row("打赏支持", "如果觉得有用，可以请我喝杯咖啡", false,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        showDonateDialog();
                    }
                }, ""));
        col.addView(about);
    }

    // ------------------------------------------------------------ 底部 tab

    private void buildTabBar() {
        tabBar.removeAllViews();
        addTab("概览", TAB_HOME, TabIcon.HOME);
        addTab("应用", TAB_APPS, TabIcon.APPS);
        addTab("设置", TAB_SETTINGS, TabIcon.SETTINGS);
    }

    private void addTab(String label, final int index, int iconType) {
        boolean sel = tab == index;

        LinearLayout item = new LinearLayout(this);
        item.setOrientation(LinearLayout.VERTICAL);
        item.setGravity(Gravity.CENTER_HORIZONTAL | Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams itlp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        item.setLayoutParams(itlp);

        // 图标 + 文字整体居中的子容器
        LinearLayout inner = new LinearLayout(this);
        inner.setOrientation(LinearLayout.VERTICAL);
        inner.setGravity(Gravity.CENTER_HORIZONTAL);
        item.addView(inner, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TabIcon icon = new TabIcon(this, p, iconType, sel);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                p.dp(this, 24), p.dp(this, 24));
        ilp.gravity = Gravity.CENTER_HORIZONTAL;
        inner.addView(icon, ilp);

        TextView t = new TextView(this);
        t.setText(label);
        t.setTextSize(11);
        t.setTextColor(sel ? p.accent : p.textSecondary);
        t.setGravity(Gravity.CENTER);
        t.setIncludeFontPadding(false);
        t.setPadding(0, p.dp(this, 4), 0, 0);
        inner.addView(t, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        item.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                tab = index;
                render();
            }
        });
        tabBar.addView(item);
    }

    // ------------------------------------------------------------ 组件

    private LinearLayout card() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(p.surface);
        bg.setCornerRadius(p.dp(this, 16));
        l.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = p.dp(this, 12);
        l.setLayoutParams(lp);
        return l;
    }

    private void sectionLabel(LinearLayout parent, String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(12.5f);
        t.setTextColor(p.textSecondary);
        t.setPadding(p.dp(this, 18), p.dp(this, 14), p.dp(this, 18), p.dp(this, 2));
        parent.addView(t);
    }

    private void kv(LinearLayout parent, String k, String v, boolean accent) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(p.dp(this, 18), p.dp(this, 11), p.dp(this, 18), p.dp(this, 11));

        TextView kt = new TextView(this);
        kt.setText(k);
        kt.setTextSize(14.5f);
        kt.setTextColor(p.textPrimary);
        kt.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        r.addView(kt);

        TextView vt = new TextView(this);
        vt.setText(v);
        vt.setTextSize(14.5f);
        vt.setTextColor(accent ? p.accent : p.textSecondary);
        r.addView(vt);

        parent.addView(r);
    }

    private void body(LinearLayout parent, String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(13);
        t.setTextColor(p.textSecondary);
        t.setLineSpacing(p.dp(this, 4), 1f);
        t.setPadding(p.dp(this, 18), p.dp(this, 4), p.dp(this, 18), p.dp(this, 4));
        parent.addView(t);
    }

    private void divider(LinearLayout parent) {
        View v = new View(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, p.dp(this, 1)));
        lp.leftMargin = p.dp(this, 18);
        lp.rightMargin = p.dp(this, 18);
        lp.topMargin = p.dp(this, 6);
        lp.bottomMargin = p.dp(this, 4);
        v.setLayoutParams(lp);
        v.setBackgroundColor(p.outline);
        parent.addView(v);
    }

    private View row(String title, String summary, boolean checked,
                     View.OnClickListener onToggle, String arrow) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(p.dp(this, 18), p.dp(this, 11), p.dp(this, 18), p.dp(this, 11));

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView t1 = new TextView(this);
        t1.setText(title);
        t1.setTextSize(14.5f);
        t1.setTextColor(p.textPrimary);
        col.addView(t1);

        if (summary != null && summary.length() > 0) {
            TextView t2 = new TextView(this);
            t2.setText(summary);
            t2.setTextSize(12);
            t2.setTextColor(p.textSecondary);
            t2.setPadding(0, p.dp(this, 2), 0, 0);
            col.addView(t2);
        }
        r.addView(col);

        if (arrow != null) {
            TextView a = new TextView(this);
            a.setText(arrow.length() == 0 ? "›" : arrow);
            a.setTextSize(20);
            a.setTextColor(p.textSecondary);
            r.addView(a);
        } else {
            final Widgets.Switch sw = new Widgets.Switch(this, p);
            sw.setChecked(checked);
            sw.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    sw.toggle();
                    if (onToggle != null) {
                        onToggle.onClick(v);
                    }
                }
            });
            r.addView(sw);
        }

        if (onToggle != null) {
            r.setOnClickListener(onToggle);
        }
        return r;
    }

    // ------------------------------------------------------------ 打赏

    private void showDonateDialog() {
        final android.app.Dialog d = new android.app.Dialog(this);
        d.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
        }

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(p.surface);
        bg.setCornerRadius(p.dp(this, 24));
        box.setBackground(bg);
        int pad = p.dp(this, 22);
        box.setPadding(pad, pad, pad, p.dp(this, 16));

        TextView title = new TextView(this);
        title.setText("打赏支持");
        title.setTextSize(19);
        title.setTypeface(title.getTypeface(), android.graphics.Typeface.BOLD);
        title.setTextColor(p.textPrimary);
        box.addView(title);

        TextView desc = new TextView(this);
        desc.setText("PureRide 完全免费、无广告。如果它替你省下了时间，欢迎随意打赏。");
        desc.setTextSize(12.5f);
        desc.setTextColor(p.textSecondary);
        desc.setLineSpacing(p.dp(this, 3), 1f);
        desc.setPadding(0, p.dp(this, 6), 0, p.dp(this, 14));
        box.addView(desc);

        // 两张收款码并排（左微信 / 右支付宝），缺图时显示占位提示
        LinearLayout qrRow = new LinearLayout(this);
        qrRow.setOrientation(LinearLayout.HORIZONTAL);
        qrRow.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.bottomMargin = p.dp(this, 12);
        qrRow.setLayoutParams(rlp);

        qrRow.addView(qrTile("微信", "donate_wechat.jpg"));
        qrRow.addView(qrTile("支付宝", "donate_alipay.jpg"));
        box.addView(qrRow);

        TextView tips = new TextView(this);
        tips.setText("支持微信 / 支付宝扫码");
        tips.setTextSize(12);
        tips.setTextColor(p.textSecondary);
        tips.setGravity(Gravity.CENTER);
        tips.setPadding(0, 0, 0, p.dp(this, 12));
        box.addView(tips);

        TextView close = new TextView(this);
        close.setText("关闭");
        close.setTextSize(15);
        close.setTextColor(p.accent);
        close.setGravity(Gravity.CENTER);
        close.setPadding(0, p.dp(this, 12), 0, p.dp(this, 8));
        close.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                d.dismiss();
            }
        });
        box.addView(close);

        d.setContentView(box);
        d.show();
        if (d.getWindow() != null) {
            d.getWindow().setLayout(
                    (int) (getResources().getDisplayMetrics().widthPixels * 0.86f),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }
    }

    /** 状态栏高度（px）。 */
    private int statusBarHeight() {
        int id = getResources().getIdentifier("status_bar_height", "dimen", "android");
        if (id > 0) {
            return getResources().getDimensionPixelSize(id);
        }
        return p.dp(this, 28);
    }

    /** 一张收款码：上方图片（或占位），下方标题。 */
    /** 一张收款码：上方净码图，下方带平台名（图片已预先裁成净码）。 */
    private View qrTile(String label, String asset) {
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER_HORIZONTAL);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = p.dp(this, 5);
        tlp.rightMargin = p.dp(this, 5);
        tile.setLayoutParams(tlp);

        FrameLayout box = new FrameLayout(this);
        android.graphics.drawable.GradientDrawable bg =
                new android.graphics.drawable.GradientDrawable();
        bg.setColor(p.surfaceHigh);
        bg.setCornerRadius(p.dp(this, 14));
        bg.setStroke(Math.max(1, p.dp(this, 1)), p.outline);
        box.setBackground(bg);
        int boxPx = p.dp(this, 132);
        tile.addView(box, new LinearLayout.LayoutParams(boxPx, boxPx));

        android.widget.ImageView iv = new android.widget.ImageView(this);
        iv.setScaleType(android.widget.ImageView.ScaleType.FIT_XY);
        android.graphics.Bitmap bmp = loadAssetBitmap(asset);
        if (bmp != null) {
            iv.setImageBitmap(bmp);
        }
        box.addView(iv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        if (bmp == null) {
            TextView hint = new TextView(this);
            hint.setText("待设置");
            hint.setTextSize(12);
            hint.setTextColor(p.textSecondary);
            hint.setGravity(Gravity.CENTER);
            box.addView(hint, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }

        TextView cap = new TextView(this);
        cap.setText(label);
        cap.setTextSize(13);
        cap.setTextColor(p.textPrimary);
        cap.setGravity(Gravity.CENTER);
        cap.setPadding(0, p.dp(this, 8), 0, 0);
        tile.addView(cap);
        return tile;
    }

    /** 从 assets 读取位图，不存在返回 null。 */
    private android.graphics.Bitmap loadAssetBitmap(String name) {
        java.io.InputStream in = null;
        try {
            in = getAssets().open(name);
            return android.graphics.BitmapFactory.decodeStream(in);
        } catch (Throwable t) {
            return null;
        } finally {
            try {
                if (in != null) {
                    in.close();
                }
            } catch (Throwable ignored) {
            }
        }
    }

    /** 用外部浏览器打开链接。 */
    private void openUrl(String url) {
        try {
            android.content.Intent i = new android.content.Intent(
                    android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url));
            i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Throwable t) {
            android.widget.Toast.makeText(this, "无法打开链接", android.widget.Toast.LENGTH_SHORT).show();
        }
    }

    // ------------------------------------------------------------ 逻辑

    private int enabledCount() {
        int n = 0;
        for (AppDefs.AppDef a : AppDefs.APPS) {
            if (Prefs.getBool(cfg, a.enableKey, true)) {
                n++;
            }
        }
        return n;
    }

    private int totalKeptTabs() {
        int n = 0;
        for (AppDefs.AppDef a : AppDefs.APPS) {
            if (Prefs.getBool(cfg, a.enableKey, true)) {
                n += keptTabs(a).size();
            }
        }
        return n;
    }

    private java.util.Set<String> keptTabs(AppDefs.AppDef app) {
        String csv = Prefs.getString(cfg, app.tabsKey, app.defaultTabsCsv());
        java.util.Set<String> out = new java.util.HashSet<>();
        for (String s : csv.split(",")) {
            if (s.trim().length() > 0) {
                out.add(s.trim());
            }
        }
        return out;
    }

    private void toggleTab(AppDefs.AppDef app, String id) {
        java.util.Set<String> kept = keptTabs(app);
        if (kept.contains(id)) {
            if (kept.size() <= 1) {
                android.widget.Toast.makeText(this, "至少要保留一个栏目",
                        android.widget.Toast.LENGTH_SHORT).show();
                return;
            }
            kept.remove(id);
        } else {
            kept.add(id);
        }
        StringBuilder sb = new StringBuilder();
        for (AppDefs.TabDef t : app.tabs) {
            if (kept.contains(t.id)) {
                if (sb.length() > 0) {
                    sb.append(',');
                }
                sb.append(t.id);
            }
        }
        cfg.put(app.tabsKey, sb.toString());
        commit();
    }

    /**
     * 淇濆瓨閰嶇疆锛屼絾涓嶉噸寤虹晫闈€俙n     *
     * 鎷ㄥ姩鐨勯偅涓紑鍏宠嚜宸卞凡缁忓垏鎹㈠ソ鐘舵€侊紱鏁撮〉閲嶅缓浼氭妸 ScrollView 鎹㈡帀锛宍n     * 鍏堟寜 y=0 鐢讳竴甯с€佸啀鎶婃粴鍔ㄤ綅缃媺鍥炴潵锛岃鎰熶笂灏辨槸涓€涓嬭交寰姈鍔ㄣ€俙n     * 闇€瑕佹敼鍙樿鏁扮粨鏋勭殑鎿嶄綔锛堟€诲紑鍏筹級鐢?commitAndRender()銆俙n     */
    private void commit() {
        Prefs.saveFor(MainActivity.this, cfg);
        Prefs.invalidateCache();
    }

    private void commitAndRender() {
        commit();
        render(true);
    }

    /** 涓ゆ鐘舵€佹槸鍚︾瓑浠凤紙鐗堟湰銆佹ā鍧楁暟銆佹縺娲绘潵婧愰兘娌″彉灏变笉閲嶅缓鐣岄潰锛夈€?*/
    private static boolean sameStatus(com.pureride.util.LsposedStatus a,
                                      com.pureride.util.LsposedStatus b) {
        if (a == null || b == null) {
            return a == b;
        }
        return a.connected == b.connected
                && a.versionCode == b.versionCode
                && a.apiVersion == b.apiVersion
                && a.installedModules == b.installedModules
                && a.enabledModules == b.enabledModules
                && eq(a.versionName, b.versionName)
                && eq(a.activatedBy, b.activatedBy);
    }

    private static boolean eq(String a, String b) {
        return a == null ? b == null : a.equals(b);
    }

    /**
     * 拉取 LSPosed 实时状态。
     *
     * 界面上的「已连接 / 未连接」、版本号、模块数全部来自 LsposedStatus.query()，
     * 不是写死的文案。每 3 秒刷新一次，LSPosed 里启用/停用后无需重进 App。
     */
    private void probeActivation() {
        queryAsync();
        refreshHandler.removeCallbacksAndMessages(null);
        refreshHandler.postDelayed(new Runnable() {
            @Override
            public void run() {
                queryAsync();
                refreshHandler.postDelayed(this, 3000);
            }
        }, 3000);
    }

    /** 查询放到子线程，避免 su 命令阻塞主线程。 */
    private void queryAsync() {
        new Thread(new Runnable() {
            @Override
            public void run() {
                final com.pureride.util.LsposedStatus st =
                        com.pureride.util.LsposedStatus.query();
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        com.pureride.util.LsposedStatus prev = status;
                        boolean wasDetecting = detecting;
                        boolean was = activated;
                        detecting = false;
                        status = st;
                        activated = st.connected;
                        if (wasDetecting || was != activated || !sameStatus(prev, st)) {
                            render(true);
                        }
                    }
                });
            }
        }, "pureride-status").start();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        refreshHandler.removeCallbacksAndMessages(null);
    }

    // ------------------------------------------------------------ tab 图标

    private static final class TabIcon extends View {
        static final int HOME = 0;
        static final int APPS = 1;
        static final int SETTINGS = 2;

        private final MonetPalette p;
        private final int type;
        private final boolean selected;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();

        TabIcon(Context c, MonetPalette p, int type, boolean selected) {
            super(c);
            this.p = p;
            this.type = type;
            this.selected = selected;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth(), h = getHeight();
            float s = Math.min(w, h);
            float cx = w / 2f, cy = h / 2f;
            paint.setColor(selected ? p.accent : p.textSecondary);
            paint.setStyle(selected ? Paint.Style.FILL : Paint.Style.STROKE);
            paint.setStrokeWidth(s * 0.1f);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            int c0 = 0, c1 = 0;
            path.reset();

            if (type == TabIcon.HOME) {
                // 房子
                path.moveTo(cx, cy - s * 0.40f);
                path.lineTo(cx + s * 0.40f, cy - s * 0.02f);
                path.lineTo(cx + s * 0.40f, cy + s * 0.36f);
                path.lineTo(cx - s * 0.40f, cy + s * 0.36f);
                path.lineTo(cx - s * 0.40f, cy - s * 0.02f);
                path.close();
            } else if (type == TabIcon.APPS) {
                // 四宫格
                float g = s * 0.17f, r = s * 0.10f;
                for (int i = 0; i < 2; i++) {
                    for (int j = 0; j < 2; j++) {
                        RectF rf = new RectF(
                                cx + (i == 0 ? -g * 2.1f : g * 0.1f),
                                cy + (j == 0 ? -g * 2.1f : g * 0.1f),
                                cx + (i == 0 ? -g * 0.1f : g * 2.1f),
                                cy + (j == 0 ? -g * 0.1f : g * 2.1f));
                        path.addRoundRect(rf, r, r, Path.Direction.CW);
                    }
                }
            } else {
                // 齿轮
                float ro = s * 0.40f, ri = s * 0.16f;
                for (int i = 0; i < 8; i++) {
                    double a = Math.PI * 2 * i / 8;
                    float x = cx + (float) Math.cos(a) * ro;
                    float y = cy + (float) Math.sin(a) * ro;
                    canvas.drawCircle(x, y, s * 0.09f, paint);
                }
                canvas.drawCircle(cx, cy, ro * 0.66f, paint);
                paint.setStyle(Paint.Style.STROKE);
                canvas.drawCircle(cx, cy, ri, paint);
                return;
            }
            canvas.drawPath(path, paint);
        }
    }
}
