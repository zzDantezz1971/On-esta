# On està? — notas para el desarrollo

App para guardar dónde has dejado el coche (o la moto, la bici…) y volver a él a pie.
Web (PWA) en GitHub Pages: https://zzdantezz1971.github.io/On-esta/ · app de Android con Capacitor (ver `ANDROID.md`).
Es de la familia «Kasa» de David, como Kasa Fit (repo `zzDantezz1971/Ejercicios-en-casa`), del que se copian ideas y código nativo.

## Cómo trabajar con David

- Habla en **castellano**. Usa el móvil Android (Honor, Chrome) y prueba con capturas de pantalla.
- **Cambios visuales: enseñar antes de subir.** Hacer una captura/maqueta (Playwright) y esperar el «adelante».
  Cambios pequeños y claros que pide directamente: hacerlos y subirlos.
- Le gusta un aspecto sobrio y profesional. Ha rechazado: azules tipo «Windows 95», índigo, opciones de color de acento,
  botones con borde llamativo, cambios exagerados («no te pases»).
- Al terminar: resumen corto y recordar «⚙ → Actualitza l'app» para ver la versión nueva.

## Cada versión publicada

1. Subir `VERSIO` en `index.html` (ahora 5.23). Es también la versión de la app de Android.
2. Añadir una entrada **al principio** de `novetats.json`: `id` +1, `v`, `data` con la hora real en UTC
   (`date -u +%Y-%m-%dT%H:%M:%SZ`) y el texto en `ca`, `es`, `en`, `gl`, `eu` (traducido a mano).
   La pantalla «Novetats» solo enseña la última entrada.
3. Subir el nombre de la caché en `sw.js` (`on-esta-vNN`). Si se añade un archivo a la web, ponerlo en `FILES` de `sw.js`
   y en `tools/www.cjs`.
4. Commit como `David <zzDantezz1971@users.noreply.github.com>`, mensajes en catalán («Versió 5.5: …»).

## Estructura

- `index.html`: toda la app (CSS y JS dentro). Leaflet en `leaflet/`. Mapa OSM con filtro pastel o satélite Esri
  (el mapa no cambia en modo oscuro). Dirección con Nominatim; ruta a pie con OSRM (routing.openstreetmap.de) y
  guiado por voz.
- `i18n.js`: textos en 5 idiomas (orden en la interfaz: català, euskara, galego, castellano, English).
  Todo texto nuevo necesita sus 5 traducciones; en el HTML `data-i`, `data-ip`, `data-ia`; en JS `t('clave', {vars})`.
- `veu.js`: la voz. Web: speechSynthesis (en Chrome no hay gallego ni euskera). App: KasaNative + AhoTTS.
- `cotxe.js`: borrar la posición al conectar el coche (Android Auto / Bluetooth). Solo funciona en la app;
  en la web la opción sale desactivada («Disponible a l'app de Play Store»).
- Datos en `localStorage` clave `on-esta-v2` (objeto `D`: `marques[]` con `id, nom, tipus, color, mat, pos, hist, nota,
  foto, bt`; `sel`, `mapa`, `tema`, `idioma`, `veu`, `autoEsb`…). Historial máx. 5 posiciones.
- `android/`, `package.json`, `capacitor.config.json`, `.github/workflows/android.yml`: app de Android.
  `cat.onesta.app`. Se compila a mano en GitHub Actions («App Android»). Detalles y pendientes en `ANDROID.md`.
- `tools/icono/`: logo (`dibujo.svg.txt`), `generar.cjs` (iconos web) y `android.cjs` (iconos y arranque de Android).

## Probar

`python3 -m http.server 8765` y Playwright (Chromium headless) con `navigator.geolocation` simulado y las peticiones a
Nominatim/OSRM interceptadas. Los mosaicos del mapa pueden no cargar en el entorno de pruebas (mapa gris).

## Pendiente

- Probar en la app de Play Store: voz en gallego y euskera con AhoTTS, y el borrado al conectar Android Auto.
- Primera publicación en Google Play (pasos en `ANDROID.md`; falta el secreto `ANDROID_KEYSTORE_PASSWORD`).
