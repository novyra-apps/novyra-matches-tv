package com.novyra.tv.data;

import com.novyra.tv.model.Match;
import com.novyra.tv.model.MatchStatus;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Per-league request budget for the OpenLigaDB feed (provider terms:
 * https://beta.openligadb.de/en/terms-of-use). EVERY request counts here: full fetch, matchday
 * lookup, change probe, manual retry and failed attempts.
 *  - Never more than one request per league per 90 s (+0..30 s jitter), whatever the trigger.
 *  - Inside a league's match window (an unfinished match between kickoff and kickoff + 3 h):
 *    one change probe per gap (getlastchangedate on the cached matchday), the matchday is looked
 *    up again at most hourly; a changed stamp schedules one full fetch of that league only.
 *  - Outside match windows: no probes at all, one full fetch per league at most every 6 h.
 *  - Failures back off exponentially (1, 2, 4 ... cap 30 min) per league.
 * Pure logic with an injected clock so tests can prove the budget.
 */
public final class RequestBudget {
    public static final long MIN_GAP_MS = 90_000;
    public static final long JITTER_MS = 30_000;
    public static final long WINDOW_MS = 3 * 60 * 60_000L;
    public static final long IDLE_FULL_MS = 6 * 60 * 60_000L;
    public static final long GROUP_TTL_MS = 60 * 60_000L;
    public static final long MAX_BACKOFF_MS = 30 * 60_000L;

    public enum Action { NONE, GROUP, PROBE, FULL }

    private static final class S {
        long nextAllowed;      // earliest time for the next request to this league
        long lastFull;
        long lastGroup;
        int group = -1;
        String stamp;
        boolean wantFull;
        int failures;
        long lastFail;
    }

    private final Map<String, S> state = new HashMap<>();
    private final Random rnd;

    public RequestBudget(Random rnd) { this.rnd = rnd; }

    private S s(String lg) {
        S x = state.get(lg);
        if (x == null) { x = new S(); state.put(lg, x); }
        return x;
    }

    public static long backoffMs(int failures) {
        if (failures <= 0) return 0;
        return Math.min(60_000L << Math.min(failures - 1, 10), MAX_BACKOFF_MS);
    }

    public static boolean inMatchWindow(List<Match> matches, long now) {
        if (matches == null) return false;
        for (Match m : matches) {
            if (m.status == MatchStatus.FINISHED) continue;
            if (now >= m.kickoffEpochMs && now <= m.kickoffEpochMs + WINDOW_MS) return true;
        }
        return false;
    }

    /** A manual retry: every league wants one full fetch, still subject to the per-league gap/backoff. */
    public synchronized void requestFull(Iterable<String> leagues) {
        for (String lg : leagues) s(lg).wantFull = true;
    }

    public synchronized int group(String lg) { return s(lg).group; }

    public synchronized Action next(String lg, List<Match> leagueMatches, long now) {
        S x = s(lg);
        if (now < x.nextAllowed) return Action.NONE;
        if (x.failures > 0 && now - x.lastFail < backoffMs(x.failures)) return Action.NONE;
        if (x.lastFull == 0 || x.wantFull) return Action.FULL;
        if (inMatchWindow(leagueMatches, now)) {
            if (x.group < 0 || now - x.lastGroup >= GROUP_TTL_MS) return Action.GROUP;
            return Action.PROBE;
        }
        return now - x.lastFull >= IDLE_FULL_MS ? Action.FULL : Action.NONE;
    }

    /** Call for every request made, success or not. */
    public synchronized void record(String lg, Action a, long now, boolean ok) {
        S x = s(lg);
        x.nextAllowed = now + MIN_GAP_MS + (long) (rnd.nextDouble() * JITTER_MS);
        if (!ok) { x.failures++; x.lastFail = now; return; }
        x.failures = 0;
        if (a == Action.FULL) { x.lastFull = now; x.wantFull = false; }
        if (a == Action.GROUP) x.lastGroup = now;
    }

    public synchronized void setGroup(String lg, int group) { s(lg).group = group; }

    /** Feed the stamp from a probe. A change schedules one full fetch; first stamp after a full fetch is a baseline. */
    public synchronized boolean onStamp(String lg, String stamp) {
        S x = s(lg);
        boolean changed = x.stamp != null && !x.stamp.equals(stamp);
        x.stamp = stamp;
        if (changed) x.wantFull = true;
        return changed;
    }

    /** A new matchday invalidates the stamp baseline. */
    public synchronized void resetBaseline(String lg) { s(lg).stamp = null; }

    /** Persist the limits across activity/process restarts (tab-separated lines, no JSON dependency). */
    public synchronized String serialize() {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, S> e : state.entrySet()) {
            S x = e.getValue();
            sb.append(e.getKey()).append('\t').append(x.nextAllowed).append('\t').append(x.lastFull).append('\t')
              .append(x.lastGroup).append('\t').append(x.group).append('\t')
              .append(x.stamp == null ? "-" : x.stamp).append('\t').append(x.wantFull ? 1 : 0).append('\t')
              .append(x.failures).append('\t').append(x.lastFail).append('\n');
        }
        return sb.toString();
    }

    /** Restores state; times in the future (clock changed) are clamped so a limit can never lock a league out. */
    public synchronized void restore(String data, long now) {
        if (data == null) return;
        for (String line : data.split("\n")) {
            String[] f = line.split("\t");
            if (f.length < 9) continue;
            try {
                S x = new S();
                x.nextAllowed = Math.min(Long.parseLong(f[1]), now + MIN_GAP_MS + JITTER_MS);
                x.lastFull = Math.min(Long.parseLong(f[2]), now);
                x.lastGroup = Math.min(Long.parseLong(f[3]), now);
                x.group = Integer.parseInt(f[4]);
                x.stamp = f[5].equals("-") ? null : f[5];
                x.wantFull = f[6].equals("1");
                x.failures = Integer.parseInt(f[7]);
                x.lastFail = Math.min(Long.parseLong(f[8]), now);
                state.put(f[0], x);
            } catch (NumberFormatException ignored) { }
        }
    }
}
