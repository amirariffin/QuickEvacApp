package com.example.quickevac;

import android.Manifest;
import android.content.Intent;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.location.Location;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import com.android.volley.Request;
import com.android.volley.toolbox.JsonObjectRequest;
import com.android.volley.toolbox.Volley;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.BitmapDescriptorFactory;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.ValueEventListener;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Home screen: map, nearest assembly areas, weather, SOS and shake detection. */
public class MainActivity extends BaseActivity implements SensorEventListener {
    private final List<Models.Area> areas = new ArrayList<>();
    private final List<Models.Area> shown = new ArrayList<>();
    private final List<Models.Report> reports = new ArrayList<>();
    private final Set<String> warned = new HashSet<>();
    private CardAdapter adapter;
    private DataSnapshot arrivals;
    private DatabaseReference arrivalsRef;
    private ValueEventListener arrivalsListener;
    private GoogleMap map;
    private Location here;
    private SensorManager sensors;
    private long lastShake;
    private DatabaseReference areasRef, reportsRef, alertsRef, connectedRef;
    private ValueEventListener areasListener, reportsListener, alertsListener, connectedListener;
    private final long openedAt = System.currentTimeMillis();

    private final ActivityResultLauncher<String[]> permissions = registerForActivityResult(
            new ActivityResultContracts.RequestMultiplePermissions(), result -> locate());

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_main);
        setupNav();
        bar("QuickEvac", "Finding your location…", false);

        ListView list = findViewById(R.id.list);
        adapter = new CardAdapter(this);
        list.setAdapter(adapter);
        list.setOnItemClickListener((p, v, position, id) -> {
            Models.Area area = shown.get(position);
            if (full(area)) {
                toast(area.name + " is full. Choose another area.");
                return;
            }
            startActivity(new Intent(this, AreaDetailActivity.class).putExtra("areaId", area.id));
        });

        ((EditText) findViewById(R.id.search)).addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) { refresh(); }
            public void afterTextChanged(Editable s) {}
        });
        findViewById(R.id.sos).setOnClickListener(v -> startSos());
        sensors = (SensorManager) getSystemService(SENSOR_SERVICE);

        SupportMapFragment fragment = (SupportMapFragment) getSupportFragmentManager().findFragmentById(R.id.map);
        fragment.getMapAsync(googleMap -> {
            map = googleMap;
            refresh();
            locate();
        });

        if (Build.VERSION.SDK_INT >= 33) {
            permissions.launch(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.POST_NOTIFICATIONS});
        } else {
            permissions.launch(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION});
        }
        listen();
    }

    private void listen() {
        areasRef = db("areas");
        areasListener = areasRef.addValueEventListener(new Listener() {
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                areas.clear();
                for (DataSnapshot child : snapshot.getChildren()) areas.add(child.getValue(Models.Area.class));
                refresh();
            }
        });
        arrivalsRef = db("arrivals");
        arrivalsListener = arrivalsRef.addValueEventListener(new Listener() {
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                arrivals = snapshot;
                refresh();
            }
        });
        reportsRef = db("reports");
        reportsListener = reportsRef.addValueEventListener(new Listener() {
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                reports.clear();
                for (DataSnapshot child : snapshot.getChildren()) reports.add(child.getValue(Models.Report.class));
                refresh();
                checkHazards();
            }
        });
        // New alerts raise a notification while the app is running
        alertsRef = db("alerts");
        alertsListener = alertsRef.addValueEventListener(new Listener() {
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                for (DataSnapshot child : snapshot.getChildren()) {
                    Models.Alert alert = child.getValue(Models.Alert.class);
                    if (alert != null && alert.time > openedAt && warned.add(alert.id)) {
                        Notifier.show(MainActivity.this, alert.id.hashCode(), alert.title, alert.message);
                    }
                }
            }
        });
        connectedRef = db(".info/connected");
        connectedListener = connectedRef.addValueEventListener(new Listener() {
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                boolean online = Boolean.TRUE.equals(snapshot.getValue(Boolean.class));
                findViewById(R.id.offline).setVisibility(online ? View.GONE : View.VISIBLE);
            }
        });
    }

    private abstract class Listener implements ValueEventListener {
        public void onCancelled(@NonNull DatabaseError error) { toast(error.getMessage()); }
    }

    @SuppressWarnings("MissingPermission")
    private void locate() {
        withLocation(location -> {
            if (location == null) return;
            here = location;
            bar("QuickEvac", String.format(Locale.ROOT, "Your location: %.4f, %.4f",
                    location.getLatitude(), location.getLongitude()), false);
            if (map != null) {
                map.setMyLocationEnabled(true);
                map.moveCamera(CameraUpdateFactory.newLatLngZoom(
                        new LatLng(location.getLatitude(), location.getLongitude()), 16));
            }
            refresh();
            checkHazards();
            loadWeather();
        });
    }

    private float distance(double lat, double lng) {
        float[] result = new float[1];
        Location.distanceBetween(here.getLatitude(), here.getLongitude(), lat, lng, result);
        return result[0];
    }

    private boolean full(Models.Area area) {
        return arrivals != null && isFull(area, arrivals.child(area.id));
    }

    /** Redraws the markers and the list, nearest first. Closed areas are hidden, full ones go last. */
    private void refresh() {
        String query = text(R.id.search).toLowerCase(Locale.ROOT);
        shown.clear();
        for (Models.Area a : areas) {
            if (a.open && a.name.toLowerCase(Locale.ROOT).contains(query)) shown.add(a);
        }
        if (here != null) {
            Collections.sort(shown, (a, b) -> Float.compare(distance(a.lat, a.lng), distance(b.lat, b.lng)));
        }
        Collections.sort(shown, (a, b) -> Boolean.compare(full(a), full(b)));
        adapter.clear();
        for (Models.Area a : shown) {
            String metres = here == null ? "Capacity " + a.capacity : String.format(Locale.ROOT, "%.0f m · about %.0f min walk",
                    distance(a.lat, a.lng), Math.max(1, distance(a.lat, a.lng) / 80));
            adapter.add(CardAdapter.row(a.name, metres, full(a) ? "Full" : "Open"));
        }
        if (map == null) return;
        map.clear();
        for (Models.Area a : areas) {
            if (!a.open) continue;
            boolean full = full(a);
            map.addMarker(new MarkerOptions().position(new LatLng(a.lat, a.lng))
                    .title(full ? a.name + " (Full)" : a.name)
                    .alpha(full ? 0.4f : 1f)
                    .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_GREEN)));
        }
        for (Models.Report r : reports) {
            map.addMarker(new MarkerOptions().position(new LatLng(r.lat, r.lng))
                    .title("Hazard: " + r.type).snippet(r.description));
        }
    }

    /** Warns the user when a reported hazard is within 100 m. */
    private void checkHazards() {
        if (here == null) return;
        for (Models.Report r : reports) {
            if (distance(r.lat, r.lng) < 100 && !r.uid.equals(uid()) && warned.add(r.id)) {
                Notifier.show(this, r.id.hashCode(), "You are near a hazard", r.type + ": " + r.description);
            }
        }
    }

    /** Third-party API: Open-Meteo weather (free, no key needed). */
    private void loadWeather() {
        String url = String.format(Locale.US,
                "https://api.open-meteo.com/v1/forecast?latitude=%f&longitude=%f&current=temperature_2m,precipitation",
                here.getLatitude(), here.getLongitude());
        TextView view = findViewById(R.id.weather);
        JsonObjectRequest request = new JsonObjectRequest(Request.Method.GET, url, null, response -> {
            JSONObject current = response.optJSONObject("current");
            if (current == null) return;
            view.setText("Weather now: " + current.optDouble("temperature_2m") + " °C · Rain "
                    + current.optDouble("precipitation") + " mm (Open-Meteo)");
        }, error -> view.setText("Weather not available"));
        Volley.newRequestQueue(this).add(request);
    }

    private void startSos() {
        open(SosActivity.class);
    }

    @Override
    protected void onResume() {
        super.onResume();
        Sensor accelerometer = sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        if (accelerometer != null) sensors.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_UI);
    }

    @Override
    protected void onPause() {
        super.onPause();
        sensors.unregisterListener(this);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        areasRef.removeEventListener(areasListener);
        arrivalsRef.removeEventListener(arrivalsListener);
        reportsRef.removeEventListener(reportsListener);
        alertsRef.removeEventListener(alertsListener);
        connectedRef.removeEventListener(connectedListener);
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        float x = event.values[0], y = event.values[1], z = event.values[2];
        double g = Math.sqrt(x * x + y * y + z * z) / SensorManager.GRAVITY_EARTH;
        if (g > 2.7 && System.currentTimeMillis() - lastShake > 3000) {
            lastShake = System.currentTimeMillis();
            startSos();
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {}
}
