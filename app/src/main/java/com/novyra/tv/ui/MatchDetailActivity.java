package com.novyra.tv.ui;

import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import com.novyra.tv.R;
import com.novyra.tv.data.RepositoryProvider;
import com.novyra.tv.model.Match;
import com.novyra.tv.model.MatchStatus;
import com.novyra.tv.model.MatchStream;
import java.text.SimpleDateFormat;
import java.util.Locale;

public class MatchDetailActivity extends AppCompatActivity {
    private static final String EXTRA_ID = "match_id";

    public static void start(Context ctx, String matchId) {
        Intent i = new Intent(ctx, MatchDetailActivity.class);
        i.putExtra(EXTRA_ID, matchId);
        ctx.startActivity(i);
    }

    @Override protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_match_detail);
        String id = getIntent().getStringExtra(EXTRA_ID);
        Match m = RepositoryProvider.get(this).byId(id);
        if (m == null) { finish(); return; }

        ((ImageButton) findViewById(R.id.btnBack)).setOnClickListener(v -> finish());
        ((TextView) findViewById(R.id.tvCompetitionTop)).setText(m.competition);
        ((TextView) findViewById(R.id.tvHome)).setText(m.home.name);
        ((TextView) findViewById(R.id.tvAway)).setText(m.away.name);
        CrestLoader.load((android.widget.ImageView) findViewById(R.id.ivHomeHero), m.home);
        CrestLoader.load((android.widget.ImageView) findViewById(R.id.ivAwayHero), m.away);
        TextView hs = findViewById(R.id.tvHomeScoreHero);
        TextView as = findViewById(R.id.tvAwayScoreHero);
        if (m.homeScore != null && m.awayScore != null) {
            hs.setText(String.format(new Locale("ar"), "%d", m.homeScore));
            as.setText(String.format(new Locale("ar"), "%d", m.awayScore));
        } else { hs.setText(""); as.setText(""); }

        SimpleDateFormat dateFmt = new SimpleDateFormat("EEEE d MMMM yyyy", new Locale("ar"));
        SimpleDateFormat timeFmt = new SimpleDateFormat("HH:mm", new Locale("ar"));
        ((TextView) findViewById(R.id.tvKickoff)).setText(
                dateFmt.format(m.kickoffEpochMs) + " • " + timeFmt.format(m.kickoffEpochMs));

        TextView status = findViewById(R.id.tvStatus);
        MatchStatus st = m.status; // null = unknown: show kickoff time, never claim LIVE
        int badgeColor;
        if (st == MatchStatus.LIVE) {
            status.setText(R.string.status_live);
            badgeColor = 0xFFFF5A5F;
        } else if (st == MatchStatus.FINISHED) {
            status.setText(R.string.status_finished);
            badgeColor = 0xFF9AA5B5;
        } else {
            status.setText(timeFmt.format(m.kickoffEpochMs));
            badgeColor = 0xFF5EEAD4;
        }
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(badgeColor);
        bg.setCornerRadius(20f);
        status.setBackground(bg);

        LinearLayout box = findViewById(R.id.detailsBox);
        if (m.demo) {
            TextView demoTag = new TextView(this);
            demoTag.setText(R.string.demo_banner);
            demoTag.setTextColor(0xFFFBBF24);
            demoTag.setTextSize(11);
            demoTag.setTypeface(getResources().getFont(R.font.cairo_bold));
            demoTag.setPadding(0, 0, 0, 12);
            box.addView(demoTag);
        }
        if (m.homeScore != null && m.awayScore != null) {
            // Final and halftime separately labeled, each team next to its own score.
            addScoreSection(box, getString(R.string.detail_score_final), m, m.homeScore, m.awayScore);
            if (m.homeScoreHt != null && m.awayScoreHt != null) {
                addScoreSection(box, getString(R.string.detail_score_ht), m, m.homeScoreHt, m.awayScoreHt);
            }
        }
        addRow(box, getString(R.string.detail_stadium), m.stadium);
        addRow(box, getString(R.string.detail_commentator), m.commentator);
        addRow(box, getString(R.string.detail_broadcaster), m.broadcaster);

        Button watch = findViewById(R.id.btnWatch);
        TextView note = findViewById(R.id.tvWatchNote);
        // YouTube: always available, opens a YouTube search for an official broadcast
        // of this match (some federations and broadcasters stream matches or
        // highlights free on their official channels). The app itself never bundles
        // or links to pirated streams.
        Button youtube = findViewById(R.id.btnYoutube);
        youtube.setOnClickListener(v -> {
            String q;
            try {
                q = java.net.URLEncoder.encode(m.home.name + " vs " + m.away.name, "UTF-8");
            } catch (Exception e) {
                q = m.home.name + "+" + m.away.name;
            }
            startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,
                    android.net.Uri.parse("https://www.youtube.com/results?search_query=" + q)));
        });
        if (!m.streams.isEmpty()) {
            MatchStream first = m.streams.get(0);
            watch.setEnabled(true);
            watch.setOnClickListener(v -> PlayerActivity.start(this, m.streams, m.home.name + " × " + m.away.name, 0));
            // Test streams show the notice AND the label, which carries the content credit.
            note.setText(first.testStream
                    ? getString(R.string.test_stream_notice) + "\n" + first.label
                    : first.label);
        } else {
            watch.setEnabled(false);
            watch.setAlpha(0.5f);
            // In-app streams still need licensed sources; YouTube search stays available meanwhile.
            note.setText(getString(R.string.watch_unavailable) + "\n" + getString(R.string.watch_youtube_note));
        }
    }

    /** Labeled score section: one row per team, name beside its own score. */
    private void addScoreSection(LinearLayout box, String label, Match m, int homeScore, int awayScore) {
        TextView l = new TextView(this);
        l.setText(label);
        l.setTextColor(0xFF8B95A5);
        l.setTextSize(12);
        l.setTypeface(getResources().getFont(R.font.cairo_bold));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = 8;
        box.addView(l, lp);
        addScoreRow(box, m.home.name, homeScore);
        addScoreRow(box, m.away.name, awayScore);
    }

    private void addScoreRow(LinearLayout box, String team, int score) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, 2, 0, 2);
        TextView name = new TextView(this);
        name.setText(team);
        name.setTextColor(0xFFEAF2FB);
        name.setTextSize(15);
        name.setTypeface(getResources().getFont(R.font.cairo_bold));
        row.addView(name, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        TextView s = new TextView(this);
        s.setText(String.format(new Locale("ar"), "%d", score));
        s.setTextColor(0xFFEAF2FB);
        s.setTextSize(17);
        s.setTypeface(getResources().getFont(R.font.cairo_bold));
        s.setGravity(android.view.Gravity.CENTER);
        s.setMinWidth(96);
        row.addView(s, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        box.addView(row);
    }

    private void addRow(LinearLayout box, String label, String value) {
        if (value == null || value.isEmpty()) return; // no empty "—" rows
        // Stacked label-over-value rows: no horizontal bidi interplay between
        // Arabic labels and Latin/digit values, always stable and readable.
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(0, 6, 0, 6);
        TextView l = new TextView(this);
        l.setText(label);
        l.setTextColor(0xFF8B95A5);
        l.setTextSize(12);
        l.setTypeface(getResources().getFont(R.font.cairo_bold));
        row.addView(l, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        TextView v = new TextView(this);
        v.setText(value == null || value.isEmpty() ? "—" : value);
        v.setTextDirection(View.TEXT_DIRECTION_ANY_RTL); // keep digit/Latin values right-aligned too
        v.setGravity(android.view.Gravity.RIGHT); // absolute: stable regardless of text direction
        v.setTextColor(0xFFEAF2FB);
        v.setTextSize(15);
        v.setTypeface(getResources().getFont(R.font.cairo_bold));
        LinearLayout.LayoutParams vp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        vp.topMargin = 2;
        row.addView(v, vp);
        box.addView(row);
    }
}
