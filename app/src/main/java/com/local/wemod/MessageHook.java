package com.local.wemod;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

public final class MessageHook {

    private static final ThreadLocal<Boolean> BUSY = new ThreadLocal<>();

    private MessageHook() {}

    static void install(Class<?> msgCls, ClassLoader cl) {
        hookSetContent(msgCls);
        hookGetContent(msgCls);
    }

    private static void hookSetContent(Class<?> msgCls) {
        try {
            XposedHelpers.findAndHookMethod(msgCls, "setContent", String.class,
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam p) {
                            if (BUSY.get() != null) return;
                            if (!Rules.enabled) return;

                            Object self = p.thisObject;
                            String in = (String) p.args[0];
                            if (in == null || in.isEmpty()) return;

                            String talker = talkerOf(self);
                            if (talker == null) return;
                            if (outgoing(self)) return;

                            String out = Rules.rewrite(talker, in);
                            if (out == null || out.equals(in)) return;

                            BUSY.set(Boolean.TRUE);
                            try {
                                if (Rules.logOriginal) {
                                    XposedBridge.log(HookEntry.TAG + " [hit] " + talker
                                            + " | " + shortLog(in) + " => " + shortLog(out));
                                }
                                p.args[0] = out;

                                int asType = Rules.asType(talker);
                                if (asType != 0) {
                                    try {
                                        XposedHelpers.callMethod(self, "setType", asType);
                                    } catch (Throwable t) {
                                        try {
                                            XposedHelpers.setIntField(self, "field_type", asType);
                                        } catch (Throwable ignored) {}
                                    }
                                }
                            } finally {
                                BUSY.set(null);
                            }
                        }
                    });
            XposedBridge.log(HookEntry.TAG + " [+] hooked setContent");
        } catch (Throwable t) {
            XposedBridge.log(t);
        }
    }

    private static void hookGetContent(Class<?> msgCls) {
        try {
            XposedHelpers.findAndHookMethod(msgCls, "getContent", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    if (BUSY.get() != null) return;
                    if (!Rules.enabled || !Rules.displayMode) return;

                    Object self = p.thisObject;
                    String in = (String) p.result;
                    if (in == null || in.isEmpty()) return;
                    if (outgoing(self)) return;

                    String talker = talkerOf(self);
                    if (talker == null) return;

                    String out = Rules.rewrite(talker, in);
                    if (out == null || out.equals(in)) return;

                    BUSY.set(Boolean.TRUE);
                    try {
                        p.result = out;
                    } finally {
                        BUSY.set(null);
                    }
                }
            });
            XposedBridge.log(HookEntry.TAG + " [+] hooked getContent (display only)");
        } catch (Throwable t) {
            XposedBridge.log(t);
        }
    }

    static String talkerOf(Object msg) {
        try {
            Object v = XposedHelpers.callMethod(msg, "getTalker");
            return v == null ? null : (String) v;
        } catch (Throwable t) {
            try {
                return (String) XposedHelpers.getObjectField(msg, "field_talker");
            } catch (Throwable ignored) {
                return null;
            }
        }
    }

    static boolean outgoing(Object msg) {
        try {
            Object v = XposedHelpers.callMethod(msg, "isSend");
            return v != null && (Boolean) v;
        } catch (Throwable t) {
            try {
                return XposedHelpers.getIntField(msg, "field_isSend") == 1;
            } catch (Throwable ignored) {
                return false;
            }
        }
    }

    private static String shortLog(String s) {
        if (s == null) return "null";
        s = s.replace('\n', ' ');
        return s.length() <= 40 ? s : s.substring(0, 40) + "...";
    }
}
