package com.sensi.gamespace;

import android.app.ActivityManager;
import android.content.*;
import android.content.pm.PackageManager;
import android.hardware.display.DisplayManager;
import android.os.*;
import android.view.Display;
import com.sensi.gamespace.core.FpsParser;
import java.io.*;

/** Só dados reais. O que o Android bloqueia aparece como N/D (-1). */
final class Monitor {
    static final class Sample {
        float fps = -1, temp = -1, hz = -1;
        int cpu = -1, gpu = -1, battery = -1, width, height, dpi;
        long ramUsed, ramFree;
        String thermal = "N/D";
    }

    private boolean fpsStarted;

    /** Chamar fora da thread principal. */
    Sample read(Context c) {
        Sample s = new Sample();
        ActivityManager.MemoryInfo m = new ActivityManager.MemoryInfo();
        ((ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE)).getMemoryInfo(m);
        s.ramFree = m.availMem / 1048576; s.ramUsed = (m.totalMem - m.availMem) / 1048576;

        Intent b = c.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (b != null) {
            int scale = b.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            s.battery = b.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) * 100 / Math.max(1, scale);
            int t = b.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -10);
            if (t > 0) s.temp = t / 10f;
        }
        if (Build.VERSION.SDK_INT >= 29) {
            int st = ((PowerManager) c.getSystemService(Context.POWER_SERVICE)).getCurrentThermalStatus();
            String[] names = {"Normal", "Leve", "Moderado", "Severo", "Crítico", "Emergência", "Desligando"};
            if (st >= 0 && st < names.length) s.thermal = names[st];
        }
        Display d = ((DisplayManager) c.getSystemService(Context.DISPLAY_SERVICE)).getDisplay(Display.DEFAULT_DISPLAY);
        s.hz = d.getRefreshRate();
        android.util.DisplayMetrics dm = new android.util.DisplayMetrics();
        d.getRealMetrics(dm);
        s.width = dm.widthPixels; s.height = dm.heightPixels; s.dpi = dm.densityDpi;
        s.cpu = cpuFrequencyPercent();
        s.gpu = gpuPercent();
        s.fps = gameFps(c);
        return s;
    }

    /** Frequência atual / máxima dos núcleos. Não é "uso de CPU", que o Android não libera. */
    private static int cpuFrequencyPercent() {
        long cur = 0, max = 0;
        for (int i = 0; i < Runtime.getRuntime().availableProcessors(); i++) {
            String dir = "/sys/devices/system/cpu/cpu" + i + "/cpufreq/";
            long c = number(dir + "scaling_cur_freq"), x = number(dir + "cpuinfo_max_freq");
            if (c > 0 && x > 0) { cur += c; max += x; }
        }
        return max == 0 ? -1 : (int) (cur * 100 / max);
    }

    private static int gpuPercent() {
        String kgsl = line("/sys/class/kgsl/kgsl-3d0/gpu_busy_percentage");
        if (kgsl != null) {
            try { return Integer.parseInt(kgsl.replace("%", "").trim()); } catch (NumberFormatException ignored) { }
        }
        return -1;
    }

    private float gameFps(Context c) {
        if (c.checkSelfPermission("android.permission.DUMP") != PackageManager.PERMISSION_GRANTED) return -1;
        if (!fpsStarted) { exec("-enable"); exec("-clear"); fpsStarted = true; return -1; }
        float fps = FpsParser.parse(exec("-dump"));
        exec("-clear");
        return fps;
    }

    void stop(Context c) {
        if (fpsStarted) new Thread(() -> exec("-disable")).start();
        fpsStarted = false;
    }

    private static String exec(String arg) {
        StringBuilder out = new StringBuilder();
        try {
            java.lang.Process p = new ProcessBuilder("dumpsys", "SurfaceFlinger", "--timestats", arg).redirectErrorStream(true).start();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                for (String l; (l = r.readLine()) != null; ) out.append(l).append('\n');
            }
            p.destroy();
        } catch (IOException e) { return ""; }
        return out.toString();
    }

    private static String line(String path) {
        try (BufferedReader r = new BufferedReader(new FileReader(path))) { return r.readLine(); }
        catch (IOException | SecurityException e) { return null; }
    }
    private static long number(String path) {
        String l = line(path);
        if (l == null) return -1;
        try { return Long.parseLong(l.trim()); } catch (NumberFormatException e) { return -1; }
    }

    static String na(float v, String unit) { return v < 0 ? "N/D" : Math.round(v) + unit; }
}
