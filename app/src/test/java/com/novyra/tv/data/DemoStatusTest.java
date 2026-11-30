package com.novyra.tv.data;

import static org.junit.Assert.*;
import com.novyra.tv.model.MatchStatus;
import org.junit.Test;

public class DemoStatusTest {
    @Test public void demoStatusDerivedFromOffsets() {
        assertEquals(MatchStatus.SCHEDULED, DemoMatchRepository.deriveDemoStatus(0));
        assertEquals(MatchStatus.SCHEDULED, DemoMatchRepository.deriveDemoStatus(90));
        assertEquals(MatchStatus.LIVE, DemoMatchRepository.deriveDemoStatus(-1));
        assertEquals(MatchStatus.LIVE, DemoMatchRepository.deriveDemoStatus(-120));
        assertEquals(MatchStatus.FINISHED, DemoMatchRepository.deriveDemoStatus(-121));
    }
}
