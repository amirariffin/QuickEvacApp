package com.example.quickevac;

import android.Manifest;
import android.graphics.Bitmap;
import android.media.MediaRecorder;
import android.os.Bundle;
import android.util.Base64;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Spinner;
import android.widget.TextView;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Locale;

/** Creates a new hazard report, or edits one when "reportId" is passed in. */
public class ReportActivity extends BaseActivity {
    private static final String[] TYPES = {"Blocked road", "Flooding", "Fire or smoke", "Other"};
    private Models.Report report = new Models.Report();
    private MediaRecorder recorder;
    private File audioFile;
    private boolean hasLocation;

    private final ActivityResultLauncher<Void> camera = registerForActivityResult(
            new ActivityResultContracts.TakePicturePreview(), this::onPhoto);
    private final ActivityResultLauncher<String> cameraPermission = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), ok -> { if (ok) camera.launch(null); });
    private final ActivityResultLauncher<String> micPermission = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), ok -> { if (ok) toggleRecording(); });

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_report);
        setupNav();
        bar("Report a hazard", "Help others avoid it", getIntent().hasExtra("reportId"));
        ((Spinner) findViewById(R.id.type)).setAdapter(
                new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, TYPES));

        findViewById(R.id.photo).setOnClickListener(v -> {
            if (has(Manifest.permission.CAMERA)) camera.launch(null);
            else cameraPermission.launch(Manifest.permission.CAMERA);
        });
        findViewById(R.id.record).setOnClickListener(v -> {
            if (has(Manifest.permission.RECORD_AUDIO)) toggleRecording();
            else micPermission.launch(Manifest.permission.RECORD_AUDIO);
        });
        findViewById(R.id.play).setOnClickListener(v -> Media.play(this, report.voice));
        findViewById(R.id.submit).setOnClickListener(v -> save());

        String id = getIntent().getStringExtra("reportId");
        if (id == null) {
            withLocation(location -> {
                if (location != null) {
                    report.lat = location.getLatitude();
                    report.lng = location.getLongitude();
                    hasLocation = true;
                }
                showLocation();
            });
        } else {
            findViewById(R.id.submit).setEnabled(false);
            db("reports").child(id).get().addOnSuccessListener(snapshot -> {
                Models.Report found = snapshot.getValue(Models.Report.class);
                if (found == null) {
                    finish();
                    return;
                }
                report = found;
                hasLocation = true;
                fill();
                findViewById(R.id.submit).setEnabled(true);
            });
        }
    }

    private void fill() {
        bar("Edit report", "", true);
        for (int i = 0; i < TYPES.length; i++) {
            if (TYPES[i].equals(report.type)) ((Spinner) findViewById(R.id.type)).setSelection(i);
        }
        ((EditText) findViewById(R.id.description)).setText(report.description);
        if (report.photo != null) ((ImageView) findViewById(R.id.preview)).setImageBitmap(Media.decode(report.photo));
        findViewById(R.id.play).setVisibility(report.voice != null ? android.view.View.VISIBLE : android.view.View.GONE);
        ((Button) findViewById(R.id.submit)).setText("Save changes");
        showLocation();
    }

    private void showLocation() {
        ((TextView) findViewById(R.id.location)).setText(hasLocation
                ? String.format(Locale.ROOT, "Location: %.5f, %.5f", report.lat, report.lng)
                : "Location not found. Turn on GPS and reopen this screen.");
    }

    private void onPhoto(Bitmap bitmap) {
        if (bitmap == null) return;
        report.photo = Media.encode(bitmap);
        ((ImageView) findViewById(R.id.preview)).setImageBitmap(bitmap);
    }

    private void toggleRecording() {
        TextView button = findViewById(R.id.record);
        if (recorder != null) {
            stopRecording();
            return;
        }
        audioFile = new File(getCacheDir(), "note.m4a");
        recorder = new MediaRecorder();
        recorder.setAudioSource(MediaRecorder.AudioSource.MIC);
        recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
        recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
        recorder.setAudioEncodingBitRate(32000);
        recorder.setOutputFile(audioFile.getAbsolutePath());
        recorder.setMaxDuration(15000);
        recorder.setOnInfoListener((r, what, extra) -> {
            if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED) stopRecording();
        });
        try {
            recorder.prepare();
            recorder.start();
            button.setText("Stop recording");
        } catch (IOException | RuntimeException e) {
            recorder.release();
            recorder = null;
            toast("Cannot record audio");
        }
    }

    private void stopRecording() {
        if (recorder == null) return;
        try {
            recorder.stop();
            if (android.os.Build.VERSION.SDK_INT >= 26) {
                report.voice = Base64.encodeToString(Files.readAllBytes(audioFile.toPath()), Base64.NO_WRAP);
            } else {
                try (java.io.FileInputStream in = new java.io.FileInputStream(audioFile)) {
                    byte[] bytes = new byte[(int) audioFile.length()];
                    new java.io.DataInputStream(in).readFully(bytes);
                    report.voice = Base64.encodeToString(bytes, Base64.NO_WRAP);
                }
            }
            findViewById(R.id.play).setVisibility(android.view.View.VISIBLE);
        } catch (IOException | RuntimeException e) {
            toast("Recording was too short");
        }
        recorder.release();
        recorder = null;
        ((TextView) findViewById(R.id.record)).setText("Record voice note");
    }

    private void save() {
        stopRecording();
        report.type = ((Spinner) findViewById(R.id.type)).getSelectedItem().toString();
        report.description = text(R.id.description);
        if (report.description.isEmpty()) {
            toast("Describe the hazard");
            return;
        }
        if (!hasLocation) {
            toast("Still waiting for your location");
            return;
        }
        if (report.id == null) {
            report.id = db("reports").push().getKey();
            report.uid = uid();
            report.time = System.currentTimeMillis();
        }
        db("reports").child(report.id).setValue(report).addOnFailureListener(e -> toast(e.getMessage()));
        toast("Report saved");
        finish();
    }

    @Override
    protected void onStop() {
        super.onStop();
        stopRecording();
    }
}
