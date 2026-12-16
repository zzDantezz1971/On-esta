const { chromium } = require('playwright');
const fs = require('fs');
const art = fs.readFileSync(__dirname + '/dibujo.svg.txt', 'utf8');
const BG = '<defs><linearGradient id="g" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#1A1A1A"/><stop offset="1" stop-color="#000000"/></linearGradient></defs>';
// k: mida del dibuix; dy: el puja (negatiu) perquè les ratlles no quedin tallades
const svg = (k, dy = 0) => `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512">${BG}<rect width="512" height="512" fill="url(#g)"/><g transform="translate(256 ${256 + dy}) scale(${k}) translate(-256 -256)">${art}</g></svg>`;
const out = __dirname + '/../..';
(async () => {
  fs.writeFileSync(out + '/icon.svg', svg(1));
  const b = await chromium.launch(); const p = await b.newPage();
  const shot = async (file, size, k, dy = 0) => {
    const data = 'data:image/svg+xml;base64,' + Buffer.from(svg(k, dy)).toString('base64');
    await p.setViewportSize({ width: size, height: size });
    await p.setContent(`<body style="margin:0"><img src="${data}" style="width:${size}px;height:${size}px;display:block"></body>`);
    await p.waitForTimeout(80); await p.screenshot({ path: file });
  };
  await shot(out + '/icon-512-v2.png', 512, 1.16, -10);
  await shot(out + '/icon-192-v2.png', 192, 1.16, -10);
  await shot(out + '/icon-maskable-512-v2.png', 512, 1.0);
  await b.close();
})();
