/*
 * Esborrat automàtic de la posició en connectar el mòbil al cotxe (Android Auto o Bluetooth).
 *
 * - Web: no es pot (una pàgina no s'assabenta de res amb l'app tancada) → available = false i
 *   a Configuració l'opció surt desactivada amb «Disponible a l'app de Play Store».
 * - App (Capacitor): complement natiu «OnEstaCotxe» (natiu/android/CotxePlugin.java).
 *   Un receptor declarat al manifest rep la connexió Bluetooth encara que l'app estigui tancada,
 *   desa un esdeveniment i mostra una notificació amb «Desfés». En obrir l'app, aquí es recullen
 *   els esdeveniments i s'aplica el canvi a les dades (localStorage).
 */
window.Cotxe = (() => {
  const CAP = window.Capacitor;
  const native = !!(CAP && CAP.isNativePlatform && CAP.isNativePlatform());
  const P = native ? window.natiu('OnEstaCotxe') : null;
  const ok = !!P;
  return {
    available: ok,
    // dispositius Bluetooth vinculats: [{ mac, nom }]; demana el permís si cal (rebutja amb 'denied')
    async devices() { if (!ok) return []; const r = await P.bondedDevices(); return (r && r.devices) || []; },
    // { enabled, channel, undo, devices:[{ mac, vehicle, hasPos, title, body }] }
    async config(cfg) { if (ok) await P.setConfig(cfg); },
    // esdeveniments pendents: [{ id, type:'clear'|'undo', vehicle, t, ref }]
    async pending() { if (!ok) return []; const r = await P.takeEvents(); return (r && r.events) || []; },
    onEvent(cb) { if (ok) P.addListener('cotxe', cb); },
    // desar sol en baixar del cotxe: { fons: ubicació «Permet sempre», exacte: «Alarmes i recordatoris» }
    async fons() { if (!ok) return null; return await P.estatFons(); },
    async demanaFons() { if (!ok) return null; return await P.demanaFons(); },
    // { bt: «Dispositius propers», notif: notificacions } (també els torna estatFons)
    async demanaBt() { if (!ok) return null; return await P.demanaBt(); },
    async demanaNotif() { if (!ok) return null; return await P.demanaNotif(); },
  };
})();
