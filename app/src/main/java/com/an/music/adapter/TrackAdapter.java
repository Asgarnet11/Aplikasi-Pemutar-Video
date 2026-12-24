package com.an.music.adapter;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import com.an.music.R;
import com.an.music.data.ArtworkLoader;
import com.an.music.model.Track;
import com.an.music.util.TimeUtils;

import java.util.ArrayList;
import java.util.List;

public class TrackAdapter extends BaseAdapter {
    public interface OnTrackActionListener {
        void onTrackClick(Track track, int position);
        void onTrackMenuClick(Track track, int position);
    }

    private final Context context;
    private final LayoutInflater inflater;
    private final List<Track> items = new ArrayList<>();
    private final OnTrackActionListener listener;
    private long activeTrackId = -1;

    public TrackAdapter(Context context, OnTrackActionListener listener) {
        this.context = context;
        this.inflater = LayoutInflater.from(context);
        this.listener = listener;
    }

    public void setItems(List<Track> tracks) {
        items.clear();
        if (tracks != null) items.addAll(tracks);
        notifyDataSetChanged();
    }

    public List<Track> getItems() {
        return items;
    }

    public void setActiveTrackId(long id) {
        if (this.activeTrackId != id) {
            this.activeTrackId = id;
            notifyDataSetChanged();
        }
    }

    @Override
    public int getCount() {
        return items.size();
    }

    @Override
    public Track getItem(int position) {
        return items.get(position);
    }

    @Override
    public long getItemId(int position) {
        return items.get(position).id;
    }

    @Override
    public View getView(final int position, View convertView, ViewGroup parent) {
        View row = convertView;
        Holder h;
        if (row == null) {
            row = inflater.inflate(R.layout.item_track, parent, false);
            h = new Holder();
            h.cover = row.findViewById(R.id.trackCover);
            h.title = row.findViewById(R.id.trackTitle);
            h.videoBadge = row.findViewById(R.id.trackVideoBadge);
            h.streamBadge = row.findViewById(R.id.trackStreamBadge);
            h.subtitle = row.findViewById(R.id.trackSubtitle);
            h.eq = row.findViewById(R.id.trackEqIndicator);
            h.menu = row.findViewById(R.id.trackMenuBtn);
            row.setTag(h);
        } else {
            h = (Holder) row.getTag();
        }

        final Track t = items.get(position);
        boolean active = (t.id == activeTrackId);

        ArtworkLoader.loadTrackCover(h.cover, t, 140);
        h.title.setText(t.title);
        h.title.setTextColor(active ? Color.parseColor("#F5D2BE") : Color.parseColor("#FBF3EF"));
        h.title.setTypeface(null, active ? Typeface.BOLD : Typeface.NORMAL);

        h.videoBadge.setVisibility(t.hasVideo() ? View.VISIBLE : View.GONE);
        boolean isRadio = com.an.music.data.RadioBrowserClient.isRadioTrack(t);
        if (isRadio) {
            h.streamBadge.setVisibility(View.VISIBLE);
            h.streamBadge.setText("LIVE");
            h.streamBadge.setTextColor(Color.parseColor("#E695AC"));
        } else if (t.isStreamSource()) {
            h.streamBadge.setVisibility(View.VISIBLE);
            h.streamBadge.setText("STREAM");
            h.streamBadge.setTextColor(Color.parseColor("#F5D2BE"));
        } else {
            h.streamBadge.setVisibility(View.GONE);
        }
        h.eq.setVisibility(active ? View.VISIBLE : View.GONE);

        String meta = t.artist;
        if (isRadio) meta += " · Live 24/7";
        else if (t.durationMs > 0) meta += " · " + TimeUtils.format(t.durationMs);
        else meta += " · " + t.getSourceBadgeLabel();
        h.subtitle.setText(meta);

        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (listener != null) listener.onTrackClick(t, position);
            }
        });
        h.menu.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (listener != null) listener.onTrackMenuClick(t, position);
            }
        });

        return row;
    }

    private static class Holder {
        ImageView cover;
        TextView title;
        TextView videoBadge;
        TextView streamBadge;
        TextView subtitle;
        TextView eq;
        ImageButton menu;
    }
}
