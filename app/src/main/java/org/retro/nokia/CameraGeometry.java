package org.retro.nokia;

/** Camera sizes are in sensor coordinates. The LCD uses portrait coordinates. */
final class CameraGeometry {
    static int rotation(int sensor, int display, boolean front) {
        return (sensor + (front ? display : -display) + 360) % 360;
    }

    static double score(int width, int height, int targetW, int targetH, long limit) {
        long pixels = (long) width * height;
        double distance = Math.abs(Math.log((double) pixels / (targetW * targetH)));
        double mismatch = Math.abs((double) width / height - (double) targetW / targetH);
        return (pixels > limit ? 100 : 0) + mismatch * 10 + distance;
    }

    static float fit(float width, float height, int frameW, int frameH) {
        float scale = Math.min(width / 240, height / 320);
        return Math.min(240 * scale / frameW, height / frameH);
    }
}
