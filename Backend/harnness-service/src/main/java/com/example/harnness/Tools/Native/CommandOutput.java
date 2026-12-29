package com.example.harnness.Tools.Native;

import java.time.Instant;

/** Absolute character positions stay stable as the ring wraps. */
final class CommandOutput {
    private static final int CAPACITY = 256 * 1024;
    private char[] data = new char[0];
    private long end;
    private Instant updated;
    private char pendingHigh;

    synchronized void append(char[] chars, int count) {
        if (data.length == 0) data = new char[CAPACITY];
        // Never publish a cursor in the middle of a UTF-16 pair split across reads.
        if (pendingHigh != 0) data[(int) (end++ % CAPACITY)] = pendingHigh;
        pendingHigh = count > 0 && Character.isHighSurrogate(chars[count - 1]) ? chars[--count] : 0;
        for (int i = 0; i < count; i++) data[(int) (end++ % CAPACITY)] = chars[i];
        updated = Instant.now();
    }

    record Page(
            String stream,
            String content,
            String previousCursor,
            String nextCursor,
            boolean hasMore,
            boolean historyDropped,
            Instant lastOutputAt,
            Instant capturedAt) {}

    synchronized Page page(String stream, String cursor, Integer maxCharacters) {
        int limit = maxCharacters == null ? 4000 : maxCharacters;
        if (limit < 2 || limit > 12000) throw new IllegalArgumentException("INVALID_PAGE_SIZE");
        long first = Math.max(0, end - CAPACITY);
        if (first < end && Character.isLowSurrogate(at(first))) first++;
        boolean backward = cursor == null || cursor.startsWith("before:");
        long position = backward ? end : first;
        if (cursor != null && !cursor.equals("start")) {
            if (!cursor.matches("(before|after):[0-9]{1,18}")) throw new IllegalArgumentException("INVALID_CURSOR");
            position = Long.parseLong(cursor.substring(cursor.indexOf(':') + 1));
            if (position < first) throw new IllegalArgumentException("CURSOR_EXPIRED");
            if (position > end || (position < end && Character.isLowSurrogate(at(position))))
                throw new IllegalArgumentException("INVALID_CURSOR");
        }
        long from = backward ? Math.max(first, position - limit) : position;
        long to = backward ? position : Math.min(end, position + limit);
        if (from < to && Character.isLowSurrogate(at(from))) from++;
        if (to < end && Character.isLowSurrogate(at(to))) to--;
        var content = new StringBuilder();
        for (long i = from; i < to; i++) content.append(at(i));
        return new Page(
                stream,
                content.toString(),
                from > first ? "before:" + from : null,
                "after:" + to,
                backward ? from > first : to < end,
                first > 0,
                updated,
                Instant.now());
    }

    private char at(long position) {
        return data[(int) (position % CAPACITY)];
    }
}
