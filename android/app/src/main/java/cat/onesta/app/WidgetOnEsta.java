package cat.onesta.app;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.Bundle;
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

    /** Part de l'amplada de la cel·la que ocupa la peça negra: com una icona normal del llançador (Honor: la icona fa 170 px i amb 0,70 la peça en feia 158). */
    static final float ICONA = 0.75f;

    static RemoteViews vista(Context c, Bundle opts) {
        SharedPreferences sp = prefs(c);
        String vehicle = sp.getString("vehicle", "");
        boolean te = sp.getBoolean("te", false);
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_onesta);
        String nom = sp.getString("nom", "");
        String etiqueta = nom.isEmpty() ? c.getString(R.string.app_name) : nom;

        int fl = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        PendingIntent accio;
        String txt;
        if (te) {
            // Arribar: obre l'app amb la ruta
            txt = sp.getString("anar", "");
            if (txt.isEmpty()) txt = c.getString(R.string.widget_anar);
            Uri.Builder u = Uri.parse("onesta://veure").buildUpon();
            if (!vehicle.isEmpty()) u.appendQueryParameter("v", vehicle);
            Intent anar = new Intent(Intent.ACTION_VIEW, u.build()).setPackage(c.getPackageName());
            accio = PendingIntent.getActivity(c, 9101, anar, fl);
        } else {
            // Desa: servei en primer pla breu (tocar un widget permet fer-lo servir i llegir la ubicació)
            txt = sp.getString("desa", "");
            if (txt.isEmpty()) txt = c.getString(R.string.sc_guardar);
            if (provaAcabada(c)) {
                // la prova s'ha acabat: obre l'app, que demana desbloquejar-la
                Uri.Builder u = Uri.parse("onesta://guardar").buildUpon();
                if (!vehicle.isEmpty()) u.appendQueryParameter("v", vehicle);
                accio = PendingIntent.getActivity(c, 9104, new Intent(Intent.ACTION_VIEW, u.build()).setPackage(c.getPackageName()), fl);
            } else {
                Intent desa = new Intent(c, DesaService.class);
                accio = Build.VERSION.SDK_INT >= 26
                    ? PendingIntent.getForegroundService(c, 9102, desa, fl) : PendingIntent.getService(c, 9102, desa, fl);
            }
        }
        v.setTextViewText(R.id.w_lbl, txt);
        v.setContentDescription(R.id.w_tot, txt + " · " + (nom.isEmpty() ? c.getString(R.string.app_name) : nom));
        v.setOnClickPendingIntent(R.id.w_tot, accio);
        // la peça, de la mida d'una icona, i el nom (acció) just a sota
        int costat = costat(opts);
        float d = c.getResources().getDisplayMetrics().density;
        int px = Math.max(48, Math.round(costat * d));
        try {
            v.setImageViewBitmap(R.id.w_img, peca(c, px, te ? R.drawable.ic_w_anar : R.drawable.ic_w_desa, etiqueta));
        } catch (RuntimeException e) {
            v.setImageViewResource(R.id.w_img, te ? R.drawable.ic_w_anar : R.drawable.ic_w_desa);
        }
        v.setViewPadding(R.id.w_lbl, 0, px + Math.round(4 * d), 0, 0);
        return v;
    }

    /** Costat de la peça en dp: el 75 % de l'amplada de la cel·la (com una icona); 56 dp si el llançador no ho diu. */
    static int costat(Bundle opts) {
        int w = opts == null ? 0 : opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0);
        int h = opts == null ? 0 : opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0);
        if (w <= 0) return 56;
        int cs = Math.round(w * ICONA);
        if (h > 0) cs = Math.min(cs, h);
        return Math.max(40, cs);
    }

    /**
     * Dibuixa la peça com la icona de l'app (icon.svg): fons negre arrodonit, la teulada daurada a dalt, el símbol
     * on la icona té la «P» i el nom del vehicle en blanc on diu «Parking», tan gran com hi càpiga.
     * Proporcions preses de la icona tal com es veu al llançador (en tants per cent del costat).
     */
    static Bitmap peca(Context c, int px, int simbol, String nom) {
        Bitmap b = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888);
        b.setDensity(c.getResources().getDisplayMetrics().densityDpi);
        Canvas cv = new Canvas(b);
        float u = px / 100f;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        // fons: degradat negre, cantonades com les icones
        p.setShader(new LinearGradient(px, px, 0, 0, 0xFF1A1A1A, 0xFF000000, Shader.TileMode.CLAMP));
        cv.drawRoundRect(new RectF(0, 0, px, px), 24 * u, 24 * u, p);
        // teulada daurada
        Paint t = new Paint(Paint.ANTI_ALIAS_FLAG);
        t.setStyle(Paint.Style.STROKE);
        t.setStrokeWidth(6.5f * u);
        t.setStrokeCap(Paint.Cap.ROUND);
        t.setStrokeJoin(Paint.Join.ROUND);
        t.setShader(new LinearGradient(0, 0, px, px, new int[] { 0xFFFFE08A, 0xFFE9B949, 0xFFB8862B }, null, Shader.TileMode.CLAMP));
        Path teulada = new Path();
        teulada.moveTo(9 * u, 31 * u); teulada.lineTo(50 * u, 5 * u); teulada.lineTo(91 * u, 31 * u);
        cv.drawPath(teulada, t);
        // símbol de l'acció (daurat), on la icona té la «P»
        Drawable dr = androidx.core.content.ContextCompat.getDrawable(c, simbol);
        if (dr != null) {
            int mida = Math.round(47 * u), x = Math.round(50 * u - mida / 2f), y = Math.round(26 * u);
            dr.setBounds(x, y, x + mida, y + mida);
            dr.draw(cv);
        }
        // nom del vehicle (blanc, negreta estreta), on la icona diu «Parking»
        Paint tx = new Paint(Paint.ANTI_ALIAS_FLAG);
        tx.setColor(0xFFFFFFFF);
        tx.setTextAlign(Paint.Align.CENTER);
        tx.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        float mida = 26 * u;
        tx.setTextSize(mida);
        while (mida > 8 * u && tx.measureText(nom) > 90 * u) { mida -= 0.5f * u; tx.setTextSize(mida); }
        String n = nom;
        if (tx.measureText(n) > 90 * u) {           // massa llarg fins i tot petit: el retalla
            while (n.length() > 1 && tx.measureText(n + "…") > 90 * u) n = n.substring(0, n.length() - 1);
            n = n + "…";
        }
        Paint.FontMetrics fm = tx.getFontMetrics();
        float centre = 86 * u;                       // centre vertical de la línia de text
        cv.drawText(n, 50 * u, centre - (fm.ascent + fm.descent) / 2f, tx);
        return b;
    }

    /** La prova de 30 dies s'ha acabat i no està comprada (ho diu la web amb «provaFi»). */
    static boolean provaAcabada(Context c) {
        long fi = prefs(c).getLong("provaFi", 0);
        return fi > 0 && System.currentTimeMillis() >= fi;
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
