package com.zcshou.route;

import org.junit.Test;
import static org.junit.Assert.*;

public class RouteSpeedTest {
    @Test public void allFourInputsProduceEquivalentSpeed() {
        assertEquals(10 / 3.6, RouteSpeed.of(RouteSpeed.Mode.DISTANCE_TIME, "5", "30").metersPerSecond, 1e-10);
        assertEquals(10 / 3.6, RouteSpeed.of(RouteSpeed.Mode.PACE, "6", "0").metersPerSecond, 1e-10);
        assertEquals(10 / 3.6, RouteSpeed.of(RouteSpeed.Mode.KILOMETERS_PER_HOUR, "10", "").metersPerSecond, 1e-10);
        assertEquals(10 / 3.6, RouteSpeed.of(RouteSpeed.Mode.METERS_PER_SECOND, "2.7777777777777777", "").metersPerSecond, 1e-10);
    }

    @Test public void convertsDecimalMinutesAndPaceSeconds() {
        assertEquals(1000 / 90.0, RouteSpeed.of(RouteSpeed.Mode.DISTANCE_TIME, "1", "1.5").metersPerSecond, 1e-10);
        assertEquals(1000 / 330.0, RouteSpeed.of(RouteSpeed.Mode.PACE, "5", "30").metersPerSecond, 1e-10);
        assertEquals(1000 / 60.5, RouteSpeed.of(RouteSpeed.Mode.PACE, "1", "0.5").metersPerSecond, 1e-10);
    }

    @Test public void unitSwitchesPreserveSpeedIncludingBoundaries() {
        for (double speed : new double[]{0.1, 1.2, 2.7777777777777777, 100}) {
            for (RouteSpeed.Mode mode : RouteSpeed.Mode.values()) {
                assertEquals(speed, RouteSpeed.inMode(mode, speed).metersPerSecond, 1e-7);
            }
        }
    }

    @Test public void restoresOriginalDistanceAndTimeRatherThanReplacingWithOneKilometer() {
        RouteSpeed.Setting setting = RouteSpeed.restore("DISTANCE_TIME", "5", "30", "1.2");
        assertEquals(RouteSpeed.Mode.DISTANCE_TIME, setting.mode);
        assertEquals("5", setting.first);
        assertEquals("30", setting.second);
        assertEquals(10 / 3.6, setting.metersPerSecond, 1e-10);
    }

    @Test public void invalidSavedSettingsFallBackToValidLegacySpeedOrDefault() {
        assertEquals(3, RouteSpeed.restore("UNKNOWN", "5", "30", "3").metersPerSecond, 0);
        assertEquals(2, RouteSpeed.restore("PACE", "0", "0", "2").metersPerSecond, 0);
        assertEquals(1.2, RouteSpeed.restore(null, null, null, null).metersPerSecond, 0);
        assertEquals(1.2, RouteSpeed.restore("PACE", "5", "60", "NaN").metersPerSecond, 0);
    }

    @Test public void rejectsMissingNonFiniteAndNonNumericInput() {
        for (RouteSpeed.Mode mode : RouteSpeed.Mode.values()) {
            for (String text : new String[]{null, "", " ", "NaN", "Infinity", "abc"}) {
                assertThrows(IllegalArgumentException.class, () -> RouteSpeed.of(mode, text, "1"));
            }
        }
        assertThrows(IllegalArgumentException.class, () -> RouteSpeed.of(RouteSpeed.Mode.DISTANCE_TIME, "5", ""));
        assertThrows(IllegalArgumentException.class, () -> RouteSpeed.of(RouteSpeed.Mode.PACE, "5", "NaN"));
    }

    @Test public void rejectsZeroAndNegativeTimeDistanceAndInvalidPaceFields() {
        for (String text : new String[]{"0", "-1"}) {
            assertThrows(IllegalArgumentException.class, () -> RouteSpeed.of(RouteSpeed.Mode.DISTANCE_TIME, text, "30"));
            assertThrows(IllegalArgumentException.class, () -> RouteSpeed.of(RouteSpeed.Mode.DISTANCE_TIME, "5", text));
        }
        for (String[] input : new String[][]{{"-1", "30"}, {"5.5", "0"}, {"0", "0"}, {"5", "-1"}, {"5", "60"}}) {
            assertThrows(IllegalArgumentException.class, () -> RouteSpeed.of(RouteSpeed.Mode.PACE, input[0], input[1]));
        }
    }

    @Test public void rejectsOutOfRangeSpeedAndOverflowInAllUnits() {
        assertThrows(IllegalArgumentException.class, () -> RouteSpeed.of(RouteSpeed.Mode.METERS_PER_SECOND, "0.099", ""));
        assertThrows(IllegalArgumentException.class, () -> RouteSpeed.of(RouteSpeed.Mode.METERS_PER_SECOND, "100.1", ""));
        assertThrows(IllegalArgumentException.class, () -> RouteSpeed.of(RouteSpeed.Mode.KILOMETERS_PER_HOUR, "361", ""));
        assertThrows(IllegalArgumentException.class, () -> RouteSpeed.of(RouteSpeed.Mode.PACE, "0", "1"));
        assertThrows(IllegalArgumentException.class, () -> RouteSpeed.of(RouteSpeed.Mode.DISTANCE_TIME, "1e308", "1"));
        assertThrows(IllegalArgumentException.class, () -> RouteSpeed.of(RouteSpeed.Mode.DISTANCE_TIME, "1", "1e308"));
    }
}
