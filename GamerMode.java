package com.sensi.gamespace;

import android.app.NotificationManager;
import android.content.*;
import android.provider.Settings;
import android.widget.Toast;

/** Modo gamer: liga o Não Perturbe e depois devolve o estado anterior. */
final class GamerMode {
    static boolean active(Context c) { return prefs(c).getBoolean("on", false); }

    static boolean toggle(Context c) {
        NotificationManager n = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (!n.isNotificationPolicyAccessGranted()) {
            Toast.makeText(c, "Libere o acesso ao Não Perturbe e toque de novo", Toast.LENGTH_LONG).show();
            c.startActivity(new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return false;
        }
        boolean on = !active(c);
        if (on) {
            prefs(c).edit().putInt("filter", n.getCurrentInterruptionFilter()).apply();
            n.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY);
        } else {
            n.setInterruptionFilter(prefs(c).getInt("filter", NotificationManager.INTERRUPTION_FILTER_ALL));
        }
        prefs(c).edit().putBoolean("on", on).apply();
        Toast.makeText(c, on ? "Modo gamer ligado" : "Modo gamer desligado", Toast.LENGTH_SHORT).show();
        return on;
    }

    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("gamer", Context.MODE_PRIVATE); }
}
