package cat.onesta.app;

import android.Manifest;
import android.annotation.SuppressLint;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.content.SharedPreferences;
import android.os.Build;
import com.getcapacitor.JSArray;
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
 * Esborrar la posició quan el mòbil es connecta al cotxe (Android Auto o Bluetooth).
 * La web (cotxe.js) hi parla amb el nom «OnEstaCotxe»:
 *  - bondedDevices(): llista de dispositius Bluetooth vinculats (demana BLUETOOTH_CONNECT si cal);
 *  - setConfig({ enabled, channel, undo, devices:[{ mac, vehicle, hasPos, title, body }] }): es desa a
 *    SharedPreferences perquè CotxeReceiver ho llegeixi amb l'app tancada;
 *  - takeEvents(): retorna i buida els esdeveniments desats pel receptor;
 *  - esdeveniment «cotxe»: s'emet si l'app està oberta quan passa alguna cosa.
 */
@CapacitorPlugin(
    name = "OnEstaCotxe",
    permissions = {
        @Permission(alias = "bluetooth", strings = { Manifest.permission.BLUETOOTH_CONNECT }),
        @Permission(alias = "notifications", strings = { Manifest.permission.POST_NOTIFICATIONS }),
        @Permission(alias = "ubi", strings = { Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION }),
        @Permission(alias = "fons", strings = { Manifest.permission.ACCESS_BACKGROUND_LOCATION }),
    }
)
public class CotxePlugin extends Plugin {

    static final String PREFS = "onesta_cotxe";
    static final String K_CONFIG = "config";
    static final String K_EVENTS = "events";

    private static CotxePlugin instance;

    @Override
    public void load() { instance = this; }

    /** El receptor ho crida: si l'app està oberta, la web recull els esdeveniments al moment. */
    static void avisa() {
        CotxePlugin p = instance;
        if (p != null && p.getBridge() != null) p.notifyListeners("cotxe", new JSObject());
    }

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE); }

    // ---------- dispositius vinculats ----------
    @PluginMethod
    public void bondedDevices(PluginCall call) {
        if (Build.VERSION.SDK_INT >= 31 && getPermissionState("bluetooth") != PermissionState.GRANTED) {
            requestPermissionForAlias("bluetooth", call, "btPermis");
            return;
        }
        llista(call);
    }

    @PermissionCallback
    private void btPermis(PluginCall call) {
        if (Build.VERSION.SDK_INT >= 31 && getPermissionState("bluetooth") != PermissionState.GRANTED) { call.reject("denied"); return; }
        llista(call);
    }

    @SuppressLint("MissingPermission")
    private void llista(PluginCall call) {
        JSArray out = new JSArray();
        try {
            BluetoothManager bm = (BluetoothManager) getContext().getSystemService(Context.BLUETOOTH_SERVICE);
            BluetoothAdapter ad = bm != null ? bm.getAdapter() : null;
            if (ad != null) for (BluetoothDevice d : ad.getBondedDevices()) {
                JSObject o = new JSObject();
                o.put("mac", d.getAddress());
                String n = d.getName();
                o.put("nom", n != null ? n : d.getAddress());
                out.put(o);
            }
        } catch (SecurityException e) { call.reject("denied"); return; }
        JSObject r = new JSObject();
        r.put("devices", out);
        call.resolve(r);
    }

    // ---------- ubicació amb l'app tancada (desar sol en baixar del cotxe) ----------
    static boolean teFons(Context c) {
        if (Build.VERSION.SDK_INT < 29)
            return c.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                || c.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
        return c.checkSelfPermission(Manifest.permission.ACCESS_BACKGROUND_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    private void estat(PluginCall call) {
        JSObject r = new JSObject();
        r.put("fons", teFons(getContext()));
        r.put("exacte", ZonaPlugin.potExacte(getContext()));
        // sense «Dispositius propers» (Android 12+) el sistema no avisa de la connexió ni de la desconnexió del cotxe
        r.put("bt", Build.VERSION.SDK_INT < 31 || getPermissionState("bluetooth") == PermissionState.GRANTED);
        r.put("notif", Build.VERSION.SDK_INT < 33 || getPermissionState("notifications") == PermissionState.GRANTED);
        call.resolve(r);
    }

    /** Torna a demanar «Dispositius propers» (si s'havia tret o l'app s'ha reinstal·lat). */
    @PluginMethod
    public void demanaBt(PluginCall call) {
        if (Build.VERSION.SDK_INT >= 31 && getPermissionState("bluetooth") != PermissionState.GRANTED) { requestPermissionForAlias("bluetooth", call, "estatCb"); return; }
        estat(call);
    }

    @PluginMethod
    public void demanaNotif(PluginCall call) {
        if (Build.VERSION.SDK_INT >= 33 && getPermissionState("notifications") != PermissionState.GRANTED) { requestPermissionForAlias("notifications", call, "estatCb"); return; }
        estat(call);
    }

    @PermissionCallback
    private void estatCb(PluginCall call) { estat(call); }

    @PluginMethod
    public void estatFons(PluginCall call) { estat(call); }

    /** Primer la ubicació normal (si cal) i després «Permet sempre» (a Android 11+ obre la pantalla del permís). */
    @PluginMethod
    public void demanaFons(PluginCall call) {
        if (teFons(getContext())) { estat(call); return; }
        if (getPermissionState("ubi") != PermissionState.GRANTED) { requestPermissionForAlias("ubi", call, "ubiCb"); return; }
        requestPermissionForAlias("fons", call, "fonsCb");
    }

    @PermissionCallback
    private void ubiCb(PluginCall call) {
        if (getPermissionState("ubi") == PermissionState.GRANTED && Build.VERSION.SDK_INT >= 29 && !teFons(getContext()))
            requestPermissionForAlias("fons", call, "fonsCb");
        else estat(call);
    }

    @PermissionCallback
    private void fonsCb(PluginCall call) { estat(call); }

    // ---------- configuració ----------
    @PluginMethod
    public void setConfig(PluginCall call) {
        prefs(getContext()).edit().putString(K_CONFIG, call.getData().toString()).apply();
        // la notificació amb «Desfés» necessita permís a Android 13+
        if (call.getBoolean("enabled", false) && Build.VERSION.SDK_INT >= 33
                && getPermissionState("notifications") != PermissionState.GRANTED) {
            requestPermissionForAlias("notifications", call, "notifPermis");
            return;
        }
        call.resolve();
    }

    @PermissionCallback
    private void notifPermis(PluginCall call) { call.resolve(); }

    // ---------- esdeveniments ----------
    @PluginMethod
    public void takeEvents(PluginCall call) {
        JSArray evs;
        synchronized (CotxePlugin.class) {
            SharedPreferences sp = prefs(getContext());
            try { evs = new JSArray(sp.getString(K_EVENTS, "[]")); } catch (Exception e) { evs = new JSArray(); }
            sp.edit().putString(K_EVENTS, "[]").apply();
        }
        JSObject r = new JSObject();
        r.put("events", evs);
        call.resolve(r);
    }

    /** Afegeix un esdeveniment (des dels receptors). */
    static void afegeix(Context c, JSONObject ev) {
        synchronized (CotxePlugin.class) {
            SharedPreferences sp = prefs(c);
            JSONArray a;
            try { a = new JSONArray(sp.getString(K_EVENTS, "[]")); } catch (Exception e) { a = new JSONArray(); }
            a.put(ev);
            // mai més de 50 pendents
            while (a.length() > 50) a.remove(0);
            sp.edit().putString(K_EVENTS, a.toString()).apply();
        }
    }

    /** Marca a la configuració si el vehicle té posició (per no avisar dues vegades seguides). */
    static void posaHasPos(Context c, String vehicle, boolean has) {
        synchronized (CotxePlugin.class) {
            SharedPreferences sp = prefs(c);
            try {
                JSONObject cfg = new JSONObject(sp.getString(K_CONFIG, "{}"));
                JSONArray ds = cfg.optJSONArray("devices");
                if (ds == null) return;
                for (int i = 0; i < ds.length(); i++) {
                    JSONObject d = ds.getJSONObject(i);
                    if (vehicle.equals(d.optString("vehicle"))) d.put("hasPos", has);
                }
                sp.edit().putString(K_CONFIG, cfg.toString()).apply();
            } catch (Exception ignored) {}
        }
    }
}
