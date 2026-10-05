package mchorse.bbs_mod.utils;

import java.lang.reflect.Field;

public class UnsafeUtils
{
    public static Object getField(Object object, Field field) throws ReflectiveOperationException
    {
        Class<?> type = Class.forName("sun.misc.Unsafe");
        Field singleton = type.getDeclaredField("theUnsafe");

        singleton.setAccessible(true);

        Object unsafe = singleton.get(null);
        long offset = (Long) type.getMethod("objectFieldOffset", Field.class).invoke(unsafe, field);

        return type.getMethod("getObject", Object.class, long.class).invoke(unsafe, object, offset);
    }
}
