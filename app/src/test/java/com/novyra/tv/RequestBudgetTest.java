package com.novyra.tv;

import static org.junit.Assert.*;

import com.novyra.tv.data.RequestBudget;
import com.novyra.tv.data.RequestBudget.Action;
import com.novyra.tv.model.Match;
import com.novyra.tv.model.MatchStatus;
import com.novyra.tv.model.Team;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import org.junit.Test;

/** Local proof of the request budget: a simulated 24 h with the app open, ticking every 30 s. */
public class RequestBudgetTest {
    private static final long T0 = 1_800_000_000_000L;
    private static final long H = 3_600_000L;

    private static Match m(long kickoff, MatchStatus s) {
        return new Match("x" + kickoff, new Team("A", "A"), new Team("B", "B"), "C", "", "", "", kickoff, s, null, false);
    }

    /** Simulates one league; returns request times. failFrom/failTo = outage window (ms offsets). */
    private static List<Long> simulate(List<Match> matches, long failFrom, long failTo, boolean changeDuringMatch) {
        RequestBudget b = new RequestBudget(new Random(7));
        List<Long> reqs = new ArrayList<>();
        int fullCount = 0;
        for (long t = T0; t < T0 + 24 * H; t += 30_000) {
            Action a = b.next("bl1", matches, t);
            if (a == Action.NONE) continue;
            reqs.add(t);
            boolean ok = !(t - T0 >= failFrom && t - T0 < failTo);
            b.record("bl1", a, t, ok);
            if (!ok) continue;
            if (a == Action.GROUP) b.setGroup("bl1", 5);
            if (a == Action.PROBE) {
                // stamp changes once, 2 h into the match window
                String stamp = (changeDuringMatch && t - T0 > 10 * H + 2 * H) ? "B" : "A";
                b.onStamp("bl1", stamp);
            }
            if (a == Action.FULL) b.resetBaseline("bl1");
        }
        return reqs;
    }

    private static long minGap(List<Long> r) {
        long min = Long.MAX_VALUE;
        for (int i = 1; i < r.size(); i++) min = Math.min(min, r.get(i) - r.get(i - 1));
        return min;
    }

    @Test public void idleDayIsAFewRequestsPerLeague() {
        List<Match> none = Collections.singletonList(m(T0 + 40 * H, null)); // far in the future
        List<Long> r = simulate(none, -1, -1, false);
        assertTrue("idle requests in 24 h: " + r.size(), r.size() <= 5); // first load + 6 h refetch
    }

    @Test public void matchWindowKeepsPerLeagueGapAndCountsEveryRequest() {
        List<Match> l = Collections.singletonList(m(T0 + 10 * H, null)); // window 10 h..13 h
        List<Long> r = simulate(l, -1, -1, true);
        assertTrue("min gap " + minGap(r), minGap(r) >= RequestBudget.MIN_GAP_MS);
        long inWindow = 0;
        for (long t : r) if (t - T0 >= 10 * H && t - T0 <= 13 * H) inWindow++;
        // 3 h at one request per >= 90 s is at most 120; a change adds only one full fetch
        assertTrue("window requests " + inWindow, inWindow <= 3 * H / RequestBudget.MIN_GAP_MS + 2);
        assertTrue("total in 24 h " + r.size(), r.size() <= 3 * H / RequestBudget.MIN_GAP_MS + 8);
    }

    @Test public void failuresBackOffAndStillKeepGap() {
        List<Match> l = Collections.singletonList(m(T0 + 10 * H, null));
        List<Long> r = simulate(l, 0, 12 * H, false); // provider down for the first 12 h
        assertTrue(minGap(r) >= RequestBudget.MIN_GAP_MS);
        long during = 0;
        for (long t : r) if (t - T0 < 12 * H) during++;
        assertTrue("requests during a 12 h outage: " + during, during <= 30); // cap 30 min backoff
    }

    @Test public void manualRetryIsStillBudgeted() {
        RequestBudget b = new RequestBudget(new Random(1));
        List<Match> none = Collections.singletonList(m(T0 + 40 * H, null));
        assertEquals(Action.FULL, b.next("bl1", none, T0));
        b.record("bl1", Action.FULL, T0, true);
        b.requestFull(Collections.singletonList("bl1"));
        assertEquals("gap blocks an immediate manual retry", Action.NONE, b.next("bl1", none, T0 + 10_000));
        assertEquals(Action.FULL, b.next("bl1", none, T0 + RequestBudget.MIN_GAP_MS + RequestBudget.JITTER_MS));
    }

    @Test public void leaguesAreScheduledIndependently() {
        RequestBudget b = new RequestBudget(new Random(2));
        List<Match> active = Collections.singletonList(m(T0 - H, null));
        List<Match> idle = Collections.singletonList(m(T0 + 40 * H, null));
        b.record("ucl", Action.FULL, T0 - 5 * H, true);
        b.record("pl", Action.FULL, T0 - 5 * H, true);
        long now = T0 + 5 * 60_000;
        assertEquals(Action.GROUP, b.next("ucl", active, now));
        assertEquals(Action.NONE, b.next("pl", idle, now));
    }

    @Test public void backoffDoublesAndCaps() {
        assertEquals(0, RequestBudget.backoffMs(0));
        assertEquals(60_000, RequestBudget.backoffMs(1));
        assertEquals(240_000, RequestBudget.backoffMs(3));
        assertEquals(RequestBudget.MAX_BACKOFF_MS, RequestBudget.backoffMs(50));
    }

    @Test public void persistedLimitsSurviveRestart() {
        RequestBudget a = new RequestBudget(new Random(3));
        List<Match> none = Collections.singletonList(m(T0 + 40 * H, null));
        a.record("bl1", Action.FULL, T0, true);
        a.setGroup("bl1", 7);
        a.onStamp("bl1", "2026-11-28T10:00:00");
        // "process restart" 20 s later
        RequestBudget b = new RequestBudget(new Random(4));
        b.restore(a.serialize(), T0 + 20_000);
        assertEquals("gap still enforced after restart", Action.NONE, b.next("bl1", none, T0 + 20_000));
        assertEquals("6 h idle limit still enforced", Action.NONE, b.next("bl1", none, T0 + 2 * H));
        assertEquals(Action.FULL, b.next("bl1", none, T0 + 6 * H + RequestBudget.JITTER_MS + RequestBudget.MIN_GAP_MS));
        assertEquals(7, b.group("bl1"));
    }

    @Test public void restoreClampsFutureTimes() {
        RequestBudget a = new RequestBudget(new Random(3));
        a.record("bl1", Action.FULL, T0 + 100 * H, true); // clock was far ahead
        RequestBudget b = new RequestBudget(new Random(4));
        b.restore(a.serialize(), T0);
        List<Match> none = Collections.singletonList(m(T0 + 40 * H, null));
        // not locked out beyond one gap
        assertNotEquals(null, b.next("bl1", none, T0 + RequestBudget.MIN_GAP_MS + RequestBudget.JITTER_MS));
        assertEquals(Action.NONE, b.next("bl1", none, T0 + RequestBudget.MIN_GAP_MS + RequestBudget.JITTER_MS)); // lastFull clamped to now, 6 h applies
    }
}
