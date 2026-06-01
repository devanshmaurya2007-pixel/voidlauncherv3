package com.void_launcher;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class RootManager {

    private static final String TAG = "VoidLauncher";

    // Never freeze these regardless of user config
    private static final String[] ALWAYS_ALLOW = {
        "com.void_launcher",
        "android",
        "com.android.systemui",
        "com.android.phone",
        "com.android.server.telecom",
        "com.google.android.gms",
        "com.google.android.gsf",
        "com.android.providers.telephony",
        "com.android.providers.contacts",
        "com.android.providers.media",
        "com.android.providers.media.module",
        "com.android.externalstorage",
        "com.topjohnwu.magisk",
        "com.android.shell",
        // Keep Termux accessible (in case user needs emergency access)
        "com.termux",
    };

    public static void freezeAllExcept(Context ctx) {
        new Thread(() -> {
            try {
                List<String> whitelist = new ArrayList<>(Arrays.asList(ALWAYS_ALLOW));

                // Core apps
                for (String[] app : MainActivity.CORE_APPS)        whitelist.add(app[1]);
                for (String[] app : MainActivity.CORE_APPS_SAMSUNG) whitelist.add(app[1]);

                // Study apps from SharedPrefs
                SharedPreferences prefs = ctx.getSharedPreferences(
                    MainActivity.PREFS, Context.MODE_PRIVATE);
                String saved = prefs.getString(MainActivity.KEY_APPS, "");
                if (!saved.isEmpty()) {
                    for (String pkg : saved.split("\\|")) {
                        if (!pkg.isEmpty()) whitelist.add(pkg.trim());
                    }
                }

                // Build whitelist string for shell
                StringBuilder wl = new StringBuilder();
                for (String pkg : whitelist) wl.append(pkg).append("\n");

                // Shell: list all, disable anything not in whitelist
                String script =
                    "#!/system/bin/sh\n" +
                    "WL='" + wl + "'\n" +
                    "for pkg in $(pm list packages | sed 's/package://'); do\n" +
                    "  if ! echo \"$WL\" | grep -qFx \"$pkg\"; then\n" +
                    "    pm disable-user --user 0 \"$pkg\" > /dev/null 2>&1\n" +
                    "  fi\n" +
                    "done\n" +
                    // Grant notification listener access
                    "cmd notification allow_listener com.void_launcher/.VoidNotificationService > /dev/null 2>&1\n";

                runAsRoot(script);
                Log.d(TAG, "Freeze complete. " + whitelist.size() + " packages whitelisted.");

            } catch (Exception e) {
                Log.e(TAG, "Freeze error: " + e.getMessage());
            }
        }).start();
    }

    private static void runAsRoot(String script) throws Exception {
        Process su = Runtime.getRuntime().exec("su");
        OutputStream os = su.getOutputStream();
        os.write(script.getBytes("UTF-8"));
        os.write("\nexit\n".getBytes());
        os.flush();

        BufferedReader br = new BufferedReader(new InputStreamReader(su.getInputStream()));
        String line;
        while ((line = br.readLine()) != null) Log.d(TAG, line);

        su.waitFor();
        os.close();
    }
}
