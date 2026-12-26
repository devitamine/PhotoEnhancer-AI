(() => {
  'use strict';

  const STORAGE_KEY = 'pe_lang';

  const TRANSLATIONS = {
    pl: {
      // Meta / page titles
      'meta.title': 'PhotoEnhancer AI — Darmowy edytor zdjęć Neural AI offline i studio ramek',
      'privacy.meta.title': 'Polityka prywatności — PhotoEnhancer AI',

      // Header / nav
      'nav.neural': 'Neural AI',
      'nav.sky': 'Niebo',
      'nav.examples': 'Przykłady',
      'nav.features': '29 narzędzi',
      'nav.studio': 'Ramki',
      'nav.support': 'Wsparcie',
      'nav.privacy': 'Prywatność',
      'nav.freeApk': 'Pobierz APK',
      'nav.backHome': '← Wróć na stronę główną',
      'nav.langAria': 'Wybierz język strony',

      // Hero
      'hero.eyebrow': '100% za darmo · Zero reklam · Neural AI offline · Open Source',
      'hero.title': 'Prawdziwa obróbka <span>Neural AI</span> — offline i na zawsze za darmo',
      'hero.lead': 'Zapomnij o płatnych subskrypcjach i wysyłaniu zdjęć do chmury. Uruchamiaj <strong>Real-ESRGAN x4v3</strong>, <strong>Zero-DCE HDR</strong>, optyczne <strong>Niebo i Chmury</strong>, <strong>Krzywą tonalną RGB</strong>, <strong>Pędzel korygujący</strong> oraz studio Polaroidów i karuzel — bezpośrednio na Androidzie, z <strong>zerowym dostępem do internetu</strong>.',
      'hero.ctaDownload': 'Pobierz darmowe APK',
      'hero.ctaSky': 'Wypróbuj ulepszanie nieba',
      'hero.trust1': '✓ <strong>0 zł na zawsze</strong> — bez opłat',
      'hero.trust2': '✓ <strong>Brak uprawnienia INTERNET</strong>',
      'hero.trust3': '✓ <strong>Bez znaku wodnego</strong> · eksport 4K',
      'hero.stat1': 'powiększenie AI offline',
      'hero.stat2': 'profesjonalnych narzędzi',
      'hero.stat3': 'tła / naklejki',
      'hero.stat4': 'wysłanych do chmury',
      'hero.chipTop': 'Za darmo · Neural AI offline · Bez reklam',
      'hero.chipBottom': 'Niebo · Krzywe · Retusz · Karuzele 5 zdjęć',

      // Free ribbon
      'ribbon.1.title': 'Zawsze za darmo',
      'ribbon.1.desc': 'Bez abonamentu, kredytów i zablokowanych funkcji',
      'ribbon.2.title': 'Neural AI offline',
      'ribbon.2.desc': 'Real-ESRGAN i Zero-DCE nawet w trybie samolotowym',
      'ribbon.3.title': 'Zero śledzenia',
      'ribbon.3.desc': 'Bez kont, analityki, ciasteczek i reklam',
      'ribbon.4.title': 'Bez znaków wodnych',
      'ribbon.4.desc': 'Pełna rozdzielczość prosto do galerii',

      // Neural AI section
      'neural.kicker': 'Silnik Neural AI na urządzeniu',
      'neural.title': 'Cztery etapy prawdziwego AI działające prosto na Twoim telefonie',
      'neural.desc': 'Przełączaj w dowolnym momencie między błyskawicznym trybem <strong>Szybki DSP</strong> a pełnym potokiem <strong>Neural AI</strong> opartym na <strong>Google AI Edge LiteRT</strong> i <strong>ML Kit</strong> — w 100% za darmo i offline.',
      'neural.s1.pill': 'ML Kit',
      'neural.s1.title': 'Mapowanie twarzy i motywu',
      'neural.s1.desc': 'Analizuje ekspozycję sceny oraz wykrywa twarze, punkty orientacyjne i sylwetkę, aby chronić oczy, brwi, usta i włosy podczas retuszu.',
      'neural.s2.title': 'Odzyskiwanie HDR Zero-DCE',
      'neural.s2.desc': 'Sieć neuronowa dla zdjęć nocnych i trudnego światła buduje płynną mapę rozjaśniania cieni z naturalną ochroną świateł.',
      'neural.s3.title': 'Skalowanie Real-ESRGAN x4v3',
      'neural.s3.desc': 'Kafelkowe 4× powiększanie neuronowe z miękkim łączeniem usuwa szum kolorowy i czysto skaluje kadry aż do pełnego 4K.',
      'neural.s4.title': 'Ochrona natywnych detali',
      'neural.s4.desc': 'Fuzja częstotliwościowa zachowuje 100% ostrości rzęs, porów i tkanin na dużych zdjęciach (≥ 1100 px), korzystając z czystego odszumiania AI.',
      'neural.bar.title': 'Stabilne działanie na flagowcach i średniakach — nawet bez Wi-Fi',
      'neural.bar.desc': 'Modele działają przez LiteRT <strong>CompiledModel</strong> na deterministycznym silniku <strong>XNNPACK CPU</strong> — zero błędów sterowników GPU i zero kosztów chmury.',
      'neural.metric1': '<strong>Do 4608 px</strong> rozdzielczości roboczej',
      'neural.metric2': '<strong>6</strong> profili sceny',
      'neural.metric3': 'Przełącznik <strong>Szybki / Neural</strong>',

      // Sky enhancer section
      'sky.kicker': 'Nowość · Niebo i Chmury',
      'sky.title': 'Zamień płaskie niebo w dramatyczną złotą godzinę — offline',
      'sky.desc': 'Wybierz nastrój poniżej, aby podejrzeć 5 optycznych stylów nieba. W aplikacji wykrywanie horyzontu chroni góry, drzewa, jeziora i śnieg bez poświaty.',
      'sky.choose': 'Wybierz nastrój nieba',
      'sky.presetsCount': '5 profili optycznych',
      'sky.mood.off': 'Wył.',
      'sky.mood.day': 'Dzień',
      'sky.mood.drama': 'Dramat',
      'sky.mood.sunset': 'Zachód',
      'sky.mood.sunrise': 'Wschód',
      'sky.mood.evening': 'Wieczór',
      'sky.strength': 'Siła (Moc)',
      'sky.horizonLimit': 'Linia horyzontu (Hory.)',
      'sky.note': 'Kompaktowy pasek w <strong>Edycja → Detale → Niebo</strong> nie zasłania horyzontu. Zawiera dwuskalowe rzeźbienie chmur, odzyskiwanie przepaleń i półprzezroczystą szufladę podczas przesuwania.',

      // Before / After section
      'examples.kicker': 'Interaktywne Przed / Po',
      'examples.title': 'Zobacz, jak Neural AI i grading zmieniają prawdziwe zdjęcia',
      'examples.desc': 'Wybierz gotowy przepis poniżej, przeciągnij suwak Przed / Po i sprawdź dokładne wartości suwaków — za darmo i niedestrukcyjnie.',
      'examples.tab1.title': 'Portret w kawiarni',
      'examples.tab1.sub': 'Neural AI · Pipeta WB',
      'examples.tab2.title': 'Górskie jezioro HDR',
      'examples.tab2.sub': 'Niebo Zachód · Zero-DCE',
      'examples.tab3.title': 'Nocna ulica 35 mm',
      'examples.tab3.sub': 'Halacja · Ziarno',
      'examples.tab4.title': 'Klasyk ’78',
      'examples.tab4.sub': 'Krzywa tonalna · Analog',
      'examples.before': 'Przed',
      'examples.after': 'Po',
      'examples.hint': 'Przeciągnij suwak w lewo lub w prawo',
      'examples.openStudio': 'Otwórz w studiu ramek →',
      'examples.getApk': 'Pobierz APK',

      // Features bento section
      'features.kicker': '29 profesjonalnych narzędzi',
      'features.title': 'Wszystko, czego oczekują fotografowie — bez abonamentu',
      'features.desc': 'Przejrzyście podzielone na zakładki <strong>Portret</strong>, <strong>Światło</strong>, <strong>Kolor</strong> i <strong>Detale</strong> — plus histogram RGB na żywo, podwójne stuknięcie do resetu i zapisywane Akcje JSON.',
      'features.f1.title': 'Studio portretowe (7 narzędzi AI)',
      'features.f1.desc': 'Wybieraj między stylami <strong>Naturalny</strong>, <strong>Dramatyczny</strong> i <strong>Edytorial C&B</strong> — kontury ML Kit chronią oczy, brwi, rzęsy, usta i włosy.',
      'features.f2.title': 'Krzywa tonalna RGB, Grading 3-way i 8-kanałowy HSL',
      'features.f2.desc': 'Kształtuj kontrast w pełnoekranowym edytorze <strong>Krzywej tonalnej RGB</strong>, reguluj koła kolorów <strong>Cienie / Półtony / Światła</strong> oraz 8 pasm barw HSL.',
      'features.f3.title': 'Niebo i Chmury',
      'features.f3.desc': '5 optycznych nastrojów (<strong>Dzień</strong>, <strong>Dramat</strong>, <strong>Zachód</strong>, <strong>Wschód</strong>, <strong>Wieczór</strong>) z wykrywaniem horyzontu i rzeźbieniem chmur.',
      'features.f4.title': 'Pędzel korygujący',
      'features.f4.desc': 'Usuwaj kurz z matrycy, drobne niedoskonałości i rozpraszające punkty niedestrukcyjnymi stemplami z możliwością cofnięcia.',
      'features.f5.title': 'Maski liniowe (ND) i radialne',
      'features.f5.desc': 'Selektywne korekty z gestem obrotu i szczypania dwoma palcami, odwracaniem maski, podglądem prowadnic i pipetą balansu bieli.',
      'features.f6.title': 'Klimat analogowy i precyzyjne kadrowanie',
      'features.f6.desc': '<strong>Poświata halacji</strong>, <strong>Ziarno filmowe</strong>, <strong>Mikrokontrast</strong>, <strong>Usuwanie mgły</strong>, kadrowanie, obrót 90°, prostowanie ±25° i podział Przed / Po.',
      'features.looks.title': '12 filtrów kolorowych i czarno-białych z regulacją intensywności',
      'features.looks.desc': 'Gotowe emulacje klisz filmowych stworzone do łączenia z ulepszaniem Neural AI, Niebem i lokalnymi maskami.',

      // Frame studio section
      'studio.kicker': 'Interaktywne studio ramek',
      'studio.title': '28 szablonów ramek, 38 teł i 40 realnych naklejek — podgląd na żywo',
      'studio.desc': 'Przetestuj prawdziwe tła z aplikacji (w tym <strong>Fajerwerki</strong>, <strong>Światła koncertowe</strong>, <strong>Drogę Mleczną</strong>, <strong>Kocyki dziecięce</strong> i <strong>Mapę podróży</strong>), włączaj wycięte naklejki i testuj 8 czcionek podpisów.',
      'studio.samplePhoto': 'Przykładowe zdjęcie',
      'studio.shotsCount': '4 zdjęcia',
      'studio.templateLabel': 'Szablon ramki (28 pogrupowanych w aplikacji)',
      'studio.backdropsLabel': 'Fotorealistyczne tła (34 zdjęcia · 38 łącznie)',
      'studio.stickersLabel': 'Realistyczne naklejki (40 pogrupowanych w aplikacji)',
      'studio.tapToggle': 'Stuknij, aby przełączyć',
      'studio.captionLabel': 'Twój podpis',
      'studio.captionMeta': 'Działa na wszystkich szablonach',
      'studio.captionPlaceholder': 'Wpisz własny podpis pod zdjęciem...',
      'studio.fontLabel': 'Czcionka podpisu (8 wbudowanych)',
      'studio.fxLabel': 'Efekty świetlne i taśma',
      'studio.fxOptional': 'Opcjonalne',
      'studio.fx.tape': 'Taśma washi',
      'studio.fx.leak': 'Flara świetlna',
      'studio.fx.bokeh': 'Złote bokeh',
      'studio.stk.drink': 'Drink',
      'studio.stk.champagne': 'Szampan',
      'studio.stk.coffee': 'Kawa z sercem',
      'studio.stk.roseRed': 'Czerwona róża',
      'studio.stk.roseBlush': 'Różowa róża',
      'studio.stk.clover': 'Koniczyna 4-listna',
      'studio.stk.daisy': 'Stokrotka',
      'studio.stk.pansy': 'Bratek',
      'studio.stk.lotus': 'Kwiat lotosu',
      'studio.stk.discoBall': 'Kula disco',
      'studio.stk.compass': 'Kompas',
      'studio.stk.cameraRetro': 'Aparat 35 mm',
      'studio.stk.scallop': 'Muszla',
      'studio.stk.starfish': 'Rozgwiazda',
      'studio.stk.conch': 'Muszla spiralna',
      'studio.font.hand': 'Odręczna',
      'studio.font.type': 'Maszynowa',
      'studio.font.disp': 'Ozdobna',

      // Collages section
      'collages.kicker': 'Karuzele i kolaże',
      'collages.title': 'Do 5 różnych zdjęć w jednej płynnej karuzeli',
      'collages.desc': 'Twórz układy <strong>Pojedyncze (1×)</strong>, <strong>2 slajdy (3 ramki)</strong> lub <strong>3 slajdy (5 ramek)</strong> z osobnym wyborem zdjęcia w każdym okienku i podglądem pełnoekranowym.',
      'collages.c1.title': 'Karuzele 2- i 3-slajdowe',
      'collages.c1.desc': 'Wypełnij każdą ramkę innym zdjęciem przez systemowy wybór zdjęć — do 5 kadrów płynnie połączonych na slajdach.',
      'collages.c2.title': 'Tryptyk 3× i siatka 4 zdjęć',
      'collages.c2.desc': 'Asymetryczne układy redakcyjne z tłami takimi jak Fajerwerki, Koncertowe światła, Droga Mleczna, Kocyki, Mapa podróży czy Marmur.',
      'collages.c3.title': 'Fotobudka 4× i stykówka',
      'collages.c3.desc': 'Klasyczny pasek 4 ujęć i stykówka filmowa 35 mm z własnymi czcionkami, lakowymi pieczęciami i naklejkami.',

      // Privacy highlights section
      'privacy.kicker': 'Prywatność bez kompromisów',
      'privacy.title': 'Twoje zdjęcia nigdy nie opuszczają telefonu',
      'privacy.desc': 'Do zweryfikowania wprost w kodzie źródłowym i manifeście Androida — za darmo, open-source, zero serwerów, zero trackerów, zero reklam.',
      'privacy.li1': '<span class="check-dot" aria-hidden="true">✓</span> Brak uprawnienia <code>INTERNET</code> w AndroidManifest',
      'privacy.li2': '<span class="check-dot" aria-hidden="true">✓</span> Systemowy Android Photo Picker (do 5 zdjęć) — bez pełnego dostępu do galerii',
      'privacy.li3': '<span class="check-dot" aria-hidden="true">✓</span> W 100% lokalne LiteRT, ML Kit, Sky Enhancer, EXIF i zapis MediaStore',
      'privacy.li4': '<span class="check-dot" aria-hidden="true">✓</span> Otwarty kod Kotlin i Jetpack Compose (licencja MIT)',

      // Download CTA
      'download.version': 'Zawsze za darmo · Android 7.0+ (SDK 24–36)',
      'download.title': 'Profesjonalna edycja AI — bez płacenia ani grosza',
      'download.desc': 'Pobierz plik APK prosto z GitHub Releases lub zbuduj aplikację ze źródeł jedną komendą. Bez kont, subskrypcji i reklam.',
      'download.apkBtn': 'Pobierz najnowsze APK',
      'download.releasesBtn': 'Wszystkie wydania',
      'download.privacyBtn': 'Polityka prywatności',
      'download.chip1': '<strong>✓</strong> 100% za darmo',
      'download.chip2': '<strong>✓</strong> Neural AI offline',
      'download.chip3': '<strong>✓</strong> Zero reklam i znaków wodnych',
      'download.buildTitle': 'Zbuduj ze źródeł',
      'download.copy': 'Kopiuj',

      // Support section
      'support.kicker': 'Wesprzyj niezależny rozwój',
      'support.title': 'Wesprzyj projekt — niech aplikacja zostanie darmowa',
      'support.desc': 'PhotoEnhancer AI jest w 100% darmowy, bez reklam, śledzenia i kosztów chmury. Jeśli Ci się podoba, możesz dobrowolnie wesprzeć kolejne aktualizacje poniższymi adresami krypto. Adresy <strong>ETH</strong> i <strong>ALGO</strong> przyjmują też <strong>USDC</strong>.',
      'support.ethNote': 'Sieć EVM — przyjmuje też USDC',
      'support.algoNote': 'Sieć Algorand — przyjmuje też USDC (ASA)',
      'support.footerNote': 'Adresy portfeli ETH (EVM) i Algorand oraz kody QR są aktywne i przyjmują również USDC w swoich sieciach.',

      // Mobile sticky & Footer
      'mobile.sub': 'Za darmo · Neural AI offline · Zero reklam',
      'footer.copy': '© 2026 PhotoEnhancer AI · Darmowe i Open Source (MIT)',
      'footer.contact': 'Kontakt',

      // Privacy page full content
      'priv.title': 'Polityka prywatności',
      'priv.meta': 'PhotoEnhancer AI · Aktualizacja: grudzień 2026',
      'priv.intro': 'PhotoEnhancer AI jest darmową aplikacją zaprojektowaną z myślą o pełnej prywatności. Każda operacja edycji — ulepszanie Neural AI, przetwarzanie nieba i chmur, krzywa tonalna RGB, pędzel korygujący, retusz, gradacja kolorów, maski lokalne, wykrywanie twarzy i sylwetki oraz renderowanie ramek i karuzel — odbywa się wyłącznie lokalnie na Twoim telefonie z Androidem.',
      'priv.h1': '1. Zbieranie danych i użycie sieci',
      'priv.s1.li1': 'Aplikacja jest w pełni darmowa, nie wymaga konta, logowania ani subskrypcji.',
      'priv.s1.li2': 'Żadne zdjęcia, dane EXIF, przepisy edycji ani dane osobowe nie są wysyłane na zewnętrzne serwery.',
      'priv.s1.li3': 'Manifest aplikacji celowo <strong>nie deklaruje</strong> uprawnienia <code>INTERNET</code> — wszystko działa w 100% offline.',
      'priv.s1.li4': 'Aplikacja nie zawiera reklam, narzędzi analitycznych ani trackerów śledzących.',
      'priv.h2': '2. Uprawnienia Androida',
      'priv.s2.li1': '<strong>Android Photo Picker:</strong> zdjęcia (do 5 w kolażach i karuzelach) wybierasz przez bezpieczne okno systemowe bez szerokich uprawnień dostępu do galerii (<code>READ_MEDIA_IMAGES</code> / <code>READ_EXTERNAL_STORAGE</code>).',
      'priv.s2.li2': '<strong>Zapis do galerii:</strong> na Androidzie 10+ eksport używa bezpiecznego API <code>MediaStore</code>. Uprawnienie <code>WRITE_EXTERNAL_STORAGE</code> jest ograniczone wyłącznie do starszych systemów (Android 9 i starsze, <code>maxSdkVersion="28"</code>).',
      'priv.s2.li3': '<strong>FileProvider:</strong> udostępnianie zapisanego zdjęcia innym aplikacjom korzysta z tymczasowego, jednorazowego adresu URI.',
      'priv.h3': '3. Lokalny silnik Neural AI i funkcje offline',
      'priv.s3.p': '<strong>Google AI Edge LiteRT</strong> (modele Real-ESRGAN x4v3 i Zero-DCE HDR), <strong>Google ML Kit</strong> (wykrywanie twarzy i segmentacja sylwetki) oraz optyczny silnik <strong>Sky & Clouds Enhancer</strong> działają wyłącznie w lokalnej pamięci urządzenia (XNNPACK CPU). Dane EXIF (ogniskowa, przysłona, czas, ISO) są odczytywane jedynie na potrzeby opcjonalnej ramki EXIF i nigdy nie opuszczają urządzenia.',
      'priv.h4': '4. Przechowywanie plików, Akcje i usuwanie',
      'priv.s4.p': 'Zapisane ustawienia i własne Akcje pozostają w prywatnej pamięci aplikacji, chyba że sam wyeksportujesz je jako JSON. Gotowe zdjęcia zapisują się tylko wtedy, gdy stukniesz „Zapisz” — możesz je usunąć w dowolnym momencie w galerii lub odinstalowując aplikację.',
      'priv.h5': '5. Kontakt',
      'priv.s5.p': 'W sprawach prywatności lub kodu źródłowego napisz na: <a href="mailto:kujawamario@gmail.com" style="color: var(--amber-bright);">kujawamario@gmail.com</a>.',
    },
    en: {}
  };

  // Capture original English HTML/text once on load so switching back to EN is lossless.
  const captureOriginalEn = () => {
    TRANSLATIONS.en['meta.title'] = document.title;
    TRANSLATIONS.en['privacy.meta.title'] = document.title;

    document.querySelectorAll('[data-i18n]').forEach((el) => {
      const key = el.getAttribute('data-i18n');
      if (key && !(key in TRANSLATIONS.en)) {
        TRANSLATIONS.en[key] = el.textContent;
      }
    });
    document.querySelectorAll('[data-i18n-html]').forEach((el) => {
      const key = el.getAttribute('data-i18n-html');
      if (key && !(key in TRANSLATIONS.en)) {
        TRANSLATIONS.en[key] = el.innerHTML;
      }
    });
    document.querySelectorAll('[data-i18n-placeholder]').forEach((el) => {
      const key = el.getAttribute('data-i18n-placeholder');
      if (key && !(key in TRANSLATIONS.en)) {
        TRANSLATIONS.en[key] = el.getAttribute('placeholder') || '';
      }
    });
  };

  const detectDefaultLang = () => {
    try {
      const saved = localStorage.getItem(STORAGE_KEY);
      if (saved === 'pl' || saved === 'en') return saved;
    } catch { /* ignore storage errors */ }
    const navLang = (navigator.language || '').toLowerCase();
    return navLang.startsWith('pl') ? 'pl' : 'en';
  };

  let currentLang = detectDefaultLang();

  const applyTranslations = (lang) => {
    currentLang = lang === 'pl' ? 'pl' : 'en';
    document.documentElement.lang = currentLang;

    const dict = TRANSLATIONS[currentLang] || TRANSLATIONS.en;
    const isPrivacy = Boolean(document.querySelector('.doc-page'));
    const titleKey = isPrivacy ? 'privacy.meta.title' : 'meta.title';
    if (dict[titleKey]) document.title = dict[titleKey];

    document.querySelectorAll('[data-i18n]').forEach((el) => {
      const key = el.getAttribute('data-i18n');
      if (key && dict[key] !== undefined) el.textContent = dict[key];
    });
    document.querySelectorAll('[data-i18n-html]').forEach((el) => {
      const key = el.getAttribute('data-i18n-html');
      if (key && dict[key] !== undefined) el.innerHTML = dict[key];
    });
    document.querySelectorAll('[data-i18n-placeholder]').forEach((el) => {
      const key = el.getAttribute('data-i18n-placeholder');
      if (key && dict[key] !== undefined) el.setAttribute('placeholder', dict[key]);
    });

    document.querySelectorAll('[data-lang-btn]').forEach((btn) => {
      const active = btn.getAttribute('data-lang-btn') === currentLang;
      btn.classList.toggle('active', active);
      btn.setAttribute('aria-pressed', String(active));
    });

    window.dispatchEvent(new CustomEvent('pe-lang-change', { detail: { lang: currentLang } }));
  };

  const setLang = (lang) => {
    const next = lang === 'pl' ? 'pl' : 'en';
    try {
      localStorage.setItem(STORAGE_KEY, next);
    } catch { /* ignore */ }
    applyTranslations(next);
  };

  window.PhotoEnhancerI18n = {
    getLang: () => currentLang,
    setLang,
    t: (en, pl) => (currentLang === 'pl' ? pl : en),
  };

  captureOriginalEn();
  document.querySelectorAll('[data-lang-btn]').forEach((btn) => {
    btn.addEventListener('click', () => setLang(btn.getAttribute('data-lang-btn')));
  });
  applyTranslations(currentLang);
})();
