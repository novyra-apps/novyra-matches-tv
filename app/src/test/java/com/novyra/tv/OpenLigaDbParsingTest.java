package com.novyra.tv;

import com.novyra.tv.data.OpenLigaDbMatchRepository;
import com.novyra.tv.model.Match;
import com.novyra.tv.model.MatchStatus;
import org.junit.Test;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import static org.junit.Assert.*;

public class OpenLigaDbParsingTest {
    private static String read(String name) throws Exception {
        InputStream in = OpenLigaDbParsingTest.class.getClassLoader().getResourceAsStream(name);
        byte[] b = new byte[in.available()];
        int off = 0, n;
        while ((n = in.read(b, off, b.length - off)) > 0) off += n;
        in.close();
        return new String(b, StandardCharsets.UTF_8);
    }

    @Test public void leagueTableCoversAllUefaCompetitions() {
        // The three UEFA club competitions plus the two domestic leagues.
        assertEquals("2026", OpenLigaDbMatchRepository.season("ucl"));
        assertEquals("2026", OpenLigaDbMatchRepository.season("uel2026"));
        assertEquals("2026", OpenLigaDbMatchRepository.season("uecl2026"));
        assertEquals("2026", OpenLigaDbMatchRepository.season("pl"));
        assertEquals("2026", OpenLigaDbMatchRepository.season("bl1"));
        assertEquals(5, OpenLigaDbMatchRepository.LEAGUES.length);
    }

    @Test public void parsesProviderFields() throws Exception {
        List<Match> out = new ArrayList<>();
        OpenLigaDbMatchRepository.parseLeague(read("oldb/ucl2026.json"), out);
        assertFalse(out.isEmpty());
        Match m = out.get(0);
        assertTrue(m.id.startsWith("oldb_"));
        assertFalse(m.home.name.isEmpty());
        assertFalse(m.away.name.isEmpty());
        assertTrue(m.competition.contains("Champions League"));
        assertTrue(m.kickoffEpochMs > 0);
        assertEquals("", m.commentator);
        assertEquals("", m.broadcaster);
        assertNull(m.stream);
        assertFalse(m.demo);
    }

    @Test public void scoresComeFromProviderResults() throws Exception {
        List<Match> out = new ArrayList<>();
        OpenLigaDbMatchRepository.parseLeague(read("oldb/ucl2026.json"), out);
        Match brugge = null;
        for (Match m : out) if ("FC Brügge".equals(m.home.name)) brugge = m;
        assertNotNull(brugge);
        assertEquals(Integer.valueOf(2), brugge.homeScore);
        assertEquals(Integer.valueOf(3), brugge.awayScore);
        assertEquals(Integer.valueOf(1), brugge.homeScoreHt);
        assertEquals(Integer.valueOf(3), brugge.awayScoreHt);
        for (Match m : out) {
            if (m.status == null) {
                assertNull("unfinished matches carry no score", m.homeScore);
                assertNull(m.awayScore);
            }
        }
    }

    @Test public void statusIsProviderSuppliedOnly() throws Exception {
        List<Match> out = new ArrayList<>();
        OpenLigaDbMatchRepository.parseLeague(read("oldb/ucl2026.json"), out);
        boolean sawFinished = false, sawUnknown = false;
        for (Match m : out) {
            if (m.status == MatchStatus.FINISHED) sawFinished = true;
            else if (m.status == null) sawUnknown = true;
            else fail("unexpected status: " + m.status);
        }
        assertTrue("expected a finished match", sawFinished);
        assertTrue("expected an unknown-status (unfinished) match", sawUnknown);
    }
}
