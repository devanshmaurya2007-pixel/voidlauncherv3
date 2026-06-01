package com.void_launcher;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.animation.AnimationUtils;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import android.util.TypedValue;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Set;
import java.util.HashSet;
import java.util.Arrays;

public class MainActivity extends Activity {

    // ── Core apps always shown (hardcoded) ──────────────
    public static final String[][] CORE_APPS = {
        { "Phone",    "com.android.dialer" },
        { "Contacts", "com.android.contacts" },
        { "Gallery",  "com.google.android.apps.photos" },
        { "Camera",   "com.android.camera2" },
    };
    // Samsung variants (fallback tried automatically)
    public static final String[][] CORE_APPS_SAMSUNG = {
        { "Phone",    "com.samsung.android.dialer" },
        { "Contacts", "com.samsung.android.contacts" },
        { "Gallery",  "com.sec.android.gallery3d" },
        { "Camera",   "com.sec.android.app.camera" },
    };

    public static final String PREFS       = "void_prefs";
    public static final String KEY_LOCKED  = "study_locked";
    public static final String KEY_APPS    = "study_apps";   // stored as pkg1|pkg2|pkg3

    private TextView  timeView, dateView;
    private LinearLayout coreList, studyList;
    private View studyLabel;
    private CustomShadeView shadeView;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable clockTick = new Runnable() {
        @Override public void run() {
            updateClock();
            handler.postDelayed(this, 15000);
        }
    };

    // Receive broadcast when study apps are saved from AppPickerActivity
    private final BroadcastReceiver studyAppsReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context ctx, Intent i) {
            rebuildStudyList();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        setContentView(R.layout.activity_main);

        timeView  = findViewById(R.id.time_view);
        dateView  = findViewById(R.id.date_view);
        coreList  = findViewById(R.id.core_app_list);
        studyList = findViewById(R.id.study_app_list);
        studyLabel = findViewById(R.id.study_label_row);
        shadeView  = findViewById(R.id.shade_view);

        buildCoreList();
        rebuildStudyList();
        setupStudyLabelLongPress();
        updateClock();
        handler.post(clockTick);

        registerReceiver(studyAppsReceiver,
            new IntentFilter("com.void_launcher.STUDY_UPDATED"));

        RootManager.freezeAllExcept(this);
    }

    @Override protected void onResume() {
        super.onResume();
        updateClock();
        rebuildStudyList(); // refresh in case picker just closed
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacks(clockTick);
        try { unregisterReceiver(studyAppsReceiver); } catch (Exception ignored) {}
    }

    // ── No back key (home screen behaviour) ─────────────
    @Override public void onBackPressed() { /* intentionally empty */ }

    @Override public boolean onKeyDown(int code, KeyEvent e) {
        if (code == KeyEvent.KEYCODE_MENU || code == KeyEvent.KEYCODE_SEARCH)
            return true;
        return super.onKeyDown(code, e);
    }

    // ── Build core (hardcoded) app row ───────────────────
    private void buildCoreList() {
        PackageManager pm = getPackageManager();
        for (int i = 0; i < CORE_APPS.length; i++) {
            String label = CORE_APPS[i][0];
            String pkg   = CORE_APPS[i][1];
            // Try Samsung variant if stock not installed
            if (!isInstalled(pm, pkg)) pkg = CORE_APPS_SAMSUNG[i][1];
            if (!isInstalled(pm, pkg)) continue;
            coreList.addView(makeAppRow(label, pkg, pm));
        }
    }

    // ── Build study apps from SharedPrefs ────────────────
    public void rebuildStudyList() {
        studyList.removeAllViews();
        PackageManager pm = getPackageManager();

        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        String saved = prefs.getString(KEY_APPS, "");
        boolean locked = prefs.getBoolean(KEY_LOCKED, false);

        if (saved.isEmpty()) {
            // Show placeholder nudge if not locked yet
            if (!locked) {
                TextView hint = new TextView(this);
                hint.setText("LONG PRESS \"STUDY\" TO ADD APPS");
                hint.setTextColor(0xFF2A2A2A);
                hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
                hint.setTypeface(android.graphics.Typeface.MONOSPACE);
                hint.setLetterSpacing(0.15f);
                hint.setPadding(0, 20, 0, 20);
                studyList.addView(hint);
            }
            return;
        }

        for (String pkg : saved.split("\\|")) {
            if (pkg.isEmpty()) continue;
            if (!isInstalled(pm, pkg)) continue;
            String label = getAppLabel(pm, pkg);
            studyList.addView(makeAppRow(label, pkg, pm));
        }
    }

    // ── Long press on "STUDY" label → open picker once ──
    private void setupStudyLabelLongPress() {
        studyLabel.setOnLongClickListener(v -> {
            SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
            if (prefs.getBoolean(KEY_LOCKED, false)) {
                Toast.makeText(this, "Study apps are permanently locked.", Toast.LENGTH_SHORT).show();
                return true;
            }
            Intent intent = new Intent(this, AppPickerActivity.class);
            startActivity(intent);
            return true;
        });
    }

    // ── Create a single app row (icon + label) ───────────
    View makeAppRow(String label, String pkg, PackageManager pm) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        row.setPadding(0, 22, 0, 22);
        row.setBackground(getDrawable(R.drawable.row_divider));

        // B&W icon
        ImageView icon = new ImageView(this);
        int sz = dp(36);
        LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(sz, sz);
        iconParams.setMarginEnd(dp(16));
        icon.setLayoutParams(iconParams);
        try {
            Drawable d = pm.getApplicationIcon(pkg);
            icon.setImageBitmap(toGrayscale(drawableToBitmap(d)));
        } catch (Exception e) {
            icon.setImageResource(android.R.drawable.sym_def_app_icon);
        }
        // Apply B&W color filter as additional measure
        ColorMatrix cm = new ColorMatrix();
        cm.setSaturation(0);
        icon.setColorFilter(new ColorMatrixColorFilter(cm));

        // Label
        TextView tv = new TextView(this);
        tv.setText(label.toUpperCase());
        tv.setTextColor(0xFFCCCCCC);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tv.setTypeface(android.graphics.Typeface.MONOSPACE);
        tv.setLetterSpacing(0.12f);

        row.addView(icon);
        row.addView(tv);

        row.setOnClickListener(vv -> launchApp(pkg));
        return row;
    }

    // ── Launch ───────────────────────────────────────────
    private void launchApp(String pkg) {
        Intent i = getPackageManager().getLaunchIntentForPackage(pkg);
        if (i != null) { i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); startActivity(i); }
        else Toast.makeText(this, "Can't open " + pkg, Toast.LENGTH_SHORT).show();
    }

    // ── Clock ────────────────────────────────────────────
    private void updateClock() {
        Date now = new Date();
        timeView.setText(new SimpleDateFormat("HH:mm", Locale.getDefault()).format(now));
        dateView.setText(
            new SimpleDateFormat("EEE, dd MMM yyyy", Locale.getDefault())
                .format(now).toUpperCase(Locale.getDefault()));
    }

    // ── Helpers ──────────────────────────────────────────
    private boolean isInstalled(PackageManager pm, String pkg) {
        try { pm.getPackageInfo(pkg, 0); return true; } catch (Exception e) { return false; }
    }

    private String getAppLabel(PackageManager pm, String pkg) {
        try {
            return pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString();
        } catch (Exception e) { return pkg; }
    }

    static Bitmap drawableToBitmap(Drawable d) {
        if (d instanceof BitmapDrawable && ((BitmapDrawable)d).getBitmap() != null)
            return ((BitmapDrawable)d).getBitmap();
        int w = Math.max(d.getIntrinsicWidth(), 1);
        int h = Math.max(d.getIntrinsicHeight(), 1);
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        d.setBounds(0, 0, c.getWidth(), c.getHeight());
        d.draw(c);
        return bmp;
    }

    static Bitmap toGrayscale(Bitmap src) {
        Bitmap bmp = Bitmap.createBitmap(src.getWidth(), src.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        Paint p = new Paint();
        ColorMatrix cm = new ColorMatrix();
        cm.setSaturation(0);
        // Slightly boost contrast for dark background
        float[] mat = cm.getArray();
        p.setColorFilter(new ColorMatrixColorFilter(mat));
        c.drawBitmap(src, 0, 0, p);
        return bmp;
    }

    private int dp(int val) {
        return (int) TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP, val,
            getResources().getDisplayMetrics());
    }
}
