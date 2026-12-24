(() => {
  'use strict';

  // Mobile navigation toggle
  const navToggle = document.getElementById('nav-toggle');
  const navLinks = document.getElementById('nav-links');
  if (navToggle && navLinks) {
    navToggle.addEventListener('click', () => {
      const open = navLinks.classList.toggle('open');
      navToggle.setAttribute('aria-expanded', String(open));
    });
    navLinks.querySelectorAll('a').forEach((link) => {
      link.addEventListener('click', () => {
        navLinks.classList.remove('open');
        navToggle.setAttribute('aria-expanded', 'false');
      });
    });
  }

  // Smooth scroll reveal
  const reveals = document.querySelectorAll('.reveal');
  if ('IntersectionObserver' in window) {
    const observer = new IntersectionObserver(
      (entries) => {
        entries.forEach((entry) => {
          if (entry.isIntersecting) {
            entry.target.classList.add('is-visible');
            observer.unobserve(entry.target);
          }
        });
      },
      { threshold: 0.12 }
    );
    reveals.forEach((el) => observer.observe(el));
  } else {
    reveals.forEach((el) => el.classList.add('is-visible'));
  }

  // Interactive Sky & Clouds Enhancer demo
  const skyMoods = {
    off: {
      label: 'Off · Original',
      filter: 'none',
      gradient: 'none',
      baseOpacity: 0,
    },
    day: {
      label: 'Day Sky · Polarizer Blue',
      filter: 'contrast(1.06) saturate(1.12)',
      gradient: 'linear-gradient(180deg, rgba(22, 98, 214, 0.58) 0%, rgba(92, 168, 245, 0.36) 52%, rgba(210, 236, 255, 0.12) 100%)',
      baseOpacity: 0.85,
    },
    drama: {
      label: 'Drama · Storm Clouds',
      filter: 'contrast(1.16) brightness(0.95) saturate(0.92)',
      gradient: 'linear-gradient(180deg, rgba(20, 32, 54, 0.72) 0%, rgba(62, 82, 108, 0.48) 54%, rgba(168, 184, 206, 0.16) 100%)',
      baseOpacity: 0.88,
    },
    sunset: {
      label: 'Sunset · Golden Horizon',
      filter: 'contrast(1.08) saturate(1.18)',
      gradient: 'linear-gradient(180deg, rgba(96, 52, 118, 0.58) 0%, rgba(214, 96, 104, 0.52) 48%, rgba(255, 160, 62, 0.72) 86%, rgba(255, 202, 106, 0.25) 100%)',
      baseOpacity: 0.90,
    },
    sunrise: {
      label: 'Sunrise · Pastel Dawn',
      filter: 'brightness(1.04) saturate(1.08)',
      gradient: 'linear-gradient(180deg, rgba(112, 152, 230, 0.46) 0%, rgba(232, 164, 178, 0.48) 54%, rgba(255, 206, 158, 0.62) 100%)',
      baseOpacity: 0.82,
    },
    evening: {
      label: 'Evening · Blue Hour',
      filter: 'brightness(0.90) contrast(1.10) saturate(1.14)',
      gradient: 'linear-gradient(180deg, rgba(16, 30, 96, 0.78) 0%, rgba(56, 62, 138, 0.58) 58%, rgba(110, 92, 168, 0.34) 100%)',
      baseOpacity: 0.90,
    },
  };

  let activeSkyMood = 'off';
  let showSkyHorizonLine = true;
  const skyImg = document.getElementById('sky-demo-img');
  const skyOverlay = document.getElementById('sky-grade-overlay');
  const skyBadge = document.getElementById('sky-badge-text');
  const skyStrength = document.getElementById('sky-strength-slider');
  const skyStrengthVal = document.getElementById('sky-strength-val');
  const skyHorizon = document.getElementById('sky-horizon-slider');
  const skyHorizonVal = document.getElementById('sky-horizon-val');
  const skyHorizonLine = document.getElementById('sky-horizon-line');
  const skyHorizonToggle = document.getElementById('sky-horizon-toggle');

  const tr = (en, pl) => (window.PhotoEnhancerI18n ? window.PhotoEnhancerI18n.t(en, pl) : en);

  const skyMoodLabelsPl = {
    off: 'Wył. · Oryginał',
    day: 'Dzień · Błękit polaryzacyjny',
    drama: 'Dramat · Burzowe chmury',
    sunset: 'Zachód · Złoty horyzont',
    sunrise: 'Wschód · Pastelowy świt',
    evening: 'Wieczór · Niebieska godzina',
  };

  const updateSkyDemo = () => {
    const cfg = skyMoods[activeSkyMood] || skyMoods.off;
    const strPct = skyStrength ? Number(skyStrength.value) : 68;
    const hrzPct = skyHorizon ? Number(skyHorizon.value) : 66;
    const moodLabel = tr(cfg.label, skyMoodLabelsPl[activeSkyMood] || cfg.label);

    if (skyStrengthVal) skyStrengthVal.textContent = `${strPct}%`;
    if (skyHorizonVal) skyHorizonVal.textContent = `${hrzPct}%`;
    if (skyBadge) skyBadge.textContent = `${tr('Sky', 'Niebo')}: ${moodLabel}`;

    if (skyImg) {
      skyImg.style.filter = activeSkyMood === 'off' ? 'none' : cfg.filter;
    }
    if (skyOverlay) {
      skyOverlay.style.background = cfg.gradient;
      skyOverlay.style.opacity = activeSkyMood === 'off' ? '0' : String((cfg.baseOpacity * strPct) / 100);
      const maskStop = Math.max(8, hrzPct - 18);
      const maskMid = Math.max(maskStop + 4, hrzPct - 4);
      const maskEnd = Math.min(100, hrzPct + 5);
      const maskCss = `linear-gradient(to bottom, #000 0%, #000 ${maskStop}%, rgba(0,0,0,0.42) ${maskMid}%, transparent ${maskEnd}%)`;
      skyOverlay.style.webkitMaskImage = maskCss;
      skyOverlay.style.maskImage = maskCss;
    }
    if (skyHorizonLine) {
      skyHorizonLine.style.top = `${hrzPct}%`;
      const span = skyHorizonLine.querySelector('span');
      if (span) span.textContent = `${tr('Horizon', 'Horyzont')} ${hrzPct}%`;
      skyHorizonLine.classList.toggle('show', showSkyHorizonLine && activeSkyMood !== 'off');
    }
    if (skyHorizonToggle) {
      skyHorizonToggle.classList.toggle('active', showSkyHorizonLine);
      skyHorizonToggle.setAttribute('aria-pressed', String(showSkyHorizonLine));
      skyHorizonToggle.textContent = showSkyHorizonLine
        ? tr('Horizon line: On', 'Linia horyzontu: Wł.')
        : tr('Horizon line: Off', 'Linia horyzontu: Wył.');
    }

    document.querySelectorAll('[data-sky-mood]').forEach((btn) => {
      btn.classList.toggle('active', btn.getAttribute('data-sky-mood') === activeSkyMood);
    });
  };

  document.querySelectorAll('[data-sky-mood]').forEach((btn) => {
    btn.addEventListener('click', () => {
      activeSkyMood = btn.getAttribute('data-sky-mood') || 'off';
      updateSkyDemo();
    });
  });

  if (skyStrength) {
    skyStrength.addEventListener('input', () => updateSkyDemo());
  }
  if (skyHorizon) {
    skyHorizon.addEventListener('input', () => updateSkyDemo());
  }
  if (skyHorizonToggle) {
    skyHorizonToggle.addEventListener('click', () => {
      showSkyHorizonLine = !showSkyHorizonLine;
      updateSkyDemo();
    });
  }
  updateSkyDemo();

  // Editing Examples Showcase data (safe DOM updates via textContent)
  const examples = {
    portrait: {
      src: 'assets/images/edit-portrait.jpg',
      altBefore: 'Cafe portrait before editing',
      altAfter: 'Cafe portrait after editing',
      beforeCls: 'look-before-portrait',
      afterCls: 'look-after-portrait',
      halation: false,
      title: 'Window-Light Portrait',
      badge: 'Neural AI · Portrait',
      desc: 'Balanced skin tone, natural eye sparkle, and soft warmth without plastic smoothing — guided by ML Kit face contours and frequency separation.',
      sliders: [
        { name: 'Temperature', pct: 68, val: '+14' },
        { name: 'Tint (G↔M)', pct: 58, val: '+6' },
        { name: 'Shadows', pct: 74, val: '+28' },
        { name: 'Clarity', pct: 62, val: '+18' },
        { name: 'Halation Glow', pct: 26, val: '+22' }
      ],
      steps: [
        'Tap the white balance eyedropper on a neutral wall or ceramic cup.',
        'Switch Scene to Portrait, run Neural AI, and lift Shadows (+28).',
        'Dial in Skin Smoothing, Eye Brighten, Temp (+14), and Tint (+6).'
      ],
      caption: 'Window Light ’26',
      bgSrc: 'assets/images/bg-marble.jpg',
      bgLabel: 'Carrara Marble',
      tpl: 'polaroid',
      tplLabel: 'Polaroid'
    },
    landscape: {
      src: 'assets/images/edit-landscape.jpg',
      altBefore: 'Alpine lake before editing',
      altAfter: 'Alpine lake after editing',
      beforeCls: 'look-before-landscape',
      afterCls: 'look-after-landscape',
      halation: false,
      title: 'Alpine Lake — Golden Hour',
      badge: 'Sky Sunset · Zero-DCE HDR',
      desc: 'Clean cloud highlights and deep pine shadow detail lifted by Zero-DCE HDR, golden sunset sky anchored to the mountain ridge, and a leveled horizon.',
      sliders: [
        { name: 'Sky (Sunset)', pct: 68, val: '68%' },
        { name: 'Clouds', pct: 60, val: '60%' },
        { name: 'Horizon (Hrz)', pct: 66, val: '66%' },
        { name: 'Highlights', pct: 26, val: '-32' },
        { name: 'Shadows', pct: 82, val: '+36' }
      ],
      steps: [
        'Open Fine-Tune → Detail → Sky and select Sunset (Horizon defaults to 66%).',
        'Run Neural AI (Zero-DCE HDR) and pull Highlights (-32) for cloud texture.',
        'Level the lake shore with Horizon Straighten (±25° auto-fill zoom).'
      ],
      caption: 'Alpine Dawn',
      bgSrc: 'assets/images/bg-travel-map.jpg',
      bgLabel: 'Travel Map',
      tpl: 'exif',
      tplLabel: 'EXIF Card'
    },
    night: {
      src: 'assets/images/edit-night.jpg',
      altBefore: 'Rainy night street before editing',
      altAfter: 'Rainy night street after editing',
      beforeCls: 'look-before-night',
      afterCls: 'look-after-night',
      halation: true,
      title: 'Rainy Night Street',
      badge: 'Night Scene · Halation 35 mm',
      desc: 'Filmic analog halation bloom around streetlights and neon reflections, clean deep shadows via Real-ESRGAN denoising, and organic grain.',
      sliders: [
        { name: 'Halation Glow', pct: 84, val: '+58' },
        { name: 'Film Grain', pct: 66, val: '+34' },
        { name: 'Shadows', pct: 64, val: '+20' },
        { name: 'Vignette', pct: 58, val: '+26' },
        { name: 'Temperature', pct: 40, val: '-8' }
      ],
      steps: [
        'Choose Scene → Night and run Neural AI to clean dark cobblestone noise.',
        'Raise Halation Glow (+58) for soft neon bloom around streetlamps.',
        'Add Film Grain (+34) and subtle Vignette (+26) for Night Neon 800 vibe.'
      ],
      caption: 'Rain After Midnight',
      bgSrc: 'assets/images/bg-asphalt.jpg',
      bgLabel: 'Dark Asphalt',
      tpl: 'film',
      tplLabel: '35 mm Film'
    },
    vintage: {
      src: 'assets/images/sample-photo.jpg',
      altBefore: 'Analog sample frame before editing',
      altAfter: 'Analog sample frame after editing',
      beforeCls: 'look-before-vintage',
      afterCls: 'look-after-vintage',
      halation: true,
      title: 'Sun-Washed ’78 Film Stock',
      badge: 'Tone Curve · Warm Film',
      desc: 'Soft golden tones, gently lifted blacks via RGB Tone Curve, subtle halation, and fine grain ready for a Vintage ’78 print frame.',
      sliders: [
        { name: 'Tone Curve', pct: 62, val: 'Faded S' },
        { name: 'Temperature', pct: 76, val: '+22' },
        { name: 'Film Grain', pct: 54, val: '+20' },
        { name: 'Vignette', pct: 52, val: '+18' },
        { name: 'Halation Glow', pct: 44, val: '+19' }
      ],
      steps: [
        'Apply Warm Film from Looks drawer and tweak opacity to taste.',
        'Lift the black point slightly inside the full-screen RGB Tone Curve editor.',
        'Send to Frame Studio, pick Vintage ’78, and drag on a Washi or Seal sticker.'
      ],
      caption: 'Golden Afternoon ’78',
      bgSrc: 'assets/images/bg-vintage-paper.jpg',
      bgLabel: 'Old Paper',
      tpl: 'vintage',
      tplLabel: 'Vintage ’78'
    }
  };

  let currentExampleKey = 'portrait';

  const compareRange = document.getElementById('compare-range');
  const afterWrap = document.getElementById('compare-after-wrap');
  const compareDivider = document.getElementById('compare-divider');
  const compareHandle = document.getElementById('compare-handle');
  const compareBeforeImg = document.getElementById('compare-before-img');
  const compareAfterImg = document.getElementById('compare-after-img');
  const compareHalation = document.getElementById('compare-halation');
  const recipeTitle = document.getElementById('recipe-title');
  const recipeBadge = document.getElementById('recipe-badge');
  const recipeDesc = document.getElementById('recipe-desc');
  const recipeSliders = document.getElementById('recipe-sliders');
  const recipeSteps = document.getElementById('recipe-steps');
  const tryInStudioBtn = document.getElementById('try-in-studio-btn');

  const updateCompare = (value) => {
    const pct = Math.max(0, Math.min(100, Number(value)));
    if (afterWrap) afterWrap.style.clipPath = `inset(0 0 0 ${pct}%)`;
    if (compareDivider) compareDivider.style.left = `${pct}%`;
    if (compareHandle) compareHandle.style.left = `${pct}%`;
  };

  if (compareRange) {
    compareRange.addEventListener('input', (e) => updateCompare(e.target.value));
    updateCompare(compareRange.value);
  }

  const examplesPl = {
    portrait: {
      title: 'Portret w świetle okna',
      badge: 'Neural AI · Portret',
      desc: 'Naturalny odcień skóry, błysk w oku i delikatne ciepło bez efektu plastiku — prowadzone przez kontury twarzy ML Kit.',
      sliders: ['Temperatura', 'Odcień (Z↔M)', 'Cienie', 'Przejrzystość', 'Poświata halacji'],
      steps: [
        'Stuknij pipetę balansu bieli w neutralną ścianę lub filiżankę.',
        'Ustaw scenę Portret, uruchom Neural AI i podnieś Cienie (+28).',
        'Dobierz Wygładzanie skóry, Rozjaśnienie oczu, Temp. (+14) i Odcień (+6).',
      ],
    },
    landscape: {
      title: 'Górskie jezioro — złota godzina',
      badge: 'Niebo Zachód · Zero-DCE HDR',
      desc: 'Czyste światła w chmurach i detale w cieniach sosen odzyskane przez Zero-DCE HDR, złote niebo przy grani oraz prosty horyzont.',
      sliders: ['Niebo (Zachód)', 'Chmury', 'Horyzont (Hory.)', 'Jasne partie', 'Cienie'],
      steps: [
        'Otwórz Edycja → Detale → Niebo i wybierz Zachód (horyzont domyślnie 66%).',
        'Uruchom Neural AI (Zero-DCE HDR) i ściągnij Jasne partie (-32).',
        'Wyrównaj taflę jeziora narzędziem Prostowanie (±25°).',
      ],
    },
    night: {
      title: 'Deszczowa ulica nocą',
      badge: 'Scena Noc · Halacja 35 mm',
      desc: 'Filmowa poświata halacji wokół latarni i neonów, czyste głębokie cienie dzięki odszumianiu Real-ESRGAN oraz organiczne ziarno.',
      sliders: ['Poświata halacji', 'Ziarno filmowe', 'Cienie', 'Winieta', 'Temperatura'],
      steps: [
        'Wybierz scenę Noc i uruchom Neural AI, aby wyczyścić szum z bruku.',
        'Podnieś Poświatę halacji (+58) dla miękkiej łuny przy lampach.',
        'Dodaj Ziarno (+34) i subtelną Winietę (+26) w klimacie Night Neon 800.',
      ],
    },
    vintage: {
      title: 'Klasyczna klisza ’78',
      badge: 'Krzywa tonalna · Ciepły film',
      desc: 'Miękkie złote tony, lekko uniesione czernie na krzywej tonalnej RGB, subtelna halacja i drobne ziarno do ramki Vintage ’78.',
      sliders: ['Krzywa tonalna', 'Temperatura', 'Ziarno filmowe', 'Winieta', 'Poświata halacji'],
      steps: [
        'Zastosuj filtr Ciepły film w zakładce Filtry i dopasuj intensywność.',
        'Unieś delikatnie punkt czerni w edytorze Krzywej tonalnej RGB.',
        'Prześlij do Studia ramek, wybierz Vintage ’78 i dodaj taśmę lub pieczęć.',
      ],
    },
  };

  const renderRecipe = (key) => {
    const ex = examples[key];
    if (!ex) return;
    const isPl = window.PhotoEnhancerI18n && window.PhotoEnhancerI18n.getLang() === 'pl';
    const plEx = isPl ? examplesPl[key] : null;
    currentExampleKey = key;

    document.querySelectorAll('[data-example]').forEach((btn) => {
      btn.classList.toggle('active', btn.getAttribute('data-example') === key);
    });

    if (compareBeforeImg) {
      compareBeforeImg.src = ex.src;
      compareBeforeImg.alt = ex.altBefore;
      compareBeforeImg.className = `compare-img ${ex.beforeCls}`;
    }
    if (compareAfterImg) {
      compareAfterImg.src = ex.src;
      compareAfterImg.alt = ex.altAfter;
      compareAfterImg.className = `compare-img ${ex.afterCls}`;
    }
    if (compareHalation) {
      compareHalation.classList.toggle('on', Boolean(ex.halation));
    }
    if (recipeTitle) recipeTitle.textContent = plEx ? plEx.title : ex.title;
    if (recipeBadge) recipeBadge.textContent = plEx ? plEx.badge : ex.badge;
    if (recipeDesc) recipeDesc.textContent = plEx ? plEx.desc : ex.desc;

    if (recipeSliders) {
      recipeSliders.replaceChildren();
      ex.sliders.forEach((s, idx) => {
        const row = document.createElement('div');
        row.className = 'slider-row';

        const name = document.createElement('span');
        name.className = 'slider-row-name';
        name.textContent = plEx && plEx.sliders[idx] ? plEx.sliders[idx] : s.name;

        const track = document.createElement('div');
        track.className = 'slider-track';

        const fill = document.createElement('div');
        fill.className = 'slider-fill';
        fill.style.width = `${s.pct}%`;
        track.appendChild(fill);

        const val = document.createElement('span');
        val.className = 'slider-row-val';
        val.textContent = s.val;

        row.append(name, track, val);
        recipeSliders.appendChild(row);
      });
    }

    if (recipeSteps) {
      recipeSteps.replaceChildren();
      const stepsList = plEx ? plEx.steps : ex.steps;
      stepsList.forEach((stepText, idx) => {
        const li = document.createElement('li');
        const num = document.createElement('span');
        num.className = 'step-num';
        num.textContent = String(idx + 1);
        const text = document.createElement('span');
        text.textContent = stepText;
        li.append(num, text);
        recipeSteps.appendChild(li);
      });
    }

    if (compareRange) {
      compareRange.value = '50';
      updateCompare(50);
    }
  };

  document.querySelectorAll('[data-example]').forEach((btn) => {
    btn.addEventListener('click', () => renderRecipe(btn.getAttribute('data-example')));
  });

  renderRecipe('portrait');

  window.addEventListener('pe-lang-change', () => {
    updateSkyDemo();
    renderRecipe(currentExampleKey);
  });

  // Interactive Creative Frame Studio playground
  const stageBg = document.getElementById('stage-bg-img');
  const frameCard = document.getElementById('studio-frame-card');
  const framePhoto = document.getElementById('studio-frame-photo');
  const frameCaption = document.getElementById('studio-frame-caption');
  const captionInput = document.getElementById('studio-caption-input');
  const activeBgName = document.getElementById('active-bg-name');
  const activeFontName = document.getElementById('active-font-name');
  const activeTplName = document.getElementById('active-tpl-name');
  const tapeEl = document.getElementById('studio-washi-tape');
  const leakEl = document.getElementById('stage-overlay-leak');
  const bokehEl = document.getElementById('stage-overlay-bokeh');

  const setStudioPhoto = (src) => {
    if (!framePhoto) return;
    framePhoto.src = src;
    document.querySelectorAll('[data-photo-src]').forEach((btn) => {
      btn.classList.toggle('active', btn.getAttribute('data-photo-src') === src);
    });
  };

  const setStudioBg = (src, label) => {
    if (stageBg) stageBg.src = src;
    if (activeBgName && label) activeBgName.textContent = label;
    document.querySelectorAll('[data-bg-src]').forEach((s) => {
      s.classList.toggle('active', s.getAttribute('data-bg-src') === src);
    });
  };

  const setStudioTpl = (tpl, label) => {
    if (frameCard) frameCard.className = `frame-card tpl-${tpl}`;
    if (activeTplName && label) activeTplName.textContent = label;
    document.querySelectorAll('[data-tpl]').forEach((b) => {
      b.classList.toggle('active', b.getAttribute('data-tpl') === tpl);
    });
  };

  if (tryInStudioBtn) {
    tryInStudioBtn.addEventListener('click', () => {
      const ex = examples[currentExampleKey];
      if (!ex) return;
      setStudioPhoto(ex.src);
      setStudioBg(ex.bgSrc, ex.bgLabel);
      setStudioTpl(ex.tpl, ex.tplLabel);
      if (captionInput && frameCaption) {
        captionInput.value = ex.caption;
        frameCaption.textContent = ex.caption;
      }
      const studioSec = document.getElementById('studio');
      if (studioSec) studioSec.scrollIntoView({ behavior: 'smooth', block: 'start' });
    });
  }

  document.querySelectorAll('[data-photo-src]').forEach((btn) => {
    btn.addEventListener('click', () => setStudioPhoto(btn.getAttribute('data-photo-src')));
  });

  document.querySelectorAll('[data-bg-src]').forEach((swatch) => {
    swatch.addEventListener('click', () => {
      setStudioBg(swatch.getAttribute('data-bg-src'), swatch.getAttribute('data-bg-label'));
    });
  });

  document.querySelectorAll('[data-tpl]').forEach((btn) => {
    btn.addEventListener('click', () => {
      setStudioTpl(btn.getAttribute('data-tpl'), btn.getAttribute('data-tpl-label'));
    });
  });

  // Photorealistic cutout stickers toggle
  document.querySelectorAll('[data-sticker]').forEach((btn) => {
    btn.addEventListener('click', () => {
      const id = btn.getAttribute('data-sticker');
      const target = id ? document.getElementById(`stk-${id}`) : null;
      if (!target) return;
      const isOn = btn.classList.toggle('active');
      target.classList.toggle('on', isOn);
    });
  });

  if (captionInput && frameCaption) {
    captionInput.addEventListener('input', () => {
      const value = captionInput.value.trim();
      frameCaption.textContent = value || ' ';
    });
  }

  document.querySelectorAll('[data-font-family]').forEach((btn) => {
    btn.addEventListener('click', () => {
      const family = btn.getAttribute('data-font-family');
      const size = btn.getAttribute('data-font-size') || '1.35rem';
      const label = btn.getAttribute('data-font-label');
      if (!family || !frameCaption) return;
      frameCaption.style.fontFamily = family;
      frameCaption.style.fontSize = size;
      if (activeFontName && label) activeFontName.textContent = label;
      document.querySelectorAll('[data-font-family]').forEach((b) => b.classList.remove('active'));
      btn.classList.add('active');
    });
  });

  const toggleTargets = { tape: tapeEl, leak: leakEl, bokeh: bokehEl };
  document.querySelectorAll('[data-fx]').forEach((btn) => {
    btn.addEventListener('click', () => {
      const target = toggleTargets[btn.getAttribute('data-fx')];
      if (!target) return;
      const isActive = btn.classList.toggle('active');
      target.classList.toggle('on', isActive);
    });
  });

  // Copy build command helper
  const copyBtn = document.getElementById('copy-build-btn');
  const buildCmd = document.getElementById('build-cmd-text');
  if (copyBtn && buildCmd) {
    copyBtn.addEventListener('click', async () => {
      const raw = buildCmd.innerText || buildCmd.textContent || '';
      try {
        await navigator.clipboard.writeText(raw.trim());
        copyBtn.textContent = tr('Copied ✓', 'Skopiowano ✓');
        setTimeout(() => { copyBtn.textContent = tr('Copy', 'Kopiuj'); }, 1800);
      } catch {
        copyBtn.textContent = tr('Select manually', 'Zaznacz ręcznie');
      }
    });
  }

  // Live crypto donation addresses (QR codes regenerate automatically from these values).
  const SUPPORT_CONFIG = {
    wallets: {
      eth: {
        label: 'Ethereum (ETH · EVM / USDC)',
        address: '0x9025342E6B56b8B166A2b29E13DdEBEd8113C6d5',
      },
      algo: {
        label: 'Algorand (ALGO · Mainnet / USDC)',
        address: 'YLBLU2VRN6LVWDIZ6GD5ZVAUG55I275TVIYAXCTKEBHDSPMLYICV7RIGQE',
      },
    },
  };

  const copyTextSafe = async (text) => {
    if (navigator.clipboard && navigator.clipboard.writeText) {
      await navigator.clipboard.writeText(text);
      return;
    }
    const ta = document.createElement('textarea');
    ta.value = text;
    ta.setAttribute('readonly', '');
    ta.style.position = 'fixed';
    ta.style.opacity = '0';
    document.body.appendChild(ta);
    ta.select();
    const ok = document.execCommand('copy');
    document.body.removeChild(ta);
    if (!ok) throw new Error('Copy failed');
  };

  Object.entries(SUPPORT_CONFIG.wallets).forEach(([key, wallet]) => {
    const addrEl = document.getElementById(`addr-${key}`);
    if (addrEl) addrEl.textContent = wallet.address;

    const qrBox = document.getElementById(`qr-${key}`);
    if (qrBox && window.PhotoEnhancerQR && window.PhotoEnhancerQR.renderSvgElement) {
      try {
        const svg = window.PhotoEnhancerQR.renderSvgElement(
          wallet.address,
          `QR code for ${wallet.label}`
        );
        qrBox.replaceChildren(svg);
      } catch {
        qrBox.textContent = 'QR unavailable';
      }
    }
  });

  document.querySelectorAll('[data-copy-wallet]').forEach((btn) => {
    btn.addEventListener('click', async () => {
      const key = btn.getAttribute('data-copy-wallet');
      const wallet = key ? SUPPORT_CONFIG.wallets[key] : null;
      if (!wallet) return;
      try {
        await copyTextSafe(wallet.address);
        btn.textContent = tr('Copied ✓', 'Skopiowano ✓');
        btn.classList.add('copied');
        setTimeout(() => {
          btn.textContent = tr('Copy', 'Kopiuj');
          btn.classList.remove('copied');
        }, 2000);
      } catch {
        btn.textContent = tr('Select address', 'Zaznacz adres');
      }
    });
  });

  // Dynamically wire all APK download buttons to the latest GitHub Release
  const LATEST_RELEASE_API = 'https://api.github.com/repos/devitamine/PhotoEnhancer-AI/releases/latest';
  const ALLOWED_DOWNLOAD_PREFIX = 'https://github.com/devitamine/PhotoEnhancer-AI/releases/download/';
  const downloadApkLinks = document.querySelectorAll('a[data-latest-apk]');
  const downloadApkLabel = document.getElementById('download-apk-label');
  const downloadVersionBadge = document.getElementById('download-version-badge');
  let latestReleaseTag = '';

  const applyLatestReleaseLabels = () => {
    if (!latestReleaseTag) return;
    if (downloadApkLabel) {
      downloadApkLabel.textContent = tr(
        `Download APK ${latestReleaseTag}`,
        `Pobierz APK ${latestReleaseTag}`
      );
    }
    if (downloadVersionBadge) {
      downloadVersionBadge.textContent = tr(
        `${latestReleaseTag} · Free Forever · Android 7.0+ (SDK 24–36)`,
        `${latestReleaseTag} · Zawsze za darmo · Android 7.0+ (SDK 24–36)`
      );
    }
  };

  window.addEventListener('pe-lang-change', applyLatestReleaseLabels);

  if (downloadApkLinks.length > 0 && typeof fetch === 'function') {
    fetch(LATEST_RELEASE_API, {
      credentials: 'omit',
      headers: { Accept: 'application/vnd.github+json' },
    })
      .then((res) => (res.ok ? res.json() : null))
      .then((release) => {
        if (!release || !Array.isArray(release.assets)) return;
        const apkAssets = release.assets.filter(
          (a) =>
            a &&
            typeof a.name === 'string' &&
            a.name.toLowerCase().endsWith('.apk') &&
            typeof a.browser_download_url === 'string' &&
            a.browser_download_url.startsWith(ALLOWED_DOWNLOAD_PREFIX)
        );
        if (apkAssets.length === 0) return;

        // Prefer the versioned APK filename so downloaded files keep their version number
        const chosenAsset =
          apkAssets.find((a) => !a.name.toLowerCase().endsWith('-latest.apk')) || apkAssets[0];

        downloadApkLinks.forEach((link) => {
          link.href = chosenAsset.browser_download_url;
          link.setAttribute('download', chosenAsset.name);
        });

        if (typeof release.tag_name === 'string' && release.tag_name.trim()) {
          latestReleaseTag = release.tag_name.trim();
          applyLatestReleaseLabels();
        }
      })
      .catch(() => {
        // Keep static releases/latest fallback link if API is unavailable or rate-limited
      });
  }
})();

