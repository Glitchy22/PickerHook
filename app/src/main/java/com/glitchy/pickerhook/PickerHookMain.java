package com.glitchy.pickerhook;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Build;
import android.os.Bundle;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

public class PickerHookMain implements IXposedHookLoadPackage {

    private static final String TAG = "PickerHook";
    private static final String SELF_PACKAGE = "com.glitchy.pickerhook";
    private static final String DOCUMENTS_UI = "com.android.documentsui";
    private static final String ROOT_CONFIG_PATH = "/data/local/tmp/pickerhook.conf";

    private static final List<String> DEFAULT_TARGETS = Arrays.asList(
            "ru.zdevs.zarchiver.pro",
            "ru.zdevs.zarchiver"
    );

    private static final class Config {
        final List<String> targets;
        final boolean bypassMedia;

        Config(List<String> targets, boolean bypassMedia) {
            this.targets = targets;
            this.bypassMedia = bypassMedia;
        }
    }

    @Override
    public void handleLoadPackage(final XC_LoadPackage.LoadPackageParam lpparam) throws Throwable {
        if (lpparam == null || lpparam.packageName == null) return;
        String pkg = lpparam.packageName;

        Config cfg = loadConfig(lpparam.classLoader);
        if (pkg.equals(SELF_PACKAGE) || pkg.equals(DOCUMENTS_UI) || cfg.targets.contains(pkg)) {
            return;
        }

        XC_MethodHook intentHook = new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (param.args == null || param.args.length == 0) return;
                if (!(param.args[0] instanceof Intent)) return;

                Config liveCfg = loadConfig(lpparam.classLoader);
                Context ctx = (param.thisObject instanceof Context) ? (Context) param.thisObject : null;
                Intent original = (Intent) param.args[0];
                Intent redirected = rewriteIntent(ctx, original, pkg, liveCfg);
                if (redirected != null) {
                    param.args[0] = redirected;
                }
            }
        };

        hookQuietly(Context.class, "startActivity", new Class<?>[]{Intent.class}, intentHook);
        hookQuietly(Context.class, "startActivity", new Class<?>[]{Intent.class, Bundle.class}, intentHook);
        hookQuietly(Activity.class, "startActivityForResult", new Class<?>[]{Intent.class, int.class}, intentHook);
        hookQuietly(Activity.class, "startActivityForResult", new Class<?>[]{Intent.class, int.class, Bundle.class}, intentHook);
    }

    private Config loadConfig(ClassLoader cl) {
        String content = readFileQuietly(new File(ROOT_CONFIG_PATH));
        if (content == null) {
            content = readFileQuietly(new File("/data/data/" + SELF_PACKAGE + "/files/pickerhook.conf"));
        }

        List<String> targets = new ArrayList<>(DEFAULT_TARGETS);
        boolean bypassMedia = true;

        if (content != null) {
            for (String line : content.split("\\r?\\n")) {
                if (line.startsWith("bypass=")) {
                    bypassMedia = "1".equals(line.substring("bypass=".length()).trim());
                } else if (line.startsWith("targets=")) {
                    String raw = line.substring("targets=".length()).trim();
                    List<String> parsed = new ArrayList<>();
                    for (String part : raw.split(",")) {
                        String p = part.trim();
                        if (!p.isEmpty() && !parsed.contains(p)) parsed.add(p);
                    }
                    if (!parsed.isEmpty()) targets = parsed;
                }
            }
        }
        return new Config(targets, bypassMedia);
    }

    private String readFileQuietly(File file) {
        if (file == null || !file.exists() || !file.canRead()) return null;
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line).append('\n');
            }
            return sb.toString();
        } catch (Throwable t) {
            return null;
        }
    }

    private void hookQuietly(Class<?> clazz, String methodName, Class<?>[] sig, XC_MethodHook hook) {
        try {
            Object[] params = new Object[sig.length + 1];
            System.arraycopy(sig, 0, params, 0, sig.length);
            params[sig.length] = hook;
            XposedHelpers.findAndHookMethod(clazz, methodName, params);
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": hook skip " + clazz.getSimpleName() + "." + methodName + " -> " + t.getMessage());
        }
    }

    private Intent rewriteIntent(Context ctx, Intent intent, String callerPkg, Config cfg) {
        if (intent == null) return null;

        String action = intent.getAction();
        if (Intent.ACTION_CHOOSER.equals(action)) {
            Intent inner = extractExtraIntent(intent, Intent.EXTRA_INTENT);
            Intent rewrittenInner = rewriteSinglePicker(ctx, inner, callerPkg, cfg);
            if (rewrittenInner != null) {
                Intent copy = new Intent(intent);
                copy.putExtra(Intent.EXTRA_INTENT, rewrittenInner);
                return copy;
            }
            return null;
        }

        return rewriteSinglePicker(ctx, intent, callerPkg, cfg);
    }

    private Intent extractExtraIntent(Intent chooserIntent, String key) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                return chooserIntent.getParcelableExtra(key, Intent.class);
            }
            @SuppressWarnings("deprecation")
            Intent legacy = chooserIntent.getParcelableExtra(key);
            return legacy;
        } catch (Throwable t) {
            return null;
        }
    }

    private Intent rewriteSinglePicker(Context ctx, Intent intent, String callerPkg, Config cfg) {
        if (intent == null) return null;

        String action = intent.getAction();
        boolean isPickerAction = Intent.ACTION_GET_CONTENT.equals(action)
                || Intent.ACTION_OPEN_DOCUMENT.equals(action)
                || Intent.ACTION_OPEN_DOCUMENT_TREE.equals(action)
                || Intent.ACTION_CREATE_DOCUMENT.equals(action);

        boolean targetsDocumentsUi = intent.getComponent() != null
                && DOCUMENTS_UI.equals(intent.getComponent().getPackageName());

        if (!isPickerAction && !targetsDocumentsUi) {
            return null;
        }

        if (cfg.bypassMedia && !targetsDocumentsUi && isMediaMime(intent)) {
            return null;
        }

        String chosenTarget = resolveTargetPackage(ctx, intent, action, cfg.targets);
        if (chosenTarget == null) {
            return null;
        }

        Intent candidate = new Intent(intent);
        candidate.setComponent(null);
        candidate.setPackage(chosenTarget);

        XposedBridge.log(TAG + ": " + callerPkg + " (" + action + ", type=" + intent.getType() + ") -> " + chosenTarget);
        return candidate;
    }

    private boolean isMediaMime(Intent intent) {
        String type = intent.getType();
        if (type != null) {
            String lower = type.toLowerCase(Locale.ROOT);
            if (lower.startsWith("image/") || lower.startsWith("video/")) {
                return true;
            }
        }
        String[] mimeTypes = intent.getStringArrayExtra(Intent.EXTRA_MIME_TYPES);
        if (mimeTypes != null && mimeTypes.length > 0) {
            for (String m : mimeTypes) {
                if (m == null) return false;
                String lower = m.toLowerCase(Locale.ROOT);
                if (!lower.startsWith("image/") && !lower.startsWith("video/")) {
                    return false;
                }
            }
            return true;
        }
        return false;
    }

    private String resolveTargetPackage(Context ctx, Intent intent, String action, List<String> targets) {
        if (ctx == null) return targets.isEmpty() ? null : targets.get(0);

        PackageManager pm;
        try {
            pm = ctx.getPackageManager();
        } catch (Throwable t) {
            return targets.isEmpty() ? null : targets.get(0);
        }

        for (String target : targets) {
            try {
                Intent probe = new Intent(intent);
                probe.setComponent(null);
                probe.setPackage(target);

                List<ResolveInfo> matches;
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    matches = pm.queryIntentActivities(probe, PackageManager.ResolveInfoFlags.of(0));
                } else {
                    @SuppressWarnings("deprecation")
                    List<ResolveInfo> legacy = pm.queryIntentActivities(probe, 0);
                    matches = legacy;
                }

                if (matches != null && !matches.isEmpty()) {
                    return target;
                }
            } catch (Throwable ignored) {
            }
        }

        XposedBridge.log(TAG + ": no target matched for " + action + ", fallback");
        return null;
    }
}
