package com.example.quickevac;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.view.View;
import android.widget.TextView;
import com.google.firebase.database.DataSnapshot;
import java.util.Locale;

/** Counts down 5 seconds, then records the SOS with the GPS position. */
public class SosActivity extends BaseActivity {
    private CountDownTimer timer;
    private boolean done;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_sos);
        bar("Send SOS", "Emergency help request", true);
        findViewById(R.id.cancel).setOnClickListener(v -> finish());
        findViewById(R.id.home).setOnClickListener(v -> finish());
        findViewById(R.id.send).setOnClickListener(v -> send());
        timer = new CountDownTimer(5000, 1000) {
            public void onTick(long left) {
                ((TextView) findViewById(R.id.countdown)).setText("Sending in " + (left / 1000 + 1));
            }
            public void onFinish() { send(); }
        }.start();
    }

    private void send() {
        if (done) return;
        done = true;
        timer.cancel();
        findViewById(R.id.counting).setVisibility(View.GONE);
        findViewById(R.id.sent).setVisibility(View.VISIBLE);
        ((TextView) findViewById(R.id.whereText)).setText("Finding your location…");
        withLocation(here -> db("users").child(uid()).get().addOnCompleteListener(task -> {
            DataSnapshot user = task.isSuccessful() ? task.getResult() : null;
            Models.Sos sos = new Models.Sos();
            sos.uid = uid();
            sos.userName = user == null ? "" : user.child("name").getValue(String.class);
            sos.phone = user == null ? "" : user.child("phone").getValue(String.class);
            sos.time = System.currentTimeMillis();
            String where = "Location not available";
            if (here != null) {
                sos.lat = here.getLatitude();
                sos.lng = here.getLongitude();
                where = String.format(Locale.ROOT, "%.5f, %.5f", sos.lat, sos.lng);
            }
            ((TextView) findViewById(R.id.whereText)).setText(where);
            db("sos").push().setValue(sos).addOnFailureListener(e -> toast(e.getMessage()));

            String contact = user == null ? null : user.child("contact").getValue(String.class);
            if (contact == null || contact.isEmpty()) return;
            ((TextView) findViewById(R.id.toldText)).setText("Admin. Text your contact below.");
            String body = here == null ? "SOS! I need help."
                    : "SOS! I need help. https://maps.google.com/?q=" + sos.lat + "," + sos.lng;
            View sms = findViewById(R.id.sms);
            sms.setVisibility(View.VISIBLE);
            // Opens the SMS app with the message ready; the user presses send
            sms.setOnClickListener(v -> {
                try {
                    startActivity(new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(contact)))
                            .putExtra("sms_body", body));
                } catch (ActivityNotFoundException e) {
                    toast("No SMS app on this device");
                }
            });
        }));
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        timer.cancel();
    }
}
