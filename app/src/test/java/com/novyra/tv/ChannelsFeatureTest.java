package com.novyra.tv;

import static android.view.View.MeasureSpec.EXACTLY;
import static android.view.View.MeasureSpec.makeMeasureSpec;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;
import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import com.novyra.tv.data.OpenLigaDbMatchRepository;
import com.novyra.tv.data.RepositoryProvider;
import com.novyra.tv.model.Channel;
import com.novyra.tv.model.Match;
import com.novyra.tv.ui.ChannelsActivity;
import com.novyra.tv.ui.MatchDetailActivity;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

/** Channels screen and the match-detail YouTube action (v0.12). */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "xxhdpi")
public class ChannelsFeatureTest {
    private static final int W = 1080;
    private static final int H = 2340;

    @After public void clearHook() {
        ChannelsActivity.testChannels = null;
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

    @Test public void channelsListRendersAndPlays() throws Exception {
        List<Channel> sample = Arrays.asList(
                new Channel("SSC Sport 1", "Sports", "", "https://ex.com/ssc1.m3u8"),
                new Channel("Dubai Sports", "Sports", "", "https://ex.com/dubai.m3u8"),
                new Channel("TRT Spor", "Sports", "", "https://ex.com/trt.m3u8"));
        ChannelsActivity.testChannels = () -> sample;
        try (ActivityScenario<ChannelsActivity> sc = ActivityScenario.launch(ChannelsActivity.class)) {
            sc.onActivity(a -> {
                androidx.recyclerview.widget.RecyclerView rv = a.findViewById(R.id.rvChannels);
                assertEquals(3, rv.getAdapter().getItemCount());
                TextView status = a.findViewById(R.id.tvChannelStatus);
                assertTrue(status.getText().toString().contains("3"));
                // Tapping a channel opens the player with its stream.
                rv.findViewHolderForAdapterPosition(0).itemView.performClick();
                Intent started = shadowOf(a).getNextStartedActivity();
                assertNotNull(started);
                String[] urls = started.getStringArrayExtra("stream_urls");
                assertNotNull(urls);
                assertEquals("https://ex.com/ssc1.m3u8", urls[0]);
                try { render(a, "channels"); } catch (Exception e) { throw new RuntimeException(e); }
            });
        }
    }

    @Test public void detailYoutubeButtonOpensYoutubeSearch() throws Exception {
        InputStream in = ChannelsFeatureTest.class.getClassLoader()
                .getResourceAsStream("oldb/ucl2026.json");
        byte[] b = new byte[in.available()];
        int off = 0, n;
        while ((n = in.read(b, off, b.length - off)) > 0) off += n;
        in.close();
        List<Match> real = new ArrayList<>();
        OpenLigaDbMatchRepository.parseLeague(new String(b, StandardCharsets.UTF_8), real);
        RepositoryProvider.use(OpenLigaDbMatchRepository.of(real));
        Intent i = new Intent(ApplicationProvider.getApplicationContext(), MatchDetailActivity.class);
        i.putExtra("match_id", real.get(0).id);
        try (ActivityScenario<MatchDetailActivity> sc = ActivityScenario.launch(i)) {
            sc.onActivity(a -> {
                a.findViewById(R.id.btnYoutube).performClick();
                Intent started = shadowOf(a).getNextStartedActivity();
                assertNotNull(started);
                assertEquals(Intent.ACTION_VIEW, started.getAction());
                assertTrue(started.getData().toString()
                        .startsWith("https://www.youtube.com/results?search_query="));
            });
        }
    }
}
