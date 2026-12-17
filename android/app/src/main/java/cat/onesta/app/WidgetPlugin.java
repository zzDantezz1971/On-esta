package cat.onesta.app;

import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

/**
 * La web (nom «OnEstaWidget») envia el que necessiten el widget i DesaService, ja traduït:
 * actualitza({ vehicle, te, provaFi, pagCal, nom, desa, anar, desant, desada, noUbicacio, noPermis, canal })
 * («te»: si el vehicle té posició; «desada» porta {n} per a la precisió en metres).
 */
@CapacitorPlugin(name = "OnEstaWidget")
public class WidgetPlugin extends Plugin {
    static final String[] CLAUS = { "vehicle", "nom", "desa", "anar", "desant", "desada", "noUbicacio", "noPermis", "canal", "pagCal" };

    @PluginMethod
    public void actualitza(PluginCall call) {
        android.content.SharedPreferences.Editor e = WidgetOnEsta.prefs(getContext()).edit();
        for (String k : CLAUS) e.putString(k, call.getString(k, ""));
        e.putBoolean("te", Boolean.TRUE.equals(call.getBoolean("te", false)));
        // final de la prova (ms; 0 si ja està comprada): després, «Desa» obre l'app per desbloquejar-la
        Double fi = call.getDouble("provaFi", 0.0);
        e.putLong("provaFi", fi == null ? 0 : (long) (double) fi);
        e.apply();
        WidgetOnEsta.refresca(getContext());
        call.resolve();
    }
}
