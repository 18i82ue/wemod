package com.local.wemod;

import android.content.Context;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

import de.robv.android.xposed.XposedBridge;

public final class Rules {

    static volatile boolean enabled = true;
    static volatile boolean displayMode = false;
    static volatile boolean logOriginal = true;

    static final Map<String, JSONObject> talkers = new HashMap<>();

    private Rules() {}

    static void load(Context ctx) {
        talkers.clear();
        String raw = null;

        File hot = new File(ctx.getFilesDir(), "wemod_rules.json");
        if (hot.exists()) raw = readFile(hot);
        if (raw == null || raw.trim().isEmpty()) raw = readAsset(ctx, "rules.json");
        if (raw == null) {
            XposedBridge.log(HookEntry.TAG + " [!] rules empty");
            return;
        }

        try {
            JSONObject o = new JSONObject(raw);
            enabled = o.optBoolean("enabled", true);
            displayMode = o.optBoolean("displayMode", false);
            logOriginal = o.optBoolean("logOriginal", true);

            JSONObject t = o.optJSONObject("talkers");
            if (t != null) {
                for (Iterator<String> it = t.keys(); it.hasNext(); ) {
                    String k = it.next();
                    JSONObject v = t.optJSONObject(k);
                    if (v != null) talkers.put(k, v);
                }
            }
            XposedBridge.log(HookEntry.TAG + " [+] rules loaded " + talkers.size()
                    + ", enabled=" + enabled + ", displayMode=" + displayMode);
        } catch (Throwable e) {
            XposedBridge.log(e);
        }
    }

    static String rewrite(String talker, String content) {
        if (!enabled) return null;

        JSONObject r = talkers.get(talker);
        if (r == null) r = talkers.get("*");
        if (r == null) return null;

        String mode = r.optString("mode", "append");
        try {
            switch (mode) {
                case "append": {
                    String t = r.optString("text", "");
                    return t.isEmpty() ? null : content + t;
                }
                case "prefix": {
                    String t = r.optString("text", "");
                    return t.isEmpty() ? null : t + content;
                }
                case "replace": {
                    String find = r.optString("find", "");
                    if (!find.isEmpty() && !content.contains(find)) return null;
                    return r.optString("replace", content);
                }
                case "regex": {
                    String find = r.optString("find", "");
                    if (find.isEmpty()) return null;
                    if (!content.matches("(?s).*" + find + ".*")) return null;
                    return content.replaceAll(find, r.optString("replace", ""));
                }
                case "fake":
                    return r.optString("text", content);
                default:
                    return null;
            }
        } catch (Throwable e) {
            XposedBridge.log(e);
            return null;
        }
    }

    static int asType(String talker) {
        JSONObject r = talkers.get(talker);
        if (r == null) r = talkers.get("*");
        return r == null ? 0 : r.optInt("asType", 0);
    }

    private static String readAsset(Context ctx, String name) {
        try (InputStream is = ctx.getAssets().open(name)) {
            return readAll(is);
        } catch (Throwable t) {
            XposedBridge.log(t);
            return null;
        }
    }

    private static String readFile(File f) {
        try (InputStream is = new FileInputStream(f)) {
            return readAll(is);
        } catch (Throwable t) {
            XposedBridge.log(t);
            return null;
        }
    }

    private static String readAll(InputStream is) {
        try {
            BufferedReader br = new BufferedReader(new InputStreamReader(is, "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) sb.append(line).append('\n');
            return sb.toString();
        } catch (Throwable t) {
            XposedBridge.log(t);
            return null;
        }
    }
}
