//noinspection package.mismatch
package io.github.glitchy22.pickerhook;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.SpannableStringBuilder;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class MainActivity extends Activity {

    public static final String PREFS_NAME = "pickerhook_prefs";
    public static final String KEY_TARGETS = "target_packages";
    public static final String KEY_BYPASS_MEDIA = "bypass_media";
    public static final String KEY_SHOW_ALL_APPS = "show_all_apps";
    public static final String ROOT_CONFIG_PATH = "/data/local/tmp/pickerhook.conf";

    private static final int BG_BLACK = Color.parseColor("#050706");
    private static final int CARD_BG = Color.parseColor("#0D1310");
    private static final int CARD_SELECTED = Color.parseColor("#13261B");
    private static final int BORDER_DIM = Color.parseColor("#1D3326");
    private static final int NEON_GREEN = Color.parseColor("#00FF7F");
    private static final int TEXT_MAIN = Color.parseColor("#E6F4EC");
    private static final int TEXT_MUTED = Color.parseColor("#7D9988");

    private static final class AppEntry {
        final String label;
        final String packageName;
        Drawable icon;

        AppEntry(String label, String packageName, Drawable icon) {
            this.label = label;
            this.packageName = packageName;
            this.icon = icon;
        }
    }

    private final List<AppEntry> allApps = new ArrayList<>();
    private final List<AppEntry> fileManagerApps = new ArrayList<>();

    private String selectedPackage = "";

    private LinearLayout listContainer;
    private TextView selectedSummary;
    private TextView statusText;
    private CheckBox showAllAppsBox;
    private CheckBox bypassMediaBox;
    private EditText searchInput;
    private volatile boolean appsLoaded = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        try {
            if (getActionBar() != null) getActionBar().hide();
        } catch (Throwable ignored) {
        }

        try {
            Window w = getWindow();
            w.setStatusBarColor(BG_BLACK);
            w.setNavigationBarColor(BG_BLACK);
        } catch (Throwable ignored) {
        }

        final SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        loadSavedSelection(prefs);

        int pad = dp(14);

        LinearLayout screen = new LinearLayout(this);
        screen.setOrientation(LinearLayout.VERTICAL);
        screen.setBackgroundColor(BG_BLACK);
        screen.setFitsSystemWindows(true);
        screen.setPadding(pad, dp(16), pad, dp(14));

        TextView title = new TextView(this);
        title.setText("PICKERHOOK // TARGETS");
        title.setTextColor(NEON_GREEN);
        title.setTextSize(19f);
        title.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        screen.addView(title);

        statusText = new TextView(this);
        refreshConfigStatus();
        statusText.setTextSize(11f);
        statusText.setTypeface(Typeface.MONOSPACE);
        statusText.setSingleLine(true);
        statusText.setEllipsize(TextUtils.TruncateAt.END);
        statusText.setPadding(0, dp(3), 0, dp(8));
        screen.addView(statusText);

        searchInput = new EditText(this);
        searchInput.setHint("Search app or package...");
        searchInput.setTextColor(TEXT_MAIN);
        searchInput.setHintTextColor(TEXT_MUTED);
        searchInput.setTypeface(Typeface.MONOSPACE);
        searchInput.setTextSize(13f);
        searchInput.setSingleLine(true);
        searchInput.setBackground(makeInputBg());
        searchInput.setPadding(dp(12), dp(10), dp(12), dp(10));
        searchInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (appsLoaded) renderAppList();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });
        screen.addView(searchInput);

        selectedSummary = new TextView(this);
        selectedSummary.setTextColor(TEXT_MUTED);
        selectedSummary.setTextSize(11f);
        selectedSummary.setTypeface(Typeface.MONOSPACE);
        selectedSummary.setMaxLines(2);
        selectedSummary.setEllipsize(TextUtils.TruncateAt.END);
        selectedSummary.setPadding(dp(2), dp(7), dp(2), dp(6));
        screen.addView(selectedSummary);

        ScrollView listScroll = new ScrollView(this);
        listScroll.setBackground(makeCardBg(BORDER_DIM, CARD_BG));
        LinearLayout.LayoutParams scrollLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
        );
        listScroll.setLayoutParams(scrollLp);

        listContainer = new LinearLayout(this);
        listContainer.setOrientation(LinearLayout.VERTICAL);
        listContainer.setPadding(dp(8), dp(8), dp(8), dp(8));
        listScroll.addView(listContainer);
        screen.addView(listScroll);

        LinearLayout bottomCard = new LinearLayout(this);
        bottomCard.setOrientation(LinearLayout.VERTICAL);
        bottomCard.setBackground(makeCardBg(BORDER_DIM, CARD_BG));
        bottomCard.setPadding(dp(12), dp(10), dp(12), dp(12));
        LinearLayout.LayoutParams bottomLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        bottomLp.topMargin = dp(10);
        bottomCard.setLayoutParams(bottomLp);

        showAllAppsBox = new CheckBox(this);
        showAllAppsBox.setText("Show all installed apps (fallback)");
        showAllAppsBox.setTextColor(TEXT_MAIN);
        showAllAppsBox.setTypeface(Typeface.MONOSPACE);
        showAllAppsBox.setTextSize(12f);
        showAllAppsBox.setChecked(prefs.getBoolean(KEY_SHOW_ALL_APPS, false));
        showAllAppsBox.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                prefs.edit().putBoolean(KEY_SHOW_ALL_APPS, isChecked).apply();
                if (appsLoaded) renderAppList();
            }
        });
        bottomCard.addView(showAllAppsBox);

        bypassMediaBox = new CheckBox(this);
        bypassMediaBox.setText("Bypass media pickers (image/*, video/*)");
        bypassMediaBox.setTextColor(TEXT_MAIN);
        bypassMediaBox.setTypeface(Typeface.MONOSPACE);
        bypassMediaBox.setTextSize(12f);
        bypassMediaBox.setChecked(prefs.getBoolean(KEY_BYPASS_MEDIA, true));
        bottomCard.addView(bypassMediaBox);

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(46)
        );
        rowLp.topMargin = dp(8);
        btnRow.setLayoutParams(rowLp);

        Button clearBtn = new Button(this);
        clearBtn.setText("CLEAR");
        clearBtn.setTextColor(TEXT_MAIN);
        clearBtn.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        clearBtn.setTextSize(12f);
        clearBtn.setPadding(dp(6), 0, dp(6), 0);
        clearBtn.setBackground(makeCardBg(NEON_GREEN, CARD_BG));
        LinearLayout.LayoutParams clearLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 0.30f);
        clearLp.setMarginEnd(dp(8));
        clearBtn.setLayoutParams(clearLp);
        clearBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                selectedPackage = "";
                prefs.edit().remove(KEY_TARGETS).apply();
                deleteLocalConfig();
                deleteRootConfig();
                refreshConfigStatus();
                if (appsLoaded) renderAppList();
                else updateSummary();
                Toast.makeText(MainActivity.this, "Target & config cleared", Toast.LENGTH_SHORT).show();
            }
        });
        btnRow.addView(clearBtn);

        Button saveBtn = new Button(this);
        saveBtn.setText("SAVE CONFIG");
        saveBtn.setTextColor(BG_BLACK);
        saveBtn.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        saveBtn.setTextSize(12f);
        saveBtn.setPadding(dp(8), 0, dp(8), 0);
        saveBtn.setBackground(makePrimaryBtnBg());
        LinearLayout.LayoutParams saveLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 0.70f);
        saveBtn.setLayoutParams(saveLp);
        saveBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String target = selectedPackage != null ? selectedPackage.trim() : "";
                boolean bypass = bypassMediaBox.isChecked();

                prefs.edit()
                        .putString(KEY_TARGETS, target)
                        .putBoolean(KEY_BYPASS_MEDIA, bypass)
                        .apply();

                String payload = "bypass=" + (bypass ? "1" : "0") + "\ntargets=" + target + "\n";
                boolean rootOk = writeRootConfig(payload);
                boolean localOk = writeLocalConfig(payload);
                refreshConfigStatus();

                Toast.makeText(
                        MainActivity.this,
                        rootOk ? "Root config saved" : (localOk ? "Local saved (root failed)" : "Save failed"),
                        Toast.LENGTH_LONG
                ).show();
            }
        });
        btnRow.addView(saveBtn);

        bottomCard.addView(btnRow);
        screen.addView(bottomCard);

        setContentView(screen);
        showLoadingState();
        startAsyncAppLoad();
    }

    private void showLoadingState() {
        if (listContainer == null) return;
        listContainer.removeAllViews();
        TextView loading = new TextView(this);
        loading.setText("Loading apps...");
        loading.setTextColor(TEXT_MUTED);
        loading.setTypeface(Typeface.MONOSPACE);
        loading.setTextSize(12f);
        loading.setPadding(dp(10), dp(18), dp(10), dp(18));
        listContainer.addView(loading);
        updateSummary();
    }

    private void startAsyncAppLoad() {
        appsLoaded = false;
        new Thread(new Runnable() {
            @Override
            public void run() {
                loadInstalledApps();
                appsLoaded = true;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (!isFinishing()) {
                            renderAppList();
                        }
                    }
                });
            }
        }, "PickerHook-AppLoader").start();
    }

    private void loadSavedSelection(SharedPreferences prefs) {
        if (!prefs.contains(KEY_TARGETS)) {
            selectedPackage = "";
            return;
        }
        String raw = prefs.getString(KEY_TARGETS, "");
        if (raw == null) {
            selectedPackage = "";
            return;
        }
        selectedPackage = raw.split(",")[0].trim();
    }

    private void loadInstalledApps() {
        PackageManager pm = getPackageManager();
        Set<String> detectedManagers = new HashSet<>();

        Intent q = new Intent(Intent.ACTION_GET_CONTENT);
        q.addCategory(Intent.CATEGORY_OPENABLE);
        q.setType("*/*");
        List<ResolveInfo> list = queryActivitiesCompat(pm, q);
        for (ResolveInfo ri : list) {
            if (ri.activityInfo != null && ri.activityInfo.packageName != null) {
                detectedManagers.add(ri.activityInfo.packageName);
            }
        }

        detectedManagers.addAll(Arrays.asList(
                "ru.zdevs.zarchiver.pro",
                "ru.zdevs.zarchiver",
                "com.mixplorer",
                "com.mixplorer.silver",
                "pl.solidexplorer2",
                "com.cxinventor.file.explorer",
                "com.alphainventor.filemanager",
                "me.zhanghai.android.files",
                "com.android.documentsui"
        ));

        List<ApplicationInfo> apps = getInstalledAppsCompat(pm);
        List<AppEntry> builtAll = new ArrayList<>();
        List<AppEntry> builtManagers = new ArrayList<>();

        for (ApplicationInfo ai : apps) {
            if (ai == null || ai.packageName == null) continue;
            if (ai.packageName.equals(getPackageName())) continue;

            String label;
            try {
                CharSequence cs = pm.getApplicationLabel(ai);
                label = cs != null ? cs.toString().trim() : ai.packageName;
                if (label.isEmpty()) label = ai.packageName;
            } catch (Throwable t) {
                label = ai.packageName;
            }

            boolean isManager = detectedManagers.contains(ai.packageName);
            Drawable icon = null;
            if (isManager) {
                try {
                    icon = pm.getApplicationIcon(ai);
                } catch (Throwable t) {
                    icon = null;
                }
            }

            AppEntry entry = new AppEntry(label, ai.packageName, icon);
            builtAll.add(entry);
            if (isManager) {
                builtManagers.add(entry);
            }
        }

        Comparator<AppEntry> byName = new Comparator<AppEntry>() {
            @Override
            public int compare(AppEntry a, AppEntry b) {
                return a.label.compareToIgnoreCase(b.label);
            }
        };
        Collections.sort(builtAll, byName);
        Collections.sort(builtManagers, byName);

        synchronized (allApps) {
            allApps.clear();
            allApps.addAll(builtAll);
            fileManagerApps.clear();
            fileManagerApps.addAll(builtManagers);
        }
    }

    private List<ResolveInfo> queryActivitiesCompat(PackageManager pm, Intent intent) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                return pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0));
            }
            @SuppressWarnings("deprecation")
            List<ResolveInfo> res = pm.queryIntentActivities(intent, 0);
            return res != null ? res : Collections.<ResolveInfo>emptyList();
        } catch (Throwable t) {
            return Collections.<ResolveInfo>emptyList();
        }
    }

    private List<ApplicationInfo> getInstalledAppsCompat(PackageManager pm) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                return pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0));
            }
            @SuppressWarnings("deprecation")
            List<ApplicationInfo> res = pm.getInstalledApplications(0);
            return res != null ? res : Collections.<ApplicationInfo>emptyList();
        } catch (Throwable t) {
            return Collections.<ApplicationInfo>emptyList();
        }
    }

    private void renderAppList() {
        listContainer.removeAllViews();

        boolean showAll = showAllAppsBox != null && showAllAppsBox.isChecked();
        String query = searchInput != null
                ? searchInput.getText().toString().trim().toLowerCase(Locale.ROOT)
                : "";

        List<AppEntry> source;
        synchronized (allApps) {
            source = new ArrayList<>(showAll ? allApps : fileManagerApps);
        }
        int shown = 0;

        for (final AppEntry entry : source) {
            if (!query.isEmpty()) {
                boolean matchLabel = entry.label.toLowerCase(Locale.ROOT).contains(query);
                boolean matchPkg = entry.packageName.toLowerCase(Locale.ROOT).contains(query);
                if (!matchLabel && !matchPkg) continue;
            }
            listContainer.addView(makeAppRow(entry));
            shown++;
        }

        if (shown == 0) {
            TextView empty = new TextView(this);
            empty.setText(showAll
                    ? "No matching apps found."
                    : "No file managers detected. Enable 'Show all installed apps' below.");
            empty.setTextColor(TEXT_MUTED);
            empty.setTypeface(Typeface.MONOSPACE);
            empty.setTextSize(12f);
            empty.setPadding(dp(10), dp(18), dp(10), dp(18));
            listContainer.addView(empty);
        }

        updateSummary();
    }

    private View makeAppRow(final AppEntry entry) {
        final boolean selected = entry.packageName.equals(selectedPackage);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(10), dp(9), dp(10), dp(9));
        row.setBackground(makeCardBg(selected ? NEON_GREEN : BORDER_DIM, selected ? CARD_SELECTED : BG_BLACK));

        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        rowLp.bottomMargin = dp(6);
        row.setLayoutParams(rowLp);

        if (entry.icon == null) {
            try {
                entry.icon = getPackageManager().getApplicationIcon(entry.packageName);
            } catch (Throwable ignored) {
            }
        }

        ImageView iconView = new ImageView(this);
        int iconSize = dp(34);
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(iconSize, iconSize);
        iconLp.setMarginEnd(dp(10));
        iconView.setLayoutParams(iconLp);
        if (entry.icon != null) {
            iconView.setImageDrawable(entry.icon);
        }
        row.addView(iconView);

        TextView textCol = new TextView(this);
        LinearLayout.LayoutParams txtLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        txtLp.setMarginEnd(dp(8));
        textCol.setLayoutParams(txtLp);
        textCol.setTextColor(TEXT_MAIN);
        textCol.setTextSize(13f);
        textCol.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        textCol.setMaxLines(2);
        textCol.setEllipsize(TextUtils.TruncateAt.END);

        String pkgLine = "\n(" + entry.packageName + ")";
        SpannableStringBuilder ssb = new SpannableStringBuilder();
        ssb.append(entry.label);
        int pkgStart = ssb.length();
        ssb.append(pkgLine);
        ssb.setSpan(new RelativeSizeSpan(0.78f), pkgStart, ssb.length(), 0);
        ssb.setSpan(new ForegroundColorSpan(TEXT_MUTED), pkgStart, ssb.length(), 0);
        textCol.setText(ssb);
        row.addView(textCol);

        TextView badge = new TextView(this);
        badge.setText(selected ? "ON" : "OFF");
        badge.setTextColor(selected ? NEON_GREEN : TEXT_MUTED);
        badge.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        badge.setTextSize(12f);
        badge.setMinWidth(dp(32));
        badge.setGravity(Gravity.END);
        row.addView(badge);

        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (entry.packageName.equals(selectedPackage)) {
                    selectedPackage = "";
                } else {
                    selectedPackage = entry.packageName;
                }
                renderAppList();
            }
        });

        return row;
    }

    private void updateSummary() {
        if (selectedSummary == null) return;
        if (selectedPackage == null || selectedPackage.trim().isEmpty()) {
            selectedSummary.setText("Target: none (default picker fallback)");
        } else {
            selectedSummary.setText("Target: " + selectedPackage);
        }
    }

    private void refreshConfigStatus() {
        if (statusText == null) return;
        boolean exists = new File(ROOT_CONFIG_PATH).exists();
        statusText.setText(exists
                ? "ROOT CONFIG: ACTIVE"
                : "ROOT CONFIG: NOT WRITTEN");
        statusText.setTextColor(exists ? NEON_GREEN : TEXT_MUTED);
    }

    private GradientDrawable makeCardBg(int strokeColor, int fillColor) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(fillColor);
        gd.setCornerRadius(dp(10));
        gd.setStroke(dp(1), strokeColor);
        return gd;
    }

    private GradientDrawable makeInputBg() {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(CARD_BG);
        gd.setCornerRadius(dp(10));
        gd.setStroke(dp(1), NEON_GREEN);
        return gd;
    }

    private GradientDrawable makePrimaryBtnBg() {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(NEON_GREEN);
        gd.setCornerRadius(dp(10));
        return gd;
    }

    private boolean writeLocalConfig(String payload) {
        try {
            File f = new File(getFilesDir(), "pickerhook.conf");
            try (FileOutputStream fos = new FileOutputStream(f, false)) {
                fos.write(payload.getBytes(StandardCharsets.UTF_8));
            }
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private void deleteLocalConfig() {
        try {
            File f = new File(getFilesDir(), "pickerhook.conf");
            if (f.exists()) {
                //noinspection ResultOfMethodCallIgnored
                f.delete();
            }
        } catch (Throwable ignored) {
        }
    }

    private boolean writeRootConfig(String payload) {
        Process p = null;
        try {
            String escaped = payload.replace("'", "'\\''");
            String cmd = "mkdir -p /data/local/tmp && printf '%s' '" + escaped + "' > "
                    + ROOT_CONFIG_PATH + " && chmod 0644 " + ROOT_CONFIG_PATH;
            p = new ProcessBuilder("su", "-c", cmd).redirectErrorStream(true).start();
            return p.waitFor() == 0;
        } catch (Throwable t) {
            return false;
        } finally {
            if (p != null) p.destroy();
        }
    }

    private void deleteRootConfig() {
        Process p = null;
        try {
            p = new ProcessBuilder("su", "-c", "rm -f " + ROOT_CONFIG_PATH)
                    .redirectErrorStream(true)
                    .start();
            p.waitFor();
        } catch (Throwable ignored) {
        } finally {
            if (p != null) p.destroy();
        }
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
