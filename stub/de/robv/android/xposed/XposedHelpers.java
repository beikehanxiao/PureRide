package de.robv.android.xposed;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.Set;

/** 编译期占位实现。 */
public final class XposedHelpers {

    private static final Set<String> sClasses = new HashSet<String>();
    private static final Set<String> sMethods = new HashSet<String>();
    private static final Set<String> sCtors = new HashSet<String>();
    private static final Set<String> sFields = new HashSet<String>();

    private XposedHelpers() {
    }

    public static XC_MethodHook.Unhook findAndHookMethod(Class<?> clazz, String methodName,
            Object... parameterTypesAndCallback) {
        throw new RuntimeException("stub");
    }

    public static XC_MethodHook.Unhook findAndHookMethod(String className, ClassLoader classLoader,
            String methodName, Object... parameterTypesAndCallback) {
        throw new RuntimeException("stub");
    }

    public static XC_MethodHook.Unhook findAndHookConstructor(Class<?> clazz, Object... parameterTypesAndCallback) {
        throw new RuntimeException("stub");
    }

    public static java.util.Set<XC_MethodHook.Unhook> hookAllMethods(Class<?> hookClass, String methodName, XC_MethodHook callback) {
        throw new RuntimeException("stub");
    }

    public static java.util.Set<XC_MethodHook.Unhook> hookAllConstructors(Class<?> hookClass, XC_MethodHook callback) {
        throw new RuntimeException("stub");
    }

    public static XC_MethodHook.Unhook findAndHookMethod(Class<?> clazz, String methodName, Class<?>[] parameterTypes,
            XC_MethodHook callback) {
        throw new RuntimeException("stub");
    }

    public static Class<?> findClass(String className, ClassLoader classLoader) {
        throw new RuntimeException("stub");
    }

    public static Class<?> findClassIfExists(String className, ClassLoader classLoader) {
        throw new RuntimeException("stub");
    }

    public static Object newInstance(Class<?> clazz, Object... args) {
        throw new RuntimeException("stub");
    }

    public static Object callMethod(Object obj, String methodName, Object... args) {
        throw new RuntimeException("stub");
    }

    public static Object callMethod(Object obj, String methodName, Class<?>[] parameterTypes, Object... args) {
        throw new RuntimeException("stub");
    }

    public static Object callStaticMethod(Class<?> clazz, String methodName, Object... args) {
        throw new RuntimeException("stub");
    }

    public static Object getObjectField(Object obj, String fieldName) {
        throw new RuntimeException("stub");
    }

    public static Object getStaticObjectField(Class<?> clazz, String fieldName) {
        throw new RuntimeException("stub");
    }

    public static void setObjectField(Object obj, String fieldName, Object value) {
        throw new RuntimeException("stub");
    }

    public static void setBooleanField(Object obj, String fieldName, boolean value) {
        throw new RuntimeException("stub");
    }

    public static boolean getBooleanField(Object obj, String fieldName) {
        throw new RuntimeException("stub");
    }

    public static int getIntField(Object obj, String fieldName) {
        throw new RuntimeException("stub");
    }

    public static Method findMethodExact(Class<?> clazz, String methodName, Object... parameterTypes) {
        throw new RuntimeException("stub");
    }

    public static Field findField(Class<?> clazz, String fieldName) {
        throw new RuntimeException("stub");
    }

    public static Constructor<?> findConstructorExact(Class<?> clazz, Object... parameterTypes) {
        throw new RuntimeException("stub");
    }
}
