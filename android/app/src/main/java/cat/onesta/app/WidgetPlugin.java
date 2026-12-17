package cat.onesta.app;

import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

/**
 * La web (nom «OnEstaWidget») envia el que necessiten el widget i DesaService, ja traduït:
 * actualitza({ vehicle, te, nom, desa, anar, desant, desada, noUbicacio, noPermis, canal })
 * («te»: si el vehicle té posició; «desada» porta {n} per a la precisió en metres).
 */
@CapacitorPlugin(name = "OnEstaWidget")
public class WidgetPlugin extends Plugin {
    static final String[] CLAUS = { "vehicle", "nom", "desa", "anar", "desant", "desada", "noUbicacio", "noPermis", "canal" };

    @PluginMethod
    public void actualitza(PluginCall call) {
        android.content.SharedPreferences.Editor e = WidgetOnEsta.prefs(getContext()).edit();
        for (String k : CLAUS) e.putString(k, call.getString(k, ""));
        e.putBoolean("te", Boolean.TRUE.equals(call.getBoolean("te", false)));
        e.apply();
        WidgetOnEsta.refresca(getContext());
        call.resolve();
    }
}
