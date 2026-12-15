// Copia la web a www/ per a l'app d'Android (Capacitor). Sense el service worker: a l'app no cal.
const fs = require('fs'), path = require('path');
const arrel = path.join(__dirname, '..'), www = path.join(arrel, 'www');
fs.rmSync(www, { recursive:true, force:true });
fs.mkdirSync(www);
const fitxers = ['index.html', 'i18n.js', 'veu.js', 'cotxe.js', 'manifest.json', 'novetats.json',
  'icon-192-v2.png', 'icon-512-v2.png', 'icon-maskable-512-v2.png', 'sc-guardar.png', 'sc-ver.png', 'icon.svg'];
for (const f of fitxers) fs.copyFileSync(path.join(arrel, f), path.join(www, f));
fs.cpSync(path.join(arrel, 'leaflet'), path.join(www, 'leaflet'), { recursive:true });
console.log('www/ preparat');
