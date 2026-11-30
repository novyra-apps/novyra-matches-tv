package com.novyra.tv;

import static org.junit.Assert.*;
import com.novyra.tv.model.Match;
import com.novyra.tv.model.Team;
import org.junit.Test;

public class MatchModelTest {
    @Test public void teamShortNameUsed() {
        assertEquals("شر", new Team("نجوم الشرق", "شر").initials());
        assertEquals("نج", new Team("نجوم", "").initials());
    }

    @Test public void matchCarriesProviderStatusWithoutInference() {
        Match m = new Match("m", new Team("أ", "أ"), new Team("ب", "ب"), "دوري", "ملعب",
                "معلق", "قناة", 123L, null, null, true);
        assertNull(m.status); // unknown until a provider supplies it; UI must not infer LIVE
        assertTrue(m.demo);
    }
}
