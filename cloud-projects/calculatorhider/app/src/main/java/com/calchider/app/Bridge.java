package com.calchider.app;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Build;
import android.provider.Settings;
import android.webkit.JavascriptInterface;
import androidx.biometric.BiometricManager;
import com.calchider.app.apps.AppRepository;
import com.calchider.app.data.AppDatabase;
import com.calchider.app.data.HistoryItem;
import com.calchider.app.data.PrivateApp;
import com.calchider.app.security.PinManager;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** The only native surface exposed to the page. Private-library calls require an unlocked session. */
public class Bridge {
    private final MainActivity act;
    private final Context ctx;
    private final PinManager pin;
    private final AppDatabase db;
    private volatile boolean unlocked = false;

    Bridge(MainActivity a) {
        act = a;
        ctx = a.getApplicationContext();
        pin = new PinManager(ctx);
        db = AppDatabase.get(ctx);
    }

    void lock() { unlocked = false; }
    void setUnlocked() { unlocked = true; }

    private static JSONObject obj(Object... kv) {
        JSONObject o = new JSONObject();
        try { for (int i = 0; i < kv.length; i += 2) o.put((String) kv[i], kv[i + 1]); } catch (JSONException ignored) { }
        return o;
    }

    private boolean bioAvailable() {
        return BiometricManager.from(ctx).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG)
                == BiometricManager.BIOMETRIC_SUCCESS;
    }

    private boolean isHome() {
        ResolveInfo ri = ctx.getPackageManager().resolveActivity(
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY);
        return ri != null && ri.activityInfo != null && ctx.getPackageName().equals(ri.activityInfo.packageName);
    }

    @JavascriptInterface
    public String state() {
        return obj("hasPin", pin.hasPin(), "bio", pin.biometricEnabled(), "bioAvail", bioAvailable(),
                "isHome", isHome(), "mfr", Build.MANUFACTURER, "release", Build.VERSION.RELEASE,
                "sdk", Build.VERSION.SDK_INT).toString();
    }

    @JavascriptInterface
    public boolean setupPin(String p) { return !pin.hasPin() && pin.setPin(p); }

    @JavascriptInterface
    public String verify(String p) {
        boolean ok = pin.verify(p);
        if (ok) unlocked = true;
        return obj("ok", ok, "lockMs", pin.lockRemainingMs()).toString();
    }

    @JavascriptInterface
    public String changePin(String oldPin, String newPin) {
        if (!unlocked) return obj("ok", false, "msg", "Locked").toString();
        if (!PinManager.valid(newPin)) return obj("ok", false, "msg", "PIN must be 4 to 8 digits").toString();
        if (!pin.verify(oldPin)) {
            return obj("ok", false, "msg", pin.lockRemainingMs() > 0 ? "Too many attempts. Try again later." : "Current PIN is incorrect").toString();
        }
        return obj("ok", pin.setPin(newPin), "msg", "PIN changed").toString();
    }

    @JavascriptInterface
    public boolean setBiometric(boolean on) {
        if (!unlocked || (on && !bioAvailable())) return false;
        pin.setBiometricEnabled(on);
        return true;
    }

    @JavascriptInterface
    public void requestBiometric() {
        if (pin.hasPin() && pin.biometricEnabled() && bioAvailable()) act.runOnUiThread(act::promptBiometric);
    }

    @JavascriptInterface public void lockSession() { unlocked = false; }

    @JavascriptInterface
    public String listApps() {
        JSONArray a = new JSONArray();
        if (!unlocked) return a.toString();
        Set<String> priv = new HashSet<>(db.appDao().all());
        for (AppRepository.App x : AppRepository.launchable(ctx, false)) {
            a.put(obj("p", x.pkg, "n", x.label, "h", priv.contains(x.pkg)));
        }
        return a.toString();
    }

    @JavascriptInterface
    public boolean setPrivate(String pkg, boolean on) {
        if (!unlocked || pkg == null) return false;
        if (on) {
            boolean found = false;
            for (AppRepository.App x : AppRepository.launchable(ctx, false)) if (x.pkg.equals(pkg)) { found = true; break; }
            if (!found) return false;
            PrivateApp p = new PrivateApp();
            p.packageName = pkg;
            p.addedAt = System.currentTimeMillis();
            db.appDao().add(p);
        } else {
            db.appDao().remove(pkg);
        }
        return true;
    }

    @JavascriptInterface
    public boolean launch(String pkg) {
        if (!unlocked || pkg == null || db.appDao().exists(pkg) == 0) return false;
        Intent i = ctx.getPackageManager().getLaunchIntentForPackage(pkg);
        if (i == null) return false;
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try { ctx.startActivity(i); return true; } catch (Exception e) { return false; }
    }

    @JavascriptInterface
    public void addHistory(String expr, String result) {
        if (expr == null || result == null || expr.length() > 64 || result.length() > 32) return;
        HistoryItem h = new HistoryItem();
        h.expression = expr; h.result = result; h.timestamp = System.currentTimeMillis();
        db.historyDao().add(h);
        db.historyDao().trim();
    }

    @JavascriptInterface
    public String getHistory() {
        JSONArray a = new JSONArray();
        List<HistoryItem> l = db.historyDao().recent();
        for (HistoryItem h : l) a.put(obj("e", h.expression, "r", h.result));
        return a.toString();
    }

    @JavascriptInterface public void clearHistory() { db.historyDao().clear(); }

    private void open(String action) {
        act.runOnUiThread(() -> {
            try { act.startActivity(new Intent(action)); }
            catch (Exception e) { act.startActivity(new Intent(Settings.ACTION_SETTINGS)); }
        });
    }

    @JavascriptInterface public void openHomeSettings() { open(Settings.ACTION_HOME_SETTINGS); }
    @JavascriptInterface public void openSystemSettings() { open(Settings.ACTION_SETTINGS); }
}
