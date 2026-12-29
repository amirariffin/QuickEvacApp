package com.example.quickevac;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.MediaPlayer;
import android.util.Base64;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

/** Turns small photos and voice notes into text so they can be saved in the database. */
public class Media {
    static String encode(Bitmap bitmap) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        bitmap.compress(Bitmap.CompressFormat.JPEG, 80, out);
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP);
    }

    static Bitmap decode(String photo) {
        byte[] bytes = Base64.decode(photo, Base64.DEFAULT);
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
    }

    static void play(Context context, String voice) {
        try {
            File file = new File(context.getCacheDir(), "play.m4a");
            try (FileOutputStream out = new FileOutputStream(file)) {
                out.write(Base64.decode(voice, Base64.DEFAULT));
            }
            MediaPlayer player = new MediaPlayer();
            player.setDataSource(file.getAbsolutePath());
            player.setOnCompletionListener(MediaPlayer::release);
            player.prepare();
            player.start();
        } catch (IOException e) {
            android.widget.Toast.makeText(context, "Cannot play audio", android.widget.Toast.LENGTH_SHORT).show();
        }
    }
}
