# Icona de les Kasa Apps — mides i receptes

Guia per fer la icona (i el widget) de qualsevol app nova de la família Kasa (Kasa Fit, Kasa Inversió, On està?…)
amb el mateix estil. Referència: On està? (`tools/icono/dibujo.svg.txt`) i Kasa Fit (repo `Ejercicios-en-casa`). N'hi ha còpies a Kasa Fit i
Kasa Inversió (`docs/ICONA-KASA-APPS.md`): si es canvia, canviar-los tots.

## Estil

- Fons negre amb degradat, dibuix daurat i el nom en blanc. Sobri i professional.
- A sota de tot, les **4 ratlles de colors** de Kasa (David les vol: a la 5.40 es van treure i es van tornar a posar).
- Estructura (des del 2-1-2027, igual a totes): **teulada** sencera a dalt, **K** daurada, **símbol o nom en blanc** a sota i les ratlles.
  Kasa Fit: peses. Kasa Parking: cotxe. Kasa Inversió: fletxa que puja. Kasa Apps, Gestió i Marc: el nom.
- Teulada, K i símbol de la **mateixa mida a totes les apps**, i res tallat (petició d'en David).

## Mides (SVG de 512 × 512; els 512 són la part que es veu de la icona al mòbil)

| Element | Valor |
|---|---|
| Fons | degradat lineal diagonal `#1A1A1A` → `#000000` (o llis `#0E0E0E` a la capa de fons) |
| Daurat («oro») | degradat diagonal: `#FFE08A` (0) · `#E9B949` (0,5) · `#B8862B` (1) |
| Teulada | `<path d="M60 176 L256 42 L452 176">`, traç daurat de **36**, extrems i unió arrodonits |
| K | centrada a x 256, **y 318**, Barlow Condensed **800**, mida **262**, daurada |
| Símbol | blanc `#FFFFFF`, dins de x 112–400, y 336–462 |
| Nom (si no hi ha símbol) | centrat, **y 436**, Barlow Condensed **800**, mida **140**, blanc, traç 2,5 |
| Ratlles | 4 rectangles de **50 × 14**, `rx 7`, a x **145, 202, 259, 316** i y **467, 466, 467, 466** |
| Colors de les ratlles | Apps, Fit i Parking: `#FF7A33` · `#3D6BFF` · `#F0457A` · `#22C7B8`. Inversió, Gestió i Marc: `#22C7B8` · `#3D6BFF` · `#E9B949` · `#F0457A` |
| Lletra | Barlow Condensed 800 incrustada en woff2 (base64) dins el `<defs>`: no depèn del sistema |

Per a una app nova: copiar `tools/icono/dibujo.svg.txt` i canviar només el **símbol** o el **nom**.

## Escales (el dibuix, centrat)

- Icona adaptable d'Android (capa de **108 dp**): **0,6667**. Android n'ensenya els 72 dp del mig: així es veu sencera i gran.
- Web, fitxa de Google Play i iPhone (quadrada): **0,88**. «Maskable» de la web: **0,857** (al mòbil queda igual que les altres).
- `ic_launcher.png` i `ic_launcher_round.png` (mòbils sense icona adaptable): **0,94**.
- Scripts amb Playwright a `tools/icono/` de cada app.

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
