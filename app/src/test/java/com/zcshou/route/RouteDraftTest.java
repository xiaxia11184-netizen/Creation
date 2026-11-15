package com.zcshou.route;

import org.junit.Test;
import static org.junit.Assert.*;
import com.zcshou.utils.MapUtils;

public class RouteDraftTest {
    private final RoutePoint origin = new RoutePoint(30, 120, 55);
    @Test public void pointUndoAndClearRemoveTheIntendedActions() {
        RouteDraft draft = new RouteDraft();
        draft.add(origin); draft.add(origin.destination(90, 20)); draft.add(origin.destination(0, 20));
        draft.undo();
        assertEquals(2, draft.size());
        assertEquals(20, draft.lengthMeters(), 0.001);
        draft.clear(); draft.undo(); assertEquals(0, draft.size());
    }
    @Test public void freehandStrokeIsOneUndoableActionAndCancellationKeepsEarlierPoints() {
        RouteDraft draft = new RouteDraft();
        draft.add(origin);
        draft.beginStroke();
        for (int i = 1; i <= 10; i++) draft.add(origin.destination(90, i));
        draft.endStroke();
        draft.undo(); assertEquals(1, draft.size());
        draft.beginStroke(); draft.add(origin.destination(0, 10)); draft.cancelStroke();
        assertEquals(1, draft.size());
    }
    @Test public void avoidsJitterAndPreservesUndoAcrossRestoration() {
        RouteDraft draft = new RouteDraft(); draft.add(origin);
        assertFalse(draft.add(origin.destination(90, 0.1)));
        draft.beginStroke(); draft.add(origin.destination(90, 10)); draft.add(origin.destination(90, 20)); draft.endStroke();
        RouteDraft restored = new RouteDraft(); restored.restore(draft.coordinates(), draft.undoStarts());
        assertEquals(20, restored.lengthMeters(), 0.001);
        restored.undo(); assertEquals(1, restored.size());
    }
    @Test public void mapConversionRetainsLatitudeLongitudeAndMeterAccuracy() {
        for (double[] wgs : new double[][]{{120,30}, {117.027707,36.667662}, {116.39747,39.908823}}) {
            double[] bd = MapUtils.wgs2bd09(wgs[0], wgs[1]);
            double[] restored = MapUtils.bd2wgs(bd[0], bd[1]);
            assertTrue(new RoutePoint(wgs[1], wgs[0], 0).distanceTo(new RoutePoint(restored[1], restored[0], 0)) < 5);
        }
    }
}
