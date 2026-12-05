package de.robv.android.xposed;

import java.lang.reflect.Member;
import java.util.Set;

/**
 * 编译期占位实现。
 *
 * 方法签名必须与真实 Xposed API 完全一致，否则 dex 里的方法引用在
 * LSPosed 混淆后的 XposedBridge 上匹配不到，运行时报 NoSuchMethodError。
 * 特别注意：hookAllMethods / hookAllConstructors 返回 Set<Unhook>，不是单个 Unhook。
 */
public final class XposedBridge {

    public static final int XPOSED_BRIDGE_VERSION = 82;

    public static void log(String text) {
    }

    public static void log(Throwable t) {
    }

    public static XC_MethodHook.Unhook hookMethod(Member hookMethod, XC_MethodHook callback) {
        return null;
    }

    public static Set<XC_MethodHook.Unhook> hookAllMethods(Class<?> hookClass,
                                                           String methodName,
                                                           XC_MethodHook callback) {
        return null;
    }

    public static Set<XC_MethodHook.Unhook> hookAllConstructors(Class<?> hookClass,
                                                                XC_MethodHook callback) {
        return null;
    }

    public static Object getObjectField(Object obj, String fieldName) {
        return null;
    }
}
