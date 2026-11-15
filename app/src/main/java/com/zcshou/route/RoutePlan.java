package com.zcshou.route;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.List;

/** A saved WGS84 route. Repeating a route is only allowed when its endpoints meet. */
public final class RoutePlan {
    public enum Source { POINTS, FREEHAND, TRACK }
    public static final int MAX_POINTS = 5000;
    public static final int MAX_LAPS = 100;
    public final List<RoutePoint> points;
    public final Source source;
    public final String name;
    public final int laps;
    public final double lengthMeters;

    public RoutePlan(List<RoutePoint> points, Source source, String name, int laps) {
        if (points == null || points.size() < 2 || points.size() > MAX_POINTS || source == null
                || name == null || name.length() > 200 || laps < 1 || laps > MAX_LAPS) {
            throw new IllegalArgumentException("路线需要 2～5000 个点，圈数为 1～100");
        }
        List<RoutePoint> copy = new ArrayList<>(points);
        double length = 0;
        for (int i = 0; i < copy.size(); i++) {
            if (copy.get(i) == null) throw new IllegalArgumentException("路线包含空坐标");
            if (i > 0) length += copy.get(i - 1).distanceTo(copy.get(i));
        }
        if (length < 1) throw new IllegalArgumentException("路线长度至少为 1 米");
        if (laps > 1 && copy.get(0).distanceTo(copy.get(copy.size() - 1)) > 0.01) {
            throw new IllegalArgumentException("多圈路线必须闭合");
        }
        if ((long) (copy.size() - 1) * laps + 1 > 100_000) {
            throw new IllegalArgumentException("路线点数过多，请减少圈数");
        }
        this.points = Collections.unmodifiableList(copy);
        this.source = source;
        this.name = name;
        this.laps = laps;
        this.lengthMeters = length;
    }

    public List<RoutePoint> playbackPoints() {
        List<RoutePoint> result = new ArrayList<>((points.size() - 1) * laps + 1);
        result.addAll(points);
        for (int lap = 1; lap < laps; lap++) result.addAll(points.subList(1, points.size()));
        return result;
    }

    public String encode() {
        StringBuilder data = new StringBuilder("GOGOGO_ROUTE_1\n").append(source.name()).append('\n')
                .append(Base64.getEncoder().encodeToString(name.getBytes(StandardCharsets.UTF_8)))
                .append('\n').append(laps).append('\n');
        for (RoutePoint point : points) data.append(point.latitude).append(',').append(point.longitude)
                .append(',').append(point.altitude).append('\n');
        return data.toString();
    }

    public static RoutePlan decode(String data) {
        if (data == null || data.length() > 1_000_000) throw new IllegalArgumentException("无效的路线数据");
        String[] lines = data.split("\n");
        if (lines.length < 6 || lines.length > MAX_POINTS + 4 || !"GOGOGO_ROUTE_1".equals(lines[0])) {
            throw new IllegalArgumentException("无效的路线格式");
        }
        List<RoutePoint> points = new ArrayList<>();
        for (int i = 4; i < lines.length; i++) {
            String[] fields = lines[i].split(",");
            if (fields.length != 3) throw new IllegalArgumentException("无效的路线坐标");
            points.add(new RoutePoint(Double.parseDouble(fields[0]), Double.parseDouble(fields[1]),
                    Double.parseDouble(fields[2])));
        }
        return new RoutePlan(points, Source.valueOf(lines[1]),
                new String(Base64.getDecoder().decode(lines[2]), StandardCharsets.UTF_8), Integer.parseInt(lines[3]));
    }
}
