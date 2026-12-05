package de.robv.android.xposed;

/** 编译期占位实现。 */
public interface IXposedHookZygoteInit {

    void initZygote(StartupParam startupParam) throws Throwable;

    final class StartupParam {
        public String modulePath;
        public boolean startsSystemServer;

        public StartupParam() {
        }
    }
}
