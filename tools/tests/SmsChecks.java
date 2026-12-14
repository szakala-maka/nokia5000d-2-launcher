package org.retro.nokia;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

/** Desktop-only checks. Compile with SmsParts.java and SmsNotices.java, no Android runtime or modem. */
public final class SmsChecks {
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError();
    }

    private static void addresses() {
        check(SmsParts.valid("+44123456789", "Hello"));
        check(SmsParts.valid("123", "a".repeat(4000)));
        check(!SmsParts.valid("123", "a".repeat(4001)));
        check(!SmsParts.valid("123", "  \t\n"));
        check(!SmsParts.valid("123", null));
        for (String invalid : new String[]{null, "", "+", "123,456", "123;456", "123?body=x",
                "123BANK", "*123#", "1+2", "123\n", "9".repeat(65)}) {
            check(!SmsParts.valid(invalid, "Test"));
        }
    }

    private static void callbacks() {
        for (int count : new int[]{1, 2, 3, 64, 255}) {
            String state = SmsParts.pending(count);
            check(SmsParts.accept(state, -1, false).equals(state));
            check(SmsParts.accept(state, count, true).equals(state));
            for (int i = count - 1; i >= 0; i--) {
                String failed = SmsParts.accept(state, i, false);
                check(failed.equals(SmsParts.FAILED));
                check(SmsParts.accept(failed, 0, true).equals(SmsParts.FAILED));
                state = SmsParts.accept(state, i, true);
                check(SmsParts.accept(state, i, false).equals(state));
                check(state.equals(SmsParts.SENT) == (i == 0));
            }
        }
    }

    private static void notices(Path scratch) throws IOException {
        check(!SmsNotices.isNotice(null));
        check(!SmsNotices.isNotice(new byte[]{(byte) 0x8c}));
        check(!SmsNotices.isNotice(new byte[]{(byte) 0x8c, (byte) 0x86, 0}));
        byte[] notice = {(byte) 0x8c, (byte) 0x82, 0};
        check(SmsNotices.isNotice(notice));
        Path root = Files.createTempDirectory(Files.createDirectories(scratch), "test-");
        Path dir = root.resolve("mms-notices");
        try {
            for (int i = 0; i < 40; i++) {
                notice[2] = (byte) i;
                SmsNotices.save(root, 1, notice);
            }
            String[] files = dir.toFile().list();
            check(files != null && files.length == 32);
            Arrays.sort(files);
            for (int i = 0; i < files.length; i++) {
                notice[2] = (byte) (i + 8);
                check(Arrays.equals(notice, Files.readAllBytes(dir.resolve(files[i]))));
            }
            try {
                SmsNotices.save(root, 1, Arrays.copyOf(notice, 65537));
                throw new AssertionError("Oversize notice accepted");
            } catch (IOException expected) { }
        } finally {
            if (Files.exists(dir)) {
                for (String file : dir.toFile().list()) Files.delete(dir.resolve(file));
                Files.delete(dir);
            }
            Files.delete(root);
        }
    }

    public static void main(String[] args) throws IOException {
        addresses();
        callbacks();
        notices(Path.of("build", "sms11"));
        System.out.println("SMS address, multipart and MMS notice checks passed");
    }
}
