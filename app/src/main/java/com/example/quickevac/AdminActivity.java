package com.example.quickevac;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import androidx.appcompat.app.AlertDialog;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import java.util.ArrayList;
import java.util.List;

/** Admin: manage assembly areas, show their QR codes, view check-ins and SOS calls. */
public class AdminActivity extends ListActivity {
    private final List<Models.Area> areas = new ArrayList<>();

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        button(R.id.action1, "Add assembly area", this::addArea);
        button(R.id.action2, "View check-ins", this::showCheckins);
        button(R.id.action3, "View SOS calls", this::showSos);
        showAreas();
    }

    private void showAreas() {
        header("Assembly areas", "Tap for the QR code. Press and hold to edit or delete.");
        watch(db("areas"), areas::clear, child -> {
            Models.Area a = child.getValue(Models.Area.class);
            areas.add(a);
            adapter.add(CardAdapter.row(a.name, "Capacity " + a.capacity, a.open ? "Open" : "Closed"));
        });
        list.setOnItemClickListener((p, v, position, id) -> showQr(areas.get(position)));
        list.setOnItemLongClickListener((p, v, position, id) -> {
            edit(areas.get(position));
            return true;
        });
    }

    private void showCheckins() {
        header("Check-ins", "Who has arrived");
        list.setOnItemClickListener(null);
        list.setOnItemLongClickListener(null);
        watch(db("checkins"), () -> {}, child -> {
            Models.Checkin c = child.getValue(Models.Checkin.class);
            adapter.add(CardAdapter.row(c.userName, c.areaName + "\n" + when(c.time), "Safe"));
        });
    }

    private void showSos() {
        header("SOS calls", "Newest first. Tap to call or open the map.");
        list.setOnItemClickListener(null);
        list.setOnItemLongClickListener(null);
        List<Models.Sos> calls = new ArrayList<>();
        watch(db("sos"), calls::clear, child -> {
            Models.Sos s = child.getValue(Models.Sos.class);
            calls.add(s);
            adapter.add(CardAdapter.row(s.userName + " · " + s.phone, s.lat + ", " + s.lng + "\n" + when(s.time), "SOS"));
        });
        list.setOnItemClickListener((p, v, position, id) -> respond(calls.get(position)));
    }

    private void respond(Models.Sos s) {
        boolean hasPhone = s.phone != null && !s.phone.isEmpty();
        boolean hasPlace = s.lat != 0 || s.lng != 0;
        AlertDialog.Builder dialog = new AlertDialog.Builder(this)
                .setTitle(s.userName)
                .setMessage((hasPhone ? "Phone: " + s.phone : "No phone number saved")
                        + "\n" + (hasPlace ? "Location: " + s.lat + ", " + s.lng : "Location not available")
                        + "\nSent: " + when(s.time))
                .setNegativeButton("Close", null);
        if (hasPhone) {
            // Opens the dialer with the number filled in; no call permission needed
            dialog.setPositiveButton("Call", (d, w) -> open(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(s.phone)))));
        }
        if (hasPlace) {
            dialog.setNeutralButton("Open map", (d, w) -> open(new Intent(Intent.ACTION_VIEW,
                    Uri.parse("https://maps.google.com/?q=" + s.lat + "," + s.lng))));
        }
        dialog.show();
    }

    private void open(Intent intent) {
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException e) {
            toast("No app on this phone can open this");
        }
    }

    /** New areas start at the phone's current position. */
    private void addArea() {
        showAreas();
        withLocation(here -> {
            Models.Area area = new Models.Area();
            if (here != null) {
                area.lat = here.getLatitude();
                area.lng = here.getLongitude();
            }
            edit(area);
        });
    }

    private EditText input(LinearLayout form, String hint, String value, int type) {
        EditText input = new EditText(this);
        input.setHint(hint);
        input.setInputType(type);
        input.setText(value);
        form.addView(input);
        return input;
    }

    private void edit(Models.Area area) {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        int number = InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED;
        EditText name = input(form, "Name", area.name, InputType.TYPE_CLASS_TEXT);
        EditText lat = input(form, "Latitude", String.valueOf(area.lat), number);
        EditText lng = input(form, "Longitude", String.valueOf(area.lng), number);
        EditText capacity = input(form, "Capacity", String.valueOf(area.capacity), InputType.TYPE_CLASS_NUMBER);
        CheckBox open = new CheckBox(this);
        open.setText("Open");
        open.setChecked(area.open);
        form.addView(open);

        AlertDialog.Builder dialog = new AlertDialog.Builder(this)
                .setTitle(area.id == null ? "Add area" : "Edit area")
                .setView(form)
                .setPositiveButton("Save", (d, w) -> {
                    try {
                        area.name = name.getText().toString().trim();
                        area.lat = Double.parseDouble(lat.getText().toString());
                        area.lng = Double.parseDouble(lng.getText().toString());
                        area.capacity = Integer.parseInt(capacity.getText().toString());
                    } catch (NumberFormatException e) {
                        toast("Check the numbers and try again");
                        return;
                    }
                    if (area.name.isEmpty()) {
                        toast("Name is required");
                        return;
                    }
                    area.open = open.isChecked();
                    if (area.id == null) area.id = db("areas").push().getKey();
                    db("areas").child(area.id).setValue(area).addOnFailureListener(e -> toast(e.getMessage()));
                })
                .setNegativeButton("Cancel", null);
        if (area.id != null) {
            dialog.setNeutralButton("Delete", (d, w) -> db("areas").child(area.id).removeValue());
        }
        dialog.show();
    }

    private void showQr(Models.Area area) {
        try {
            BitMatrix matrix = new QRCodeWriter().encode(ScanActivity.PREFIX + area.id, BarcodeFormat.QR_CODE, 600, 600);
            Bitmap bitmap = Bitmap.createBitmap(600, 600, Bitmap.Config.RGB_565);
            for (int x = 0; x < 600; x++) {
                for (int y = 0; y < 600; y++) bitmap.setPixel(x, y, matrix.get(x, y) ? 0xFF000000 : 0xFFFFFFFF);
            }
            ImageView image = new ImageView(this);
            image.setImageBitmap(bitmap);
            image.setAdjustViewBounds(true);
            new AlertDialog.Builder(this).setTitle(area.name).setView(image).setPositiveButton("Close", null).show();
        } catch (WriterException e) {
            toast("Cannot create the QR code");
        }
    }
}
