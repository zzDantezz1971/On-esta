package cat.onesta.app;

import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

/**
 * La web (nom «OnEstaWidget») envia el que ha de mostrar el widget:
 * actualitza({ vehicle, nom, te, adr, sub, buit, desa, ruta }) — textos ja traduïts.
 */
@CapacitorPlugin(name = "OnEstaWidget")
public class WidgetPlugin extends Plugin {
    @PluginMethod
    public void actualitza(PluginCall call) {
        WidgetOnEsta.prefs(getContext()).edit()
            .putString("vehicle", call.getString("vehicle", ""))
            .putString("nom", call.getString("nom", ""))
            .putBoolean("te", Boolean.TRUE.equals(call.getBoolean("te", false)))
            .putString("adr", call.getString("adr", ""))
            .putString("sub", call.getString("sub", ""))
            .putString("buit", call.getString("buit", ""))
            .putString("desa", call.getString("desa", ""))
            .putString("ruta", call.getString("ruta", ""))
            .apply();
        WidgetOnEsta.refresca(getContext());
        call.resolve();
    }
}
