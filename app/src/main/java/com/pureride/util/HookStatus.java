package com.pureride.util;

import android.content.Context;
import android.content.SharedPreferences;

import com.pureride.core.Prefs;

import java.net.URLDecoder;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;

/**
 * 模块 App 进程这一侧的状态仓库：存被 hook 应用报回来的激活信息与运行记录。
 *
 * 全部存在模块自己的私有 SharedPreferences（pureride_hook_status）里：
 *  - act_at_&lt;pkg&gt;   最近一次激活时间（毫秒）
 *  - act_ver_&lt;pkg&gt;  报上来的模块版本名
 *  - act_code_&lt;pkg&gt; 报上来的模块版本号
 *  - log             最近 300 条运行记录，每行 URL 编码后用 | 分隔
 *
 * 「当前版本是否已生效」= 有激活记录，且版本名与版本号和本 APK 一致。
 * 模块更新后旧版本的记录还在，但会被判为 stale（需要重新打开应用 / 重新优化）。
 */
public final class HookStatus {

    private static final String SP = "pureride_hook_status";
    private static final String KEY_LOG = "log";
    private static final String P_AT = "act_at_";
    private static final String P_VER = "act_ver_";
    private static final String P_CODE = "act_code_";

    /** 日志最多保留条数。 */
    public static final int MAX_LOG = 300;

    private HookStatus() {
    }

    /** 某个应用的激活记录。 */
    public static final class Activation {
        public final long at;
        public final String ver;
        public final int code;
        /** 是否由当前版本的模块报上来。 */
        public final boolean current;

        Activation(long at, String ver, int code, boolean current) {
            this.at = at;
            this.ver = ver;
            this.code = code;
            this.current = current;
        }

        public boolean reported() {
            return at > 0L;
        }

        /** 有记录但版本对不上：模块更新过，还没在新版本下重新激活。 */
        public boolean stale() {
            return at > 0L && !current;
        }

        public static final Activation NONE = new Activation(0L, null, 0, false);
    }

    /** 一条运行记录。 */
    public static final class Entry {
        public final long at;
        public final String pkg;
        public final String tag;
        public final String kind;
        public final String desc;

        Entry(long at, String pkg, String tag, String kind, String desc) {
            this.at = at;
            this.pkg = pkg;
            this.tag = tag;
            this.kind = kind;
            this.desc = desc;
        }
    }

    // ------------------------------------------------------------ 写入（模块 App 进程）

    /** 收到一次激活回报。 */
    public static void recordActivated(Context ctx, String pkg, String ver, int code, long at) {
        if (ctx == null || pkg == null) {
            return;
        }
        try {
            long now = at > 0L ? at : System.currentTimeMillis();
            SharedPreferences sp = ctx.getSharedPreferences(SP, Context.MODE_PRIVATE);
            long old = sp.getLong(P_AT + pkg, 0L);
            if (now >= old) {
                sp.edit()
                        .putLong(P_AT + pkg, now)
                        .putString(P_VER + pkg, ver == null ? "" : ver)
                        .putInt(P_CODE + pkg, code)
                        .commit();
            }
            appendLog(ctx, now, pkg, "PureRide", "activate",
                    "模块已加载 · v" + (ver == null ? "?" : ver) + " (" + code + ")");
        } catch (Throwable ignored) {
        }
    }

    /** 收到一条精简命中记录。 */
    public static void recordReport(Context ctx, String pkg, String tag, String kind,
                                    String desc, long at) {
        if (ctx == null || pkg == null) {
            return;
        }
        appendLog(ctx, at > 0L ? at : System.currentTimeMillis(), pkg, tag, kind, desc);
    }

    private static synchronized void appendLog(Context ctx, long at, String pkg,
                                               String tag, String kind, String desc) {
        try {
            SharedPreferences sp = ctx.getSharedPreferences(SP, Context.MODE_PRIVATE);
            String old = sp.getString(KEY_LOG, "");
            String line = enc(String.valueOf(at)) + "|" + enc(pkg) + "|" + enc(tag) + "|"
                    + enc(kind) + "|" + enc(desc);
            // 用 ArrayList 而不是 String.split，避免结尾空行 / 正则开销
            List<String> lines = new ArrayList<>();
            if (old != null && old.length() > 0) {
                String[] arr = old.split("\n");
                for (String s : arr) {
                    if (s.length() > 0) {
                        lines.add(s);
                    }
                }
            }
            lines.add(line);
            while (lines.size() > MAX_LOG) {
                lines.remove(0);
            }
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < lines.size(); i++) {
                if (i > 0) {
                    sb.append('\n');
                }
                sb.append(lines.get(i));
            }
            sp.edit().putString(KEY_LOG, sb.toString()).commit();
        } catch (Throwable ignored) {
        }
    }

    /** 清空运行记录（激活状态保留）。 */
    public static synchronized void clearLogs(Context ctx) {
        if (ctx == null) {
            return;
        }
        try {
            ctx.getSharedPreferences(SP, Context.MODE_PRIVATE)
                    .edit().remove(KEY_LOG).commit();
        } catch (Throwable ignored) {
        }
    }

    // ------------------------------------------------------------ 读取（界面进程）

    /** 某个应用的激活记录；从未回报过返回 {@link Activation#NONE}。 */
    public static Activation activation(Context ctx, String pkg) {
        if (ctx == null || pkg == null) {
            return Activation.NONE;
        }
        try {
            SharedPreferences sp = ctx.getSharedPreferences(SP, Context.MODE_PRIVATE);
            long at = sp.getLong(P_AT + pkg, 0L);
            if (at <= 0L) {
                return Activation.NONE;
            }
            String ver = sp.getString(P_VER + pkg, "");
            int code = sp.getInt(P_CODE + pkg, 0);
            boolean current = Prefs.VERSION.equals(ver) && Prefs.VERSION_CODE == code;
            return new Activation(at, ver, code, current);
        } catch (Throwable t) {
            return Activation.NONE;
        }
    }

    /** 全部运行记录，新的在前。 */
    public static List<Entry> logs(Context ctx) {
        List<Entry> out = new ArrayList<>();
        if (ctx == null) {
            return out;
        }
        try {
            String s = ctx.getSharedPreferences(SP, Context.MODE_PRIVATE)
                    .getString(KEY_LOG, "");
            if (s == null || s.length() == 0) {
                return out;
            }
            String[] lines = s.split("\n");
            for (int i = lines.length - 1; i >= 0; i--) {
                String line = lines[i];
                if (line.length() == 0) {
                    continue;
                }
                String[] p = line.split("\\|", -1);
                if (p.length < 5) {
                    continue;
                }
                long at;
                try {
                    at = Long.parseLong(dec(p[0]));
                } catch (Throwable t) {
                    at = 0L;
                }
                out.add(new Entry(at, dec(p[1]), dec(p[2]), dec(p[3]), dec(p[4])));
            }
        } catch (Throwable ignored) {
        }
        return out;
    }

    // ------------------------------------------------------------ 编解码

    private static String enc(String s) {
        try {
            return URLEncoder.encode(s == null ? "" : s, "UTF-8");
        } catch (Throwable t) {
            return s == null ? "" : s;
        }
    }

    private static String dec(String s) {
        try {
            return URLDecoder.decode(s, "UTF-8");
        } catch (Throwable t) {
            return s;
        }
    }
}
