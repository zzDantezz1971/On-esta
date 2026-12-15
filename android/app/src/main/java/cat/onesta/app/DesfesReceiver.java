package cat.onesta.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import androidx.core.app.NotificationManagerCompat;
import org.json.JSONObject;
import java.util.UUID;

/** Botó «Desfés» de la notificació: desa un esdeveniment «undo» i la web torna a posar la posició. */
public class DesfesReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent in) {
        String ref = in.getStringExtra("ref"), vehicle = in.getStringExtra("vehicle");
        if (ref == null || vehicle == null) return;
        try {
            JSONObject ev = new JSONObject();
            ev.put("id", UUID.randomUUID().toString()); ev.put("type", "undo"); ev.put("ref", ref);
            ev.put("vehicle", vehicle); ev.put("t", System.currentTimeMillis());
            CotxePlugin.afegeix(c, ev);
        } catch (Exception ignored) { return; }
        CotxePlugin.posaHasPos(c, vehicle, true);
        NotificationManagerCompat.from(c).cancel(in.getIntExtra("notif", 0));
        CotxePlugin.avisa();
    }
}
