package com.darkangel.piratormenu;

import android.content.pm.PackageManager;
import android.util.Base64;
import android.webkit.JavascriptInterface;
import java.io.OutputStream;
import java.lang.reflect.Method;
import rikka.shizuku.Shizuku;

/** Exposed to the HTML as window.DarkAngelBridge. Only touches the game's own folder. */
public class Bridge {
    static final String GAME = "com.abstractsoft.hybridanimals";

    @JavascriptInterface
    public String shizukuStatus() {
        try {
            if (!Shizuku.pingBinder()) return "off";
            return Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED ? "ready" : "no_permission";
        } catch (Throwable t) { return "off"; }
    }

    @JavascriptInterface
    public void requestShizukuPermission() {
        try { Shizuku.requestPermission(1); } catch (Throwable ignored) { }
    }

    @JavascriptInterface
    public boolean exists(String path) {
        try { return safe(path) && run(null, "test", "-e", path) == 0; }
        catch (Exception e) { return false; }
    }

    @JavascriptInterface
    public boolean writeFile(String path, String b64) {
        try {
            if (!safe(path)) return false;
            byte[] data = Base64.decode(b64, Base64.DEFAULT);
            run(null, "am", "force-stop", GAME);
            run(null, "sh", "-c", "[ -f \"$0\" ] && cp \"$0\" \"$0.bak\"", path);
            return run(data, "sh", "-c", "cat > \"$0\"", path) == 0;
        } catch (Exception e) { return false; }
    }

    private static boolean safe(String p) {
        return p != null && p.contains("/" + GAME + "/") && !p.contains("..");
    }

    private static int run(byte[] input, String... cmd) throws Exception {
        Method m = Shizuku.class.getDeclaredMethod("newProcess", String[].class, String[].class, String.class);
        m.setAccessible(true);
        Process p = (Process) m.invoke(null, cmd, null, null);
        try (OutputStream o = p.getOutputStream()) { if (input != null) o.write(input); }
        return p.waitFor();
    }
}
