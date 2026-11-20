package com.zcshou.gogogo;

import android.text.InputType;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;

import com.zcshou.route.RouteSpeed;

/** Functional speed form; conversion rules live in the Android-independent RouteSpeed class. */
final class RouteSpeedControls {
    private final Spinner mode;
    private final EditText first;
    private final TextView firstLabel;
    private static final RouteSpeed.Mode[] MODES = {RouteSpeed.Mode.PACE,
            RouteSpeed.Mode.METERS_PER_SECOND, RouteSpeed.Mode.KILOMETERS_PER_HOUR};
    private final View root;
    private RouteSpeed.Mode currentMode;
    private double lastValidSpeed;

    RouteSpeedControls(View root, RouteSpeed.Setting initial) {
        this.root = root;
        mode = root.findViewById(R.id.route_speed_mode);
        first = root.findViewById(R.id.route_speed_first);
        firstLabel = root.findViewById(R.id.route_speed_first_label);
        if (initial.mode == RouteSpeed.Mode.DISTANCE_TIME)
            initial = RouteSpeed.inMode(RouteSpeed.Mode.METERS_PER_SECOND, initial.metersPerSecond);
        currentMode = initial.mode;
        lastValidSpeed = initial.metersPerSecond;
        ArrayAdapter<CharSequence> adapter = ArrayAdapter.createFromResource(root.getContext(),
                R.array.route_speed_modes, android.R.layout.simple_spinner_item);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        mode.setAdapter(adapter);
        mode.setSelection(index(initial.mode));
        fill(initial);
        mode.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                RouteSpeed.Mode selected = MODES[position];
                if (selected == currentMode) return;
                try {
                    lastValidSpeed = readSetting().metersPerSecond;
                } catch (IllegalArgumentException e) {
                    // An incomplete draft does not replace the last valid speed on unit change.
                }
                fill(RouteSpeed.inMode(selected, lastValidSpeed));
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) { }
        });
    }

    private void fill(RouteSpeed.Setting setting) {
        currentMode = setting.mode;
        first.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        first.setText(currentMode == RouteSpeed.Mode.PACE
                ? java.math.BigDecimal.valueOf(1000 / setting.metersPerSecond / 60)
                    .setScale(12, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString() : setting.first);
        first.setError(null);
        String[] labels = root.getResources().getStringArray(R.array.route_speed_first_labels);
        firstLabel.setText(labels[index(currentMode)]);
    }

    void useCampusRunPace() {
        RouteSpeed.Setting preset = RouteSpeed.of(RouteSpeed.Mode.PACE, "6", "0");
        lastValidSpeed = preset.metersPerSecond;
        fill(preset);
        mode.setSelection(index(preset.mode));
    }

    private static int index(RouteSpeed.Mode mode) {
        for (int i = 0; i < MODES.length; i++) if (MODES[i] == mode) return i;
        return 1;
    }
    private RouteSpeed.Setting readSetting() {
        String value = first.getText().toString();
        if (currentMode == RouteSpeed.Mode.PACE) {
            // Reuse the validated minutes-to-speed conversion, while retaining the legacy storage format.
            double speed = RouteSpeed.of(RouteSpeed.Mode.DISTANCE_TIME, "1", value).metersPerSecond;
            return RouteSpeed.inMode(RouteSpeed.Mode.PACE, speed);
        }
        return RouteSpeed.of(currentMode, value, "");
    }

    RouteSpeed.Setting read() {
        try {
            RouteSpeed.Setting setting = readSetting();
            first.setError(null);
            lastValidSpeed = setting.metersPerSecond;
            return setting;
        } catch (IllegalArgumentException e) {
            String[] errors = root.getResources().getStringArray(R.array.route_speed_errors);
            first.setError(errors[index(currentMode)]);
            first.requestFocus();
            return null;
        }
    }

    void setEnabled(boolean enabled) {
        mode.setEnabled(enabled);
        first.setEnabled(enabled);
    }
}
