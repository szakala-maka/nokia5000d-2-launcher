package org.retro.nokia;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Arrays;
import javax.imageio.ImageIO;

import static org.retro.nokia.CameraGeometry.*;

/** Plain JDK checks. The system camera and MediaRecorder need a separate device test. */
public final class CameraChecks {
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError();
    }

    private static void geometry() {
        check(rotation(90, 0, false) == 90);
        check(rotation(270, 90, true) == 0);
        check(rotation(90, 270, false) == 180);
        check(fit(240, 320, 480, 640) == 0.5f);
        check(fit(1080, 2400, 720, 1280) == 1.5f);
        check(fit(1920, 1080, 480, 640) == 1080f / 640);
        check(score(640, 480, 640, 480, 2_000_000) == 0);
        check(score(640, 480, 1280, 960, 2_000_000) < score(1280, 720, 1280, 960, 2_000_000));
        check(score(1280, 720, 1920, 1080, 1_000_000) < score(1920, 1080, 1920, 1080, 1_000_000));
    }

    public static void main(String[] args) throws IOException {
        geometry();
        File dir = new File("build/camera12");
        Files.createDirectories(dir.toPath());
        File root = Files.createTempDirectory(dir.toPath(), "check-").toFile();
        File captures = new File(root, "captures");
        CameraFiles files = new CameraFiles(root);
        try {
            File part = files.stage();
            check(part.getParentFile().equals(captures) && part.getName().endsWith(".part"));
            try {
                files.publish(part, true);
                throw new AssertionError("Published empty clip");
            } catch (IOException expected) { check(part.exists()); }
            check(part.delete());

            ByteArrayOutputStream data = new ByteArrayOutputStream();
            check(ImageIO.write(new BufferedImage(4, 3, BufferedImage.TYPE_INT_RGB), "jpg", data));
            byte[] jpeg = data.toByteArray();
            for (byte[] bad : new byte[][]{null, new byte[0], new byte[16], Arrays.copyOf(jpeg, jpeg.length - 2)}) {
                try {
                    files.photo(bad);
                    throw new AssertionError("Accepted invalid image");
                } catch (IOException expected) { check(captures.list().length == 0); }
            }
            files.photo(jpeg);
            files.photo(jpeg);
            check(captures.list().length == 2);
            for (File file : captures.listFiles()) {
                check(file.getName().endsWith(".jpg"));
                check(Arrays.equals(jpeg, Files.readAllBytes(file.toPath())));
                check(ImageIO.read(file).getWidth() == 4);
            }
            System.out.println("Camera geometry and capture file checks passed");
        } finally {
            if (captures.isDirectory()) {
                for (File file : captures.listFiles()) Files.delete(file.toPath());
                Files.delete(captures.toPath());
            }
            Files.delete(root.toPath());
        }
    }
}
