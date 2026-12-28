package com.sensi.gamespace;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;

public class OverlayService extends Service {
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Monitor monitor = new Monitor();
    private HandlerThread thread;
    private Handler worker;
    private WindowManager wm;
    private WindowManager.LayoutParams lp;
    private LinearLayout root, panel;
    private TextView bubble, info;
    private GaugeView cpu, gpu;
    private volatile boolean running;

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public int onStartCommand(Intent i, int flags, int id) {
        if (i != null && "STOP".equals(i.getAction())) { stopSelf(); return START_NOT_STICKY; }
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("overlay", "Painel gamer", NotificationManager.IMPORTANCE_LOW));
        PendingIntent stop = PendingIntent.getService(this, 1, new Intent(this, OverlayService.class).setAction("STOP"), PendingIntent.FLAG_IMMUTABLE);
        Notification n = new Notification.Builder(this, "overlay").setSmallIcon(R.drawable.ic_app)
                .setContentTitle("Painel GameSpace ativo").setContentText("Toque para fechar").setContentIntent(stop).build();
        if (Build.VERSION.SDK_INT >= 34) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        else startForeground(1, n);
        if (!Settings.canDrawOverlays(this)) { stopSelf(); return START_NOT_STICKY; }
        if (root == null) show();
        return START_NOT_STICKY;
    }

    private int dp(int v) { return Ui.dp(this, v); }

    private void show() {
        wm = getSystemService(WindowManager.class);
        lp = new WindowManager.LayoutParams(-2, -2, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.START; lp.x = dp(8); lp.y = dp(40);
        SharedPreferences p = getSharedPreferences("overlay", MODE_PRIVATE);
        lp.alpha = p.getFloat("alpha", .9f);

        root = Ui.column(this);
        bubble = Ui.title(this, "◎ GS");
        bubble.setPadding(dp(12), dp(8), dp(12), dp(8));
        Ui.rgb(bubble);
        drag(bubble, () -> expand(true));

        panel = Ui.column(this);
        panel.setPadding(dp(10), dp(8), dp(10), dp(8));
        Ui.rgb(panel);
        TextView head = Ui.title(this, "GAME SPACE   ✥");
        drag(head, () -> { });
        panel.addView(head);

        LinearLayout gauges = new LinearLayout(this);
        cpu = new GaugeView(this, "CPU freq"); gpu = new GaugeView(this, "GPU");
        gauges.addView(cpu, new LinearLayout.LayoutParams(0, dp(80), 1));
        gauges.addView(gpu, new LinearLayout.LayoutParams(0, dp(80), 1));
        panel.addView(gauges);
        info = Ui.text(this, "Lendo...", 12, Color.WHITE);
        panel.addView(info);

        SeekBar alpha = new SeekBar(this);
        alpha.setMax(70); alpha.setProgress(Math.round(lp.alpha * 100) - 30);
        alpha.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int v, boolean user) {
                if (!user) return;
                lp.alpha = (v + 30) / 100f; wm.updateViewLayout(root, lp);
                p.edit().putFloat("alpha", lp.alpha).apply();
            }
            public void onStartTrackingTouch(SeekBar s) { }
            public void onStopTrackingTouch(SeekBar s) { }
        });
        panel.addView(Ui.text(this, "Transparência", 11, Color.LTGRAY));
        panel.addView(alpha);
        panel.addView(Ui.button(this, "🎯 SENSI", () -> openApp(0)));
        panel.addView(Ui.button(this, "🖥 RESOLUÇÃO", () -> openApp(1)));
        panel.addView(Ui.button(this, "🎮 MODO GAMER", () -> GamerMode.toggle(this)));
        panel.addView(Ui.button(this, "— MINIMIZAR", () -> expand(false)));
        panel.addView(Ui.button(this, "✕ FECHAR", () -> stopSelf()));

        root.addView(bubble);
        wm.addView(root, lp);

        running = true;
        thread = new HandlerThread("monitor"); thread.start();
        worker = new Handler(thread.getLooper());
        worker.post(this::tick);
    }

    private void tick() {
        if (!running) return;
        Monitor.Sample s = monitor.read(this);
        main.post(() -> {
            if (!running) return;
            cpu.set(s.cpu); gpu.set(s.gpu);
            bubble.setText("◎ " + (s.fps < 0 ? "GS" : Math.round(s.fps) + " FPS"));
            info.setText("FPS do jogo: " + Monitor.na(s.fps, "")
                    + "\nRAM: " + s.ramUsed + " MB usada · " + s.ramFree + " MB livre"
                    + "\nBateria: " + s.battery + "% · " + Monitor.na(s.temp, " °C")
                    + "\nTérmico: " + s.thermal + " · Tela: " + Monitor.na(s.hz, " Hz"));
        });
        if (running) worker.postDelayed(this::tick, 2000);
    }

    private void expand(boolean open) {
        root.removeAllViews();
        if (open) {
            ScrollView sc = new ScrollView(this);
            if (panel.getParent() != null) ((ViewGroup) panel.getParent()).removeView(panel);
            sc.addView(panel);
            android.util.DisplayMetrics m = getResources().getDisplayMetrics();
            root.addView(sc, new LinearLayout.LayoutParams(dp(230), Math.min(dp(520), m.heightPixels - dp(60))));
            lp.y = Math.min(lp.y, dp(30));
            panel.setAlpha(0); panel.animate().alpha(1).setDuration(200);
        } else root.addView(bubble);
        wm.updateViewLayout(root, lp);
    }

    private void openApp(int tab) {
        expand(false);
        startActivity(new Intent(this, MainActivity.class).putExtra("tab", tab)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP));
    }

    private void drag(View v, Runnable click) {
        float[] start = new float[4];
        v.setOnTouchListener((x, e) -> {
            if (e.getAction() == MotionEvent.ACTION_DOWN) {
                start[0] = e.getRawX(); start[1] = e.getRawY(); start[2] = lp.x; start[3] = lp.y;
            } else if (e.getAction() == MotionEvent.ACTION_MOVE) {
                lp.x = Math.max(0, (int) (start[2] + e.getRawX() - start[0]));
                lp.y = Math.max(0, (int) (start[3] + e.getRawY() - start[1]));
                wm.updateViewLayout(root, lp);
            } else if (e.getAction() == MotionEvent.ACTION_UP
                    && Math.hypot(e.getRawX() - start[0], e.getRawY() - start[1]) < dp(8)) {
                click.run();
            }
            return true;
        });
    }

    @Override public void onDestroy() {
        running = false;
        if (thread != null) thread.quitSafely();
        monitor.stop(this);
        if (root != null) wm.removeView(root);
        root = null;
        super.onDestroy();
    }
}
