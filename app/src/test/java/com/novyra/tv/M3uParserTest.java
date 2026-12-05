package com.novyra.tv;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import com.novyra.tv.data.M3uParser;
import com.novyra.tv.model.Channel;
import java.util.List;
import org.junit.Test;

public class M3uParserTest {
    @Test public void parsesExtinfEntries() {
        String m3u = "#EXTM3U\n"
                + "#EXTINF:-1 tvg-id=\"bein1\" tvg-logo=\"https://ex.com/a.png\" group-title=\"Sports\",قناة واحد\n"
                + "https://ex.com/one.m3u8\n"
                + "#EXTINF:-1 group-title=\"News\",Channel Two\n"
                + "https://ex.com/two/playlist.m3u8?token=x\n";
        List<Channel> out = M3uParser.parse(m3u);
        assertEquals(2, out.size());
        assertEquals("قناة واحد", out.get(0).name);
        assertEquals("Sports", out.get(0).group);
        assertEquals("https://ex.com/a.png", out.get(0).logoUrl);
        assertEquals("https://ex.com/one.m3u8", out.get(0).url);
        assertEquals("Channel Two", out.get(1).name);
        assertEquals("https://ex.com/two/playlist.m3u8?token=x", out.get(1).url);
    }

    @Test public void dropsNonHttpUrlsAndOrphans() {
        String m3u = "#EXTINF:-1,Local file\n"
                + "/storage/emulated/0/movie.mp4\n"
                + "#EXTINF:-1,Rtmp stream\n"
                + "rtmp://ex.com/live/x\n"
                + "https://ex.com/orphan.m3u8\n";
        assertTrue(M3uParser.parse(m3u).isEmpty());
    }

    @Test public void toleratesMissingAttributesAndBlankLines() {
        String m3u = "#EXTM3U\n\n#EXTINF:-1,Plain\n\nhttps://ex.com/p.m3u8\n";
        List<Channel> out = M3uParser.parse(m3u);
        assertEquals(1, out.size());
        assertEquals("Plain", out.get(0).name);
        assertEquals("", out.get(0).group);
    }

    @Test public void capsHugePlaylists() {
        StringBuilder sb = new StringBuilder("#EXTM3U\n");
        for (int i = 0; i < M3uParser.MAX_CHANNELS + 500; i++) {
            sb.append("#EXTINF:-1,Ch ").append(i).append('\n')
                    .append("https://ex.com/").append(i).append(".m3u8\n");
        }
        assertEquals(M3uParser.MAX_CHANNELS, M3uParser.parse(sb.toString()).size());
    }

    @Test public void emptyAndNullInput() {
        assertTrue(M3uParser.parse(null).isEmpty());
        assertTrue(M3uParser.parse("").isEmpty());
        assertTrue(M3uParser.parse("#EXTM3U\n").isEmpty());
    }
}
