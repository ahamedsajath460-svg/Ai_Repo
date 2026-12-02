package com.calchider.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.webkit.WebResourceResponse;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.webkit.WebViewAssetLoader;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;

/** Serves app icons to the WebView at /icon/<package> without base64 bloat. */
class IconHandler implements WebViewAssetLoader.PathHandler {
    private final Context c;
    IconHandler(Context c) { this.c = c.getApplicationContext(); }

    @Nullable @Override
    public WebResourceResponse handle(@NonNull String path) {
        try {
            Drawable d = c.getPackageManager().getApplicationIcon(path);
            Bitmap b = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888);
            d.setBounds(0, 0, 96, 96);
            d.draw(new Canvas(b));
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            b.compress(Bitmap.CompressFormat.PNG, 100, o);
            return new WebResourceResponse("image/png", null, new ByteArrayInputStream(o.toByteArray()));
        } catch (Exception e) {
            return null;
        }
    }
}
