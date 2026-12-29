package com.example.quickevac;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;

public class SplashActivity extends BaseActivity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_splash);
        boolean signedIn = !FirebaseApp.getApps(this).isEmpty()
                && FirebaseAuth.getInstance().getCurrentUser() != null;
        if (!signedIn) {
            android.view.View start = findViewById(R.id.start);
            start.setVisibility(android.view.View.VISIBLE);
            start.setOnClickListener(v -> {
                open(LoginActivity.class);
                finish();
            });
            return;
        }
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            open(MainActivity.class);
            finish();
        }, 1500);
    }
}
