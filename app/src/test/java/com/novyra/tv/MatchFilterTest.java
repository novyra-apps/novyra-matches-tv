package com.novyra.tv;

import static org.junit.Assert.*;
import com.novyra.tv.data.MatchFilter;
import com.novyra.tv.model.Match;
import com.novyra.tv.model.MatchStatus;
import com.novyra.tv.model.Team;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;

public class MatchFilterTest {
    private Match at(String id, long kickoff, MatchStatus status) {
        return new Match(id, new Team("أ", "أ"), new Team("ب", "ب"), "دوري", "ملعب",
                "معلق", "قناة", kickoff, status, null, true);
    }

    @Test public void liveFilterKeepsOnlyProviderMarkedLive() {
        long now = System.currentTimeMillis();
        List<Match> all = Arrays.asList(
                at("live", now - 30 * 60_000, MatchStatus.LIVE),
                at("notlive", now - 30 * 60_000, null),
                at("future", now + 3600_000, MatchStatus.SCHEDULED),
                at("past", now - 200 * 60_000, MatchStatus.FINISHED));
        List<Match> live = MatchFilter.apply(all, MatchFilter.LIVE, now);
        assertEquals(1, live.size());
        assertEquals("live", live.get(0).id);
    }

    @Test public void todayAndTomorrowFilters() {
        long now = System.currentTimeMillis();
        List<Match> all = new ArrayList<>(Arrays.asList(
                at("today", now + 3600_000, MatchStatus.SCHEDULED),
                at("tomorrow", now + 26 * 3600_000, MatchStatus.SCHEDULED),
                at("past", now - 30 * 3600_000, MatchStatus.FINISHED)));
        List<Match> today = MatchFilter.apply(all, MatchFilter.TODAY, now);
        assertEquals(1, today.size());
        assertEquals("today", today.get(0).id);
        List<Match> tomorrow = MatchFilter.apply(all, MatchFilter.TOMORROW, now);
        assertEquals(1, tomorrow.size());
        assertEquals("tomorrow", tomorrow.get(0).id);
    }

    @Test public void allFilterKeepsEverything() {
        long now = System.currentTimeMillis();
        List<Match> all = Arrays.asList(
                at("a", now, null), at("b", now + 999_000_000, MatchStatus.SCHEDULED));
        assertEquals(2, MatchFilter.apply(all, MatchFilter.ALL, now).size());
    }
}
