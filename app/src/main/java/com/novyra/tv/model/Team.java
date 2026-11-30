package com.novyra.tv.model;

public class Team {
    public final String name;
    public final String shortName;
    /** Crest URL exactly as supplied by the data provider; null when none. */
    public final String iconUrl;

    public Team(String name, String shortName) { this(name, shortName, null); }

    public Team(String name, String shortName, String iconUrl) {
        this.name = name;
        this.shortName = shortName;
        this.iconUrl = iconUrl == null || iconUrl.isEmpty() || "null".equals(iconUrl) ? null : iconUrl;
    }

    public String initials() {
        return shortName != null && !shortName.isEmpty()
                ? shortName
                : name.substring(0, Math.min(2, name.length()));
    }
}
