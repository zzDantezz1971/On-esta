package cat.onesta.app;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.widget.Toast;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import org.json.JSONObject;
import java.util.UUID;

/**
 * «Desa» del widget sense obrir l'app: servei en primer pla de tipus «location» uns segons (tocar el widget permet
 * arrencar-lo i llegir la ubicació amb el permís «mentre s'usa l'app»). Agafa la millor posició (fins a ±20 m o
 * 20 s), la deixa com a esdeveniment «save» (CotxePlugin) que la web aplica en obrir-se, i avisa amb un missatge.
 * Si no pot, una notificació que en tocar-la obre l'app i desa.
 */
public class DesaService extends Service {

    static final String CANAL = "desar_widget";
    static final String CANAL_AUTO = "desat_auto";
    private static final int NOTIF = 7711;
    private final Handler h = new Handler(Looper.getMainLooper());
    private LocationManager lm;
    private Location millor;
    private boolean acabat;
    private String vehicle;
    private boolean auto;   // desat sol en desconnectar-se del cotxe (no des del widget)
    private final LocationListener ll = loc -> {
        if (millor == null || loc.getAccuracy() < millor.getAccuracy()) millor = loc;
        if (millor.getAccuracy() <= 20) acaba();
    };

    private String txt(String k, String def) {
        String s = WidgetOnEsta.prefs(this).getString(k, "");
        return s.isEmpty() ? def : s;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        auto = intent != null && intent.getBooleanExtra("auto", false);
        String v = intent != null ? intent.getStringExtra("vehicle") : null;
        vehicle = v != null && !v.isEmpty() ? v : WidgetOnEsta.prefs(this).getString("vehicle", "");
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26 && nm != null && nm.getNotificationChannel(CANAL) == null)
            nm.createNotificationChannel(new NotificationChannel(CANAL, txt("canal", "On està?"), NotificationManager.IMPORTANCE_LOW));
        Notification n = new NotificationCompat.Builder(this, CANAL)
            .setSmallIcon(R.drawable.ic_stat_onesta)
            .setContentTitle(txt("desant", "Desant la posició…"))
            .setOngoing(true)
            .build();
        try {
            if (Build.VERSION.SDK_INT >= 29) startForeground(NOTIF, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION);
            else startForeground(NOTIF, n);
        } catch (RuntimeException e) {
            falla(txt("noUbicacio", "No s'ha pogut obtenir la ubicació"));
            return START_NOT_STICKY;
        }
        if (auto && Build.VERSION.SDK_INT >= 29 && checkSelfPermission(Manifest.permission.ACCESS_BACKGROUND_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            falla(null);   // sense «Permet sempre» no es pot llegir la ubicació amb l'app tancada
            return START_NOT_STICKY;
        }
        if (!auto && WidgetOnEsta.provaAcabada(this)) {   // prova acabada (el widget no s'havia repintat): obre l'app per desbloquejar
            falla(txt("pagCal", "La prova s'ha acabat: toca per desbloquejar On està?"));
            return START_NOT_STICKY;
        }
        if (vehicle.isEmpty() || checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED
                && checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            falla(txt("noPermis", "Obre On està? per donar permís d'ubicació"));
            return START_NOT_STICKY;
        }
        lm = (LocationManager) getSystemService(LOCATION_SERVICE);
        boolean algun = false;
        try {
            for (String p : new String[] { LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER }) {
                if (lm != null && lm.isProviderEnabled(p)) { lm.requestLocationUpdates(p, 1000, 0, ll, Looper.getMainLooper()); algun = true; }
            }
        } catch (SecurityException | IllegalArgumentException e) { algun = false; }
        if (!algun) { falla(txt("noUbicacio", "No s'ha pogut obtenir la ubicació")); return START_NOT_STICKY; }
        h.postDelayed(this::acaba, 20000);
        return START_NOT_STICKY;
    }

    private void acaba() {
        if (acabat) return;
        acabat = true;
        h.removeCallbacksAndMessages(null);
        try { if (lm != null) lm.removeUpdates(ll); } catch (RuntimeException ignored) { }
        if (millor == null) { falla(txt("noUbicacio", "No s'ha pogut obtenir la ubicació")); return; }
        try {
            JSONObject ev = new JSONObject();
            ev.put("id", UUID.randomUUID().toString()); ev.put("type", "save"); ev.put("vehicle", vehicle);
            ev.put("t", System.currentTimeMillis());
            ev.put("lat", millor.getLatitude()); ev.put("lng", millor.getLongitude()); ev.put("acc", (double) millor.getAccuracy());
            CotxePlugin.afegeix(this, ev);
        } catch (Exception e) { falla(txt("noUbicacio", "No s'ha pogut obtenir la ubicació")); return; }
        CotxePlugin.posaHasPos(this, vehicle, true);   // el Bluetooth del cotxe ja la podrà esborrar
        WidgetOnEsta.posaTe(this, vehicle, true);      // el widget passa a «Arribar»
        ZonaPlugin.anullaVehicle(this, vehicle);       // la zona de pagament era de l'aparcament d'abans
        CotxePlugin.avisa();                           // si l'app està oberta, l'aplica ara mateix
        String n = String.valueOf(Math.round(millor.getAccuracy()));
        if (auto) { if (CotxeReceiver.config(this).optBoolean("notify", true)) avisaDesada(n); }
        else Toast.makeText(this, txt("desada", "Posició desada (±{n} m)").replace("{n}", n), Toast.LENGTH_SHORT).show();
        para();
    }

    /** Desada sola en baixar del cotxe: notificació discreta; en tocar-la s'obre l'app amb la posició. */
    private void avisaDesada(String n) {
        JSONObject d = CotxeReceiver.dispositiu(this, vehicle), cfg = CotxeReceiver.config(this);
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26 && nm != null && nm.getNotificationChannel(CANAL_AUTO) == null)
            nm.createNotificationChannel(new NotificationChannel(CANAL_AUTO, cfg.optString("autoChannel", "On està?"), NotificationManager.IMPORTANCE_DEFAULT));
        Intent obre = new Intent(Intent.ACTION_VIEW, Uri.parse("onesta://veure")).setPackage(getPackageName());
        PendingIntent pi = PendingIntent.getActivity(this, 9104, obre, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        String body = d != null ? d.optString("autoBody").replace("{n}", n) : "";
        NotificationCompat.Builder b = new NotificationCompat.Builder(this, CANAL_AUTO)
            .setSmallIcon(R.drawable.ic_stat_onesta)
            .setContentTitle(d != null ? d.optString("autoTitle") : txt("desada", "Posició desada (±{n} m)").replace("{n}", n))
            .setContentText(body)
            .setAutoCancel(true)
            .setContentIntent(pi);
        try { NotificationManagerCompat.from(this).notify(("auto" + vehicle).hashCode(), b.build()); } catch (SecurityException ignored) { }
    }

    /** No s'ha pogut: notificació que obre l'app i desa des d'allà. */
    private void falla(String text) {
        acabat = true;
        if (auto) { CotxeReceiver.pregunta(this, CotxeReceiver.config(this), CotxeReceiver.dispositiu(this, vehicle)); para(); return; }
        Uri.Builder u = Uri.parse("onesta://guardar").buildUpon();
        if (vehicle != null && !vehicle.isEmpty()) u.appendQueryParameter("v", vehicle);
        Intent obre = new Intent(Intent.ACTION_VIEW, u.build()).setPackage(getPackageName());
        PendingIntent pi = PendingIntent.getActivity(this, 9103, obre, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        NotificationCompat.Builder b = new NotificationCompat.Builder(this, CotxeReceiver.CANAL_DESA)
            .setSmallIcon(R.drawable.ic_stat_onesta).setContentTitle(text).setAutoCancel(true)
            .setTimeoutAfter(10 * 60 * 1000).setContentIntent(pi);
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26 && nm != null && nm.getNotificationChannel(CotxeReceiver.CANAL_DESA) == null)
            nm.createNotificationChannel(new NotificationChannel(CotxeReceiver.CANAL_DESA, txt("canal", "On està?"), NotificationManager.IMPORTANCE_HIGH));
        try { NotificationManagerCompat.from(this).notify(NOTIF + 1, b.build()); } catch (SecurityException ignored) { }
        para();
    }

    private void para() {
        if (Build.VERSION.SDK_INT >= 24) stopForeground(STOP_FOREGROUND_REMOVE); else stopForeground(true);
        stopSelf();
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }
}
