package com.novyra.tv;

import static org.junit.Assert.*;
import android.content.Context;
import androidx.test.core.app.ApplicationProvider;
import com.novyra.tv.data.DemoMatchRepository;
import com.novyra.tv.model.Match;
import java.util.List;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

@RunWith(RobolectricTestRunner.class)
public class DemoMatchRepositoryTest {
    private DemoMatchRepository repo;

    @Before public void setUp() {
        Context ctx = ApplicationProvider.getApplicationContext();
        repo = DemoMatchRepository.get(ctx);
    }

    @Test public void demoCatalogLoads() {
        List<Match> all = repo.matches();
        assertEquals(7, all.size());
        for (Match m : all) {
            assertTrue(m.demo);
            assertFalse(m.home.name.isEmpty());
            assertFalse(m.away.name.isEmpty());
            assertFalse(m.competition.isEmpty());
            assertFalse(m.stadium.isEmpty());
            assertFalse(m.commentator.isEmpty());
            assertFalse(m.broadcaster.isEmpty());
        }
    }

    @Test public void sortedByKickoff() {
        List<Match> all = repo.matches();
        for (int i = 1; i < all.size(); i++) {
            assertTrue(all.get(i - 1).kickoffEpochMs <= all.get(i).kickoffEpochMs);
        }
    }

    @Test public void demoStatesCoveredAndTestStreamPresent() {
        List<Match> all = repo.matches();
        boolean live = false, scheduled = false, finished = false, stream = false;
        for (Match m : all) {
            switch (m.status) {
                case LIVE: live = true; break;
                case SCHEDULED: scheduled = true; break;
                case FINISHED: finished = true; break;
            }
            if (!m.streams.isEmpty()) {
                stream = true;
                // Primary stream is always the first link.
                assertSame(m.streams.get(0), m.stream);
                for (com.novyra.tv.model.MatchStream s : m.streams) {
                    assertTrue(s.testStream);
                    assertTrue(s.url.startsWith("https://"));
                    assertFalse(s.label.isEmpty());
                }
            }
        }
        assertTrue(live && scheduled && finished);
        assertTrue(stream);
        // The demo live match carries all three verified test links for source switching.
        assertEquals(3, repo.byId("demo_live").streams.size());
    }

    @Test public void byId() {
        assertNotNull(repo.byId("demo_live"));
        assertNull(repo.byId("nope"));
    }
}
