package com.novyra.tv;

import com.novyra.tv.data.EspnMatchRepository;
import com.novyra.tv.model.Match;
import com.novyra.tv.model.MatchStatus;
import org.junit.Test;
import java.util.ArrayList;
import java.util.List;
import static org.junit.Assert.*;

public class EspnParsingTest {
    private static final String SAMPLE = "{"
            + "\"leagues\":[{\"name\":\"Turkish Super Lig\"}],"
            + "\"events\":[{"
            + "\"id\":\"700001\",\"date\":\"2026-11-27T17:00:00Z\","
            + "\"competitions\":[{"
            + "\"status\":{\"type\":{\"name\":\"STATUS_SCHEDULED\"}},"
            + "\"venue\":{\"fullName\":\"Konya Buyuksehir Stadium\",\"address\":{\"city\":\"Konya\"}},"
            + "\"broadcasts\":[{\"market\":\"nat\",\"names\":[\"ESPN+\",\"USA Net\"]}],"
            + "\"competitors\":["
            + "{\"homeAway\":\"home\",\"team\":{\"displayName\":\"Konyaspor\",\"shortDisplayName\":\"Konyaspor\"}},"
            + "{\"homeAway\":\"away\",\"team\":{\"displayName\":\"Alanyaspor\",\"shortDisplayName\":\"Alanyaspor\"}}]"
            + "}]}]}";

    @Test public void parsesTeamsVenueStatusBroadcasts() throws Exception {
        List<Match> out = new ArrayList<>();
        invokeParse(SAMPLE, out);
        assertEquals(1, out.size());
        Match m = out.get(0);
        assertEquals("Turkish Super Lig", m.competition);
        assertEquals("Konyaspor", m.home.name);
        assertEquals("Alanyaspor", m.away.name);
        assertEquals("Konya Buyuksehir Stadium، Konya", m.stadium);
        assertEquals(MatchStatus.SCHEDULED, m.status);
        assertEquals("ESPN+، USA Net", m.broadcaster);
        assertEquals("", m.commentator);
        assertNull(m.stream);
        assertFalse(m.demo);
        assertTrue(m.kickoffEpochMs > 0);
    }

    @Test public void unknownStatusStaysNull() {
        assertNull(EspnMatchRepository.mapStatus("STATUS_RAIN_DELAY"));
        assertEquals(MatchStatus.LIVE, EspnMatchRepository.mapStatus("STATUS_IN_PROGRESS"));
        assertEquals(MatchStatus.FINISHED, EspnMatchRepository.mapStatus("STATUS_FINAL"));
    }

    private static void invokeParse(String json, List<Match> out) throws Exception {
        java.lang.reflect.Method m = EspnMatchRepository.class
                .getDeclaredMethod("parseLeague", String.class, List.class);
        m.setAccessible(true);
        try {
            m.invoke(null, json, out);
        } catch (java.lang.reflect.InvocationTargetException e) {
            throw (Exception) e.getCause();
        }
    }
}
