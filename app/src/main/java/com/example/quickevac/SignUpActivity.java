package com.example.quickevac;

import android.content.Intent;
import android.os.Bundle;
import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;
import java.util.HashMap;
import java.util.Map;

public class SignUpActivity extends BaseActivity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_signup);
        bar("Create account", "", true);
        findViewById(R.id.signup).setOnClickListener(v -> signUp());
    }

    private void signUp() {
        if (FirebaseApp.getApps(this).isEmpty()) {
            toast("Firebase is not set up yet. Add app/google-services.json (see SETUP.md).");
            return;
        }
        String name = text(R.id.name), email = text(R.id.email), phone = text(R.id.phone);
        String password = text(R.id.password);
        if (name.isEmpty() || email.isEmpty() || phone.isEmpty()) {
            toast("Fill in all fields");
        } else if (password.length() < 8 || !password.equals(text(R.id.confirm))) {
            toast("Passwords must match and have at least 8 characters");
        } else {
            FirebaseAuth.getInstance().createUserWithEmailAndPassword(email, password)
                    .addOnSuccessListener(r -> {
                        Map<String, Object> user = new HashMap<>();
                        user.put("name", name);
                        user.put("email", email);
                        user.put("phone", phone);
                        db("users").child(uid()).updateChildren(user);
                        startActivity(new Intent(this, MainActivity.class)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
                    })
                    .addOnFailureListener(e -> toast(e.getMessage()));
        }
    }
}
