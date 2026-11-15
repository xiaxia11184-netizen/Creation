package com.zcshou.route;

import java.util.ArrayList;
import java.util.List;

/** Deterministic, Android-independent route playback. Confine calls to the owning thread. */
public final class RoutePlayer {
    public enum State { IDLE, RUNNING, PAUSED, COMPLETED, STOPPED }

    public static final class Snapshot {
        public final State state;
        public final RoutePoint position;
        public final double speedMetersPerSecond;
        public final double bearingDegrees;
        public final double traveledMeters;
        public final double totalMeters;
        public final int segmentIndex;

        private Snapshot(State state, RoutePoint position, double speed, double bearing,
                         double traveled, double total, int segmentIndex) {
            this.state = state;
            this.position = position;
            this.speedMetersPerSecond = speed;
            this.bearingDegrees = bearing;
            this.traveledMeters = traveled;
            this.totalMeters = total;
            this.segmentIndex = segmentIndex;
        }
    }

    private List<RoutePoint> points;
    private State state = State.IDLE;
    private RoutePoint position;
    private double speed;
    private double bearing;
    private double traveled;
    private double total;
    private int segment;
    private double segmentTraveled;

    /** Starts at the first point; callers decide how to join the current position to a route. */
    public void start(List<RoutePoint> route, double metersPerSecond) {
        if (route == null || route.size() < 2 || !Double.isFinite(metersPerSecond)
                || metersPerSecond <= 0) {
            throw new IllegalArgumentException("A route needs at least two points and a positive speed");
        }
        // Validate a defensive copy before changing a previously running route.
        List<RoutePoint> copy = new ArrayList<>(route);
        double distance = 0;
        for (int i = 0; i < copy.size(); i++) {
            if (copy.get(i) == null) throw new IllegalArgumentException("Null route point");
            if (i > 0) distance += copy.get(i - 1).distanceTo(copy.get(i));
        }
        if (distance <= 0.000001) throw new IllegalArgumentException("Route has no horizontal length");
        points = copy;
        total = distance;
        speed = metersPerSecond;
        traveled = 0;
        segment = 0;
        segmentTraveled = 0;
        position = points.get(0);
        state = State.RUNNING;
        advance(0); // Skip any repeated starting points and set the initial bearing.
    }

    public void advance(double elapsedSeconds) {
        if (!Double.isFinite(elapsedSeconds) || elapsedSeconds < 0) {
            throw new IllegalArgumentException("Elapsed time must be finite and non-negative");
        }
        if (state != State.RUNNING) return;
        double remaining = Math.min(total - traveled, elapsedSeconds * speed);
        while (segment < points.size() - 1) {
            RoutePoint from = points.get(segment);
            RoutePoint to = points.get(segment + 1);
            double length = from.distanceTo(to);
            double available = length - segmentTraveled;
            if (length > 0.000001) bearing = position.bearingTo(to);
            if (available <= remaining + 0.0000001 || length <= 0.000001) {
                remaining = Math.max(0, remaining - available);
                traveled += available;
                position = to;
                segment++;
                segmentTraveled = 0;
            } else {
                segmentTraveled += remaining;
                traveled += remaining;
                position = from.interpolateTo(to, segmentTraveled / length);
                bearing = position.bearingTo(to);
                return;
            }
        }
        traveled = total;
        state = State.COMPLETED;
    }

    /** Changes speed without resetting position, progress, or playback state. */
    public void setSpeed(double metersPerSecond) {
        if (!Double.isFinite(metersPerSecond) || metersPerSecond <= 0) {
            throw new IllegalArgumentException("Speed must be finite and positive");
        }
        speed = metersPerSecond;
    }

    public void pause() {
        if (state == State.RUNNING) state = State.PAUSED;
    }

    public void resume() {
        if (state == State.PAUSED) state = State.RUNNING;
    }

    public void stop() {
        if (state != State.IDLE) state = State.STOPPED;
    }

    public boolean isActive() {
        return state == State.RUNNING || state == State.PAUSED;
    }

    public Snapshot snapshot() {
        return new Snapshot(state, position, state == State.RUNNING ? speed : 0,
                bearing, traveled, total, segment);
    }
}
