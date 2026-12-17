package cat.onesta.app;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.widget.RemoteViews;

/**
 * Widget petit (1×1) de la pantalla d'inici, estil Kasa Apps, amb UNA sola acció segons el vehicle triat a l'app:
 *  - sense posició → «Desa»: desa la posició SENSE obrir l'app (DesaService: un moment el GPS i es tanca).
 *  - amb posició   → «Arribar»: obre l'app amb la ruta fins al vehicle (onesta://veure?v=…).
 * Els textos (ja traduïts) i si té posició («te») els envia la web amb WidgetPlugin; DesaService i CotxeReceiver
 * també canvien «te» quan desen o esborren amb l'app tancada.
 */
public class WidgetOnEsta extends AppWidgetProvider {

    static final String PREFS = "onesta_widget";

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE); }

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        for (int id : ids) m.updateAppWidget(id, vista(c));
    }

    static RemoteViews vista(Context c) {
        SharedPreferences sp = prefs(c);
        String vehicle = sp.getString("vehicle", "");
        boolean te = sp.getBoolean("te", false);
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_onesta);
        String nom = sp.getString("nom", "");
        v.setTextViewText(R.id.w_nom, nom.isEmpty() ? c.getString(R.string.app_name) : nom);

        int fl = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        PendingIntent accio;
        String txt;
        if (te) {
            // Arribar: obre l'app amb la ruta
            txt = sp.getString("anar", "");
            if (txt.isEmpty()) txt = c.getString(R.string.widget_anar);
            v.setImageViewResource(R.id.w_ico, R.drawable.ic_w_anar);
            Uri.Builder u = Uri.parse("onesta://veure").buildUpon();
            if (!vehicle.isEmpty()) u.appendQueryParameter("v", vehicle);
            Intent anar = new Intent(Intent.ACTION_VIEW, u.build()).setPackage(c.getPackageName());
            accio = PendingIntent.getActivity(c, 9101, anar, fl);
        } else {
            // Desa: servei en primer pla breu (tocar un widget permet fer-lo servir i llegir la ubicació)
            txt = sp.getString("desa", "");
            if (txt.isEmpty()) txt = c.getString(R.string.sc_guardar);
            v.setImageViewResource(R.id.w_ico, R.drawable.ic_w_desa);
            Intent desa = new Intent(c, DesaService.class);
            accio = Build.VERSION.SDK_INT >= 26
                ? PendingIntent.getForegroundService(c, 9102, desa, fl) : PendingIntent.getService(c, 9102, desa, fl);
        }
        v.setTextViewText(R.id.w_acc, txt);
        v.setContentDescription(R.id.w_arrel, txt + " · " + (nom.isEmpty() ? c.getString(R.string.app_name) : nom));
        v.setOnClickPendingIntent(R.id.w_arrel, accio);
        return v;
    }

    /** Torna a pintar tots els widgets posats. */
    static void refresca(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        int[] ids = m.getAppWidgetIds(new ComponentName(c, WidgetOnEsta.class));
        if (ids == null || ids.length == 0) return;
        RemoteViews v = vista(c);
        for (int id : ids) m.updateAppWidget(id, v);
    }

    /** Canvia si el vehicle té posició (només si és el del widget) i el torna a pintar. */
    static void posaTe(Context c, String vehicle, boolean te) {
        SharedPreferences sp = prefs(c);
        String v = sp.getString("vehicle", "");
        if (!v.isEmpty() && vehicle != null && !vehicle.isEmpty() && !v.equals(vehicle)) return;
        sp.edit().putBoolean("te", te).apply();
        refresca(c);
    }

    /** CotxeReceiver: el Bluetooth del cotxe ha esborrat la posició. */
    static void sensePosicio(Context c, String vehicle) { posaTe(c, vehicle, false); }
}
