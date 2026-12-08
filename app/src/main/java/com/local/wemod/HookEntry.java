package com.local.wemod;

import android.app.Application;
import android.content.Context;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.IXposedHookZygoteInit;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

public class HookEntry implements IXposedHookLoadPackage, IXposedHookZygoteInit {

    public static final String TAG = "WeMod";
    public static volatile ClassLoader mmLoader;
    public static volatile String modulePath;

    @Override
    public void initZygote(StartupParam p) {
        modulePath = p.modulePath;
    }

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lp) {
        if (!"com.tencent.mm".equals(lp.packageName)) return;

        XposedHelpers.findAndHookMethod(Application.class, "attach", Context.class,
                new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        Context ctx = (Context) param.args[0];
                        ClassLoader cl = ctx.getClassLoader();
                        if (cl == null) return;
                        mmLoader = cl;

                        Rules.load(ctx);

                        Class<?> msg = ClassFinder.findMessageInfo(cl);
                        if (msg == null) {
                            XposedBridge.log(TAG + " [!] MessageInfo not found");
                            return;
                        }
                        XposedBridge.log(TAG + " [+] MessageInfo = " + msg.getName());
                        MessageHook.install(msg, cl);
                    }
                });
    }
}
