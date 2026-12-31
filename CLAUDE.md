# On està? — notas para el desarrollo

App para guardar dónde has dejado el coche (o la moto, la bici…) y volver a él a pie.
**Solo app de Android**, gratis y **fuera de Google Play**: el APK firmado se publica como release de GitHub
(`releases/latest/download/kasa-parking.apk`) y se descarga desde https://kasaapps.cat/parking/ (Capacitor; ver `ANDROID.md`). Desde la 5.41 no hay versión web: en GitHub Pages
(https://zzdantezz1971.github.io/On-esta/) solo sale un aviso («ara és una app d'Android»); en `localhost` la app va
entera para poder probarla.
Es de la familia «Kasa» de David, como Kasa Fit (repo `zzDantezz1971/Ejercicios-en-casa`), del que se copian ideas y código nativo.

## Cómo trabajar con David

- Habla en **castellano**. Usa el móvil Android (Honor, Chrome) y prueba con capturas de pantalla.
- **Cambios visuales: enseñar antes de subir.** Hacer una captura/maqueta (Playwright) y esperar el «adelante».
  Cambios pequeños y claros que pide directamente: hacerlos y subirlos.
- Le gusta un aspecto sobrio y profesional. Ha rechazado: azules tipo «Windows 95», índigo, opciones de color de acento,
  botones con borde llamativo, cambios exagerados («no te pases»).
- Al terminar: resumen corto, compilar el APK y dar el enlace de la ejecución de GitHub Actions.

## Cada versión publicada

1. Subir `VERSIO` en `index.html` (ahora 5.61). Es también la versión de la app de Android.
2. Añadir una entrada **al principio** de `novetats.json`: `id` +1, `v`, `data` con la hora real en UTC
   (`date -u +%Y-%m-%dT%H:%M:%SZ`) y el texto en `ca`, `es`, `en`, `gl`, `eu` (traducido a mano).
   La pantalla «Novetats» solo enseña la última entrada.
3. Subir el nombre de la caché en `sw.js` (`on-esta-vNN`). Si se añade un archivo a la web, ponerlo en `FILES` de `sw.js`
   y en `tools/www.cjs`.
4. Commit como `David <zzDantezz1971@users.noreply.github.com>`, mensajes en catalán («Versió 5.5: …»).
5. Compilar (`android.yml`) y, cuando esté la «release» `v5.XX-N`, copiar su `kasa-parking.apk` a la web:
   repo `kasaapps-web`, `parking/kasa-parking.apk` (la web sirve su propia copia; no se actualiza sola).
   Bajarlo con `curl -L` de `github.com/zzDantezz1971/On-esta/releases/download/<tag>/kasa-parking.apk`
   (`gh release download` no va: usa GraphQL) y comprobar que el tamaño coincide con el de la release.

## Estructura

- `index.html`: toda la app (CSS y JS dentro). Leaflet en `leaflet/`. Mapa OSM con filtro pastel o satélite Esri
  (el mapa no cambia en modo oscuro). Dirección con Nominatim; ruta a pie con OSRM (routing.openstreetmap.de) y
  guiado por voz.
- `i18n.js`: textos en 5 idiomas (orden en la interfaz: català, euskara, galego, castellano, English).
  Todo texto nuevo necesita sus 5 traducciones; en el HTML `data-i`, `data-ip`, `data-ia`; en JS `t('clave', {vars})`.
- `veu.js`: la voz. Web: speechSynthesis (en Chrome no hay gallego ni euskera). App: KasaNative + AhoTTS.
- `cotxe.js`: borrar la posición al conectar el coche (Android Auto / Bluetooth). Solo funciona en la app;
  en la web la opción sale desactivada («Disponible a l'app d'Android»).
  Desde 5.47, al desconectar el Bluetooth del coche la posición se guarda sola, sin preguntar y con la app cerrada:
  `CotxeReceiver` arranca `DesaService` (servicio en primer plano «location»). Desde Android 12 no se puede arrancar desde
  segundo plano, así que se usa una alarma exacta inmediata (`DesaAlarmReceiver`). Hacen falta la ubicación
  «Permitir siempre» (`ACCESS_BACKGROUND_LOCATION`, con aviso previo en la app) y «Alarmas y recordatorios». Si falla,
  sale la notificación «Has aparcat? Toca per desar».
  También hace falta «Dispositivos cercanos» (`BLUETOOTH_CONNECT`): sin él Android no avisa de la conexión. Desde 5.61,
  si falta un permiso, la fila de Ajustes lo dice en naranja y al tocarla lo pide (`estatFons` → `bt`, `notif`).
  **Honor (MagicOS)**: si Batería → Ajustes de inicio está en «Gestionar automáticamente», el Bluetooth no despierta la app
  y no se borra ni se guarda nada. Hay que ponerlo a mano (las tres opciones). Se reinicia al reinstalar la app (5.55
  cambió la firma). Comprobado en el móvil de David el 31-12-2026: funciona.
- Datos en `localStorage` clave `on-esta-v2` (objeto `D`: `marques[]` con `id, nom, tipus, color, mat, pos, hist, nota,
  foto, bt`; `sel`, `mapa`, `tema`, `idioma`, `veu`, `autoEsb`…). Historial máx. 5 posiciones.
- `android/`, `package.json`, `capacitor.config.json`, `.github/workflows/android.yml`: app de Android.
  `cat.onesta.app`. Se compila a mano en GitHub Actions («App Android»). Detalles y pendientes en `ANDROID.md`.
- `tools/icono/`: logo (`dibujo.svg.txt`), `generar.cjs` (iconos web) y `android.cjs` (iconos y arranque de Android).
  Medidas y recetas del icono de las Kasa Apps (para apps nuevas): `docs/ICONA-KASA-APPS.md`.

## Gratis (5.55)

- Desde la 5.55 no hay prueba de 30 días ni pago (se quitaron la pantalla de pago, `@capgo/native-purchases` y la
  lógica de la web). En Java quedan `ProvaPlugin` y `provaAcabada()` sin uso: la web envía `provaFi: 0` al widget.

## Actualizaciones (5.58)

- Al abrir la app (y al volver a ella, máx. 1 vez por hora) se mira `api.github.com/repos/zzDantezz1971/On-esta/releases/latest`.
  Si su versión (`v5.58-50` → 5.58) es mayor que `VERSIO`, sale «Hi ha una versió nova» con «Actualitza»:
  `ActualitzaPlugin` («OnEstaActualitza») descarga el APK y abre el instalador (permiso `REQUEST_INSTALL_PACKAGES`;
  si no está dado, abre la pantalla de Android para darlo). Por eso cada versión nueva hay que compilarla (crea la release).

## Probar

`python3 -m http.server 8765` y Playwright (Chromium headless) con `navigator.geolocation` simulado y las peticiones a
Nominatim/OSRM interceptadas. Los mosaicos del mapa pueden no cargar en el entorno de pruebas (mapa gris).

## Pendiente

- Probar en la app de Play Store: voz en gallego y euskera con AhoTTS, y el borrado al conectar Android Auto.
- Probar la prueba de 30 días: desinstalar y reinstalar no la debe reiniciar (Block Store).
- Play Console: declarar la ubicación en segundo plano (formulario y vídeo de la función) antes de publicar.
- Primera publicación en Google Play (pasos en `ANDROID.md`; falta el secreto `ANDROID_KEYSTORE_PASSWORD`).
