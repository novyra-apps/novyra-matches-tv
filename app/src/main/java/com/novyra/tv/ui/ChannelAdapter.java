package com.novyra.tv.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.novyra.tv.R;
import com.novyra.tv.model.Channel;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class ChannelAdapter extends RecyclerView.Adapter<ChannelAdapter.VH> {
    public interface Listener { void onPlay(Channel c); }

    private final List<Channel> all = new ArrayList<>();
    private final List<Channel> shown = new ArrayList<>();
    private final Listener listener;
    private String query = "";

    public ChannelAdapter(Listener listener) { this.listener = listener; }

    public void submit(List<Channel> channels) {
        all.clear();
        all.addAll(channels);
        applyFilter();
    }

    public void filter(String q) {
        query = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        applyFilter();
    }

    private void applyFilter() {
        shown.clear();
        for (Channel c : all) {
            if (query.isEmpty()
                    || c.name.toLowerCase(Locale.ROOT).contains(query)
                    || c.group.toLowerCase(Locale.ROOT).contains(query)) {
                shown.add(c);
            }
        }
        notifyDataSetChanged();
    }

    public int shownCount() { return shown.size(); }

    @NonNull @Override public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_channel, parent, false);
        return new VH(v);
    }

    @Override public void onBindViewHolder(@NonNull VH h, int pos) {
        Channel c = shown.get(pos);
        h.name.setText(c.name);
        if (c.group.isEmpty()) {
            h.group.setVisibility(View.GONE);
        } else {
            h.group.setVisibility(View.VISIBLE);
            h.group.setText(c.group);
        }
        h.itemView.setOnClickListener(v -> listener.onPlay(c));
    }

    @Override public int getItemCount() { return shown.size(); }

    static class VH extends RecyclerView.ViewHolder {
        TextView name; TextView group;
        VH(View v) {
            super(v);
            name = v.findViewById(R.id.tvChannelName);
            group = v.findViewById(R.id.tvChannelGroup);
        }
    }
}
