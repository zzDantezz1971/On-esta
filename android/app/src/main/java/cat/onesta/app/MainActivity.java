package cat.onesta.app;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import com.getcapacitor.BridgeActivity;

/**
 * On està? (app d'Android). La pantalla és la web (www/) dins de Capacitor.
 * - Complements propis: KasaNativePlugin (veu, barres del sistema) i CotxePlugin (esborrar la posició en
 *   connectar el cotxe).
 * - D'extrem a extrem com demana Android 15, però el contingut va separat de les barres: darrere es veu el color de
 *   l'app (KasaNativePlugin.setBars el canvia segons el tema clar o fosc).
 * - Accessos directes de la icona (res/xml/shortcuts.xml): onesta://guardar i onesta://veure → la web rep ?a=…
 */
public class MainActivity extends BridgeActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        registerPlugin(KasaNativePlugin.class);
        registerPlugin(CotxePlugin.class);
        registerPlugin(ZonaPlugin.class);
        registerPlugin(WidgetPlugin.class);
        registerPlugin(ProvaPlugin.class);
        registerPlugin(ActualitzaPlugin.class);
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this, SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT), SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT));

        // la mida de lletra d'Android no canvia l'app (les pantalles estan pensades per al 100 %)
        if (getBridge() != null && getBridge().getWebView() != null) getBridge().getWebView().getSettings().setTextZoom(100);

        WindowInsetsControllerCompat bars = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        bars.setAppearanceLightStatusBars(true);
        bars.setAppearanceLightNavigationBars(true);
        paintBehindBars(this, Color.WHITE);

        View content = findViewById(android.R.id.content);
        ViewCompat.setOnApplyWindowInsetsListener(content, (v, insets) -> {
            Insets sys = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            // el teclat NO: ja ho fa Capacitor (SystemBars, a la vista de sobre); sumar-lo aquí també deixava un
            // espai buit del doble d'alt i el diàleg tallat
            v.setPadding(sys.left, sys.top, sys.right, sys.bottom);
            return WindowInsetsCompat.CONSUMED;
        });

        drecera(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        drecera(intent);
    }

    /** Accés directe: carrega la web amb ?a=guardar o ?a=veure (la web ja ho entén). */
    private void drecera(Intent in) {
        Uri u = in != null ? in.getData() : null;
        if (u == null || !"onesta".equals(u.getScheme())) return;
        String a = u.getHost();
        if (!"guardar".equals(a) && !"veure".equals(a)) return;
        if (getBridge() == null || getBridge().getWebView() == null) return;
        String url = getBridge().getLocalUrl() + "/?a=" + a;
        // «Has aparcat?» (CotxeReceiver): quin vehicle i quan t'has desconnectat del cotxe
        String v = u.getQueryParameter("v"), t = u.getQueryParameter("t");
        if (v != null) url += "&v=" + Uri.encode(v);
        if (t != null) url += "&t=" + Uri.encode(t);
        final String desti = url;
        getBridge().getWebView().post(() -> getBridge().getWebView().loadUrl(desti));
    }

    /** Pinta del color de l'app tot el que queda darrere de les barres del sistema. */
    static void paintBehindBars(Activity a, int color) {
        a.getWindow().setBackgroundDrawable(new ColorDrawable(color));
        View decor = a.getWindow().getDecorView();
        View title = decor.findViewById(android.R.id.title);
        if (title != null) {
            View box = title.getParent() instanceof View ? (View) title.getParent() : null;
            if (box != null && box != decor && box.findViewById(android.R.id.content) == null) box.setVisibility(View.GONE);
            else title.setVisibility(View.GONE);
        }
        View v = a.findViewById(android.R.id.content);
        while (v != null) {
            v.setBackgroundColor(color);
            ViewParent p = v.getParent();
            v = p instanceof ViewGroup ? (View) p : null;
        }
    }
}
