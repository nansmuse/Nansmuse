package id.nansmuse.affiliate;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

import java.util.Map;

public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        if (intent == null || !Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) return;
        SharedPreferences sp = context.getSharedPreferences("reminders", Context.MODE_PRIVATE);
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        long now = System.currentTimeMillis();
        for (Map.Entry<String, ?> e : sp.getAll().entrySet()) {
            try {
                long when = Long.parseLong(e.getKey());
                if (when <= now) { sp.edit().remove(e.getKey()).apply(); continue; }
                String[] parts = String.valueOf(e.getValue()).split("\n", 2);
                Intent i = new Intent(context, ReminderReceiver.class);
                i.putExtra("title", parts.length > 0 ? parts[0] : "Konten affiliate");
                i.putExtra("text", parts.length > 1 ? parts[1] : "Waktunya posting konten affiliate.");
                int id = (int) (when / 1000L % Integer.MAX_VALUE);
                PendingIntent pi = PendingIntent.getBroadcast(context, id, i,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
                    am.setWindow(AlarmManager.RTC_WAKEUP, when, 10 * 60 * 1000L, pi);
                } else {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pi);
                }
            } catch (Exception ignored) {}
        }
    }
}
