package com.novyra.tv;

import static org.junit.Assert.*;
import com.novyra.tv.ui.CrestLoader;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class CrestLoaderTest {
    @Test public void nullAndUnusableUrlsFallBackToMonogram() {
        assertNull(CrestLoader.resolve(null));
        assertNull(CrestLoader.resolve("https://preview.redd.it/x.png?width=1"));
        assertNull(CrestLoader.resolve("https://encrypted-tbn0.gstatic.com/images?q=tbn:abc"));
        assertNull(CrestLoader.resolve("ftp://example.com/a.png"));
        assertNull("SVG from a non-Wikimedia host cannot be decoded", CrestLoader.resolve("https://example.com/a.svg"));
    }

    @Test public void httpIsUpgradedToHttps() {
        assertEquals("https://img.uefa.com/imgml/TP/teams/logos/32x32/1652.png",
                CrestLoader.resolve("http://img.uefa.com/imgml/TP/teams/logos/32x32/1652.png"));
    }

    @Test public void wikimediaSvgUsesPngThumbnail() {
        assertEquals("https://upload.wikimedia.org/wikipedia/commons/thumb/b/be/SV-Werder-Bremen-Logo.svg/250px-SV-Werder-Bremen-Logo.svg.png",
                CrestLoader.resolve("https://upload.wikimedia.org/wikipedia/commons/b/be/SV-Werder-Bremen-Logo.svg"));
        String thumb = "https://upload.wikimedia.org/wikipedia/en/thumb/7/7b/Coventry_City_FC_crest.svg/250px-Coventry_City_FC_crest.svg.png";
        assertEquals(thumb, CrestLoader.resolve(thumb));
    }

    @Test public void dataUriPassesThrough() {
        assertEquals("data:image/png;base64,AAAA", CrestLoader.resolve("data:image/png;base64,AAAA"));
    }
}
