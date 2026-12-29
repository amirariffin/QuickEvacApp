package com.example.quickevac;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.TextView;
import java.util.ArrayList;

/** Draws each list row as a card with a title, a second line and a coloured badge. */
public class CardAdapter extends ArrayAdapter<String> {
    private static final String SEP = "\u001F";

    CardAdapter(Context context) {
        super(context, R.layout.row_card, R.id.rowTitle, new ArrayList<>());
    }

    static String row(String title, String sub, String badge) {
        return title + SEP + sub + SEP + badge;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        View view = super.getView(position, convertView, parent);
        String[] parts = getItem(position).split(SEP, -1);
        ((TextView) view.findViewById(R.id.rowTitle)).setText(parts[0]);
        ((TextView) view.findViewById(R.id.rowSub)).setText(parts.length > 1 ? parts[1] : "");
        TextView badge = view.findViewById(R.id.rowBadge);
        String label = parts.length > 2 ? parts[2] : "";
        badge.setVisibility(label.isEmpty() ? View.GONE : View.VISIBLE);
        badge.setText(label);
        paint(badge, label);
        return view;
    }

    static void paint(TextView badge, String label) {
        int back = 0xFFDDEBDD, front = 0xFF1E5B2A;
        if (label.equals("High") || label.equals("Closed") || label.equals("Full") || label.equals("SOS")) {
            back = 0xFFFBE0D8;
            front = 0xFF9B2C12;
        } else if (label.equals("Medium")) {
            back = 0xFFFCEBC4;
            front = 0xFF6E4B00;
        } else if (label.equals("Info") || label.equals("Edit")) {
            back = 0xFFDCE6F7;
            front = 0xFF1D3F7A;
        }
        badge.getBackground().mutate().setTint(back);
        badge.setTextColor(front);
    }
}
