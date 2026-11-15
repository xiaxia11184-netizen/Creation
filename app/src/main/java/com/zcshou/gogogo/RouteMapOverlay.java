package com.zcshou.gogogo;

import com.baidu.mapapi.map.BaiduMap;
import com.baidu.mapapi.map.Polyline;
import com.baidu.mapapi.map.PolylineOptions;
import com.baidu.mapapi.map.BitmapDescriptor;
import com.baidu.mapapi.map.BitmapDescriptorFactory;
import com.baidu.mapapi.map.Marker;
import com.baidu.mapapi.map.MarkerOptions;
import com.baidu.mapapi.model.LatLng;
import com.zcshou.route.RoutePlayer;
import com.zcshou.route.RoutePoint;
import java.util.ArrayList;
import java.util.List;

/** The orange and black lines meet at the engine's interpolated current position. */
final class RouteMapOverlay {
    private final BaiduMap map;
    private final android.content.Context context;
    private final List<BitmapDescriptor> markerIcons = new ArrayList<>();
    private Marker startMarker, endMarker;
    private List<RoutePoint> route;
    private List<LatLng> positions;
    private Polyline done, remaining;
    private double lastDistance = -1;
    RouteMapOverlay(android.content.Context context, BaiduMap map) { this.context = context; this.map = map; }
    void clear() {
        if (done != null && !done.isRemoved()) done.remove();
        if (remaining != null && !remaining.isRemoved()) remaining.remove();
        if (startMarker != null && !startMarker.isRemoved()) startMarker.remove();
        if (endMarker != null && !endMarker.isRemoved()) endMarker.remove();
        startMarker = null; endMarker = null;
        for (BitmapDescriptor icon : markerIcons) icon.recycle();
        markerIcons.clear();
        done = null; remaining = null; route = null; lastDistance = -1;
    }
    boolean update(List<RoutePoint> points, int lapSegments, RoutePlayer.Snapshot state) {
        boolean changed = route != points;
        if (changed) {
            clear(); route = points; positions = new ArrayList<>();
            for (RoutePoint point : points) positions.add(RouteEditorActivity.toMap(point));
        }
        if (state.position == null || points.size() < 2) return changed;
        if (startMarker == null || startMarker.isRemoved()) {
            for (BitmapDescriptor icon : markerIcons) icon.recycle();
            markerIcons.clear();
            boolean closed = points.get(0).distanceTo(points.get(points.size() - 1)) < 1;
            startMarker = marker(positions.get(0), closed ? "起 / 终" : "起", 0xff008577);
            endMarker = closed ? null : marker(positions.get(positions.size() - 1), "终", 0xffc03938);
        }
        if (!changed && lastDistance == state.traveledMeters
                && (done == null || !done.isRemoved()) && (remaining == null || !remaining.isRemoved())) return false;
        lastDistance = state.traveledMeters;
        int span = lapSegments > 0 ? lapSegments : points.size() - 1;
        int index = Math.min(state.segmentIndex, points.size() - 1);
        int begin = Math.min(index / span, (points.size() - 2) / span) * span;
        int end = Math.min(begin + span, points.size() - 1);
        LatLng current = RouteEditorActivity.toMap(state.position);
        List<LatLng> walked = new ArrayList<>(positions.subList(begin, index + 1));
        if (index < end) walked.add(current);
        List<LatLng> ahead = new ArrayList<>();
        ahead.add(current);
        if (index < end) ahead.addAll(positions.subList(index + 1, end + 1));
        remaining = draw(remaining, ahead, 0xff000000, 8, 5);
        done = draw(done, walked, 0xffff8a00, 9, 6);
        return changed;
    }
    private Marker marker(LatLng position, String text, int color) {
        android.widget.TextView label = new android.widget.TextView(context);
        float density = context.getResources().getDisplayMetrics().density;
        int padding = (int) (8 * density);
        label.setText(text); label.setTextSize(12); label.setTextColor(android.graphics.Color.WHITE);
        label.setTypeface(null, android.graphics.Typeface.BOLD);
        label.setPadding(padding, padding / 2, padding, padding / 2);
        android.graphics.drawable.GradientDrawable badge = new android.graphics.drawable.GradientDrawable();
        badge.setColor(color); badge.setCornerRadius(10 * density); badge.setStroke((int) density + 1, android.graphics.Color.WHITE);
        label.setBackground(badge);
        BitmapDescriptor icon = BitmapDescriptorFactory.fromView(label);
        markerIcons.add(icon);
        return (Marker) map.addOverlay(new MarkerOptions().position(position).icon(icon).anchor(.5f, 1).zIndex(10));
    }
    private Polyline draw(Polyline line, List<LatLng> points, int color, int width, int z) {
        // Remove consecutive identical vertices to avoid zero-length SDK polylines.
        List<LatLng> unique = new ArrayList<>();
        for (LatLng point : points) if (unique.isEmpty() || !point.equals(unique.get(unique.size() - 1))) unique.add(point);
        if (unique.size() < 2) { if (line != null && !line.isRemoved()) line.remove(); return null; }
        if (line == null || line.isRemoved()) return (Polyline) map.addOverlay(new PolylineOptions()
                .points(unique).color(color).width(width).zIndex(z));
        line.setPoints(unique);
        return line;
    }
}
