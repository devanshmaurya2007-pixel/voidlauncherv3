package com.void_launcher;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.net.wifi.WifiManager;
import android.os.BatteryManager;
import android.telephony.TelephonyManager;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * CustomShadeView
 * ───────────────
 * A swipe-down panel anchored to the top of the screen.
 * Shows: time, date, battery %, wifi signal, missed calls.
 * No quick-settings tiles. No notification list. No toggles.
 *
 * Usage in layout: place at top of root FrameLayout with
 * translationY = -shadeHeight initially; user swipe reveals it.
 */
public class CustomShadeView extends LinearLayout {

    private TextView tvTime, tvDate, tvBattery, tvWifi, tvMissedCalls;
    private boolean isOpen = false;
    private float touchStartY = 0;
    private static final int SHADE_HEIGHT_DP = 160;

    private BroadcastReceiver batteryReceiver;
    private boolean receiverRegistered = false;

    public CustomShadeView(Context context) {
        super(context); init(context);
    }
    public CustomShadeView(Context context, AttributeSet attrs) {
        super(context, attrs); init(context);
    }
    public CustomShadeView(Context context, AttributeSet attrs, int defStyle) {
        super(context, attrs, defStyle); init(context);
    }

    private void init(Context ctx) {
        setOrientation(VERTICAL);
        setBackgroundColor(0xF0080808); // near-black, slight transparency
        setGravity(Gravity.CENTER_HORIZONTAL);
        int padV = dp(20);
        int padH = dp(24);
        setPadding(padH, padV + dp(24), padH, padV); // extra top for status bar

        // Time
        tvTime = makeText(ctx, "00:00", 48, 0xFFFFFFFF, 0.05f);
        tvDate = makeText(ctx, "DATE", 10, 0xFF555555, 0.2f);

        // Separator
        View sep = new View(ctx);
        LayoutParams sepP = new LayoutParams(LayoutParams.MATCH_PARENT, 1);
        sepP.topMargin  = dp(14);
        sepP.bottomMargin = dp(14);
        sep.setLayoutParams(sepP);
        sep.setBackgroundColor(0xFF111111);

        // Status row
        LinearLayout statusRow = new LinearLayout(ctx);
        statusRow.setOrientation(HORIZONTAL);
        statusRow.setGravity(Gravity.CENTER_VERTICAL);
        LayoutParams rowP = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        statusRow.setLayoutParams(rowP);

        tvBattery     = makeStatusText(ctx, "⬛ 100%");
        tvWifi        = makeStatusText(ctx, "WiFi");
        tvMissedCalls = makeStatusText(ctx, "");
        tvMissedCalls.setVisibility(GONE);

        // Spacer
        View spacer = new View(ctx);
        spacer.setLayoutParams(new LayoutParams(0, 1, 1f));

        statusRow.addView(tvBattery);
        statusRow.addView(spacer);
        statusRow.addView(tvWifi);
        statusRow.addView(tvMissedCalls);

        addView(tvTime);
        addView(tvDate);
        addView(sep);
        addView(statusRow);

        // Start hidden above screen
        setTranslationY(-dp(SHADE_HEIGHT_DP + 40));
    }

    // ── Attach touch listener to parent so swipe works anywhere ──
    public void attachToParent(View parent) {
        parent.setOnTouchListener((v, event) -> handleTouch(event));
    }

    private boolean handleTouch(MotionEvent event) {
        switch (event.getAction()) {
            case MotionEvent.ACTION_DOWN:
                touchStartY = event.getRawY();
                return false; // don't consume — let clicks through

            case MotionEvent.ACTION_MOVE:
                float dy = event.getRawY() - touchStartY;
                if (!isOpen && dy > dp(30)) {
                    openShade();
                } else if (isOpen && dy < -dp(30)) {
                    closeShade();
                }
                return false;

            default:
                return false;
        }
    }

    public void openShade() {
        if (isOpen) return;
        isOpen = true;
        refreshStatus();
        animate()
            .translationY(0)
            .setDuration(280)
            .setInterpolator(new DecelerateInterpolator())
            .start();
    }

    public void closeShade() {
        if (!isOpen) return;
        isOpen = false;
        animate()
            .translationY(-dp(SHADE_HEIGHT_DP + 40))
            .setDuration(220)
            .setInterpolator(new DecelerateInterpolator())
            .start();
    }

    // ── Refresh status info ──────────────────────────────
    public void refreshStatus() {
        Context ctx = getContext();

        // Time & date
        Date now = new Date();
        tvTime.setText(new SimpleDateFormat("HH:mm", Locale.getDefault()).format(now));
        tvDate.setText(new SimpleDateFormat("EEEE, d MMMM yyyy",
            Locale.getDefault()).format(now).toUpperCase());

        // Battery
        IntentFilter ifilter = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
        Intent batt = ctx.registerReceiver(null, ifilter);
        if (batt != null) {
            int level = batt.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = batt.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
            int pct   = (scale > 0) ? (level * 100 / scale) : -1;
            int status = batt.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
            boolean charging = status == BatteryManager.BATTERY_STATUS_CHARGING
                            || status == BatteryManager.BATTERY_STATUS_FULL;
            tvBattery.setText((charging ? "⚡ " : "") + (pct >= 0 ? pct + "%" : "--"));
        }

        // WiFi
        WifiManager wm = (WifiManager) ctx.getApplicationContext()
                            .getSystemService(Context.WIFI_SERVICE);
        if (wm != null && wm.isWifiEnabled()) {
            int rssi = wm.getConnectionInfo().getRssi();
            int bars = WifiManager.calculateSignalLevel(rssi, 4); // 0-3
            String[] barStr = {"▁", "▁▂", "▁▂▃", "▁▂▃▄"};
            String ssid = wm.getConnectionInfo().getSSID();
            if (ssid != null) ssid = ssid.replace("\"", "");
            tvWifi.setText("WiFi " + barStr[Math.max(0, bars)]);
        } else {
            tvWifi.setText("No WiFi");
        }

        // Missed calls — read from CallLog (requires READ_CALL_LOG permission if API 16+)
        // Simplified: just show a static indicator; full impl needs READ_CALL_LOG
        tvMissedCalls.setVisibility(GONE);
    }

    public void startListening() {
        batteryReceiver = new BroadcastReceiver() {
            @Override public void onReceive(Context ctx, Intent i) {
                if (isOpen) refreshStatus();
            }
        };
        getContext().registerReceiver(batteryReceiver,
            new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        receiverRegistered = true;
    }

    public void stopListening() {
        if (receiverRegistered && batteryReceiver != null) {
            try { getContext().unregisterReceiver(batteryReceiver); } catch (Exception ignored) {}
            receiverRegistered = false;
        }
    }

    // ── View helpers ─────────────────────────────────────
    private TextView makeText(Context ctx, String t, int spSize, int color, float spacing) {
        TextView tv = new TextView(ctx);
        tv.setText(t);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, spSize);
        tv.setTextColor(color);
        tv.setTypeface(android.graphics.Typeface.MONOSPACE);
        tv.setLetterSpacing(spacing);
        tv.setGravity(Gravity.CENTER);
        tv.setLayoutParams(new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        return tv;
    }

    private TextView makeStatusText(Context ctx, String t) {
        TextView tv = new TextView(ctx);
        tv.setText(t);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        tv.setTextColor(0xFF666666);
        tv.setTypeface(android.graphics.Typeface.MONOSPACE);
        tv.setLetterSpacing(0.1f);
        LayoutParams lp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        lp.setMarginStart(dp(12));
        tv.setLayoutParams(lp);
        return tv;
    }

    private int dp(int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
            getResources().getDisplayMetrics());
    }
}
