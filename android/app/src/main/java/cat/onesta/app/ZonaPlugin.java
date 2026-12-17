package cat.onesta.app;

import android.Manifest;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import androidx.core.app.NotificationManagerCompat;
import com.getcapacitor.JSObject;
import com.getcapacitor.PermissionState;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.getcapacitor.annotation.Permission;
import com.getcapacitor.annotation.PermissionCallback;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Zona blava: avisos a una hora (abans que s'acabi i quan s'acaba), amb l'app tancada.
 * La web hi parla amb el nom «OnEstaZona»:
 *  - programa({ avisos:[{ id, at, title, body }], channel, route }): anul·la els d'abans i posa aquests
 *    (alarmes del sistema; es desen per tornar-les a posar si el mòbil es reinicia);
 *  - exacte(): { ok } si Android deixa fer alarmes a l'hora exacta («Alarmes i recordatoris», Android 12+);
 *  - obreExacte(): obre la pantalla per permetre-ho.
 * Sense el permís d'hora exacta, l'avís arriba igualment però pot endarrerir-se uns minuts.
 */
@CapacitorPlugin(
    name = "OnEstaZona",
    permissions = { @Permission(alias = "notifications", strings = { Manifest.permission.POST_NOTIFICATIONS }) }
)
public class ZonaPlugin extends Plugin {

    static final String PREFS = "onesta_zona";
    static final String K_AVISOS = "avisos";
    static final String K_CANAL = "canal";
    static final String K_RUTA = "ruta";

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE); }

    @PluginMethod
    public void programa(PluginCall call) {
        JSONArray nous = call.getArray("avisos") != null ? call.getArray("avisos") : new JSONArray();
        Context c = getContext();
        SharedPreferences sp = prefs(c);
        anulla(c, sp.getString(K_AVISOS, "[]"));
        sp.edit().putString(K_AVISOS, nous.toString())
            .putString(K_CANAL, call.getString("channel", "On està?"))
            .putString(K_RUTA, call.getString("route", "")).apply();
        posa(c, nous);
        if (nous.length() > 0 && Build.VERSION.SDK_INT >= 33 && getPermissionState("notifications") != PermissionState.GRANTED) {
            requestPermissionForAlias("notifications", call, "notifPermis");
            return;
        }
        call.resolve();
    }

    @PermissionCallback
    private void notifPermis(PluginCall call) { call.resolve(); }

    @PluginMethod
    public void exacte(PluginCall call) {
        JSObject r = new JSObject();
        r.put("ok", potExacte(getContext()));
        call.resolve(r);
    }

    @PluginMethod
    public void obreExacte(PluginCall call) {
        if (Build.VERSION.SDK_INT >= 31) {
            try {
                Intent in = new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + getContext().getPackageName()));
                in.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                getContext().startActivity(in);
            } catch (RuntimeException ignored) { }
        }
        call.resolve();
    }

    static boolean potExacte(Context c) {
        if (Build.VERSION.SDK_INT < 31) return true;
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        return am != null && am.canScheduleExactAlarms();
    }

    private static PendingIntent pi(Context c, int id, JSONObject a) {
        Intent in = new Intent(c, ZonaReceiver.class).setAction("cat.onesta.app.ZONA." + id);
        if (a != null) in.putExtra("id", id).putExtra("title", a.optString("title")).putExtra("body", a.optString("body"));
        return PendingIntent.getBroadcast(c, id, in, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    /** Anul·la les alarmes d'una llista desada. */
    static void anulla(Context c, String json) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        try {
            JSONArray a = new JSONArray(json);
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.optJSONObject(i);
                if (o != null) am.cancel(pi(c, o.optInt("id"), null));
            }
        } catch (Exception ignored) { }
    }

    /** S'ha esborrat la posició d'un vehicle amb l'app tancada (CotxeReceiver): fora els seus avisos. */
    static void anullaVehicle(Context c, String vehicle) {
        SharedPreferences sp = prefs(c);
        try {
            JSONArray a = new JSONArray(sp.getString(K_AVISOS, "[]")), resta = new JSONArray(), fora = new JSONArray();
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.optJSONObject(i);
                if (o == null) continue;
                (vehicle.equals(o.optString("vehicle")) ? fora : resta).put(o);
            }
            if (fora.length() == 0) return;
            anulla(c, fora.toString());
            sp.edit().putString(K_AVISOS, resta.toString()).apply();
            NotificationManagerCompat nm = NotificationManagerCompat.from(c);
            for (int i = 0; i < fora.length(); i++) nm.cancel(fora.optJSONObject(i).optInt("id"));
        } catch (Exception ignored) { }
    }

    /** Posa les alarmes (només les que són en el futur). */
    static void posa(Context c, JSONArray a) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        long ara = System.currentTimeMillis();
        boolean exacte = potExacte(c);
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o == null) continue;
            long at = o.optLong("at");
            if (at <= ara) continue;
            PendingIntent p = pi(c, o.optInt("id"), o);
            try {
                if (exacte) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p);
                else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p);
            } catch (SecurityException e) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p);
            }
        }
    }
}
