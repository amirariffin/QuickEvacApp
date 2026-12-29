package com.example.quickevac;

import android.os.Bundle;
import android.widget.Button;
import android.widget.ListView;
import androidx.annotation.NonNull;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.Query;
import com.google.firebase.database.ValueEventListener;
import java.util.ArrayList;
import java.util.List;

/** Base class for screens that show a live list from the database. */
public abstract class ListActivity extends BaseActivity {
    protected ListView list;
    protected CardAdapter adapter;
    private Query query;
    private ValueEventListener listener;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_list);
        list = findViewById(R.id.list);
        adapter = new CardAdapter(this);
        list.setAdapter(adapter);
    }

    protected void header(String title, String hint) {
        bar(title, hint, !(this instanceof AlertsActivity));
    }

    protected void button(int id, String label, Runnable action) {
        Button button = findViewById(id);
        button.setText(label);
        button.setVisibility(android.view.View.VISIBLE);
        button.setOnClickListener(v -> action.run());
    }

    interface Rows { void add(DataSnapshot child); }

    /** Fills the list, newest first. Replaces any earlier list on this screen. */
    protected void watch(Query newQuery, Runnable clear, Rows rows) {
        stop();
        query = newQuery;
        listener = query.addValueEventListener(new ValueEventListener() {
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                clear.run();
                adapter.clear();
                List<DataSnapshot> children = new ArrayList<>();
                for (DataSnapshot child : snapshot.getChildren()) children.add(0, child);
                for (DataSnapshot child : children) rows.add(child);
            }
            public void onCancelled(@NonNull DatabaseError error) { toast(error.getMessage()); }
        });
    }

    private void stop() {
        if (query != null) query.removeEventListener(listener);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        stop();
    }
}
