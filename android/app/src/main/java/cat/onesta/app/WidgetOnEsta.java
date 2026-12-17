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
 * Widget petit de la pantalla d'inici: el nom del vehicle triat a l'app i dos botons.
 *  - «Desa»: desa la posició SENSE obrir l'app (DesaService: un moment el GPS i es tanca).
 *  - «Arribar»: obre l'app amb la ruta fins al vehicle (onesta://veure?v=…).
 * Els textos (ja traduïts) els envia la web amb WidgetPlugin.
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
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_onesta);
        v.setTextViewText(R.id.w_nom, sp.getString("nom", c.getString(R.string.app_name)));
        v.setTextViewText(R.id.w_desa, sp.getString("desa", c.getString(R.string.sc_guardar)));
        v.setTextViewText(R.id.w_anar, sp.getString("anar", c.getString(R.string.widget_anar)));

        int fl = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        // el nom: obre l'app
        Intent obre = c.getPackageManager().getLaunchIntentForPackage(c.getPackageName());
        if (obre != null) v.setOnClickPendingIntent(R.id.w_nom, PendingIntent.getActivity(c, 9100, obre, fl));
        // Desa: servei en primer pla breu (tocar un widget permet fer-lo servir i llegir la ubicació)
        Intent desa = new Intent(c, DesaService.class);
        v.setOnClickPendingIntent(R.id.w_desa, Build.VERSION.SDK_INT >= 26
            ? PendingIntent.getForegroundService(c, 9102, desa, fl) : PendingIntent.getService(c, 9102, desa, fl));
        // Arribar: obre l'app amb la ruta
        Uri.Builder u = Uri.parse("onesta://veure").buildUpon();
        if (!vehicle.isEmpty()) u.appendQueryParameter("v", vehicle);
        Intent anar = new Intent(Intent.ACTION_VIEW, u.build()).setPackage(c.getPackageName());
        v.setOnClickPendingIntent(R.id.w_anar, PendingIntent.getActivity(c, 9101, anar, fl));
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

    /** (Es manté per a CotxeReceiver.) El widget ja no mostra si hi ha posició: no cal fer res. */
    static void sensePosicio(Context c, String vehicle) { }
}
