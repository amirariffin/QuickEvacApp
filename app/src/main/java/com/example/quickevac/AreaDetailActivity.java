package com.example.quickevac;

import android.content.Intent;
import android.location.Location;
import android.os.Bundle;
import android.widget.TextView;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.MarkerOptions;
import java.util.Locale;

public class AreaDetailActivity extends BaseActivity {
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
        ((TextView) findViewById(R.id.statusText)).setText(area.open ? "Safe to use" : "Do not go here");
        TextView badge = findViewById(R.id.statusBadge);
        badge.setText(area.open ? "Open" : "Closed");
        CardAdapter.paint(badge, area.open ? "Open" : "Closed");
        ((TextView) findViewById(R.id.capacityText)).setText("Up to " + area.capacity + " people");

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
}
