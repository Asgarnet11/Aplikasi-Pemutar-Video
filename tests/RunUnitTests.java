import com.an.music.model.Track;
import com.an.music.playback.QueueManager;
import com.an.music.util.LrcParser;
import com.an.music.util.LyricsQueryCleaner;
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
        testQueueMoveItem();
        testLrcParser();
        testLyricsQueryCleaner();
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

    private static void testQueueMoveItem() {
        QueueManager q = new QueueManager(new Random(3));
        q.setQueue(Arrays.asList(
                makeTrack(1, "One", "1.mp3", null),
                makeTrack(2, "Two", "2.mp3", null),
                makeTrack(3, "Three", "3.mp3", null),
                makeTrack(4, "Four", "4.mp3", null)
        ), 1); // current = track 2
        check(q.moveItem(3, 0), "move 3->0 ok");
        check(q.getQueue().get(0).id == 4, "track 4 moved to top");
        check(q.getCurrentTrack().id == 2 && q.getCurrentIndex() == 2, "current pointer shifted right");
        check(q.moveItem(2, 1), "move current 2->1 ok");
        check(q.getCurrentTrack().id == 2 && q.getCurrentIndex() == 1, "current followed itself");
        check(!q.moveItem(-1, 2) && !q.moveItem(1, 1), "invalid moves rejected");
    }

    private static void testLrcParser() {
        String sample = "[00:13.97] Di setiap masa\n[00:21.25] Menua bersama\n[00:28.5] Senja membiru\n";
        List<LrcParser.LrcLine> lines = LrcParser.parse(sample);
        check(lines.size() == 3, "parsed 3 lines");
        check(lines.get(0).timeMs == 13970, "parsed 13.97s");
        check(lines.get(2).timeMs == 28500, "parsed 28.5s");
        check(LrcParser.findActiveIndex(lines, 5000) == -1, "before first line");
        check(LrcParser.findActiveIndex(lines, 14000) == 0, "first line active");
        check(LrcParser.findActiveIndex(lines, 25000) == 1, "second line active");
        check(LrcParser.findActiveIndex(lines, 40000) == 2, "last line active");
    }

    private static void testLyricsQueryCleaner() {
        LyricsQueryCleaner.ParsedQuery q1 = LyricsQueryCleaner.parse(
                "@Dikri_Bn", "For Revenge - Serana (Official Video)");
        check("For Revenge".equals(q1.artist), "q1 artist: " + q1.artist);
        check("Serana".equals(q1.title), "q1 title: " + q1.title);

        LyricsQueryCleaner.ParsedQuery q2 = LyricsQueryCleaner.parse(
                "Ezha", "For Revenge X Stereo Wall - Jakarta Hari Ini (Official Music Video)");
        check("For Revenge".equals(q2.artist), "q2 artist: " + q2.artist);
        check("Jakarta Hari Ini".equals(q2.title), "q2 title: " + q2.title);

        LyricsQueryCleaner.ParsedQuery q3 = LyricsQueryCleaner.parse(
                "Rhukka", "Avenged Sevenfold - Shepherd of Fire (Instrumental) (128kbit_AAC)");
        check(q3.likelyInstrumental, "q3 instrumental");
        check("Avenged Sevenfold".equals(q3.artist), "q3 artist: " + q3.artist);
        check("Shepherd of Fire".equals(q3.title), "q3 title: " + q3.title);

        LyricsQueryCleaner.ParsedQuery q4 = LyricsQueryCleaner.parse(
                "Draco Malzer", "Avenged_sevenfold_Warmness_on_the_soul_LYRICS(128k)");
        check(q4.title.toLowerCase().contains("warmness on the soul"), "q4 title: " + q4.title);

        LyricsQueryCleaner.ParsedQuery q5 = LyricsQueryCleaner.parse(
                "buyung", "X2Download.com - For Revenge Feat. Fiersa Besari - Ada Selamanya");
        check("For Revenge".equals(q5.artist), "q5 artist: " + q5.artist);
        check("Ada Selamanya".equals(q5.title), "q5 title: " + q5.title);

        LyricsQueryCleaner.ParsedQuery q6 = LyricsQueryCleaner.parse(
                "WERWER", "Dewa-19-Selalu-Terdepan-yamaha ebjKG3Tpkxk");
        check(q6.title.equals("Dewa 19 Selalu Terdepan yamaha"), "q6 title: " + q6.title);

        LyricsQueryCleaner.ParsedQuery q7 = LyricsQueryCleaner.parse(
                "BONNIE X CLYDE", "Justin Bieber - One Less Lonely Girl (BONNIE X CLYDE Remix)");
        check("Justin Bieber".equals(q7.artist), "q7 artist: " + q7.artist);
        check("One Less Lonely Girl".equals(q7.title), "q7 title: " + q7.title);
    }
}
