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
    private final EditText second;
    private final TextView firstLabel;
    private final TextView secondLabel;
    private final View root;
    private RouteSpeed.Mode currentMode;
    private double lastValidSpeed;

    RouteSpeedControls(View root, RouteSpeed.Setting initial) {
        this.root = root;
        mode = root.findViewById(R.id.route_speed_mode);
        first = root.findViewById(R.id.route_speed_first);
        second = root.findViewById(R.id.route_speed_second);
        firstLabel = root.findViewById(R.id.route_speed_first_label);
        secondLabel = root.findViewById(R.id.route_speed_second_label);
        currentMode = initial.mode;
        lastValidSpeed = initial.metersPerSecond;
        ArrayAdapter<CharSequence> adapter = ArrayAdapter.createFromResource(root.getContext(),
                R.array.route_speed_modes, android.R.layout.simple_spinner_item);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        mode.setAdapter(adapter);
        mode.setSelection(initial.mode.ordinal());
        fill(initial);
        mode.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                RouteSpeed.Mode selected = RouteSpeed.Mode.values()[position];
                if (selected == currentMode) return;
                try {
                    lastValidSpeed = RouteSpeed.of(currentMode,
                            first.getText().toString(), second.getText().toString()).metersPerSecond;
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
        first.setInputType(InputType.TYPE_CLASS_NUMBER | (currentMode == RouteSpeed.Mode.PACE
                ? 0 : InputType.TYPE_NUMBER_FLAG_DECIMAL));
        first.setText(setting.first);
        second.setText(setting.second);
        first.setError(null);
        second.setError(null);
        String[] labels = root.getResources().getStringArray(R.array.route_speed_first_labels);
        firstLabel.setText(labels[currentMode.ordinal()]);
        boolean twoFields = currentMode == RouteSpeed.Mode.DISTANCE_TIME || currentMode == RouteSpeed.Mode.PACE;
        second.setVisibility(twoFields ? View.VISIBLE : View.GONE);
        secondLabel.setVisibility(twoFields ? View.VISIBLE : View.GONE);
        secondLabel.setText(currentMode == RouteSpeed.Mode.PACE
                ? R.string.route_speed_pace_seconds : R.string.route_speed_total_minutes);
    }

    RouteSpeed.Setting read() {
        try {
            RouteSpeed.Setting setting = RouteSpeed.of(currentMode,
                    first.getText().toString(), second.getText().toString());
            first.setError(null);
            second.setError(null);
            lastValidSpeed = setting.metersPerSecond;
            return setting;
        } catch (IllegalArgumentException e) {
            String[] errors = root.getResources().getStringArray(R.array.route_speed_errors);
            first.setError(errors[currentMode.ordinal()]);
            first.requestFocus();
            return null;
        }
    }

    void setEnabled(boolean enabled) {
        mode.setEnabled(enabled);
        first.setEnabled(enabled);
        second.setEnabled(enabled);
    }
}
