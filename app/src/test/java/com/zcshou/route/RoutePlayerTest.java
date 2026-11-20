package com.zcshou.route;

import org.junit.Test;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import static org.junit.Assert.*;

public class RoutePlayerTest {
    private final RoutePoint origin = new RoutePoint(30, 120, 50);

    @Test public void variedPaceStartsSlowPreservesRhythmOnPauseAndFinishesAtEndpoint() {
        RoutePoint end = origin.destination(90, 100);
        RoutePlayer player = new RoutePlayer();
        player.start(Arrays.asList(origin, end), 2.5, true);
        double startingSpeed = player.snapshot().speedMetersPerSecond;
        player.advance(4);
        RoutePlayer.Snapshot cruising = player.snapshot();
        assertTrue(cruising.speedMetersPerSecond > startingSpeed);
        player.advance(3);
        RoutePlayer.Snapshot beforePause = player.snapshot();
        assertTrue(Math.abs(beforePause.speedMetersPerSecond - cruising.speedMetersPerSecond) > 0.01);
        player.pause();
        player.advance(30);
        assertEquals(beforePause.traveledMeters, player.snapshot().traveledMeters, 0);
        assertEquals(0, player.snapshot().speedMetersPerSecond, 0);
        player.resume();
        assertEquals(beforePause.speedMetersPerSecond, player.snapshot().speedMetersPerSecond, 0);
        for (int i = 0; i < 1000 && player.snapshot().traveledMeters < 98; i++) {
            player.advance(0.1);
        }
        assertEquals(RoutePlayer.State.RUNNING, player.snapshot().state);
        assertTrue(player.snapshot().speedMetersPerSecond < cruising.speedMetersPerSecond);
        player.advance(10);
        assertEquals(RoutePlayer.State.COMPLETED, player.snapshot().state);
        assertEquals(0, end.distanceTo(player.snapshot().position), 0);
        assertEquals(0, player.snapshot().speedMetersPerSecond, 0);
    }

    @Test public void mapSegmentMatchesInterpolatedPositionAfterTurningAndCompletion() {
        RoutePlayer player = new RoutePlayer();
        RoutePoint corner = origin.destination(90, 10);
        player.start(Arrays.asList(origin, corner, corner.destination(0, 10)), 10);
        player.advance(1.5);
        assertEquals(1, player.snapshot().segmentIndex);
        assertEquals(5, corner.distanceTo(player.snapshot().position), 0.001);
        player.advance(1);
        assertEquals(2, player.snapshot().segmentIndex);
        assertEquals(RoutePlayer.State.COMPLETED, player.snapshot().state);
    }

    @Test public void mapProgressStaysAtPausePointWhenSpeedChanges() {
        RoutePlayer player = straight(100, 2);
        player.advance(5); player.pause();
        RoutePoint pausePoint = player.snapshot().position;
        player.setSpeed(10); player.advance(20);
        assertEquals(0, player.snapshot().segmentIndex);
        assertEquals(0, pausePoint.distanceTo(player.snapshot().position), 0);
        assertEquals(10, player.snapshot().traveledMeters, 0.001);
        player.resume(); player.advance(1);
        assertEquals(20, player.snapshot().traveledMeters, 0.001);
    }

    @Test public void mapLapBoundaryAdvancesToNextLapInsteadOfKeepingAllSegmentsCompleted() {
        RoutePlan route = new RoutePlan(Arrays.asList(origin, origin.destination(90, 10), origin),
                RoutePlan.Source.TRACK, "跑道", 3);
        RoutePlayer player = new RoutePlayer(); player.start(route.playbackPoints(), 10);
        player.advance(2.01);
        assertEquals(2, player.snapshot().segmentIndex);
        assertEquals(1, player.snapshot().segmentIndex / (route.points.size() - 1));
        assertEquals(0.1, origin.distanceTo(player.snapshot().position), 0.001);
        player.advance(10);
        assertEquals(6, player.snapshot().segmentIndex);
        assertEquals(RoutePlayer.State.COMPLETED, player.snapshot().state);
    }

    private RoutePlayer straight(double meters, double speed) {
        RoutePlayer player = new RoutePlayer();
        player.start(Arrays.asList(origin, origin.destination(90, meters)), speed);
        return player;
    }

    @Test public void movesAtConfiguredSpeedWithoutJumpingToNextWaypoint() {
        RoutePlayer player = straight(100, 2);
        player.advance(10);
        assertEquals(20, origin.distanceTo(player.snapshot().position), 0.001);
        assertEquals(20, player.snapshot().traveledMeters, 0.001);
        assertEquals(2, player.snapshot().speedMetersPerSecond, 0);
        assertEquals(90, player.snapshot().bearingDegrees, 0.01);
    }

    @Test public void crossesSeveralSegmentsInOneDelayedTick() {
        RoutePoint corner = origin.destination(90, 10);
        RoutePoint end = corner.destination(0, 30);
        RoutePlayer player = new RoutePlayer();
        player.start(Arrays.asList(origin, corner, end), 2);
        player.advance(10);
        assertEquals(20, player.snapshot().traveledMeters, 0.001);
        assertEquals(10, corner.distanceTo(player.snapshot().position), 0.001);
        assertEquals(0, player.snapshot().bearingDegrees, 0.001);
    }

    @Test public void pauseFreezesPositionAndResumeContinuesFromThere() {
        RoutePlayer player = straight(100, 2);
        player.advance(10);
        RoutePoint paused = player.snapshot().position;
        player.pause();
        player.advance(500);
        assertSame(paused, player.snapshot().position);
        assertEquals(0, player.snapshot().speedMetersPerSecond, 0);
        player.resume();
        player.advance(5);
        assertEquals(30, player.snapshot().traveledMeters, 0.001);
    }

    @Test public void completionClampsToExactEndpointAndStops() {
        RoutePoint end = origin.destination(90, 25);
        RoutePlayer player = new RoutePlayer();
        player.start(Arrays.asList(origin, end), 2);
        player.advance(1000);
        assertSame(end, player.snapshot().position);
        assertEquals(RoutePlayer.State.COMPLETED, player.snapshot().state);
        assertEquals(0, player.snapshot().speedMetersPerSecond, 0);
        player.resume();
        player.advance(1000);
        assertSame(end, player.snapshot().position);
    }

    @Test public void stopKeepsCurrentPositionAndCannotResume() {
        RoutePlayer player = straight(100, 2);
        player.advance(3);
        RoutePoint stopped = player.snapshot().position;
        player.stop();
        player.resume();
        player.advance(30);
        assertSame(stopped, player.snapshot().position);
        assertEquals(RoutePlayer.State.STOPPED, player.snapshot().state);
        assertEquals(0, player.snapshot().speedMetersPerSecond, 0);
    }

    @Test public void repeatedWaypointsDoNotBlockPlayback() {
        RoutePoint end = origin.destination(90, 10);
        RoutePlayer player = new RoutePlayer();
        player.start(Arrays.asList(origin, origin, end, end), 2);
        player.advance(10);
        assertEquals(RoutePlayer.State.COMPLETED, player.snapshot().state);
        assertSame(end, player.snapshot().position);
    }

    @Test public void elapsedTimeRatherThanTickCountDeterminesDistance() {
        RoutePlayer regular = straight(100, 1.2);
        RoutePlayer delayed = straight(100, 1.2);
        for (int i = 0; i < 100; i++) regular.advance(0.1);
        delayed.advance(10);
        assertEquals(regular.snapshot().traveledMeters, delayed.snapshot().traveledMeters, 0.000001);
        assertEquals(0, regular.snapshot().position.distanceTo(delayed.snapshot().position), 0.000001);
    }

    @Test public void followsShortPathAcrossInternationalDateLine() {
        RoutePoint west = new RoutePoint(0, 179.999, 0);
        RoutePoint east = new RoutePoint(0, -179.999, 100);
        RoutePlayer player = new RoutePlayer();
        double length = west.distanceTo(east);
        assertTrue(length < 225);
        player.start(Arrays.asList(west, east), 1);
        player.advance(length / 2);
        assertEquals(180, Math.abs(player.snapshot().position.longitude), 0.000001);
        assertEquals(50, player.snapshot().position.altitude, 0.0001);
    }

    @Test public void routeIsCopiedAndRestartResetsProgress() {
        List<RoutePoint> points = new ArrayList<>(Arrays.asList(origin, origin.destination(90, 50)));
        RoutePlayer player = new RoutePlayer();
        player.start(points, 1);
        points.clear();
        player.advance(10);
        assertEquals(10, player.snapshot().traveledMeters, 0.001);
        player.start(Arrays.asList(origin, origin.destination(0, 20)), 2);
        assertEquals(0, player.snapshot().traveledMeters, 0);
        assertSame(origin, player.snapshot().position);
        assertEquals(RoutePlayer.State.RUNNING, player.snapshot().state);
    }

    @Test public void invalidRouteDoesNotReplaceRunningRoute() {
        RoutePlayer player = straight(100, 2);
        List<List<RoutePoint>> invalid = Arrays.asList(null, Collections.emptyList(),
                Collections.singletonList(origin), Arrays.asList(origin, origin),
                Arrays.asList(origin, null));
        for (List<RoutePoint> route : invalid) {
            assertThrows(IllegalArgumentException.class, () -> player.start(route, 1));
        }
        for (double speed : new double[]{0, -1, Double.NaN, Double.POSITIVE_INFINITY}) {
            assertThrows(IllegalArgumentException.class,
                    () -> player.start(Arrays.asList(origin, origin.destination(90, 10)), speed));
        }
        player.advance(1);
        assertEquals(2, player.snapshot().traveledMeters, 0.001);
    }

    @Test public void rejectsInvalidCoordinatesAndElapsedTime() {
        assertThrows(IllegalArgumentException.class, () -> new RoutePoint(91, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new RoutePoint(0, -181, 0));
        assertThrows(IllegalArgumentException.class, () -> new RoutePoint(Double.NaN, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new RoutePoint(0, 0, Double.NaN));
        RoutePlayer player = straight(100, 1);
        for (double seconds : new double[]{-1, Double.NaN, Double.POSITIVE_INFINITY}) {
            assertThrows(IllegalArgumentException.class, () -> player.advance(seconds));
        }
    }

    @Test public void changingSpeedKeepsProgressAndAppliesOnlyToFutureMovement() {
        RoutePlayer player = straight(100, 2);
        player.advance(5);
        RoutePoint before = player.snapshot().position;
        player.setSpeed(4);
        assertSame(before, player.snapshot().position);
        assertEquals(10, player.snapshot().traveledMeters, 0.001);
        player.advance(5);
        assertEquals(30, player.snapshot().traveledMeters, 0.001);
        assertEquals(4, player.snapshot().speedMetersPerSecond, 0);
        assertEquals(RoutePlayer.State.RUNNING, player.snapshot().state);
    }

    @Test public void changingSpeedWhilePausedKeepsStationaryUntilResume() {
        RoutePlayer player = straight(100, 2);
        player.advance(5);
        player.pause();
        RoutePoint paused = player.snapshot().position;
        player.setSpeed(5);
        player.advance(100);
        assertSame(paused, player.snapshot().position);
        assertEquals(RoutePlayer.State.PAUSED, player.snapshot().state);
        assertEquals(0, player.snapshot().speedMetersPerSecond, 0);
        player.resume();
        player.advance(2);
        assertEquals(20, player.snapshot().traveledMeters, 0.001);
        assertEquals(5, player.snapshot().speedMetersPerSecond, 0);
    }

    @Test public void invalidSpeedChangeDoesNotAffectRunningRoute() {
        RoutePlayer player = straight(100, 2);
        for (double invalid : new double[]{0, -1, Double.NaN, Double.POSITIVE_INFINITY}) {
            assertThrows(IllegalArgumentException.class, () -> player.setSpeed(invalid));
        }
        player.advance(5);
        assertEquals(10, player.snapshot().traveledMeters, 0.001);
        assertEquals(2, player.snapshot().speedMetersPerSecond, 0);
    }

    @Test public void changingSpeedDoesNotRestartCompletedOrStoppedRoute() {
        RoutePlayer player = straight(10, 2);
        player.advance(10);
        RoutePoint end = player.snapshot().position;
        player.setSpeed(5);
        player.advance(5);
        assertSame(end, player.snapshot().position);
        assertEquals(RoutePlayer.State.COMPLETED, player.snapshot().state);
        assertEquals(0, player.snapshot().speedMetersPerSecond, 0);
        player.stop();
        player.setSpeed(1);
        player.advance(5);
        assertEquals(RoutePlayer.State.STOPPED, player.snapshot().state);
        assertSame(end, player.snapshot().position);
    }

    @Test public void speedChangeStillClampsExactlyAtEndpoint() {
        RoutePlayer player = straight(100, 1);
        player.advance(10);
        player.setSpeed(100);
        player.advance(5);
        assertEquals(RoutePlayer.State.COMPLETED, player.snapshot().state);
        assertEquals(100, player.snapshot().traveledMeters, 0.001);
        assertEquals(0, player.snapshot().speedMetersPerSecond, 0);
    }

    @Test public void demoStartsAtCurrentPositionAndReturnsToIt() {
        List<RoutePoint> demo = DemoRoute.around(origin);
        assertSame(origin, demo.get(0));
        assertSame(origin, demo.get(demo.size() - 1));
        RoutePlayer player = new RoutePlayer();
        player.start(demo, 1.2);
        assertEquals(160, player.snapshot().totalMeters, 0.01);
        player.advance(200);
        assertSame(origin, player.snapshot().position);
        assertEquals(RoutePlayer.State.COMPLETED, player.snapshot().state);
    }
}
