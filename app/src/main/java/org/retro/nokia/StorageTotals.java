package org.retro.nokia;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Locale;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Logical payload sizes, independent of the free space reported by Android. */
final class StorageTotals {
    long free = -1, gallery = -1, messaging = -1, applications = -1, organiser = -1, bookmarks = -1;

    void readFiles(File files, String apk) {
        // Read the APK directory once. Count each packaged file at its original size,
        // including compressed assets, without extracting the suites or their contents.
        long media = 0, suites = 0;
        try (ZipFile zip = new ZipFile(apk)) {
            var entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                String name = entry.getName();
                if (!name.startsWith("assets/")) continue;
                int end = name.indexOf('/', 7);
                if (end < 0) continue;
                switch (name.substring(7, end)) {
                    case "pictures", "themes", "tones" -> media += entry.getSize();
                    case "jme", "icons", "calc", "converter", "opera", "download" -> suites += entry.getSize();
                }
            }
        } catch (IOException ignored) { return; }
        try {
            gallery = media + stored(files, "captures", ".jpg", ".mp4") + stored(files, "recordings", ".m4a");
        } catch (IOException | SecurityException ignored) { }
        try {
            applications = suites + stored(files, "jme", ".rms");
        } catch (IOException | SecurityException ignored) { }
    }

    // Only published files. Do not follow links or include staging files, grants or code cache.
    private static long stored(File files, String folder, String... suffixes) throws IOException {
        Path root = files.toPath().resolve(folder);
        if (Files.notExists(root)) return 0;
        class Counter extends SimpleFileVisitor<Path> {
            long bytes;
            @Override public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                if (!attrs.isRegularFile()) return FileVisitResult.CONTINUE;
                String name = file.getFileName().toString();
                for (String suffix : suffixes) {
                    if (name.endsWith(suffix)) {
                        bytes += attrs.size();
                        break;
                    }
                }
                return FileVisitResult.CONTINUE;
            }
        }
        Counter count = new Counter();
        Files.walkFileTree(root, count);
        return count.bytes;
    }

    void readPreferences(Map<String, ?> prefs) {
        long texts = 0, records = 0;
        bookmarks=0;
        for (var entry : prefs.entrySet()) {
            String key = entry.getKey();
            if (key!=null && (key.equals("bookmarks") || key.startsWith("bookmarks."))) {
                bookmarks+=String.valueOf(entry.getValue()).getBytes(StandardCharsets.UTF_8).length;
                continue;
            }
            boolean message = "comms.drafts".equals(key) || "comms.saved".equals(key);
            if (key == null || (!message && !key.startsWith("org."))) continue;
            String value = String.valueOf(entry.getValue());
            if ("[]".equals(value)) continue;
            int bytes = value.getBytes(StandardCharsets.UTF_8).length;
            if (message) texts += bytes;
            else records += bytes;
        }
        messaging = texts;
        organiser = records;
    }

    static String size(long bytes) {
        if (bytes < 0) return "Unknown";
        // Even a single short saved note should be distinguishable from an empty folder.
        double kb = bytes == 0 ? 0 : Math.max(0.1, bytes / 1024.0);
        if (kb < 1024) return String.format(Locale.ROOT, kb < 100 ? "%.1f kB" : "%.0f kB", kb);
        if (kb < 1024 * 1024) return String.format(Locale.ROOT, "%.1f MB", kb / 1024);
        return String.format(Locale.ROOT, "%.1f GB", kb / (1024 * 1024));
    }
}
