package com.example.quickevac;

import android.Manifest;
import android.location.Location;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.ResultPoint;
import com.journeyapps.barcodescanner.BarcodeCallback;
import com.journeyapps.barcodescanner.BarcodeResult;
import com.journeyapps.barcodescanner.BarcodeView;
import com.journeyapps.barcodescanner.DefaultDecoderFactory;
import java.util.Collections;
import java.util.List;

/** Scans the QR code at an assembly area and records a check-in. */
public class ScanActivity extends BaseActivity {
    static final String PREFIX = "QUICKEVAC:";
    private static final float MAX_METRES = 50;

    private BarcodeView camera;
    private boolean torch, scanned;

    private final ActivityResultLauncher<String[]> permissions = registerForActivityResult(
            new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                if (has(Manifest.permission.CAMERA)) camera.resume();
                else toast("Camera permission is needed to scan");
            });

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_scan);
        setupNav();
        bar("Check in", "Scan the QR code at the assembly area", false);
        camera = findViewById(R.id.camera);
        camera.setDecoderFactory(new DefaultDecoderFactory(Collections.singletonList(BarcodeFormat.QR_CODE)));
        Button light = findViewById(R.id.torch);
        light.setOnClickListener(v -> {
            torch = !torch;
            camera.setTorch(torch);
            light.setText(torch ? "Turn off flashlight" : "Turn on flashlight");
        });
        findViewById(R.id.home).setOnClickListener(v -> {
            open(MainActivity.class);
            finish();
        });
        listen();
        if (!has(Manifest.permission.CAMERA) || !has(Manifest.permission.ACCESS_FINE_LOCATION)) {
            permissions.launch(new String[]{Manifest.permission.CAMERA,
                    Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION});
        }
    }

    private void listen() {
        camera.decodeSingle(new BarcodeCallback() {
            @Override
            public void barcodeResult(BarcodeResult result) { handle(result.getText()); }

            @Override
            public void possibleResultPoints(List<ResultPoint> points) {}
        });
    }

    /** Lets the user try again after a wrong code. */
    private void retry(String message) {
        toast(message);
        camera.postDelayed(this::listen, 2000);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!scanned && has(Manifest.permission.CAMERA)) camera.resume();
    }

    @Override
    protected void onPause() {
        super.onPause();
        camera.pause();
    }

    private void handle(String code) {
        if (code == null) return;
        String areaId = code.startsWith(PREFIX) ? code.substring(PREFIX.length()) : "";
        if (!areaId.matches("[A-Za-z0-9_-]+")) {
            retry("This is not a QuickEvac assembly area code");
            return;
        }
        db("areas").child(areaId).get().addOnSuccessListener(snapshot -> {
            Models.Area area = snapshot.getValue(Models.Area.class);
            if (area == null) {
                retry("Assembly area not found");
            } else if (!area.open) {
                retry(area.name + " is closed. Go to another assembly area.");
            } else {
                checkDistance(area);
            }
        }).addOnFailureListener(e -> retry(e.getMessage()));
    }

    /** Check-in is only allowed within 50 m of the assembly area. */
    private void checkDistance(Models.Area area) {
        toast("Checking your location…");
        withLocation(here -> {
            if (here == null) {
                retry("Location not found. Turn on GPS and allow precise location.");
                return;
            }
            float[] metres = new float[1];
            Location.distanceBetween(here.getLatitude(), here.getLongitude(), area.lat, area.lng, metres);
            if (metres[0] > MAX_METRES) {
                retry("You are " + Math.round(metres[0]) + " m from " + area.name
                        + ". Move within 50 m to check in.");
                return;
            }
            db("arrivals").child(area.id).get().addOnCompleteListener(task -> {
                if (task.isSuccessful() && isFull(area, task.getResult())) {
                    retry(area.name + " is full. Go to another assembly area.");
                } else {
                    checkIn(area);
                }
            });
        });
    }

    private void checkIn(Models.Area area) {
        db("users").child(uid()).child("name").get().addOnCompleteListener(task -> {
            Models.Checkin checkin = new Models.Checkin();
            checkin.uid = uid();
            checkin.userName = task.isSuccessful() ? task.getResult().getValue(String.class) : "";
            checkin.areaId = area.id;
            checkin.areaName = area.name;
            checkin.time = System.currentTimeMillis();
            db("checkins").push().setValue(checkin).addOnFailureListener(e -> toast(e.getMessage()));
            // One entry per person, so scanning twice still counts as 1
            db("arrivals").child(area.id).child(uid()).setValue(checkin.time)
                    .addOnFailureListener(e -> toast("Head count not updated: " + e.getMessage()));
            scanned = true;
            camera.pause();
            bar("Checked in", "", false);
            findViewById(R.id.scanner).setVisibility(View.GONE);
            findViewById(R.id.done).setVisibility(View.VISIBLE);
            ((TextView) findViewById(R.id.result)).setText(area.name + "\nArrival time: " + when(checkin.time)
                    + "\nThe admin can now see that you are safe.");
        });
    }
}
