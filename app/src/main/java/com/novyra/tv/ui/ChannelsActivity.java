package com.novyra.tv.ui;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.novyra.tv.R;
import com.novyra.tv.data.ChannelRepository;
import com.novyra.tv.data.M3uParser;
import com.novyra.tv.model.Channel;
import com.novyra.tv.model.MatchStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Channels screen: plays an M3U playlist the user supplies (e.g. his own paid
 * subscription) or the ready free option (iptv-org's public sports list - free,
 * publicly available streams only). No pirated match streams are bundled or
 * searched for. Tapping a channel opens it in the same landscape player used for
 * matches.
 */
public class ChannelsActivity extends AppCompatActivity {
    private ChannelRepository repo;
    private ChannelAdapter adapter;
    private EditText urlField;
    private TextView status;
    private TextView attribution;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private boolean loading;
    /** Test seam: when set, onCreate shows these channels without prefs, cache or network. */
    public static java.util.function.Supplier<List<Channel>> testChannels;

    @Override protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_channels);
        repo = new ChannelRepository(this);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        urlField = findViewById(R.id.etPlaylistUrl);
        status = findViewById(R.id.tvChannelStatus);
        attribution = findViewById(R.id.tvChannelsAttribution);

        RecyclerView rv = findViewById(R.id.rvChannels);
        rv.setLayoutManager(new LinearLayoutManager(this));
        adapter = new ChannelAdapter(this::play);
        rv.setAdapter(adapter);

        findViewById(R.id.btnLoadPlaylist).setOnClickListener(v -> {
            String url = urlField.getText().toString().trim();
            if (url.isEmpty()) {
                showStatus(getString(R.string.playlist_url_missing));
                return;
            }
            load(url);
        });
        findViewById(R.id.btnFreePlaylist).setOnClickListener(v -> {
            urlField.setText(ChannelRepository.DEFAULT_FREE_URL);
            load(ChannelRepository.DEFAULT_FREE_URL);
        });
        ((EditText) findViewById(R.id.etChannelSearch)).addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {
                adapter.filter(s.toString());
            }
            @Override public void afterTextChanged(Editable s) { }
        });

        if (testChannels != null) {
            List<Channel> seeded = testChannels.get();
            adapter.submit(seeded);
            status.setText(getString(R.string.playlist_loaded_count, seeded.size()));
        } else {
            restore();
        }
    }

    /** Show the cached list instantly; silently refetch only when the cache went stale. */
    private void restore() {
        String saved = repo.savedUrl();
        if (saved == null) {
            showStatus(getString(R.string.playlist_empty));
            return;
        }
        urlField.setText(saved);
        String cached = repo.cachedBody();
        if (cached != null) {
            showChannels(M3uParser.parse(cached), saved);
        }
        if ((cached == null || repo.needsRefresh())
                && !android.os.Build.FINGERPRINT.contains("robolectric")) {
            load(saved);
        }
    }

    private void load(String url) {
        if (loading) return;
        loading = true;
        showStatus(getString(R.string.playlist_loading));
        executor.execute(() -> {
            try {
                String body = repo.fetch(url);
                List<Channel> channels = M3uParser.parse(body);
                runOnUiThread(() -> {
                    loading = false;
                    showChannels(channels, url);
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    loading = false;
                    showStatus(getString(R.string.playlist_error));
                });
            }
        });
    }

    private void showChannels(List<Channel> channels, String url) {
        adapter.submit(channels);
        if (channels.isEmpty()) {
            showStatus(getString(R.string.playlist_empty));
        } else {
            status.setText(getString(R.string.playlist_loaded_count, channels.size()));
            status.setTextColor(0xFF8B95A5);
        }
        // The ready free list is credited; a user's own playlist needs no attribution.
        attribution.setVisibility(repo.isDefaultFreeUrl(url) ? View.VISIBLE : View.GONE);
    }

    private void showStatus(String msg) {
        status.setText(msg);
        status.setTextColor(0xFF8B95A5);
    }

    private void play(Channel c) {
        List<MatchStream> one = new ArrayList<>();
        one.add(new MatchStream(c.name, c.url, false));
        PlayerActivity.start(this, one, c.name, 0);
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        executor.shutdown();
    }
}
