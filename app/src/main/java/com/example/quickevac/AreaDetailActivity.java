package com.example.quickevac;

import android.content.Intent;
import android.location.Location;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import androidx.annotation.NonNull;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.ValueEventListener;
import java.util.Locale;

public class AreaDetailActivity extends BaseActivity {
    private DatabaseReference arrivals;
    private ValueEventListener counter;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_area);
        bar("Assembly area", "", true);
        String areaId = getIntent().getStringExtra("areaId");
        db("areas").child(areaId).get().addOnSuccessListener(snapshot -> {
            Models.Area area = snapshot.getValue(Models.Area.class);
            if (area == null) {
                finish();
                return;
            }
            show(area);
        }).addOnFailureListener(e -> toast(e.getMessage()));
    }

    private void show(Models.Area area) {
        LatLng target = new LatLng(area.lat, area.lng);
        bar(area.name, "", true);
        showAvailability(area, false);
        countArrivals(area);

        SupportMapFragment fragment = (SupportMapFragment) getSupportFragmentManager().findFragmentById(R.id.map);
        fragment.getMapAsync(map -> {
            map.addMarker(new MarkerOptions().position(target).title(area.name));
            map.moveCamera(CameraUpdateFactory.newLatLngZoom(target, 17));
        });
        withLocation(here -> {
            TextView text = findViewById(R.id.distanceText);
            if (here == null) {
                text.setText("Location not available");
                return;
            }
            float[] metres = new float[1];
            Location.distanceBetween(here.getLatitude(), here.getLongitude(), area.lat, area.lng, metres);
            text.setText(String.format(Locale.ROOT, "%.0f m · about %.0f min walk",
                    metres[0], Math.max(1, metres[0] / 80)));
        });
        findViewById(R.id.navigate).setOnClickListener(v -> startActivity(
                new Intent(this, RouteActivity.class).putExtra("areaId", area.id)));
    }

    /** Disables the route button when the area is closed or full. */
    private void showAvailability(Models.Area area, boolean full) {
        String label = !area.open ? "Closed" : full ? "Full" : "Open";
        ((TextView) findViewById(R.id.statusText)).setText(!area.open ? "Do not go here"
                : full ? "No space left. Choose another area." : "Safe to use");
        TextView badge = findViewById(R.id.statusBadge);
        badge.setText(label);
        CardAdapter.paint(badge, label);
        boolean usable = area.open && !full;
        View button = findViewById(R.id.navigate);
        button.setEnabled(usable);
        button.setAlpha(usable ? 1f : 0.4f);
    }

    /** Live number of people who checked in here during the last 12 hours. */
    private void countArrivals(Models.Area area) {
        TextView text = findViewById(R.id.capacityText);
        arrivals = db("arrivals").child(area.id);
        counter = arrivals.addValueEventListener(new ValueEventListener() {
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                int count = headCount(snapshot);
                showAvailability(area, isFull(area, snapshot));
                text.setText(area.capacity > 0
                        ? count + " of " + area.capacity + " people checked in"
                        : count + " checked in (capacity not set)");
            }
            public void onCancelled(@NonNull DatabaseError error) {
                text.setText("Count not available");
            }
        });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (counter != null) arrivals.removeEventListener(counter);
    }
}
