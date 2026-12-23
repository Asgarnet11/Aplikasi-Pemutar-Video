package com.an.music.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.DialogInterface;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.ArrayAdapter;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import com.an.music.R;
import com.an.music.data.ArtworkLoader;
import com.an.music.data.MusicDbHelper;
import com.an.music.model.PlaybackState;
import com.an.music.model.Playlist;
import com.an.music.model.Track;
import com.an.music.playback.PlaybackService;
import com.an.music.util.UrlValidator;

import java.util.ArrayList;
import java.util.List;

public final class Dialogs {
    public interface SimpleCallback {
        void onDone();
    }

    public interface TrackSavedCallback {
        void onSaved(Track track);
    }

    private static final int[] PLAYLIST_COLORS = {
            0xFF6D28D9, 0xFF0F766E, 0xFFC2410C, 0xFF1D4ED8, 0xFF9F1239, 0xFF059669
    };

    private Dialogs() {}

    public static void showAddUrlDialog(final Activity activity, final TrackSavedCallback callback) {
        final Dialog dialog = new Dialog(activity, R.style.DarkDialog);
        View view = LayoutInflater.from(activity).inflate(R.layout.dialog_add_url, null);
        dialog.setContentView(view);
        Window w = dialog.getWindow();
        if (w != null) {
            w.setLayout((int) (activity.getResources().getDisplayMetrics().widthPixels * 0.92f),
                    WindowManager.LayoutParams.WRAP_CONTENT);
        }

        final EditText inputTitle = view.findViewById(R.id.inputTitle);
        final EditText inputArtist = view.findViewById(R.id.inputArtist);
        final EditText inputAudio = view.findViewById(R.id.inputAudioUrl);
        final EditText inputVideo = view.findViewById(R.id.inputVideoUrl);
        final Spinner spinner = view.findViewById(R.id.spinnerPlaylist);
        ImageButton btnClose = view.findViewById(R.id.btnCloseDialog);
        Button btnCancel = view.findViewById(R.id.btnCancel);
        Button btnSubmit = view.findViewById(R.id.btnSubmit);

        final MusicDbHelper db = MusicDbHelper.getInstance(activity);
        final List<Playlist> playlists = new ArrayList<>();
        playlists.add(db.getPlaylistBySystemKey(Playlist.SYS_STREAM));
        playlists.addAll(db.getUserPlaylists());
        List<String> names = new ArrayList<>();
        for (Playlist p : playlists) {
            if (p != null) names.add(p.name);
        }
        ArrayAdapter<String> spAdapter = new ArrayAdapter<>(activity, android.R.layout.simple_spinner_dropdown_item, names);
        spinner.setAdapter(spAdapter);

        View.OnClickListener close = new View.OnClickListener() {
            @Override
            public void onClick(View v) { dialog.dismiss(); }
        };
        btnClose.setOnClickListener(close);
        btnCancel.setOnClickListener(close);

        btnSubmit.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String title = inputTitle.getText().toString().trim();
                String artist = inputArtist.getText().toString().trim();
                String audio = inputAudio.getText().toString().trim();
                String video = inputVideo.getText().toString().trim();

                if (title.isEmpty() || audio.isEmpty()) {
                    Toast.makeText(activity, R.string.error_empty_title, Toast.LENGTH_SHORT).show();
                    return;
                }
                if (!UrlValidator.isValidStreamUrl(audio)) {
                    Toast.makeText(activity, R.string.error_invalid_url, Toast.LENGTH_SHORT).show();
                    return;
                }
                if (!video.isEmpty() && !UrlValidator.isValidStreamUrl(video)) {
                    Toast.makeText(activity, "URL Video tidak valid (harus http/https)", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (artist.isEmpty()) artist = "Stream Kustom";
                int color = PLAYLIST_COLORS[Math.abs(title.hashCode()) % PLAYLIST_COLORS.length];
                Track track = new Track(0, title, artist, "URL Kustom", audio,
                        video.isEmpty() ? null : video, null, Track.SOURCE_CUSTOM_URL, 0, color);
                long newId = db.insertTrack(track);
                track.id = newId;

                int sel = spinner.getSelectedItemPosition();
                if (sel >= 0 && sel < playlists.size()) {
                    Playlist chosen = playlists.get(sel);
                    if (chosen != null && !chosen.isSystem()) {
                        db.addTrackToPlaylist(chosen.id, newId);
                    }
                }
                Toast.makeText(activity, "Stream ditambahkan: " + title, Toast.LENGTH_SHORT).show();
                dialog.dismiss();
                if (callback != null) callback.onSaved(track);
            }
        });

        dialog.show();
    }

    public static void showCreatePlaylistDialog(final Activity activity, final Playlist existing, final SimpleCallback callback) {
        final Dialog dialog = new Dialog(activity, R.style.DarkDialog);
        View view = LayoutInflater.from(activity).inflate(R.layout.dialog_create_playlist, null);
        dialog.setContentView(view);
        Window w = dialog.getWindow();
        if (w != null) {
            w.setLayout((int) (activity.getResources().getDisplayMetrics().widthPixels * 0.90f),
                    WindowManager.LayoutParams.WRAP_CONTENT);
        }

        TextView heading = view.findViewById(R.id.dialogPlaylistHeading);
        final EditText inputName = view.findViewById(R.id.inputPlaylistName);
        final EditText inputDesc = view.findViewById(R.id.inputPlaylistDesc);
        Button btnCancel = view.findViewById(R.id.btnPlaylistCancel);
        Button btnSave = view.findViewById(R.id.btnPlaylistSave);

        if (existing != null) {
            heading.setText("Ubah Nama Playlist");
            inputName.setText(existing.name);
            inputDesc.setText(existing.description);
            inputDesc.setVisibility(View.GONE);
        }

        btnCancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { dialog.dismiss(); }
        });

        btnSave.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String name = inputName.getText().toString().trim();
                String desc = inputDesc.getText().toString().trim();
                if (name.isEmpty()) {
                    Toast.makeText(activity, "Nama playlist wajib diisi", Toast.LENGTH_SHORT).show();
                    return;
                }
                MusicDbHelper db = MusicDbHelper.getInstance(activity);
                if (existing != null) {
                    db.renamePlaylist(existing.id, name);
                    Toast.makeText(activity, "Playlist diperbarui", Toast.LENGTH_SHORT).show();
                } else {
                    int color = PLAYLIST_COLORS[Math.abs(name.hashCode()) % PLAYLIST_COLORS.length];
                    db.createPlaylist(name, desc, color, null);
                    Toast.makeText(activity, "Playlist dibuat: " + name, Toast.LENGTH_SHORT).show();
                }
                dialog.dismiss();
                if (callback != null) callback.onDone();
            }
        });
        dialog.show();
    }

    public static void showPickPlaylistDialog(final Activity activity, final Track track) {
        if (track == null) return;
        final MusicDbHelper db = MusicDbHelper.getInstance(activity);
        final List<Playlist> userPlaylists = db.getUserPlaylists();
        if (userPlaylists.isEmpty()) {
            showCreatePlaylistDialog(activity, null, new SimpleCallback() {
                @Override
                public void onDone() {
                    showPickPlaylistDialog(activity, track);
                }
            });
            return;
        }
        String[] names = new String[userPlaylists.size() + 1];
        for (int i = 0; i < userPlaylists.size(); i++) names[i] = userPlaylists.get(i).name;
        names[userPlaylists.size()] = "+ Buat playlist baru...";

        new AlertDialog.Builder(activity)
                .setTitle("Tambahkan ke Playlist")
                .setItems(names, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        if (which == userPlaylists.size()) {
                            showCreatePlaylistDialog(activity, null, null);
                        } else {
                            Playlist p = userPlaylists.get(which);
                            db.addTrackToPlaylist(p.id, track.id);
                            Toast.makeText(activity, "Ditambahkan ke " + p.name, Toast.LENGTH_SHORT).show();
                        }
                    }
                })
                .show();
    }

    public static void showTrackMenu(final Activity activity, final Track track,
                                     final PlaybackService service, final Playlist contextPlaylist,
                                     final SimpleCallback onChanged) {
        if (track == null) return;
        final List<String> opts = new ArrayList<>();
        opts.add(track.isLiked ? "Hapus dari Liked Songs" : "Sukai Lagu");
        opts.add("Putar Berikutnya (Play Next)");
        opts.add("Tambahkan ke Antrean");
        opts.add("Tambahkan ke Playlist");
        final boolean canRemoveFromPl = (contextPlaylist != null && !contextPlaylist.isSystem());
        if (canRemoveFromPl) opts.add("Hapus dari Playlist Ini");
        if (Track.SOURCE_CUSTOM_URL.equals(track.sourceType)) opts.add("Hapus Stream URL");

        new AlertDialog.Builder(activity)
                .setTitle(track.title)
                .setItems(opts.toArray(new String[0]), new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        String chosen = opts.get(which);
                        MusicDbHelper db = MusicDbHelper.getInstance(activity);
                        if (chosen.startsWith("Sukai") || chosen.startsWith("Hapus dari Liked")) {
                            boolean liked = !track.isLiked;
                            track.isLiked = liked;
                            db.setLiked(track.id, liked);
                            if (service != null) service.refreshTrackLike(track.id, liked);
                            if (onChanged != null) onChanged.onDone();
                        } else if (chosen.startsWith("Putar Berikutnya")) {
                            if (service != null) {
                                service.playNextInQueue(track);
                                Toast.makeText(activity, "Akan diputar berikutnya", Toast.LENGTH_SHORT).show();
                            }
                        } else if (chosen.startsWith("Tambahkan ke Antrean")) {
                            if (service != null) {
                                service.addToQueue(track);
                                Toast.makeText(activity, "Ditambahkan ke antrean", Toast.LENGTH_SHORT).show();
                            }
                        } else if (chosen.startsWith("Tambahkan ke Playlist")) {
                            showPickPlaylistDialog(activity, track);
                        } else if (chosen.startsWith("Hapus dari Playlist")) {
                            db.removeTrackFromPlaylist(contextPlaylist.id, track.id);
                            if (onChanged != null) onChanged.onDone();
                        } else if (chosen.startsWith("Hapus Stream URL")) {
                            db.deleteTrack(track.id);
                            if (onChanged != null) onChanged.onDone();
                        }
                    }
                })
                .show();
    }

    public static void showQueueSheet(final Activity activity, final PlaybackService service) {
        if (service == null) return;
        final Dialog dialog = new Dialog(activity, R.style.DarkDialog);
        final View view = LayoutInflater.from(activity).inflate(R.layout.dialog_queue, null);
        dialog.setContentView(view);
        Window w = dialog.getWindow();
        if (w != null) {
            w.setGravity(Gravity.BOTTOM);
            w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT);
            w.getAttributes().windowAnimations = 0;
        }

        final ImageView nowCover = view.findViewById(R.id.queueNowCover);
        final TextView nowTitle = view.findViewById(R.id.queueNowTitle);
        final TextView nowSub = view.findViewById(R.id.queueNowSub);
        final TextView nextLabel = view.findViewById(R.id.queueNextLabel);
        final ListView listView = view.findViewById(R.id.queueListView);
        TextView btnReset = view.findViewById(R.id.btnQueueReset);
        Button btnStop = view.findViewById(R.id.btnQueueStop);

        final List<Integer> realIndices = new ArrayList<>();
        final List<Track> nextTracks = new ArrayList<>();

        final BaseAdapter adapter = new BaseAdapter() {
            @Override
            public int getCount() { return nextTracks.size(); }
            @Override
            public Track getItem(int position) { return nextTracks.get(position); }
            @Override
            public long getItemId(int position) { return nextTracks.get(position).id; }
            @Override
            public View getView(final int position, View convertView, ViewGroup parent) {
                View row = convertView != null ? convertView :
                        LayoutInflater.from(activity).inflate(R.layout.item_queue, parent, false);
                final Track t = nextTracks.get(position);
                final int qIdx = realIndices.get(position);
                ImageView c = row.findViewById(R.id.queueCover);
                TextView tvT = row.findViewById(R.id.queueTitle);
                TextView tvS = row.findViewById(R.id.queueSub);
                ImageButton rm = row.findViewById(R.id.queueRemoveBtn);
                ArtworkLoader.loadTrackCover(c, t, 120);
                tvT.setText(t.title);
                tvS.setText(t.artist + (t.hasVideo() ? " · VIDEO" : ""));
                row.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        service.playQueueIndex(qIdx);
                        dialog.dismiss();
                    }
                });
                rm.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        service.removeFromQueue(qIdx);
                        refreshQueue(service, nowCover, nowTitle, nowSub, nextLabel, realIndices, nextTracks);
                        notifyDataSetChanged();
                    }
                });
                return row;
            }
        };

        refreshQueue(service, nowCover, nowTitle, nowSub, nextLabel, realIndices, nextTracks);
        listView.setAdapter(adapter);

        btnReset.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                service.seekTo(0);
                Toast.makeText(activity, "Kembali ke awal lagu (00:00)", Toast.LENGTH_SHORT).show();
            }
        });
        btnStop.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                service.stopAndReset();
                Toast.makeText(activity, "Pemutaran dihentikan (00:00)", Toast.LENGTH_SHORT).show();
                dialog.dismiss();
            }
        });

        dialog.show();
    }

    private static void refreshQueue(PlaybackService service, ImageView nowCover, TextView nowTitle,
                                     TextView nowSub, TextView nextLabel,
                                     List<Integer> realIndices, List<Track> nextTracks) {
        PlaybackState st = service.getPlaybackState();
        if (st.currentTrack != null) {
            ArtworkLoader.loadTrackCover(nowCover, st.currentTrack, 120);
            nowTitle.setText(st.currentTrack.title);
            nowSub.setText(st.currentTrack.artist + (st.isVideoMode ? " · Mode Video" : " · Mode Audio"));
        }
        realIndices.clear();
        nextTracks.clear();
        for (int i = st.queueIndex + 1; i < st.queue.size(); i++) {
            realIndices.add(i);
            nextTracks.add(st.queue.get(i));
        }
        nextLabel.setText("BERIKUTNYA DI ANTREAN (" + nextTracks.size() + ")");
    }
}
