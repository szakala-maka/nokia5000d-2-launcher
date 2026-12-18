package org.retro.nokia;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Locale;

/** Hide partial MPEG-4 files from the recordings list until stop succeeds. */
final class RecorderFile {
    final File target, part;

    RecorderFile(File directory) throws IOException {
        if (!directory.isDirectory() && !directory.mkdirs()) throw new IOException("No recordings folder");
        int index = 0;
        File candidate;
        do {
            candidate = new File(directory, String.format(Locale.ROOT, "Voice%03d.m4a", index++));
        } while (candidate.exists());
        target = candidate;
        part = File.createTempFile(".voice-", ".part", directory);
    }

    void save() throws IOException {
        if (part.length() == 0) throw new IOException("Empty recording");
        Files.move(part.toPath(), target.toPath());
    }
}
