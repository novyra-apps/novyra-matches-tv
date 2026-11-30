package com.novyra.tv;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import android.content.Intent;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.recyclerview.widget.RecyclerView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import com.novyra.tv.data.OpenLigaDbMatchRepository;
import com.novyra.tv.data.RepositoryProvider;
import com.novyra.tv.model.Match;
import com.novyra.tv.ui.MainActivity;
import com.novyra.tv.ui.MatchDetailActivity;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

/**
 * Hard render assertions: the score each card/detail row shows must be the
 * provider's value for THAT team, sitting beside that team's own name.
 * Uses real OpenLigaDB responses saved under test resources.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "xxhdpi")
public class ScoreRenderingTest {

    private static String read(String name) throws Exception {
        InputStream in = ScoreRenderingTest.class.getClassLoader().getResourceAsStream(name);
        byte[] b = new byte[in.available()];
        int off = 0, n;
        while ((n = in.read(b, off, b.length - off)) > 0) off += n;
        in.close();
        return new String(b, StandardCharsets.UTF_8);
    }

    private static Match finishedMatch() throws Exception {
        List<Match> out = new ArrayList<>();
        OpenLigaDbMatchRepository.parseLeague(read("oldb/ucl2026.json"), out);
        for (Match m : out) {
            if (m.homeScore != null && m.awayScore != null
                    && m.homeScoreHt != null && m.awayScoreHt != null) return m;
        }
        throw new IllegalStateException("fixture must contain a finished match with FT+HT scores");
    }

    private static String arDigits(int n) {
        return String.format(new Locale("ar"), "%d", n);
    }

    private static String text(View card, int id) {
        TextView v = card.findViewById(id);
        return v == null ? null : v.getText().toString();
    }

    @Test public void cardShowsEachScoreBesideItsOwnTeam() throws Exception {
        Match m = finishedMatch();
        List<Match> list = new ArrayList<>();
        list.add(m);
        RepositoryProvider.use(OpenLigaDbMatchRepository.of(list));
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(a -> {
                ShadowLooper.runUiThreadTasksIncludingDelayedTasks();
                RecyclerView rv = a.findViewById(R.id.rvMatches);
                rv.measure(
                        View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(2340, View.MeasureSpec.EXACTLY));
                rv.layout(0, 0, 1080, 2340);
                assertTrue("card must be laid out", rv.getChildCount() > 0);
                View card = null;
                for (int i = 0; i < rv.getChildCount(); i++) if (rv.getChildAt(i).findViewById(R.id.scoreBlock) != null) { card = rv.getChildAt(i); break; }
                assertTrue("match row laid out", card != null);
                // The score block is visible and the combined teams line is not.
                assertEquals(View.VISIBLE, card.findViewById(R.id.scoreBlock).getVisibility());
                assertEquals(View.GONE, card.findViewById(R.id.tvTeams).getVisibility());
                // Provider's home value sits in the same row as the home name, away likewise.
                assertEquals(m.home.name, text(card, R.id.tvScoreHomeName));
                assertEquals(arDigits(m.homeScore), text(card, R.id.tvScoreHome));
                assertEquals(m.away.name, text(card, R.id.tvScoreAwayName));
                assertEquals(arDigits(m.awayScore), text(card, R.id.tvScoreAway));
                // Same row: name and score share one horizontal parent.
                View homeRow = (View) card.findViewById(R.id.tvScoreHomeName).getParent();
                assertTrue(homeRow.findViewById(R.id.tvScoreHome) != null);
                View awayRow = (View) card.findViewById(R.id.tvScoreAwayName).getParent();
                assertTrue(awayRow.findViewById(R.id.tvScoreAway) != null);
            });
        }
    }

    @Test public void detailLabelsFinalAndHalftimePerTeam() throws Exception {
        Match m = finishedMatch();
        List<Match> list = new ArrayList<>();
        list.add(m);
        RepositoryProvider.use(OpenLigaDbMatchRepository.of(list));
        Intent intent = new Intent(ApplicationProvider.getApplicationContext(), MatchDetailActivity.class);
        intent.putExtra("match_id", m.id);
        try (ActivityScenario<MatchDetailActivity> scenario = ActivityScenario.launch(intent)) {
            scenario.onActivity(a -> {
                ShadowLooper.runUiThreadTasksIncludingDelayedTasks();
                LinearLayout box = a.findViewById(R.id.detailsBox);
                List<String> labels = new ArrayList<>();
                List<String[]> teamRows = new ArrayList<>(); // [name, score] pairs from horizontal rows
                for (int i = 0; i < box.getChildCount(); i++) {
                    View child = box.getChildAt(i);
                    if (child instanceof TextView) {
                        labels.add(((TextView) child).getText().toString());
                    } else if (child instanceof LinearLayout
                            && ((LinearLayout) child).getOrientation() == LinearLayout.HORIZONTAL) {
                        LinearLayout row = (LinearLayout) child;
                        if (row.getChildCount() == 2
                                && row.getChildAt(0) instanceof TextView
                                && row.getChildAt(1) instanceof TextView) {
                            teamRows.add(new String[]{
                                    ((TextView) row.getChildAt(0)).getText().toString(),
                                    ((TextView) row.getChildAt(1)).getText().toString()});
                        }
                    }
                }
                assertTrue(labels.contains(a.getString(R.string.detail_score_final)));
                assertTrue(labels.contains(a.getString(R.string.detail_score_ht)));
                // Exactly the provider values, paired with the matching team names, FT then HT.
                assertContains(teamRows, m.home.name, arDigits(m.homeScore));
                assertContains(teamRows, m.away.name, arDigits(m.awayScore));
                assertContains(teamRows, m.home.name, arDigits(m.homeScoreHt));
                assertContains(teamRows, m.away.name, arDigits(m.awayScoreHt));
                // FT pair must come before the HT pair for the same team.
                int ftIdx = indexOf(teamRows, m.home.name, arDigits(m.homeScore));
                int htIdx = indexOf(teamRows, m.home.name, arDigits(m.homeScoreHt));
                assertTrue("final score section must precede halftime section", ftIdx < htIdx);
            });
        }
    }

    private static void assertContains(List<String[]> rows, String name, String score) {
        assertTrue("expected row [" + name + " | " + score + "] in " + join(rows),
                indexOf(rows, name, score) >= 0);
    }

    private static int indexOf(List<String[]> rows, String name, String score) {
        for (int i = 0; i < rows.size(); i++) {
            if (rows.get(i)[0].equals(name) && rows.get(i)[1].equals(score)) return i;
        }
        return -1;
    }

    private static String join(List<String[]> rows) {
        StringBuilder sb = new StringBuilder();
        for (String[] r : rows) sb.append('[').append(r[0]).append(" | ").append(r[1]).append(']');
        return sb.toString();
    }
}
