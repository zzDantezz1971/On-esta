package cat.onesta.app;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import org.json.JSONArray;

/**
 * Zona blava: mostra l'avís quan arriba l'hora (ZonaPlugin el programa). Després de reiniciar el mòbil, torna a
 * posar els avisos que encara han d'arribar.
 */
public class ZonaReceiver extends BroadcastReceiver {

    static final String CANAL = "zona_blava";

    @Override
    public void onReceive(Context c, Intent in) {
        String act = in.getAction();
        if (Intent.ACTION_BOOT_COMPLETED.equals(act) || "android.intent.action.MY_PACKAGE_REPLACED".equals(act)) {
            try { ZonaPlugin.posa(c, new JSONArray(ZonaPlugin.prefs(c).getString(ZonaPlugin.K_AVISOS, "[]"))); } catch (Exception ignored) { }
            return;
        }
        int id = in.getIntExtra("id", 0);
        if (id == 0) return;
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26 && nm != null && nm.getNotificationChannel(CANAL) == null)
            nm.createNotificationChannel(new NotificationChannel(CANAL, ZonaPlugin.prefs(c).getString(ZonaPlugin.K_CANAL, "On està?"), NotificationManager.IMPORTANCE_HIGH));

        int fl = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        Intent obre = c.getPackageManager().getLaunchIntentForPackage(c.getPackageName());
        NotificationCompat.Builder b = new NotificationCompat.Builder(c, CANAL)
            .setSmallIcon(R.drawable.ic_stat_onesta)
            .setContentTitle(in.getStringExtra("title"))
            .setContentText(in.getStringExtra("body"))
            .setStyle(new NotificationCompat.BigTextStyle().bigText(in.getStringExtra("body")))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true);
        if (obre != null) b.setContentIntent(PendingIntent.getActivity(c, id, obre, fl));
        // «Com hi arribo»: obre l'app amb la ruta (el mateix que l'accés directe de la icona)
        String ruta = ZonaPlugin.prefs(c).getString(ZonaPlugin.K_RUTA, "");
        if (!ruta.isEmpty()) {
            Intent veure = new Intent(Intent.ACTION_VIEW, Uri.parse("onesta://veure")).setPackage(c.getPackageName());
            b.addAction(0, ruta, PendingIntent.getActivity(c, id + 1, veure, fl));
        }
        try { NotificationManagerCompat.from(c).notify(id, b.build()); } catch (SecurityException ignored) { }
    }
}
