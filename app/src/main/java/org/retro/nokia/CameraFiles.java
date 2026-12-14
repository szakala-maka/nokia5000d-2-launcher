package org.retro.nokia;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Stage in the same directory so the Gallery sees a capture only after an atomic rename. */
final class CameraFiles {
    private final File folder;

    CameraFiles(File filesDir) {
        folder = new File(filesDir, "captures");
    }

    File stage() throws IOException {
        if (!folder.isDirectory() && !folder.mkdirs()) throw new IOException("No capture directory");
        return File.createTempFile(".capture-", ".part", folder);
    }

    void photo(byte[] jpeg) throws IOException {
        if (jpeg == null || jpeg.length < 4 || jpeg[0] != (byte) 0xff || jpeg[1] != (byte) 0xd8)
            throw new IOException("No JPEG");
        // Some camera HALs append padding after the end-of-image marker.
        int end = jpeg.length - 1;
        while (end > 2 && !(jpeg[end] == (byte) 0xd9 && jpeg[end - 1] == (byte) 0xff)) end--;
        if (end <= 2) throw new IOException("Incomplete JPEG");
        File part = stage();
        try {
            try (FileOutputStream stream = new FileOutputStream(part)) {
                stream.write(jpeg);
                stream.getFD().sync();
            }
            publish(part, false);
        } finally {
            part.delete();
        }
    }

    synchronized void publish(File part, boolean video) throws IOException {
        if (part.length() == 0) throw new IOException("Empty capture");
        String stamp = new SimpleDateFormat("yyyy-MM-dd HH.mm.ss", Locale.ROOT).format(new Date());
        String name = (video ? "Video " : "Image ") + stamp;
        String suffix = video ? ".mp4" : ".jpg";
        File target = new File(folder, name + suffix);
        for (int i = 2; target.exists(); i++)
            target = new File(folder, name + " (" + i + ")" + suffix);
        if (!part.renameTo(target)) throw new IOException("Cannot publish capture");
    }
}
