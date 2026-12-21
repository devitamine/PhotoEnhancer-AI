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
      bgSrc: 'assets/images/bg-autumn-wood.jpg',
      bgLabel: 'Autumn Table',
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
      badge: 'Zero-DCE HDR · 3-Way Grade',
      desc: 'Clean cloud highlights and deep pine shadow detail lifted by Zero-DCE HDR, crisp turquoise reflection, and a leveled horizon.',
      sliders: [
        { name: 'Highlights', pct: 26, val: '-32' },
        { name: 'Shadows', pct: 82, val: '+36' },
        { name: 'Neural HDR', pct: 72, val: 'Auto' },
        { name: 'Saturation', pct: 66, val: '+16' },
        { name: 'Horizon', pct: 52, val: '+0.8°' }
      ],
      steps: [
        'Enable Neural AI (Zero-DCE HDR) and pull Highlights (-32) for clouds.',
        'In 3-Way Color Grading, cool Shadows slightly and warm Highlights.',
        'Level the lake shore with Horizon Straighten (±25° auto-fill zoom).'
      ],
      caption: 'Alpine Dawn',
      bgSrc: 'assets/images/bg-natural-stone.jpg',
      bgLabel: 'Natural Stone',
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
      bgSrc: 'assets/images/bg-linen.jpg',
      bgLabel: 'Dark Linen',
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
      badge: 'Warm Film · Analog',
      desc: 'Soft golden tones, gently lifted blacks, subtle halation, and fine grain ready to drop straight into a Vintage ’78 instant print frame.',
      sliders: [
        { name: 'Temperature', pct: 76, val: '+22' },
        { name: 'Film Grain', pct: 54, val: '+20' },
        { name: 'Dehaze / Fade', pct: 48, val: '+15' },
        { name: 'Vignette', pct: 52, val: '+18' },
        { name: 'Halation Glow', pct: 44, val: '+19' }
      ],
      steps: [
        'Apply Warm Film from Looks drawer and adjust opacity to taste.',
        'Add gentle Halation (+19) and organic Film Grain (+20).',
        'Send to Creative Frame Studio and pick Vintage ’78 + Washi tape.'
      ],
      caption: 'Golden Afternoon ’78',
      bgSrc: 'assets/images/bg-autumn-leaves.jpg',
      bgLabel: 'Autumn Leaves',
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

  const renderRecipe = (key) => {
    const ex = examples[key];
    if (!ex) return;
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
    if (recipeTitle) recipeTitle.textContent = ex.title;
    if (recipeBadge) recipeBadge.textContent = ex.badge;
    if (recipeDesc) recipeDesc.textContent = ex.desc;

    if (recipeSliders) {
      recipeSliders.replaceChildren();
      ex.sliders.forEach((s) => {
        const row = document.createElement('div');
        row.className = 'slider-row';

        const name = document.createElement('span');
        name.className = 'slider-row-name';
        name.textContent = s.name;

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
      ex.steps.forEach((stepText, idx) => {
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
    btn.addEventListener('click', () => {
      const key = btn.getAttribute('data-example');
      renderRecipe(key);
    });
  });

  document.querySelectorAll('[data-jump-example]').forEach((card) => {
    card.addEventListener('click', () => {
      const key = card.getAttribute('data-jump-example');
      renderRecipe(key);
      const sec = document.getElementById('examples');
      if (sec) sec.scrollIntoView({ behavior: 'smooth', block: 'start' });
    });
  });

  renderRecipe('portrait');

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
        const oldText = copyBtn.textContent;
        copyBtn.textContent = 'Copied ✓';
        setTimeout(() => { copyBtn.textContent = oldText; }, 1800);
      } catch {
        copyBtn.textContent = 'Select manually';
      }
    });
  }
})();
