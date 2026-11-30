package com.novyra.tv;

import static org.junit.Assert.*;

import android.content.Context;
import android.content.SharedPreferences;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import com.novyra.tv.data.RepositoryProvider;
import com.novyra.tv.ui.MainActivity;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Reopening the app restores the cached data, the limits and the REAL last-success time. */
@RunWith(RobolectricTestRunner.class)
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "xxhdpi")
public class PersistRestoreTest {
    @Test public void restoredCacheKeepsOriginalFetchTimeAndBudget() throws Exception {
        Context ctx = ApplicationProvider.getApplicationContext();
        InputStream in = getClass().getClassLoader().getResourceAsStream("oldb/bl1_2026.json");
        byte[] raw = new byte[in.available()];
        int off = 0, n;
        while ((n = in.read(raw, off, raw.length - off)) > 0) off += n;
        try (FileOutputStream o = new FileOutputStream(new File(ctx.getFilesDir(), "liga_bl1.json"))) { o.write(raw); }
        long fetchedAt = System.currentTimeMillis() - 2 * 3_600_000L; // fetched 2 h ago
        SharedPreferences p = ctx.getSharedPreferences("novyra_feed", Context.MODE_PRIVATE);
        p.edit().putLong("last_success_ms", fetchedAt)
                .putString("budget", "bl1\t" + (fetchedAt + 100_000) + "\t" + fetchedAt + "\t0\t-1\t-\t0\t0\t0\n").commit();
        RepositoryProvider.use(new com.novyra.tv.data.MatchRepository() {
            @Override public java.util.List<com.novyra.tv.model.Match> matches() { return new java.util.ArrayList<>(); }
            @Override public com.novyra.tv.model.Match byId(String id) { return null; }
        });
        try (ActivityScenario<MainActivity> s = ActivityScenario.launch(MainActivity.class)) {
            s.onActivity(a -> {
                assertTrue("cache restored", RepositoryProvider.get(a).matches().size() > 0);
                try {
                    org.robolectric.shadows.ShadowLooper.runUiThreadTasksIncludingDelayedTasks();
                    android.view.View root = a.getWindow().getDecorView();
                    root.measure(android.view.View.MeasureSpec.makeMeasureSpec(1080, android.view.View.MeasureSpec.EXACTLY), android.view.View.MeasureSpec.makeMeasureSpec(2340, android.view.View.MeasureSpec.EXACTLY));
                    root.layout(0, 0, 1080, 2340);
                    android.graphics.Bitmap bmp = android.graphics.Bitmap.createBitmap(1080, 2340, android.graphics.Bitmap.Config.ARGB_8888);
                    root.draw(new android.graphics.Canvas(bmp));
                    File d = new File(System.getProperty("user.dir"), "build/outputs/screenshots"); d.mkdirs();
                    try (FileOutputStream fo = new FileOutputStream(new File(d, "restored.png"))) { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, fo); }
                } catch (Exception e) { throw new RuntimeException(e); }
                assertEquals("footer time is the persisted fetch time, not now", fetchedAt, RepositoryProvider.lastRefreshMs());
            });
        }
    }
}
