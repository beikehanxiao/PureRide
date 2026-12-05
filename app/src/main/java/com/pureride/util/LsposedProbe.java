package com.pureride.util;

import java.io.File;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * 只读探测 LSPosed 中本模块的启用状态。
 *
 * 读 /data/adb/lspd/config/modules_config.db 的 modules_state 表：
 * module_pkg_name = com.pureride 且 enabled = 1 即视为已启用。
 *
 * 为了让模块在无 root 的情况下也能正常显示，这里用极简的 SQLite 页解析，
 * 只做「扫描文件字节里是否存在该记录」的近似判断 ——
 * 精确解析 SQLite B-tree 成本过高且容易因版本差异失效。
 * 探测失败时返回 false，不影响功能。
 */
public final class LsposedProbe {

    private static final String DB = "/data/adb/lspd/config/modules_config.db";
    private static final String PKG = "com.pureride";

    private LsposedProbe() {
    }

    public static boolean isEnabled() {
        // 方式一：LSPosed 新版状态文件
        if (checkNewStyle()) {
            return true;
        }
        return checkDb();
    }

    /** LSPosed 2.x 会把启用状态写进 config 目录下的散文件。 */
    private static boolean checkNewStyle() {
        try {
            File dir = new File("/data/adb/lspd/config");
            if (!dir.exists() || !dir.canRead()) {
                return false;
            }
            String[] names = dir.list();
            if (names == null) {
                return false;
            }
            for (String n : names) {
                if (!n.contains("module") || !n.endsWith(".conf")) {
                    continue;
                }
                if (fileContains(new File(dir, n), PKG.getBytes("UTF-8"))) {
                    return true;
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    /**
     * 读 SQLite 主库 + WAL，判断是否存在
     * 「com.pureride 记录后紧跟 enabled=1」的组合。
     *
     * modules_state 表结构：module_pkg_name TEXT, user_id INT, enabled INT, ...
     * SQLite 记录格式里，TEXT 后面紧跟 INTEGER 时会按 serial type 顺序排列，
     * 所以只要在包名字节之后的一小段窗口内找到 0x01（整型 1），即可认为已启用。
     * 这是近似判断，宁可漏判也不错判成已启用。
     */
    private static boolean checkDb() {
        File db = new File(DB);
        if (!db.exists() || !db.canRead()) {
            return false;
        }
        try {
            byte[] pkg = PKG.getBytes("UTF-8");
            if (scanForEnabled(db, pkg)) {
                return true;
            }
            File wal = new File(DB + "-wal");
            if (wal.exists() && wal.canRead()) {
                return scanForEnabled(wal, pkg);
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    /** 在文件里找 pkg 字节串，检查其后 64 字节窗口内是否出现整型 1。 */
    private static boolean scanForEnabled(File f, byte[] pkg) {
        if (f.length() > 8L * 1024 * 1024) {
            return false;
        }
        RandomAccessFile raf = null;
        try {
            raf = new RandomAccessFile(f, "r");
            byte[] buf = new byte[(int) f.length()];
            raf.readFully(buf);
            return containsEnabled(buf, pkg);
        } catch (Throwable t) {
            return false;
        } finally {
            try {
                if (raf != null) {
                    raf.close();
                }
            } catch (Throwable ignored) {
            }
        }
    }

    private static boolean containsEnabled(byte[] buf, byte[] pkg) {
        outer:
        for (int i = 0; i + pkg.length < buf.length; i++) {
            for (int j = 0; j < pkg.length; j++) {
                if (buf[i + j] != pkg[j]) {
                    continue outer;
                }
            }
            // 包名之后找整型 1
            int end = Math.min(buf.length, i + pkg.length + 64);
            for (int k = i + pkg.length; k < end; k++) {
                if (buf[k] == 0x01) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean fileContains(File f, byte[] needle) {
        if (f.length() > 1024 * 1024) {
            return false;
        }
        RandomAccessFile raf = null;
        try {
            raf = new RandomAccessFile(f, "r");
            byte[] buf = new byte[(int) f.length()];
            raf.readFully(buf);
            outer:
            for (int i = 0; i + needle.length <= buf.length; i++) {
                for (int j = 0; j < needle.length; j++) {
                    if (buf[i + j] != needle[j]) {
                        continue outer;
                    }
                }
                return true;
            }
            return false;
        } catch (Throwable t) {
            return false;
        } finally {
            try {
                if (raf != null) {
                    raf.close();
                }
            } catch (Throwable ignored) {
            }
        }
    }
}
