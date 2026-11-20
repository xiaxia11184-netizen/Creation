package com.zcshou.route;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** User-configurable route speed in meters per second, independent of joystick settings. */
public final class RouteSpeed {
    public static final double DEFAULT = 1.2;
    public static final double MIN = 0.1;
    public static final double MAX = 100;
    public static final String PREFERENCE_KEY = "route_speed_meters_per_second";
    public static final String MODE_KEY = "route_speed_input_mode";
    public static final String FIRST_KEY = "route_speed_input_first";
    public static final String SECOND_KEY = "route_speed_input_second";

    // Order matches the input-mode choices in the control panel.
    public static final String VARIED_PACE_KEY = "route_varied_pace";
    public enum Mode { DISTANCE_TIME, PACE, METERS_PER_SECOND, KILOMETERS_PER_HOUR }

    public static final class Setting {
        public final Mode mode;
        public final String first;
        public final String second;
        public final double metersPerSecond;

        private Setting(Mode mode, String first, String second, double speed) {
            this.mode = mode;
            this.first = first;
            this.second = second;
            this.metersPerSecond = speed;
        }
    }

    private RouteSpeed() { }

    public static Setting of(Mode mode, String first, String second) {
        if (mode == null) throw new IllegalArgumentException("Input mode is required");
        double value = number(first);
        double speed;
        switch (mode) {
            case DISTANCE_TIME:
                double minutes = number(second);
                if (value <= 0 || minutes <= 0) throw new IllegalArgumentException("Distance and time must be positive");
                speed = value * 1000 / (minutes * 60);
                break;
            case PACE:
                double seconds = number(second);
                if (value < 0 || value != Math.floor(value) || seconds < 0 || seconds >= 60
                        || value * 60 + seconds <= 0) {
                    throw new IllegalArgumentException("Pace needs whole minutes and seconds in [0, 60)");
                }
                speed = 1000 / (value * 60 + seconds);
                break;
            case KILOMETERS_PER_HOUR:
                speed = value / 3.6;
                break;
            default:
                speed = value;
        }
        // Unit conversion and decimal formatting can put a boundary a few ULPs outside the range.
        if (Math.abs(speed - MIN) < 1e-10) speed = MIN;
        if (Math.abs(speed - MAX) < 1e-10) speed = MAX;
        validate(speed);
        return new Setting(mode, first.trim(),
                mode == Mode.DISTANCE_TIME || mode == Mode.PACE ? second.trim() : "", speed);
    }

    /** Equivalent representation for switching input units; distance/time uses a 1 km reference. */
    public static Setting inMode(Mode mode, double speed) {
        validate(speed);
        switch (mode) {
            case DISTANCE_TIME:
                return of(mode, "1", decimal(1000 / speed / 60));
            case PACE:
                double totalSeconds = Math.round(1000 / speed * 1_000_000_000.0) / 1_000_000_000.0;
                long minutes = (long) (totalSeconds / 60);
                return of(mode, Long.toString(minutes), decimal(totalSeconds - minutes * 60));
            case KILOMETERS_PER_HOUR:
                return of(mode, decimal(speed * 3.6), "");
            default:
                return of(mode, Double.toString(speed), "");
        }
    }

    private static String decimal(double value) {
        return BigDecimal.valueOf(value).setScale(12, RoundingMode.HALF_UP)
                .stripTrailingZeros().toPlainString();
    }

    private static double number(String text) {
        if (text == null || text.trim().isEmpty()) throw new IllegalArgumentException("Value is required");
        double value = Double.parseDouble(text.trim());
        if (!Double.isFinite(value)) throw new IllegalArgumentException("Value must be finite");
        return value;
    }

    public static Setting restore(String mode, String first, String second, String legacySpeed) {
        if (mode != null) {
            try {
                return of(Mode.valueOf(mode), first, second);
            } catch (IllegalArgumentException e) {
                // Invalid saved input falls back to the last valid normalized speed.
            }
        }
        return inMode(Mode.METERS_PER_SECOND, fromSavedValue(legacySpeed));
    }

    public static double parse(String text) {
        if (text == null || text.trim().isEmpty()) {
            throw new IllegalArgumentException("Speed is required");
        }
        double speed = Double.parseDouble(text.trim());
        validate(speed);
        return speed;
    }

    public static void validate(double speed) {
        if (!Double.isFinite(speed) || speed < MIN || speed > MAX) {
            throw new IllegalArgumentException("Speed must be between 0.1 and 100 m/s");
        }
    }

    public static double fromSavedValue(String text) {
        try {
            return parse(text);
        } catch (IllegalArgumentException e) {
            return DEFAULT;
        }
    }
}
