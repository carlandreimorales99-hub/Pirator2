package com.darkangel.piratormenu;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.widget.*;

public class SetupActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(40, 100, 40, 40);
        add(c, "1. Allow display over other apps", () -> startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()))));
        add(c, "2. Allow Shizuku (start Shizuku first)", () -> {
            Bridge br = new Bridge();
            String s = br.shizukuStatus();
            if (s.equals("no_permission")) br.requestShizukuPermission();
            else Toast.makeText(this, s.equals("ready") ? "Shizuku OK" : "Shizuku is not running", Toast.LENGTH_LONG).show();
        });
        TextView label = new TextView(this);
        label.setText("Game data folder (Android/data/...)");
        c.addView(label);
        final EditText folder = new EditText(this);
        folder.setSingleLine(true);
        folder.setText(getSharedPreferences("pm", 0).getString("game", Bridge.DEFAULT_GAME));
        c.addView(folder);
        add(c, "3. Show floating menu", () -> {
            String g = folder.getText().toString().trim();
            if (!g.matches("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+")) g = Bridge.DEFAULT_GAME;
            folder.setText(g);
            getSharedPreferences("pm", 0).edit().putString("game", g).apply();
            Bridge.game = g;
            if (!Settings.canDrawOverlays(this)) { Toast.makeText(this, "Do step 1 first", Toast.LENGTH_LONG).show(); return; }
            Intent i = new Intent(this, FloatingService.class);
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(i); else startService(i);
            moveTaskToBack(true);
        });
        add(c, "Remove floating menu", () -> stopService(new Intent(this, FloatingService.class)));
        setContentView(c);
    }

    private void add(LinearLayout c, String text, Runnable r) {
        Button x = new Button(this);
        x.setText(text);
        x.setAllCaps(false);
        x.setOnClickListener(v -> r.run());
        c.addView(x);
    }
}
