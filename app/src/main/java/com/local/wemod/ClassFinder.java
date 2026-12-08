package com.local.wemod;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;

import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

public final class ClassFinder {

    private ClassFinder() {}

    public static Class<?> findMessageInfo(ClassLoader cl) {
        String[] known = {
                "com.tencent.mm.storage.bd", "com.tencent.mm.storage.bf",
                "com.tencent.mm.storage.bg", "com.tencent.mm.storage.bc",
                "com.tencent.mm.storage.bh", "com.tencent.mm.storage.be"
        };
        for (String n : known) {
            Class<?> k = verify(cl, n);
            if (k != null) return k;
        }

        List<String> names = allClassNames(cl);
        XposedBridge.log(HookEntry.TAG + " [*] dex classes = " + names.size());
        for (String n : names) {
            if (!n.startsWith("com.tencent.mm.storage.")) continue;
            Class<?> k = verify(cl, n);
            if (k != null) return k;
        }
        return null;
    }

    private static Class<?> verify(ClassLoader cl, String name) {
        try {
            Class<?> k = Class.forName(name, false, cl);
            Field id = k.getDeclaredField("field_msgId");
            Field talker = k.getDeclaredField("field_talker");
            Method get = k.getDeclaredMethod("getContent");
            Method set = k.getDeclaredMethod("setContent", String.class);
            if (id.getType() != long.class) return null;
            if (get.getReturnType() != String.class) return null;
            if (talker.getType() != String.class) return null;
            if (set.getReturnType() != void.class) return null;
            return k;
        } catch (Throwable ignored) {
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    public static List<String> allClassNames(ClassLoader cl) {
        List<String> out = new ArrayList<>(65536);
        try {
            Object pathList = XposedHelpers.getObjectField(cl, "pathList");
            Object[] elements = (Object[]) XposedHelpers.getObjectField(pathList, "dexElements");
            for (Object e : elements) {
                Object dexFile = XposedHelpers.getObjectField(e, "dexFile");
                if (dexFile == null) continue;
                Enumeration<String> en = (Enumeration<String>) XposedHelpers.callMethod(dexFile, "entries");
                if (en == null) continue;
                while (en.hasMoreElements()) out.add(en.nextElement());
            }
        } catch (Throwable t) {
            XposedBridge.log(t);
        }
        return out;
    }
}
