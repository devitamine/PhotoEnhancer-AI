(() => {
  'use strict';

  const tr = (en, pl) => (window.PhotoEnhancerI18n ? window.PhotoEnhancerI18n.t(en, pl) : en);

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
      { threshold: 0.1 }
    );
    reveals.forEach((el) => observer.observe(el));
  } else {
    reveals.forEach((el) => el.classList.add('is-visible'));
  }

  // =========================================================
  // Interactive Gobo / Window Light Studio
  // =========================================================
  const goboTones = {
    golden: { labelEn: 'Golden', labelPl: 'Złote', lit: 'rgba(255, 204, 122, 0.56)', shd: 'rgba(18, 22, 34, 0.90)' },
    daylight: { labelEn: 'Day', labelPl: 'Dzienne', lit: 'rgba(255, 250, 238, 0.44)', shd: 'rgba(28, 34, 48, 0.84)' },
    sunset: { labelEn: 'Sunset', labelPl: 'Zachód', lit: 'rgba(255, 138, 72, 0.62)', shd: 'rgba(24, 16, 36, 0.90)' },
    moonlight: { labelEn: 'Moon', labelPl: 'Księżyc', lit: 'rgba(148, 186, 255, 0.46)', shd: 'rgba(8, 14, 30, 0.94)' },
    tungsten: { labelEn: 'Studio', labelPl: 'Studio', lit: 'rgba(255, 207, 160, 0.52)', shd: 'rgba(22, 20, 24, 0.88)' },
  };

  const goboPatternNames = {
    off: ['Off', 'Brak'],
    blinds: ['Blinds', 'Żaluzje'],
    window: ['Window', 'Okno'],
    louvers: ['Louvers', 'Pasy'],
    beam: ['Beam', 'Smuga'],
    leaves: ['Leaves', 'Liście'],
    lattice: ['Lattice', 'Kratka'],
    arch: ['Arch', 'Łuk'],
  };

  const goboScopeNames = {
    all: ['All', 'Wszystko'],
    background: ['Backdrop', 'Tło'],
    subject: ['Subject', 'Osoba'],
  };

  let goboState = {
    pattern: 'blinds',
    tone: 'golden',
    scope: 'all',
  };

  const goboImg = document.getElementById('gobo-demo-img');
  const goboShadow = document.getElementById('gobo-shadow-layer');
  const goboLight = document.getElementById('gobo-light-layer');
  const goboBadge = document.getElementById('gobo-badge-text');
  const goboToneVal = document.getElementById('gobo-tone-val');
  const goboScopeTag = document.getElementById('gobo-scope-tag');
  const goboIntensity = document.getElementById('gobo-intensity');
  const goboSoftness = document.getElementById('gobo-softness');
  const goboMultiply = document.getElementById('gobo-multiply');
  const goboScale = document.getElementById('gobo-scale');
  const goboAngle = document.getElementById('gobo-angle');
  const goboShiftX = document.getElementById('gobo-shift-x');
  const goboShiftY = document.getElementById('gobo-shift-y');

  const getGoboPatterns = (shd, lit, scalePct) => {
    const s = scalePct / 100;
    const p = (v) => `${Math.round(v * s)}px`;
    return {
      blinds: {
        shadow: `repeating-linear-gradient(0deg, transparent 0 ${p(28)}, ${shd} ${p(28)} ${p(52)})`,
        light: `repeating-linear-gradient(0deg, ${lit} 0 ${p(28)}, transparent ${p(28)} ${p(52)})`,
      },
      window: {
        shadow: `
          linear-gradient(90deg, ${shd} 0 18%, transparent 18% 47%, ${shd} 47% 53%, transparent 53% 82%, ${shd} 82% 100%),
          linear-gradient(0deg, ${shd} 0 18%, transparent 18% 47%, ${shd} 47% 53%, transparent 53% 82%, ${shd} 82% 100%)`,
        light: `radial-gradient(ellipse ${p(190)} ${p(220)} at 50% 48%, ${lit} 0%, transparent 72%)`,
      },
      louvers: {
        shadow: `repeating-linear-gradient(90deg, transparent 0 ${p(22)}, ${shd} ${p(22)} ${p(62)})`,
        light: `repeating-linear-gradient(90deg, ${lit} 0 ${p(22)}, transparent ${p(22)} ${p(62)})`,
      },
      beam: {
        shadow: `linear-gradient(90deg, ${shd} 0 34%, transparent 40% 60%, ${shd} 66% 100%)`,
        light: `linear-gradient(90deg, transparent 0 32%, ${lit} 45% 55%, transparent 68% 100%)`,
      },
      leaves: {
        shadow: `
          radial-gradient(ellipse ${p(56)} ${p(28)} at 24% 26%, ${shd} 0 60%, transparent 62%),
          radial-gradient(ellipse ${p(44)} ${p(76)} at 46% 36%, ${shd} 0 58%, transparent 60%),
          radial-gradient(ellipse ${p(70)} ${p(32)} at 68% 28%, ${shd} 0 58%, transparent 60%),
          radial-gradient(ellipse ${p(62)} ${p(30)} at 34% 62%, ${shd} 0 60%, transparent 62%),
          radial-gradient(ellipse ${p(46)} ${p(70)} at 64% 66%, ${shd} 0 58%, transparent 60%),
          radial-gradient(ellipse ${p(58)} ${p(34)} at 78% 50%, ${shd} 0 56%, transparent 58%)`,
        light: `radial-gradient(ellipse ${p(200)} ${p(180)} at 50% 48%, ${lit} 0%, transparent 72%)`,
      },
      lattice: {
        shadow: `
          repeating-linear-gradient(45deg, transparent 0 ${p(28)}, ${shd} ${p(28)} ${p(39)}),
          repeating-linear-gradient(-45deg, transparent 0 ${p(28)}, ${shd} ${p(28)} ${p(39)})`,
        light: `radial-gradient(circle at 50% 48%, ${lit} 0%, transparent 70%)`,
      },
      arch: {
        shadow: `radial-gradient(ellipse ${p(160)} ${p(230)} at 50% 58%, transparent 0 58%, ${shd} 60% 100%)`,
        light: `radial-gradient(ellipse ${p(155)} ${p(220)} at 50% 58%, ${lit} 0%, transparent 68%)`,
      },
    };
  };

  const updateGoboDemo = () => {
    const tone = goboTones[goboState.tone] || goboTones.golden;
    const pPair = goboPatternNames[goboState.pattern] || goboPatternNames.blinds;
    const sPair = goboScopeNames[goboState.scope] || goboScopeNames.all;
    const str = goboIntensity ? Number(goboIntensity.value) : 68;
    const soft = goboSoftness ? Number(goboSoftness.value) : 4;
    const mul = goboMultiply ? Number(goboMultiply.value) : 78;
    const scale = goboScale ? Number(goboScale.value) : 100;
    const ang = goboAngle ? Number(goboAngle.value) : -24;
    const sx = goboShiftX ? Number(goboShiftX.value) : 0;
    const sy = goboShiftY ? Number(goboShiftY.value) : 0;

    const setVal = (id, text) => { const el = document.getElementById(id); if (el) el.textContent = text; };
    setVal('gobo-intensity-val', `${str}%`);
    setVal('gobo-softness-val', `${soft}px`);
    setVal('gobo-multiply-val', `${mul}%`);
    setVal('gobo-scale-val', `${(scale / 100).toFixed(1)}×`);
    setVal('gobo-angle-val', `${ang}°`);
    setVal('gobo-shift-x-val', `${sx}%`);
    setVal('gobo-shift-y-val', `${sy}%`);

    if (goboToneVal) goboToneVal.textContent = tr(tone.labelEn, tone.labelPl);
    if (goboBadge) goboBadge.textContent = `Gobo: ${tr(pPair[0], pPair[1])} · ${tr(tone.labelEn, tone.labelPl)}`;
    if (goboScopeTag) goboScopeTag.textContent = `${tr('Scope', 'Zakres')}: ${tr(sPair[0], sPair[1])}`;

    if (!goboShadow || !goboLight) return;

    if (goboState.pattern === 'off' || str === 0) {
      goboShadow.style.opacity = '0';
      goboLight.style.opacity = '0';
      return;
    }

    const patterns = getGoboPatterns(tone.shd, tone.lit, scale);
    const chosen = patterns[goboState.pattern] || patterns.blinds;
    const transform = `translate(${sx * 0.22}%, ${sy * 0.22}%) rotate(${ang}deg)`;

    const shadowOpacity = Math.min(0.92, (str / 100) * (mul / 100) * 1.05);
    const lightOpacity = Math.min(0.75, (str / 100) * 0.65);

    goboShadow.style.backgroundImage = chosen.shadow;
    goboShadow.style.backgroundSize = goboState.pattern === 'leaves' ? '100% 100%' : 'auto';
    goboShadow.style.filter = `blur(${soft}px)`;
    goboShadow.style.transform = transform;
    goboShadow.style.opacity = String(shadowOpacity);

    goboLight.style.backgroundImage = chosen.light;
    goboLight.style.filter = `blur(${Math.max(1, soft * 1.2)}px)`;
    goboLight.style.transform = transform;
    goboLight.style.opacity = String(lightOpacity);

    // Subtle visual hint for Backdrop vs Subject depth masking
    if (goboState.scope === 'background') {
      const mask = 'radial-gradient(ellipse 32% 48% at 50% 42%, transparent 0%, rgba(0,0,0,0.35) 55%, #000 78%)';
      goboShadow.style.webkitMaskImage = mask;
      goboShadow.style.maskImage = mask;
      goboLight.style.webkitMaskImage = mask;
      goboLight.style.maskImage = mask;
    } else if (goboState.scope === 'subject') {
      const mask = 'radial-gradient(ellipse 38% 54% at 50% 44%, #000 0%, #000 48%, transparent 78%)';
      goboShadow.style.webkitMaskImage = mask;
      goboShadow.style.maskImage = mask;
      goboLight.style.webkitMaskImage = mask;
      goboLight.style.maskImage = mask;
    } else {
      goboShadow.style.webkitMaskImage = 'none';
      goboShadow.style.maskImage = 'none';
      goboLight.style.webkitMaskImage = 'none';
      goboLight.style.maskImage = 'none';
    }

    document.querySelectorAll('[data-gobo-pattern]').forEach((b) => {
      b.classList.toggle('active', b.getAttribute('data-gobo-pattern') === goboState.pattern);
    });
    document.querySelectorAll('[data-gobo-tone]').forEach((b) => {
      b.classList.toggle('active', b.getAttribute('data-gobo-tone') === goboState.tone);
    });
    document.querySelectorAll('[data-gobo-scope]').forEach((b) => {
      b.classList.toggle('active', b.getAttribute('data-gobo-scope') === goboState.scope);
    });
  };

  document.querySelectorAll('[data-gobo-pattern]').forEach((btn) => {
    btn.addEventListener('click', () => {
      goboState.pattern = btn.getAttribute('data-gobo-pattern') || 'blinds';
      updateGoboDemo();
    });
  });
  document.querySelectorAll('[data-gobo-tone]').forEach((btn) => {
    btn.addEventListener('click', () => {
      goboState.tone = btn.getAttribute('data-gobo-tone') || 'golden';
      updateGoboDemo();
    });
  });
  document.querySelectorAll('[data-gobo-scope]').forEach((btn) => {
    btn.addEventListener('click', () => {
      goboState.scope = btn.getAttribute('data-gobo-scope') || 'all';
      updateGoboDemo();
    });
  });
  document.querySelectorAll('[data-gobo-photo]').forEach((btn) => {
    btn.addEventListener('click', () => {
      const src = btn.getAttribute('data-gobo-photo');
      if (goboImg && src) goboImg.src = src;
      document.querySelectorAll('[data-gobo-photo]').forEach((b) => {
        b.classList.toggle('active', b === btn);
      });
    });
  });
  [goboIntensity, goboSoftness, goboMultiply, goboScale, goboAngle, goboShiftX, goboShiftY].forEach((el) => {
    if (el) el.addEventListener('input', updateGoboDemo);
  });
  updateGoboDemo();

  // =========================================================
  // Interactive Sky & Clouds Enhancer demo
  // =========================================================
  const skyMoods = {
    off: { label: 'Off · Original', filter: 'none', gradient: 'none', baseOpacity: 0 },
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
    if (skyImg) skyImg.style.filter = activeSkyMood === 'off' ? 'none' : cfg.filter;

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
  if (skyStrength) skyStrength.addEventListener('input', updateSkyDemo);
  if (skyHorizon) skyHorizon.addEventListener('input', updateSkyDemo);
  if (skyHorizonToggle) {
    skyHorizonToggle.addEventListener('click', () => {
      showSkyHorizonLine = !showSkyHorizonLine;
      updateSkyDemo();
    });
  }
  updateSkyDemo();

  // =========================================================
  // Interactive Before / After Gallery
  // =========================================================
  const examples = {
    portrait: {
      src: 'assets/images/edit-portrait.jpg',
      altBefore: 'Cafe portrait before editing',
      altAfter: 'Cafe portrait after editing',
      beforeCls: 'look-before-portrait',
      afterCls: 'look-after-portrait',
      halation: false,
      title: 'Window-Light Portrait',
      badge: 'Gobo Light · Portrait',
      desc: 'Balanced skin tone, natural eye sparkle, and soft architectural warmth — guided by ML Kit face contours and linear Multiply.',
      sliders: [
        { name: 'Gobo Blinds', pct: 64, val: '64%' },
        { name: 'Multiply', pct: 78, val: '78%' },
        { name: 'Temperature', pct: 68, val: '+14' },
        { name: 'Shadows', pct: 74, val: '+28' },
        { name: 'Clarity', pct: 62, val: '+18' },
      ],
      steps: [
        'Tap the white balance eyedropper on a neutral wall or ceramic cup.',
        'Enable Light → Gobo → Blinds with Golden tone and Black-Cloth protection.',
        'Use the feathered brush mask if you want to lift shadow stripes off the eyes.',
      ],
      caption: 'Window Light ’26',
      bgSrc: 'assets/images/bg-marble.jpg',
      bgLabel: 'Carrara Marble',
      tpl: 'polaroid',
      tplLabel: 'Polaroid',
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
      desc: 'Clean cloud highlights and deep pine shadow detail lifted by Zero-DCE HDR, golden sunset sky anchored to the mountain ridge.',
      sliders: [
        { name: 'Sky (Sunset)', pct: 68, val: '68%' },
        { name: 'Clouds', pct: 60, val: '60%' },
        { name: 'Horizon (Hrz)', pct: 66, val: '66%' },
        { name: 'Highlights', pct: 26, val: '-32' },
        { name: 'Shadows', pct: 82, val: '+36' },
      ],
      steps: [
        'Open Fine-Tune → Detail → Sky and select Sunset (Horizon defaults to 66%).',
        'Run Neural AI (Zero-DCE HDR) and pull Highlights (-32) for cloud texture.',
        'Level the lake shore with Horizon Straighten (±25° auto-fill zoom).',
      ],
      caption: 'Alpine Dawn',
      bgSrc: 'assets/images/bg-travel-map.jpg',
      bgLabel: 'Travel Map',
      tpl: 'exif',
      tplLabel: 'EXIF Card',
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
        { name: 'Temperature', pct: 40, val: '-8' },
      ],
      steps: [
        'Choose Scene → Night and run Neural AI to clean dark cobblestone noise.',
        'Raise Halation Glow (+58) for soft neon bloom around streetlamps.',
        'Add Film Grain (+34) and subtle Vignette (+26) for Night Neon 800 vibe.',
      ],
      caption: 'Rain After Midnight',
      bgSrc: 'assets/images/bg-asphalt.jpg',
      bgLabel: 'Dark Asphalt',
      tpl: 'film',
      tplLabel: '35 mm Film',
    },
    vintage: {
      src: 'assets/images/sample-photo.jpg',
      altBefore: 'Analog sample frame before editing',
      altAfter: 'Analog sample frame after editing',
      beforeCls: 'look-before-vintage',
      afterCls: 'look-after-vintage',
      halation: true,
      title: 'Sun-Washed ’78 Film Stock',
      badge: 'Tone Curve · Quartz Date',
      desc: 'Soft golden tones, gently lifted blacks via RGB Tone Curve, subtle halation, and a glowing quartz date stamp inside a Vintage ’78 frame.',
      sliders: [
        { name: 'Tone Curve', pct: 62, val: 'Faded S' },
        { name: 'Temperature', pct: 76, val: '+22' },
        { name: 'Film Grain', pct: 54, val: '+20' },
        { name: 'Vignette', pct: 52, val: '+18' },
        { name: 'Halation Glow', pct: 44, val: '+19' },
      ],
      steps: [
        'Apply Warm Film from Looks drawer and tweak opacity to taste.',
        'Lift the black point slightly inside the full-screen RGB Tone Curve editor.',
        'Open Frame Studio, pick Cream paper, adjust shadow, and add the ’94 date stamp.',
      ],
      caption: 'Golden Afternoon ’78',
      bgSrc: 'assets/images/bg-vintage-paper.jpg',
      bgLabel: 'Old Paper',
      tpl: 'vintage',
      tplLabel: 'Vintage ’78',
    },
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
      badge: 'Światło Gobo · Portret',
      desc: 'Naturalny odcień skóry, błysk w oku i architektoniczne pasy światła — prowadzone przez kontury ML Kit i liniowe mnożenie.',
      sliders: ['Żaluzje Gobo', 'Mnożenie', 'Temperatura', 'Cienie', 'Przejrzystość'],
      steps: [
        'Stuknij pipetę balansu bieli w neutralną ścianę lub filiżankę.',
        'Włącz Światło → Gobo → Żaluzje (Złote) z ochroną głębokiej czerni.',
        'Miękkim pędzlem maski wymaż pasy z oczu lub partii, których nie chcesz zacieniać.',
      ],
    },
    landscape: {
      title: 'Górskie jezioro — złota godzina',
      badge: 'Niebo Zachód · Zero-DCE HDR',
      desc: 'Czyste światła w chmurach i detale w cieniach sosen odzyskane przez Zero-DCE HDR oraz złote niebo przy grani.',
      sliders: ['Niebo (Zachód)', 'Chmury', 'Horyzont (Hory.)', 'Jasne partie', 'Cienie'],
      steps: [
        'Otwórz Edycja → Detale → Niebo i wybierz Zachód (horyzont 66%).',
        'Uruchom Neural AI (Zero-DCE HDR) i ściągnij Jasne partie (-32).',
        'Wyrównaj taflę jeziora narzędziem Prostowanie (±25°).',
      ],
    },
    night: {
      title: 'Deszczowa ulica nocą',
      badge: 'Scena Noc · Halacja 35 mm',
      desc: 'Filmowa poświata halacji wokół latarni i neonów, czyste głębokie cienie dzięki Real-ESRGAN oraz organiczne ziarno.',
      sliders: ['Poświata halacji', 'Ziarno filmowe', 'Cienie', 'Winieta', 'Temperatura'],
      steps: [
        'Wybierz scenę Noc i uruchom Neural AI, aby wyczyścić szum z bruku.',
        'Podnieś Poświatę halacji (+58) dla miękkiej łuny przy lampach.',
        'Dodaj Ziarno (+34) i subtelną Winietę (+26) w klimacie Night Neon 800.',
      ],
    },
    vintage: {
      title: 'Klasyczna klisza ’78',
      badge: 'Krzywa tonalna · Datownik',
      desc: 'Miękkie złote tony, lekko uniesione czernie na krzywej RGB, subtelna halacja oraz świecący analogowy datownik w ramce Vintage ’78.',
      sliders: ['Krzywa tonalna', 'Temperatura', 'Ziarno filmowe', 'Winieta', 'Poświata halacji'],
      steps: [
        'Zastosuj filtr Ciepły film w zakładce Filtry i dopasuj intensywność.',
        'Unieś delikatnie punkt czerni w edytorze Krzywej tonalnej RGB.',
        'W Studiu ramek wybierz kremowy papier, dostosuj cień i włącz datownik ’94.',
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
    if (compareHalation) compareHalation.classList.toggle('on', Boolean(ex.halation));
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
    updateGoboDemo();
    updateSkyDemo();
    renderRecipe(currentExampleKey);
  });

  // =========================================================
  // Interactive Creative Frame Studio (incl. Paper Color, Shadow & Date Stamp)
  // =========================================================
  const stageBg = document.getElementById('stage-bg-img');
  const frameCard = document.getElementById('studio-frame-card');
  const framePhoto = document.getElementById('studio-frame-photo');
  const frameCaption = document.getElementById('studio-frame-caption');
  const captionInput = document.getElementById('studio-caption-input');
  const activeBgName = document.getElementById('active-bg-name');
  const activeFontName = document.getElementById('active-font-name');
  const activeTplName = document.getElementById('active-tpl-name');
  const activePaperName = document.getElementById('active-paper-name');
  const shadowSlider = document.getElementById('studio-shadow-slider');
  const shadowVal = document.getElementById('studio-shadow-val');
  const dateStampEl = document.getElementById('studio-date-stamp');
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

  const applyShadow = (pct) => {
    if (!frameCard) return;
    const m = Math.max(0, Math.min(180, Number(pct))) / 100;
    if (shadowVal) shadowVal.textContent = `${Math.round(m * 100)}%`;
    if (m === 0) {
      frameCard.style.boxShadow = 'none';
    } else {
      const y1 = Math.round(24 * m);
      const b1 = Math.round(58 * m);
      const a1 = Math.min(0.88, 0.5 * m).toFixed(2);
      const y2 = Math.round(6 * m);
      const b2 = Math.round(14 * m);
      const a2 = Math.min(0.55, 0.24 * m).toFixed(2);
      frameCard.style.boxShadow = `0 ${y1}px ${b1}px rgba(0, 0, 0, ${a1}), 0 ${y2}px ${b2}px rgba(0, 0, 0, ${a2})`;
    }
  };

  if (shadowSlider) {
    shadowSlider.addEventListener('input', (e) => applyShadow(e.target.value));
    applyShadow(shadowSlider.value);
  }

  document.querySelectorAll('[data-paper]').forEach((btn) => {
    btn.addEventListener('click', () => {
      const paper = btn.getAttribute('data-paper');
      const ink = btn.getAttribute('data-ink') || '#26221e';
      const label = btn.getAttribute('data-paper-name');
      if (frameCard && paper) {
        frameCard.style.setProperty('--frame-paper', paper);
        frameCard.style.setProperty('--frame-ink', ink);
      }
      if (activePaperName && label) activePaperName.textContent = label;
      document.querySelectorAll('[data-paper]').forEach((b) => b.classList.remove('active'));
      btn.classList.add('active');
    });
  });

  document.querySelectorAll('[data-date-style]').forEach((btn) => {
    btn.addEventListener('click', () => {
      const style = btn.getAttribute('data-date-style') || 'off';
      if (dateStampEl) {
        dateStampEl.className = 'frame-date-stamp';
        if (style !== 'off') {
          dateStampEl.classList.add('on', `style-${style}`);
        }
      }
      document.querySelectorAll('[data-date-style]').forEach((b) => b.classList.remove('active'));
      btn.classList.add('active');
    });
  });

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
      frameCaption.textContent = captionInput.value.trim() || ' ';
    });
  }
  document.querySelectorAll('[data-font-family]').forEach((btn) => {
    btn.addEventListener('click', () => {
      const family = btn.getAttribute('data-font-family');
      const size = btn.getAttribute('data-font-size') || '1.3rem';
      const label = btn.getAttribute('data-font-label');
      if (!family || !frameCaption) return;
      frameCaption.style.fontFamily = family;
      frameCaption.style.fontSize = size;
      frameCaption.style.fontStyle = family.includes('Playfair') ? 'italic' : 'normal';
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

  // Live crypto donation addresses & QR generation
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
        const svg = window.PhotoEnhancerQR.renderSvgElement(wallet.address, `QR code for ${wallet.label}`);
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

  // Dynamically wire APK download buttons to latest GitHub Release
  const LATEST_RELEASE_API = 'https://api.github.com/repos/devitamine/PhotoEnhancer-AI/releases/latest';
  const ALLOWED_DOWNLOAD_PREFIX = 'https://github.com/devitamine/PhotoEnhancer-AI/releases/download/';
  const downloadApkLinks = document.querySelectorAll('a[data-latest-apk]');
  const downloadApkLabel = document.getElementById('download-apk-label');
  const downloadVersionBadge = document.getElementById('download-version-badge');
  let latestReleaseTag = '';

  const applyLatestReleaseLabels = () => {
    if (!latestReleaseTag) return;
    if (downloadApkLabel) {
      downloadApkLabel.textContent = tr(`Download APK ${latestReleaseTag}`, `Pobierz APK ${latestReleaseTag}`);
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
      .catch(() => {});
  }

  // =========================================================================
  // 2027 Interactive Polish — Scroll Telemetry, Specular Spotlight & Materials
  // =========================================================================
  const siteHeader = document.getElementById('site-header');
  const progressFill = document.getElementById('scroll-progress-fill');
  const navAnchors = Array.from(document.querySelectorAll('.nav-links a[href^="#"]'));
  const observedSections = navAnchors
    .map((a) => document.querySelector(a.getAttribute('href')))
    .filter(Boolean);

  let scrollTicking = false;
  const updateScrollUI = () => {
    const scrollY = window.scrollY || window.pageYOffset || 0;
    const docHeight = Math.max(1, document.documentElement.scrollHeight - window.innerHeight);
    if (siteHeader) {
      siteHeader.classList.toggle('scrolled', scrollY > 18);
    }
    if (progressFill) {
      const pct = Math.min(100, Math.max(0, (scrollY / docHeight) * 100));
      progressFill.style.width = `${pct.toFixed(1)}%`;
    }
    if (observedSections.length > 0) {
      let activeId = '';
      const probe = scrollY + 180;
      for (const sec of observedSections) {
        if (sec.offsetTop <= probe) activeId = sec.id;
      }
      navAnchors.forEach((a) => {
        a.classList.toggle('active-section', Boolean(activeId && a.getAttribute('href') === `#${activeId}`));
      });
    }
    scrollTicking = false;
  };
  window.addEventListener('scroll', () => {
    if (!scrollTicking) {
      scrollTicking = true;
      requestAnimationFrame(updateScrollUI);
    }
  }, { passive: true });
  updateScrollUI();

  // Optical spotlight tracking across modern glass cards
  const spotlightTargets = document.querySelectorAll(
    '.spotlight-card, .feature-card, .neural-stage, .collage-card, .wallet-card, .gobo-mini-card'
  );
  spotlightTargets.forEach((card) => {
    card.classList.add('spotlight-card');
    card.addEventListener('pointermove', (e) => {
      if (e.pointerType !== 'mouse') return;
      const rect = card.getBoundingClientRect();
      card.style.setProperty('--mx', `${(e.clientX - rect.left).toFixed(0)}px`);
      card.style.setProperty('--my', `${(e.clientY - rect.top).toFixed(0)}px`);
    });
  });

  // Live Frame Material switcher in the Studio Playground
  const materialButtons = document.querySelectorAll('[data-material]');
  const activeMaterialName = document.getElementById('active-material-name');
  const materialClasses = ['mat-cotton', 'mat-linen', 'mat-kraft', 'mat-marble', 'mat-velvet', 'mat-gold', 'mat-smooth'];
  const darkMaterials = new Set(['linen', 'velvet']);

  materialButtons.forEach((btn) => {
    btn.addEventListener('click', () => {
      const mat = btn.getAttribute('data-material') || 'default';
      const label = btn.getAttribute('data-material-label') || mat;
      materialButtons.forEach((b) => b.classList.toggle('active', b === btn));
      if (activeMaterialName) activeMaterialName.textContent = label;
      if (frameCard) {
        materialClasses.forEach((cls) => frameCard.classList.remove(cls));
        if (mat !== 'default') {
          frameCard.classList.add(`mat-${mat}`);
          frameCard.style.setProperty(
            '--paper-ink',
            darkMaterials.has(mat) ? '#f4f0e8' : '#26221e'
          );
          if (frameCaption) {
            frameCaption.style.color = darkMaterials.has(mat) ? '#f4f0e8' : '#26221e';
          }
        } else if (frameCaption) {
          frameCaption.style.color = '';
        }
      }
    });
  });
})();
