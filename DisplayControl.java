package com.sensi.gamespace;

import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Point;
import android.os.*;
import android.provider.Settings;
import java.lang.reflect.Method;

/** Muda resolução/DPI sem root via IWindowManager. Exige WRITE_SECURE_SETTINGS (dada uma vez por ADB). */
final class DisplayControl {
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static Runnable pending;
    private final Context c;
    private final SharedPreferences p;

    DisplayControl(Context context) {
        c = context.getApplicationContext();
        p = c.getSharedPreferences("display", Context.MODE_PRIVATE);
    }

    boolean hasPermission() {
        return c.checkSelfPermission("android.permission.WRITE_SECURE_SETTINGS") == PackageManager.PERMISSION_GRANTED;
    }

    /** Libera as APIs internas. Retorna true se o app precisa ser reaberto. */
    boolean unlockIfNeeded() {
        if (Build.VERSION.SDK_INT < 28 || Settings.Global.getInt(c.getContentResolver(), "hidden_api_policy", 0) == 1) return false;
        p.edit().putInt("oldPolicy", Settings.Global.getInt(c.getContentResolver(), "hidden_api_policy", -1)).apply();
        Settings.Global.putInt(c.getContentResolver(), "hidden_api_policy", 1);
        return true;
    }

    void relock() {
        int old = p.getInt("oldPolicy", -1);
        Settings.Global.putString(c.getContentResolver(), "hidden_api_policy", old < 0 ? null : String.valueOf(old));
    }

    private static Object wm() throws Exception {
        IBinder b = (IBinder) Class.forName("android.os.ServiceManager").getMethod("getService", String.class).invoke(null, "window");
        return Class.forName("android.view.IWindowManager$Stub").getMethod("asInterface", IBinder.class).invoke(null, b);
    }

    private static Object call(String name, Class<?>[] types, Object... args) throws Exception {
        Method m = Class.forName("android.view.IWindowManager").getMethod(name, types);
        return m.invoke(wm(), args);
    }

    /** {largura, altura, dpi} de fábrica (initial=true) ou em uso. */
    int[] read(boolean initial) throws Exception {
        Point pt = new Point();
        call(initial ? "getInitialDisplaySize" : "getBaseDisplaySize", new Class<?>[]{int.class, Point.class}, 0, pt);
        int dpi = (Integer) call(initial ? "getInitialDisplayDensity" : "getBaseDisplayDensity", new Class<?>[]{int.class}, 0);
        return new int[]{pt.x, pt.y, dpi};
    }

    private static int userId() { return android.os.Process.myUid() / 100000; }

    private void set(int[] v) throws Exception {
        int[] init = read(true);
        if (v[0] == init[0] && v[1] == init[1]) call("clearForcedDisplaySize", new Class<?>[]{int.class}, 0);
        else call("setForcedDisplaySize", new Class<?>[]{int.class, int.class, int.class}, 0, v[0], v[1]);
        if (v[2] == init[2]) call("clearForcedDisplayDensityForUser", new Class<?>[]{int.class, int.class}, 0, userId());
        else call("setForcedDisplayDensityForUser", new Class<?>[]{int.class, int.class, int.class}, 0, v[2], userId());
    }

    /** Aplica e desfaz sozinho se confirm() não for chamado dentro do prazo. */
    void applyWithTimeout(int[] target, int seconds, Runnable onReverted) throws Exception {
        confirmOrCancelTimer();
        int[] before = p.getBoolean("pending", false) ? load("before") : read(false);
        if (!p.contains("original")) save("original", read(false));
        save("before", before);
        p.edit().putBoolean("pending", true).commit();
        try { set(target); } catch (Exception e) { revert(); throw e; }
        pending = () -> { pending = null; revert(); onReverted.run(); };
        MAIN.postDelayed(pending, seconds * 1000L);
    }

    void confirm() { confirmOrCancelTimer(); p.edit().putBoolean("pending", false).apply(); }

    private void confirmOrCancelTimer() {
        if (pending != null) MAIN.removeCallbacks(pending);
        pending = null;
    }

    void revert() {
        confirmOrCancelTimer();
        try { set(load("before")); p.edit().putBoolean("pending", false).apply(); } catch (Exception ignored) { }
    }

    /** Se o app foi fechado durante um teste, desfaz ao reabrir. */
    void recover() { if (pending == null && p.getBoolean("pending", false) && hasPermission()) revert(); }

    /** Volta ao que estava antes da primeira mudança feita por este app. */
    void restoreOriginal() throws Exception {
        confirmOrCancelTimer();
        if (p.contains("original")) set(load("original"));
        p.edit().remove("original").putBoolean("pending", false).apply();
    }

    private void save(String key, int[] v) { p.edit().putString(key, v[0] + "," + v[1] + "," + v[2]).commit(); }
    private int[] load(String key) {
        String[] s = p.getString(key, "").split(",");
        return new int[]{Integer.parseInt(s[0]), Integer.parseInt(s[1]), Integer.parseInt(s[2])};
    }
}
