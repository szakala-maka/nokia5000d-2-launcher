package org.retro.nokia;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;

/** Private, bounded retention for unsupported M-Notification.ind PDUs, outside device backup. */
final class SmsNotices {
    private static final int LIMIT = 32;
    private static long last;

    static boolean isNotice(byte[] pdu) {
        // X-Mms-Message-Type is the first mandatory header. Ignore delivery and read reports.
        return pdu != null && pdu.length > 2 && pdu[0] == (byte) 0x8c && pdu[1] == (byte) 0x82;
    }

    // Serialized on SmsDelivery.INCOMING. The filename contains only local metadata.
    static void save(Path root, int subscription, byte[] pdu) throws IOException {
        if (!isNotice(pdu) || pdu.length > 65536) throw new IOException("Invalid MMS notice");
        Path dir = Files.createDirectories(root.resolve("mms-notices"));
        Path incomplete = dir.resolve("incoming.tmp");
        Files.write(incomplete, pdu);
        last = Math.max(last + 1, System.currentTimeMillis());
        Path target = dir.resolve(last + "_" + subscription + ".pdu");
        Files.move(incomplete, target, StandardCopyOption.ATOMIC_MOVE);
        String[] files = dir.toFile().list((parent, name) -> name.endsWith(".pdu"));
        if (files == null) throw new IOException("Cannot list notices");
        Arrays.sort(files);
        for (int i = 0; i < files.length - LIMIT; i++) Files.deleteIfExists(dir.resolve(files[i]));
    }
}
