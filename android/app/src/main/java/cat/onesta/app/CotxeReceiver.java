package cat.onesta.app;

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
        if (desconnecta) { if (cfg.optBoolean("ask", false)) pregunta(c, cfg, ds, mac); return; }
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
            notifica(c, cfg, d, id, vehicle);
            algun = true;
        }
        if (algun) CotxePlugin.avisa();
    }

    /**
     * El mòbil s'ha desconnectat del cotxe (has aparcat): si el vehicle no té posició, notificació «Has aparcat?»;
     * en tocar-la s'obre l'app i desa la posició d'aquell vehicle (onesta://guardar?v=…&t=…). No es mira la ubicació
     * amb l'app tancada: la desa l'app en obrir-se. Al cap de 15 min la notificació desapareix (ja no hi seràs a prop).
     */
    private void pregunta(Context c, JSONObject cfg, JSONArray ds, String mac) {
        for (int i = 0; i < ds.length(); i++) {
            JSONObject d = ds.optJSONObject(i);
            if (d == null || !mac.equalsIgnoreCase(d.optString("mac")) || d.optBoolean("hasPos", false)) continue;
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
