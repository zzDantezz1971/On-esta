package cat.onesta.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.google.android.gms.auth.blockstore.Blockstore;
import com.google.android.gms.auth.blockstore.BlockstoreClient;
import com.google.android.gms.auth.blockstore.StoreBytesData;

import java.nio.charset.StandardCharsets;

/**
 * Prova de 30 dies (nom «OnEstaProva»): diu quan va començar, perquè la web compti els dies.
 * El dia d'inici es desa a Block Store (Google Play services), que no s'esborra amb «Esborra les dades» de l'app
 * ni (segons Google) en desinstal·lar-la i tornar-la a instal·lar; i també a les preferències de l'app.
 * inici({ ara }) → { inici, blockstore }: el més antic de Block Store, les preferències i «ara» (el de la web).
 */
@CapacitorPlugin(name = "OnEstaProva")
public class ProvaPlugin extends Plugin {
    static final String PREFS = "onesta_prova";

    @PluginMethod
    public void inici(PluginCall call) {
        final Context c = getContext();
        final long ara = (long) (double) call.getDouble("ara", (double) System.currentTimeMillis());
        final SharedPreferences sp = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        final long local = sp.getLong("inici", 0);
        final boolean[] fet = { false };
        final BlockstoreClient client;
        try {
            client = Blockstore.getClient(c);
        } catch (Throwable e) {
            acaba(call, sp, null, ara, local, 0, fet);
            return;
        }
        // si Google Play services no respon, val el que hi ha a l'app
        new Handler(Looper.getMainLooper()).postDelayed(() -> acaba(call, sp, null, ara, local, 0, fet), 4000);
        try {
            client.retrieveBytes()
                .addOnSuccessListener(b -> acaba(call, sp, client, ara, local, llegeix(b), fet))
                .addOnFailureListener(e -> acaba(call, sp, client, ara, local, 0, fet));
        } catch (Throwable e) {
            acaba(call, sp, null, ara, local, 0, fet);
        }
    }

    static long llegeix(byte[] b) {
        try {
            if (b == null || b.length == 0) return 0;
            long v = Long.parseLong(new String(b, StandardCharsets.UTF_8).trim());
            return v > 0 && v <= System.currentTimeMillis() ? v : 0;
        } catch (Exception e) {
            return 0;
        }
    }

    private synchronized void acaba(PluginCall call, SharedPreferences sp, BlockstoreClient client, long ara, long local, long guardat, boolean[] fet) {
        if (fet[0]) return;
        fet[0] = true;
        long ini = ara > 0 ? ara : System.currentTimeMillis();
        if (local > 0 && local < ini) ini = local;
        if (guardat > 0 && guardat < ini) ini = guardat;
        sp.edit().putLong("inici", ini).apply();
        if (client != null && guardat != ini) {
            try {
                client.storeBytes(new StoreBytesData.Builder().setBytes(String.valueOf(ini).getBytes(StandardCharsets.UTF_8)).build());
            } catch (Throwable ignored) { }
        }
        JSObject r = new JSObject();
        r.put("inici", ini);
        r.put("blockstore", client != null && guardat > 0);
        call.resolve(r);
    }
}
