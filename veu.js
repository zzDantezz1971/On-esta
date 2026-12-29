/*
 * Veu: instruccions de veu d'On està?, preparada per a la web i per a l'app d'Android.
 *
 * - Web (navegador): fa servir speechSynthesis. El navegador només veu el motor de veu preferit del mòbil i no sap
 *   si una veu està instal·lada de debò; si no hi ha cap veu de l'idioma de l'app, es parla en castellà.
 * - App d'Android (Capacitor, com Kasa Fit): pregunta a TOTS els motors de veu instal·lats (Google, AhoTTS…) si
 *   tenen l'idioma amb una veu descarregada, sense canviar el motor del mòbil. Si el del mòbil no el té i un altre sí
 *   (p. ex. AhoTTS per a gallec o basc), parla amb aquest altre només dins de l'app.
 *   Fa servir el mateix complement natiu que Kasa Fit («KasaNative»: voiceStatus, speakLoud, stopLoud,
 *   openVoiceInstall) i @capacitor-community/text-to-speech. Vegeu ANDROID.md.
 */
(function () {
  const CAP = window.Capacitor;
  const IS_NATIVE = !!(CAP && CAP.isNativePlatform && CAP.isNativePlatform());
  const KN = window.natiu('KasaNative');     // complement propi (Java), el mateix de Kasa Fit
  const TTS = window.natiu('TextToSpeech');  // @capacitor-community/text-to-speech
  const VOICE_CODE = { ca:'ca-ES', es:'es-ES', en:'en-GB', gl:'gl-ES', eu:'eu-ES' };
  const AHO_PKG = 'com.aholab.ahottsandroid';
  const AHO_PLAY = 'https://play.google.com/store/apps/details?id=' + AHO_PKG;

  // Mateixes regles que Kasa Fit (src/services/Voice.ts)
  function engineHas(e) {
    if (e.avail < 0) return false;
    const v = e.voices || [];
    return v.length === 0 || v.some(x => x.installed);
  }
  function chooseEngine(engines, defEngine) {
    const def = engines.find(e => e.engine === defEngine);
    if (def && engineHas(def)) return 'default';
    return engines.find(e => e.engine !== defEngine && engineHas(e)) || (def ? null : 'default');
  }
  // AhoTTS deixa de llegir en arribar a «:»; amb una coma la pausa sona igual
  const speakable = t => String(t).replace(/\s*:(?=\s|$)/g, ',');
  // Codis i noms amb què els motors anomenen cada idioma (alguns, com AhoTTS, fan servir codis de 3 lletres)
  const ALIES = { ca:['ca','cat'], es:['es','spa'], en:['en','eng'], gl:['gl','glg'], eu:['eu','eus','baq'] };
  const NOMS = { ca:/catal/i, es:/espa|spanish|castell/i, en:/english|ingl/i, gl:/galeg|galic|galleg|gallec/i, eu:/euskar|basque|vasco|basc/i };
  const forLang = (voiceLang, l, name) => {
    const v = String(voiceLang || '').replace('_', '-').toLowerCase();
    const codi = v.split('-')[0];
    if (l === 'es') return (v === 'es-es' || v === 'es' || v === 'spa' || v.startsWith('spa-')) || (!v && NOMS.es.test(name || ''));
    return ALIES[l].includes(codi) || NOMS[l].test(name || '');
  };

  const Veu = {
    native: IS_NATIVE,
    ahoPlay: AHO_PLAY,
    /** Idioma de l'app (el que es vol). */
    want: 'ca',
    /** Idioma en què es parla de debò (el de l'app o, si no hi ha veu, castellà). */
    lang: 'ca',
    /** App: motor alternatiu que es fa servir per a l'idioma (p. ex. AhoTTS), o null si es fa servir el del mòbil. */
    engine: null,
    /** App: AhoTTS està instal·lat? */
    ahoInstalled: false,
    /** Es compleix quan ja se sap quines veus hi ha. */
    checked: Promise.resolve(),
    /** Promesa de la comprovació en curs (null si ja ha acabat). */
    mirant: null,
    nativeLang: '',
    webVoices: [],
    voice: null,
    onChange: null,
    /** App: l'última frase { motor, lang, estat } i qui ho vol saber. */
    darrera: null,
    onSay: null,

    get missingOwn() { return this.lang !== this.want; },
    get available() { return IS_NATIVE || 'speechSynthesis' in window; },

    /** Torna a mirar les veus per a l'idioma de l'app (en obrir, en canviar d'idioma i en tornar a l'app). */
    setLang(l, forca) {
      // mentre es mira, es parla en l'idioma de l'app
      if (this.want !== l || forca) { this.lang = l; this.voice = null; this.engine = null; this.nativeLang = VOICE_CODE[l]; }
      this.want = l;
      // app: si ja se sap quin motor té aquest idioma (d'una altra vegada), es fa servir de seguida i es torna a mirar
      // per darrere; així no s'ha d'esperar a preguntar a tots els motors cada vegada
      const sabut = IS_NATIVE && this.sabuts[l];
      if (sabut) { Object.assign(this, sabut); this.prepara(); }
      const c = this.checked = IS_NATIVE ? this.pickNative() : this.pickWeb();
      this.mirant = sabut ? null : c;
      c.then(() => { if (this.mirant === c) this.mirant = null; if (this.onChange) this.onChange(); });
      return this.checked;
    },

    pickWeb() {
      if (!('speechSynthesis' in window)) { this.lang = this.want; return Promise.resolve(); }
      const pick = () => {
        const voices = speechSynthesis.getVoices();
        this.totalVeus = voices.length;
        // veu triada a mà a Configuració per a aquest idioma (p. ex. una d'AhoTTS amb un codi estrany)
        const tria = this.triades[this.want] && voices.find(v => v.voiceURI === this.triades[this.want]);
        const own = tria ? [tria] : voices.filter(v => forLang(v.lang, this.want, v.name));
        const es = voices.filter(v => forLang(v.lang, 'es', v.name));
        // com Kasa Fit: si el navegador encara no ha donat la llista, l'idioma de l'app
        this.lang = own.length || !voices.length ? this.want : es.length ? 'es' : this.want;
        this.webVoices = this.lang === this.want ? own : es;
        this.voice = this.webVoices[0] || null;
        return voices.length > 0;
      };
      // Com Kasa Fit: s'escolta SEMPRE «voiceschanged». Chrome per a Android dona la llista tard i a trossos
      // (i més després de canviar el motor de veu del mòbil); cada vegada es torna a triar.
      if (!this.escoltant) {
        this.escoltant = true;
        const f = () => { pick(); if (this.onChange) this.onChange(); };
        if (speechSynthesis.addEventListener) speechSynthesis.addEventListener('voiceschanged', f);
        else speechSynthesis.onvoiceschanged = f;
      }
      if (pick()) return Promise.resolve();
      return new Promise(res => {
        const f = () => { if (pick()) { res(); } };
        if (speechSynthesis.addEventListener) speechSynthesis.addEventListener('voiceschanged', f, { once:true });
        setTimeout(() => { pick(); res(); }, 3000);
      });
    },

    /** App: el que s'ha trobat per a cada idioma { eu: { engine, nativeLang, lang } }. */
    sabuts: {},
    async pickNative() {
      const l = this.want;
      const r = await this.pickNative1(l);
      // si mentrestant s'ha canviat d'idioma, aquest resultat ja no val (no ha de trepitjar el nou)
      this.sabuts[l] = r;
      if (this.want === l) { Object.assign(this, r); this.prepara(); }
    },

    /** Frases fixes que l'app vol tenir preparades (les posa index.html: () => [text, …], ja en l'idioma de la veu). */
    fixes: null,
    /**
     * App amb un altre motor (AhoTTS per al basc i el gallec): l'engega ja i prepara per darrere les frases que es
     * repeteixen, perquè després sonin a l'instant (com a Kasa Fit). AhoTTS tarda molt a preparar cada frase.
     */
    prepara() {
      if (!IS_NATIVE || !KN || !this.engine) return;
      if (KN.warmVoice) KN.warmVoice({ engine: this.engine.id }).catch(() => {});
      try { if (this.fixes) this.precache(this.fixes()); } catch {}
    },
    /** Prepara aquestes frases per darrere (només app i amb un altre motor). */
    precache(texts) {
      if (!IS_NATIVE || !KN || !KN.precache || !this.engine || !texts) return;
      const items = [...new Set(texts.filter(Boolean).map(speakable))].map(text => ({ text, rate: 1.0 }));
      if (items.length) KN.precache({ engine: this.engine.id, lang: this.nativeLang || 'es-ES', items }).catch(() => {});
    },
    async pickNative1(l) {
      const want = VOICE_CODE[l];
      const st = KN ? await KN.voiceStatus({ lang: want }).catch(() => null) : null;
      if (st && st.engines && st.engines.length) {
        this.ahoInstalled = st.engines.some(e => e.engine === AHO_PKG);
        const def = st.engines.find(e => e.isDefault) || st.engines.find(e => e.engine === st.default);
        const pick = chooseEngine(st.engines, def && def.engine);
        if (pick === 'default') return { engine: null, nativeLang: want, lang: l };
        if (pick) return { engine: { id: pick.engine, label: pick.label }, nativeLang: pick.locale || want, lang: l };
        return { engine: null, nativeLang: 'es-ES', lang: 'es' };
      }
      // sense el complement: com abans, amb la llista d'idiomes del motor del mòbil
      try {
        const { languages } = await TTS.getSupportedLanguages();
        const has = code => languages.some(x => x.replace('_', '-').toLowerCase() === code.toLowerCase());
        const nl = !languages.length || has(want) ? want : 'es-ES';
        return { engine: null, nativeLang: nl, lang: nl === want ? l : 'es' };
      } catch { return { engine: null, nativeLang: want, lang: l }; }
    },

    /** Diu el text (amb queue, el posa a la cua en lloc de tallar el que diu). */
    say(text, queue = true) {
      if (!text) return;
      text = speakable(text);
      // app: mentre encara es mira quin motor té la veu (en obrir l'app), s'espera; si no, la primera frase anava
      // al motor del mòbil, que no té el basc o el gallec, i no se sentia
      if (IS_NATIVE && this.mirant) { const c = this.mirant, g = this.gen; c.then(() => { if (g === this.gen) this.say(text, queue); }); return; }
      if (IS_NATIVE) {
        const lang = this.nativeLang || 'es-ES';
        // dos camins (AhoTTS amb KasaNative, el motor del mòbil amb TextToSpeech): en passar de l'un a l'altre, o si
        // no s'ha de fer cua, es calla l'altre perquè no parlin tots dos a la vegada
        const via = this.engine && KN ? 'kn' : 'tts';
        if (!queue || (this.via && this.via !== via)) {
          if (via === 'kn' && TTS) TTS.stop().catch(() => {});
          if (via === 'tts' && KN) KN.stopLoud().catch(() => {});
        }
        this.via = via;
        // el que ha passat amb l'última frase (es veu a Configuració, sota «Prova la veu», per saber què falla)
        const t0 = Date.now(), d = this.darrera = { motor: via === 'kn' ? this.engine.label : 'TTS', lang, estat: '…' };
        const fi = e => { d.estat = (e ? '✗ ' + (e.message || e) : '✓') + ' ' + ((Date.now() - t0) / 1000).toFixed(1) + ' s'; if (this.onSay) this.onSay(); };
        if (this.onSay) this.onSay();
        if (via === 'kn') { KN.speakLoud({ text, lang, rate: 1.0, queue, engine: this.engine.id, loud: false }).then(() => fi(), fi); return; }
        if (TTS) TTS.speak({ text, lang, rate: 1.0, queueStrategy: queue ? 1 : 0 }).then(() => fi(), fi);
        return;
      }
      if (!('speechSynthesis' in window)) return;
      try {
        if (!queue) speechSynthesis.cancel();
        const u = new SpeechSynthesisUtterance(text);
        u.lang = (this.voice && this.voice.lang) || VOICE_CODE[this.lang];
        if (this.voice) u.voice = this.voice;
        speechSynthesis.speak(u);
      } catch {}
    },

    gen: 0,
    stop() {
      this.gen++;
      if (IS_NATIVE) { if (TTS) TTS.stop().catch(() => {}); if (KN) KN.stopLoud().catch(() => {}); return; }
      try { speechSynthesis.cancel(); } catch {}
    },

    /** Instal·lar AhoTTS o, si ja hi és (app), obrir-lo per descarregar la veu. */
    openAho() {
      if (IS_NATIVE && KN) { KN.openVoiceInstall({ pkg: AHO_PKG }).catch(() => {}); return; }
      window.open(AHO_PLAY, '_blank', 'noopener');
    },
    /** Nom de la veu que es farà servir (per veure-ho a Configuració). */
    get voiceName() {
      if (IS_NATIVE) return this.engine ? this.engine.label : '';
      return this.voice ? this.voice.name + ' (' + this.voice.lang + ')' : '';
    },
    totalVeus: 0,
    /** Veus triades a mà per idioma: { gl: voiceURI, … } */
    triades: {},
    /** Web: totes les veus del navegador (per veure-les i triar-ne una a Configuració). */
    totes() { try { return 'speechSynthesis' in window ? speechSynthesis.getVoices() : []; } catch { return []; } },
    tria(uri) { if (uri) this.triades[this.want] = uri; else delete this.triades[this.want]; return this.setLang(this.want, true); },
    /** Diu un text amb una veu concreta (per escoltar-la abans de triar-la). */
    prova(uri, text) {
      try {
        const vv = this.totes().find(x => x.voiceURI === uri); if (!vv) return;
        speechSynthesis.cancel();
        const u = new SpeechSynthesisUtterance(text); u.voice = vv; u.lang = vv.lang; speechSynthesis.speak(u);
      } catch {}
    },
    /** App: obrir la pantalla del mòbil per instal·lar veus de Google. */
    openGoogleVoices() { if (IS_NATIVE && KN) KN.openVoiceInstall().catch(() => {}); }
  };

  // en tornar a l'app (de Google Play o d'AhoTTS), es torna a mirar
  document.addEventListener('visibilitychange', () => { if (document.visibilityState === 'visible') Veu.setLang(Veu.want); });
  window.Veu = Veu;
})();
