package com.zcshou.route;

import org.junit.Test;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import static org.junit.Assert.*;

public class RoutePlanTest {
    private final RoutePoint origin = new RoutePoint(30, 120, 55);
    private final RoutePoint east = origin.destination(90, 40);
    @Test public void savedRouteRoundTripsWithNameCoordinatesAndLaps() {
        RoutePlan plan = new RoutePlan(Arrays.asList(origin, east, origin), RoutePlan.Source.TRACK, "学校\n操场", 3);
        RoutePlan restored = RoutePlan.decode(plan.encode());
        assertEquals(plan.name, restored.name);
        assertEquals(plan.source, restored.source);
        assertEquals(3, restored.laps);
        assertEquals(plan.lengthMeters, restored.lengthMeters, 1e-9);
        assertEquals(120, restored.points.get(0).longitude, 0);
        assertEquals(30, restored.points.get(0).latitude, 0);
    }
    @Test public void repeatedClosedRouteHasNoJumpAndCompletesAtStart() {
        RoutePlan plan = new RoutePlan(Arrays.asList(origin, east, origin), RoutePlan.Source.TRACK, "操场", 3);
        RoutePlayer player = new RoutePlayer();
        player.start(plan.playbackPoints(), 10);
        assertEquals(240, player.snapshot().totalMeters, 0.001);
        player.advance(9);
        assertEquals(90, player.snapshot().traveledMeters, 0.001);
        assertEquals(10, origin.distanceTo(player.snapshot().position), 0.001);
        player.advance(30);
        assertEquals(RoutePlayer.State.COMPLETED, player.snapshot().state);
        assertEquals(0, origin.distanceTo(player.snapshot().position), 0.001);
    }
    @Test public void routeDefendsAgainstExternalListEdits() {
        List<RoutePoint> original = new ArrayList<>(Arrays.asList(origin, east));
        RoutePlan plan = new RoutePlan(original, RoutePlan.Source.POINTS, "路线", 1);
        original.clear();
        assertEquals(2, plan.points.size());
        assertThrows(UnsupportedOperationException.class, () -> plan.points.clear());
    }
    @Test public void rejectsEmptyTinyOpenRepeatingAndExcessiveRoutes() {
        assertThrows(IllegalArgumentException.class, () -> new RoutePlan(Arrays.asList(origin, origin), RoutePlan.Source.POINTS, "", 1));
        assertThrows(IllegalArgumentException.class, () -> new RoutePlan(Arrays.asList(origin, east), RoutePlan.Source.POINTS, "", 2));
        assertThrows(IllegalArgumentException.class, () -> new RoutePlan(Arrays.asList(origin, east, origin), RoutePlan.Source.TRACK, "", 101));
        assertThrows(IllegalArgumentException.class, () -> new RoutePlan(Arrays.asList(origin, east), RoutePlan.Source.POINTS, "", 0));
    }
    @Test public void rejectsCorruptOrUntrustedSavedCoordinates() {
        for (String invalid : new String[]{"", "old\nPOINTS\n\n1\n30,120,55\n30,121,55", "GOGOGO_ROUTE_1\nPOINTS\n\n1\nNaN,120,55\n30,121,55", "GOGOGO_ROUTE_1\nPOINTS\n\n1\n120,30,55\n121,30,55"})
            assertThrows(IllegalArgumentException.class, () -> RoutePlan.decode(invalid));
    }
}
