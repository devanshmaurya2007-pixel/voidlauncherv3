package com.void_launcher;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.*;
import android.util.TypedValue;
import java.util.*;

/**
 * AppPickerActivity
 * ─────────────────
 * Shows all installed, launchable apps as B&W icon + name grid.
 * User taps to select. Confirm = saves to SharedPrefs + sets lock flag.
 * After lock, this screen can never be shown again.
 */
public class AppPickerActivity extends Activity {

    // Packages to hide from the picker (system / already in core)
    private static final Set<String> HIDDEN = new HashSet<>(Arrays.asList(
        "com.void_launcher",
        "com.android.dialer", "com.samsung.android.dialer",
        "com.android.contacts", "com.samsung.android.contacts",
        "com.google.android.apps.photos", "com.sec.android.gallery3d",
        "com.android.camera2", "com.sec.android.app.camera",
        "com.android.settings",
        "com.topjohnwu.magisk"
    ));

    private final List<AppItem> appItems     = new ArrayList<>();
    private final Set<String>   selectedPkgs = new HashSet<>();
    private GridView grid;
    private AppAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Check lock — should never reach here if locked, but double-check
        SharedPreferences prefs = getSharedPreferences(MainActivity.PREFS, MODE_PRIVATE);
        if (prefs.getBoolean(MainActivity.KEY_LOCKED, false)) {
            Toast.makeText(this, "Already locked.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setContentView(R.layout.activity_picker);

        // Pre-load previously saved apps as selected
        String saved = prefs.getString(MainActivity.KEY_APPS, "");
        if (!saved.isEmpty()) selectedPkgs.addAll(Arrays.asList(saved.split("\\|")));

        loadApps();

        grid    = findViewById(R.id.app_grid);
        adapter = new AppAdapter();
        grid.setAdapter(adapter);
        grid.setOnItemClickListener((parent, view, pos, id) -> {
            String pkg = appItems.get(pos).pkg;
            if (selectedPkgs.contains(pkg)) selectedPkgs.remove(pkg);
            else                             selectedPkgs.add(pkg);
            adapter.notifyDataSetChanged();
        });

        TextView confirmBtn = findViewById(R.id.confirm_btn);
        confirmBtn.setOnClickListener(v -> confirmAndLock());

        TextView cancelBtn = findViewById(R.id.cancel_btn);
        cancelBtn.setOnClickListener(v -> finish());
    }

    // ── Load all installed user-launchable apps ──────────
    private void loadApps() {
        PackageManager pm = getPackageManager();
        Intent mainIntent = new Intent(Intent.ACTION_MAIN, null);
        mainIntent.addCategory(Intent.CATEGORY_LAUNCHER);

        List<android.content.pm.ResolveInfo> infos = pm.queryIntentActivities(mainIntent, 0);
        // Sort alphabetically
        infos.sort((a, b) -> a.loadLabel(pm).toString()
                               .compareToIgnoreCase(b.loadLabel(pm).toString()));

        for (android.content.pm.ResolveInfo info : infos) {
            String pkg = info.activityInfo.packageName;
            if (HIDDEN.contains(pkg)) continue;
            AppItem item = new AppItem();
            item.pkg   = pkg;
            item.label = info.loadLabel(pm).toString();
            item.icon  = MainActivity.toGrayscale(
                            MainActivity.drawableToBitmap(info.loadIcon(pm)));
            appItems.add(item);
        }
    }

    // ── Save + lock ──────────────────────────────────────
    private void confirmAndLock() {
        StringBuilder sb = new StringBuilder();
        for (String pkg : selectedPkgs) {
            if (sb.length() > 0) sb.append("|");
            sb.append(pkg);
        }

        getSharedPreferences(MainActivity.PREFS, MODE_PRIVATE)
            .edit()
            .putString(MainActivity.KEY_APPS, sb.toString())
            .putBoolean(MainActivity.KEY_LOCKED, true)
            .apply();

        // Notify MainActivity to rebuild list
        sendBroadcast(new Intent("com.void_launcher.STUDY_UPDATED"));

        // Run root freeze now with updated list
        RootManager.freezeAllExcept(this);

        Toast.makeText(this, "Study apps locked. This cannot be changed.", Toast.LENGTH_LONG).show();
        finish();
    }

    // ── Data model ───────────────────────────────────────
    static class AppItem {
        String pkg, label;
        android.graphics.Bitmap icon;
    }

    // ── Grid adapter ─────────────────────────────────────
    class AppAdapter extends BaseAdapter {
        @Override public int getCount()              { return appItems.size(); }
        @Override public Object getItem(int pos)     { return appItems.get(pos); }
        @Override public long getItemId(int pos)     { return pos; }

        @Override
        public View getView(int pos, View convertView, ViewGroup parent) {
            LinearLayout cell;
            ImageView icon;
            TextView label;
            View check;

            if (convertView == null) {
                cell = new LinearLayout(AppPickerActivity.this);
                cell.setOrientation(LinearLayout.VERTICAL);
                cell.setGravity(android.view.Gravity.CENTER);
                cell.setPadding(dp(8), dp(14), dp(8), dp(14));

                icon = new ImageView(AppPickerActivity.this);
                int sz = dp(48);
                LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(sz, sz);
                icon.setLayoutParams(ip);

                // Tick overlay
                check = new View(AppPickerActivity.this);
                check.setLayoutParams(new LinearLayout.LayoutParams(dp(8), dp(8)));
                check.setBackgroundColor(0xFFFFFFFF);

                label = new TextView(AppPickerActivity.this);
                label.setTextColor(0xFFAAAAAA);
                label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9);
                label.setTypeface(android.graphics.Typeface.MONOSPACE);
                label.setGravity(android.view.Gravity.CENTER);
                label.setMaxLines(2);
                label.setPadding(0, dp(4), 0, 0);

                cell.addView(icon);
                cell.addView(check);
                cell.addView(label);
                cell.setTag(new ViewHolder(icon, label, check));
            } else {
                cell = (LinearLayout) convertView;
            }

            ViewHolder h = (ViewHolder) cell.getTag();
            AppItem item = appItems.get(pos);

            h.icon.setImageBitmap(item.icon);
            // Re-apply grayscale filter
            ColorMatrix cm = new ColorMatrix(); cm.setSaturation(0);
            h.icon.setColorFilter(new ColorMatrixColorFilter(cm));
            h.label.setText(item.label);

            boolean sel = selectedPkgs.contains(item.pkg);
            cell.setBackgroundColor(sel ? 0xFF111111 : 0xFF000000);
            h.check.setVisibility(sel ? View.VISIBLE : View.INVISIBLE);
            h.check.setBackgroundColor(sel ? 0xFFFFFFFF : 0x00000000);
            h.icon.setAlpha(sel ? 1f : 0.45f);

            return cell;
        }

        private int dp(int v) {
            return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                getResources().getDisplayMetrics());
        }
    }

    static class ViewHolder {
        ImageView icon; TextView label; View check;
        ViewHolder(ImageView i, TextView t, View c) { icon=i; label=t; check=c; }
    }

    private int dp(int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
            getResources().getDisplayMetrics());
    }
}
