# On està? — com passar-la a app d'Android (Google Play)

La web ja està preparada per funcionar dins d'una app d'Android feta amb **Capacitor**, igual que Kasa Fit
(repositori `zzDantezz1971/Ejercicios-en-casa`). Quan es faci l'app, només cal embolicar-la; el codi de la web no
s'ha de tocar.

## Què ja està preparat

- **`veu.js`**: la veu detecta sola on s'executa (`Capacitor.isNativePlatform()`).
  - **Web**: `speechSynthesis`. Si el navegador no té veu de l'idioma, parla en castellà. En gallec i basc mostra
    els passos d'AhoTTS (cal posar-lo com a motor preferit del mòbil).
  - **App**: pregunta a **tots** els motors de veu instal·lats (Google, AhoTTS…) quin té l'idioma amb una veu
    descarregada, i parla amb aquell **només dins de l'app**, sense canviar el motor del mòbil. Mateixes regles que
    Kasa Fit (`src/services/Voice.ts`: `engineHas`, `chooseEngine`, `speakable`).
  - Si AhoTTS ja hi és però falta la veu, el botó diu «Descarrega la veu» i obre AhoTTS; en tornar a l'app es torna
    a mirar sol.
- Les dades es guarden a `localStorage`, que dins del WebView de Capacitor es conserva.
- Ubicació (`navigator.geolocation`), compartir (`navigator.share`) i pantalla encesa (`wakeLock`) funcionen al
  WebView; a l'app es poden canviar pels complements de Capacitor si cal.

## Passos per fer l'app

1. Afegir `package.json` amb Capacitor (mateixes versions que Kasa Fit):
   `@capacitor/core`, `@capacitor/android`, `@capacitor/cli`, `@capacitor-community/text-to-speech`.
2. `capacitor.config.ts`:
   ```ts
   const config = { appId: 'cat.onesta.app', appName: 'On està?', webDir: 'www', backgroundColor: '#000000' };
   ```
   (`www` = còpia d'`index.html`, `i18n.js`, `veu.js`, `leaflet/`, icones i `novetats.json`.)
3. `npx cap add android`.
4. Copiar de Kasa Fit el complement natiu **`KasaNativePlugin.java`**
   (`android/app/src/main/java/cat/exercicisacasa/app/`) al paquet nou i registrar-lo a `MainActivity`.
   `veu.js` fa servir aquests mètodes, amb el mateix nom: `voiceStatus`, `speakLoud`, `stopLoud`,
   `openVoiceInstall`. La resta (música, Bluetooth…) es pot treure.
5. `AndroidManifest.xml`:
   - Permisos `ACCESS_FINE_LOCATION` i `ACCESS_COARSE_LOCATION`.
   - Per poder veure els motors de veu instal·lats (Android 11+):
     ```xml
     <queries>
       <intent><action android:name="android.intent.action.TTS_SERVICE" /></intent>
       <package android:name="com.aholab.ahottsandroid" />
     </queries>
     ```
6. Icona adaptable: `tools/icono/generar.cjs` (mateix estil que Kasa Fit).
7. Accessos directes de la icona («Desa» i «Com hi arribo»): `shortcuts.xml` amb les URL `?a=guardar` i `?a=veure`,
   que la web ja entén.
8. Play Console: fitxa, captures, política de privadesa i **declaració d'ús de la ubicació** (només en primer pla).

## Millores que només es poden fer a l'app

- Que la veu continuï amb la pantalla bloquejada (servei en primer pla).
- Widget a la pantalla d'inici amb la distància fins al vehicle.
- Desar la posició sola en desconnectar el Bluetooth del cotxe (opcional: demana ubicació «sempre»).

## Esborrar la posició en agafar el cotxe (petició d'en David, 16/12/2026)

En David desa la posició per si l'endemà no se'n recorda, però si se'n recorda no obre l'app i la posició
queda guardada. Vol que **s'esborri sola quan el mòbil es connecta a Android Auto, sense obrir l'app**.

- Android Auto sempre connecta el Bluetooth del cotxe (també amb cable), així que la via fiable és
  un `BroadcastReceiver` declarat al manifest per a `BluetoothDevice.ACTION_ACL_CONNECTED`
  (és a la llista d'excepcions de difusions implícites: funciona amb l'app tancada).
- Permís `BLUETOOTH_CONNECT` (Android 12+). A Configuració de cada vehicle: «Bluetooth del cotxe» →
  triar un dispositiu vinculat (desar l'adreça MAC al vehicle).
- En rebre la connexió d'aquell dispositiu: passar la posició a l'historial (no perdre-la del tot),
  deixar el vehicle sense posició i mostrar una notificació «Posició esborrada · Desfés».
- Les dades viuen al WebView (localStorage): el receptor ha de desar una marca a SharedPreferences
  (p. ex. `esborrar:<id vehicle>:<hora>`) i l'app l'aplica en obrir-se; o bé moure les dades a Capacitor Preferences
  perquè el codi natiu les pugui tocar directament (millor, perquè el giny/accés directe ho vegin al moment).
- `CarConnection` (androidx.car.app) detecta Android Auto, però només amb l'app en marxa: no serveix sol.
- Honor: si l'usuari força l'aturada de l'app, Android no envia difusions fins que s'obre de nou.
  Explicar a l'ajuda que cal deixar l'app a «Gestió manual» a Inici d'aplicacions (bateria).

## Pendent de provar quan sigui app (15/12/2026)

- **Veu en gallec i basc amb AhoTTS.** A la web no funciona: Chrome només dona a les pàgines les veus de Google
  (93 veus al mòbil d'en David, cap en gallec ni basc), encara que AhoTTS sigui el motor preferit.
  El mòbil d'en David ja té AhoTTS amb les veus gallegues descarregades. A l'app, `veu.js` ha de trobar AhoTTS amb
  `voiceStatus` i parlar-hi només dins de l'app (Configuració › Veu ha de dir «Motor de veu: AhoTTS»).
  Comprovar: canviar a Galego → «Probar a voz» → ha de sonar en gallec; i fer una ruta curta amb la veu activada.
