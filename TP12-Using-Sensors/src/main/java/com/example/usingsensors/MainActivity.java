
package com.example.usingsensors;

import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.hardware.TriggerEvent;
import android.hardware.TriggerEventListener;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class MainActivity extends AppCompatActivity
        implements SensorEventListener {

    private SensorManager sensorManager;
    private List<Sensor> sensorList;

    private Sensor selectedSensor;
    private Sensor accelerometer;
    private Sensor magnetometer;
    private Sensor temperatureSensor;
    private Sensor triggerSensor;

    private TextView sensorNameTxt;
    private TextView sensorTypeTxt;
    private TextView sensorVendorTxt;
    private TextView sensorPowerTxt;
    private TextView sensorStateTxt;
    private TextView sensorValuesTxt;
    private TextView temperatureValueTxt;
    private TextView compassValueTxt;
    private TextView shakeValueTxt;

    private boolean screenVisible = false;
    private boolean permissionAsked = false;
    private boolean permissionDenied = false;

    private float[] gravity = new float[3];
    private float[] magnetic = new float[3];

    private boolean hasGravity = false;
    private boolean hasMagnetic = false;
    private boolean firstAcceleration = true;

    private float lastX, lastY, lastZ;
    private long lastShakeTime = 0;

    private static final int PERMISSION_CODE = 1;

    private TriggerEventListener triggerListener;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        sensorManager = (SensorManager)
                getSystemService(SENSOR_SERVICE);

        sensorList = sensorManager.getSensorList(Sensor.TYPE_ALL);

        accelerometer = sensorManager.getDefaultSensor(
                Sensor.TYPE_ACCELEROMETER);

        magnetometer = sensorManager.getDefaultSensor(
                Sensor.TYPE_MAGNETIC_FIELD);

        temperatureSensor = sensorManager.getDefaultSensor(
                Sensor.TYPE_AMBIENT_TEMPERATURE);

        sensorNameTxt = findViewById(R.id.sensorNameTxt);
        sensorTypeTxt = findViewById(R.id.sensorTypeTxt);
        sensorVendorTxt = findViewById(R.id.sensorVendorTxt);
        sensorPowerTxt = findViewById(R.id.sensorPowerTxt);
        sensorStateTxt = findViewById(R.id.sensorStateTxt);
        sensorValuesTxt = findViewById(R.id.sensorValuesTxt);

        temperatureValueTxt = findViewById(R.id.temperatureValueTxt);
        compassValueTxt = findViewById(R.id.compassValueTxt);
        shakeValueTxt = findViewById(R.id.shakeValueTxt);

        triggerListener = new TriggerEventListener() {
            @Override
            public void onTrigger(TriggerEvent event) {

                if (selectedSensor != null
                        && event.sensor == selectedSensor) {

                    sensorValuesTxt.setText(
                            formatValues(event.values));

                    sensorStateTxt.setText("State: Triggered");
                }

                triggerSensor = null;
            }
        };

        // Display sensor names
        ListView listView = findViewById(R.id.sensorsListView);

        ArrayList<String> names = new ArrayList<>();

        for (Sensor sensor : sensorList) {
            names.add(sensor.getName());
        }

        if (names.isEmpty()) {
            names.add("No sensors available");
        }

        listView.setBackgroundColor(Color.WHITE);

        ArrayAdapter<String> adapter =
                new ArrayAdapter<String>(
                        this,
                        android.R.layout.simple_list_item_1,
                        names
                ) {
                    @Override
                    public View getView(
                            int position,
                            View convertView,
                            ViewGroup parent) {

                        View row = super.getView(
                                position, convertView, parent);

                        TextView text =
                                row.findViewById(android.R.id.text1);

                        text.setTextColor(Color.BLACK);
                        text.setTextSize(15);
                        row.setBackgroundColor(Color.WHITE);

                        return row;
                    }
                };

        listView.setAdapter(adapter);

        // Select a sensor
        listView.setOnItemClickListener(
                (parent, view, position, id) -> {

                    if (position < sensorList.size()) {

                        selectedSensor = sensorList.get(position);

                        sensorNameTxt.setText(
                                "Name: " + selectedSensor.getName());

                        sensorTypeTxt.setText(
                                "Type: " + selectedSensor.getStringType());

                        sensorVendorTxt.setText(
                                "Vendor: " + selectedSensor.getVendor());

                        sensorPowerTxt.setText(
                                String.format(
                                        Locale.getDefault(),
                                        "Power: %.2f mA",
                                        selectedSensor.getPower()
                                ));

                        registerSensors();
                    }
                }
        );

        sensorValuesTxt.setText("Values: None");

        temperatureValueTxt.setText(
                temperatureSensor == null
                        ? "Temperature sensor unavailable"
                        : "Temperature: None"
        );

        compassValueTxt.setText(
                accelerometer == null || magnetometer == null
                        ? "Compass unavailable"
                        : "Direction: None"
        );

        shakeValueTxt.setText(
                accelerometer == null
                        ? "Shake detection unavailable"
                        : "No shake detected"
        );
    }

    // Register sensors
    private void registerSensors() {

        sensorManager.unregisterListener(this);
        cancelTrigger();

        if (!screenVisible) {
            return;
        }

        if (selectedSensor != null) {

            if (needsPermission(selectedSensor)
                    && !hasPermission()) {

                sensorStateTxt.setText(
                        "State: Permission required");

                sensorValuesTxt.setText("Values: None");

                if (!permissionAsked && !permissionDenied) {

                    permissionAsked = true;

                    requestPermissions(
                            new String[]{
                                    Manifest.permission.ACTIVITY_RECOGNITION
                            },
                            PERMISSION_CODE
                    );
                }

            } else {

                boolean registered;

                if (selectedSensor.getReportingMode()
                        == Sensor.REPORTING_MODE_ONE_SHOT) {

                    triggerSensor = selectedSensor;

                    registered = sensorManager.requestTriggerSensor(
                            triggerListener,
                            selectedSensor
                    );

                    if (!registered) {
                        triggerSensor = null;
                    }

                } else {

                    registered = sensorManager.registerListener(
                            this,
                            selectedSensor,
                            SensorManager.SENSOR_DELAY_UI
                    );
                }

                if (registered) {
                    sensorStateTxt.setText("State: Active");
                    sensorValuesTxt.setText("Values: Waiting...");
                } else {
                    sensorStateTxt.setText("State: Unavailable");
                    sensorValuesTxt.setText("Values: None");
                }
            }
        }

        registerOtherSensors();
    }

    private void registerOtherSensors() {

        registerSensor(temperatureSensor);
        registerSensor(accelerometer);
        registerSensor(magnetometer);
    }

    private void registerSensor(Sensor sensor) {

        if (sensor == null) {
            return;
        }

        if (selectedSensor != null
                && sensor.getType() == selectedSensor.getType()) {
            return;
        }

        sensorManager.registerListener(
                this,
                sensor,
                SensorManager.SENSOR_DELAY_UI
        );
    }

    private void cancelTrigger() {

        if (triggerSensor != null) {

            sensorManager.cancelTriggerSensor(
                    triggerListener,
                    triggerSensor
            );

            triggerSensor = null;
        }
    }

    private boolean needsPermission(Sensor sensor) {

        return sensor.getType() == Sensor.TYPE_STEP_COUNTER
                || sensor.getType() == Sensor.TYPE_STEP_DETECTOR;
    }

    private boolean hasPermission() {

        return Build.VERSION.SDK_INT < Build.VERSION_CODES.Q
                || checkSelfPermission(
                Manifest.permission.ACTIVITY_RECOGNITION)
                == PackageManager.PERMISSION_GRANTED;
    }

    @Override
    public void onRequestPermissionsResult(
            int requestCode,
            String[] permissions,
            int[] grantResults) {

        super.onRequestPermissionsResult(
                requestCode, permissions, grantResults);

        if (requestCode == PERMISSION_CODE) {

            permissionAsked = false;

            if (grantResults.length > 0
                    && grantResults[0]
                    == PackageManager.PERMISSION_GRANTED) {

                permissionDenied = false;
                registerSensors();

            } else {

                permissionDenied = true;

                sensorStateTxt.setText("State: Permission denied");
                sensorValuesTxt.setText("Values: None");
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();

        screenVisible = true;
        firstAcceleration = true;

        registerSensors();
    }

    @Override
    protected void onPause() {
        super.onPause();

        screenVisible = false;

        sensorManager.unregisterListener(this);
        cancelTrigger();
    }

    // Format sensor values
    private String formatValues(float[] values) {

        StringBuilder result = new StringBuilder("Values: ");

        for (int i = 0; i < values.length; i++) {

            result.append(String.format(
                    Locale.getDefault(),
                    "%.2f",
                    values[i]
            ));

            if (i < values.length - 1) {
                result.append(", ");
            }
        }

        return result.toString();
    }

    @Override
    public void onSensorChanged(SensorEvent event) {

        if (selectedSensor != null
                && event.sensor == selectedSensor) {

            sensorValuesTxt.setText(
                    formatValues(event.values));
        }

        // Temperature
        if (event.sensor.getType()
                == Sensor.TYPE_AMBIENT_TEMPERATURE) {

            temperatureValueTxt.setText(
                    String.format(
                            Locale.getDefault(),
                            "Temperature: %.2f °C",
                            event.values[0]
                    )
            );
        }

        // Accelerometer
        if (event.sensor.getType()
                == Sensor.TYPE_ACCELEROMETER) {

            System.arraycopy(event.values, 0, gravity, 0, 3);
            hasGravity = true;

            detectShake(
                    event.values[0],
                    event.values[1],
                    event.values[2]
            );

            updateCompass();
        }

        // Magnetometer
        if (event.sensor.getType()
                == Sensor.TYPE_MAGNETIC_FIELD) {

            System.arraycopy(event.values, 0, magnetic, 0, 3);
            hasMagnetic = true;

            updateCompass();
        }
    }

    // Calculate compass direction
    private void updateCompass() {

        if (!hasGravity || !hasMagnetic) {
            return;
        }

        float[] rotationMatrix = new float[9];
        float[] orientation = new float[3];

        boolean success = SensorManager.getRotationMatrix(
                rotationMatrix,
                null,
                gravity,
                magnetic
        );

        if (success) {

            SensorManager.getOrientation(
                    rotationMatrix,
                    orientation
            );

            float degrees = (float) Math.toDegrees(
                    orientation[0]);

            degrees = (degrees + 360) % 360;

            String[] directions = {
                    "N", "NE", "E", "SE",
                    "S", "SW", "W", "NW"
            };

            int index = Math.round(degrees / 45) % 8;

            compassValueTxt.setText(
                    String.format(
                            Locale.getDefault(),
                            "Direction: %s (%.0f°)",
                            directions[index],
                            degrees
                    )
            );
        }
    }

    // Detect phone shaking
    private void detectShake(float x, float y, float z) {

        if (firstAcceleration) {

            lastX = x;
            lastY = y;
            lastZ = z;

            firstAcceleration = false;
            return;
        }

        float dx = x - lastX;
        float dy = y - lastY;
        float dz = z - lastZ;

        float difference = (float) Math.sqrt(
                dx * dx + dy * dy + dz * dz
        );

        long currentTime = System.currentTimeMillis();

        if (difference > 4.0f
                && currentTime - lastShakeTime > 1200) {

            shakeValueTxt.setText("Shake detected!");

            Toast.makeText(
                    this,
                    "Shake detected!",
                    Toast.LENGTH_SHORT
            ).show();

            lastShakeTime = currentTime;
        }

        lastX = x;
        lastY = y;
        lastZ = z;
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
    }
}
