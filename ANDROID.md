# On està? — app d'Android (Google Play)

L'app ja està feta amb **Capacitor**, igual que Kasa Fit (repositori `zzDantezz1971/Ejercicios-en-casa`):
la mateixa web (`index.html`, `i18n.js`, `veu.js`, `cotxe.js`, `leaflet/`…) dins d'una app d'Android.
Els canvis del dia a dia es fan a la web; per treure una versió nova a Google Play només cal compilar.

## Què hi ha

- `package.json`, `capacitor.config.json` (`cat.onesta.app`, «On està?»), `tools/www.cjs` (copia la web a `www/`).
- `android/`: projecte d'Android.
  - `MainActivity.java`: d'extrem a extrem, mida de lletra fixa, accessos directes (`onesta://guardar`, `onesta://veure`).
  - `KasaNativePlugin.java`: la veu de Kasa Fit (tots els motors, AhoTTS per a gallec i basc) i el color de les barres.
  - `CotxePlugin.java`, `CotxeReceiver.java`, `DesfesReceiver.java`: esborrar la posició en connectar el cotxe.
  - Manifest: ubicació (només amb l'app oberta), Bluetooth (`BLUETOOTH_CONNECT`), notificacions, vibració, sense AD_ID.
  - Icones (`tools/icono/android.cjs`, mateix sistema que Kasa Fit), pantalla d'arrencada, accessos directes traduïts.
  - Firma: `debug.keystore` per a les proves; la de Google Play es crea i es desa xifrada a la primera compilació.
- Complements de Capacitor: `@capacitor-community/text-to-speech`, `@capacitor/share`, `@capacitor-community/keep-awake`.
- A l'app no hi ha service worker ni «Actualitza l'app» (les versions noves arriben de Google Play).

## Complements natius des de la web (important)

- La web no passa per cap empaquetador, i amb Capacitor 8 `Capacitor.Plugins.X` és un objecte **buit**: cridar-hi un
  mètode fallava (`KN.setBars is not a function`) i l'app es quedava en blanc. Tampoc hi ha
  `Capacitor.registerPlugin` (és de `@capacitor/core`, que la web no porta). Els complements s'obtenen amb
  `natiu('Nom')` (a `index.html`): fa els mètodes a partir de `Capacitor.PluginHeaders` amb `nativePromise` i
  `nativeCallback`, com `@capacitor/core`; a la web torna `null`.
  Si un mètode no existeix a l'app, només falla aquella crida (no s'atura la pàgina).
- A `KasaNativePlugin.java` hi havia un comentari `/**` sense tancar que s'empassava `setBars` (compilava igual,
  però el mètode no existia). Vigilar els comentaris en copiar codi de Kasa Fit.
- Per trobar un error que deixa l'app en blanc, es pot tornar a posar un requadre vermell a `index.html` que mostri
  `window.onerror` (només a `https://localhost`, és a dir, a l'app); es va fer servir a la 5.17 i es va treure a la 5.18.
- Teclat: el `MainActivity` NO ha de sumar l'alçada del teclat (`ime`) al marge de baix: Capacitor 8 (SystemBars) ja
  ho fa a la vista de sobre, i sumar-ho dues vegades deixa un espai buit i els diàlegs tallats.
- Veu amb un altre motor (AhoTTS): `speakLoud` amb `loud: false` fa que el motor parli directament (`tts.speak`); amb
  `synthesizeToFile` + MediaPlayer, AhoTTS no sonava (amb AhoTTS com a motor del mòbil sí, perquè va per TextToSpeech).
  A més, `voiceStatus` pregunta al motor amb què ja es parla sense obrir-ne una altra
  connexió, cada frase que falla es torna a provar una vegada, i `veu.js` no parla fins que no sap quin motor fer servir.

## Com treure una versió

1. **Només la primera vegada**: GitHub → repositori On-esta → Settings → Secrets and variables → Actions →
   *New repository secret*: `ANDROID_KEYSTORE_PASSWORD` amb una contrasenya de **16 caràcters o més**
   (guardar-la bé: sense ella no es poden publicar actualitzacions).
2. GitHub → Actions → **App Android** → *Run workflow*.
3. En acabar, a la mateixa pàgina: `app-prova-apk` (per instal·lar al mòbil i provar) i `app-google-play-aab`
   (per pujar a Google Play Console). El número de versió és el de la web (`VERSIO`).

## Google Play Console (primera vegada)

- Crear l'app «On està?», gratuïta, sense anuncis.
- Pujar l'`.aab` a Prova interna (o tancada) i després a Producció.
- Fitxa: descripció, captures, icona 512 (`icon-512-v2.png`), gràfic destacat 1024×500.
- Política de privadesa (pot ser una pàgina a GitHub Pages): les posicions només es guarden al mòbil; l'adreça es
  demana a OpenStreetMap (Nominatim) i la ruta a FOSSGIS (OSRM); no es recull res més.
- Seguretat de les dades: ubicació aproximada i precisa, només al dispositiu, no compartida.
- Permisos: ubicació només en primer pla; Bluetooth per saber quan el mòbil es connecta al cotxe.

## Millores que només es poden fer a l'app

- Que la veu continuï amb la pantalla bloquejada (servei en primer pla).
- Widget a la pantalla d'inici amb la distància fins al vehicle.
- Desar la posició sola en desconnectar el Bluetooth del cotxe (opcional: demana ubicació «sempre»).

## Esborrar la posició en connectar el cotxe (fet a la web 5.2 · falta muntar-ho a l'app)

En David desa la posició per si l'endemà no se'n recorda; si se'n recorda no obre l'app i la posició queda
guardada. Vol que **s'esborri sola en connectar Android Auto, sense obrir l'app**.

**Ja fet** (dins del projecte `android/`): `CotxePlugin.java`, `CotxeReceiver.java`, `DesfesReceiver.java`,
receptors i permisos al manifest, `res/drawable/ic_stat_onesta.xml`. A la web: `cotxe.js` i l'opció a Configuració.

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

## Zona blava (avisos amb l'app tancada)
- La web desa la zona blava a la posició (`p.zb = { ini, fi, avis }`) i, a cada `desar()`, `sincZb()` envia a
  `OnEstaZona.programa()` tots els avisos pendents (el d'«avís» i el de «s'ha acabat», amb el text ja traduït).
- `ZonaPlugin` anul·la els d'abans i posa alarmes del sistema (`setExactAndAllowWhileIdle` si hi ha permís
  d'«Alarmes i recordatoris», si no `setAndAllowWhileIdle`, que pot endarrerir-se uns minuts). Les desa a
  SharedPreferences i `ZonaReceiver` les torna a posar després de reiniciar o d'actualitzar l'app.
- En esborrar la posició amb l'app tancada (Bluetooth del cotxe), `CotxeReceiver` crida `ZonaPlugin.anullaVehicle`.
- Permisos: `SCHEDULE_EXACT_ALARM` (l'usuari el dona; Google Play l'accepta) i `RECEIVE_BOOT_COMPLETED`.

## «Has aparcat?» en desconnectar-se del cotxe
- `CotxeReceiver` també rep `ACL_DISCONNECTED` (és a la llista d'excepcions, arriba amb l'app tancada). Si la
  configuració té `ask` i el vehicle no té posició, notificació amb «Desa» → `onesta://guardar?v=<vehicle>&t=<ms>`.
- `MainActivity.drecera` passa `v` i `t` a la web: selecciona el vehicle i desa; si han passat 3 min o més, avisa.
- No es llegeix la ubicació amb l'app tancada (caldria «Ubicació tot el temps»): la desa l'app en obrir-se.

## Widget de la pantalla d'inici
- `WidgetOnEsta` (1×1, `res/xml/widget_onesta.xml`, `res/layout/widget_onesta.xml`), amb la forma de la icona de l'app (fons negre,
  teulada daurada `ic_w_teulada`, símbol daurat `ic_w_desa`/`ic_w_anar` i el text de l'acció en blanc; sense ratlles).
  Dins de la peça: teulada, símbol i el nom del vehicle (`w_nom`); a sota, com el nom d'una icona, l'acció (`w_lbl`).
  Pesos + `fitCenter` + `autoSizeTextType`: el contingut omple la peça. La peça té la mida d'una icona: `marges()` llegeix
  la mida de la cel·la (`getAppWidgetOptions`, també a `onAppWidgetOptionsChanged`) i la deixa quadrada al 70 % de
  l'amplada (`ICONA`), a dalt (API 31+: `setViewLayoutWidth/Height`, perquè l'alçada que dona Honor és més gran que la
  real i amb marges la peça quedava aixafada; abans de 31, marges); `w_lbl` va just a sota. Si el llançador no dona la mida, la peça omple la cel·la sense nom. Una sola acció, tot el widget és el botó:
  sense posició (`te=false`) «Desa» → `DesaService` (servei en primer pla de tipus `location`, uns segons: tocar un widget
  permet arrencar-lo i llegir la ubicació amb el permís «mentre s'usa l'app») desa un esdeveniment `save` a la cua de
  CotxePlugin, que la web aplica en obrir-se (`aplicaCotxe`). Missatge «Posició desada (±n m)»; si no pot, notificació que
  obre l'app i desa. Amb posició (`te=true`) «Arribar» → `onesta://veure?v=…` (obre l'app amb la ruta).
- `te` el posa la web (`sincWidget`), `DesaService` (true en desar) i `CotxeReceiver` (false en esborrar amb el Bluetooth,
  `WidgetOnEsta.sensePosicio`), així canvia encara que l'app estigui tancada.
- La web hi envia els textos ja traduïts amb `OnEstaWidget.actualitza()` des de `sincWidget()` (a cada `desar()`).
- Permisos: `FOREGROUND_SERVICE` i `FOREGROUND_SERVICE_LOCATION` (a Google Play cal explicar-ho: només en tocar «Desa»).
- Al disseny del widget només hi poden anar vistes de RemoteViews (LinearLayout, FrameLayout, TextView, ImageView…).
  Un `<View>` fa que el llançador digui «No es pot afegir el widget» (va passar a la 5.30).
