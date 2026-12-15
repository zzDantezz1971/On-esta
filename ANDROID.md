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
   Registrar també `CotxePlugin` (vegeu «Esborrar la posició en connectar el cotxe»).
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

## Esborrar la posició en connectar el cotxe (fet a la web 5.2 · falta muntar-ho a l'app)

En David desa la posició per si l'endemà no se'n recorda; si se'n recorda no obre l'app i la posició queda
guardada. Vol que **s'esborri sola en connectar Android Auto, sense obrir l'app**.

**Ja fet:**
- Web: `cotxe.js` + Configuració › «Quan agafes el vehicle» › «Esborra la posició en connectar el cotxe»
  (interruptor) i, per a cada vehicle, «Tria el Bluetooth». A la web surt desactivat: «Disponible a l'app de Play Store».
- Natiu: `natiu/android/` → `CotxePlugin.java`, `CotxeReceiver.java`, `DesfesReceiver.java`,
  `AndroidManifest-afegir.xml`, `ic_stat_onesta.xml`.

**Muntar-ho a l'app:**
1. Copiar els tres `.java` a `android/app/src/main/java/cat/onesta/app/` (paquet `cat.onesta.app`).
2. `MainActivity.onCreate`: `registerPlugin(CotxePlugin.class);` abans de `super.onCreate`.
3. Afegir al manifest el que hi ha a `AndroidManifest-afegir.xml`.
4. `ic_stat_onesta.xml` a `res/drawable/`.
5. Dependència `androidx.core` (Capacitor ja la porta).

**Com funciona:**
- Android Auto (cable o sense fil) sempre connecta el Bluetooth del cotxe → `CotxeReceiver` rep
  `ACTION_ACL_CONNECTED` (excepció de difusions implícites: arriba amb l'app tancada).
- Si el dispositiu és el d'un vehicle **amb posició** (`hasPos`, que la web manté al dia): desa un esdeveniment
  `clear` a SharedPreferences i notificació «Posició esborrada: Hyundai» amb **Desfés**.
- En obrir l'app (o si ja és oberta, per l'esdeveniment `cotxe`), la web recull els esdeveniments: la posició passa a
  l'historial. «Desfés» desa un `undo` i la web la torna a posar (fins i tot si ja s'havia aplicat).
- Textos de la notificació: els envia la web ja traduïts (`setConfig`), en l'idioma de l'app.
- Permisos: `BLUETOOTH_CONNECT` (en triar el dispositiu) i `POST_NOTIFICATIONS` (en activar l'opció).
- `CarConnection` (androidx.car.app) no serveix: només funciona amb l'app en marxa.
- Honor: si l'app es força a aturar o l'estalvi de bateria la bloqueja, Android no envia difusions.
  Posar-la a **gestió manual** a Bateria › Inici d'aplicacions (explicar-ho a l'ajuda o a la fitxa).
- Play Console: declarar l'ús de Bluetooth (no cal ubicació en segon pla).

**Provar:** activar l'opció, triar el Bluetooth del cotxe al Hyundai, desar posició, tancar l'app i connectar
Android Auto → ha de sortir la notificació; en obrir l'app, sense posició i amb l'entrada a l'historial.
Provar també «Desfés» abans i després d'obrir l'app.

## Pendent de provar quan sigui app (15/12/2026)

- **Veu en gallec i basc amb AhoTTS.** A la web no funciona: Chrome només dona a les pàgines les veus de Google
  (93 veus al mòbil d'en David, cap en gallec ni basc), encara que AhoTTS sigui el motor preferit.
  El mòbil d'en David ja té AhoTTS amb les veus gallegues descarregades. A l'app, `veu.js` ha de trobar AhoTTS amb
  `voiceStatus` i parlar-hi només dins de l'app (Configuració › Veu ha de dir «Motor de veu: AhoTTS»).
  Comprovar: canviar a Galego → «Probar a voz» → ha de sonar en gallec; i fer una ruta curta amb la veu activada.
