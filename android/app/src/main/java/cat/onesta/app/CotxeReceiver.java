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

    @Override
    public void onReceive(Context c, Intent in) {
        if (!BluetoothDevice.ACTION_ACL_CONNECTED.equals(in.getAction())) return;
        BluetoothDevice dev = Build.VERSION.SDK_INT >= 33
            ? in.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice.class)
            : in.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
        if (dev == null) return;
        String mac;
        try { mac = dev.getAddress(); } catch (SecurityException e) { return; }

        JSONObject cfg;
        try { cfg = new JSONObject(CotxePlugin.prefs(c).getString(CotxePlugin.K_CONFIG, "{}")); } catch (Exception e) { return; }
        if (!cfg.optBoolean("enabled", false)) return;
        JSONArray ds = cfg.optJSONArray("devices");
        if (ds == null) return;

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
            notifica(c, cfg, d, id, vehicle);
            algun = true;
        }
        if (algun) CotxePlugin.avisa();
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
