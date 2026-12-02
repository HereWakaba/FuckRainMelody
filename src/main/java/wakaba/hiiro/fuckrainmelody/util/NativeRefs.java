package wakaba.hiiro.fuckrainmelody.util;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;


final class NativeRefs {
    private static final String TAG = "[native]";

    private static volatile int envRc = Integer.MIN_VALUE;

    private NativeRefs() {
    }

    static boolean available() {
        if (!NativeLibrary.ensureLoaded()) {
            return false;
        }
        if (envRc == Integer.MIN_VALUE) {
            synchronized (NativeRefs.class) {
                if (envRc == Integer.MIN_VALUE) {
                    int rc = envRc();
                    envRc = rc;
                    System.out.println(TAG + " jvmtiRc=" + rc
                            + (rc == 0 ? "getloadedclasses=true" : "getloadedclasses=false"));
                }
            }
        }
        return true;
    }

    static boolean canEnumerate() {
        return available() && envRc == 0;
    }

    static Class<?>[] loadedStaticClasses() {
        if (!available() || envRc != 0) {
            return loadedClasses();
        }
        try {
            Class<?>[] classes = loadedStaticClasses0();
            return classes != null && classes.length > 0 ? classes : loadedClasses();
        } catch (Throwable error) {
            System.out.println(TAG + " 静态类枚举异常: " + error);
            return loadedClasses();
        }
    }

    static Class<?>[] loadedClasses() {
        if (!available()) {
            return null;
        }
        try {
            return loadedClasses0();
        } catch (Throwable error) {
            System.out.println(TAG + " 类枚举异常: " + error);
            return null;
        }
    }

    static Object[] findReferrers(Object[] targets) {
        if (!available() || targets == null || targets.length == 0) {
            return null;
        }
        try {
            return findReferrers0(targets);
        } catch (Throwable error) {
            System.out.println(TAG + " 反向引用异常: " + error);
            return null;
        }
    }

    static Object read(Object holder, Field field) {
        if (!available()) {
            return null;
        }
        try {
            if (Modifier.isStatic(field.getModifiers())) {
                return readStatic(field.getDeclaringClass(), field);
            }
            return readInstance(holder, field);
        } catch (Throwable ignored) {
            return null;
        }
    }

    static boolean write(Object holder, Field field, Object value) {
        if (!available()) {
            return false;
        }
        try {
            if (Modifier.isStatic(field.getModifiers())) {
                return writeStatic(field.getDeclaringClass(), field, value);
            }
            return writeInstance(holder, field, value);
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static native int envRc();

    private static native Class<?>[] loadedClasses0();

    private static native Class<?>[] loadedStaticClasses0();

    private static native Object[] findReferrers0(Object[] targets);

    private static native boolean writeStatic(Class<?> owner, Field field, Object value);

    private static native boolean writeInstance(Object holder, Field field, Object value);

    private static native Object readStatic(Class<?> owner, Field field);

    private static native Object readInstance(Object holder, Field field);
}
