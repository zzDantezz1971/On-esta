package cat.onesta.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import androidx.core.content.ContextCompat;

/** L'alarma exacta que posa CotxeReceiver en desconnectar-se del cotxe: des d'aquí sí que es pot arrencar DesaService. */
public class DesaAlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent in) {
        String vehicle = in.getStringExtra("vehicle");
        if (vehicle == null || vehicle.isEmpty()) return;
        try {
            ContextCompat.startForegroundService(c, new Intent(c, DesaService.class).putExtra("vehicle", vehicle).putExtra("auto", true));
        } catch (Exception e) {
            CotxeReceiver.pregunta(c, CotxeReceiver.config(c), CotxeReceiver.dispositiu(c, vehicle));
        }
    }
}
