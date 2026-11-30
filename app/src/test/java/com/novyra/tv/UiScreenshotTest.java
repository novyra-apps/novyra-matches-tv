package com.novyra.tv;

import static android.view.View.MeasureSpec.EXACTLY;
import static android.view.View.MeasureSpec.makeMeasureSpec;
import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import com.novyra.tv.data.OpenLigaDbMatchRepository;
import com.novyra.tv.data.RepositoryProvider;
import com.novyra.tv.model.Match;
import com.novyra.tv.ui.MainActivity;
import com.novyra.tv.ui.MatchDetailActivity;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

/** Renders the UI with real OpenLigaDB fixtures (snapshots under test resources). */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "xxhdpi")
public class UiScreenshotTest {
    private static final int W = 1080;
    private static final int H = 2340;

    private static String read(String name) throws Exception {
        InputStream in = UiScreenshotTest.class.getClassLoader().getResourceAsStream(name);
        byte[] b = new byte[in.available()];
        int off = 0, n;
        while ((n = in.read(b, off, b.length - off)) > 0) off += n;
        in.close();
        return new String(b, StandardCharsets.UTF_8);
    }

    private static List<Match> loadRealFixtures() throws Exception {
        List<Match> out = new ArrayList<>();
        OpenLigaDbMatchRepository.parseLeague(read("oldb/ucl2026.json"), out);
        OpenLigaDbMatchRepository.parseLeague(read("oldb/bl1_2026.json"), out);
        out.sort(java.util.Comparator.comparingLong(m -> m.kickoffEpochMs));
        return out;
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
        try (FileOutputStream fos = new FileOutputStream(out)) {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, fos);
        }
        System.out.println("screenshot: " + out.getAbsolutePath());
    }

    @Test public void homeMatchesList() throws Exception {
        List<Match> real = loadRealFixtures();
        RepositoryProvider.use(OpenLigaDbMatchRepository.of(real));
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(a -> {
                try { render(a, "home"); } catch (Exception e) { throw new RuntimeException(e); }
            });
        }
    }

    @Test public void matchDetail() throws Exception {
        List<Match> real = loadRealFixtures();
        RepositoryProvider.use(OpenLigaDbMatchRepository.of(real));
        Intent intent = new Intent(ApplicationProvider.getApplicationContext(), MatchDetailActivity.class);
        intent.putExtra("match_id", real.get(0).id);
        try (ActivityScenario<MatchDetailActivity> scenario = ActivityScenario.launch(intent)) {
            scenario.onActivity(a -> {
                try { render(a, "detail"); } catch (Exception e) { throw new RuntimeException(e); }
            });
        }
    }
}
