import com.an.music.model.Track;
import com.an.music.playback.QueueManager;
import com.an.music.util.TimeUtils;
import com.an.music.util.UrlValidator;

import java.util.Arrays;
import java.util.List;
import java.util.Random;

public class RunUnitTests {
    public static void main(String[] args) {
        testTrackHasVideo();
        testTimeUtils();
        testUrlValidator();
        testQueueNextPrevAndRepeat();
        testQueueShuffleAndRestore();
        testQueuePlayNextAddRemove();
        System.out.println("ALL UNIT TESTS PASSED");
    }

    private static Track makeTrack(long id, String title, String audio, String video) {
        return new Track(id, title, "Artist " + id, "Album", audio, video, null, Track.SOURCE_BUNDLED, 60000, 0xFF3D2B56);
    }

    private static void check(boolean cond, String msg) {
        if (!cond) throw new AssertionError("FAILED: " + msg);
    }

    private static void testTrackHasVideo() {
        Track audioOnly = makeTrack(1, "A", "a.mp3", null);
        Track blankVideo = makeTrack(2, "B", "b.mp3", "   ");
        Track sameMedia = makeTrack(3, "C", "c.mp4", "c.mp4");
        Track diffMedia = makeTrack(4, "D", "d.mp3", "d.mp4");

        check(!audioOnly.hasVideo(), "null video should be false");
        check(!blankVideo.hasVideo(), "blank video should be false");
        check(sameMedia.hasVideo() && sameMedia.isSameAudioAndVideo(), "same media check");
        check(diffMedia.hasVideo() && !diffMedia.isSameAudioAndVideo(), "diff media check");
    }

    private static void testTimeUtils() {
        check("00:00".equals(TimeUtils.format(-100)), "negative millis");
        check("00:00".equals(TimeUtils.format(0)), "zero millis");
        check("01:24".equals(TimeUtils.format(84000)), "84s");
        check("62:03".equals(TimeUtils.format(3723000)), "62m3s");
    }

    private static void testUrlValidator() {
        check(UrlValidator.isValidStreamUrl("https://www.soundhelix.com/examples/mp3/SoundHelix-Song-1.mp3"), "valid https");
        check(UrlValidator.isValidStreamUrl("http://example.org/a.mp4"), "valid http");
        check(!UrlValidator.isValidStreamUrl(""), "empty");
        check(!UrlValidator.isValidStreamUrl("ftp://example.org/a.mp3"), "ftp rejected");
        check(!UrlValidator.isValidStreamUrl("javascript:alert(1)"), "js rejected");
        check(!UrlValidator.isValidStreamUrl("https://"), "missing host");
    }

    private static void testQueueNextPrevAndRepeat() {
        List<Track> list = Arrays.asList(
                makeTrack(1, "One", "1.mp3", null),
                makeTrack(2, "Two", "2.mp3", null),
                makeTrack(3, "Three", "3.mp3", null)
        );
        QueueManager q = new QueueManager(new Random(42));
        q.setQueue(list, 0);
        check(q.getCurrentTrack().id == 1, "start idx 0");
        check(q.previous().id == 3, "prev wraps to last");
        check(q.next(false).id == 1, "next wraps to first");

        q.setRepeatMode(QueueManager.REPEAT_ONE);
        check(q.next(true).id == 1, "repeat one stays on completion");
        check(q.next(false).id == 2, "manual next advances even in repeat one");

        q.setRepeatMode(QueueManager.REPEAT_OFF);
        q.moveToIndex(2);
        check(q.next(true) == null, "repeat off stops at end on completion");
        check(q.next(false).id == 1, "manual next wraps even in repeat off");
    }

    private static void testQueueShuffleAndRestore() {
        List<Track> list = Arrays.asList(
                makeTrack(1, "One", "1.mp3", null),
                makeTrack(2, "Two", "2.mp3", null),
                makeTrack(3, "Three", "3.mp3", null),
                makeTrack(4, "Four", "4.mp3", null),
                makeTrack(5, "Five", "5.mp3", null)
        );
        QueueManager q = new QueueManager(new Random(7));
        q.setQueue(list, 2);
        check(q.getCurrentTrack().id == 3, "selected track is 3");
        q.setShuffleEnabled(true);
        check(q.getCurrentIndex() == 0 && q.getCurrentTrack().id == 3, "current stays at head when shuffled");
        check(q.size() == 5, "all items retained when shuffled");
        q.setShuffleEnabled(false);
        check(q.getCurrentTrack().id == 3 && q.getCurrentIndex() == 2, "restores original index when unshuffled");
    }

    private static void testQueuePlayNextAddRemove() {
        QueueManager q = new QueueManager(new Random(1));
        q.setQueue(Arrays.asList(
                makeTrack(1, "One", "1.mp3", null),
                makeTrack(2, "Two", "2.mp3", null)
        ), 0);
        q.playNext(makeTrack(9, "Nine", "9.mp3", null));
        check(q.getQueue().get(1).id == 9, "playNext inserted after current");
        q.addToQueue(makeTrack(10, "Ten", "10.mp3", null));
        check(q.getQueue().get(3).id == 10, "addToQueue appends");
        q.moveToIndex(2); // track 2
        q.removeAt(0); // remove track 1 before current
        check(q.getCurrentTrack().id == 2 && q.getCurrentIndex() == 1, "index shifts when removing before current");
    }
}
