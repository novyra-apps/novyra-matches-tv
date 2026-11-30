package com.novyra.tv.model;

import androidx.annotation.Nullable;

public class Match {
    public final String id;
    public final Team home;
    public final Team away;
    public final String competition;
    public final String stadium;
    public final String commentator;
    public final String broadcaster;
    public final long kickoffEpochMs;
    /**
     * Match state as supplied by the data source. Real providers must set it from
     * their own data; only the demo repository derives it from fixture offsets.
     * Null means unknown: the UI then shows kickoff time and never claims LIVE.
     */
    @Nullable public final MatchStatus status;
    /** Primary stream = first of streams, kept for simple call sites; null when none. */
    @Nullable public final MatchStream stream;
    /** All stream links for this match, in display order; never null, may be empty. */
    public final java.util.List<MatchStream> streams;
    public final boolean demo;
    /** Final score as supplied by the provider; null when not finished/unknown. */
    @Nullable public final Integer homeScore;
    @Nullable public final Integer awayScore;
    @Nullable public final Integer homeScoreHt;
    @Nullable public final Integer awayScoreHt;

    public Match(String id, Team home, Team away, String competition, String stadium,
                 String commentator, String broadcaster, long kickoffEpochMs,
                 @Nullable MatchStatus status, @Nullable MatchStream stream, boolean demo) {
        this(id, home, away, competition, stadium, commentator, broadcaster,
                kickoffEpochMs, status, stream, demo, null, null, null, null);
    }

    public Match(String id, Team home, Team away, String competition, String stadium,
                 String commentator, String broadcaster, long kickoffEpochMs,
                 @Nullable MatchStatus status, @Nullable MatchStream stream, boolean demo,
                 @Nullable Integer homeScore, @Nullable Integer awayScore,
                 @Nullable Integer homeScoreHt, @Nullable Integer awayScoreHt) {
        this(id, home, away, competition, stadium, commentator, broadcaster,
                kickoffEpochMs, status, demo,
                stream == null ? new java.util.ArrayList<>()
                        : new java.util.ArrayList<>(java.util.Collections.singletonList(stream)),
                homeScore, awayScore, homeScoreHt, awayScoreHt);
    }

    public Match(String id, Team home, Team away, String competition, String stadium,
                 String commentator, String broadcaster, long kickoffEpochMs,
                 @Nullable MatchStatus status, boolean demo, java.util.List<MatchStream> streams,
                 @Nullable Integer homeScore, @Nullable Integer awayScore,
                 @Nullable Integer homeScoreHt, @Nullable Integer awayScoreHt) {
        this.id = id;
        this.home = home;
        this.away = away;
        this.competition = competition;
        this.stadium = stadium;
        this.commentator = commentator;
        this.broadcaster = broadcaster;
        this.kickoffEpochMs = kickoffEpochMs;
        this.status = status;
        this.streams = java.util.Collections.unmodifiableList(new java.util.ArrayList<>(streams));
        this.stream = this.streams.isEmpty() ? null : this.streams.get(0);
        this.demo = demo;
        this.homeScore = homeScore;
        this.awayScore = awayScore;
        this.homeScoreHt = homeScoreHt;
        this.awayScoreHt = awayScoreHt;
    }
}
