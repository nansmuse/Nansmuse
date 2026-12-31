package id.nansmuse.affiliate;

import java.io.File;
import java.io.RandomAccessFile;
import java.util.Map;
import java.util.TreeMap;

/** Menyusun file video dari potongan Range yang benar-benar dimuat WebView. */
final class MediaCapture {
    final String key;
    final File file;
    private final TreeMap<Long, Long> intervals = new TreeMap<>();
    private RandomAccessFile raf;
    private long total = -1;
    private long covered = 0;
    String mime = "video/mp4";
    long updatedAt = System.currentTimeMillis();

    MediaCapture(String key, File file) throws Exception {
        this.key = key;
        this.file = file;
        this.raf = new RandomAccessFile(file, "rw");
        this.raf.setLength(0);
    }

    static long[] parseContentRange(String value) {
        // bytes 0-999/5000  atau bytes 0-999/*
        try {
            if (value == null) return null;
            String v = value.trim().toLowerCase();
            if (!v.startsWith("bytes ")) return null;
            v = v.substring(6).trim();
            int dash = v.indexOf('-');
            int slash = v.indexOf('/');
            if (dash <= 0 || slash <= dash) return null;
            long start = Long.parseLong(v.substring(0, dash).trim());
            long end = Long.parseLong(v.substring(dash + 1, slash).trim());
            String t = v.substring(slash + 1).trim();
            long total = t.equals("*") ? -1 : Long.parseLong(t);
            if (start < 0 || end < start) return null;
            return new long[]{start, end, total};
        } catch (Exception e) { return null; }
    }

    synchronized void setTotal(long value) {
        if (value > 0) total = value;
    }

    synchronized long total() { return total; }
    synchronized long covered() { return covered; }

    synchronized int percent() {
        if (total <= 0) return 0;
        return (int) Math.min(100, covered * 100 / total);
    }

    synchronized boolean complete() {
        return total > 20000 && covered >= total && file.length() >= total;
    }

    synchronized void write(long offset, byte[] data, int len) throws Exception {
        if (len <= 0 || offset < 0) return;
        raf.seek(offset);
        raf.write(data, 0, len);
        addInterval(offset, offset + len);
        updatedAt = System.currentTimeMillis();
    }

    private void addInterval(long start, long end) {
        long s = start, e = end;
        Map.Entry<Long, Long> prev = intervals.floorEntry(s);
        if (prev != null && prev.getValue() >= s) {
            s = Math.min(s, prev.getKey());
            e = Math.max(e, prev.getValue());
            intervals.remove(prev.getKey());
        }
        while (true) {
            Map.Entry<Long, Long> next = intervals.ceilingEntry(s);
            if (next == null || next.getKey() > e) break;
            e = Math.max(e, next.getValue());
            intervals.remove(next.getKey());
        }
        intervals.put(s, e);
        covered = 0;
        for (Map.Entry<Long, Long> en : intervals.entrySet()) covered += en.getValue() - en.getKey();
    }

    synchronized void close() {
        try { if (raf != null) raf.close(); } catch (Exception ignored) {}
        raf = null;
    }
}
