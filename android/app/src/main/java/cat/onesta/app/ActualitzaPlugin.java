package cat.onesta.app;

import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;

import androidx.core.content.FileProvider;

import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Actualitzacions (nom «OnEstaActualitza»): l'app no és a Google Play, així que es baixa l'APK nou de GitHub i
 * s'obre l'instal·lador d'Android (l'usuari només ha de tocar «Actualitza»).
 * - potInstallar() → { ok }: si l'usuari ja ha permès que On està? instal·li apps.
 * - obrePermis(): obre la pantalla d'Android per permetre-ho.
 * - instal·la({ url }): baixa l'APK (avisa «progres» { p } de 0 a 100) i obre l'instal·lador.
 */
@CapacitorPlugin(name = "OnEstaActualitza")
public class ActualitzaPlugin extends Plugin {

    @PluginMethod
    public void potInstallar(PluginCall call) {
        JSObject r = new JSObject();
        r.put("ok", Build.VERSION.SDK_INT < 26 || getContext().getPackageManager().canRequestPackageInstalls());
        call.resolve(r);
    }

    @PluginMethod
    public void obrePermis(PluginCall call) {
        try {
            Intent i = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + getContext().getPackageName()));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(i);
            call.resolve();
        } catch (Exception e) {
            call.reject("No s'ha pogut obrir");
        }
    }

    @PluginMethod
    public void instala(PluginCall call) {
        final String url = call.getString("url", "");
        if (url == null || !url.startsWith("https://")) { call.reject("URL"); return; }
        new Thread(() -> {
            File dir = new File(getContext().getCacheDir(), "actualitzacio");
            dir.mkdirs();
            File apk = new File(dir, "kasa-parking.apk");
            HttpURLConnection c = null;
            try {
                String u = url;
                // GitHub redirigeix a un altre servidor: se segueix a mà (fins a 5 vegades)
                for (int n = 0; n < 5; n++) {
                    c = (HttpURLConnection) new URL(u).openConnection();
                    c.setInstanceFollowRedirects(false);
                    c.setConnectTimeout(15000);
                    c.setReadTimeout(30000);
                    int code = c.getResponseCode();
                    if (code >= 300 && code < 400 && c.getHeaderField("Location") != null) {
                        u = new URL(new URL(u), c.getHeaderField("Location")).toString();
                        c.disconnect();
                        c = null;
                        continue;
                    }
                    if (code != 200) throw new Exception("HTTP " + code);
                    break;
                }
                if (c == null) throw new Exception("Massa redireccions");
                long total = c.getContentLengthLong();
                try (InputStream in = c.getInputStream(); OutputStream out = new FileOutputStream(apk)) {
                    byte[] buf = new byte[32768];
                    long fet = 0;
                    int last = -1, r;
                    while ((r = in.read(buf)) > 0) {
                        out.write(buf, 0, r);
                        fet += r;
                        if (total > 0) {
                            int p = (int) (fet * 100 / total);
                            if (p != last) {
                                last = p;
                                JSObject ev = new JSObject();
                                ev.put("p", p);
                                notifyListeners("progres", ev);
                            }
                        }
                    }
                }
                Uri uri = FileProvider.getUriForFile(getContext(), getContext().getPackageName() + ".fileprovider", apk);
                Intent i = new Intent(Intent.ACTION_VIEW);
                i.setDataAndType(uri, "application/vnd.android.package-archive");
                i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                getContext().startActivity(i);
                call.resolve();
            } catch (Exception e) {
                apk.delete();
                call.reject(String.valueOf(e.getMessage()));
            } finally {
                if (c != null) c.disconnect();
            }
        }).start();
    }
}
