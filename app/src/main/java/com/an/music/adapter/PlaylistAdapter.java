package com.an.music.adapter;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.TextView;

import com.an.music.R;
import com.an.music.data.ArtworkLoader;
import com.an.music.model.Playlist;

import java.util.ArrayList;
import java.util.List;

public class PlaylistAdapter extends BaseAdapter {
    private final LayoutInflater inflater;
    private final List<Playlist> items = new ArrayList<>();

    public PlaylistAdapter(Context context) {
        this.inflater = LayoutInflater.from(context);
    }

    public void setItems(List<Playlist> playlists) {
        items.clear();
        if (playlists != null) items.addAll(playlists);
        notifyDataSetChanged();
    }

    @Override
    public int getCount() { return items.size(); }

    @Override
    public Playlist getItem(int position) { return items.get(position); }

    @Override
    public long getItemId(int position) { return items.get(position).id; }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        View row = convertView;
        Holder h;
        if (row == null) {
            row = inflater.inflate(R.layout.item_playlist, parent, false);
            h = new Holder();
            h.cover = row.findViewById(R.id.playlistCover);
            h.title = row.findViewById(R.id.playlistTitle);
            h.meta = row.findViewById(R.id.playlistMeta);
            row.setTag(h);
        } else {
            h = (Holder) row.getTag();
        }
        Playlist p = items.get(position);
        ArtworkLoader.loadPlaylistCover(h.cover, p, 160);
        h.title.setText(p.name);
        String prefix = p.isSystem() ? "Koleksi Sistem" : "Playlist";
        if (Playlist.SYS_LIKED.equals(p.systemKey)) prefix = "Disematkan";
        h.meta.setText(prefix + " · " + p.trackCount + " item");
        return row;
    }

    private static class Holder {
        ImageView cover;
        TextView title;
        TextView meta;
    }
}
