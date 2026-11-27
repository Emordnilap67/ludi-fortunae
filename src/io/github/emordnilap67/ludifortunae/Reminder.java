package io.github.emordnilap67.ludifortunae;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;

import java.io.File;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;

public class Reminder extends BroadcastReceiver {
    static final String FIRE = "io.github.emordnilap67.ludifortunae.REMIND";
    static final String CH = "hoodie";
    static final String TAG = "hoodie";
    static final ZoneId HIS = ZoneId.of("America/Chicago");
    static final int LIVE_H = 21;
    static final int DEFAULT_AFTER = 15;

    @Override
    public void onReceive(Context c, Intent i) {
        if (FIRE.equals(i.getAction())) remind(c);
        schedule(c);
    }

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("reminder", Context.MODE_PRIVATE);
    }

    static int after(Context c) {
        return prefs(c).getInt("after", DEFAULT_AFTER);
    }

    static void setAfter(Context c, int min) {
        prefs(c).edit().putInt("after", min).commit();
        schedule(c);
    }

    static long next(Context c, long now) {
        int a = after(c);
        return a < 0 ? 0 : nextAt(now, a);
    }

    static long nextAt(long now, int a) {
        ZonedDateTime day = Instant.ofEpochMilli(now).atZone(HIS).toLocalDate().atTime(LIVE_H, 0).atZone(HIS);
        for (int k = 0; k < 9; k++) {
            ZonedDateTime t = day.plusDays(k);
            long at = t.plusMinutes(a).toInstant().toEpochMilli();
            if (t.getDayOfWeek() != DayOfWeek.SATURDAY && at > now) return at;
        }
        return 0;
    }

    static String dayOf(long at) {
        return Instant.ofEpochMilli(at).atZone(HIS).toLocalDate().toString();
    }

    static void schedule(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        PendingIntent pi = PendingIntent.getBroadcast(c, 5, new Intent(c, Reminder.class).setAction(FIRE),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        am.cancel(pi);
        long at = next(c, System.currentTimeMillis());
        if (at == 0) return;
        if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
        else am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
    }

    static boolean logged(String date) {
        try {
            File f = new File(MainActivity.folder(), "hoodie_log.csv");
            if (!f.isFile()) return true;
            for (String l : MainActivity.readText(f).split("\n", -1)) if (l.startsWith(date + ",")) return true;
            return false;
        } catch (Exception e) {
            return true;
        }
    }

    static void remind(Context c) {
        long now = System.currentTimeMillis();
        if (after(c) < 0) return;
        ZonedDateTime t = Instant.ofEpochMilli(now).atZone(HIS);
        if (t.getHour() < LIVE_H || t.getDayOfWeek() == DayOfWeek.SATURDAY) return;
        String day = t.toLocalDate().toString();
        if (logged(day)) return;
        post(c, day);
    }

    static boolean allowed(Context c) {
        return Build.VERSION.SDK_INT < 33
                || c.checkSelfPermission("android.permission.POST_NOTIFICATIONS") == PackageManager.PERMISSION_GRANTED;
    }

    static void post(Context c, String day) {
        if (!allowed(c)) return;
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        NotificationChannel nc = new NotificationChannel(CH, "Log the hoodie", NotificationManager.IMPORTANCE_DEFAULT);
        nc.setDescription("Once a stream day, after CaseOh goes live - only if that day is not logged yet");
        nm.createNotificationChannel(nc);
        Intent open = new Intent(c, MainActivity.class)
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("log", day);
        PendingIntent pi = PendingIntent.getActivity(c, 6, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        int icon = c.getResources().getIdentifier("ic_note", "drawable", c.getPackageName());
        Notification n = new Notification.Builder(c, CH)
                .setSmallIcon(icon != 0 ? icon : android.R.drawable.ic_popup_reminder)
                .setContentTitle("Log CaseOh's hoodie")
                .setContentText("He's live - what is he wearing? Tap to log it.")
                .setColor(0xFFE9C77B)
                .setShowWhen(true)
                .setAutoCancel(true)
                .setContentIntent(pi)
                .build();
        nm.notify(TAG, 1, n);
    }

    static void cancel(Context c) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) nm.cancel(TAG, 1);
    }
}
