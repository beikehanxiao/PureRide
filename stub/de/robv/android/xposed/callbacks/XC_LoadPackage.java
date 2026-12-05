package de.robv.android.xposed.callbacks;

/** 编译期占位实现（与真实 API 的包路径一致）。 */
public final class XC_LoadPackage {

    private XC_LoadPackage() {
    }

    public static final class LoadPackageParam {
        public String packageName;
        public ClassLoader classLoader;
        public String processName;
        public boolean isFirstApplication;

        public LoadPackageParam() {
        }
    }
}
