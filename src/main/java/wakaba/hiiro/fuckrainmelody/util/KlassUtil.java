package wakaba.hiiro.fuckrainmelody.util;

import java.lang.reflect.*;
import java.util.*;

public final class KlassUtil {
    //Unsafe换对象头工具
    //你用不着，我自己的东西
    public static final Object LOOKUP = getLookup();


    private static Object getUnsafe() {
        try {
            Constructor<?> c = Class.forName("sun.misc.Unsafe").getDeclaredConstructor();
            c.setAccessible(true);
            return c.newInstance();
        } catch (Throwable e) {
            throw new RuntimeException("获取 sun.misc.Unsafe构造器失败Class.forName/getDeclaredConstructor/setAccessible/newInstance 其中一步被拦", e);
        }
    }

    private static Object getLookup() {
        try {
            Class<?> rfClass = Class.forName("sun.reflect.ReflectionFactory");
            Class<?> lookupClass = Class.forName("java.lang.invoke.MethodHandles$Lookup");
            Object factory = rfClass.getMethod("getReflectionFactory").invoke(null);
            Object serialCtor = rfClass.getMethod("newConstructorForSerialization",
                            Class.class, Constructor.class)
                    .invoke(factory, lookupClass,
                            lookupClass.getDeclaredConstructor(Class.class, Class.class, int.class));
            return ((Constructor<?>) serialCtor).newInstance(Object.class, null, -1);
        } catch (Throwable e) {
            throw new RuntimeException("获取RUSTEDLookup失败ReflectionFactory.getReflectionFactory/newConstructorForSerialization/newInstance其中一步被拦", e);
        }
    }

    static final Object UNSAFE;

    private static final Method U_ALLOCATE_INSTANCE;
    private static final Method U_GET_INT;
    private static final Method U_GET_LONG;
    private static final Method U_GET_LONG_ADDR;
    private static final Method U_ARRAY_BASE_OFFSET;
    private static final Method U_COPY_MEMORY;
    private static final Method U_STATIC_FIELD_BASE;
    private static final Method U_STATIC_FIELD_OFFSET;
    private static final Method U_OBJECT_FIELD_OFFSET;
    private static final Method U_GET_INT_VOLATILE;
    private static final Method U_PUT_INT_VOLATILE;
    private static final Method U_GET_LONG_VOLATILE;
    private static final Method U_PUT_LONG_VOLATILE;
    private static final Method U_GET_BOOLEAN_VOLATILE;
    private static final Method U_PUT_BOOLEAN_VOLATILE;
    private static final Method U_GET_BYTE_VOLATILE;
    private static final Method U_PUT_BYTE_VOLATILE;
    private static final Method U_GET_CHAR_VOLATILE;
    private static final Method U_PUT_CHAR_VOLATILE;
    private static final Method U_GET_SHORT_VOLATILE;
    private static final Method U_PUT_SHORT_VOLATILE;
    private static final Method U_GET_FLOAT_VOLATILE;
    private static final Method U_PUT_FLOAT_VOLATILE;
    private static final Method U_GET_DOUBLE_VOLATILE;
    private static final Method U_PUT_DOUBLE_VOLATILE;
    private static final Method U_GET_OBJECT_VOLATILE;
    private static final Method U_PUT_OBJECT_VOLATILE;
    private static final Method L_UNREFLECT_GETTER;
    private static final Method L_UNREFLECT_SETTER;
    private static final Method L_UNREFLECT_CONSTRUCTOR;

    static {
        try {
            Class<?> unsafeClass = Class.forName("sun.misc.Unsafe");
            Field theUnsafe = unsafeClass.getDeclaredField("theUnsafe");
            theUnsafe.setAccessible(true);
            UNSAFE = theUnsafe.get(null);

            U_ALLOCATE_INSTANCE = unsafeClass.getMethod("allocateInstance", Class.class);
            U_GET_INT = unsafeClass.getMethod("getInt", Object.class, long.class);
            U_GET_LONG = unsafeClass.getMethod("getLong", Object.class, long.class);
            U_GET_LONG_ADDR = unsafeClass.getMethod("getLong", long.class);
            U_ARRAY_BASE_OFFSET = unsafeClass.getMethod("arrayBaseOffset", Class.class);
            U_COPY_MEMORY = unsafeClass.getMethod("copyMemory", Object.class, long.class, Object.class, long.class, long.class);
            U_STATIC_FIELD_BASE = unsafeClass.getMethod("staticFieldBase", Field.class);
            U_STATIC_FIELD_OFFSET = unsafeClass.getMethod("staticFieldOffset", Field.class);
            U_OBJECT_FIELD_OFFSET = unsafeClass.getMethod("objectFieldOffset", Field.class);
            U_GET_INT_VOLATILE = unsafeClass.getMethod("getIntVolatile", Object.class, long.class);
            U_PUT_INT_VOLATILE = unsafeClass.getMethod("putIntVolatile", Object.class, long.class, int.class);
            U_GET_LONG_VOLATILE = unsafeClass.getMethod("getLongVolatile", Object.class, long.class);
            U_PUT_LONG_VOLATILE = unsafeClass.getMethod("putLongVolatile", Object.class, long.class, long.class);
            U_GET_BOOLEAN_VOLATILE = unsafeClass.getMethod("getBooleanVolatile", Object.class, long.class);
            U_PUT_BOOLEAN_VOLATILE = unsafeClass.getMethod("putBooleanVolatile", Object.class, long.class, boolean.class);
            U_GET_BYTE_VOLATILE = unsafeClass.getMethod("getByteVolatile", Object.class, long.class);
            U_PUT_BYTE_VOLATILE = unsafeClass.getMethod("putByteVolatile", Object.class, long.class, byte.class);
            U_GET_CHAR_VOLATILE = unsafeClass.getMethod("getCharVolatile", Object.class, long.class);
            U_PUT_CHAR_VOLATILE = unsafeClass.getMethod("putCharVolatile", Object.class, long.class, char.class);
            U_GET_SHORT_VOLATILE = unsafeClass.getMethod("getShortVolatile", Object.class, long.class);
            U_PUT_SHORT_VOLATILE = unsafeClass.getMethod("putShortVolatile", Object.class, long.class, short.class);
            U_GET_FLOAT_VOLATILE = unsafeClass.getMethod("getFloatVolatile", Object.class, long.class);
            U_PUT_FLOAT_VOLATILE = unsafeClass.getMethod("putFloatVolatile", Object.class, long.class, float.class);
            U_GET_DOUBLE_VOLATILE = unsafeClass.getMethod("getDoubleVolatile", Object.class, long.class);
            U_PUT_DOUBLE_VOLATILE = unsafeClass.getMethod("putDoubleVolatile", Object.class, long.class, double.class);
            U_GET_OBJECT_VOLATILE = unsafeClass.getMethod("getObjectVolatile", Object.class, long.class);
            U_PUT_OBJECT_VOLATILE = unsafeClass.getMethod("putObjectVolatile", Object.class, long.class, Object.class);

            Class<?> lookupClass = Class.forName("java.lang.invoke.MethodHandles$Lookup");
            L_UNREFLECT_GETTER = lookupClass.getMethod("unreflectGetter", Field.class);
            L_UNREFLECT_SETTER = lookupClass.getMethod("unreflectSetter", Field.class);
            L_UNREFLECT_CONSTRUCTOR = lookupClass.getMethod("unreflectConstructor", Constructor.class);
        } catch (Throwable e) {
            throw new ExceptionInInitializerError(e);
        }
    }


    public static void setKlass(Object target, Class<?> klass) throws Throwable {
        if (target == null) {
            throw new NullPointerException("setKlass:target为null 无法替换为"
                    + (klass == null ? "<null>" : klass.getName()) + " ，调用链请查栈");
        }
        if (klass == null) {
            throw new NullPointerException("setKlass:klass为null target当前类型 "
                    + target.getClass().getName() + " ");
        }
        String oldName = target.getClass().getName();
        if (target.getClass() == klass) {
            return;
        }
        Object proxy = U_ALLOCATE_INSTANCE.invoke(UNSAFE, klass);
        Object[] holder = new Object[]{target};
        int arrBase = (int) U_ARRAY_BASE_OFFSET.invoke(UNSAFE, Object[].class);
        int bufBase = (int) U_ARRAY_BASE_OFFSET.invoke(UNSAFE, long[].class);
        long markObj = (long) U_GET_LONG.invoke(UNSAFE, target, 0L);
        long address = -1L;
        int compressed = (int) U_GET_INT.invoke(UNSAFE, holder, arrBase);
        long candidate = (compressed & 0xFFFFFFFFL) << 3;
        if (looksLikePointer(candidate) && markAt(candidate) == markObj) {
            address = candidate;
        } else {
            long full = (long) U_GET_LONG.invoke(UNSAFE, holder, arrBase);
            if (!looksLikePointer(full) || markAt(full) != markObj) {
                throw new IllegalStateException("setKlass 对象地址解码失败: "
                    + "compressed=0x" + Integer.toHexString(compressed)
                    + " narrowAddr=0x" + Long.toHexString(candidate)
                    + " full=0x" + Long.toHexString(full)
                    + " mark(obj)=0x" + Long.toHexString(markObj)
                    + "，target=" + oldName);
            }
            address = full;
        }
        long headerBefore = (long) U_GET_LONG_ADDR.invoke(UNSAFE, address + 8L);
        int narrowWord = (int) U_GET_INT.invoke(UNSAFE, proxy, 8L);
        long fullWord = (long) U_GET_LONG.invoke(UNSAFE, proxy, 8L);
        long[] words = {narrowWord & 0xFFFFFFFFL, fullWord};
        int[] sizes = {4, 8};
        Throwable last = null;
        for (int attempt = 0; attempt < sizes.length; attempt++) {
            int size = sizes[attempt];
            long word = words[attempt];
            if (size == 4) {
                U_COPY_MEMORY.invoke(UNSAFE, new int[]{(int) word}, (int) U_ARRAY_BASE_OFFSET
                    .invoke(UNSAFE, int[].class), null, address + 8L, 4L);
            } else {
                U_COPY_MEMORY.invoke(UNSAFE, new long[]{word}, bufBase, null, address + 8L, 8L);
            }
            if (target.getClass() == klass) {
                return;
            }
            U_COPY_MEMORY.invoke(UNSAFE, new long[]{headerBefore}, bufBase, null, address + 8L, 8L);
            last = new IllegalStateException("宽度 " + size + "B 写完 getClass() 仍是 "
                + target.getClass().getName());
        }
        throw new IllegalStateException("setKlass 两种 klass 宽度都试过了（窄 4B / 全宽 8B）均不生效："
            + oldName + " -> " + klass.getName() + "，objAddr=0x" + Long.toHexString(address)
            + "，header=0x" + Long.toHexString(headerBefore)
            + (last == null ? "" : "，最后一次：" + last.getMessage()), last);
    }

    private static boolean looksLikePointer(long value) {
        return value > 0x10000L && value < 0x00007FFFFFFFFFFFL;
    }

    private static long markAt(long address) {
        try {
            if (!looksLikePointer(address)) {
                return -1L;
            }
            return (long) U_GET_LONG_ADDR.invoke(UNSAFE, address);
        } catch (Throwable outOfBounds) {
            return -1L;
        }
    }

    public static <T> List<T> copyList(List<T> old) {
        try {
            return new ArrayList<>(old);
        } catch (Throwable var2) {
            @SuppressWarnings("unchecked")
            List<T> result = (List<T>) copy(old);
            return result;
        }
    }

    public static <K, V> Map<K, V> copyMap(Map<K, V> old) {
        try {
            return new HashMap<>(old);
        } catch (Throwable var2) {
            @SuppressWarnings("unchecked")
            Map<K, V> result = (Map<K, V>) copy(old);
            return result;
        }
    }

    @SuppressWarnings("unchecked")
    public static <T> T copy(T original) {
        if (original == null) {
            return null;
        }
        Class<?> clazz = original.getClass();
        if (clazz.isPrimitive() || clazz == Boolean.class || clazz == Byte.class ||
                clazz == Character.class || clazz == Short.class || clazz == Integer.class ||
                clazz == Long.class || clazz == Float.class || clazz == Double.class ||
                clazz == String.class) {
            return original;
        }
        return (T) copy(original, clazz);
    }

    @SuppressWarnings("unchecked")
    public static <S, T extends S> T copy(S original, Class<?> exClass) {
        if (original == null) {
            return null;
        }
        if (exClass.isArray()) {
            int length = Array.getLength(original);
            Object newArray = Array.newInstance(exClass.getComponentType(), length);
            System.arraycopy(original, 0, newArray, 0, length);
            return (T) newArray;
        }
        try {
            T copy = (T) U_ALLOCATE_INSTANCE.invoke(UNSAFE, exClass);
            copyFields(original, copy);
            return copy;
        } catch (Throwable var4) {
            throw new Error(var4);
        }
    }

    public static Set<Field> getFields(Class<?> clazz) {
        Set<Field> fields = new HashSet<>();
        for (Class<?> current = clazz; current != Object.class; current = current.getSuperclass()) {
            Field[] declaredFields = current.getDeclaredFields();
            for (Field field : declaredFields) {
                fields.add(field);
            }
        }
        return fields;
    }

    public static void copyFields(Object old, Object next) {
        Map<String, Object> oldFieldMap = new HashMap<>();
        for (Field field : getFields(old.getClass())) {
            try {
                if (!Modifier.isStatic(field.getModifiers())) {
                    oldFieldMap.put(field.getName(), getField(old, field));
                }
            } catch (Throwable e) {
            }
        }

        for (Field field : getFields(next.getClass())) {
            if (oldFieldMap.containsKey(field.getName()) && !Modifier.isStatic(field.getModifiers())) {
                Object obj = oldFieldMap.get(field.getName());
                if (obj != null) {
                    setField(next, field, obj);
                }
            }
        }
    }

    public static Object getField(Object target, Field f) {
        boolean isStatic = target instanceof Class;
        try {
            java.lang.invoke.MethodHandle getter = (java.lang.invoke.MethodHandle) L_UNREFLECT_GETTER.invoke(LOOKUP, f);
            return isStatic ? getter.invoke() : getter.invoke(target);
        } catch (Throwable e) {
            try {
                Object base = isStatic ? U_STATIC_FIELD_BASE.invoke(UNSAFE, f) : target;
                long offset = isStatic ? (long) U_STATIC_FIELD_OFFSET.invoke(UNSAFE, f) : (long) U_OBJECT_FIELD_OFFSET.invoke(UNSAFE, f);
                switch (f.getType().getName()) {
                    case "int":
                        return U_GET_INT_VOLATILE.invoke(UNSAFE, base, offset);
                    case "long":
                        return U_GET_LONG_VOLATILE.invoke(UNSAFE, base, offset);
                    case "boolean":
                        return U_GET_BOOLEAN_VOLATILE.invoke(UNSAFE, base, offset);
                    case "byte":
                        return U_GET_BYTE_VOLATILE.invoke(UNSAFE, base, offset);
                    case "char":
                        return U_GET_CHAR_VOLATILE.invoke(UNSAFE, base, offset);
                    case "short":
                        return U_GET_SHORT_VOLATILE.invoke(UNSAFE, base, offset);
                    case "float":
                        return U_GET_FLOAT_VOLATILE.invoke(UNSAFE, base, offset);
                    case "double":
                        return U_GET_DOUBLE_VOLATILE.invoke(UNSAFE, base, offset);
                    default:
                        return U_GET_OBJECT_VOLATILE.invoke(UNSAFE, base, offset);
                }
            } catch (Throwable ex) {
                e.addSuppressed(ex);
                return null;
            }
        }
    }

    public static Object setField(Object target, Field f, Object value) {
        boolean isStatic = target instanceof Class;
        Object old = getField(target, f);
        try {
            java.lang.invoke.MethodHandle setter = (java.lang.invoke.MethodHandle) L_UNREFLECT_SETTER.invoke(LOOKUP, f);
            if (target instanceof Class) {
                setter.invoke(value);
            } else {
                setter.invoke(target, value);
            }
        } catch (Throwable e) {
            try {
                Object base = isStatic ? U_STATIC_FIELD_BASE.invoke(UNSAFE, f) : target;
                long offset = isStatic ? (long) U_STATIC_FIELD_OFFSET.invoke(UNSAFE, f) : (long) U_OBJECT_FIELD_OFFSET.invoke(UNSAFE, f);
                switch (f.getType().getName()) {
                    case "int":
                        U_PUT_INT_VOLATILE.invoke(UNSAFE, base, offset, value);
                        break;
                    case "long":
                        U_PUT_LONG_VOLATILE.invoke(UNSAFE, base, offset, value);
                        break;
                    case "boolean":
                        U_PUT_BOOLEAN_VOLATILE.invoke(UNSAFE, base, offset, value);
                        break;
                    case "byte":
                        U_PUT_BYTE_VOLATILE.invoke(UNSAFE, base, offset, value);
                        break;
                    case "char":
                        U_PUT_CHAR_VOLATILE.invoke(UNSAFE, base, offset, value);
                        break;
                    case "short":
                        U_PUT_SHORT_VOLATILE.invoke(UNSAFE, base, offset, value);
                        break;
                    case "float":
                        U_PUT_FLOAT_VOLATILE.invoke(UNSAFE, base, offset, value);
                        break;
                    case "double":
                        U_PUT_DOUBLE_VOLATILE.invoke(UNSAFE, base, offset, value);
                        break;
                    default:
                        U_PUT_OBJECT_VOLATILE.invoke(UNSAFE, base, offset, value);
                        break;
                }
            } catch (Throwable ex) {
                e.addSuppressed(ex);
            }
        }
        return old;
    }



}
