package com.novyra.tv.ui;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.PopupMenu;
import android.widget.TextView;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.PlayerView;
import com.novyra.tv.R;
import com.novyra.tv.model.MatchStream;
import java.util.ArrayList;
import java.util.List;

/**
 * HLS playback, locked to landscape with immersive full-screen video. Wired to matches
 * only through MatchStream, whose real sources are agreed later; until then only clearly
 * labeled test streams reach this screen. When a match carries several stream links the
 * user switches between them here without leaving the player.
 *
 * PlayerHandle is the seam between switching logic and ExoPlayer: production builds an
 * ExoPlayer-backed handle; Robolectric tests inject a recording fake via playerFactory
 * to assert which URL a switch requests. That asserts intended playback calls only —
 * real decoding is verified on-device, never in unit tests.
 */
public class PlayerActivity extends AppCompatActivity {
    private static final String EXTRA_LABELS = "stream_labels";
    private static final String EXTRA_URLS = "stream_urls";
    private static final String EXTRA_TESTS = "stream_tests";
    private static final String EXTRA_INDEX = "stream_index";
    private static final String EXTRA_TITLE = "stream_title";

    public interface PlayerHandle {
        void setSource(String url);
        void prepareAndPlay();
        void setUiVisibilityListener(UiVisibilityListener listener);
        void release();
    }

    /** Mirrors the player controller's visibility so the top bar shows/hides with it. */
    public interface UiVisibilityListener {
        void onVisibilityChanged(int visibility);
    }

    public interface PlayerFactory {
        PlayerHandle create(Context ctx, FrameLayout container, Runnable onError);
    }

    /** Production wiring; tests replace this with a recording fake and restore it after. */
    public static PlayerFactory playerFactory = ExoPlayerHandle::new;

    private static class ExoPlayerHandle implements PlayerHandle {
        private final ExoPlayer exo;
        private final PlayerView pv;
        private String url;

        ExoPlayerHandle(Context ctx, FrameLayout container, Runnable onError) {
            pv = new PlayerView(ctx);
            pv.setUseController(true);
            container.addView(pv, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
            exo = new ExoPlayer.Builder(ctx).build();
            pv.setPlayer(exo);
            exo.addListener(new Player.Listener() {
                @Override public void onPlayerError(PlaybackException error) {
                    onError.run();
                }
            });
        }

        @Override public void setSource(String url) {
            this.url = url;
            exo.setMediaItem(MediaItem.fromUri(url));
        }

        @Override public void setUiVisibilityListener(UiVisibilityListener listener) {
            pv.setControllerVisibilityListener(
                    (PlayerView.ControllerVisibilityListener) listener::onVisibilityChanged);
        }

        @Override public void prepareAndPlay() {
            exo.prepare();
            exo.play();
        }

        @Override public void release() {
            exo.release();
        }
    }

    public static Intent buildIntent(Context ctx, List<MatchStream> streams, String title, int index) {
        String[] labels = new String[streams.size()];
        String[] urls = new String[streams.size()];
        boolean[] tests = new boolean[streams.size()];
        for (int i = 0; i < streams.size(); i++) {
            MatchStream s = streams.get(i);
            labels[i] = s.label;
            urls[i] = s.url;
            tests[i] = s.testStream;
        }
        Intent i = new Intent(ctx, PlayerActivity.class);
        i.putExtra(EXTRA_LABELS, labels);
        i.putExtra(EXTRA_URLS, urls);
        i.putExtra(EXTRA_TESTS, tests);
        i.putExtra(EXTRA_INDEX, index);
        i.putExtra(EXTRA_TITLE, title);
        return i;
    }

    public static void start(Context ctx, List<MatchStream> streams, String title, int index) {
        ctx.startActivity(buildIntent(ctx, streams, title, index));
    }

    private PlayerHandle player;
    private FrameLayout container;
    private View errorView;
    private View topBar;
    private TextView tvSource;
    private final List<MatchStream> streams = new ArrayList<>();
    private int current = 0;
    /** The currently open source picker, exposed for picker assertions in tests. */
    public PopupMenu activePicker;

    @Override protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_player);
        enterImmersive();

        container = findViewById(R.id.videoContainer);
        errorView = findViewById(R.id.errorView);
        topBar = findViewById(R.id.topBar);
        tvSource = findViewById(R.id.tvSource);

        Intent intent = getIntent();
        String[] labels = intent.getStringArrayExtra(EXTRA_LABELS);
        String[] urls = intent.getStringArrayExtra(EXTRA_URLS);
        boolean[] tests = intent.getBooleanArrayExtra(EXTRA_TESTS);
        if (labels == null || urls == null || urls.length == 0 || labels.length != urls.length) {
            finish();
            return;
        }
        for (int i = 0; i < urls.length; i++) {
            streams.add(new MatchStream(labels[i], urls[i], tests != null && tests[i]));
        }
        current = Math.max(0, Math.min(intent.getIntExtra(EXTRA_INDEX, 0), streams.size() - 1));

        // No title in the player by design (user decision 2026-11-29): the overlay
        // carries only back, the source switch and the active-link notice.
        ((ImageButton) findViewById(R.id.btnBack)).setOnClickListener(v -> finish());
        findViewById(R.id.btnRetry).setOnClickListener(v -> {
            errorView.setVisibility(View.GONE);
            playCurrent();
        });

        Button btnSource = findViewById(R.id.btnSource);
        if (streams.size() > 1) {
            btnSource.setVisibility(View.VISIBLE);
            btnSource.setOnClickListener(v -> showSourcePicker());
        }
        updateSourceLabel();
        playCurrent();
    }

    private void enterImmersive() {
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                        | View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
    }

    private void showSourcePicker() {
        PopupMenu menu = new PopupMenu(this, findViewById(R.id.btnSource));
        for (int i = 0; i < streams.size(); i++) {
            menu.getMenu().add(0, i, i, streams.get(i).label);
        }
        menu.setOnMenuItemClickListener(item -> {
            switchSource(item.getItemId());
            return true;
        });
        menu.show();
        activePicker = menu;
    }

    private void switchSource(int index) {
        if (index == current || index < 0 || index >= streams.size()) return;
        current = index;
        updateSourceLabel();
        if (player != null) {
            player.setSource(streams.get(current).url);
            player.prepareAndPlay();
        } else {
            playCurrent();
        }
    }

    private void updateSourceLabel() {
        MatchStream s = streams.get(current);
        tvSource.setText(s.testStream
                ? getString(R.string.test_stream_notice) + "\n" + s.label
                : s.label);
    }

    private void playCurrent() {
        if (player == null) {
            player = playerFactory.create(this, container,
                    () -> errorView.setVisibility(View.VISIBLE));
            // The top bar rides the controller's visibility: hidden until the
            // viewer taps the screen, auto-hidden with the controller timeout.
            player.setUiVisibilityListener(vis -> topBar.setVisibility(vis));
        }
        player.setSource(streams.get(current).url);
        player.prepareAndPlay();
    }

    @Override protected void onStop() {
        super.onStop();
        if (player != null) { player.release(); player = null; }
    }

    @Override protected void onRestart() {
        super.onRestart();
        if (player == null && !streams.isEmpty()) playCurrent();
    }
}
