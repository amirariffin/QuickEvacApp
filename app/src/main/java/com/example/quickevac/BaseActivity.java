package com.example.quickevac;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Location;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import java.text.DateFormat;
import java.util.Date;

/** Shared helpers used by every screen. */
public abstract class BaseActivity extends AppCompatActivity {

    interface LocationResult { void onLocation(Location location); }

    /** People who checked in during the last 12 hours, from arrivals/{areaId}. */
    static int headCount(com.google.firebase.database.DataSnapshot arrivals) {
        int count = 0;
        for (com.google.firebase.database.DataSnapshot person : arrivals.getChildren()) {
            if (isRecent(person)) count++;
        }
        return count;
    }

    static boolean isRecent(com.google.firebase.database.DataSnapshot person) {
        Long time = person.getValue(Long.class);
        return time != null && time > System.currentTimeMillis() - 12 * 60 * 60 * 1000L;
    }

    /** Full for this user: no space left and they are not already counted. */
    boolean isFull(Models.Area area, com.google.firebase.database.DataSnapshot arrivals) {
        return area.capacity > 0 && arrivals != null && headCount(arrivals) >= area.capacity
                && !isRecent(arrivals.child(uid()));
    }

    protected String uid() {
        return FirebaseAuth.getInstance().getUid();
    }

    protected DatabaseReference db(String path) {
        return FirebaseDatabase.getInstance().getReference(path);
    }

    protected String text(int id) {
        return ((EditText) findViewById(id)).getText().toString().trim();
    }

    protected void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    protected String when(long time) {
        return DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(new Date(time));
    }

    protected boolean has(String permission) {
        return ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED;
    }

    protected void open(Class<?> screen) {
        startActivity(new Intent(this, screen));
    }

    /** Gives the current GPS position, or null if it is not available. */
    protected void withLocation(LocationResult result) {
        if (!has(Manifest.permission.ACCESS_FINE_LOCATION) && !has(Manifest.permission.ACCESS_COARSE_LOCATION)) {
            result.onLocation(null);
            return;
        }
        LocationServices.getFusedLocationProviderClient(this)
                .getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                .addOnSuccessListener(result::onLocation)
                .addOnFailureListener(e -> result.onLocation(null));
    }

    /** Navy header at the top of a screen. */
    protected void bar(String title, String subtitle, boolean back) {
        ((TextView) findViewById(R.id.title)).setText(title);
        TextView line = findViewById(R.id.subtitle);
        line.setText(subtitle);
        line.setVisibility(subtitle.isEmpty() ? View.GONE : View.VISIBLE);
        View arrow = findViewById(R.id.back);
        arrow.setVisibility(back ? View.VISIBLE : View.GONE);
        arrow.setOnClickListener(v -> finish());
    }

    /** Bottom navigation bar. */
    protected void setupNav() {
        link(R.id.navMap, MainActivity.class);
        link(R.id.navAlerts, AlertsActivity.class);
        link(R.id.navScan, ScanActivity.class);
        link(R.id.navReport, ReportActivity.class);
        link(R.id.navProfile, ProfileActivity.class);
    }

    private void link(int id, Class<?> screen) {
        View item = findViewById(id);
        if (item == null) return;
        if (getClass() == screen && screen != ScanActivity.class) {
            item.setBackgroundResource(R.drawable.bg_navon);
            ((TextView) item).setTextColor(0xFF0F1B2D);
        }
        item.setOnClickListener(v -> {
            if (getClass() != screen) {
                startActivity(new Intent(this, screen).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT));
            }
        });
    }
}
