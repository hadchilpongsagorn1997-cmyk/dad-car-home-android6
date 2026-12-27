package com.dadcar.launcher;

import android.content.Context;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;

/**
 * Lightweight built-in USB Music Player (pure Android MediaPlayer, zero external deps).
 * Scans FYT Sofia 3GR USB mount paths on a background thread and plays continuously
 * over the grandchildren home screen without launching the stock blue music app.
 */
public final class UsbMusicPlayer {

    public static final class Track {
        public final String path;
        public final String title;
        public final String folder;

        public Track(String path, String title, String folder) {
            this.path = path;
            this.title = title;
            this.folder = folder;
        }
    }

    public interface Listener {
        void onTracksScanned(List<Track> tracks, String scanNote);
        void onPlaybackChanged();
    }

    private static final String[] AUDIO_EXTS = {
            ".mp3", ".m4a", ".aac", ".wav", ".flac", ".ogg"
    };

    private static final String[] USB_ROOTS = {
            "/mnt/usb_storage",
            "/mnt/usb_storage1",
            "/mnt/usb_storage2",
            "/mnt/udisk",
            "/mnt/udisk1",
            "/mnt/media_rw",
            "/mnt/external_sd",
            "/storage"
    };

    private final Context appCtx;
    private final AudioManager audioManager;
    private final Listener listener;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Random random = new Random();

    private final List<Track> allTracks = new ArrayList<Track>();
    private final List<Track> tracks = new ArrayList<Track>();
    private final List<String> folders = new ArrayList<String>();
    private String selectedFolder = ""; // "" = all folders
    private MediaPlayer player;
    private int currentIndex = -1;
    private boolean playing = false;
    private boolean shuffle = false;
    private boolean scanning = false;
    private boolean released = false;

    private final AudioManager.OnAudioFocusChangeListener focusListener =
            new AudioManager.OnAudioFocusChangeListener() {
                @Override
                public void onAudioFocusChange(int focusChange) {
                    if (focusChange == AudioManager.AUDIOFOCUS_LOSS
                            || focusChange == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
                        pause();
                    }
                }
            };

    private final Runnable savePosRunnable = new Runnable() {
        @Override
        public void run() {
            if (released || !playing) return;
            saveCurrentPosition();
            ui.postDelayed(this, 5000L);
        }
    };

    public UsbMusicPlayer(Context ctx, Listener listener) {
        this.appCtx = ctx.getApplicationContext();
        this.audioManager = (AudioManager) this.appCtx.getSystemService(Context.AUDIO_SERVICE);
        this.listener = listener;
        this.shuffle = Prefs.isUsbShuffle(this.appCtx);
    }

    public List<Track> getTracks() {
        return tracks;
    }

    public List<String> getFolders() {
        return folders;
    }

    public int getAllTrackCount() {
        return allTracks.size();
    }

    public int getFolderTrackCount(String folder) {
        if (folder == null || folder.isEmpty()) return allTracks.size();
        int count = 0;
        for (int i = 0; i < allTracks.size(); i++) {
            if (folder.equals(allTracks.get(i).folder)) {
                count++;
            }
        }
        return count;
    }

    public String getSelectedFolder() {
        return selectedFolder;
    }

    public void setSelectedFolder(String folder) {
        String next = (folder != null) ? folder : "";
        if (next.equals(selectedFolder)) return;
        String activePath = (getCurrentTrack() != null)
                ? getCurrentTrack().path
                : Prefs.getUsbLastPath(appCtx);
        selectedFolder = next;
        applyFolderFilter(activePath);
        if (listener != null) {
            String note = tracks.isEmpty()
                    ? "ไม่มีเพลงในโฟลเดอร์นี้"
                    : (selectedFolder.isEmpty()
                            ? "ทั้งหมด " + tracks.size() + " เพลง"
                            : selectedFolder + " • " + tracks.size() + " เพลง");
            listener.onTracksScanned(tracks, note);
        }
    }

    private void applyFolderFilter(String activePath) {
        tracks.clear();
        for (int i = 0; i < allTracks.size(); i++) {
            Track t = allTracks.get(i);
            if (selectedFolder.isEmpty() || selectedFolder.equals(t.folder)) {
                tracks.add(t);
            }
        }
        currentIndex = -1;
        if (activePath != null && !activePath.isEmpty()) {
            for (int i = 0; i < tracks.size(); i++) {
                if (activePath.equals(tracks.get(i).path)) {
                    currentIndex = i;
                    break;
                }
            }
        }
    }

    public int getCurrentIndex() {
        return currentIndex;
    }

    public Track getCurrentTrack() {
        if (currentIndex >= 0 && currentIndex < tracks.size()) {
            return tracks.get(currentIndex);
        }
        return null;
    }

    public boolean isPlaying() {
        return playing;
    }

    public boolean isShuffle() {
        return shuffle;
    }

    public void setShuffle(boolean enabled) {
        this.shuffle = enabled;
        Prefs.setUsbShuffle(appCtx, enabled);
    }

    public boolean isScanning() {
        return scanning;
    }

    public void scanAsync() {
        if (scanning || released) return;
        scanning = true;
        new Thread(new Runnable() {
            @Override
            public void run() {
                final List<Track> found = new ArrayList<Track>();
                final Set<String> seenPaths = new HashSet<String>();
                boolean fromUsb = false;

                for (int i = 0; i < USB_ROOTS.length; i++) {
                    File root = new File(USB_ROOTS[i]);
                    if (!root.exists() || !root.isDirectory()) continue;
                    scanDir(root, seenPaths, found, 0, true);
                }
                if (!found.isEmpty()) {
                    fromUsb = true;
                } else {
                    // Fallback: device Music folder if no USB mount was readable
                    try {
                        File musicDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC);
                        if (musicDir != null && musicDir.exists() && musicDir.isDirectory()) {
                            scanDir(musicDir, seenPaths, found, 0, false);
                        }
                    } catch (Throwable ignored) {
                    }
                    try {
                        File sdDir = Environment.getExternalStorageDirectory();
                        if (sdDir != null && sdDir.exists() && sdDir.isDirectory()) {
                            scanDir(sdDir, seenPaths, found, 0, false);
                        }
                    } catch (Throwable ignored) {
                    }
                }

                Collections.sort(found, new Comparator<Track>() {
                    @Override
                    public int compare(Track a, Track b) {
                        return a.title.compareToIgnoreCase(b.title);
                    }
                });

                final String note = found.isEmpty()
                        ? "ไม่พบไฟล์เพลงในแฟลชไดรฟ์ ลองกด สแกนใหม่"
                        : (fromUsb ? "พบเพลงใน USB " + found.size() + " เพลง"
                                   : "พบเพลงในเครื่อง " + found.size() + " เพลง");

                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        scanning = false;
                        if (released) return;
                        String activePath = (getCurrentTrack() != null)
                                ? getCurrentTrack().path
                                : Prefs.getUsbLastPath(appCtx);

                        allTracks.clear();
                        allTracks.addAll(found);

                        folders.clear();
                        Set<String> seenFolders = new HashSet<String>();
                        for (int i = 0; i < allTracks.size(); i++) {
                            String fld = allTracks.get(i).folder;
                            if (fld != null && !fld.isEmpty() && seenFolders.add(fld)) {
                                folders.add(fld);
                            }
                        }
                        Collections.sort(folders, String.CASE_INSENSITIVE_ORDER);

                        if (!selectedFolder.isEmpty() && !seenFolders.contains(selectedFolder)) {
                            selectedFolder = "";
                        }

                        applyFolderFilter(activePath);

                        if (listener != null) {
                            listener.onTracksScanned(tracks, note);
                        }
                    }
                });
            }
        }).start();
    }

    private void scanDir(File dir, Set<String> seen, List<Track> out, int depth, boolean isUsbRoot) {
        if (depth > 4 || out.size() >= 1000) return;
        File[] children;
        try {
            children = dir.listFiles();
        } catch (Throwable ignored) {
            return;
        }
        if (children == null) return;

        for (int i = 0; i < children.length; i++) {
            File f = children[i];
            if (f == null) continue;
            String name = f.getName();
            if (name == null || name.isEmpty() || name.startsWith(".")) continue;

            if (f.isDirectory()) {
                String low = name.toLowerCase(Locale.US);
                if (low.equals("lost.dir") || low.equals("android") || low.equals("system volume information")) {
                    continue;
                }
                if (isUsbRoot && depth == 0 && dir.getAbsolutePath().equals("/storage")) {
                    if (low.equals("self") || low.equals("emulated")) {
                        continue;
                    }
                }
                scanDir(f, seen, out, depth + 1, isUsbRoot);
            } else if (isAudioFile(name)) {
                String canon;
                try {
                    canon = f.getCanonicalPath();
                } catch (Throwable ignored) {
                    canon = f.getAbsolutePath();
                }
                if (seen.contains(canon)) continue;
                seen.add(canon);

                String title = stripExtension(name);
                File parent = f.getParentFile();
                String folder = (parent != null && parent.getName() != null) ? parent.getName() : "USB";
                out.add(new Track(canon, title, folder));
                if (out.size() >= 1000) return;
            }
        }
    }

    private static boolean isAudioFile(String name) {
        String low = name.toLowerCase(Locale.US);
        for (int i = 0; i < AUDIO_EXTS.length; i++) {
            if (low.endsWith(AUDIO_EXTS[i])) {
                return true;
            }
        }
        return false;
    }

    private static String stripExtension(String name) {
        int dot = name.lastIndexOf('.');
        return (dot > 0) ? name.substring(0, dot) : name;
    }

    public boolean playIndex(int index) {
        return playIndexAtPosition(index, 0);
    }

    public boolean playIndexAtPosition(int index, int seekMs) {
        if (released || tracks.isEmpty()) return false;
        if (index < 0 || index >= tracks.size()) index = 0;
        Track t = tracks.get(index);
        currentIndex = index;
        Prefs.setUsbLastPath(appCtx, t.path);
        Prefs.setUsbLastPosMs(appCtx, Math.max(0, seekMs));

        try {
            if (audioManager != null) {
                audioManager.requestAudioFocus(
                        focusListener, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN);
            }
            if (player == null) {
                player = new MediaPlayer();
                player.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                    @Override
                    public void onCompletion(MediaPlayer mp) {
                        Prefs.setUsbLastPosMs(appCtx, 0);
                        next();
                    }
                });
                player.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                    @Override
                    public boolean onError(MediaPlayer mp, int what, int extra) {
                        playing = false;
                        ui.removeCallbacks(savePosRunnable);
                        notifyPlayback();
                        return true;
                    }
                });
            } else {
                player.reset();
            }

            player.setAudioStreamType(AudioManager.STREAM_MUSIC);
            player.setDataSource(t.path);
            player.prepare();
            int dur = player.getDuration();
            if (seekMs > 2000 && dur > 4000 && seekMs < dur - 2000) {
                player.seekTo(seekMs);
            }
            player.start();
            playing = true;
            ui.removeCallbacks(savePosRunnable);
            ui.postDelayed(savePosRunnable, 5000L);
            notifyPlayback();
            return true;
        } catch (Throwable ignored) {
            playing = false;
            ui.removeCallbacks(savePosRunnable);
            notifyPlayback();
            return false;
        }
    }

    public boolean autoResumeSavedTrack() {
        String lastPath = Prefs.getUsbLastPath(appCtx);
        if (lastPath.isEmpty() || allTracks.isEmpty()) return false;
        int matchIdx = -1;
        for (int i = 0; i < tracks.size(); i++) {
            if (lastPath.equals(tracks.get(i).path)) {
                matchIdx = i;
                break;
            }
        }
        if (matchIdx < 0 && !selectedFolder.isEmpty()) {
            selectedFolder = "";
            applyFolderFilter(lastPath);
            matchIdx = currentIndex;
        }
        if (matchIdx < 0) return false;
        return playIndexAtPosition(matchIdx, Prefs.getUsbLastPosMs(appCtx));
    }

    public void saveCurrentPosition() {
        if (player == null || currentIndex < 0 || currentIndex >= tracks.size()) return;
        try {
            int pos = player.getCurrentPosition();
            if (pos >= 0) {
                Prefs.setUsbLastPosMs(appCtx, pos);
            }
        } catch (Throwable ignored) {
        }
    }

    public boolean playAll() {
        if (tracks.isEmpty()) return false;
        int startIdx = shuffle ? random.nextInt(tracks.size())
                : (currentIndex >= 0 && currentIndex < tracks.size() ? currentIndex : 0);
        return playIndex(startIdx);
    }

    public void togglePlayPause() {
        if (released) return;
        if (player != null) {
            try {
                if (player.isPlaying()) {
                    saveCurrentPosition();
                    player.pause();
                    playing = false;
                    ui.removeCallbacks(savePosRunnable);
                    notifyPlayback();
                    return;
                } else {
                    if (audioManager != null) {
                        audioManager.requestAudioFocus(
                                focusListener, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN);
                    }
                    player.start();
                    playing = true;
                    ui.removeCallbacks(savePosRunnable);
                    ui.postDelayed(savePosRunnable, 5000L);
                    notifyPlayback();
                    return;
                }
            } catch (Throwable ignored) {
            }
        }
        playAll();
    }

    public void pause() {
        saveCurrentPosition();
        ui.removeCallbacks(savePosRunnable);
        if (player != null) {
            try {
                if (player.isPlaying()) {
                    player.pause();
                }
            } catch (Throwable ignored) {
            }
        }
        if (playing) {
            playing = false;
            notifyPlayback();
        }
    }

    public void next() {
        if (tracks.isEmpty()) return;
        saveCurrentPosition();
        int nextIdx;
        if (shuffle && tracks.size() > 1) {
            nextIdx = random.nextInt(tracks.size());
            if (nextIdx == currentIndex) {
                nextIdx = (nextIdx + 1) % tracks.size();
            }
        } else {
            nextIdx = (currentIndex + 1) % tracks.size();
        }
        playIndexAtPosition(nextIdx, 0);
    }

    public void prev() {
        if (tracks.isEmpty()) return;
        saveCurrentPosition();
        int prevIdx = (currentIndex <= 0) ? (tracks.size() - 1) : (currentIndex - 1);
        playIndexAtPosition(prevIdx, 0);
    }

    public void release() {
        saveCurrentPosition();
        released = true;
        playing = false;
        ui.removeCallbacksAndMessages(null);
        if (audioManager != null) {
            try {
                audioManager.abandonAudioFocus(focusListener);
            } catch (Throwable ignored) {
            }
        }
        if (player != null) {
            try {
                player.release();
            } catch (Throwable ignored) {
            }
            player = null;
        }
    }

    private void notifyPlayback() {
        if (released || listener == null) return;
        ui.post(new Runnable() {
            @Override
            public void run() {
                if (!released && listener != null) {
                    listener.onPlaybackChanged();
                }
            }
        });
    }
}
