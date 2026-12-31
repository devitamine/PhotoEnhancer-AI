(() => {
  'use strict';

  const STORAGE_KEY = 'pe_lang';

  const TRANSLATIONS = {
    pl: {
      // Meta / page titles
      'meta.title': 'PhotoEnhancer AI — Atelier Neural AI offline i studio ramek',
      'privacy.meta.title': 'Polityka prywatności — PhotoEnhancer AI',

      // Header / nav
      'nav.gobo': 'Światło Gobo',
      'nav.neural': 'Neural AI',
      'nav.sky': 'Niebo',
      'nav.examples': 'Galeria',
      'nav.features': 'Narzędzia',
      'nav.studio': 'Ramki',
      'nav.support': 'Wsparcie',
      'nav.privacy': 'Prywatność',
      'nav.freeApk': 'Pobierz APK',
      'nav.backHome': '← Wróć na stronę główną',
      'nav.langAria': 'Wybierz język strony',

      // Hero
      'hero.eyebrow': 'Podgląd GPU na żywo · Pakiet Sylwester · Za darmo',
      'hero.title': 'Precyzyjna fotografia <em>Neural AI</em> — offline i na zawsze za darmo',
      'hero.lead': 'Spokojna ciemnia fotograficzna bez rozpraszaczy na Androida. Uruchamiaj <strong>Real-ESRGAN x4v3</strong>, <strong>Zero-DCE HDR</strong>, natychmiastowy <strong>podgląd GPU na żywo</strong>, fotorealistyczne <strong>światło okienne Gobo</strong>, optyczne <strong>Niebo i Chmury</strong> oraz studio analogowych ramek i kolaży — z <strong>zerowym wysyłaniem zdjęć w chmurę</strong>.',
      'hero.ctaDownload': 'Pobierz darmowe APK',
      'hero.ctaGobo': 'Nowości 2027',
      'hero.trust1': '✓ <strong>0 zł na zawsze</strong> — zero paywalli',
      'hero.trust2': '✓ <strong>Zero wysyłania</strong> zdjęć',
      'hero.trust3': '✓ <strong>Eksport 4K</strong> · bez znaku wodnego',
      'hero.stat1': 'powiększenie AI offline',
      'hero.stat2': 'podgląd GPU na żywo',
      'hero.stat3': 'tła / naklejki',
      'hero.stat4': 'materiały w kolażach',
      'hero.chipTop': '28 ramek · 8 materiałów · Sylwester 2027',
      'hero.chipBottom': 'Podgląd GPU · Real-ESRGAN · Zero-DCE',

      // 2027 Highlights
      'hl.kicker': 'Nowości · Edycja 2027',
      'hl.title': 'Zaprojektowana, by działać <em>błyskawicznie</em> i dotykowo',
      'hl.desc': 'Przełomowa płynność podglądu, materiały na każdym kolażu i ochrona edycji — bez abonamentów i czekania na chmurę.',
      'hl.c1.pill': 'Bez opóźnień',
      'hl.c1.title': 'Podgląd GPU na żywo',
      'hl.c1.desc': 'Natychmiastowa reakcja suwaków w stylu Snapseed: Ekspozycja, Jasność, Kontrast, Nasycenie, Temp., Odcień, Światła, Cienie i Czernie — pełna jakość przy zapisie.',
      'hl.c1.meta': 'Shader AGSL (API 33+) · Fallback ColorMatrix',
      'hl.c2.pill': 'Każdy kolaż',
      'hl.c2.title': '8 materiałów i kolory ramek',
      'hl.c2.desc': 'Bawełna, len, kraft, marmur, aksamit, złota folia i gładki papier z 10 kolorami w pojedynczych ramkach, polaroidach, fotobudce, kliszy 35 mm i karuzelach.',
      'hl.c2.meta': 'Auto kontrast napisów, ramek i perforacji',
      'hl.c3.pill': 'Sylwester 2027',
      'hl.c3.title': 'Pakiet sylwestrowy i własne tło',
      'hl.c3.desc': 'Nowe tła Szampańskie Złoto, Zimne Ognie i Granatowy Aksamit oraz 6 naklejek Art Deco 2027 — a także wgrywanie własnego zdjęcia jako tła ramki.',
      'hl.c3.meta': '42 tła · 46 naklejek · Własne zdjęcie',
      'hl.c4.pill': 'Dopracowany UX',
      'hl.c4.title': 'Ochrona wyjścia i aktualizacje',
      'hl.c4.desc': 'Okno potwierdzenia przed porzuceniem niezapisanej edycji, pełna kontrola tłumaczeń PL/EN oraz ciche sprawdzanie nowszych wydań na GitHubie.',
      'hl.c4.meta': 'Zero błędów offline · Bezpieczne linki HTTPS',

      // Free ribbon
      'ribbon.1.title': 'Zawsze za darmo',
      'ribbon.1.desc': 'Bez abonamentu, kredytów i zablokowanych narzędzi',
      'ribbon.2.title': 'Neural AI na urządzeniu',
      'ribbon.2.desc': 'Real-ESRGAN i Zero-DCE nawet w trybie samolotowym',
      'ribbon.3.title': 'Odchudzona aplikacja',
      'ribbon.3.desc': '67% mniejsze APK dzięki WebP i ABI — nadal w pełni offline',
      'ribbon.4.title': 'Czysty eksport 4K',
      'ribbon.4.desc': 'Pełna rozdzielczość prosto do galerii, zero znaków wodnych',

      // Gobo Window Light Studio
      'gobo.kicker': 'Nowość · Studio światła okiennego Gobo',
      'gobo.title': 'Rzeźb portrety <em>architektonicznym</em> światłem z okna',
      'gobo.desc': 'Nakładaj realistyczne żaluzje, łuki okienne, pasy i cienie liści wprost na zdjęcie. Działa na <strong>liniowym mnożeniu (Multiply)</strong>, <strong>separacji postaci ML Kit</strong>, ochronie <strong>głębokiej czerni</strong> i miękkiej masce pędzla.',
      'gobo.photo.portrait': 'Portret',
      'gobo.photo.landscape': 'Kadr',
      'gobo.photo.night': 'Noc',
      'gobo.tag.multiply': 'Liniowy Multiply',
      'gobo.tag.guard': 'Ochrona czerni',
      'gobo.tag.mask': 'Maska pędzla · 160 pociągnięć',
      'gobo.patternLabel': 'Wzór projekcji',
      'gobo.patternsCount': '7 optycznych + Brak',
      'gobo.p.off': 'Brak',
      'gobo.p.blinds': 'Żaluzje',
      'gobo.p.window': 'Okno',
      'gobo.p.louvers': 'Pasy',
      'gobo.p.beam': 'Smuga',
      'gobo.p.leaves': 'Liście',
      'gobo.p.lattice': 'Kratka',
      'gobo.p.arch': 'Łuk',
      'gobo.toneLabel': 'Temperatura światła',
      'gobo.t.golden': 'Złote',
      'gobo.t.daylight': 'Dzienne',
      'gobo.t.sunset': 'Zachód',
      'gobo.t.moonlight': 'Księżyc',
      'gobo.t.tungsten': 'Studio',
      'gobo.scopeLabel': 'Płaszczyzna głębi (ML Kit)',
      'gobo.scopeHint': 'Przesunięcie fazy w aplikacji',
      'gobo.s.all': 'Wszystko',
      'gobo.s.bg': 'Tło',
      'gobo.s.subject': 'Osoba',
      'gobo.sl.intensity': 'Siła',
      'gobo.sl.softness': 'Rozmycie',
      'gobo.sl.multiply': 'Mnożenie',
      'gobo.sl.scale': 'Rozmiar',
      'gobo.sl.angle': 'Kąt',
      'gobo.sl.shiftX': 'Poz. X',
      'gobo.sl.shiftY': 'Poz. Y',
      'gobo.f1.title': 'Ochrona głębokiej czerni',
      'gobo.f1.desc': 'Zero mlecznej mgły na czarnych ubraniach i cieniach — światło skaluje się naturalnie z luminancją sceny.',
      'gobo.f2.title': 'Miękka maska pędzla',
      'gobo.f2.desc': 'Wymazuj lub przywracaj światło z twarzy, oczu i detali z regulacją rozmiaru, cofaniem i gestem pinch-to-zoom.',
      'gobo.f3.title': 'Separacja postaci od tła',
      'gobo.f3.desc': 'ML Kit Selfie Segmentation oddziela pierwszy plan z subtelnym przesunięciem fazy cienia dla głębi 3D.',
      'gobo.f4.title': 'Auto-wykrywanie C&B',
      'gobo.f4.desc': 'Automatycznie rozpoznaje zdjęcia czarno-białe, zachowując czyste srebrne tony, oraz ugina pasy według jasności.',

      // Neural AI section
      'neural.kicker': 'Silnik Neural AI na urządzeniu',
      'neural.title': 'Cztery etapy neuronowe działające <em>cicho</em> na telefonie',
      'neural.desc': 'Przełączaj w każdej chwili między błyskawicznym <strong>Szybkim DSP</strong> a pełnym potokiem <strong>Neural AI</strong> opartym na <strong>Google AI Edge LiteRT</strong> i <strong>ML Kit</strong> — w 100% za darmo, offline i w lekkim <strong>APK 64 MB</strong> (zamiast 196 MB).',
      'neural.s1.title': 'Mapowanie twarzy i motywu',
      'neural.s1.desc': 'Analizuje ekspozycję oraz wykrywa twarze, kontury i sylwetkę, aby chronić oczy, usta i włosy oraz zasilać głębię światła Gobo.',
      'neural.s2.title': 'Odzyskiwanie HDR Zero-DCE',
      'neural.s2.desc': 'Sieć dla trudnego światła buduje płynną mapę rozjaśniania cieni z naturalną ochroną jasnych partii obrazu.',
      'neural.s3.title': 'Skalowanie Real-ESRGAN x4v3',
      'neural.s3.desc': 'Kafelkowe 4× powiększanie neuronowe usuwa szum kolorowy w gładkich obszarach i skaluje kadry aż do pełnego 4K.',
      'neural.s4.title': 'Ochrona natywnych detali',
      'neural.s4.desc': 'Fuzja częstotliwościowa zachowuje 100% ostrości rzęs, porów i tkanin (≥ 1100 px), korzystając z czystego odszumiania AI.',
      'neural.bar.title': 'Zaprojektowane dla stabilności — działa bez Wi-Fi',
      'neural.bar.desc': 'Modele działają przez LiteRT <strong>CompiledModel</strong> na deterministycznym silniku <strong>XNNPACK CPU</strong> — zero błędów sterowników GPU i zero kosztów chmury.',
      'neural.metric1': '<strong>4608 px</strong> rozdzielczości roboczej',
      'neural.metric2': '<strong>6</strong> profili sceny',
      'neural.metric3': '<strong>64 MB</strong> debug · ~35–40 MB release',

      // Sky enhancer section
      'sky.kicker': 'Optyczne Niebo i Chmury',
      'sky.title': 'Zamień płaskie niebo w <em>filmową</em> złotą godzinę',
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
      'sky.note': 'Kompaktowy pasek w <strong>Edycja → Detale → Niebo</strong> nie zasłania horyzontu. Zawiera dwuskalowe rzeźbienie chmur, odzyskiwanie przepaleń i półprzezroczyste przesuwanie.',

      // Before / After section
      'examples.kicker': 'Galeria Przed / Po',
      'examples.title': 'Prawdziwe kadry przemienione <em>precyzyjnym</em> gradingiem',
      'examples.desc': 'Wybierz gotowy przepis, przeciągnij suwak i sprawdź dokładne wartości — za darmo, offline i niedestrukcyjnie.',
      'examples.tab1.title': 'Portret w kawiarni',
      'examples.tab1.sub': 'Światło Gobo · Pipeta WB',
      'examples.tab2.title': 'Górskie jezioro HDR',
      'examples.tab2.sub': 'Niebo Zachód · Zero-DCE',
      'examples.tab3.title': 'Nocna ulica 35 mm',
      'examples.tab3.sub': 'Halacja · Ziarno',
      'examples.tab4.title': 'Klasyk ’78',
      'examples.tab4.sub': 'Krzywa tonalna · Datownik',
      'examples.before': 'Przed',
      'examples.after': 'Po',
      'examples.hint': 'Przeciągnij suwak w lewo lub w prawo',
      'examples.openStudio': 'Otwórz w studiu ramek →',
      'examples.getApk': 'Pobierz APK',

      // Features bento section
      'features.kicker': '30+ profesjonalnych narzędzi',
      'features.title': 'Każdy suwak ciemni — bez <em>ani jednego</em> abonamentu',
      'features.desc': 'Przejrzyście poukładane w zakładkach <strong>Portret</strong>, <strong>Światło</strong>, <strong>Kolor</strong> i <strong>Detale</strong> — plus histogram RGB na żywo, reset podwójnym stuknięciem i eksport Akcji JSON.',
      'features.f1.title': 'Studio portretowe (7 narzędzi AI)',
      'features.f1.desc': 'Wybieraj między stylami <strong>Naturalny</strong>, <strong>Dramatyczny</strong> i <strong>Edytorial C&B</strong> — kontury ML Kit chronią oczy, brwi, rzęsy, usta i włosy.',
      'features.f2.title': 'Krzywa tonalna RGB, Grading 3-way i 8-kanałowy HSL',
      'features.f2.desc': 'Kształtuj kontrast w pełnoekranowym edytorze <strong>Krzywej tonalnej RGB</strong>, reguluj koła kolorów <strong>Cienie / Półtony / Światła</strong> oraz 8 pasm barw HSL.',
      'features.fGobo.title': 'Światło okienne Gobo',
      'features.fGobo.desc': '7 architektonicznych wzorów, 5 barw, liniowe mnożenie <strong>Multiply</strong>, ochrona głębokiej czerni, auto C&B i maska pędzla.',
      'features.f3.title': 'Niebo i Chmury',
      'features.f3.desc': '5 optycznych nastrojów (<strong>Dzień</strong>, <strong>Dramat</strong>, <strong>Zachód</strong>, <strong>Wschód</strong>, <strong>Wieczór</strong>) z wykrywaniem horyzontu i rzeźbieniem chmur.',
      'features.f4.title': 'Pędzel korygujący',
      'features.f4.desc': 'Usuwaj kurz z matrycy, drobne niedoskonałości i rozpraszające punkty niedestrukcyjnymi stemplami z możliwością cofnięcia.',
      'features.f6.title': 'Analog, maski i kadrowanie',
      'features.f6.desc': '<strong>Poświata halacji</strong>, <strong>Ziarno filmowe</strong>, maski liniowe (ND) i radialne, pipeta WB, obrót 90° i prostowanie horyzontu ±25°.',
      'features.looks.title': '12 filtrów kolorowych i czarno-białych z regulacją intensywności',
      'features.looks.desc': 'Gotowe emulacje klisz filmowych stworzone do łączenia z Neural AI, światłem Gobo, Niebem i lokalnymi maskami.',

      // Frame studio section
      'studio.kicker': 'Interaktywne atelier ramek',
      'studio.title': '28 ramek, 10 kolorów papieru, cień i <em>analogowy</em> datownik',
      'studio.desc': 'Podglądaj prawdziwe tła (m.in. <strong>Fajerwerki</strong>, <strong>Sylwester 2027</strong>, <strong>Drogę Mleczną</strong> i <strong>Marmur</strong>), zmieniaj 8 materiałów i kolorów papieru, reguluj cień (0–180%), włączaj datownik kwarcowy i dokładaj 46 naklejek.',
      'studio.samplePhoto': 'Przykładowe zdjęcie',
      'studio.shotsCount': '4 zdjęcia',
      'studio.templateLabel': 'Szablon ramki (28 w grupach · 11 kolaży)',
      'studio.materialLabel': 'Materiał ramki (8 faktur papieru)',
      'studio.paperLabel': 'Kolor papieru ramki (10 odcieni)',
      'studio.shadowLabel': 'Intensywność cienia ramki (0%–180%)',
      'studio.dateLabel': 'Analogowy datownik kwarcowy',
      'studio.dateMeta': '4 style · auto EXIF',
      'studio.date.off': 'Wył.',
      'studio.date.orange': '’94 Pomarańcz',
      'studio.date.amber': 'LED Bursztyn',
      'studio.date.red': 'Klasyczna Czerwień',
      'studio.date.white': 'Minimal Biel',
      'studio.backdropsLabel': 'Fotorealistyczne tła (42 łącznie · Sylwester i własne)',
      'studio.stickersLabel': 'Wycięte naklejki (46 w grupach)',
      'studio.tapToggle': 'Stuknij, aby przełączyć',
      'studio.captionLabel': 'Twój podpis',
      'studio.captionMeta': 'Działa na wszystkich szablonach',
      'studio.captionPlaceholder': 'Wpisz własny podpis pod zdjęciem...',
      'studio.fontLabel': 'Czcionka podpisu (8 wbudowanych)',
      'studio.fxLabel': 'Taśma i akcenty świetlne',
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
      'collages.kicker': '11 kolaży i karuzel',
      'collages.title': 'Do 5 różnych zdjęć w jednej <em>płynnej</em> karuzeli',
      'collages.desc': 'Twórz układy <strong>Pojedyncze (1×)</strong>, <strong>2 slajdy (3 ramki)</strong> lub <strong>3 slajdy (5 ramek)</strong> oraz <strong>6 nowych kolaży podwójnych i edytorialowych</strong> z osobnym wyborem zdjęcia w każdym okienku.',
      'collages.c1.title': 'Karuzele 2- i 3-slajdowe',
      'collages.c1.desc': 'Wypełnij każdą ramkę innym zdjęciem przez systemowy wybór zdjęć — do 5 kadrów płynnie połączonych na slajdach.',
      'collages.c2.title': 'Podwójne ramki i tryptyki',
      'collages.c2.desc': 'Asymetryczne układy redakcyjne z 8 materiałami ramek, 10 kolorami papieru, regulowanym cieniem i 42 tłami studyjnymi.',
      'collages.c3.title': 'Retro media, fotobudka i stykówka',
      'collages.c3.desc': 'Pięć szablonów retro mediów, pasek 4 ujęć i stykówka 35 mm z datownikiem kwarcowym i lakowymi pieczęciami.',

      // Privacy highlights section
      'privacy.kicker': 'Prywatność i architektura',
      'privacy.title': 'Twoje negatywy <em>nigdy</em> nie opuszczają telefonu',
      'privacy.desc': 'Do zweryfikowania wprost w otwartym kodzie i manifeście Androida — teraz 67% lżejsza aplikacja dzięki WebP, ABI i R8, bez utraty ani jednego modelu AI offline.',
      'privacy.li1': '<span class="check-dot" aria-hidden="true">✓</span> <code>INTERNET</code> wyłącznie do cichego sprawdzania aktualizacji na GitHubie',
      'privacy.li2': '<span class="check-dot" aria-hidden="true">✓</span> Systemowy Photo Picker — bez szerokiego dostępu do galerii',
      'privacy.li3': '<span class="check-dot" aria-hidden="true">✓</span> Lekkie APK 64 MB (−67%), ~35–40 MB release — 100% modeli offline',
      'privacy.li4': '<span class="check-dot" aria-hidden="true">✓</span> Otwarty kod Kotlin i Jetpack Compose (licencja MIT)',

      // Download CTA
      'download.version': 'Zawsze za darmo · Android 7.0+ (SDK 24–36)',
      'download.title': 'Flagowa ciemnia — bez <em>subskrypcji</em>',
      'download.desc': 'Pobierz lekkie APK prosto z GitHub Releases lub zbuduj ze źródeł jedną komendą. Bez kont, śledzenia i reklam.',
      'download.apkBtn': 'Pobierz najnowsze APK',
      'download.releasesBtn': 'Wszystkie wydania',
      'download.privacyBtn': 'Polityka prywatności',
      'download.chip1': '<strong>✓</strong> 100% za darmo',
      'download.chip2': '<strong>✓</strong> Światło Gobo i Neural AI offline',
      'download.chip3': '<strong>✓</strong> APK 64 MB · zero znaków wodnych',
      'download.buildTitle': 'Zbuduj ze źródeł',
      'download.copy': 'Kopiuj',

      // Support section
      'support.kicker': 'Mecenat projektu',
      'support.title': 'Pomóż utrzymać niezależne narzędzie <em>darmowym</em>',
      'support.desc': 'PhotoEnhancer AI nie ma reklam, śledzenia ani kosztów chmury. Jeśli ułatwia Ci pracę ze zdjęciami, możesz dobrowolnie wesprzeć rozwój projektu. Adresy <strong>ETH</strong> i <strong>ALGO</strong> przyjmują też <strong>USDC</strong>.',
      'support.ethNote': 'Sieć EVM — przyjmuje też USDC',
      'support.algoNote': 'Sieć Algorand — przyjmuje też USDC (ASA)',
      'support.footerNote': 'Adresy portfeli ETH (EVM) i Algorand oraz kody QR są aktywne i przyjmują również USDC w swoich sieciach.',

      // Mobile sticky & Footer
      'mobile.sub': 'Za darmo · 64 MB Offline AI · Zero reklam',
      'footer.copy': '© 2027 PhotoEnhancer AI · Darmowe i Open Source (MIT)',
      'footer.contact': 'Kontakt',

      // Privacy page full content
      'priv.title': 'Polityka prywatności',
      'priv.meta': 'PhotoEnhancer AI · Aktualizacja: grudzień 2026',
      'priv.intro': 'PhotoEnhancer AI jest darmową aplikacją zaprojektowaną z myślą o pełnej prywatności. Każda operacja edycji — ulepszanie Neural AI, światło okienne Gobo z maską pędzla, przetwarzanie nieba i chmur, krzywa tonalna RGB, pędzel korygujący, retusz, gradacja kolorów, wykrywanie twarzy i sylwetki oraz renderowanie ramek, datownika i karuzel — odbywa się wyłącznie lokalnie na Twoim telefonie z Androidem.',
      'priv.h1': '1. Zbieranie danych i użycie sieci',
      'priv.s1.li1': 'Aplikacja jest w pełni darmowa, nie wymaga konta, logowania ani subskrypcji.',
      'priv.s1.li2': 'Żadne zdjęcia, dane EXIF, przepisy edycji ani dane osobowe nie są wysyłane na zewnętrzne serwery.',
      'priv.s1.li3': 'Uprawnienie <code>INTERNET</code> służy <strong>wyłącznie</strong> do cichego sprawdzania nowszych wydań na GitHub Releases przy starcie — cała obróbka zdjęć działa w 100% offline i bez komunikatów o błędach przy braku sieci.',
      'priv.s1.li4': 'Aplikacja nie zawiera reklam, narzędzi analitycznych ani trackerów śledzących.',
      'priv.h2': '2. Uprawnienia Androida',
      'priv.s2.li1': '<strong>Android Photo Picker:</strong> zdjęcia (do 5 w kolażach i karuzelach) wybierasz przez bezpieczne okno systemowe bez szerokich uprawnień dostępu do galerii (<code>READ_MEDIA_IMAGES</code> / <code>READ_EXTERNAL_STORAGE</code>).',
      'priv.s2.li2': '<strong>Zapis do galerii:</strong> na Androidzie 10+ eksport używa bezpiecznego API <code>MediaStore</code>. Uprawnienie <code>WRITE_EXTERNAL_STORAGE</code> jest ograniczone wyłącznie do starszych systemów (Android 9 i starsze, <code>maxSdkVersion="28"</code>).',
      'priv.s2.li3': '<strong>FileProvider:</strong> udostępnianie zapisanego zdjęcia innym aplikacjom korzysta z tymczasowego, jednorazowego adresu URI.',
      'priv.h3': '3. Lokalny silnik Neural AI i funkcje offline',
      'priv.s3.p': '<strong>Google AI Edge LiteRT</strong> (modele Real-ESRGAN x4v3 i Zero-DCE HDR), <strong>Google ML Kit</strong> (wykrywanie twarzy i segmentacja sylwetki), silnik <strong>Gobo Window Light</strong> oraz <strong>Sky & Clouds Enhancer</strong> działają wyłącznie w lokalnej pamięci urządzenia (XNNPACK CPU). Dane EXIF (ogniskowa, przysłona, czas, ISO, data) są odczytywane jedynie na potrzeby opcjonalnej ramki EXIF i datownika kwarcowego i nigdy nie opuszczają urządzenia.',
      'priv.h4': '4. Przechowywanie plików, Akcje i usuwanie',
      'priv.s4.p': 'Zapisane ustawienia i własne Akcje pozostają w prywatnej pamięci aplikacji, chyba że sam wyeksportujesz je jako JSON. Gotowe zdjęcia zapisują się tylko wtedy, gdy stukniesz „Zapisz” — możesz je usunąć w dowolnym momencie w galerii lub odinstalowując aplikację.',
      'priv.h5': '5. Kontakt',
      'priv.s5.p': 'W sprawach prywatności lub kodu źródłowego napisz na: <a href="mailto:kujawamario@gmail.com" style="color: var(--champagne-bright);">kujawamario@gmail.com</a>.',
    },
    en: {}
  };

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
    } catch { /* ignore */ }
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
    try { localStorage.setItem(STORAGE_KEY, next); } catch { /* ignore */ }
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
