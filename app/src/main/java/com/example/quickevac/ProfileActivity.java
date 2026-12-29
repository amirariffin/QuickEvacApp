package com.example.quickevac;

import android.Manifest;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.appcompat.app.AlertDialog;
import com.google.firebase.auth.FirebaseAuth;
import java.util.HashMap;
import java.util.Map;

public class ProfileActivity extends BaseActivity {
    private String name = "", phone = "", contact = "";

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_profile);
        setupNav();
        bar("Profile", "", false);
        for (int id : new int[]{R.id.meBadge, R.id.contactBadge}) CardAdapter.paint(findViewById(id), "Edit");
        db("users").child(uid()).get().addOnSuccessListener(user -> {
            name = value(user.child("name").getValue(String.class));
            phone = value(user.child("phone").getValue(String.class));
            contact = value(user.child("contact").getValue(String.class));
            show();
            if ("admin".equals(user.child("role").getValue(String.class))) {
                findViewById(R.id.admin).setVisibility(View.VISIBLE);
            }
        });
        tap(R.id.me, this::edit);
        tap(R.id.contact, this::edit);
        tap(R.id.reports, () -> open(MyReportsActivity.class));
        tap(R.id.history, () -> startActivity(
                new Intent(this, MyReportsActivity.class).putExtra("checkins", true)));
        tap(R.id.notifications, this::notificationSettings);
        tap(R.id.shake, () -> toast("Shake the phone on the map screen to send an SOS"));
        tap(R.id.offline, () -> toast("Assembly areas are saved on this phone and work without internet"));
        tap(R.id.admin, () -> open(AdminActivity.class));
        tap(R.id.logout, () -> {
            FirebaseAuth.getInstance().signOut();
            startActivity(new Intent(this, LoginActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        });
    }

    private void tap(int id, Runnable action) {
        findViewById(id).setOnClickListener(v -> action.run());
    }

    private String value(String text) {
        return text == null ? "" : text;
    }

    private void show() {
        ((TextView) findViewById(R.id.meTitle)).setText(name.isEmpty() ? "Your name" : name);
        String email = value(FirebaseAuth.getInstance().getCurrentUser().getEmail());
        ((TextView) findViewById(R.id.meText)).setText(email + " · " + phone);
        ((TextView) findViewById(R.id.contactText)).setText(contact.isEmpty() ? "Not set" : contact);
    }

    @Override
    protected void onResume() {
        super.onResume();
        boolean on = Build.VERSION.SDK_INT < 33 || has(Manifest.permission.POST_NOTIFICATIONS);
        TextView badge = findViewById(R.id.notificationsBadge);
        badge.setText(on ? "On" : "Off");
        CardAdapter.paint(badge, on ? "On" : "Closed");
    }

    private void notificationSettings() {
        if (Build.VERSION.SDK_INT >= 26) {
            startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()));
        }
    }

    private EditText input(LinearLayout form, String hint, String text, int type) {
        EditText input = new EditText(this);
        input.setHint(hint);
        input.setInputType(type);
        input.setText(text);
        form.addView(input);
        return input;
    }

    private void edit() {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(48, 16, 48, 0);
        EditText nameInput = input(form, "Full name", name, InputType.TYPE_CLASS_TEXT);
        EditText phoneInput = input(form, "Phone number", phone, InputType.TYPE_CLASS_PHONE);
        EditText contactInput = input(form, "Emergency contact phone", contact, InputType.TYPE_CLASS_PHONE);
        new AlertDialog.Builder(this)
                .setTitle("Edit profile")
                .setView(form)
                .setPositiveButton("Save", (d, w) -> {
                    name = nameInput.getText().toString().trim();
                    phone = phoneInput.getText().toString().trim();
                    contact = contactInput.getText().toString().trim();
                    Map<String, Object> changes = new HashMap<>();
                    changes.put("name", name);
                    changes.put("phone", phone);
                    changes.put("contact", contact);
                    db("users").child(uid()).updateChildren(changes)
                            .addOnFailureListener(e -> toast(e.getMessage()));
                    show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }
}
