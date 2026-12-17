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
import android.os.Bundle;
import android.util.TypedValue;
import android.widget.RemoteViews;

/**
 * Widget petit (1×1) de la pantalla d'inici amb la forma de la icona de l'app (teulada, símbol i nom del vehicle)
 * i, a sota com el nom d'una icona, l'acció. UNA sola acció segons el vehicle triat a l'app:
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
        for (int id : ids) m.updateAppWidget(id, vista(c, m.getAppWidgetOptions(id)));
    }

    @Override
    public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle opts) {
        m.updateAppWidget(id, vista(c, opts));
    }

    /** Part de l'amplada de la cel·la que ocupa la peça negra: com una icona normal del llançador (Honor: ~171 de 244 px). */
    static final float ICONA = 0.70f;

    static RemoteViews vista(Context c, Bundle opts) {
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
        v.setTextViewText(R.id.w_lbl, txt);
        v.setContentDescription(R.id.w_tot, txt + " · " + (nom.isEmpty() ? c.getString(R.string.app_name) : nom));
        v.setOnClickPendingIntent(R.id.w_tot, accio);
        marges(c, v, opts);
        return v;
    }

    /** Fa la peça negra quadrada i de la mida d'una icona: centrada a dalt, com les icones (el nom de l'app va a sota). */
    static void marges(Context c, RemoteViews v, Bundle opts) {
        if (opts == null) return;
        int w = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0);    // vertical: amplada mínima
        int h = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0);   // vertical: alçada màxima
        if (w <= 0 || h <= 0) return;
        float d = c.getResources().getDisplayMetrics().density;
        int costat = Math.round(Math.min(w * ICONA, h));
        if (Build.VERSION.SDK_INT >= 31) {
            // mida exacta de la peça (l'alçada que dona el llançador pot ser més gran que la real: no s'hi fia)
            v.setViewLayoutWidth(R.id.w_arrel, costat, TypedValue.COMPLEX_UNIT_DIP);
            v.setViewLayoutHeight(R.id.w_arrel, costat, TypedValue.COMPLEX_UNIT_DIP);
        } else {
            int lat = Math.max(0, Math.round((w - costat) / 2f * d));
            int baix = Math.max(0, Math.round((h - costat) * d));
            v.setViewPadding(R.id.w_marc, lat, 0, lat, baix);
        }
        // el nom (Desa / Arribar) just a sota de la peça, com el d'una icona
        v.setViewPadding(R.id.w_lbl, 0, Math.round((costat + 4) * d), 0, 0);
        v.setViewVisibility(R.id.w_lbl, android.view.View.VISIBLE);
    }

    /** Torna a pintar tots els widgets posats. */
    static void refresca(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        int[] ids = m.getAppWidgetIds(new ComponentName(c, WidgetOnEsta.class));
        if (ids == null || ids.length == 0) return;
        for (int id : ids) m.updateAppWidget(id, vista(c, m.getAppWidgetOptions(id)));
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
