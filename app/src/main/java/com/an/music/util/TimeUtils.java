package com.an.music.util;

import java.util.Locale;

public final class TimeUtils {
    private TimeUtils() {}

    public static String format(int millis) {
        if (millis <= 0) {
            return "00:00";
        }
        int totalSeconds = millis / 1000;
        int seconds = totalSeconds % 60;
        int minutes = totalSeconds / 60;
        return String.format(Locale.US, "%02d:%02d", minutes, seconds);
    }
}
