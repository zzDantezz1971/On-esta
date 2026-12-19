# Icona de les Kasa Apps — mides i receptes

Guia per fer la icona (i el widget) de qualsevol app nova de la família Kasa (Kasa Fit, Kasa Inversió, On està?…)
amb el mateix estil. Referència: On està? (`tools/icono/dibujo.svg.txt`) i Kasa Fit (repo `Ejercicios-en-casa`). N'hi ha còpies a Kasa Fit i
Kasa Inversió (`docs/ICONA-KASA-APPS.md`): si es canvia, canviar-los tots.

## Estil

- Fons negre amb degradat, dibuix daurat i el nom en blanc. Sobri i professional.
- A sota de tot, les **4 ratlles de colors** de Kasa (David les vol: a la 5.40 es van treure i es van tornar a posar).
- Estructura: **teulada** (forma de casa) a dalt, **símbol de l'app** al mig (lletra o pictograma), **nom** a sota, ratlles.

## Mides (SVG de 512 × 512)

| Element | Valor |
|---|---|
| Llenç | `viewBox="0 0 512 512"` |
| Fons | `<rect width="512" height="512">` amb degradat lineal diagonal (x1 0, y1 0 → x2 1, y2 1): `#1A1A1A` → `#000000` |
| Daurat («oro») | degradat diagonal: `#FFE08A` (0) · `#E9B949` (0,5) · `#B8862B` (1) |
| Tot el dibuix | dins de `<g transform="translate(0 -14)">` (el puja una mica perquè les ratlles no quedin tallades) |
| Teulada | `<path d="M104 196 L256 78 L408 196">`, sense farciment, traç daurat de **30**, extrems i unió arrodonits |
| Símbol (On està?: «K», abans «P») | text centrat a x 256, **y 318**, Barlow Condensed **800**, mida **205**, daurat |
| Nom (On està?: «Parking») | text centrat a x 256, **y 432**, Barlow Condensed **800**, mida **98**, `letter-spacing 1`, blanc `#FFFFFF` |
| Ratlles | `<g transform="translate(0 458)">`: 4 rectangles de **46 × 12**, `rx 6`, a x **153, 206, 259, 312** i y **0, −1, 0, −1** |
| Colors de les ratlles | `#FF7A33` (taronja) · `#3D6BFF` (blau) · `#F0457A` (rosa) · `#22C7B8` (turquesa) |
| Lletra | Barlow Condensed 800 incrustada en woff2 (base64) amb `@font-face{font-family:BC}` dins el `<defs>`: no depèn del sistema |

Per a una app nova: copiar `dibujo.svg.txt` i canviar només el **símbol** (p. ex. «K», un pictograma daurat de traç 30
centrat a l'alçada de la «K») i el **nom**. Si el nom és més llarg que «Parking», reduir la mida (98) fins que hi càpiga
amb marge (amplada ≤ ~330).

## Generar les icones (scripts d'On està?, `tools/icono/`, amb Playwright)

- `generar.cjs` (web): `icon.svg`; `icon-512-v2.png` i `icon-192-v2.png` amb el dibuix a escala **1,2**;
  `icon-maskable-512-v2.png` a escala **1,0**.
- `android.cjs` (Android, igual que Kasa Fit), per a cada densitat (mdpi 48 px … xxxhdpi 192 px):
  - `ic_launcher.png`: escala **1,08**, quadrat arrodonit (91,7 % de la mida, radi 18 %).
  - `ic_launcher_round.png`: escala **0,88**, cercle.
  - Icona adaptable: capes de **108 dp** (px × 108/48). Primer pla: el dibuix sol, transparent, escala **0,86**
    (si és més petit, el mòbil la pinta petita). Fons: només el degradat negre.
  - `splash.png`: fons fosc amb el dibuix al mig.

## Widget que fa d'icona (On està? 5.39+)

Es dibuixa en un bitmap (`WidgetOnEsta.peca()`), perquè amb vistes el llançador d'Honor no el deixava igual.
Proporcions en % del costat:

- Peça quadrada = **75 %** de l'amplada de la cel·la (així fa com les altres icones), a dalt i centrada.
- Fons: degradat `#1A1A1A` → `#000000`, cantonades de radi **24 %**. Sense vora.
- Teulada: de (9, 31) a (50, 5) a (91, 31), traç **6,5**, daurat.
- Símbol daurat: **47 %** de costat, a partir de y **26 %**, centrat.
- Nom (del vehicle) en blanc, negreta estreta (`sans-serif-condensed`), centrat a y **86 %**, mida fins a **26 %**,
  amplada màxima **90 %** (es redueix i, si cal, es retalla amb «…»).
- A sota de la peça, com el nom d'una icona, l'acció en text blanc de 12 sp amb ombra.
