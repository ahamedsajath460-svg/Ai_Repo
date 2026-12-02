package com.calchider.app.apps;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class AppRepository {
    private AppRepository() { }

    public static final class App {
        public final String pkg, label;
        App(String p, String l) { pkg = p; label = l; }
    }

    /** Launchable apps; works on Android 11+ via the LAUNCHER <queries> entry (no QUERY_ALL_PACKAGES). */
    public static List<App> launchable(Context c, boolean includeSelf) {
        PackageManager pm = c.getPackageManager();
        Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        Map<String, App> m = new LinkedHashMap<>();
        for (ResolveInfo r : pm.queryIntentActivities(i, 0)) {
            String p = r.activityInfo.packageName;
            if (m.containsKey(p) || (!includeSelf && p.equals(c.getPackageName()))) continue;
            m.put(p, new App(p, String.valueOf(r.loadLabel(pm))));
        }
        List<App> l = new ArrayList<>(m.values());
        Collections.sort(l, (a, b) -> a.label.compareToIgnoreCase(b.label));
        return l;
    }
}
