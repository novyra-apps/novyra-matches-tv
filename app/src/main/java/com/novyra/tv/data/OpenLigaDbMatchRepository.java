package com.novyra.tv.data;

import com.novyra.tv.model.Match;
import com.novyra.tv.model.MatchStatus;
import com.novyra.tv.model.Team;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Live fixtures from OpenLigaDB (api.openligadb.de): free, no key, no registration.
 * Data license ODbL 1.0 (https://openligadb.de/en/license): commercial use allowed
 * with attribution - the app shows "Data from OpenLigaDB (www.openligadb.de),
 * licensed under ODbL 1.0" on the home screen (a Produced Work; no share-alike on
 * the app view, and we never redistribute a modified database).
 * Fair-use (https://beta.openligadb.de/en/terms-of-use): all requests go through RequestBudget
 * (per-league gap with jitter, probes only inside match windows, 6 h idle refetch, exponential
 * backoff, only while the app is open). User-Agent is the app name only (no contact yet). The
 * terms ask widely distributed apps to fetch centrally and serve from an own cache - still
 * pending before any wider distribution. There is NO live flag: the app never claims LIVE.
 * Field limits of the source: no stadium on the leagues we use (location is null),
 * no broadcaster, no commentator, no live flag - status is FINISHED only when the
 * provider says matchIsFinished, otherwise unknown (never inferred from time).
 */
public class OpenLigaDbMatchRepository implements MatchRepository {
    public static final String[][] LEAGUES = {
            {"ucl", "2026"},     // UEFA Champions League 2026/27
            {"uel2026", "2026"}, // UEFA Europa League 2026/27
            {"uecl2026", "2026"},// UEFA Conference League 2026/27 (added v0.11)
            {"pl", "2026"},      // Premier League 2026/27
            {"bl1", "2026"},     // Bundesliga 2026/27
    };
    static final String USER_AGENT = "NovyraTV/0.7 (Android matches app)";
    private static final String BASE = "https://api.openligadb.de/getmatchdata/%s/%s";

    private final List<Match> matches;
    /** Matches per league shortcut; empty for repositories built by of() (tests). */
    private final java.util.Map<String, List<Match>> byLeague;

    private OpenLigaDbMatchRepository(List<Match> matches) {
        this(matches, new java.util.LinkedHashMap<String, List<Match>>());
    }

    private OpenLigaDbMatchRepository(List<Match> matches, java.util.Map<String, List<Match>> byLeague) {
        this.matches = matches;
        this.byLeague = byLeague;
    }

    private static OpenLigaDbMatchRepository merge(java.util.Map<String, List<Match>> byLeague) {
        List<Match> all = new ArrayList<>();
        for (List<Match> l : byLeague.values()) all.addAll(l);
        all.sort(Comparator.comparingLong(m -> m.kickoffEpochMs));
        return new OpenLigaDbMatchRepository(all, byLeague);
    }

    public static String season(String shortcut) {
        for (String[] lg : LEAGUES) if (lg[0].equals(shortcut)) return lg[1];
        return null;
    }

    /** Blocking; call off the main thread. One request: the season of one league. */
    public static String fetchLeagueRaw(String shortcut) throws Exception {
        String season = season(shortcut);
        if (season == null) throw new IllegalArgumentException("unknown league " + shortcut);
        return httpGet(String.format(BASE, shortcut, season));
    }

    public static List<Match> parseRaw(String json) throws Exception {
        List<Match> l = new ArrayList<>();
        parseLeague(json, l);
        return l;
    }

    /** One request: the provider's current matchday number of a league. */
    public static int fetchCurrentGroup(String shortcut) throws Exception {
        return new JSONObject(httpGet("https://api.openligadb.de/getcurrentgroup/" + shortcut)).getInt("groupOrderID");
    }

    /** One request: last change stamp of one matchday. */
    public static String fetchStamp(String shortcut, int group) throws Exception {
        return httpGet("https://api.openligadb.de/getlastchangedate/" + shortcut + "/" + season(shortcut) + "/" + group).trim();
    }

    public static OpenLigaDbMatchRepository fromLeagues(java.util.Map<String, List<Match>> byLeague) {
        return merge(new java.util.LinkedHashMap<>(byLeague));
    }

    private static String httpGet(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(12_000);
        c.setReadTimeout(12_000);
        c.setRequestProperty("User-Agent", USER_AGENT);
        try {
            InputStream in = c.getInputStream();
            BufferedReader r = new BufferedReader(new InputStreamReader(in, "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = r.readLine()) != null) sb.append(line);
            r.close();
            return sb.toString();
        } finally {
            c.disconnect();
        }
    }

    public static void parseLeague(String json, List<Match> out) throws Exception {
        SimpleDateFormat iso = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US);
        iso.setTimeZone(TimeZone.getTimeZone("UTC"));
        JSONArray arr = new JSONArray(json);
        for (int i = 0; i < arr.length(); i++) {
            JSONObject e = arr.getJSONObject(i);
            Team home = new Team(e.getJSONObject("team1").getString("teamName"), "", e.getJSONObject("team1").optString("teamIconUrl", null));
            Team away = new Team(e.getJSONObject("team2").getString("teamName"), "", e.getJSONObject("team2").optString("teamIconUrl", null));
            String dateUtc = e.optString("matchDateTimeUTC", "");
            if (dateUtc.isEmpty()) continue;
            long kickoff = iso.parse(dateUtc).getTime();
            // Provider supplies only a finished flag; anything else stays unknown.
            MatchStatus status = e.optBoolean("matchIsFinished") ? MatchStatus.FINISHED : null;
            String stadium = "";
            JSONObject loc = e.optJSONObject("location");
            if (loc != null) stadium = loc.optString("locationStadium", "");
            Integer ft1 = null, ft2 = null, ht1 = null, ht2 = null;
            if (e.optBoolean("matchIsFinished")) {
                JSONArray results = e.optJSONArray("matchResults");
                if (results != null) {
                    for (int j = 0; j < results.length(); j++) {
                        JSONObject r = results.getJSONObject(j);
                        int type = r.optInt("resultTypeID");
                        if (type == 2) { ft1 = r.getInt("pointsTeam1"); ft2 = r.getInt("pointsTeam2"); }
                        else if (type == 1) { ht1 = r.getInt("pointsTeam1"); ht2 = r.getInt("pointsTeam2"); }
                    }
                }
            }
            out.add(new Match(
                    "oldb_" + e.optLong("matchID"),
                    home, away, e.optString("leagueName", ""), stadium,
                    "", "", // no commentator / broadcaster in this source
                    kickoff, status, null, false, ft1, ft2, ht1, ht2));
        }
    }

    /** Test/seam factory: wrap already-parsed matches without a network fetch. */
    public static OpenLigaDbMatchRepository of(List<Match> matches) {
        return new OpenLigaDbMatchRepository(matches);
    }

    @Override public List<Match> matches() { return new ArrayList<>(matches); }

    @Override public Match byId(String id) {
        for (Match m : matches) if (m.id.equals(id)) return m;
        return null;
    }
}
