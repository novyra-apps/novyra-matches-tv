package com.novyra.tv.data;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * Fetches and stores the user's channel playlist (M3U). Two sanctioned sources only:
 * the ready free list (iptv-org's public sports playlist - publicly available,
 * free-to-air streams aggregated by the iptv-org project) or a playlist URL the
 * user pastes himself (e.g. from his own paid IPTV subscription). The app never
 * bundles or searches for pirated match streams.
 * The last fetched playlist is cached on disk so the channel list survives offline
 * reopens; the fetch itself is explicit (user taps) plus an automatic refetch only
 * when the screen is opened and the cache is older than REFRESH_MS.
 */
public class ChannelRepository {
    /** Ready free option: iptv-org's public sports category list (https://github.com/iptv-org/iptv). */
    public static final String DEFAULT_FREE_URL = "https://iptv-org.github.io/iptv/categories/sports.m3u";
    static final String USER_AGENT = "NovyraTV/0.12 (Android matches app)";
    private static final String PREFS = "novyra_channels";
    private static final String KEY_URL = "playlist_url";
    private static final String KEY_FETCHED = "playlist_fetched_ms";
    private static final String CACHE_FILE = "playlist.m3u";
    private static final long REFRESH_MS = 6 * 60 * 60 * 1000L; // 6 h
    private static final int MAX_BYTES = 12 * 1024 * 1024; // playlists are text; refuse absurd sizes

    private final Context ctx;

    public ChannelRepository(Context ctx) {
        this.ctx = ctx.getApplicationContext();
    }

    public String savedUrl() {
        return prefs().getString(KEY_URL, null);
    }

    public long fetchedAtMs() {
        return prefs().getLong(KEY_FETCHED, 0);
    }

    public boolean isDefaultFreeUrl(String url) {
        return DEFAULT_FREE_URL.equals(url);
    }

    public boolean needsRefresh() {
        return savedUrl() != null
                && System.currentTimeMillis() - fetchedAtMs() > REFRESH_MS;
    }

    /** Last successfully fetched playlist body, or null when none is cached. */
    public String cachedBody() {
        File f = new File(ctx.getFilesDir(), CACHE_FILE);
        if (!f.exists()) return null;
        try {
            byte[] b = new byte[(int) f.length()];
            try (FileInputStream in = new FileInputStream(f)) {
                int off = 0;
                while (off < b.length) {
                    int n = in.read(b, off, b.length - off);
                    if (n < 0) break;
                    off += n;
                }
            }
            return new String(b, StandardCharsets.UTF_8);
        } catch (Exception e) {
            return null;
        }
    }

    /** Blocking; call off the main thread. Fetches, validates, caches and remembers the URL. */
    public String fetch(String url) throws Exception {
        String body = httpGet(url);
        if (!body.contains("#EXTINF")) {
            throw new IllegalArgumentException("not an M3U playlist");
        }
        try (FileOutputStream o = new FileOutputStream(new File(ctx.getFilesDir(), CACHE_FILE))) {
            o.write(body.getBytes(StandardCharsets.UTF_8));
        }
        prefs().edit()
                .putString(KEY_URL, url)
                .putLong(KEY_FETCHED, System.currentTimeMillis())
                .apply();
        return body;
    }

    private SharedPreferences prefs() {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static String httpGet(String u) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection();
        c.setRequestProperty("User-Agent", USER_AGENT);
        c.setConnectTimeout(15000);
        c.setReadTimeout(20000);
        c.setInstanceFollowRedirects(true);
        StringBuilder sb = new StringBuilder();
        try (BufferedReader r = new BufferedReader(
                new InputStreamReader(c.getInputStream(), StandardCharsets.UTF_8))) {
            char[] buf = new char[8192];
            int n;
            while ((n = r.read(buf)) > 0) {
                sb.append(buf, 0, n);
                if (sb.length() > MAX_BYTES) throw new IllegalStateException("playlist too large");
            }
        } finally {
            c.disconnect();
        }
        return sb.toString();
    }
}
