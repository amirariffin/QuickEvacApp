package com.example.quickevac;

import android.content.Intent;
import android.os.Bundle;
import androidx.appcompat.app.AlertDialog;
import java.util.ArrayList;
import java.util.List;

/** Read, update and delete your own reports. Also shows your check-in history. */
public class MyReportsActivity extends ListActivity {
    private final List<Models.Report> reports = new ArrayList<>();

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (getIntent().getBooleanExtra("checkins", false)) {
            header("My check-ins", "Your arrivals at assembly areas");
            watch(db("checkins").orderByChild("uid").equalTo(uid()), () -> {}, child -> {
                Models.Checkin c = child.getValue(Models.Checkin.class);
                adapter.add(CardAdapter.row(c.areaName, when(c.time), "Safe"));
            });
            return;
        }
        header("My hazard reports", "Tap to edit. Press and hold to delete.");
        watch(db("reports").orderByChild("uid").equalTo(uid()), reports::clear, child -> {
            Models.Report r = child.getValue(Models.Report.class);
            reports.add(r);
            adapter.add(CardAdapter.row(r.type, r.description + "\n" + when(r.time), "Edit"));
        });
        list.setOnItemClickListener((p, v, position, id) -> startActivity(
                new Intent(this, ReportActivity.class).putExtra("reportId", reports.get(position).id)));
        list.setOnItemLongClickListener((p, v, position, id) -> {
            Models.Report r = reports.get(position);
            new AlertDialog.Builder(this)
                    .setMessage("Delete this report?")
                    .setPositiveButton("Delete", (d, w) -> db("reports").child(r.id).removeValue())
                    .setNegativeButton("Cancel", null)
                    .show();
            return true;
        });
    }
}
