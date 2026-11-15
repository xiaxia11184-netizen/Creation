package com.zcshou.route;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Editing actions are undoable; a freehand stroke is one action, regardless of its sample count. */
public final class RouteDraft {
    private final List<RoutePoint> points = new ArrayList<>();
    private final List<Integer> actions = new ArrayList<>();
    private int strokeStart = -1;

    public List<RoutePoint> points() { return Collections.unmodifiableList(points); }
    public int size() { return points.size(); }
    public void beginStroke() { if (strokeStart < 0) strokeStart = points.size(); }
    public void endStroke() {
        if (strokeStart >= 0 && points.size() > strokeStart) actions.add(strokeStart);
        strokeStart = -1;
    }
    public void cancelStroke() {
        if (strokeStart >= 0) points.subList(strokeStart, points.size()).clear();
        strokeStart = -1;
    }
    public boolean add(RoutePoint point) {
        if (point == null) throw new IllegalArgumentException("坐标为空");
        if (points.size() >= RoutePlan.MAX_POINTS) throw new IllegalArgumentException("最多保留 5000 个轨迹点");
        if (!points.isEmpty() && points.get(points.size() - 1).distanceTo(point) < 0.2) return false;
        if (strokeStart < 0) actions.add(points.size());
        points.add(point);
        return true;
    }
    public void undo() {
        cancelStroke();
        if (!actions.isEmpty()) points.subList(actions.remove(actions.size() - 1), points.size()).clear();
    }
    public void clear() { points.clear(); actions.clear(); strokeStart = -1; }
    public double lengthMeters() {
        double length = 0;
        for (int i = 1; i < points.size(); i++) length += points.get(i - 1).distanceTo(points.get(i));
        return length;
    }
    public double[] coordinates() {
        double[] result = new double[points.size() * 3];
        for (int i = 0; i < points.size(); i++) {
            result[i * 3] = points.get(i).latitude;
            result[i * 3 + 1] = points.get(i).longitude;
            result[i * 3 + 2] = points.get(i).altitude;
        }
        return result;
    }
    public int[] undoStarts() {
        int[] result = new int[actions.size()];
        for (int i = 0; i < result.length; i++) result[i] = actions.get(i);
        return result;
    }
    public void restore(double[] coordinates, int[] starts) {
        clear();
        if (coordinates == null || coordinates.length % 3 != 0 || coordinates.length > RoutePlan.MAX_POINTS * 3) return;
        for (int i = 0; i < coordinates.length; i += 3)
            points.add(new RoutePoint(coordinates[i], coordinates[i + 1], coordinates[i + 2]));
        if (starts != null) for (int start : starts) if (start >= 0 && start < points.size()) actions.add(start);
    }
}
