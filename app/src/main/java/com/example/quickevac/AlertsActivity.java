package com.example.quickevac;

import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.LinearLayout;
import androidx.appcompat.app.AlertDialog;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Alerts list with spoken audio. Admins can send, edit and delete alerts. */
public class AlertsActivity extends ListActivity {
    private final List<Models.Alert> alerts = new ArrayList<>();
    private TextToSpeech speech;
    private boolean admin;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setupNav();
        findViewById(R.id.navBar).setVisibility(android.view.View.VISIBLE);
        header("Alerts", "Tap an alert to hear it");
        button(R.id.action2, "Play audio alert", () -> {
            if (alerts.isEmpty()) toast("No alerts yet");
            else say(alerts.get(0));
        });
        button(R.id.action3, "Preview push notification", () -> {
            if (alerts.isEmpty()) toast("No alerts yet");
            else Notifier.show(this, 1, alerts.get(0).title, alerts.get(0).message);
        });
        speech = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS) speech.setLanguage(Locale.US);
        });
        watch(db("alerts").orderByChild("time"), alerts::clear, child -> {
            Models.Alert a = child.getValue(Models.Alert.class);
            alerts.add(a);
            adapter.add(CardAdapter.row(a.title, a.message + "\n" + when(a.time), a.level));
        });
        list.setOnItemClickListener((p, v, position, id) -> {
            say(alerts.get(position));
        });
        db("users").child(uid()).child("role").get().addOnSuccessListener(s -> {
            admin = "admin".equals(s.getValue(String.class));
            if (!admin) return;
            header("Alerts", "Tap to hear. Press and hold to edit or delete.");
            button(R.id.action1, "New alert", () -> edit(new Models.Alert()));
        });
        list.setOnItemLongClickListener((p, v, position, id) -> {
            if (admin) edit(alerts.get(position));
            return true;
        });
    }

    private void say(Models.Alert a) {
        speech.speak(a.title + ". " + a.message, TextToSpeech.QUEUE_FLUSH, null, a.id);
    }

    private void edit(Models.Alert alert) {
        EditText title = new EditText(this), message = new EditText(this);
        title.setHint("Title");
        message.setHint("Message");
        title.setText(alert.title);
        message.setText(alert.message);
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.addView(title);
        form.addView(message);
        String[] levels = {"Info", "Medium", "High"};
        Spinner level = new Spinner(this);
        level.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, levels));
        level.setSelection(Math.max(0, java.util.Arrays.asList(levels).indexOf(alert.level)));
        form.addView(level);
        AlertDialog.Builder dialog = new AlertDialog.Builder(this)
                .setTitle(alert.id == null ? "New alert" : "Edit alert")
                .setView(form)
                .setPositiveButton("Save", (d, w) -> {
                    alert.title = title.getText().toString().trim();
                    alert.message = message.getText().toString().trim();
                    alert.level = level.getSelectedItem().toString();
                    if (alert.title.isEmpty()) {
                        toast("Title is required");
                        return;
                    }
                    if (alert.id == null) {
                        alert.id = db("alerts").push().getKey();
                        alert.time = System.currentTimeMillis();
                    }
                    db("alerts").child(alert.id).setValue(alert);
                })
                .setNegativeButton("Cancel", null);
        if (alert.id != null) {
            dialog.setNeutralButton("Delete", (d, w) -> db("alerts").child(alert.id).removeValue());
        }
        dialog.show();
    }

    @Override
    protected void onDestroy() {
        speech.shutdown();
        super.onDestroy();
    }
}
