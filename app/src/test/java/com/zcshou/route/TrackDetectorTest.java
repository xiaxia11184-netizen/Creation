package com.zcshou.route;

import org.junit.Test;
import java.util.Arrays;
import java.util.Random;
import static org.junit.Assert.*;

public class TrackDetectorTest {
    private int[] track(double angle, boolean solid, boolean broken) {
        int[] pixels = new int[500 * 500];
        Arrays.fill(pixels, 0xff52734a);
        Random random = new Random(42);
        for (int y = 0; y < 500; y++) for (int x = 0; x < 500; x++) {
            double dx = x - 250, dy = y - 250;
            double u = dx * Math.cos(angle) + dy * Math.sin(angle);
            double v = -dx * Math.sin(angle) + dy * Math.cos(angle);
            double r = Math.hypot(Math.max(0, Math.abs(u) - 80), v);
            if (r <= 65 && (solid || r >= 45) && (!broken || u < 90)) {
                int shade = random.nextInt(25);
                pixels[y * 500 + x] = (0xff << 24) | ((145 + shade) << 16) | ((75 + shade) << 8) | (65 + shade);
            }
        }
        return pixels;
    }
    @Test public void detectsLocationDirectionAndMiddleLaneOnRotatedTracks() {
        for (double angle : new double[]{0, 0.35, 0.9, 1.45, 2.2}) {
            TrackDetector.Result result = TrackDetector.detect(track(angle, false, false), 500, 500);
            assertEquals(250, result.centerX, 2);
            assertEquals(250, result.centerY, 2);
            assertTrue(Math.abs(Math.cos(result.angleRadians - angle)) > 0.995);
            assertEquals(80, result.straightHalfLength, 3);
            assertEquals(55, result.radius, 3);
            assertTrue(result.confidence >= 0.85);
        }
    }
    @Test public void generatesClosedPreviewWithExpectedPerimeter() {
        TrackDetector.Result result = TrackDetector.detect(track(0.65, false, false), 500, 500);
        assertSame(result.path.get(0), result.path.get(result.path.size() - 1));
        double length = 0;
        for (int i = 1; i < result.path.size(); i++) length += Math.hypot(
                result.path.get(i).x - result.path.get(i - 1).x, result.path.get(i).y - result.path.get(i - 1).y);
        assertEquals(4 * 80 + 2 * Math.PI * 55, length, 15);
    }
    @Test public void rejectsSolidRedRoofsAndIncompleteTracks() {
        assertThrows(IllegalArgumentException.class, () -> TrackDetector.detect(track(0.4, true, false), 500, 500));
        assertThrows(IllegalArgumentException.class, () -> TrackDetector.detect(track(0.4, false, true), 500, 500));
    }
    @Test public void doesNotInventARouteForBlankOrInvalidImages() {
        int[] blank = new int[500 * 500]; Arrays.fill(blank, 0xff667755);
        assertThrows(IllegalArgumentException.class, () -> TrackDetector.detect(blank, 500, 500));
        assertThrows(IllegalArgumentException.class, () -> TrackDetector.detect(new int[100], 500, 500));
    }
}
