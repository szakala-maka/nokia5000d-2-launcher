package org.retro.nokia;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Plain JDK checks with StorageTotals. The fixtures contain no device data. */
public final class MemoryChecks {
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError();
    }

    private static void preferences() {
        StorageTotals totals = new StorageTotals();
        totals.readPreferences(Map.of("comms.drafts", "[]", "comms.saved", "[]", "org.watch.saved", "[]"));
        check(totals.messaging == 0 && totals.organiser == 0 && totals.bookmarks == 0);
        totals.readPreferences(Map.of("bookmarks", "abc", "bookmarks.folders", "\u20ac", "bookmarks.folder.1", "de"));
        check(totals.bookmarks == 8);
        totals.readPreferences(Map.of(
                "comms.drafts", "[\"a\"]", "comms.saved", "[\"\u00e9\"]",
                "org.NOTE", "[1]", "org.TASK", "[2]", "org.day.2026-01-01", "[3]",
                "org.watch.saved", "[4]", "org.alarm.time", 720, "org.timer.note", "\u20ac",
                "comms.speed.2", "123", "media.documents", "[123]"));
        check(totals.messaging == 11 && totals.organiser == 18);
    }

    private static void entry(ZipOutputStream zip, String path, int bytes) throws IOException {
        zip.putNextEntry(new ZipEntry("assets/" + path));
        zip.write(new byte[bytes]);
        zip.closeEntry();
    }

    private static void files(Path root) throws IOException {
        Path apk = root.resolve("base.apk");
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(apk))) {
            entry(zip, "tones/song.aac", 1024);
            entry(zip, "pictures/pic.gif", 50);
            entry(zip, "themes/blue/wall.png", 100);
            entry(zip, "jme/game/suite.jar", 4096);
            entry(zip, "opera/file.png", 100);
            entry(zip, "converter/fonts/font.png", 50);
            entry(zip, "download/file.png", 10);
            entry(zip, "icons/game.png", 5);
            entry(zip, "calc/math.png", 4);
            entry(zip, "art/316.png", 123);
        }
        StorageTotals totals = new StorageTotals();
        totals.readFiles(root.toFile(), apk.toString());
        check(totals.gallery == 1174 && totals.applications == 4265);
        Path captures = Files.createDirectory(root.resolve("captures"));
        Files.write(captures.resolve("image.jpg"), new byte[10]);
        Files.write(captures.resolve("video.mp4"), new byte[20]);
        Files.write(captures.resolve(".capture.part"), new byte[100]);
        Path recordings = Files.createDirectory(root.resolve("recordings"));
        Files.write(recordings.resolve("voice.m4a"), new byte[30]);
        Files.write(recordings.resolve("voice.m4a.part"), new byte[100]);
        Path game = Files.createDirectories(root.resolve("jme/game/rms"));
        Files.write(game.resolve("saved.rms"), new byte[40]);
        Files.write(game.resolve("saved.rms.tmp"), new byte[100]);
        totals.readFiles(root.toFile(), apk.toString());
        check(totals.gallery == 1234 && totals.applications == 4305);
        StorageTotals failed = new StorageTotals();
        failed.readFiles(root.toFile(), root.resolve("missing.apk").toString());
        check(failed.gallery == -1 && failed.applications == -1);
    }

    public static void main(String[] args) throws IOException {
        check(StorageTotals.size(-1).equals("Unknown"));
        check(StorageTotals.size(0).equals("0.0 kB"));
        check(StorageTotals.size(20).equals("0.1 kB"));
        check(StorageTotals.size(2048).equals("2.0 kB"));
        check(StorageTotals.size(442 * 1024).equals("442 kB"));
        check(StorageTotals.size(3_250_000).equals("3.1 MB"));
        check(StorageTotals.size(8L << 30).equals("8.0 GB"));
        preferences();
        Path root = Files.createTempDirectory("memory-checks-");
        try {
            files(root);
        } finally {
            try (var paths = Files.walk(root)) {
                for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) Files.delete(path);
            }
        }
        System.out.println("Phone memory size, preference, packaged asset and local file checks passed");
    }
}
