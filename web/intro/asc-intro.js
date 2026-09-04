/*!
 * Advanced Shooting Center — animacja powitalna (intro)
 * Nakladka z filmem odtwarzana przy wejsciu na strzelnicadomaniow.pl
 *
 * Uzycie (w sekcji <head>):
 *   <link rel="stylesheet" href="/intro/asc-intro.css">
 *   <script src="/intro/asc-intro.js"></script>
 *
 * Konfiguracja (opcjonalnie, PRZED zaladowaniem skryptu):
 *   <script>window.ASC_INTRO_CONFIG = { frequency: 'daily' };</script>
 */
(function () {
  'use strict';

  var script = document.currentScript;

  var defaults = {
    // Katalog z plikami wideo. Domyslnie: podkatalog assets/ obok tego skryptu.
    basePath: null,
    videoFull: 'intro.mp4',
    videoLight: 'intro-640.mp4',
    poster: 'intro-poster.jpg',

    // 'session' — raz na wizyte, 'daily' — raz na dobe, 'always' — za kazdym razem
    frequency: 'session',
    repeatAfterHours: 24,

    // Lista sciezek, na ktorych intro ma dzialac, np. ['/']. null = cala strona.
    paths: null,

    showSkip: true,
    showSound: true,
    showProgress: true,

    skipLabel: 'Pomiń',
    soundOnLabel: 'Włącz dźwięk',
    soundOffLabel: 'Wycisz',
    ariaLabel: 'Animacja powitalna',

    // Jesli wideo nie ruszy w tym czasie, nakladka znika i strona sie pokazuje.
    startTimeoutMs: 3500,
    // Twardy limit — nakladka nigdy nie wisi dluzej niz tyle.
    maxDurationMs: 12000,
    fadeMs: 700,

    respectReducedMotion: true,
    skipForBots: true,
    storageKey: 'ascIntroSeen'
  };

  var cfg = defaults;
  var custom = window.ASC_INTRO_CONFIG;
  if (custom && typeof custom === 'object') {
    cfg = {};
    for (var k in defaults) { if (Object.prototype.hasOwnProperty.call(defaults, k)) cfg[k] = defaults[k]; }
    for (var c in custom) { if (Object.prototype.hasOwnProperty.call(custom, c)) cfg[c] = custom[c]; }
  }

  if (!cfg.basePath) {
    try {
      cfg.basePath = new URL('assets/', script && script.src ? script.src : location.href).href;
    } catch (e) {
      cfg.basePath = 'assets/';
    }
  }
  if (cfg.basePath.charAt(cfg.basePath.length - 1) !== '/') cfg.basePath += '/';

  // Nazwy plikow sa doklejane do basePath, ale adres absolutny (CDN, inna
  // domena, data:) zostawiamy bez zmian.
  function resolve(name) {
    return /^(?:[a-z][a-z0-9+.-]*:|\/\/|\/)/i.test(name) ? name : cfg.basePath + name;
  }

  /* --- Pamiec (bezpieczna w trybie prywatnym) ---------------------------- */

  function store(kind, key, value) {
    try {
      var s = kind === 'session' ? window.sessionStorage : window.localStorage;
      if (!s) return null;
      if (value === undefined) return s.getItem(key);
      s.setItem(key, value);
      return value;
    } catch (e) {
      return null;
    }
  }

  function alreadySeen() {
    if (cfg.frequency === 'always') return false;
    if (cfg.frequency === 'daily') {
      var ts = parseInt(store('local', cfg.storageKey) || '0', 10);
      if (!ts) return false;
      return Date.now() - ts < cfg.repeatAfterHours * 3600 * 1000;
    }
    return store('session', cfg.storageKey) === '1';
  }

  function markSeen() {
    if (cfg.frequency === 'daily') store('local', cfg.storageKey, String(Date.now()));
    else store('session', cfg.storageKey, '1');
  }

  /* --- Czy w ogole pokazywac? -------------------------------------------- */

  var query = String(location.search || '');
  var forced = /[?&]intro=1\b/.test(query);

  function shouldRun() {
    if (forced) return true;
    if (/[?&]nointro\b/.test(query)) return false;
    if (!('IntersectionObserver' in window)) return false; // bardzo stara przegladarka
    if (cfg.skipForBots &&
        /bot|crawler|crawling|spider|slurp|bingpreview|lighthouse|headless|pagespeed|gtmetrix/i
          .test(navigator.userAgent || '')) return false;
    if (cfg.respectReducedMotion && window.matchMedia &&
        window.matchMedia('(prefers-reduced-motion: reduce)').matches) return false;
    if (cfg.paths && cfg.paths.length &&
        cfg.paths.indexOf(location.pathname.replace(/\/+$/, '') || '/') === -1) return false;
    if (alreadySeen()) return false;
    return true;
  }

  if (!shouldRun()) return;

  /* --- Wybor pliku wideo -------------------------------------------------- */

  function pickSource() {
    var conn = navigator.connection || navigator.mozConnection || navigator.webkitConnection;
    var slow = !!(conn && (conn.saveData || /(^|-)(2g|3g)$/.test(conn.effectiveType || '')));
    var narrow = Math.min(window.innerWidth || 0, window.innerHeight || 0) <= 520;
    return resolve(slow || narrow ? cfg.videoLight : cfg.videoFull);
  }

  /* --- Budowa nakladki ---------------------------------------------------- */

  // Style krytyczne — na wypadek gdyby arkusz CSS jeszcze sie nie zaladowal,
  // ekran i tak jest czarny, bez mignieca tresci strony.
  var critical = document.createElement('style');
  critical.textContent =
    '.asc-intro{position:fixed;inset:0;z-index:2147483000;background:#000;' +
    'display:flex;align-items:center;justify-content:center}' +
    '.asc-intro__video{width:100%;height:100%;object-fit:contain;background:#000}' +
    '.asc-intro-lock,.asc-intro-lock body{overflow:hidden!important}' +
    '.asc-intro-boot{background:#000!important}' +
    '.asc-intro-boot body{visibility:hidden!important}';
  // Wstawiane na poczatku <head>, zeby wlasciwy arkusz asc-intro.css mogl je nadpisac.
  var head = document.head || document.documentElement;
  head.insertBefore(critical, head.firstChild);

  var overlay = document.createElement('div');
  overlay.className = 'asc-intro';
  overlay.setAttribute('role', 'dialog');
  overlay.setAttribute('aria-modal', 'true');
  overlay.setAttribute('aria-label', cfg.ariaLabel);
  overlay.tabIndex = -1;

  var video = document.createElement('video');
  video.className = 'asc-intro__video';
  video.src = pickSource();
  video.poster = resolve(cfg.poster);
  video.muted = true;
  video.defaultMuted = true;
  video.autoplay = true;
  video.playsInline = true;
  video.preload = 'auto';
  video.setAttribute('muted', '');
  video.setAttribute('autoplay', '');
  video.setAttribute('playsinline', '');
  video.setAttribute('webkit-playsinline', '');
  video.setAttribute('disablepictureinpicture', '');
  video.setAttribute('aria-hidden', 'true');
  overlay.appendChild(video);

  var vignette = document.createElement('div');
  vignette.className = 'asc-intro__vignette';
  overlay.appendChild(vignette);

  var buttons = [];

  var skipBtn = null;
  if (cfg.showSkip) {
    skipBtn = document.createElement('button');
    skipBtn.type = 'button';
    skipBtn.className = 'asc-intro__btn asc-intro__skip';
    skipBtn.textContent = cfg.skipLabel;
    skipBtn.addEventListener('click', function () { close('skip'); });
    overlay.appendChild(skipBtn);
    buttons.push(skipBtn);
  }

  var soundBtn = null;
  if (cfg.showSound) {
    soundBtn = document.createElement('button');
    soundBtn.type = 'button';
    soundBtn.className = 'asc-intro__btn asc-intro__sound';
    soundBtn.textContent = cfg.soundOnLabel;
    soundBtn.addEventListener('click', function () {
      video.muted = !video.muted;
      if (!video.muted) { video.volume = 0.85; var p = video.play(); if (p && p.catch) p.catch(function () {}); }
      soundBtn.textContent = video.muted ? cfg.soundOnLabel : cfg.soundOffLabel;
    });
    overlay.appendChild(soundBtn);
    buttons.push(soundBtn);
  }

  var bar = null;
  if (cfg.showProgress) {
    var progress = document.createElement('div');
    progress.className = 'asc-intro__progress';
    bar = document.createElement('div');
    bar.className = 'asc-intro__progress-bar';
    progress.appendChild(bar);
    overlay.appendChild(progress);
  }

  var root = document.documentElement;
  var previousFocus = document.activeElement;
  var closed = false;
  var startTimer = null;
  var maxTimer = null;

  /* --- Sterowanie --------------------------------------------------------- */

  function onKeyDown(e) {
    if (e.key === 'Escape' || e.key === 'Esc') { close('escape'); return; }
    if (e.key !== 'Tab' || !buttons.length) return;
    // Prosta pulapka fokusa — Tab krazy tylko po przyciskach nakladki.
    e.preventDefault();
    var i = buttons.indexOf(document.activeElement);
    var next = i === -1 ? (e.shiftKey ? buttons.length - 1 : 0) : (e.shiftKey ? i - 1 : i + 1);
    if (next < 0) next = buttons.length - 1;
    if (next >= buttons.length) next = 0;
    buttons[next].focus();
  }

  function close(reason) {
    if (closed) return;
    closed = true;
    clearTimeout(startTimer);
    clearTimeout(maxTimer);
    document.removeEventListener('keydown', onKeyDown, true);
    root.classList.remove('asc-intro-boot');
    markSeen();
    try { video.pause(); } catch (e) {}
    overlay.classList.add('is-leaving');
    window.setTimeout(function () {
      if (overlay.parentNode) overlay.parentNode.removeChild(overlay);
      root.classList.remove('asc-intro-lock');
      if (previousFocus && previousFocus.focus) { try { previousFocus.focus(); } catch (e) {} }
      document.dispatchEvent(new CustomEvent('asc-intro:closed', { detail: { reason: reason } }));
    }, cfg.fadeMs);
  }

  function onStarted() {
    clearTimeout(startTimer);
    overlay.classList.add('is-ready');
    markSeen();
  }

  video.addEventListener('playing', onStarted, { once: true });
  video.addEventListener('ended', function () { close('ended'); });
  video.addEventListener('error', function () { close('error'); });

  if (bar) {
    video.addEventListener('timeupdate', function () {
      if (!video.duration || !isFinite(video.duration)) return;
      bar.style.width = Math.min(100, (video.currentTime / video.duration) * 100) + '%';
    });
  }

  /* --- Montaz ------------------------------------------------------------- */

  // Nakladka musi trafic do <body>, a skrypt bywa wpiety w <head>, gdy <body>
  // jeszcze nie istnieje. Do czasu montazu tresc strony jest ukryta klasa
  // 'asc-intro-boot' — dzieki temu nie mignie przed animacja.
  root.classList.add('asc-intro-boot');
  var bootGuard = window.setTimeout(unboot, 3000);

  function unboot() {
    clearTimeout(bootGuard);
    root.classList.remove('asc-intro-boot');
  }

  function mount() {
    try {
      document.body.appendChild(overlay);
      root.classList.add('asc-intro-lock');
    } finally {
      unboot();
    }
    start();
  }

  function start() {
    document.addEventListener('keydown', onKeyDown, true);
    // Fokus laduje na nakladce (nie na przycisku), zeby nie podswietlac go od razu.
    try { overlay.focus({ preventScroll: true }); } catch (e) {}

    // Zabezpieczenia: film sie nie uruchomil albo trwa dluzej niz zaklada limit.
    startTimer = window.setTimeout(function () { close('timeout'); }, cfg.startTimeoutMs);
    maxTimer = window.setTimeout(function () { close('max-duration'); }, cfg.maxDurationMs);

    var playPromise = video.play();
    if (playPromise && playPromise.catch) {
      playPromise.catch(function () { close('autoplay-blocked'); });
    }
  }

  (function waitForBody() {
    if (closed) { unboot(); return; }
    if (document.body) { mount(); return; }
    if (window.requestAnimationFrame) window.requestAnimationFrame(waitForBody);
    else window.setTimeout(waitForBody, 16);
  })();

  // Udostepnione na wypadek wlasnych przyciskow typu "obejrzyj ponownie".
  window.ascIntro = { close: close, element: overlay, video: video, config: cfg };
})();
