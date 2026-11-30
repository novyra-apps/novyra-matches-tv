package com.novyra.tv.ui;

import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.novyra.tv.R;
import com.novyra.tv.model.Match;
import com.novyra.tv.model.MatchStatus;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class MatchAdapter extends RecyclerView.Adapter<MatchAdapter.VH> {
    public interface Listener { void onOpen(Match m); }

    private static final int T_HEADER = 0, T_MATCH = 1;
    /** Match or String (competition heading). */
    private final List<Object> items = new ArrayList<>();
    private final Listener listener;
    private final SimpleDateFormat timeFmt = new SimpleDateFormat("HH:mm", new Locale("ar"));
    private final SimpleDateFormat shortDate = new SimpleDateFormat("d MMM", new Locale("ar"));
    private final SimpleDateFormat dateFmt = new SimpleDateFormat("EEEE d MMMM", new Locale("ar"));

    public MatchAdapter(Listener listener) { this.listener = listener; }

    public void submit(List<Match> matches) {
        items.clear();
        String last = null;
        for (Match m : matches) {
            String c = m.competition == null ? "" : m.competition;
            if (!c.equals(last)) { items.add(c); last = c; }
            items.add(m);
        }
        notifyDataSetChanged();
    }

    @Override public int getItemViewType(int position) {
        return items.get(position) instanceof String ? T_HEADER : T_MATCH;
    }

    @NonNull @Override public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        if (viewType == T_HEADER) {
            TextView t = new TextView(parent.getContext());
            float d = parent.getResources().getDisplayMetrics().density;
            t.setPadding((int) (20 * d), (int) (18 * d), (int) (20 * d), (int) (6 * d));
            t.setTextSize(13);
            t.setTextColor(0xFF5EEAD4);
            t.setTypeface(parent.getResources().getFont(R.font.cairo_bold));
            t.setSingleLine(true);
            t.setEllipsize(android.text.TextUtils.TruncateAt.END);
            t.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            return new VH(t, true);
        }
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_match, parent, false);
        return new VH(v, false);
    }

    @Override public void onBindViewHolder(@NonNull VH h, int pos) {
        Object it = items.get(pos);
        if (it instanceof String) { ((TextView) h.itemView).setText((String) it); return; }
        Match m = (Match) it;
        h.competition.setVisibility(android.view.View.GONE);
        h.date.setText(shortDate.format(m.kickoffEpochMs));
        StringBuilder meta = new StringBuilder();
        if (!m.stadium.isEmpty()) meta.append(m.stadium);
        if (!m.broadcaster.isEmpty()) {
            if (meta.length() > 0) meta.append(" • ");
            meta.append(m.broadcaster);
        }
        // Always one row per team (crest + name + own score when finished).
        h.teams.setVisibility(android.view.View.GONE);
        h.scoreBlock.setVisibility(android.view.View.VISIBLE);
        h.scoreHomeName.setText(m.home.name);
        h.scoreAwayName.setText(m.away.name);
        if (m.homeScore != null && m.awayScore != null) {
            Locale ar = new Locale("ar");
            h.scoreHome.setText(String.format(ar, "%d", m.homeScore));
            h.scoreAway.setText(String.format(ar, "%d", m.awayScore));
        } else {
            h.scoreHome.setText("");
            h.scoreAway.setText("");
        }
        CrestLoader.load(h.ivHome, m.home);
        CrestLoader.load(h.ivAway, m.away);
        h.meta.setText(meta);
        h.meta.setVisibility(meta.length() > 0 ? android.view.View.VISIBLE : android.view.View.GONE);

        MatchStatus st = m.status; // null = unknown: show kickoff time, never claim LIVE
        String badgeText;
        int badgeColor;
        if (st == MatchStatus.LIVE) {
            badgeText = h.itemView.getContext().getString(R.string.status_live);
            badgeColor = 0xFFFF5A5F;
        } else if (st == MatchStatus.FINISHED) {
            badgeText = h.itemView.getContext().getString(R.string.status_finished);
            badgeColor = 0xFF9AA5B5;
        } else if (System.currentTimeMillis() > m.kickoffEpochMs + com.novyra.tv.data.RequestBudget.WINDOW_MS) {
            // Kickoff is long past and the provider has not marked it finished: the data may be stale.
            // Never show a future-looking kickoff time or claim a result.
            badgeText = h.itemView.getContext().getString(R.string.status_unconfirmed);
            badgeColor = 0xFF6B7686;
        } else {
            badgeText = timeFmt.format(m.kickoffEpochMs);
            badgeColor = 0xFF5EEAD4;
        }
        h.badge.setText(badgeText);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(badgeColor);
        bg.setCornerRadius(20f);
        h.badge.setBackground(bg);

        h.itemView.setOnClickListener(v -> listener.onOpen(m));
    }

    @Override public int getItemCount() { return items.size(); }

    static class VH extends RecyclerView.ViewHolder {
        TextView competition; TextView badge; TextView teams; TextView meta; TextView date;
        android.view.View scoreBlock; android.widget.ImageView ivHome; android.widget.ImageView ivAway;
        TextView scoreHomeName; TextView scoreHome; TextView scoreAwayName; TextView scoreAway;
        VH(View v, boolean header) {
            super(v);
            if (header) return;
            competition = v.findViewById(R.id.tvCompetition);
            badge = v.findViewById(R.id.tvBadge);
            teams = v.findViewById(R.id.tvTeams);
            meta = v.findViewById(R.id.tvMeta);
            date = v.findViewById(R.id.tvDate);
            scoreBlock = v.findViewById(R.id.scoreBlock);
            ivHome = v.findViewById(R.id.ivHome);
            ivAway = v.findViewById(R.id.ivAway);
            scoreHomeName = v.findViewById(R.id.tvScoreHomeName);
            scoreHome = v.findViewById(R.id.tvScoreHome);
            scoreAwayName = v.findViewById(R.id.tvScoreAwayName);
            scoreAway = v.findViewById(R.id.tvScoreAway);
        }
    }
}
