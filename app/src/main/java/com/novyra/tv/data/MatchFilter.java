package com.novyra.tv.data;

import com.novyra.tv.model.Match;
import com.novyra.tv.model.MatchStatus;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/** Pure filtering/grouping logic, unit-tested without Android. */
public class MatchFilter {
    public static final int ALL = 0;
    public static final int LIVE = 1;
    public static final int TODAY = 2;
    public static final int TOMORROW = 3;

    public static List<Match> apply(List<Match> matches, int filter, long nowMs) {
        List<Match> out = new ArrayList<>();
        for (Match m : matches) {
            if (keep(m, filter, nowMs)) out.add(m);
        }
        return out;
    }

    static boolean keep(Match m, int filter, long nowMs) {
        switch (filter) {
            case LIVE:
                return m.status == MatchStatus.LIVE;
            case TODAY:
                return sameLocalDay(m.kickoffEpochMs, nowMs);
            case TOMORROW:
                return sameLocalDay(m.kickoffEpochMs, nowMs + 24L * 60 * 60 * 1000);
            case ALL:
            default:
                return true;
        }
    }

    static boolean sameLocalDay(long a, long b) {
        Calendar ca = Calendar.getInstance();
        ca.setTimeInMillis(a);
        Calendar cb = Calendar.getInstance();
        cb.setTimeInMillis(b);
        return ca.get(Calendar.YEAR) == cb.get(Calendar.YEAR)
                && ca.get(Calendar.DAY_OF_YEAR) == cb.get(Calendar.DAY_OF_YEAR);
    }
}
