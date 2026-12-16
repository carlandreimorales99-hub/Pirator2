package com.darkangel.piratormenu;

import android.app.*;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.view.*;
import android.webkit.*;
import android.widget.*;

public class FloatingService extends Service {
    private WindowManager wm;
    private ImageView icon;
    private LinearLayout panel;
    private WebView web;
    private WindowManager.LayoutParams iconLp, panelLp;
    private boolean shown;
    private Thread watcher;

    @Override public IBinder onBind(Intent i) { return null; }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private WindowManager.LayoutParams params(int w, int h, int flags) {
        int type = Build.VERSION.SDK_INT >= 26 ? 2038 : 2002;
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(w, h, type, flags, -3);
        lp.gravity = Gravity.TOP | Gravity.START;
        return lp;
    }

    @Override public void onCreate() {
        super.onCreate();
        Bridge.game = getSharedPreferences("pm", 0).getString("game", Bridge.DEFAULT_GAME);
        if (Build.VERSION.SDK_INT >= 26) {
            getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel("pm", "Pirator Menu", NotificationManager.IMPORTANCE_LOW));
        }
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, "pm") : new Notification.Builder(this);
        Notification n = b.setSmallIcon(R.drawable.ic_float).setContentTitle("Pirator Menu is running").build();
        if (Build.VERSION.SDK_INT >= 34) startForeground(1, n, 1073741824); else startForeground(1, n);
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        icon = new ImageView(this);
        icon.setImageResource(R.drawable.ic_float);
        iconLp = params(dp(46), dp(46), WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
        iconLp.y = dp(90);
        drag(icon, icon, iconLp, this::toggle);
        wm.addView(icon, iconLp);
        watcher = new Thread(() -> {
            Handler ui = new Handler(Looper.getMainLooper());
            while (!Thread.currentThread().isInterrupted()) {
                final boolean inGame = Bridge.gameInFront();
                ui.post(() -> { if (icon != null) icon.setVisibility(inGame ? View.VISIBLE : View.GONE); });
                try { Thread.sleep(1500); } catch (InterruptedException e) { return; }
            }
        });
        watcher.start();
    }

    private void drag(View handle, final View window, final WindowManager.LayoutParams lp, final Runnable click) {
        handle.setOnTouchListener(new View.OnTouchListener() {
            float dx, dy; int sx, sy; boolean moved;
            @Override public boolean onTouch(View v, MotionEvent e) {
                if (e.getAction() == MotionEvent.ACTION_DOWN) {
                    sx = lp.x; sy = lp.y; dx = e.getRawX(); dy = e.getRawY(); moved = false;
                } else if (e.getAction() == MotionEvent.ACTION_MOVE) {
                    float mx = e.getRawX() - dx, my = e.getRawY() - dy;
                    if (Math.abs(mx) > dp(6) || Math.abs(my) > dp(6)) moved = true;
                    if (moved) { lp.x = sx + (int) mx; lp.y = sy + (int) my; wm.updateViewLayout(window, lp); }
                } else if (e.getAction() == MotionEvent.ACTION_UP && !moved && click != null) click.run();
                return true;
            }
        });
    }

    private void toggle() {
        if (shown) { wm.removeView(panel); shown = false; return; }
        if (panel == null) build();
        wm.addView(panel, panelLp);
        shown = true;
    }

    private void build() {
        panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF0A141D); bg.setCornerRadius(dp(14)); bg.setStroke(dp(2), 0xFFEAF6FF);
        panel.setBackground(bg);
        panel.setPadding(dp(3), dp(3), dp(3), dp(3));
        panel.setClipToOutline(true);

        LinearLayout bar = new LinearLayout(this);
        TextView title = new TextView(this);
        title.setText("  ✥  Pirator Menu (drag here)"); title.setTextColor(-1); title.setGravity(Gravity.CENTER_VERTICAL);
        TextView close = new TextView(this);
        close.setText("✕"); close.setTextColor(-1); close.setGravity(Gravity.CENTER);
        close.setOnClickListener(v -> toggle());
        bar.addView(title, new LinearLayout.LayoutParams(0, -1, 1));
        bar.addView(close, new LinearLayout.LayoutParams(dp(44), -1));
        panel.addView(bar, new LinearLayout.LayoutParams(-1, dp(34)));

                web = new WebView(this);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.setWebViewClient(new WebViewClient() {
            @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                if (!"appassets.androidplatform.net".equals(r.getUrl().getHost()) || !"/assets/index.html".equals(r.getUrl().getPath())) return null;
                try { return new WebResourceResponse("text/html", "utf-8", getAssets().open("index.html")); }
                catch (java.io.IOException e) { return null; }
            }
        });
        web.addJavascriptInterface(new Bridge(), "DarkAngelBridge");
        web.loadUrl("https://appassets.androidplatform.net/assets/index.html");
        panel.addView(web, new LinearLayout.LayoutParams(-1, 0, 1));

        int sw = getResources().getDisplayMetrics().widthPixels, sh = getResources().getDisplayMetrics().heightPixels;
        // NOT_TOUCH_MODAL: the game stays touchable around the window
        panelLp = params(Math.min(dp(360), sw * 9 / 10), Math.min(dp(480), sh * 7 / 10), WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL);
        panelLp.x = dp(4);
        panelLp.y = dp(60);
        drag(title, panel, panelLp, null);
    }

    @Override public void onDestroy() {
        if (watcher != null) watcher.interrupt();
        if (shown) wm.removeView(panel);
        if (icon != null) wm.removeView(icon);
        if (web != null) web.destroy();
        super.onDestroy();
    }
}
