package com.novyra.tv.ui;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;
import android.util.LruCache;
import android.widget.ImageView;
import com.novyra.tv.model.Team;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Shows a team crest from the URL the data provider supplies for that team, never from a
 * substitute source. Crests are third-party trademarks and their reuse rights are NOT verified:
 * this loader only displays the provider-supplied image. When there is no usable image (none
 * supplied, plain HTTP that fails, SVG that cannot be decoded, scraped image-cache hosts that
 * are skipped, network error) the team gets a neutral monogram badge instead.
 */
public final class CrestLoader {
    private static final LruCache<String, Bitmap> CACHE = new LruCache<>(80);
    private static final ExecutorService POOL = Executors.newFixedThreadPool(3);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final String UA = "NovyraTV/0.7 (Android matches app)";

    /** Provider crests stay OFF until their rights are qualified; monograms only. */
    public static volatile boolean SHOW_PROVIDER_CRESTS = false;

    private CrestLoader() {}

    /** Test/preview hook: pre-seed the cache. */
    public static void seed(String url, Bitmap b) { CACHE.put(url, b); }

    /** Provider URL to something fetchable and decodable, or null to use the monogram. */
    public static String resolve(String url) {
        if (url == null) return null;
        if (url.startsWith("data:image/")) return url;
        String u = url;
        if (u.startsWith("http://")) u = "https://" + u.substring(7);
        if (!u.startsWith("https://")) return null;
        String host = u.substring(8).split("/", 2)[0];
        // Scraped search/forum image caches: not a stable or appropriate crest source.
        if (host.equals("preview.redd.it") || host.endsWith("gstatic.com")) return null;
        String path = u.split("\\?")[0];
        if (path.toLowerCase().endsWith(".svg")) {
            // Android cannot decode SVG. Wikimedia serves a PNG rendering of any SVG at a
            // documented thumbnail path; use that only for Wikimedia-hosted files.
            if (host.equals("upload.wikimedia.org") && !path.contains("/thumb/")) {
                int i = path.indexOf("/wikipedia/");
                if (i < 0) return null;
                String rest = path.substring(i + "/wikipedia/".length()); // commons/1/1f/Name.svg
                String[] parts = rest.split("/");
                if (parts.length != 4) return null;
                String name = parts[3];
                return "https://upload.wikimedia.org/wikipedia/" + parts[0] + "/thumb/" + parts[1]
                        + "/" + parts[2] + "/" + name + "/250px-" + name + ".png";
            }
            if (path.contains("/thumb/") && host.equals("upload.wikimedia.org")) return u;
            return null;
        }
        return u;
    }

    public static void load(final ImageView iv, final Team team) {
        iv.setTag(team.name);
        iv.setImageDrawable(monogram(team));
        if (!SHOW_PROVIDER_CRESTS) return;
        final String url = resolve(team.iconUrl);
        if (url == null) return;
        Bitmap hit = CACHE.get(team.iconUrl);
        if (hit != null) { iv.setImageBitmap(hit); return; }
        POOL.execute(() -> {
            final Bitmap b = fetch(url);
            if (b == null) return;
            CACHE.put(team.iconUrl, b);
            MAIN.post(() -> { if (team.name.equals(iv.getTag())) iv.setImageBitmap(b); });
        });
    }

    private static Bitmap fetch(String url) {
        try {
            if (url.startsWith("data:")) {
                int c = url.indexOf("base64,");
                if (c < 0) return null;
                byte[] d = Base64.decode(url.substring(c + 7), Base64.DEFAULT);
                return BitmapFactory.decodeByteArray(d, 0, d.length);
            }
            HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(8000); c.setReadTimeout(8000);
            c.setRequestProperty("User-Agent", UA);
            if (c.getResponseCode() != 200) return null;
            try (InputStream in = c.getInputStream()) { return BitmapFactory.decodeStream(in); }
        } catch (Exception e) { return null; }
    }

    static Drawable monogram(Team t) {
        int size = 96;
        Bitmap b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        float[] hsv = { Math.abs(t.name.hashCode()) % 360, 0.35f, 0.55f };
        p.setColor(android.graphics.Color.HSVToColor(hsv));
        cv.drawCircle(size / 2f, size / 2f, size / 2f, p);
        p.setColor(0xFFEAF2FB);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setTextSize(36f);
        String ini = initials(t.name);
        cv.drawText(ini, size / 2f, size / 2f + 13f, p);
        return new BitmapDrawable(b);
    }

    static String initials(String name) {
        String[] w = name.replaceAll("[^\\p{L}\\p{N} ]", " ").trim().split("\\s+");
        StringBuilder sb = new StringBuilder();
        for (String x : w) {
            if (x.isEmpty() || x.matches("\\d+\\.?") || x.length() < 2 && sb.length() > 0) continue;
            sb.appendCodePoint(x.codePointAt(0));
            if (sb.length() >= 2) break;
        }
        if (sb.length() == 0) sb.append(name.isEmpty() ? "?" : name.substring(0, 1));
        return sb.toString().toUpperCase();
    }
}
