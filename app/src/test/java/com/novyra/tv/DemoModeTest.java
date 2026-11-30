package com.novyra.tv;

import static android.view.View.MeasureSpec.EXACTLY;
import static android.view.View.MeasureSpec.makeMeasureSpec;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import com.novyra.tv.data.DemoMatchRepository;
import com.novyra.tv.data.RepositoryProvider;
import com.novyra.tv.ui.MainActivity;
import com.novyra.tv.ui.MatchDetailActivity;
import com.novyra.tv.ui.PlayerActivity;
import java.io.File;
import java.io.FileOutputStream;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

/**
 * Demo mode: entered only through the explicit toggle, never touches the network,
 * keeps every screen labeled, and the demo watch button reaches the player with
 * the test-stream flag set. Also renders PNG proof of the demo home and a demo
 * detail screen (build/outputs/screenshots/).
 */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "ar-xxhdpi")
public class DemoModeTest {
    private static final int W = 1080;
    private static final int H = 2340;

    @Test public void toggleEntersAndExitsLabeledDemoMode() {
        // Order-independent: another test may have left demo mode selected.
        if (RepositoryProvider.isDemo()) {
            RepositoryProvider.use(new com.novyra.tv.data.MatchRepository() {
                @Override public java.util.List<com.novyra.tv.model.Match> matches() {
                    return new java.util.ArrayList<>();
                }
                @Override public com.novyra.tv.model.Match byId(String id) { return null; }
            });
        }
        try (ActivityScenario<MainActivity> sc = ActivityScenario.launch(MainActivity.class)) {
            sc.onActivity(a -> {
                assertFalse(RepositoryProvider.isDemo());
                LinearLayout chips = a.findViewById(R.id.chipRow);
                int chipsBefore = chips.getChildCount();

                a.findViewById(R.id.btnDemo).performClick();
                assertTrue(RepositoryProvider.isDemo());
                assertEquals(View.VISIBLE, a.findViewById(R.id.tvBanner).getVisibility());
                assertEquals(chipsBefore + 1, chips.getChildCount()); // LIVE tab appears in demo only
                assertEquals(7, RepositoryProvider.get(a).matches().size());
                assertEquals(a.getString(R.string.demo_mode_exit),
                        ((android.widget.TextView) a.findViewById(R.id.btnDemo)).getText().toString());

                a.findViewById(R.id.btnDemo).performClick();
                assertFalse(RepositoryProvider.isDemo());
                assertEquals(View.GONE, a.findViewById(R.id.tvBanner).getVisibility());
                assertEquals(chipsBefore, chips.getChildCount());
            });
        }
    }

    @Test public void demoWatchOpensPlayerWithTestFlagAndVerifiedUrl() {
        Context app = ApplicationProvider.getApplicationContext();
        RepositoryProvider.use(DemoMatchRepository.reload(app));
        Intent i = new Intent(app, MatchDetailActivity.class);
        i.putExtra("match_id", "demo_live");
        try (ActivityScenario<MatchDetailActivity> sc = ActivityScenario.launch(i)) {
            sc.onActivity(a -> {
                Button watch = a.findViewById(R.id.btnWatch);
                assertTrue(watch.isEnabled());
                watch.performClick();
                Intent started = shadowOf(a).getNextStartedActivity();
                assertNotNull(started);
                assertEquals(PlayerActivity.class.getName(), started.getComponent().getClassName());
                String[] urls = started.getStringArrayExtra("stream_urls");
                String[] labels = started.getStringArrayExtra("stream_labels");
                boolean[] tests = started.getBooleanArrayExtra("stream_tests");
                assertNotNull(urls);
                assertNotNull(labels);
                assertNotNull(tests);
                assertEquals(3, urls.length);
                assertEquals(urls.length, labels.length);
                assertEquals(urls.length, tests.length);
                assertTrue(tests[0]);
                assertEquals("https://stream.mux.com/v69RSHhFelSm4701snP22dYz2jICy4E4FUyk02rW4gxRM.m3u8",
                        urls[0]);
                assertEquals(0, started.getIntExtra("stream_index", -1));
            });
        }
    }

    @Test public void demoMatchWithoutStreamKeepsWatchDisabled() {
        Context app = ApplicationProvider.getApplicationContext();
        RepositoryProvider.use(DemoMatchRepository.reload(app));
        Intent i = new Intent(app, MatchDetailActivity.class);
        i.putExtra("match_id", "demo_t1");
        try (ActivityScenario<MatchDetailActivity> sc = ActivityScenario.launch(i)) {
            sc.onActivity(a -> {
                Button watch = a.findViewById(R.id.btnWatch);
                assertFalse(watch.isEnabled());
                watch.performClick();
                assertNull(shadowOf(a).getNextStartedActivity());
            });
        }
    }

    @Test public void renderDemoHomeAndDetail() throws Exception {
        try (ActivityScenario<MainActivity> sc = ActivityScenario.launch(MainActivity.class)) {
            sc.onActivity(a -> a.findViewById(R.id.btnDemo).performClick());
            sc.onActivity(a -> {
                try { render(a, "demo_home"); } catch (Exception e) { throw new RuntimeException(e); }
            });
        }
        Context app = ApplicationProvider.getApplicationContext();
        RepositoryProvider.use(DemoMatchRepository.reload(app));
        Intent i = new Intent(app, MatchDetailActivity.class);
        i.putExtra("match_id", "demo_live");
        try (ActivityScenario<MatchDetailActivity> sc = ActivityScenario.launch(i)) {
            sc.onActivity(a -> {
                try { render(a, "demo_detail_live"); } catch (Exception e) { throw new RuntimeException(e); }
            });
        }
    }

    /**
     * Source switching: opens the real picker on the real PlayerActivity with the
     * demo live match's three links, renders the picker's actual ListView as proof
     * it opens with the right labels, then selects link 2 and asserts the active
     * label/index update and the player is asked for the intended URL while the
     * activity stays open. The player itself is a recording fake: this asserts
     * intended playback calls only, never real decoding (on-device only).
     */
    @Test public void sourcePickerSwitchesStreamInPlace() throws Exception {
        Context app = ApplicationProvider.getApplicationContext();
        RepositoryProvider.use(DemoMatchRepository.reload(app));
        com.novyra.tv.model.Match m = RepositoryProvider.get(app).byId("demo_live");
        final java.util.List<String> requested = new java.util.ArrayList<>();
        final PlayerActivity.PlayerFactory realFactory = PlayerActivity.playerFactory;
        PlayerActivity.playerFactory = (ctx, c, onError) -> new PlayerActivity.PlayerHandle() {
            @Override public void setSource(String url) { requested.add(url); }
            @Override public void prepareAndPlay() { }
            @Override public void setUiVisibilityListener(PlayerActivity.UiVisibilityListener l) { }
            @Override public void release() { }
        };
        try {
            Intent i = PlayerActivity.buildIntent(app, m.streams, m.home.name + " × " + m.away.name, 0);
            try (ActivityScenario<PlayerActivity> sc = ActivityScenario.launch(i)) {
                sc.onActivity(a -> {
                    assertEquals(View.VISIBLE, a.findViewById(R.id.btnSource).getVisibility());
                    android.widget.TextView tvSource = a.findViewById(R.id.tvSource);
                    assertTrue(tvSource.getText().toString().contains(m.streams.get(0).label));
                    assertEquals(m.streams.get(0).url, requested.get(requested.size() - 1));

                    a.findViewById(R.id.btnSource).performClick();
                    android.widget.PopupMenu picker = a.activePicker;
                    assertNotNull("picker must actually open", picker);
                    assertEquals(3, picker.getMenu().size());
                    for (int j = 0; j < 3; j++) {
                        assertEquals(m.streams.get(j).label,
                                picker.getMenu().getItem(j).getTitle().toString());
                    }
                    try {
                        renderPickerList(picker);
                    } catch (Exception e) {
                        throw new RuntimeException(e);
                    }

                    // Select link 2: label + requested URL switch, activity stays open.
                    picker.getMenu().performIdentifierAction(1, 0);
                    assertEquals(m.streams.get(1).url, requested.get(requested.size() - 1));
                    assertTrue(tvSource.getText().toString().contains(m.streams.get(1).label));
                    assertFalse(a.isFinishing());
                });
            }
        } finally {
            PlayerActivity.playerFactory = realFactory;
        }
    }

    /**
     * Overlay visibility: the top bar (back, source switch, notice) is hidden while
     * watching; it appears when the player controller appears (screen tap) and hides
     * with it (controller auto-timeout). The listener captured here is the real
     * production wiring; the visibility events themselves are simulated.
     */
    @Test public void overlayHiddenUntilControllerShows() {
        Context app = ApplicationProvider.getApplicationContext();
        RepositoryProvider.use(DemoMatchRepository.reload(app));
        com.novyra.tv.model.Match m = RepositoryProvider.get(app).byId("demo_live");
        final PlayerActivity.UiVisibilityListener[] ui = new PlayerActivity.UiVisibilityListener[1];
        final PlayerActivity.PlayerFactory realFactory = PlayerActivity.playerFactory;
        PlayerActivity.playerFactory = (ctx, c, onError) -> new PlayerActivity.PlayerHandle() {
            @Override public void setSource(String url) { }
            @Override public void prepareAndPlay() { }
            @Override public void setUiVisibilityListener(PlayerActivity.UiVisibilityListener l) { ui[0] = l; }
            @Override public void release() { }
        };
        try {
            Intent i = PlayerActivity.buildIntent(app, m.streams, "t", 0);
            try (ActivityScenario<PlayerActivity> sc = ActivityScenario.launch(i)) {
                sc.onActivity(a -> {
                    android.view.View bar = a.findViewById(R.id.topBar);
                    assertEquals(View.GONE, bar.getVisibility());
                    assertNotNull("player must register the overlay listener", ui[0]);
                    ui[0].onVisibilityChanged(View.VISIBLE);
                    assertEquals(View.VISIBLE, bar.getVisibility());
                    ui[0].onVisibilityChanged(View.GONE);
                    assertEquals(View.GONE, bar.getVisibility());
                });
            }
        } finally {
            PlayerActivity.playerFactory = realFactory;
        }
    }

    @Test public void singleStreamHidesSourceButton() {
        Context app = ApplicationProvider.getApplicationContext();
        RepositoryProvider.use(DemoMatchRepository.reload(app));
        com.novyra.tv.model.Match m = RepositoryProvider.get(app).byId("demo_done2");
        assertEquals(1, m.streams.size());
        final PlayerActivity.PlayerFactory realFactory = PlayerActivity.playerFactory;
        PlayerActivity.playerFactory = (ctx, c, onError) -> new PlayerActivity.PlayerHandle() {
            @Override public void setSource(String url) { }
            @Override public void prepareAndPlay() { }
            @Override public void setUiVisibilityListener(PlayerActivity.UiVisibilityListener l) { }
            @Override public void release() { }
        };
        try {
            Intent i = PlayerActivity.buildIntent(app, m.streams, "t", 0);
            try (ActivityScenario<PlayerActivity> sc = ActivityScenario.launch(i)) {
                sc.onActivity(a -> assertEquals(View.GONE,
                        a.findViewById(R.id.btnSource).getVisibility()));
            }
        } finally {
            PlayerActivity.playerFactory = realFactory;
        }
    }

    private static android.widget.TextView findTitle(android.view.View v) {
        if (v instanceof android.widget.TextView) return (android.widget.TextView) v;
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int k = 0; k < g.getChildCount(); k++) {
                android.widget.TextView t = findTitle(g.getChildAt(k));
                if (t != null) return t;
            }
        }
        return null;
    }

    /** Renders the open picker's actual ListView (the view the popup displays). */
    private static void renderPickerList(android.widget.PopupMenu picker) throws Exception {
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks();
        java.lang.reflect.Field f = android.widget.PopupMenu.class.getDeclaredField("mPopup");
        f.setAccessible(true);
        Object helper = f.get(picker);
        Object popup = helper.getClass().getMethod("getPopup").invoke(helper);
        android.widget.ListView lv = (android.widget.ListView)
                popup.getClass().getMethod("getListView").invoke(popup);
        if (lv.getCount() != 3) throw new IllegalStateException("picker items=" + lv.getCount());
        // Render each menu row fresh from the picker's own adapter, stacked. Rows that
        // were never attached to the popup window render at the correct scale; the
        // attached list applies an extra density factor in JVM rendering only.
        android.view.View[] rows = new android.view.View[lv.getCount()];
        int w = 0;
        int h = 0;
        for (int j = 0; j < rows.length; j++) {
            rows[j] = lv.getAdapter().getView(j, null, lv);
            rows[j].measure(
                    android.view.View.MeasureSpec.makeMeasureSpec(0, android.view.View.MeasureSpec.UNSPECIFIED),
                    android.view.View.MeasureSpec.makeMeasureSpec(0, android.view.View.MeasureSpec.UNSPECIFIED));
            w = Math.max(w, rows[j].getMeasuredWidth());
            h += rows[j].getMeasuredHeight();
        }
        if (w <= 0 || h <= 0) throw new IllegalStateException("picker rows not measurable");
        android.graphics.Bitmap bmp = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888);
        android.graphics.Canvas canvas = new android.graphics.Canvas(bmp);
        canvas.drawColor(0xFF202020);
        int y = 0;
        for (android.view.View row : rows) {
            row.layout(0, 0, w, row.getMeasuredHeight());
            canvas.save();
            canvas.translate(0, y);
            row.draw(canvas);
            canvas.restore();
            y += row.getMeasuredHeight();
        }
        java.io.File dir = new java.io.File(System.getProperty("user.dir"), "build/outputs/screenshots");
        dir.mkdirs();
        java.io.File out = new java.io.File(dir, "demo_player_picker.png");
        try (java.io.FileOutputStream o = new java.io.FileOutputStream(out)) {
            bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, o);
        }
        if (!out.isFile() || out.length() == 0) throw new IllegalStateException("screenshot not written");
    }

    @Test public void playerActivityLockedToLandscape() throws Exception {
        Context app = ApplicationProvider.getApplicationContext();
        android.content.pm.ActivityInfo info = app.getPackageManager().getActivityInfo(
                new android.content.ComponentName(app, PlayerActivity.class), 0);
        assertEquals(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE,
                info.screenOrientation);
    }

    /**
     * Player-screen layout proof: inflates activity_player with the app theme and
     * explicit RTL direction, and renders both states: default (nothing over the
     * video, what the viewer sees while watching) and on-tap (the overlay the
     * controller-visibility wiring reveals: back, source switch, notice). The
     * ExoPlayer surface itself is not exercised off-device.
     */
    @Test public void renderDemoPlayerScreen() throws Exception {
        Context app = ApplicationProvider.getApplicationContext();
        Context themed = new android.view.ContextThemeWrapper(app, com.novyra.tv.R.style.Theme_NovyraTV);
        android.view.View root = android.view.LayoutInflater.from(themed)
                .inflate(com.novyra.tv.R.layout.activity_player, null);
        root.setLayoutDirection(android.view.View.LAYOUT_DIRECTION_RTL);
        // Default state: overlay hidden, pure video area.
        renderView(root, "demo_player_clean", H, W);
        // On-tap state: overlay visible with the fields onCreate fills.
        root.findViewById(com.novyra.tv.R.id.topBar).setVisibility(android.view.View.VISIBLE);
        ((android.widget.TextView) root.findViewById(com.novyra.tv.R.id.tvSource))
                .setText(app.getString(com.novyra.tv.R.string.test_stream_notice)
                        + "\nرابط ١ - بث مباشر تجريبي (قناة اختبار Mux العامة)");
        root.findViewById(com.novyra.tv.R.id.btnSource).setVisibility(android.view.View.VISIBLE);
        renderView(root, "demo_player_landscape", H, W);
        renderView(root, "demo_player_landscape_narrow", 1400, 700);
    }

    private static void renderView(android.view.View root, String name, int w, int h) throws Exception {
        root.measure(makeMeasureSpec(w, EXACTLY), makeMeasureSpec(h, EXACTLY));
        root.layout(0, 0, w, h);
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File dir = new File(System.getProperty("user.dir"), "build/outputs/screenshots");
        dir.mkdirs();
        File out = new File(dir, name + ".png");
        try (FileOutputStream o = new FileOutputStream(out)) {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, o);
        }
        if (!out.isFile() || out.length() == 0) throw new IllegalStateException("screenshot not written");
    }

    private static void render(Activity activity, String name) throws Exception {
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks();
        View root = activity.getWindow().getDecorView();
        root.measure(makeMeasureSpec(W, EXACTLY), makeMeasureSpec(H, EXACTLY));
        root.layout(0, 0, W, H);
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File dir = new File(System.getProperty("user.dir"), "build/outputs/screenshots");
        dir.mkdirs();
        File out = new File(dir, name + ".png");
        try (FileOutputStream o = new FileOutputStream(out)) {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, o);
        }
        if (!out.isFile() || out.length() == 0) throw new IllegalStateException("screenshot not written");
    }
}
