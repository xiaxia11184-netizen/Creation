package com.zcshou.route;

/** Immutable WGS84 position. Public APIs use latitude, longitude, altitude in that order. */
public final class RoutePoint {
    private static final double EARTH_RADIUS_METERS = 6371008.8;
    public final double latitude;
    public final double longitude;
    public final double altitude;

    public RoutePoint(double latitude, double longitude, double altitude) {
        if (!Double.isFinite(latitude) || latitude < -90 || latitude > 90
                || !Double.isFinite(longitude) || longitude < -180 || longitude > 180
                || !Double.isFinite(altitude)) {
            throw new IllegalArgumentException("Invalid WGS84 coordinate");
        }
        this.latitude = latitude;
        this.longitude = longitude;
        this.altitude = altitude;
    }

    public double distanceTo(RoutePoint other) {
        double lat1 = Math.toRadians(latitude);
        double lat2 = Math.toRadians(other.latitude);
        double dLat = lat2 - lat1;
        double dLon = Math.toRadians(other.longitude - longitude);
        double a = Math.pow(Math.sin(dLat / 2), 2)
                + Math.cos(lat1) * Math.cos(lat2) * Math.pow(Math.sin(dLon / 2), 2);
        return 2 * EARTH_RADIUS_METERS * Math.asin(Math.sqrt(Math.min(1, Math.max(0, a))));
    }

    public double bearingTo(RoutePoint other) {
        double lat1 = Math.toRadians(latitude);
        double lat2 = Math.toRadians(other.latitude);
        double dLon = Math.toRadians(other.longitude - longitude);
        double y = Math.sin(dLon) * Math.cos(lat2);
        double x = Math.cos(lat1) * Math.sin(lat2)
                - Math.sin(lat1) * Math.cos(lat2) * Math.cos(dLon);
        return (Math.toDegrees(Math.atan2(y, x)) + 360) % 360;
    }

    public RoutePoint destination(double bearingDegrees, double meters) {
        double angle = meters / EARTH_RADIUS_METERS;
        double bearing = Math.toRadians(bearingDegrees);
        double lat = Math.toRadians(latitude);
        double lon = Math.toRadians(longitude);
        double nextLat = Math.asin(Math.max(-1, Math.min(1, Math.sin(lat) * Math.cos(angle)
                + Math.cos(lat) * Math.sin(angle) * Math.cos(bearing))));
        double nextLon = lon + Math.atan2(Math.sin(bearing) * Math.sin(angle) * Math.cos(lat),
                Math.cos(angle) - Math.sin(lat) * Math.sin(nextLat));
        return new RoutePoint(Math.toDegrees(nextLat),
                ((Math.toDegrees(nextLon) + 540) % 360) - 180, altitude);
    }

    RoutePoint interpolateTo(RoutePoint other, double fraction) {
        if (fraction <= 0) return this;
        if (fraction >= 1) return other;
        RoutePoint horizontal = destination(bearingTo(other), distanceTo(other) * fraction);
        return new RoutePoint(horizontal.latitude, horizontal.longitude,
                altitude + (other.altitude - altitude) * fraction);
    }
}
