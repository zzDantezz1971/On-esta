package cat.onesta.app;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.view.View;
import android.widget.RemoteViews;

/**
 * Widget de la pantalla d'inici: el vehicle triat a l'app, on és (adreça i hora) i un botó:
 * «Desa la posició aquí» si no en té, o «Com hi arribo» si en té. Tocar-lo obre l'app.
 * Les dades (ja traduïdes) les envia la web amb WidgetPlugin cada vegada que es desa alguna cosa.
 * No mostra la distància: caldria la ubicació amb l'app tancada.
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
        boolean te = sp.getBoolean("te", false);
        String vehicle = sp.getString("vehicle", "");
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_onesta);
        v.setTextViewText(R.id.w_nom, sp.getString("nom", c.getString(R.string.app_name)));
        v.setTextViewText(R.id.w_adr, te ? sp.getString("adr", "") : sp.getString("buit", c.getString(R.string.widget_buit)));
        String sub = te ? sp.getString("sub", "") : "";
        v.setTextViewText(R.id.w_sub, sub);
        v.setViewVisibility(R.id.w_sub, sub.isEmpty() ? View.GONE : View.VISIBLE);
        v.setTextViewText(R.id.w_boto, te ? sp.getString("ruta", c.getString(R.string.sc_veure)) : sp.getString("desa", c.getString(R.string.sc_guardar_llarg)));

        int fl = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        Intent obre = c.getPackageManager().getLaunchIntentForPackage(c.getPackageName());
        if (obre != null) v.setOnClickPendingIntent(R.id.w_arrel, PendingIntent.getActivity(c, 9100, obre, fl));
        Uri.Builder u = Uri.parse(te ? "onesta://veure" : "onesta://guardar").buildUpon();
        if (!vehicle.isEmpty()) u.appendQueryParameter("v", vehicle);
        Intent boto = new Intent(Intent.ACTION_VIEW, u.build()).setPackage(c.getPackageName());
        v.setOnClickPendingIntent(R.id.w_boto, PendingIntent.getActivity(c, 9101, boto, fl));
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

    /** S'ha esborrat la posició amb l'app tancada (Bluetooth del cotxe): si és el vehicle del widget, ja no en té. */
    static void sensePosicio(Context c, String vehicle) {
        SharedPreferences sp = prefs(c);
        if (!vehicle.equals(sp.getString("vehicle", ""))) return;
        sp.edit().putBoolean("te", false).apply();
        refresca(c);
    }
}
