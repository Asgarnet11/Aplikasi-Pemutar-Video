package com.an.music.util;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class LrcParser {
    private static final Pattern LINE_PATTERN = Pattern.compile("\\[(\\d{1,2}):(\\d{2})(?:[.:](\\d{1,3}))?\\](.*)");

    public static class LrcLine {
        public final int timeMs;
        public final String text;

        public LrcLine(int timeMs, String text) {
            this.timeMs = timeMs;
            this.text = text != null ? text : "";
        }
    }

    private LrcParser() {}

    public static List<LrcLine> parse(String rawLrc) {
        List<LrcLine> lines = new ArrayList<>();
        if (rawLrc == null || rawLrc.trim().isEmpty()) {
            return lines;
        }
        String[] split = rawLrc.split("\\r?\\n");
        for (String raw : split) {
            Matcher m = LINE_PATTERN.matcher(raw.trim());
            if (m.matches()) {
                int min = Integer.parseInt(m.group(1));
                int sec = Integer.parseInt(m.group(2));
                String frac = m.group(3);
                int ms = 0;
                if (frac != null) {
                    if (frac.length() == 1) ms = Integer.parseInt(frac) * 100;
                    else if (frac.length() == 2) ms = Integer.parseInt(frac) * 10;
                    else ms = Integer.parseInt(frac.substring(0, 3));
                }
                String text = m.group(4).trim();
                if (!text.isEmpty()) {
                    lines.add(new LrcLine(min * 60000 + sec * 1000 + ms, text));
                }
            }
        }
        Collections.sort(lines, new Comparator<LrcLine>() {
            @Override
            public int compare(LrcLine a, LrcLine b) {
                return Integer.compare(a.timeMs, b.timeMs);
            }
        });
        return lines;
    }

    public static int findActiveIndex(List<LrcLine> lines, int positionMs) {
        if (lines == null || lines.isEmpty()) return -1;
        int active = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).timeMs <= positionMs + 150) {
                active = i;
            } else {
                break;
            }
        }
        return active;
    }
}
