package com.novyra.tv.model;

/** One playable channel entry from an M3U playlist. */
public class Channel {
    public final String name;
    public final String group;
    public final String logoUrl;
    public final String url;

    public Channel(String name, String group, String logoUrl, String url) {
        this.name = name;
        this.group = group;
        this.logoUrl = logoUrl;
        this.url = url;
    }
}
