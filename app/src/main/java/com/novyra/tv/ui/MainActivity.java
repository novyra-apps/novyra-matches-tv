package com.novyra.tv.ui;

import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.chip.Chip;
import com.novyra.tv.R;
import com.novyra.tv.data.DemoMatchRepository;
import com.novyra.tv.data.MatchFilter;
import com.novyra.tv.data.OpenLigaDbMatchRepository;
import com.novyra.tv.data.RequestBudget;
import com.novyra.tv.data.RepositoryProvider;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {
    private MatchAdapter adapter;
    private TextView emptyView;
    private int filter = MatchFilter.ALL;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private boolean loading;
    /** User-invoked demo mode: clearly labeled fictional fixtures and test streams, no network. */
    private boolean demoMode;
    private static final long TICK_MS = 30_000; // local scheduling tick; the budget decides what is requested
    private final java.util.Random rnd = new java.util.Random();
    private final android.os.Handler tick = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable tickTask = new Runnable() {
        @Override public void run() {
            refresh(false);
            tick.postDelayed(this, TICK_MS);
        }
    };

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        emptyView = findViewById(R.id.tvEmpty);

        RecyclerView rv = findViewById(R.id.rvMatches);
        rv.setLayoutManager(new LinearLayoutManager(this));
        adapter = new MatchAdapter(m -> MatchDetailActivity.start(this, m.id));
        rv.setAdapter(adapter);

        restorePersisted();
        buildChips();
        setupDemoToggle();
        findViewById(R.id.btnChannels).setOnClickListener(v ->
                startActivity(new android.content.Intent(this, ChannelsActivity.class)));
        emptyView.setOnClickListener(v -> refresh(true));
        // No silent demo data: list stays empty with explicit loading/error states.
        if (!android.os.Build.FINGERPRINT.contains("robolectric")) {
            refresh(false);
        }
        reload();
    }

    @Override protected void onResume() {
        super.onResume();
        if (!demoMode && !android.os.Build.FINGERPRINT.contains("robolectric")) {
            refresh(false); // cached: skips network when data is fresher than the policy interval
            tick.removeCallbacks(tickTask);
            tick.postDelayed(tickTask, TICK_MS); // only while the screen is open
        }
        reload();
    }

    @Override protected void onPause() {
        super.onPause();
        tick.removeCallbacks(tickTask);
    }

    private final RequestBudget budget = new RequestBudget(rnd);
    private final java.util.Map<String, java.util.List<com.novyra.tv.model.Match>> cache =
            new java.util.concurrent.ConcurrentHashMap<>();

    private void refresh(boolean force) {
        // Demo mode never fetches fixtures; its only network use is video playback on user tap.
        if (loading || demoMode) return;
        long now = System.currentTimeMillis();
        if (force) {
            java.util.List<String> all = new java.util.ArrayList<>();
            for (String[] lg : OpenLigaDbMatchRepository.LEAGUES) all.add(lg[0]);
            budget.requestFull(all);
        }
        final java.util.List<String[]> todo = new java.util.ArrayList<>();
        for (String[] lg : OpenLigaDbMatchRepository.LEAGUES) {
            RequestBudget.Action a = budget.next(lg[0], cache.get(lg[0]), now);
            if (a != RequestBudget.Action.NONE) todo.add(new String[]{lg[0], a.name()});
        }
        if (todo.isEmpty()) return;
        loading = true;
        if (!RepositoryProvider.isLive()) showMessage(getString(R.string.loading_matches));
        executor.execute(() -> {
            boolean anyOk = false;
            for (String[] t : todo) {
                String lg = t[0];
                RequestBudget.Action a = RequestBudget.Action.valueOf(t[1]);
                boolean ok = false;
                try {
                    if (a == RequestBudget.Action.FULL) {
                        String raw = OpenLigaDbMatchRepository.fetchLeagueRaw(lg);
                        java.util.List<com.novyra.tv.model.Match> parsed = OpenLigaDbMatchRepository.parseRaw(raw);
                        cache.put(lg, parsed);
                        writeCache(lg, raw);
                        budget.resetBaseline(lg);
                    } else if (a == RequestBudget.Action.GROUP) {
                        int g = OpenLigaDbMatchRepository.fetchCurrentGroup(lg);
                        if (g != budget.group(lg)) budget.resetBaseline(lg);
                        budget.setGroup(lg, g);
                    } else {
                        budget.onStamp(lg, OpenLigaDbMatchRepository.fetchStamp(lg, budget.group(lg)));
                    }
                    ok = true;
                    anyOk = true;
                } catch (Exception e) { /* counted and backed off by the budget */ }
                budget.record(lg, a, System.currentTimeMillis(), ok);
                persistBudget();
            }
            if (anyOk) getSharedPreferences("novyra_feed", MODE_PRIVATE).edit()
                    .putLong("last_success_ms", System.currentTimeMillis()).apply();
            final boolean changedData = anyOk;
            runOnUiThread(() -> {
                loading = false;
                if (!cache.isEmpty() && changedData) {
                    // Only a successful request moves the "last updated" time; failures and renders never do.
                    RepositoryProvider.use(OpenLigaDbMatchRepository.fromLeagues(cache));
                } else if (cache.isEmpty()) {
                    showMessage(getString(R.string.load_error));
                }
                reload();
            });
        });
    }

    private void persistBudget() {
        getSharedPreferences("novyra_feed", MODE_PRIVATE).edit().putString("budget", budget.serialize()).apply();
    }

    private java.io.File cacheFile(String lg) { return new java.io.File(getFilesDir(), "liga_" + lg + ".json"); }

    private void writeCache(String lg, String raw) {
        try (java.io.FileOutputStream o = new java.io.FileOutputStream(cacheFile(lg))) {
            o.write(raw.getBytes("UTF-8"));
        } catch (Exception ignored) { }
    }

    /** Restore budget limits and the last fetched data so reopening the app cannot reset the limits. */
    private void restorePersisted() {
        android.content.SharedPreferences p = getSharedPreferences("novyra_feed", MODE_PRIVATE);
        budget.restore(p.getString("budget", null), System.currentTimeMillis());
        for (String[] lg : OpenLigaDbMatchRepository.LEAGUES) {
            java.io.File f = cacheFile(lg[0]);
            if (!f.exists()) continue;
            try {
                byte[] b = new byte[(int) f.length()];
                try (java.io.FileInputStream in = new java.io.FileInputStream(f)) {
                    int off = 0;
                    while (off < b.length) { int n = in.read(b, off, b.length - off); if (n < 0) break; off += n; }
                }
                cache.put(lg[0], OpenLigaDbMatchRepository.parseRaw(new String(b, "UTF-8")));
            } catch (Exception e) { /* unreadable cache file: ignore, refetch later */ }
        }
        long at = p.getLong("last_success_ms", 0);
        if (!cache.isEmpty() && at > 0) {
            RepositoryProvider.useCached(OpenLigaDbMatchRepository.fromLeagues(cache), at);
        }
    }

    private void showMessage(String msg) {
        emptyView.setText(msg);
        emptyView.setVisibility(View.VISIBLE);
    }

    private void styleChip(Chip c) {
        boolean on = c.isChecked();
        c.setChipBackgroundColor(android.content.res.ColorStateList.valueOf(on ? 0xFF5EEAD4 : 0xFF151B24));
        c.setTextColor(on ? 0xFF0D1117 : 0xFFB6C0CE);
        c.setChipStrokeWidth(0f);
        c.setCheckedIconVisible(false);
        c.setTypeface(getResources().getFont(R.font.cairo_bold));
        c.setChipMinHeight(40f * getResources().getDisplayMetrics().density);
        c.setEnsureMinTouchTargetSize(true);
    }

    /** Demo mode is entered only by the user's explicit tap. Every demo screen keeps its labels. */
    private void setupDemoToggle() {
        TextView btn = findViewById(R.id.btnDemo);
        btn.setOnClickListener(v -> {
            demoMode = !demoMode;
            if (demoMode) {
                tick.removeCallbacks(tickTask);
                RepositoryProvider.use(DemoMatchRepository.reload(this)); // fresh offsets: demo live is live now
            } else {
                if (filter == MatchFilter.LIVE) filter = MatchFilter.ALL; // the LIVE tab exists in demo only
                long at = getSharedPreferences("novyra_feed", MODE_PRIVATE).getLong("last_success_ms", 0);
                if (!cache.isEmpty() && at > 0) {
                    RepositoryProvider.useCached(OpenLigaDbMatchRepository.fromLeagues(cache), at);
                } else {
                    RepositoryProvider.use(new com.novyra.tv.data.MatchRepository() {
                        @Override public java.util.List<com.novyra.tv.model.Match> matches() { return new java.util.ArrayList<>(); }
                        @Override public com.novyra.tv.model.Match byId(String id) { return null; }
                    });
                    if (!android.os.Build.FINGERPRINT.contains("robolectric")) refresh(false);
                }
            }
            btn.setText(demoMode ? R.string.demo_mode_exit : R.string.demo_mode_enter);
            buildChips();
            reload();
        });
    }

    private void buildChips() {
        LinearLayout row = findViewById(R.id.chipRow);
        row.removeAllViews();
        Map<Integer, Integer> tabs = new LinkedHashMap<>();
        tabs.put(MatchFilter.ALL, R.string.tab_all);
        // The OpenLigaDB feed has no live flag, so a LIVE tab would always be empty: demo data only.
        if (RepositoryProvider.isDemo()) tabs.put(MatchFilter.LIVE, R.string.tab_live);
        tabs.put(MatchFilter.TODAY, R.string.tab_today);
        tabs.put(MatchFilter.TOMORROW, R.string.tab_tomorrow);
        for (Map.Entry<Integer, Integer> e : tabs.entrySet()) {
            Chip chip = new Chip(this);
            chip.setText(e.getValue());
            chip.setCheckable(true);
            chip.setChecked(filter == e.getKey());
            styleChip(chip);
            chip.setOnClickListener(v -> {
                filter = e.getKey();
                for (int i = 0; i < row.getChildCount(); i++) ((Chip) row.getChildAt(i)).setChecked(false);
                chip.setChecked(true);
                for (int i = 0; i < row.getChildCount(); i++) styleChip((Chip) row.getChildAt(i));
                reload();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMargins(6, 0, 6, 0);
            row.addView(chip, lp);
        }
    }

    private void reload() {
        findViewById(R.id.tvBanner).setVisibility(
                RepositoryProvider.isDemo() ? View.VISIBLE : View.GONE);
        View attrBox = findViewById(R.id.attributionBox);
        if (RepositoryProvider.isLive()) {
            String time = new SimpleDateFormat("HH:mm", Locale.getDefault())
                    .format(new Date(RepositoryProvider.lastRefreshMs()));
            ((TextView) findViewById(R.id.tvAttributionAr))
                    .setText(getString(R.string.attribution_ar) + time);
            attrBox.setVisibility(View.VISIBLE);
        } else {
            attrBox.setVisibility(View.GONE);
        }
        java.util.List<com.novyra.tv.model.Match> list =
                MatchFilter.apply(RepositoryProvider.get(this).matches(), filter, System.currentTimeMillis());
        adapter.submit(list);
        if (list.isEmpty() && RepositoryProvider.isLive()) {
            emptyView.setText(R.string.empty_matches);
            emptyView.setVisibility(View.VISIBLE);
        } else if (list.isEmpty() && !RepositoryProvider.isDemo()) {
            showMessage(getString(R.string.loading_matches));
        } else if (!list.isEmpty()) {
            emptyView.setVisibility(View.GONE);
        }
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        executor.shutdown();
    }
}
