package cat.onesta.app;

import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.bluetooth.BluetoothDevice;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.UUID;

/**
 * Rep la connexió Bluetooth (ACTION_ACL_CONNECTED és a la llista d'excepcions: arriba amb l'app tancada).
 * Android Auto, amb cable o sense, sempre connecta el Bluetooth del cotxe.
 * Si el dispositiu és el d'un vehicle amb posició: desa un esdeveniment «clear» i mostra una notificació
 * amb «Desfés». La web l'aplica (posició → historial) quan s'obre l'app.
 */
public class CotxeReceiver extends BroadcastReceiver {

    static final String CANAL = "esborrat_auto";
    static final String CANAL_DESA = "desar_auto";

    @Override
    public void onReceive(Context c, Intent in) {
        boolean connecta = BluetoothDevice.ACTION_ACL_CONNECTED.equals(in.getAction());
        boolean desconnecta = BluetoothDevice.ACTION_ACL_DISCONNECTED.equals(in.getAction());
        if (!connecta && !desconnecta) return;
        BluetoothDevice dev = Build.VERSION.SDK_INT >= 33
            ? in.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice.class)
            : in.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
        if (dev == null) return;
        String mac;
        try { mac = dev.getAddress(); } catch (SecurityException e) { return; }

        JSONObject cfg;
        try { cfg = new JSONObject(CotxePlugin.prefs(c).getString(CotxePlugin.K_CONFIG, "{}")); } catch (Exception e) { return; }
        JSONArray ds = cfg.optJSONArray("devices");
        if (ds == null) return;
        if (desconnecta) { if (cfg.optBoolean("ask", false)) desaAuto(c, cfg, ds, mac); return; }
        if (!cfg.optBoolean("enabled", false)) return;

        boolean algun = false;
        for (int i = 0; i < ds.length(); i++) {
            JSONObject d = ds.optJSONObject(i);
            if (d == null || !mac.equalsIgnoreCase(d.optString("mac")) || !d.optBoolean("hasPos", false)) continue;
            String vehicle = d.optString("vehicle");
            String id = UUID.randomUUID().toString();
            try {
                JSONObject ev = new JSONObject();
                ev.put("id", id); ev.put("type", "clear"); ev.put("vehicle", vehicle); ev.put("t", System.currentTimeMillis());
                CotxePlugin.afegeix(c, ev);
            } catch (Exception ignored) { continue; }
            CotxePlugin.posaHasPos(c, vehicle, false);
            ZonaPlugin.anullaVehicle(c, vehicle);
            WidgetOnEsta.sensePosicio(c, vehicle);
            if (cfg.optBoolean("notify", true)) notifica(c, cfg, d, id, vehicle);
            algun = true;
        }
        if (algun) CotxePlugin.avisa();
    }

    /**
     * El mòbil s'ha desconnectat del cotxe (has aparcat): es desa la posició sola, sense preguntar.
     * DesaService (servei en primer pla de tipus «location», amb el permís d'ubicació «Permet sempre») agafa la
     * ubicació uns segons i la deixa com a esdeveniment «save». Des d'Android 12 un receptor no pot arrencar aquest
     * servei des de segon pla: llavors s'hi arriba amb una alarma exacta d'aquí a mig segon (excepció del sistema).
     * Si tampoc es pot, la notificació de sempre («Has aparcat? Toca per desar»).
     */
    private void desaAuto(Context c, JSONObject cfg, JSONArray ds, String mac) {
        long ara = System.currentTimeMillis();
        for (int i = 0; i < ds.length(); i++) {
            JSONObject d = ds.optJSONObject(i);
            if (d == null || !mac.equalsIgnoreCase(d.optString("mac"))) continue;
            String vehicle = d.optString("vehicle");
            // una desconnexió pot arribar repetida: només una per minut i vehicle
            android.content.SharedPreferences sp = CotxePlugin.prefs(c);
            if (ara - sp.getLong("auto_" + vehicle, 0) < 60000) continue;
            sp.edit().putLong("auto_" + vehicle, ara).apply();
            Intent s = new Intent(c, DesaService.class).putExtra("vehicle", vehicle).putExtra("auto", true);
            try { ContextCompat.startForegroundService(c, s); continue; } catch (Exception ignored) { }
            if (alarma(c, vehicle)) continue;
            pregunta(c, cfg, d);
        }
    }

    /** Alarma exacta immediata que arrenca DesaService (DesaAlarmReceiver). */
    static boolean alarma(Context c, String vehicle) {
        if (!ZonaPlugin.potExacte(c)) return false;
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return false;
        Intent in = new Intent(c, DesaAlarmReceiver.class).setAction("cat.onesta.app.DESA." + vehicle).putExtra("vehicle", vehicle);
        PendingIntent p = PendingIntent.getBroadcast(c, ("alarma" + vehicle).hashCode(), in, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        try { am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + 500, p); return true; }
        catch (SecurityException e) { return false; }
    }

    /** Configuració d'un vehicle (la que envia la web), o null. */
    static JSONObject dispositiu(Context c, String vehicle) {
        try {
            JSONArray ds = new JSONObject(CotxePlugin.prefs(c).getString(CotxePlugin.K_CONFIG, "{}")).optJSONArray("devices");
            if (ds != null) for (int i = 0; i < ds.length(); i++) {
                JSONObject d = ds.optJSONObject(i);
                if (d != null && vehicle.equals(d.optString("vehicle"))) return d;
            }
        } catch (Exception ignored) { }
        return null;
    }

    static JSONObject config(Context c) {
        try { return new JSONObject(CotxePlugin.prefs(c).getString(CotxePlugin.K_CONFIG, "{}")); } catch (Exception e) { return new JSONObject(); }
    }

    /**
     * Si no s'ha pogut desar sol: notificació «Has aparcat?»; en tocar-la s'obre l'app i desa la posició d'aquell
     * vehicle (onesta://guardar?v=…&t=…). Al cap de 15 min desapareix (ja no hi seràs a prop).
     */
    static void pregunta(Context c, JSONObject cfg, JSONObject d) {
        if (d == null) return;
        String vehicle = d.optString("vehicle");
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26 && nm != null && nm.getNotificationChannel(CANAL_DESA) == null)
            nm.createNotificationChannel(new NotificationChannel(CANAL_DESA, cfg.optString("askChannel", "On està?"), NotificationManager.IMPORTANCE_HIGH));
        int notifId = ("desa" + vehicle).hashCode();
        android.net.Uri u = android.net.Uri.parse("onesta://guardar").buildUpon()
            .appendQueryParameter("v", vehicle).appendQueryParameter("t", String.valueOf(System.currentTimeMillis())).build();
        Intent obre = new Intent(Intent.ACTION_VIEW, u).setPackage(c.getPackageName());
        PendingIntent pi = PendingIntent.getActivity(c, notifId, obre, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        NotificationCompat.Builder b = new NotificationCompat.Builder(c, CANAL_DESA)
            .setSmallIcon(R.drawable.ic_stat_onesta)
            .setContentTitle(d.optString("askTitle"))
            .setContentText(d.optString("askBody"))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setTimeoutAfter(15 * 60 * 1000)
            .setContentIntent(pi)
            .addAction(0, cfg.optString("askBtn", "Desa"), pi);
        try { NotificationManagerCompat.from(c).notify(notifId, b.build()); } catch (SecurityException ignored) {}
    }

    private void notifica(Context c, JSONObject cfg, JSONObject d, String evId, String vehicle) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26 && nm != null && nm.getNotificationChannel(CANAL) == null)
            nm.createNotificationChannel(new NotificationChannel(CANAL, cfg.optString("channel", "On està?"), NotificationManager.IMPORTANCE_DEFAULT));

        int notifId = vehicle.hashCode();
        int fl = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;

        Intent obre = c.getPackageManager().getLaunchIntentForPackage(c.getPackageName());
        PendingIntent piObre = obre != null ? PendingIntent.getActivity(c, notifId, obre, fl) : null;

        Intent desf = new Intent(c, DesfesReceiver.class)
            .putExtra("ref", evId).putExtra("vehicle", vehicle).putExtra("notif", notifId);
        PendingIntent piDesf = PendingIntent.getBroadcast(c, notifId, desf, fl);

        NotificationCompat.Builder b = new NotificationCompat.Builder(c, CANAL)
            .setSmallIcon(R.drawable.ic_stat_onesta)
            .setContentTitle(d.optString("title"))
            .setContentText(d.optString("body"))
            .setStyle(new NotificationCompat.BigTextStyle().bigText(d.optString("body")))
            .setAutoCancel(true)
            .addAction(0, cfg.optString("undo", "Desfés"), piDesf);
        if (piObre != null) b.setContentIntent(piObre);
        try { NotificationManagerCompat.from(c).notify(notifId, b.build()); } catch (SecurityException ignored) {}
    }
}
