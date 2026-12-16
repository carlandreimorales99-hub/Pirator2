package com.darkangel.piratormenu;

import android.content.pm.PackageManager;
import android.util.Base64;
import android.webkit.JavascriptInterface;
import java.io.OutputStream;
import java.lang.reflect.Method;
import rikka.shizuku.Shizuku;

/** Exposed to the HTML as window.DarkAngelBridge. Only touches the game's own folder. */
public class Bridge {
    static final String DEFAULT_GAME = "com.abstractsoft.hybridanimals";
    static volatile String game = DEFAULT_GAME;

    private static String fix(String p) {
        return p == null ? null : p.replace("/" + DEFAULT_GAME + "/", "/" + game + "/");
    }

    /** Returns "OK:" + base64, or "ERR:" + a readable reason. */
    @JavascriptInterface
    public String readFile(String path) {
        try {
            path = resolve(fix(path));
            if (!safe(path)) return "ERR:Path not allowed: " + path;
            String st = shizukuStatus();
            if (!st.equals("ready")) return "ERR:Shizuku is " + st + ". Start it, then tap button 2.";
            byte[] data = output("cat", path);
            if (data.length > 0) return "OK:" + Base64.encodeToString(data, Base64.NO_WRAP);
            return "ERR:Not found: " + path + "\nFiles in the game folder:\n"
                    + new String(output("sh", "-c", "find \"$0\" -maxdepth 5 -type f 2>&1 | head -60", "/storage/emulated/0/Android/data/" + game), "UTF-8");
        } catch (Throwable e) {
            Throwable c = e.getCause() != null ? e.getCause() : e;
            return "ERR:" + c;
        }
    }

    /** If the expected slot path is missing, look for the same file and slot number inside the game folder. */
    private static String resolve(String p) throws Exception {
        if (!safe(p) || run(null, "test", "-f", p) == 0) return p;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("/Slot(\\d)/([^/]+)$").matcher(p);
        if (!m.find()) return p;
        String found = new String(output("find", "/storage/emulated/0/Android/data/" + game, "-type", "f", "-name", m.group(2)), "UTF-8");
        java.util.List<String> hits = new java.util.ArrayList<>();
        for (String line : found.split("\n")) {
            if (line.matches("(?i).*/slot[ _-]?" + m.group(1) + "/.*") && safe(line)) hits.add(line);
        }
        return hits.size() == 1 ? hits.get(0) : p;
    }

    static boolean gameInFront() {
        try {
            String top = new String(output("sh", "-c", "dumpsys activity activities | grep -E 'topResumedActivity|mResumedActivity'"), "UTF-8");
            return top.isEmpty() || top.contains(game + "/");
        } catch (Throwable e) { return true; }
    }

    private static byte[] output(String... cmd) throws Exception {
        Process p = start(cmd);
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        try (java.io.InputStream in = p.getInputStream()) {
            byte[] buf = new byte[8192];
            for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
        }
        p.waitFor();
        return out.toByteArray();
    }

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
        try { path = resolve(fix(path)); return safe(path) && run(null, "test", "-e", path) == 0; }
        catch (Exception e) { return false; }
    }

    @JavascriptInterface
    public boolean writeFile(String path, String b64) {
        try {
            path = resolve(fix(path));
            if (!safe(path) || run(null, "test", "-f", path) != 0) return false;
            byte[] data = Base64.decode(b64, Base64.DEFAULT);
            run(null, "am", "force-stop", game);
            run(null, "sh", "-c", "[ -f \"$0\" ] && [ ! -f \"$0.bak\" ] && cp \"$0\" \"$0.bak\"", path);
            return run(data, "sh", "-c", "cat > \"$0\"", path) == 0;
        } catch (Exception e) { return false; }
    }

    private static boolean safe(String p) {
        return p != null && p.contains("/" + game + "/") && !p.contains("..");
    }

    private static Process start(String... cmd) throws Exception {
        Method m = Shizuku.class.getDeclaredMethod("newProcess", String[].class, String[].class, String.class);
        m.setAccessible(true);
        return (Process) m.invoke(null, cmd, null, null);
    }

    private static int run(byte[] input, String... cmd) throws Exception {
        Process p = start(cmd);
        try (OutputStream o = p.getOutputStream()) { if (input != null) o.write(input); }
        return p.waitFor();
    }
}
