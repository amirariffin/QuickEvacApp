package com.example.quickevac;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.location.Location;
import android.net.Uri;
import android.os.Bundle;
import android.widget.TextView;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.LatLngBounds;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.gms.maps.model.PolylineOptions;
import java.util.Locale;

/** Orange guide line from you to the assembly area. */
public class RouteActivity extends BaseActivity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_route);
        bar("Route", "Follow the orange line", true);
        findViewById(R.id.arrived).setOnClickListener(v -> open(ScanActivity.class));
        findViewById(R.id.blocked).setOnClickListener(v -> open(ReportActivity.class));
        db("areas").child(getIntent().getStringExtra("areaId")).get().addOnSuccessListener(snapshot -> {
            Models.Area area = snapshot.getValue(Models.Area.class);
            if (area == null) {
                finish();
                return;
            }
            show(area);
        }).addOnFailureListener(e -> toast(e.getMessage()));
    }

    private void show(Models.Area area) {
        bar("Route to " + area.name, "Follow the orange line", true);
        LatLng target = new LatLng(area.lat, area.lng);
        SupportMapFragment fragment = (SupportMapFragment) getSupportFragmentManager().findFragmentById(R.id.map);
        fragment.getMapAsync(map -> {
            map.addMarker(new MarkerOptions().position(target).title(area.name));
            map.moveCamera(CameraUpdateFactory.newLatLngZoom(target, 17));
            withLocation(here -> {
                TextView text = findViewById(R.id.distanceText);
                if (here == null) {
                    text.setText("Location not available");
                    return;
                }
                LatLng from = new LatLng(here.getLatitude(), here.getLongitude());
                map.addPolyline(new PolylineOptions().add(from, target).color(0xFFFF6B2C).width(14));
                map.addMarker(new MarkerOptions().position(from).title("You"));
                map.moveCamera(CameraUpdateFactory.newLatLngBounds(
                        new LatLngBounds.Builder().include(from).include(target).build(),
                        getResources().getDisplayMetrics().widthPixels,
                        getResources().getDisplayMetrics().heightPixels / 3, 120));
                float[] metres = new float[1];
                Location.distanceBetween(from.latitude, from.longitude, area.lat, area.lng, metres);
                text.setText(String.format(Locale.ROOT, "%.0f m left · about %.0f min",
                        metres[0], Math.max(1, metres[0] / 80)));
            });
        });
        findViewById(R.id.directions).setOnClickListener(v -> {
            Uri uri = Uri.parse("google.navigation:q=" + area.lat + "," + area.lng + "&mode=w");
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, uri).setPackage("com.google.android.apps.maps"));
            } catch (ActivityNotFoundException e) {
                toast("Google Maps app is not installed");
            }
        });
    }
}
