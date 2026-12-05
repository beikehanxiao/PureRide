package com.pureride.util;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;

/**
 * 激活标记。
 *
 * 被 hook 的应用进程在 hook 安装成功后写入一个时间戳文件，
 * PureRide 界面读取该文件判断 LSPosed 是否真的生效。
 *
 * 为什么不直接读 LSPosed 的配置库：/data/adb/lspd/config/*.db 属主 root、权限 600，
 * 普通应用读不到；而模块自己的 UI 进程又不在 hook 作用域内，加载不到 Xposed 类。
 * 「hook 写过标记」是唯一既真实又可观测的信号。
 */
public final class ActivationMark {

    /**
     * 标记路径。
     *
     * 不能放在 /sdcard/Android/data/com.pureride/files/ 下：
     * 该目录属主是模块自己的 UID，被 hook 的应用（不同 UID）写进去后
     * 文件属主会变成那个应用的 UID、权限 660，模块再读就会失败。
     * 改放 /sdcard 根目录下的公共文件，任何应用都能读写。
     */
    /**
     * 标记目录。
     *
     * 不能写单一文件：/sdcard 属于分区存储，模块与被 hook 的应用 UID 不同，
     * 互写会因属主/权限失败。改成「每个进程写自己的文件」，
     * 文件名带包名，模块 UI 只读目录列表判断「有没有任何应用成功激活过」。
     * 目录用 /sdcard/Android/data/<模块包>/files/，模块自身有权创建与读取。
     */
    /**
     * 标记目录。
     *
     * 必须选「模块和被 hook 的应用都能读写」的位置：
     *  - /sdcard/Android/data/<模块包>/files 属主是模块 UID，别的应用写不进去；
     *  - /data/local/tmp 权限 0711，非 shell 写不进去；
     *  - /sdcard/Download 是共享存储，任何应用可建文件。
     * 因此统一放 Download 下的专用子目录。
     */
    public static final String DIR = "/sdcard/Download/PureRide";

    private ActivationMark() {
    }

    /** 由被 hook 的进程调用，记录一次成功激活。 */
    public static void touch(String pkg) {
        OutputStreamWriter w = null;
        try {
            File dir = new File(DIR);
            if (!dir.exists()) {
                dir.mkdirs();
            }
            File f = new File(dir, "act_" + pkg.replace('.', '_') + ".ts");
            w = new OutputStreamWriter(new FileOutputStream(f), "UTF-8");
            w.write(pkg);
            w.write("\n");
            w.write(String.valueOf(System.currentTimeMillis()));
            w.write("\n");
            w.write("m=" + com.pureride.core.Prefs.VERSION);
            w.flush();
            w.close();
            w = null;
            makeReadable(f);
        } catch (Throwable ignored) {
        } finally {
            try {
                if (w != null) {
                    w.close();
                }
            } catch (Throwable ignored) {
            }
        }
    }

    /** 是否曾经成功激活，返回最近激活的应用包名。 */
    public static String read() {
        try {
            File dir = new File(DIR);
            File[] list = dir.listFiles();
            if (list == null) {
                return null;
            }
            long best = 0;
            String bestPkg = null;
            for (File f : list) {
                String n = f.getName();
                if (!n.startsWith("act_") || !n.endsWith(".ts")) {
                    continue;
                }
                if (f.lastModified() > best) {
                    best = f.lastModified();
                    bestPkg = n.substring(4, n.length() - 3).replace('_', '.');
                }
            }
            return bestPkg;
        } catch (Throwable t) {
            return null;
        }
    }

    /**
     * 写 LSPosed 状态快照，供 UI 无需 root 也能读到版本号等信息。
     * 路径 /data/local/tmp 对 shell 组可读，被 hook 的应用进程通常可写。
     */
    public static void writeSnapshot(String pkg) {
        java.io.FileOutputStream fos = null;
        try {
            java.io.File dir = new java.io.File(DIR);
            if (!dir.exists()) {
                dir.mkdirs();
            }
            java.io.File f = new java.io.File(dir, "lsposed.txt");
            StringBuilder sb = new StringBuilder();
            sb.append("active=1\n");
            sb.append("activated_by=").append(pkg).append('\n');
            sb.append("at=").append(System.currentTimeMillis()).append('\n');
            // LSPosed 版本：从 module.prop 读
            String[] prop = readProp(
                    "/data/adb/modules/zygisk_lsposed/module.prop");
            if (prop != null) {
                sb.append("lsposed_version=").append(prop[0]).append('\n');
                sb.append("lsposed_version_code=").append(prop[1]).append('\n');
            }
            sb.append("api_version=").append(com.pureride.core.Prefs.API_VERSION).append('\n');
            fos = new java.io.FileOutputStream(f);
            fos.write(sb.toString().getBytes("UTF-8"));
            fos.flush();
            fos.close();
            fos = null;
            makeReadable(f);
        } catch (Throwable ignored) {
        } finally {
            try {
                if (fos != null) {
                    fos.close();
                }
            } catch (Throwable ignored) {
            }
        }
    }

    /**
     * 让其他应用也能读该文件。
     *
     * 被 hook 的应用与 PureRide 的 UID 不同，写出来的文件默认 660，
     * 对方读不到；这里尝试 chmod 444（有 root 时直接成功，
     * 没有 root 时退化为 setReadable 尽力而为）。
     */
    private static void makeReadable(java.io.File f) {
        try {
            f.setReadable(true, false);
        } catch (Throwable ignored) {
        }
        try {
            Runtime.getRuntime().exec(new String[]{
                    "su", "-c", "chmod 444 " + f.getAbsolutePath()}).waitFor();
        } catch (Throwable ignored) {
        }
    }

    /** 读 module.prop 的 version / versionCode。 */
    private static String[] readProp(String path) {
        java.io.BufferedReader r = null;
        try {
            r = new java.io.BufferedReader(new java.io.InputStreamReader(
                    new java.io.FileInputStream(path), "UTF-8"));
            String ver = null, code = null;
            String line;
            while ((line = r.readLine()) != null) {
                int i = line.indexOf('=');
                if (i <= 0) {
                    continue;
                }
                String k = line.substring(0, i).trim();
                String v = line.substring(i + 1).trim();
                if ("version".equals(k)) {
                    ver = v;
                } else if ("versionCode".equals(k)) {
                    code = v;
                }
            }
            if (ver != null) {
                return new String[]{ver, code == null ? "0" : code};
            }
        } catch (Throwable ignored) {
        } finally {
            try {
                if (r != null) {
                    r.close();
                }
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    /** 是否已激活（任意作用域内应用成功加载过模块）。 */
    public static boolean isActivated() {
        return read() != null;
    }
}
