package com.calchider.app;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.calchider.app.apps.AppRepository;
import com.calchider.app.data.AppDatabase;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Optional Home app. Apps in the private library are left out of this launcher only. */
public class HomeLauncherActivity extends Activity {
    private static class Item { String pkg, label; Drawable icon; }

    private GridView grid;
    private final ExecutorService ex = Executors.newSingleThreadExecutor();

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        grid = new GridView(this);
        grid.setNumColumns(4);
        grid.setBackgroundColor(Color.BLACK);
        grid.setPadding(dp(12), dp(40), dp(12), dp(12));
        grid.setClipToPadding(false);
        grid.setVerticalSpacing(dp(18));
        setContentView(grid);
        grid.setOnItemClickListener((a, v, pos, id) -> {
            Item it = (Item) a.getItemAtPosition(pos);
            Intent i = getPackageManager().getLaunchIntentForPackage(it.pkg);
            if (i != null) startActivity(i);
        });
    }

    @Override protected void onResume() { super.onResume(); load(); }
    @Override protected void onDestroy() { ex.shutdownNow(); super.onDestroy(); }
    @Override public void onBackPressed() { /* Home screens do not close on Back */ }

    private void load() {
        ex.execute(() -> {
            Set<String> hidden = new HashSet<>(AppDatabase.get(this).appDao().all());
            List<Item> items = new ArrayList<>();
            for (AppRepository.App a : AppRepository.launchable(this, true)) {
                if (hidden.contains(a.pkg)) continue;
                Item it = new Item();
                it.pkg = a.pkg; it.label = a.label;
                try { it.icon = getPackageManager().getApplicationIcon(a.pkg); } catch (Exception e) { continue; }
                items.add(it);
            }
            runOnUiThread(() -> grid.setAdapter(new Adapter(items)));
        });
    }

    private class Adapter extends BaseAdapter {
        private final List<Item> items;
        Adapter(List<Item> l) { items = l; }
        @Override public int getCount() { return items.size(); }
        @Override public Object getItem(int i) { return items.get(i); }
        @Override public long getItemId(int i) { return i; }
        @Override public View getView(int i, View v, ViewGroup p) {
            Item it = items.get(i);
            LinearLayout box = new LinearLayout(HomeLauncherActivity.this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setGravity(Gravity.CENTER_HORIZONTAL);
            ImageView img = new ImageView(HomeLauncherActivity.this);
            img.setImageDrawable(it.icon);
            box.addView(img, new LinearLayout.LayoutParams(dp(52), dp(52)));
            TextView t = new TextView(HomeLauncherActivity.this);
            t.setText(it.label);
            t.setTextColor(Color.WHITE);
            t.setTextSize(12);
            t.setMaxLines(1);
            t.setEllipsize(android.text.TextUtils.TruncateAt.END);
            t.setGravity(Gravity.CENTER);
            t.setPadding(dp(2), dp(6), dp(2), 0);
            box.addView(t);
            return box;
        }
    }
}
