package com.novyra.tv;

import static android.view.View.MeasureSpec.EXACTLY;
import static android.view.View.MeasureSpec.makeMeasureSpec;
import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.widget.ScrollView;
import androidx.recyclerview.widget.RecyclerView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import com.novyra.tv.data.OpenLigaDbMatchRepository;
import com.novyra.tv.data.RepositoryProvider;
import com.novyra.tv.model.Match;
import com.novyra.tv.model.MatchStatus;
import com.novyra.tv.model.Team;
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

/**
 * Forced-Arabic RTL renders (locale ar -> layout direction RTL): visual proof
 * that score rows, long team names, footer and scroll-bottom states hold up in
 * the mirrored layout Ahmad's device will actually use. Layout-stress fixtures
 * with synthetic long names exist only in this test; they never ship.
 */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "ar-xxhdpi")
public class RtlScreenshotTest {
    private static final int W = 1080;
    private static final int H = 2340;

    private static String read(String name) throws Exception {
        InputStream in = RtlScreenshotTest.class.getClassLoader().getResourceAsStream(name);
        byte[] b = new byte[in.available()];
        int off = 0, n;
        while ((n = in.read(b, off, b.length - off)) > 0) off += n;
        in.close();
        return new String(b, StandardCharsets.UTF_8);
    }

    private static List<Match> realFixtures() throws Exception {
        List<Match> out = new ArrayList<>();
        OpenLigaDbMatchRepository.parseLeague(read("oldb/ucl2026.json"), out);
        OpenLigaDbMatchRepository.parseLeague(read("oldb/bl1_2026.json"), out);
        out.sort(java.util.Comparator.comparingLong(m -> m.kickoffEpochMs));
        return out;
    }

    /** Layout-stress only: very long mixed-script names, finished, provider-style scores. */
    private static Match longNameMatch(String id, String homeName, String awayName, long kickoff) {
        return new Match(id, new Team(homeName, null), new Team(awayName, null),
                "Champions League 2026/2027", "Stadion am Sehr Langen Namen der Stadt", "", "",
                kickoff, MatchStatus.FINISHED, null, false, 4, 3, 2, 1);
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

    @Test public void rtlHomeTopWithLongNames() throws Exception {
        List<Match> list = realFixtures();
        list.add(0, longNameMatch("stress-latin",
                "Borussia Verein fuer Leibesuebungen Moenchengladbach 1900",
                "Tottenham Hotspur Football Club London", 1764300600000L));
        list.add(1, longNameMatch("stress-arabic",
                "نادي الاتحاد العربي الرياضي لكرة القدم",
                "نادي النجمة الرياضي اللبناني لكرة القدم", 1764304200000L));
        RepositoryProvider.use(OpenLigaDbMatchRepository.of(list));
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(a -> {
                try { render(a, "rtl-home"); } catch (Exception e) { throw new RuntimeException(e); }
            });
        }
    }

    /** Redesign preview with real provider fixtures; crests only seeded when CREST_DIR holds them. */
    @Test public void rtlRedesignPreview() throws Exception {
        List<Match> list = realFixtures();
        String dir = System.getenv("CREST_DIR");
        int seeded = 0;
        if (dir != null) {
            for (Match m : list) for (Team t : new Team[]{m.home, m.away}) {
                if (t.iconUrl == null) continue;
                File f = new File(dir, sha1(t.iconUrl) + ".png");
                if (f.exists()) {
                    android.graphics.Bitmap b = android.graphics.BitmapFactory.decodeFile(f.getPath());
                    if (b != null) { com.novyra.tv.ui.CrestLoader.seed(t.iconUrl, b); seeded++; }
                }
            }
        }
        System.out.println("crests seeded: " + seeded);
        RepositoryProvider.use(OpenLigaDbMatchRepository.of(list));
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(a -> {
                try {
                    render(a, "redesign-home");
                    RecyclerView rv = a.findViewById(R.id.rvMatches);
                    rv.scrollToPosition(rv.getAdapter().getItemCount() - 1);
                    ShadowLooper.runUiThreadTasksIncludingDelayedTasks();
                    render(a, "redesign-home-bottom");
                } catch (Exception e) { throw new RuntimeException(e); }
            });
        }
    }

    @Test public void rtlRedesignDetailPreview() throws Exception {
        List<Match> list = realFixtures();
        Match finished = null;
        for (Match m : list) if (m.homeScore != null && m.homeScoreHt != null) { finished = m; break; }
        RepositoryProvider.use(OpenLigaDbMatchRepository.of(list));
        Intent intent = new Intent(ApplicationProvider.getApplicationContext(), MatchDetailActivity.class);
        intent.putExtra("match_id", finished.id);
        try (ActivityScenario<MatchDetailActivity> scenario = ActivityScenario.launch(intent)) {
            scenario.onActivity(a -> { try { render(a, "redesign-detail"); } catch (Exception e) { throw new RuntimeException(e); } });
        }
    }

    private static String sha1(String s) throws Exception {
        java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-1");
        StringBuilder sb = new StringBuilder();
        for (byte x : md.digest(s.getBytes(StandardCharsets.UTF_8))) sb.append(String.format("%02x", x));
        return sb.toString();
    }

    @Test public void rtlHomeScrolledToBottom() throws Exception {
        List<Match> list = realFixtures();
        RepositoryProvider.use(OpenLigaDbMatchRepository.of(list));
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(a -> {
                try {
                    ShadowLooper.runUiThreadTasksIncludingDelayedTasks();
                    RecyclerView rv = a.findViewById(R.id.rvMatches);
                    rv.scrollToPosition(rv.getAdapter().getItemCount() - 1);
                    render(a, "rtl-home-bottom");
                } catch (Exception e) { throw new RuntimeException(e); }
            });
        }
    }

    @Test public void rtlDetailRealFinished() throws Exception {
        List<Match> list = realFixtures();
        Match finished = null;
        for (Match m : list) {
            if (m.homeScore != null && m.homeScoreHt != null) { finished = m; break; }
        }
        RepositoryProvider.use(OpenLigaDbMatchRepository.of(list));
        Intent intent = new Intent(ApplicationProvider.getApplicationContext(), MatchDetailActivity.class);
        intent.putExtra("match_id", finished.id);
        try (ActivityScenario<MatchDetailActivity> scenario = ActivityScenario.launch(intent)) {
            scenario.onActivity(a -> {
                try {
                    render(a, "rtl-detail");
                    android.widget.FrameLayout content = a.findViewById(android.R.id.content);
                    if (content.getChildAt(0) instanceof ScrollView) {
                        ((ScrollView) content.getChildAt(0)).fullScroll(View.FOCUS_DOWN);
                        render(a, "rtl-detail-bottom");
                    }
                } catch (Exception e) { throw new RuntimeException(e); }
            });
        }
    }

    @Test public void rtlDetailLongNames() throws Exception {
        Match m = longNameMatch("stress-detail",
                "Borussia Verein fuer Leibesuebungen Moenchengladbach 1900",
                "نادي الاتحاد العربي الرياضي لكرة القدم", 1764300600000L);
        List<Match> list = new ArrayList<>();
        list.add(m);
        RepositoryProvider.use(OpenLigaDbMatchRepository.of(list));
        Intent intent = new Intent(ApplicationProvider.getApplicationContext(), MatchDetailActivity.class);
        intent.putExtra("match_id", m.id);
        try (ActivityScenario<MatchDetailActivity> scenario = ActivityScenario.launch(intent)) {
            scenario.onActivity(a -> {
                try { render(a, "rtl-detail-long"); } catch (Exception e) { throw new RuntimeException(e); }
            });
        }
    }
}
