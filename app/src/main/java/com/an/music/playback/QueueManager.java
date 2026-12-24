package com.an.music.playback;

import com.an.music.model.Track;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

public class QueueManager {
    public static final int REPEAT_OFF = 0;
    public static final int REPEAT_ALL = 1;
    public static final int REPEAT_ONE = 2;

    private final List<Track> originalQueue = new ArrayList<>();
    private final List<Track> activeQueue = new ArrayList<>();
    private int currentIndex = -1;
    private boolean shuffleEnabled = false;
    private int repeatMode = REPEAT_ALL;
    private final Random random;

    public QueueManager() {
        this(new Random());
    }

    public QueueManager(Random random) {
        this.random = random != null ? random : new Random();
    }

    public void setQueue(List<Track> tracks, int startIndex) {
        originalQueue.clear();
        activeQueue.clear();
        if (tracks == null || tracks.isEmpty()) {
            currentIndex = -1;
            return;
        }
        originalQueue.addAll(tracks);
        if (startIndex < 0 || startIndex >= tracks.size()) {
            startIndex = 0;
        }
        Track selected = originalQueue.get(startIndex);
        if (shuffleEnabled) {
            buildShuffledQueue(selected);
            currentIndex = 0;
        } else {
            activeQueue.addAll(originalQueue);
            currentIndex = startIndex;
        }
    }

    private void buildShuffledQueue(Track current) {
        activeQueue.clear();
        List<Track> rest = new ArrayList<>();
        boolean skippedOne = false;
        for (Track t : originalQueue) {
            if (!skippedOne && current != null && t.id == current.id) {
                skippedOne = true;
                continue;
            }
            rest.add(t);
        }
        Collections.shuffle(rest, random);
        if (current != null) {
            activeQueue.add(current);
        }
        activeQueue.addAll(rest);
    }

    public Track getCurrentTrack() {
        if (currentIndex < 0 || currentIndex >= activeQueue.size()) {
            return null;
        }
        return activeQueue.get(currentIndex);
    }

    public List<Track> getQueue() {
        return Collections.unmodifiableList(activeQueue);
    }

    public int getCurrentIndex() {
        return currentIndex;
    }

    public int size() {
        return activeQueue.size();
    }

    public boolean isEmpty() {
        return activeQueue.isEmpty();
    }

    public boolean isShuffleEnabled() {
        return shuffleEnabled;
    }

    public int getRepeatMode() {
        return repeatMode;
    }

    public void setRepeatMode(int mode) {
        if (mode == REPEAT_OFF || mode == REPEAT_ALL || mode == REPEAT_ONE) {
            this.repeatMode = mode;
        }
    }

    public int cycleRepeatMode() {
        repeatMode = (repeatMode + 1) % 3;
        return repeatMode;
    }

    public void setShuffleEnabled(boolean enabled) {
        if (this.shuffleEnabled == enabled) {
            return;
        }
        Track current = getCurrentTrack();
        this.shuffleEnabled = enabled;
        if (activeQueue.isEmpty()) {
            return;
        }
        if (enabled) {
            buildShuffledQueue(current);
            currentIndex = 0;
        } else {
            activeQueue.clear();
            activeQueue.addAll(originalQueue);
            currentIndex = findIndexById(activeQueue, current != null ? current.id : -1);
            if (currentIndex < 0 && !activeQueue.isEmpty()) {
                currentIndex = 0;
            }
        }
    }

    public Track moveToIndex(int index) {
        if (index < 0 || index >= activeQueue.size()) {
            return null;
        }
        currentIndex = index;
        return activeQueue.get(currentIndex);
    }

    public Track next(boolean fromCompletion) {
        if (activeQueue.isEmpty()) {
            return null;
        }
        if (fromCompletion && repeatMode == REPEAT_ONE) {
            return activeQueue.get(currentIndex);
        }
        if (currentIndex + 1 < activeQueue.size()) {
            currentIndex++;
            return activeQueue.get(currentIndex);
        }
        if (repeatMode == REPEAT_ALL || !fromCompletion) {
            currentIndex = 0;
            return activeQueue.get(0);
        }
        return null;
    }

    public Track previous() {
        if (activeQueue.isEmpty()) {
            return null;
        }
        currentIndex = (currentIndex - 1 + activeQueue.size()) % activeQueue.size();
        return activeQueue.get(currentIndex);
    }

    public void playNext(Track track) {
        if (track == null) return;
        if (activeQueue.isEmpty()) {
            originalQueue.add(track);
            activeQueue.add(track);
            currentIndex = 0;
            return;
        }
        int insertAt = Math.min(currentIndex + 1, activeQueue.size());
        activeQueue.add(insertAt, track);
        originalQueue.add(track);
    }

    public void addToQueue(Track track) {
        if (track == null) return;
        originalQueue.add(track);
        activeQueue.add(track);
        if (currentIndex < 0) {
            currentIndex = 0;
        }
    }

    public boolean removeAt(int index) {
        if (index < 0 || index >= activeQueue.size()) {
            return false;
        }
        Track removed = activeQueue.remove(index);
        removeFirstById(originalQueue, removed.id);
        if (activeQueue.isEmpty()) {
            currentIndex = -1;
            return true;
        }
        if (index < currentIndex) {
            currentIndex--;
        } else if (currentIndex >= activeQueue.size()) {
            currentIndex = activeQueue.size() - 1;
        }
        return true;
    }

    public boolean moveItem(int fromIndex, int toIndex) {
        if (fromIndex < 0 || fromIndex >= activeQueue.size()
                || toIndex < 0 || toIndex >= activeQueue.size()
                || fromIndex == toIndex) {
            return false;
        }
        Track item = activeQueue.remove(fromIndex);
        activeQueue.add(toIndex, item);
        if (currentIndex == fromIndex) {
            currentIndex = toIndex;
        } else if (fromIndex < currentIndex && toIndex >= currentIndex) {
            currentIndex--;
        } else if (fromIndex > currentIndex && toIndex <= currentIndex) {
            currentIndex++;
        }
        if (!shuffleEnabled) {
            originalQueue.clear();
            originalQueue.addAll(activeQueue);
        }
        return true;
    }

    public void updateTrackMeta(Track updated) {
        if (updated == null) return;
        for (int i = 0; i < activeQueue.size(); i++) {
            if (activeQueue.get(i).id == updated.id) {
                activeQueue.set(i, updated);
            }
        }
        for (int i = 0; i < originalQueue.size(); i++) {
            if (originalQueue.get(i).id == updated.id) {
                originalQueue.set(i, updated);
            }
        }
    }

    private int findIndexById(List<Track> list, long id) {
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).id == id) {
                return i;
            }
        }
        return -1;
    }

    private void removeFirstById(List<Track> list, long id) {
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).id == id) {
                list.remove(i);
                return;
            }
        }
    }
}
