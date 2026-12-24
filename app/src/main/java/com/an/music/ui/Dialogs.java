package com.an.music.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.DialogInterface;
import android.graphics.Color;
import android.graphics.Typeface;
import android.media.audiofx.Equalizer;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.ArrayAdapter;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import com.an.music.R;
import com.an.music.data.ArtworkLoader;
import com.an.music.data.LyricsClient;
import com.an.music.data.MusicDbHelper;
import com.an.music.model.PlaybackState;
import com.an.music.model.Playlist;
import com.an.music.model.Track;
import com.an.music.playback.PlaybackService;
import com.an.music.util.LrcParser;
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
        if (service != null) {
            opts.add("Lirik Lagu");
            opts.add("Equalizer & Bass Boost");
            opts.add(service.getSleepRemainingMs() > 0 ? "Sleep Timer (Aktif — Ubah)" : "Sleep Timer");
        }
        final boolean isCachedOffline = com.an.music.data.OfflineCacheManager.isCachedOffline(activity, track);
        final boolean canDownload = com.an.music.data.OfflineCacheManager.canDownload(track);
        if (isCachedOffline) opts.add("Hapus File Offline");
        else if (canDownload) opts.add("Simpan Offline (Cache)");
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
                        } else if (chosen.equals("Lirik Lagu")) {
                            showLyricsDialog(activity, track, service);
                        } else if (chosen.equals("Equalizer & Bass Boost")) {
                            showAudioFxDialog(activity, service);
                        } else if (chosen.startsWith("Sleep Timer")) {
                            showSleepTimerDialog(activity, service);
                        } else if (chosen.startsWith("Simpan Offline")) {
                            Toast.makeText(activity, "Mengunduh offline: " + track.title, Toast.LENGTH_SHORT).show();
                            com.an.music.data.OfflineCacheManager.downloadAsync(activity, track,
                                    new com.an.music.data.OfflineCacheManager.DownloadCallback() {
                                        @Override public void onProgress(int percent) {}
                                        @Override
                                        public void onComplete(Track updated, java.io.File file) {
                                            if (service != null) service.refreshTrackSource(updated.id, updated.audioUri, updated.sourceType);
                                            Toast.makeText(activity, "Tersimpan offline (Library → Lokal)", Toast.LENGTH_SHORT).show();
                                            if (onChanged != null) onChanged.onDone();
                                        }
                                        @Override
                                        public void onError(String message) {
                                            Toast.makeText(activity, message, Toast.LENGTH_SHORT).show();
                                        }
                                    });
                        } else if (chosen.equals("Hapus File Offline")) {
                            if (com.an.music.data.OfflineCacheManager.removeOfflineCopy(activity, track)) {
                                if (service != null) service.refreshTrackSource(track.id, track.audioUri, track.sourceType);
                                Toast.makeText(activity, "File offline dihapus (kembali ke stream)", Toast.LENGTH_SHORT).show();
                                if (onChanged != null) onChanged.onDone();
                            }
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
                TextView btnUp = row.findViewById(R.id.queueUpBtn);
                TextView btnDown = row.findViewById(R.id.queueDownBtn);
                ArtworkLoader.loadTrackCover(c, t, 120);
                tvT.setText(t.title);
                tvS.setText(t.artist + (t.hasVideo() ? " · VIDEO" : ""));

                btnUp.setAlpha(position == 0 ? 0.25f : 1f);
                btnDown.setAlpha(position == nextTracks.size() - 1 ? 0.25f : 1f);
                btnUp.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (position > 0) {
                            service.moveQueueItem(qIdx, realIndices.get(position - 1));
                            refreshQueue(service, nowCover, nowTitle, nowSub, nextLabel, realIndices, nextTracks);
                            notifyDataSetChanged();
                        }
                    }
                });
                btnDown.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (position + 1 < nextTracks.size()) {
                            service.moveQueueItem(qIdx, realIndices.get(position + 1));
                            refreshQueue(service, nowCover, nowTitle, nowSub, nextLabel, realIndices, nextTracks);
                            notifyDataSetChanged();
                        }
                    }
                });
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

        GlassMotion.attachGlassBottomSheet(activity, dialog, view, null);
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
        nextLabel.setText("Up Next (" + nextTracks.size() + ")");
    }

    public static void showSleepTimerDialog(final Activity activity, final PlaybackService service) {
        if (service == null) return;
        final int[] mins = {5, 15, 30, 45, 60, 0};
        String[] labels = {"5 menit", "15 menit", "30 menit", "45 menit", "60 menit", "Matikan Timer"};
        new AlertDialog.Builder(activity)
                .setTitle("Sleep Timer")
                .setItems(labels, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        int m = mins[which];
                        service.setSleepTimerMinutes(m);
                        if (m == 0) {
                            Toast.makeText(activity, "Sleep timer dimatikan", Toast.LENGTH_SHORT).show();
                        } else {
                            Toast.makeText(activity, "Musik akan dijeda dalam " + m + " menit", Toast.LENGTH_SHORT).show();
                        }
                    }
                })
                .show();
    }

    public static void showAudioFxDialog(final Activity activity, final PlaybackService service) {
        if (service == null) return;
        final Dialog dialog = new Dialog(activity, R.style.DarkDialog);
        View view = LayoutInflater.from(activity).inflate(R.layout.dialog_audio_fx, null);
        dialog.setContentView(view);
        Window w = dialog.getWindow();
        if (w != null) {
            w.setGravity(Gravity.BOTTOM);
            w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT);
        }

        Switch eqSwitch = view.findViewById(R.id.eqSwitch);
        final LinearLayout presetsRow = view.findViewById(R.id.eqPresetsRow);
        final LinearLayout bandsContainer = view.findViewById(R.id.eqBandsContainer);
        final SeekBar bassSeek = view.findViewById(R.id.bassSeekBar);
        final TextView bassLabel = view.findViewById(R.id.bassValueLabel);

        eqSwitch.setChecked(service.isEqEnabled());
        eqSwitch.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                service.setEqEnabled(isChecked);
            }
        });

        int initialBass = service.getBassBoostStrength();
        bassSeek.setProgress(initialBass);
        bassLabel.setText((initialBass / 10) + "%");
        bassSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                bassLabel.setText((progress / 10) + "%");
                if (fromUser) service.setBassBoostStrength(progress);
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });

        final Equalizer eq = service.getEqualizer();
        if (eq == null) {
            TextView note = new TextView(activity);
            note.setText("Putar satu lagu terlebih dahulu agar Equalizer perangkat aktif.");
            note.setTextColor(Color.parseColor("#BFA8AE"));
            note.setTextSize(12);
            bandsContainer.addView(note);
        } else {
            final short[] range = eq.getBandLevelRange();
            final short minMb = range[0];
            final short maxMb = range[1];
            final int bandCount = Math.min(5, eq.getNumberOfBands());
            final SeekBar[] sliders = new SeekBar[bandCount];

            for (short b = 0; b < bandCount; b++) {
                final short band = b;
                LinearLayout row = new LinearLayout(activity);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(0, 8, 0, 8);

                TextView freq = new TextView(activity);
                int hz = eq.getCenterFreq(band) / 1000;
                freq.setText(hz >= 1000 ? (hz / 1000) + "kHz" : hz + "Hz");
                freq.setTextColor(Color.parseColor("#BFA8AE"));
                freq.setTextSize(11);
                freq.setWidth((int) (54 * activity.getResources().getDisplayMetrics().density));
                row.addView(freq);

                SeekBar sb = new SeekBar(activity);
                sb.setMax(maxMb - minMb);
                sb.setProgress(eq.getBandLevel(band) - minMb);
                sb.setProgressDrawable(activity.getDrawable(R.drawable.seekbar_spotify));
                sb.setThumb(activity.getDrawable(R.drawable.seekbar_thumb_spotify));
                sb.setSplitTrack(false);
                sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                    @Override
                    public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                        if (fromUser) service.setEqBandLevel(band, (short) (minMb + progress));
                    }
                    @Override public void onStartTrackingTouch(SeekBar seekBar) {}
                    @Override public void onStopTrackingTouch(SeekBar seekBar) {}
                });
                sliders[b] = sb;
                row.addView(sb, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                bandsContainer.addView(row);
            }

            final String[] presetNames = {"Flat", "Bass", "Pop", "Rock", "Vocal"};
            final int[][] presetDb = {
                    {0, 0, 0, 0, 0},
                    {6, 4, 0, -1, 1},
                    {1, 3, 4, 2, 0},
                    {5, 2, -1, 3, 5},
                    {-2, 1, 4, 3, -1}
            };
            for (int p = 0; p < presetNames.length; p++) {
                final int idx = p;
                TextView chip = new TextView(activity);
                chip.setText(presetNames[p]);
                chip.setTextSize(12);
                chip.setTypeface(null, Typeface.BOLD);
                chip.setTextColor(Color.parseColor("#FBF3EF"));
                chip.setBackgroundResource(R.drawable.bg_chip_inactive);
                float d = activity.getResources().getDisplayMetrics().density;
                chip.setPadding((int) (14 * d), (int) (7 * d), (int) (14 * d), (int) (7 * d));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                lp.rightMargin = (int) (8 * d);
                chip.setLayoutParams(lp);
                chip.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        service.setEqEnabled(true);
                        for (int b = 0; b < bandCount; b++) {
                            int level = Math.max(minMb, Math.min(maxMb, presetDb[idx][b] * 100));
                            service.setEqBandLevel((short) b, (short) level);
                            sliders[b].setProgress(level - minMb);
                        }
                        Toast.makeText(activity, "Preset EQ: " + presetNames[idx], Toast.LENGTH_SHORT).show();
                    }
                });
                presetsRow.addView(chip);
            }
        }
        GlassMotion.attachGlassBottomSheet(activity, dialog, view, null);
        dialog.show();
    }

    public static void showLyricsDialog(final Activity activity, final Track track, final PlaybackService service) {
        if (track == null) return;
        final Dialog dialog = new Dialog(activity, R.style.DarkDialog);
        View view = LayoutInflater.from(activity).inflate(R.layout.dialog_lyrics, null);
        dialog.setContentView(view);
        Window w = dialog.getWindow();
        if (w != null) {
            w.setGravity(Gravity.BOTTOM);
            w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT);
        }

        TextView subtitle = view.findViewById(R.id.lyricsSubtitle);
        final TextView badge = view.findViewById(R.id.lyricsBadge);
        final LinearLayout container = view.findViewById(R.id.lyricsContainer);
        final ScrollView scroll = view.findViewById(R.id.lyricsScroll);
        final TextView status = view.findViewById(R.id.lyricsStatus);
        TextView btnEdit = view.findViewById(R.id.btnEditLyrics);

        subtitle.setText(track.title + " · " + track.artist);
        TextView loading = new TextView(activity);
        loading.setText("Mencari lirik di LRCLIB...");
        loading.setTextColor(Color.parseColor("#BFA8AE"));
        loading.setTextSize(14);
        container.addView(loading);

        final Handler tickHandler = new Handler(Looper.getMainLooper());
        final List<LrcParser.LrcLine> syncedLines = new ArrayList<>();
        final List<TextView> lineViews = new ArrayList<>();
        final int[] lastActive = {-2};

        final Runnable syncTick = new Runnable() {
            @Override
            public void run() {
                if (!dialog.isShowing() || service == null || syncedLines.isEmpty()) return;
                int pos = service.getPlaybackState().positionMs;
                int active = LrcParser.findActiveIndex(syncedLines, pos);
                if (active != lastActive[0]) {
                    lastActive[0] = active;
                    for (int i = 0; i < lineViews.size(); i++) {
                        TextView tv = lineViews.get(i);
                        if (i == active) {
                            tv.setTextColor(Color.parseColor("#F5D2BE"));
                            tv.setTypeface(null, Typeface.BOLD);
                            tv.setTextSize(17);
                            tv.animate().alpha(1f).scaleX(1.03f).scaleY(1.03f).setDuration(240).start();
                            final int scrollY = Math.max(0, tv.getTop() - scroll.getHeight() / 3);
                            scroll.smoothScrollTo(0, scrollY);
                        } else {
                            tv.setTextColor(Color.parseColor(i < active ? "#8A7379" : "#BFA8AE"));
                            tv.setTypeface(null, Typeface.NORMAL);
                            tv.setTextSize(15);
                            tv.animate().alpha(i < active ? 0.45f : 0.68f).scaleX(1f).scaleY(1f).setDuration(200).start();
                        }
                    }
                }
                tickHandler.postDelayed(this, 350);
            }
        };

        LyricsClient.fetchAsync(activity, track, new LyricsClient.Callback() {
            @Override
            public void onResult(LyricsClient.LyricsResult result) {
                if (!dialog.isShowing()) return;
                container.removeAllViews();
                syncedLines.clear();
                lineViews.clear();

                if (result.hasSynced()) {
                    badge.setVisibility(View.VISIBLE);
                    syncedLines.addAll(LrcParser.parse(result.syncedLrc));
                    for (LrcParser.LrcLine line : syncedLines) {
                        TextView tv = new TextView(activity);
                        tv.setText(line.text);
                        tv.setTextColor(Color.parseColor("#BFA8AE"));
                        tv.setTextSize(15);
                        tv.setPadding(0, 10, 0, 10);
                        tv.setPivotX(0f);
                        final int jumpMs = line.timeMs;
                        tv.setOnClickListener(new View.OnClickListener() {
                            @Override
                            public void onClick(View v) {
                                if (service != null) service.seekTo(jumpMs);
                            }
                        });
                        container.addView(tv);
                        lineViews.add(tv);
                    }
                    status.setText(result.fromCache ? "Lirik tersinkron (cache offline)" : "Lirik tersinkron · LRCLIB (ketuk baris untuk loncat)");
                    tickHandler.post(syncTick);
                } else if (result.hasAny()) {
                    badge.setVisibility(View.GONE);
                    TextView tv = new TextView(activity);
                    tv.setText(result.plainLyrics);
                    tv.setTextColor(Color.parseColor("#FBF3EF"));
                    tv.setTextSize(15);
                    tv.setLineSpacing(8, 1.25f);
                    container.addView(tv);
                    status.setText(result.fromCache ? "Lirik tersimpan lokal" : "Lirik · LRCLIB");
                } else {
                    badge.setVisibility(View.GONE);
                    TextView tv = new TextView(activity);
                    tv.setText("Lirik belum ditemukan untuk lagu ini.\n\nTekan tombol 'Edit' di kanan atas untuk menempel lirik sendiri secara offline.");
                    tv.setTextColor(Color.parseColor("#BFA8AE"));
                    tv.setTextSize(14);
                    tv.setLineSpacing(6, 1.2f);
                    container.addView(tv);
                    status.setText("Offline / tidak tersedia di LRCLIB");
                }
            }
        });

        btnEdit.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                final EditText et = new EditText(activity);
                et.setHint("Tempel lirik lagu di sini...");
                et.setTextColor(Color.WHITE);
                et.setMinLines(6);
                et.setGravity(Gravity.TOP | Gravity.START);
                new AlertDialog.Builder(activity)
                        .setTitle("Edit Lirik Manual")
                        .setView(et)
                        .setNegativeButton("Batal", null)
                        .setPositiveButton("Simpan", new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface d, int which) {
                                LyricsClient.saveManualLyrics(activity, track, et.getText().toString());
                                dialog.dismiss();
                                showLyricsDialog(activity, track, service);
                            }
                        })
                        .show();
            }
        });

        GlassMotion.attachGlassBottomSheet(activity, dialog, view, new DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(DialogInterface d) {
                tickHandler.removeCallbacks(syncTick);
            }
        });
        dialog.show();
    }
}
