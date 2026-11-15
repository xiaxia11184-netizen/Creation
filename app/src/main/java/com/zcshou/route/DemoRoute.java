package com.zcshou.route;

import java.util.Arrays;
import java.util.List;

/** Temporary sample until a route editor/importer is implemented. Starts at the current mock fix. */
public final class DemoRoute {
    private DemoRoute() { }

    public static List<RoutePoint> around(RoutePoint start) {
        RoutePoint east = start.destination(90, 40);
        RoutePoint north = east.destination(0, 40);
        RoutePoint west = north.destination(270, 40);
        return Arrays.asList(start, east, north, west, start);
    }
}
