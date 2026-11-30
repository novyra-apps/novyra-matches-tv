package com.novyra.tv.data;

import android.content.Context;
import com.novyra.tv.model.Match;
import java.util.ArrayList;
import java.util.List;

/**
 * Holds the app's current fixtures source. Starts EMPTY (no silent demo data at
 * runtime): MainActivity fills it from OpenLigaDB after a successful fetch and the
 * list shows an explicit loading/error state until then. DemoMatchRepository is
 * only reachable from tests, which keep every demo screen unmistakably labeled.
 */
public class RepositoryProvider {
    private static volatile MatchRepository current;
    private static volatile long lastRefreshMs;

    public static synchronized MatchRepository get(Context ctx) {
        if (current == null) {
            current = new MatchRepository() {
                @Override public List<Match> matches() { return new ArrayList<>(); }
                @Override public Match byId(String id) { return null; }
            };
        }
        return current;
    }

    public static synchronized void use(MatchRepository repo) {
        current = repo;
        lastRefreshMs = System.currentTimeMillis();
    }

    /** Used when restoring a persisted cache: the footer must show the real fetch time, not now. */
    public static synchronized void useCached(MatchRepository repo, long fetchedAtMs) {
        current = repo;
        lastRefreshMs = fetchedAtMs;
    }

    public static synchronized long lastRefreshMs() { return lastRefreshMs; }

    public static synchronized boolean isDemo() {
        return current instanceof DemoMatchRepository;
    }

    public static synchronized boolean isLive() {
        return current instanceof OpenLigaDbMatchRepository;
    }
}
