package com.novyra.tv.data;

import android.content.Context;
import com.novyra.tv.model.Match;
import com.novyra.tv.model.MatchStream;
import com.novyra.tv.model.Team;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Demo repository: clearly labeled fictional fixtures bundled in assets/matches.json.
 * Kickoff times are stored as offsets from "now" so every app state (live, today,
 * tomorrow, finished) is visible in the demo. Replace with a real fixtures provider
 * once a licensed data source is agreed.
 */
public class DemoMatchRepository implements MatchRepository {
    private static DemoMatchRepository instance;
    private final List<Match> matches = new ArrayList<>();

    public static synchronized DemoMatchRepository get(Context ctx) {
        if (instance == null) instance = new DemoMatchRepository(ctx.getApplicationContext());
        return instance;
    }

    /** Re-parse the catalog so offset-based kickoffs (and the demo LIVE state) anchor to now. */
    public static synchronized DemoMatchRepository reload(Context ctx) {
        instance = new DemoMatchRepository(ctx.getApplicationContext());
        return instance;
    }

    private DemoMatchRepository(Context ctx) {
        try {
            InputStream in = ctx.getAssets().open("matches.json");
            BufferedReader r = new BufferedReader(new InputStreamReader(in, "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = r.readLine()) != null) sb.append(line);
            r.close();
            parse(sb.toString(), System.currentTimeMillis(), matches);
        } catch (Exception e) {
            throw new IllegalStateException("matches.json invalid", e);
        }
        matches.sort(Comparator.comparingLong(m -> m.kickoffEpochMs));
    }

    static com.novyra.tv.model.MatchStatus deriveDemoStatus(long offsetMin) {
        if (offsetMin >= 0) return com.novyra.tv.model.MatchStatus.SCHEDULED;
        if (offsetMin >= -120) return com.novyra.tv.model.MatchStatus.LIVE;
        return com.novyra.tv.model.MatchStatus.FINISHED;
    }

    static void parse(String json, long nowMs, List<Match> out) throws Exception {
        JSONObject root = new JSONObject(json);
        boolean demo = root.optBoolean("demo", true);
        JSONArray arr = root.getJSONArray("matches");
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.getJSONObject(i);
            java.util.List<MatchStream> streams = new ArrayList<>();
            if (o.has("streams")) {
                JSONArray sa = o.getJSONArray("streams");
                for (int j = 0; j < sa.length(); j++) {
                    JSONObject s = sa.getJSONObject(j);
                    streams.add(new MatchStream(s.getString("label"), s.getString("url"), s.optBoolean("test", false)));
                }
            } else if (o.has("stream")) {
                JSONObject s = o.getJSONObject("stream");
                streams.add(new MatchStream(s.getString("label"), s.getString("url"), s.optBoolean("test", false)));
            }
            long offsetMin = o.getLong("offsetMinutes");
            out.add(new Match(
                    o.getString("id"),
                    new Team(o.getString("home"), o.optString("homeShort", "")),
                    new Team(o.getString("away"), o.optString("awayShort", "")),
                    o.getString("competition"),
                    o.optString("stadium", ""),
                    o.optString("commentator", ""),
                    o.optString("broadcaster", ""),
                    nowMs + offsetMin * 60_000L,
                    // DEMO ONLY: status derived from the fixture offset. A real provider
                    // supplies status from its own data; never infer it from kickoff time.
                    deriveDemoStatus(offsetMin),
                    demo, streams, null, null, null, null));
        }
    }

    @Override public List<Match> matches() { return new ArrayList<>(matches); }

    @Override public Match byId(String id) {
        for (Match m : matches) if (m.id.equals(id)) return m;
        return null;
    }
}
