package com.zcshou.route;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Offline detector for clearly visible red running tracks in a north-up satellite image.
 * It segments the actual image, fits a stadium to a connected annulus and requires closed coverage.
 * A POI coordinate alone is never used to invent track dimensions or direction.
 */
public final class TrackDetector {
    public static final class Pixel {
        public final double x, y;
        Pixel(double x, double y) { this.x = x; this.y = y; }
    }
    public static final class Result {
        public final double centerX, centerY, angleRadians, straightHalfLength, radius, confidence;
        public final List<Pixel> path;
        Result(double x, double y, double angle, double half, double radius, double confidence) {
            centerX = x; centerY = y; angleRadians = angle; straightHalfLength = half;
            this.radius = radius; this.confidence = confidence;
            path = stadium(x, y, angle, half, radius);
        }
    }
    private TrackDetector() { }

    public static Result detect(int[] argb, int width, int height) {
        if (width < 32 || height < 32 || width > 1024 || height > 1024
                || argb == null || argb.length != width * height) {
            throw new IllegalArgumentException("卫星图尺寸无效");
        }
        boolean[] mask = new boolean[argb.length];
        for (int i = 0; i < argb.length; i++) {
            int r = (argb[i] >> 16) & 255, g = (argb[i] >> 8) & 255, b = argb[i] & 255;
            mask[i] = r >= 65 && r > g * 1.12 && r > b * 1.08
                    && r - Math.min(g, b) >= 24;
        }
        // Close small gaps caused by narrow lane markings and image compression.
        mask = erode(dilate(mask, width, height), width, height);
        int[] labels = new int[mask.length];
        int[] queue = new int[mask.length];
        int label = 0;
        Result best = null;
        double bestScore = -1;
        for (int start = 0; start < mask.length; start++) {
            if (!mask[start] || labels[start] != 0) continue;
            label++;
            int count = 1;
            queue[0] = start; labels[start] = label;
            for (int head = 0; head < count; head++) {
                int p = queue[head], x = p % width, y = p / width;
                for (int dy = -1; dy <= 1; dy++) for (int dx = -1; dx <= 1; dx++) {
                    int nx = x + dx, ny = y + dy;
                    if (nx < 0 || nx >= width || ny < 0 || ny >= height) continue;
                    int next = ny * width + nx;
                    if (mask[next] && labels[next] == 0) { labels[next] = label; queue[count++] = next; }
                }
            }
            if (count < 100 || count > mask.length * 0.45) continue;
            Result candidate = fit(queue, count, labels, label, width, height);
            if (candidate == null) continue;
            double distance = Math.hypot((candidate.centerX - width / 2.0) / width,
                    (candidate.centerY - height / 2.0) / height);
            double score = candidate.confidence - distance * 0.15;
            if (score > bestScore) { best = candidate; bestScore = score; }
        }
        if (best == null) throw new IllegalArgumentException("未识别到清晰、完整的红色环形跑道。请把整个操场放在卫星图中央，调整缩放后重试；也可使用取点或手动画线。");
        return best;
    }

    private static Result fit(int[] pixels, int count, int[] labels, int label, int width, int height) {
        double cx = 0, cy = 0;
        for (int i = 0; i < count; i++) { cx += pixels[i] % width; cy += pixels[i] / width; }
        cx /= count; cy /= count;
        double xx = 0, yy = 0, xy = 0;
        for (int i = 0; i < count; i++) {
            double x = pixels[i] % width - cx, y = pixels[i] / width - cy;
            xx += x * x; yy += y * y; xy += x * y;
        }
        double angle = 0.5 * Math.atan2(2 * xy, xx - yy);
        double cos = Math.cos(angle), sin = Math.sin(angle);
        double[] u = new double[count], v = new double[count];
        for (int i = 0; i < count; i++) {
            double x = pixels[i] % width - cx, y = pixels[i] / width - cy;
            u[i] = x * cos + y * sin; v[i] = -x * sin + y * cos;
        }
        Arrays.sort(u); Arrays.sort(v);
        double minU = quantile(u, 0.005), maxU = quantile(u, 0.995);
        double minV = quantile(v, 0.005), maxV = quantile(v, 0.995);
        double du = (minU + maxU) / 2, dv = (minV + maxV) / 2;
        cx += du * cos - dv * sin; cy += du * sin + dv * cos;
        double a = (maxU - minU) / 2, b = (maxV - minV) / 2;
        if (b < 10 || a < 20 || a / b < 1.15 || a / b > 4) return null;
        // A clipped track cannot be reliably reconstructed from this image.
        for (int i = 0; i < count; i++) {
            int x = pixels[i] % width, y = pixels[i] / width;
            if (x < 3 || y < 3 || x >= width - 3 || y >= height - 3) return null;
        }
        double half = a - b;
        double area = Math.PI * b * b + 4 * half * b;
        double fill = count / area;
        if (fill < 0.04 || fill > 0.60) return null;
        double[] distances = new double[count];
        for (int i = 0; i < count; i++) {
            double x = pixels[i] % width - cx, y = pixels[i] / width - cy;
            double along = x * cos + y * sin, across = -x * sin + y * cos;
            distances[i] = Math.hypot(Math.max(0, Math.abs(along) - half), across);
        }
        Arrays.sort(distances);
        double radius = quantile(distances, 0.5);
        double thickness = quantile(distances, 0.9) - quantile(distances, 0.1);
        if (radius < 8 || thickness < 1.5 || thickness > radius * 0.65) return null;
        List<Pixel> path = stadium(cx, cy, angle, half, radius);
        int covered = 0;
        int tolerance = Math.max(2, Math.min(8, (int) Math.ceil(thickness / 3)));
        for (Pixel point : path) {
            boolean found = false;
            for (int dy = -tolerance; dy <= tolerance && !found; dy++)
                for (int dx = -tolerance; dx <= tolerance; dx++) {
                    int x = (int) Math.round(point.x) + dx, y = (int) Math.round(point.y) + dy;
                    if (x >= 0 && x < width && y >= 0 && y < height && labels[y * width + x] == label) {
                        found = true; break;
                    }
                }
            if (found) covered++;
        }
        double coverage = covered / (double) path.size();
        if (coverage < 0.95) return null;
        // Require an empty interior: a roof or solid red sports court is not a running track.
        int inside = 0, redInside = 0;
        for (int i = -3; i <= 3; i++) for (int j = -2; j <= 2; j++) {
            double along = i * half / 4, across = j * radius / 5;
            int x = (int) Math.round(cx + along * cos - across * sin);
            int y = (int) Math.round(cy + along * sin + across * cos);
            if (x >= 0 && x < width && y >= 0 && y < height) {
                inside++; if (labels[y * width + x] == label) redInside++;
            }
        }
        if (redInside > inside * 0.15) return null;
        return new Result(cx, cy, angle, half, radius, coverage);
    }

    private static List<Pixel> stadium(double cx, double cy, double angle, double half, double radius) {
        List<Pixel> path = new ArrayList<>();
        double cos = Math.cos(angle), sin = Math.sin(angle);
        for (int i = 0; i <= 32; i++) {
            double t = -Math.PI / 2 + Math.PI * i / 32;
            add(path, cx, cy, cos, sin, half + radius * Math.cos(t), radius * Math.sin(t));
        }
        for (int i = 1; i <= 16; i++) add(path, cx, cy, cos, sin, half - 2 * half * i / 16, radius);
        for (int i = 1; i <= 32; i++) {
            double t = Math.PI / 2 + Math.PI * i / 32;
            add(path, cx, cy, cos, sin, -half + radius * Math.cos(t), radius * Math.sin(t));
        }
        for (int i = 1; i < 16; i++) add(path, cx, cy, cos, sin, -half + 2 * half * i / 16, -radius);
        path.add(path.get(0));
        return path;
    }
    private static void add(List<Pixel> path, double cx, double cy, double cos, double sin, double u, double v) {
        path.add(new Pixel(cx + u * cos - v * sin, cy + u * sin + v * cos));
    }
    private static double quantile(double[] data, double fraction) {
        return data[(int) Math.round((data.length - 1) * fraction)];
    }
    private static boolean[] dilate(boolean[] mask, int width, int height) {
        boolean[] result = new boolean[mask.length];
        for (int y = 1; y < height - 1; y++) for (int x = 1; x < width - 1; x++) {
            boolean filled = false;
            for (int dy = -1; dy <= 1 && !filled; dy++) for (int dx = -1; dx <= 1; dx++)
                if (mask[(y + dy) * width + x + dx]) { filled = true; break; }
            result[y * width + x] = filled;
        }
        return result;
    }
    private static boolean[] erode(boolean[] mask, int width, int height) {
        boolean[] result = new boolean[mask.length];
        for (int y = 1; y < height - 1; y++) for (int x = 1; x < width - 1; x++) {
            boolean filled = true;
            for (int dy = -1; dy <= 1 && filled; dy++) for (int dx = -1; dx <= 1; dx++)
                if (!mask[(y + dy) * width + x + dx]) { filled = false; break; }
            result[y * width + x] = filled;
        }
        return result;
    }
}
