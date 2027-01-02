/* Icones de l'app d'Android (mateix sistema que Kasa Fit), a partir de tools/icono/dibujo.svg.txt.
   Ús: node tools/icono/android.cjs */
const { chromium } = require('playwright');
const fs = require('fs'), path = require('path');
const art = fs.readFileSync(path.join(__dirname, 'dibujo.svg.txt'), 'utf8');
const BG = '<defs><linearGradient id="g" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#1A1A1A"/><stop offset="1" stop-color="#000000"/></linearGradient></defs>';
// k: mida del dibuix (1 = normal); amb = fons quadrat; dib = amb dibuix
const svg = (k, amb = true, dib = true) => `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512">${BG}${amb ? '<rect width="512" height="512" fill="url(#g)"/>' : ''}` +
  (dib ? `<g transform="translate(256 256) scale(${k}) translate(-256 -256)">${art}</g>` : '') + '</svg>';
// mida del dibuix a la icona adaptable (es pot passar com a argument per provar)
const KFG = Number(process.argv[2]) || 0.6667;
const RES = path.join(__dirname, '../../android/app/src/main/res');
const DENS = { ldpi: 36, mdpi: 48, hdpi: 72, xhdpi: 96, xxhdpi: 144, xxxhdpi: 192 };
(async () => {
  const b = await chromium.launch(); const p = await b.newPage();
  const shot = async (file, size, k, shape, transparent = false, dib = true) => {
    const inner = shape === 'rounded' ? size * 0.917 : size;
    const radius = shape === 'circle' ? '50%' : shape === 'rounded' ? `${inner * 0.18}px` : '0';
    const data = 'data:image/svg+xml;base64,' + Buffer.from(svg(k, !transparent, dib)).toString('base64');
    await p.setViewportSize({ width: size, height: size });
    await p.setContent(`<body style="margin:0;background:transparent;display:grid;place-items:center;width:${size}px;height:${size}px">
      <img src="${data}" style="width:${inner}px;height:${inner}px;border-radius:${radius};display:block"></body>`);
    await p.waitForTimeout(50);
    fs.mkdirSync(path.dirname(file), { recursive:true });
    await p.screenshot({ path: file, omitBackground: true });
  };
  for (const [d, px] of Object.entries(DENS)) {
    await shot(`${RES}/mipmap-${d}/ic_launcher.png`, px, 0.94, 'rounded');
    await shot(`${RES}/mipmap-${d}/ic_launcher_round.png`, px, 0.94, 'circle');
    // icona adaptable: amb 0,6667 el dibuix ocupa just la part que es veu (72 dels 108 dp), sense talls
    // capes de la icona adaptable: 108 dp (px × 108/48), com a Kasa Fit; amb 48 dp el mòbil la pintava petita
    const fg = Math.round(px * 108 / 48);
    await shot(`${RES}/mipmap-${d}/ic_launcher_foreground.png`, fg, KFG, 'square', true);
    await shot(`${RES}/mipmap-${d}/ic_launcher_background.png`, fg, 1, 'square', false, false);
  }
  // pantalla d'arrencada: fons fosc amb el dibuix al mig (totes les mides que porta Capacitor)
  const dib = 'data:image/svg+xml;base64,' + Buffer.from(svg(0.85, false)).toString('base64');
  for (const dir of fs.readdirSync(RES).filter(d => d.startsWith('drawable'))) {
    const f = path.join(RES, dir, 'splash.png');
    if (!fs.existsSync(f)) continue;
    const buf = fs.readFileSync(f), w = buf.readUInt32BE(16), h = buf.readUInt32BE(20), m = Math.round(Math.min(w, h) * 0.42);
    await p.setViewportSize({ width:w, height:h });
    await p.setContent(`<body style="margin:0;background:#0d0d0d;display:grid;place-items:center;width:${w}px;height:${h}px"><img src="${dib}" style="width:${m}px;height:${m}px"></body>`);
    await p.waitForTimeout(30);
    await p.screenshot({ path:f });
  }
  await b.close(); console.log('Icones d\'Android generades');
})();
