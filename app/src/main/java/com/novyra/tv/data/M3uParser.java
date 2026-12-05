package com.novyra.tv.data;

import com.novyra.tv.model.Channel;
import java.util.ArrayList;
import java.util.List;

/**
 * Parser for M3U playlists (#EXTINF format). Pure Java, no Android deps, so it is
 * unit-testable without Robolectric. Only http(s) stream URLs are kept; local file
 * paths and other schemes are dropped. Parsed output is capped so a hostile or
 * broken playlist cannot exhaust memory.
 */
public final class M3uParser {
    /** Hard cap on parsed channels; well-formed public lists are far below this. */
    public static final int MAX_CHANNELS = 5000;

    private M3uParser() { }

    public static List<Channel> parse(String body) {
        List<Channel> out = new ArrayList<>();
        if (body == null) return out;
        String name = null;
        String group = "";
        String logo = "";
        String[] lines = body.split("\n");
        for (String raw : lines) {
            String line = raw.trim();
            if (line.isEmpty()) continue;
            if (line.startsWith("#EXTINF:")) {
                name = extinfName(line);
                group = attr(line, "group-title");
                logo = attr(line, "tvg-logo");
            } else if (line.startsWith("#")) {
                // other directives (#EXTM3U, #EXTGRP, #EXTVLCOPT...) carry no stream
            } else {
                if (name != null && (line.startsWith("http://") || line.startsWith("https://"))) {
                    out.add(new Channel(name, group, logo, line));
                    if (out.size() >= MAX_CHANNELS) break;
                }
                name = null;
                group = "";
                logo = "";
            }
        }
        return out;
    }

    /** Display name: the part after the last comma, per the M3U #EXTINF convention. */
    static String extinfName(String extinf) {
        int comma = extinf.lastIndexOf(',');
        String n = comma >= 0 ? extinf.substring(comma + 1).trim() : extinf.trim();
        return n.isEmpty() ? "?" : n;
    }

    static String attr(String extinf, String key) {
        String needle = key + "=\"";
        int i = extinf.indexOf(needle);
        if (i < 0) return "";
        int start = i + needle.length();
        int end = extinf.indexOf('"', start);
        return end < 0 ? "" : extinf.substring(start, end);
    }
}
