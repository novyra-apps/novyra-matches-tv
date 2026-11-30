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
 * OFFLINE ONLY - NOT WIRED INTO THE APP.
 * Parser/fetcher kept for reference. ESPN's scoreboard endpoints are undocumented
 * and ESPN/Disney terms prohibit automated access and any commercial use, so the
 * app performs no ESPN network calls. Nothing here runs at runtime.
 */
public class EspnMatchRepository implements MatchRepository {
    public static final String[] LEAGUES = {
            "uefa.champions", "eng.1", "esp.1", "tur.1"
    };
    private static final String BASE =
            "https://site.api.espn.com/apis/site/v2/sports/soccer/%s/scoreboard";

    private final List<Match> matches;

    private EspnMatchRepository(List<Match> matches) {
        this.matches = matches;
    }

    /** Blocking network fetch; call off the main thread. Throws on any failure. */
    public static EspnMatchRepository fetch() throws Exception {
        List<Match> out = new ArrayList<>();
        Exception lastError = null;
        for (String league : LEAGUES) {
            try {
                String json = httpGet(String.format(BASE, league));
                parseLeague(json, out);
            } catch (Exception e) {
                lastError = e;
            }
        }
        if (out.isEmpty()) {
            throw (lastError != null) ? lastError : new IllegalStateException("no events");
        }
        out.sort(Comparator.comparingLong(m -> m.kickoffEpochMs));
        return new EspnMatchRepository(out);
    }

    private static String httpGet(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(10_000);
        c.setReadTimeout(10_000);
        c.setRequestProperty("User-Agent", "NovyraTV/0.7");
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
        JSONObject root = new JSONObject(json);
        JSONArray leagues = root.optJSONArray("leagues");
        JSONArray events = root.optJSONArray("events");
        if (leagues == null || leagues.length() == 0 || events == null) return;
        String leagueName = leagues.getJSONObject(0).optString("name", "");
        SimpleDateFormat isoSec = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US);
        isoSec.setTimeZone(TimeZone.getTimeZone("UTC"));
        SimpleDateFormat isoMin = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm'Z'", Locale.US);
        isoMin.setTimeZone(TimeZone.getTimeZone("UTC"));
        for (int i = 0; i < events.length(); i++) {
            JSONObject e = events.getJSONObject(i);
            JSONObject comp = e.getJSONArray("competitions").getJSONObject(0);
            Team home = null, away = null;
            JSONArray competitors = comp.getJSONArray("competitors");
            for (int j = 0; j < competitors.length(); j++) {
                JSONObject c = competitors.getJSONObject(j);
                String name = c.getJSONObject("team").getString("displayName");
                String shortName = c.getJSONObject("team").optString("shortDisplayName", "");
                Team t = new Team(name, shortName);
                if ("home".equals(c.optString("homeAway"))) home = t; else away = t;
            }
            if (home == null || away == null) continue;

            String dateStr = e.getString("date");
            long kickoff = (dateStr.length() > 17 ? isoSec.parse(dateStr) : isoMin.parse(dateStr)).getTime();
            MatchStatus status = mapStatus(
                    comp.getJSONObject("status").getJSONObject("type").optString("name", ""));

            String stadium = "";
            JSONObject venue = comp.optJSONObject("venue");
            if (venue != null) {
                stadium = venue.optString("fullName", "");
                JSONObject addr = venue.optJSONObject("address");
                if (addr != null && !addr.optString("city", "").isEmpty()) {
                    stadium += "، " + addr.optString("city");
                }
            }

            String broadcaster = "";
            JSONArray broadcasts = comp.optJSONArray("broadcasts");
            if (broadcasts != null) {
                List<String> names = new ArrayList<>();
                for (int j = 0; j < broadcasts.length(); j++) {
                    JSONArray ns = broadcasts.getJSONObject(j).optJSONArray("names");
                    if (ns == null) continue;
                    for (int k = 0; k < ns.length(); k++) names.add(ns.getString(k));
                }
                StringBuilder b = new StringBuilder();
                for (String n : names) {
                    if (b.length() > 0) b.append("، ");
                    b.append(n);
                }
                broadcaster = b.toString();
            }

            out.add(new Match(
                    "espn_" + e.getString("id"),
                    home, away, leagueName, stadium,
                    "", // no commentator data in any free source
                    broadcaster, kickoff, status, null, false));
        }
    }

    public static MatchStatus mapStatus(String espnName) {
        switch (espnName) {
            case "STATUS_SCHEDULED":
                return MatchStatus.SCHEDULED;
            case "STATUS_IN_PROGRESS":
            case "STATUS_HALFTIME":
            case "STATUS_END_PERIOD":
            case "STATUS_LIVE":
                return MatchStatus.LIVE;
            case "STATUS_FINAL":
            case "STATUS_FULL_TIME":
                return MatchStatus.FINISHED;
            default:
                return null; // unknown: UI shows kickoff time, never claims LIVE
        }
    }

    /** Test/seam factory: wrap already-parsed matches without a network fetch. */
    public static EspnMatchRepository of(List<Match> matches) {
        return new EspnMatchRepository(matches);
    }

    @Override public List<Match> matches() { return new ArrayList<>(matches); }

    @Override public Match byId(String id) {
        for (Match m : matches) if (m.id.equals(id)) return m;
        return null;
    }
}
