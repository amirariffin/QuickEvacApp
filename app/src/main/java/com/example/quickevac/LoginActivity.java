package com.example.quickevac;

import android.content.Intent;
import android.os.Bundle;
import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;

public class LoginActivity extends BaseActivity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_login);
        bar("Welcome back", "Log in to continue", false);
        findViewById(R.id.login).setOnClickListener(v -> login());
        findViewById(R.id.signup).setOnClickListener(v -> open(SignUpActivity.class));
    }

    private void login() {
        if (FirebaseApp.getApps(this).isEmpty()) {
            toast("Firebase is not set up yet. Add app/google-services.json (see SETUP.md).");
            return;
        }
        String email = text(R.id.email), password = text(R.id.password);
        if (email.isEmpty() || password.isEmpty()) {
            toast("Enter your email and password");
            return;
        }
        FirebaseAuth.getInstance().signInWithEmailAndPassword(email, password)
                .addOnSuccessListener(r -> {
                    startActivity(new Intent(this, MainActivity.class)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
                })
                .addOnFailureListener(e -> toast(e.getMessage()));
    }
}
