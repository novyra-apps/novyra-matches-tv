package com.novyra.tv.model;

/**
 * A playable stream for a match. Sources are intentionally not bundled yet:
 * they will be agreed later, and only permission-clean sources will be wired in.
 * Until then a match may carry no stream, or a clearly labeled test stream.
 */
public class MatchStream {
    public final String label;
    public final String url;
    public final boolean testStream;

    public MatchStream(String label, String url, boolean testStream) {
        this.label = label;
        this.url = url;
        this.testStream = testStream;
    }
}
