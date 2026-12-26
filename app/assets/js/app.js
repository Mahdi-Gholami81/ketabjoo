/* ===== Ketabjoo — UI logic ===== */
(() => {
  'use strict';

  /* ---------- version and project (keep in step with android/app/build.gradle.kts) ---------- */
  const APP_VERSION = '1.2.0';
  const GITHUB = {
    repo: 'https://github.com/Mahdi-Gholami81/ketabjoo',
    releases: 'https://github.com/Mahdi-Gholami81/ketabjoo/releases',
    issues: 'https://github.com/Mahdi-Gholami81/ketabjoo/issues',
    latestApi: 'https://api.github.com/repos/Mahdi-Gholami81/ketabjoo/releases/latest',
  };

  /* how many rows per page; the next pages arrive while scrolling */
  const PAGE_SIZE = 20;

  const $ = (id) => document.getElementById(id);
  const els = {
    modeBadge: $('modeBadge'), hero: $('hero'), form: $('searchForm'),
    searchWrap: $('searchWrap'), suggest: $('suggest'), query: $('queryInput'), btnSearch: $('btnSearch'),
    btnClear: $('btnClear'),
    btnFilters: $('btnFilters'), advancedPanel: $('advancedPanel'),
    locationHint: $('locationHint'), locationHintTitle: $('locationHintTitle'),
    btnLocationChange: $('btnLocationChange'), btnLocationConfirm: $('btnLocationConfirm'),
    btnApplyFilters: $('btnApplyFilters'), btnResetFilters: $('btnResetFilters'),
    fOrgType: $('fOrgType'), fOstan: $('fOstan'), fCity: $('fCity'), fLib: $('fLib'),
    fLang: $('fLang'), fMat: $('fMat'), fField: $('fField'), fMatch: $('fMatch'), fOrder: $('fOrder'),
    resultsSection: $('resultsSection'), resultsInfo: $('resultsInfo'),
    cards: $('cards'), emptyState: $('emptyState'), errorState: $('errorState'),
    errorMsg: $('errorMsg'), btnRetry: $('btnRetry'), loadMore: $('loadMore'),
    brandBtn: $('brandBtn'), topbarSearch: $('topbarSearch'),
    heroFormSlot: $('heroFormSlot'),
    drawer: $('drawer'),
    drawerClose: $('drawerClose'), drawerContent: $('drawerContent'),
    paneBook: $('paneBook'), paneLib: $('paneLib'), paneLibBody: $('paneLibBody'), libBack: $('libBack'),
    btnSaved: $('btnSaved'), savedCount: $('savedCount'),
    savedSection: $('savedSection'), savedInfo: $('savedInfo'),
    savedCards: $('savedCards'), savedEmpty: $('savedEmpty'),
    toast: $('toast'),
    btnAbout: $('btnAbout'), aboutDialog: $('aboutDialog'), aboutVersion: $('aboutVersion'),
    aboutUpdatePill: $('aboutUpdatePill'), aboutUpdateText: $('aboutUpdateText'), btnCheckUpdate: $('btnCheckUpdate'),
  };

  const ALL = KJ_CORE.ALL;

  const state = {
    view: 'home',          // 'home' | 'results' | 'saved'
    page: 0, total: 0, lastQuery: '',
    loading: false, searchSeq: 0, abort: null,
    loadingMore: false, endReached: false, loadMoreFailed: false,
    selectedRec: null,
    selectedTitle: '',
    openLib: null,           // library whose holdings pane is open
  };

  /* ---------- utils ---------- */
  const FA_DIGITS = '۰۱۲۳۴۵۶۷۸۹';
  const fa = (v) => String(v).replace(/\d/g, (d) => FA_DIGITS[d]);
  const esc = (s) => String(s ?? '')
    .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;').replace(/'/g, '&#39;');
  const clean = (s) => String(s ?? '').replace(/\s+/g, ' ').trim();

  function hashHue(str) {
    let h = 0;
    for (let i = 0; i < str.length; i++) h = (h * 31 + str.charCodeAt(i)) >>> 0;
    return h % 360;
  }

  /* subtle woven pattern used on generated covers (double quotes → %22, safe inside url('…')) */
  const COVER_PATTERN = 'data:image/svg+xml,' + encodeURIComponent(
    '<svg xmlns="http://www.w3.org/2000/svg" width="64" height="64">' +
    '<path d="M0 32 Q16 18 32 32 T64 32" fill="none" stroke="rgba(255,255,255,0.13)" stroke-width="1.6"/>' +
    '<path d="M0 0 Q16 -14 32 0 T64 0 M-16 64 Q0 50 16 64 T48 64" fill="none" stroke="rgba(255,255,255,0.07)" stroke-width="1.2"/>' +
    '<circle cx="12" cy="10" r="1.7" fill="rgba(255,255,255,0.12)"/><circle cx="52" cy="54" r="1.7" fill="rgba(255,255,255,0.12)"/>' +
    '</svg>');

  /* built-in book glyph used when the material icon cannot load */
  const FALLBACK_ICON = 'data:image/svg+xml,' + encodeURIComponent(
    '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24">' +
    '<path fill="#4b3fd0" d="M18 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V4a2 2 0 0 0-2-2zM6 4h5v8l-2.5-1.5L6 12z"/>' +
    '</svg>');

  /* bookmark outline; filled by CSS when the book is saved */
  const BM_ICON = '<svg viewBox="0 0 24 24" width="20" height="20" aria-hidden="true"><path d="M6 3.5h12a.5.5 0 0 1 .5.5v16.3l-6.5-3.7a1 1 0 0 0-1 0L4.5 20.3V4a.5.5 0 0 1 .5-.5z"/></svg>';

  function coverStyle(title) {
    const hue = hashHue(title);
    const hue2 = (hue + 46) % 360;
    return `background-image:url('${COVER_PATTERN}'),linear-gradient(140deg,hsl(${hue} 62% 46%),hsl(${hue2} 58% 30%))`;
  }

  /* ---------- local storage ---------- */
  const readJson = (key, fallback) => {
    try { const v = JSON.parse(localStorage.getItem(key)); return v ?? fallback; } catch (_) { return fallback; }
  };
  const writeJson = (key, value) => {
    try { localStorage.setItem(key, JSON.stringify(value)); } catch (_) { /* private mode or full storage */ }
  };

  /* ---------- books saved on this device ---------- */
  const LS_BOOKMARKS = 'kj_bookmarks_v1';

  /** newest first */
  let bookmarks = readJson(LS_BOOKMARKS, []).filter((b) => b && b.r);
  const isSaved = (rec) => bookmarks.some((b) => String(b.r) === String(rec));
  const savedRow = (b) => ({
    RecordNumber: b.r, MaterialID: b.m, Titles: b.t, Creators: b.c, publishercname: b.p, translators: b.tr,
  });

  /** saves or unsaves; returns the removed bookmark when it was a removal */
  function toggleBookmark(row) {
    const rec = String(row.RecordNumber);
    const i = bookmarks.findIndex((b) => String(b.r) === rec);
    if (i >= 0) {
      const [removed] = bookmarks.splice(i, 1);
      writeJson(LS_BOOKMARKS, bookmarks);
      bookmarksChanged();
      return removed;
    }
    bookmarks.unshift({
      r: row.RecordNumber, m: row.MaterialID,
      t: clean(row.Titles), c: clean(row.Creators).replace(/^اثر\s+/, ''),
      p: clean(row.publishercname), tr: clean(row.translators), at: Date.now(),
    });
    writeJson(LS_BOOKMARKS, bookmarks);
    bookmarksChanged();
    return null;
  }

  function restoreBookmark(b) {
    if (!b || isSaved(b.r)) return;
    bookmarks.push(b);
    bookmarks.sort((x, y) => y.at - x.at);
    writeJson(LS_BOOKMARKS, bookmarks);
    bookmarksChanged();
  }

  /* ---------- recent searches on this device (same folding rules as the Android app) ---------- */
  const LS_RECENT = 'kj_recent_v1';
  const RECENT_MAX = 20;
  const RECENT_SHOW = 5;
  let recent = readJson(LS_RECENT, []).filter((q) => typeof q === 'string' && q.trim());
  const saveRecent = () => writeJson(LS_RECENT, recent);

  /** folds Arabic/Persian letter variants, digit forms, alef variants, invisible characters and extra spaces */
  function normalizeQuery(text) {
    let out = '';
    for (const ch of text) {
      const code = ch.codePointAt(0);
      if (ch === '\u064A') out += '\u06CC';                                        // ي → ی
      else if (ch === '\u0643') out += '\u06A9';                                   // ك → ک
      else if (ch === '\u0622' || ch === '\u0623' || ch === '\u0625') out += '\u0627';   // آ أ إ → ا
      else if (code >= 0x06F0 && code <= 0x06F9) out += String(code - 0x06F0);      // ۰–۹
      else if (code >= 0x0660 && code <= 0x0669) out += String(code - 0x0660);      // ٠–٩
      else if (ch === 0x200C || (code >= 0x200D && code <= 0x200F) ||
               (code >= 0x202A && code <= 0x202E) || (code >= 0x2066 && code <= 0x2069)) continue;
      else out += /\s/.test(ch) ? ' ' : ch.toLowerCase();
    }
    return out.replace(/\s+/g, ' ').trim();
  }

  /** new query goes to the top; a repeat moves instead of duplicating */
  function pushRecent(query) {
    const q = clean(query);
    if (!q) return;
    const key = normalizeQuery(q);
    recent = [q, ...recent.filter((it) => normalizeQuery(it) !== key)].slice(0, RECENT_MAX);
    saveRecent();
  }

  /** previous queries whose words start with the typed words; the first word also matches without spaces */
  function suggestQueries(input, limit = RECENT_SHOW) {
    const q = normalizeQuery(input);
    if (!q) return recent.slice(0, limit);
    const terms = q.split(' ').filter(Boolean);
    return recent.filter((item) => {
      const words = normalizeQuery(item).split(' ');
      return terms.some((t) => words.some((w) => w.startsWith(t)) || words.join('').startsWith(t));
    }).slice(0, limit);
  }

  /* ---------- suggestions dropdown under the search box ---------- */
  const CLOCK_ICON = '<svg viewBox="0 0 24 24" width="18" height="18" aria-hidden="true"><path fill="currentColor" d="M13 3a9 9 0 0 0-9 9H1l3.89 3.89.07.14L9 12H6a7 7 0 1 1 7 7c-1.93 0-3.68-.79-4.94-2.06l-1.42 1.42A8.95 8.95 0 0 0 13 21a9 9 0 0 0 0-18zm-1 5v5l4.28 2.54.72-1.21-3.5-2.08V8z"/></svg>';
  const CLOSE_ICON = '<svg viewBox="0 0 24 24" width="16" height="16" aria-hidden="true"><path fill="currentColor" d="M19 6.41 17.59 5 12 10.59 6.41 5 5 6.41 10.59 12 5 17.59 6.41 19 12 13.41 17.59 19 19 17.59 13.41 12z"/></svg>';
  let suggestItems = [];     // queries currently listed
  let suggestActive = -1;    // keyboard cursor

  /* focusing the search box by itself is a favor for mouse users; on a touch screen it would
     only pop up the keyboard */
  const FINE_POINTER = typeof window.matchMedia === 'function'
    && window.matchMedia('(hover: hover) and (pointer: fine)').matches;

  function hideSuggestions() {
    els.suggest.classList.add('hidden');
    els.suggest.innerHTML = '';
    suggestItems = [];
    suggestActive = -1;
  }

  function renderSuggestions() {
    const query = clean(els.query.value);
    /* right after a search the box still holds the query that was just run; clicking it then
       should offer the whole history (to switch to another recent search), not that one match */
    const recentMode = !query || query === state.lastQuery;   // history with a remove button per row
    const items = recentMode ? recent.slice(0, RECENT_SHOW) : suggestQueries(query);
    suggestItems = items;
    suggestActive = -1;
    if (!items.length || document.activeElement !== els.query) { hideSuggestions(); return; }
    els.suggest.innerHTML = (recentMode ? `
      <div class="suggest-head">
        <span class="suggest-title">جستجوهای اخیر</span>
        <button type="button" class="suggest-clear">پاک کردن</button>
      </div>` : '') +
      items.map((it, i) => `
      <button type="button" class="suggest-item" role="option" data-i="${i}" aria-selected="false">
        ${CLOCK_ICON}<span>${esc(it)}</span>
        ${recentMode ? `<span class="suggest-remove" role="button" title="حذف از تاریخچه" data-remove="${i}">${CLOSE_ICON}</span>` : ''}
      </button>`).join('');
    els.suggest.classList.remove('hidden');
  }

  function pickSuggestion(q) {
    els.query.value = q;
    els.query.blur();
    hideSuggestions();
    runSearch(q);
  }

  function moveSuggest(dir) {
    const nodes = els.suggest.querySelectorAll('.suggest-item');
    if (!nodes.length) return;
    suggestActive = (suggestActive + dir + nodes.length) % nodes.length;
    nodes.forEach((n, i) => {
      n.classList.toggle('active', i === suggestActive);
      n.setAttribute('aria-selected', String(i === suggestActive));
    });
    nodes[suggestActive].scrollIntoView({ block: 'nearest' });
  }

  /** focus without popping the suggestions (programmatic focus on load / back on home) */
  function focusQuery() {
    if (!FINE_POINTER) return;
    /* already focused means the user got there first (and may be looking at the list): leave it */
    if (document.activeElement === els.query) return;
    els.query.focus();
    hideSuggestions();
  }

  /** the clear button is only there while there is something to clear */
  const syncClear = () => els.btnClear.classList.toggle('hidden', !els.query.value);

  els.query.addEventListener('focus', renderSuggestions);
  /* the box is often focused already (auto-focus on the home page): a click on a focused box
     fires no focus event, so the list has to be asked for here too */
  els.query.addEventListener('click', renderSuggestions);
  els.query.addEventListener('input', () => { renderSuggestions(); syncClear(); });
  els.query.addEventListener('keydown', (e) => {
    if (e.key === 'Escape') {
      /* a browser wipes a search box on Escape; the typed text must stay */
      e.preventDefault();
      if (!els.suggest.classList.contains('hidden')) hideSuggestions(); else closeTopPanel();
      return;
    }
    if (els.suggest.classList.contains('hidden')) return;
    if (e.key === 'ArrowDown') { e.preventDefault(); moveSuggest(1); }
    else if (e.key === 'ArrowUp') { e.preventDefault(); moveSuggest(-1); }
    else if (e.key === 'Enter' && suggestActive >= 0) { e.preventDefault(); pickSuggestion(suggestItems[suggestActive]); }
  });
  els.query.addEventListener('blur', () => setTimeout(() => {
    // a click on a suggestion lands right after blur; only hide if the focus really left
    if (document.activeElement !== els.query) hideSuggestions();
  }, 120));
  document.addEventListener('pointerdown', (e) => {
    if (!e.target.closest('.search-wrap')) hideSuggestions();
  });
  /* pressing a row (or its remove icon) must not take the focus from the input: the list only
     exists while the box is focused, so losing focus would close it right after the first tap */
  els.suggest.addEventListener('pointerdown', (e) => e.preventDefault());
  els.suggest.addEventListener('click', (e) => {
    const rm = e.target.closest('[data-remove]');
    if (rm) {
      recent.splice(+rm.dataset.remove, 1);
      saveRecent();
      renderSuggestions();
      return;
    }
    if (e.target.closest('.suggest-clear')) { recent = []; saveRecent(); hideSuggestions(); return; }
    const item = e.target.closest('.suggest-item');
    if (item) pickSuggestion(suggestItems[+item.dataset.i]);
  });
  /* clear the text and stay in the box, ready for the next query */
  els.btnClear.addEventListener('click', () => {
    els.query.value = '';
    syncClear();
    els.query.focus();
    renderSuggestions();
  });

  /* ---------- short message at the bottom of the page ---------- */
  let toastTimer = null;
  function toast(message, actionLabel, action) {
    els.toast.innerHTML = `<span>${esc(message)}</span>` +
      (actionLabel ? `<button type="button" class="toast-action">${esc(actionLabel)}</button>` : '');
    els.toast.classList.add('show');
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => els.toast.classList.remove('show'), 4500);
    const btn = els.toast.querySelector('.toast-action');
    if (btn) btn.addEventListener('click', () => { els.toast.classList.remove('show'); action(); }, { once: true });
  }

  /* ---------- filters: an applied snapshot + a draft in the panel ---------- */
  const LS_FILTERS = 'kj_filters_v1';
  /* what the current results were built with; `filters.ostan`/`filters.city` is the place every
     library lookup uses (card counts, the book panel) */
  let filters = KJ_CORE.normalizeFilters(readJson(LS_FILTERS, null));
  let panelOpen = false;
  let metaSeq = 0;                 // a newer cascade invalidates the older one

  /* where the search looks. Automatic: on every start the province is detected from the internet
     and follows the user; manual: the user picked a place, so it is never changed for them.
     Someone arriving from an older version with a place of their own starts in manual mode. */
  const LS_LOCATION = 'kj_location_v1';
  const AUTO = KJ_CORE.LOCATION_MODE.AUTO;
  const MANUAL = KJ_CORE.LOCATION_MODE.MANUAL;
  let placeState = KJ_CORE.parseLocationState(readJson(LS_LOCATION, null))
    || KJ_CORE.initialLocationState(readJson(LS_FILTERS, null));
  let locationPrompt = null;      // name of the detected province the user has not confirmed yet (the card on the home page)
  let resetToAuto = false;        // «پیش‌فرض» was pressed: applying an untouched default returns to automatic
  let filtersEdited = false;      // the user changed the filters in this session: detection no longer moves anything

  const FILTER_SELECTS = {
    orgType: 'fOrgType', ostan: 'fOstan', city: 'fCity', lib: 'fLib',
    lang: 'fLang', mat: 'fMat', order: 'fOrder', field: 'fField', match: 'fMatch',
  };

  /* each dependent list belongs to a parent select; changing the parent reloads the chain below it.
     `key` is the filter the list fills, so a saved set can name the value it wants back */
  const CHAIN = {
    ostans: { key: 'ostan', sel: () => els.fOstan, parent: () => els.fOrgType.value, load: (p) => listOstans(p), next: 'cities' },
    cities: { key: 'city', sel: () => els.fCity, parent: () => els.fOstan.value, load: (p) => listCities(p), next: 'libs' },
    libs: { key: 'lib', sel: () => els.fLib, parent: () => els.fCity.value, load: (p) => listLibs(p), next: null },
    fields: { key: 'field', sel: () => els.fField, parent: () => els.fMat.value, load: (p) => listFields(p), next: null },
  };

  function fillSelect(sel, items, preferred) {
    sel.innerHTML = '';
    for (const it of items) {
      const o = document.createElement('option');
      o.value = it.id; o.textContent = it.name;
      sel.appendChild(o);
    }
    sel.value = KJ_CORE.pickId(items, preferred);
  }

  const optionsOf = (sel) => Array.from(sel.options, (o) => ({ id: o.value, name: o.textContent }));

  /** the draft, read from the selects */
  const selectValues = () => {
    const out = {};
    for (const [key, id] of Object.entries(FILTER_SELECTS)) out[key] = els[id].value;
    return out;
  };

  /** puts `values` into the selects where the option exists (a missing option leaves the select alone) */
  function setSelects(values) {
    for (const [key, id] of Object.entries(FILTER_SELECTS)) {
      const sel = els[id];
      if (optionsOf(sel).some((o) => o.id === values[key])) sel.value = values[key];
    }
  }

  const sameFilters = (a, b) => JSON.stringify(KJ_CORE.normalizeFilters(a)) === JSON.stringify(KJ_CORE.normalizeFilters(b));

  /**
   * Reloads the dependent lists from `from` downwards. In each step the value on screen is kept
   * when it is still in the fresh list, so changing the province moves the city onto «all cities»
   * at worst — never back onto a default. When a saved set (`wanted`) is being put back, its
   * value wins over whatever the select shows: the select may still hold a placeholder because
   * the real list arrives only now.
   */
  async function chain(from, seq, wanted) {
    for (let key = from; key; key = CHAIN[key].next) {
      const step = CHAIN[key];
      const sel = step.sel();
      sel.disabled = true;                       // the old list is stale: not pickable meanwhile
      let items = null;
      try { items = await step.load(step.parent()); } catch (_) { /* network: keep the old list */ }
      if (seq !== metaSeq) return;               // superseded: a newer chain owns the lists now
      sel.disabled = false;
      const preferred = wanted && wanted[step.key] ? wanted[step.key] : sel.value;
      if (items && items.length) fillSelect(sel, items, preferred);
    }
  }

  /** starts fresh chains (and cancels the authority of the older ones); resolves when they are done */
  function startChains(keys, wanted = null) {
    const seq = ++metaSeq;
    for (const sel of [els.fOstan, els.fCity, els.fLib, els.fField]) sel.disabled = false;
    return Promise.all(keys.map((k) => chain(k, seq, wanted)));
  }

  // any choice of the user's own cancels a «پیش‌فرض» request: what gets applied is their pick
  els.fOrgType.addEventListener('change', () => { resetToAuto = false; startChains(['ostans']); });
  els.fOstan.addEventListener('change', () => { resetToAuto = false; startChains(['cities']); });
  els.fCity.addEventListener('change', () => { resetToAuto = false; startChains(['libs']); });
  els.fMat.addEventListener('change', () => { resetToAuto = false; startChains(['fields']); });

  function applyFilters() {
    const next = KJ_CORE.normalizeFilters(selectValues());
    filtersEdited = true;
    const placeChanged = ['ostan', 'city', 'lib'].some((key) => next[key] !== filters[key]);
    if (resetToAuto && sameFilters(next, KJ_CORE.DEFAULT_FILTERS)) {
      // «پیش‌فرض»: the whole country, and from the next start the place is detected again
      placeState = { mode: AUTO, confirmed: null };
      locationPrompt = null;
    } else if (placeChanged) {
      // the user picked the place themselves: it is never changed automatically again
      placeState = { mode: MANUAL, confirmed: null };
      locationPrompt = null;
    }
    resetToAuto = false;
    // the place state always travels with the filters: the next start learns from it whether the place is automatic
    writeJson(LS_LOCATION, placeState);
    filters = next;
    writeJson(LS_FILTERS, filters);
    syncFilterIndicators();
    renderLocationHint();
  }

  /** the dot on the settings icon follows the applied filters */
  function syncFilterIndicators() {
    els.btnFilters.classList.toggle('active', KJ_CORE.hasCustomFilters(filters));
  }

  /* ---------- the place from the internet: detection and the question on the home page ---------- */

  /**
   * Asks two public services one after the other (the HTTPS one first) and returns the first
   * answer: { country, region, city }. Null when neither answered. Each gets 4 seconds and
   * nothing here ever blocks the page or throws.
   */
  async function detectPlace() {
    const services = [
      { url: 'https://ipwho.is/?fields=success,country_code,region,city', parse: KJ_CORE.parseIpWho },
      { url: 'http://ip-api.com/json/?fields=status,countryCode,regionName,city', parse: KJ_CORE.parseIpApi },
    ];
    const canAbort = typeof AbortController === 'function';
    for (const s of services) {
      const ctrl = canAbort ? new AbortController() : null;
      const timer = ctrl ? setTimeout(() => ctrl.abort(), 4000) : null;
      try {
        const r = await fetch(s.url, { cache: 'no-store', signal: ctrl ? ctrl.signal : undefined });
        if (!r.ok) throw new Error('HTTP ' + r.status);
        const place = s.parse(await r.text());
        if (place) return place;
      } catch (_) { /* the next service */ } finally { if (timer) clearTimeout(timer); }
    }
    return null;
  }

  const provinceItem = (id) => optionsOf(els.fOstan).find((it) => it.id === id) || null;

  /**
   * Puts one detection on the filters — only in automatic mode, and only while nothing has been
   * touched: the home page, the panel closed, no filter changed in this session (the scope of a
   * results list on screen is never swapped under the user).
   */
  function applyDetection(place) {
    if (placeState.mode !== AUTO || state.view !== 'home' || advancedIsOpen() || filtersEdited) return;
    const persian = KJ_CORE.provinceFromIp(place);
    const item = persian ? KJ_CORE.findProvince(persian, optionsOf(els.fOstan)) : null;
    const plan = KJ_CORE.planLocation(placeState, item ? item.id : null, filters);
    if (plan === 'keep') return;
    if (plan === 'apply') {
      // another province than the one on screen (a trip): switch now, the lists follow
      filters = { ...filters, ostan: item.id, city: ALL, lib: ALL };
      locationPrompt = item.name;
      writeJson(LS_FILTERS, filters);
      setSelects(filters);
      startChains(['cities'], filters);
      syncFilterIndicators();
    } else {
      locationPrompt = (provinceItem(filters.ostan) || {}).name || null;
    }
    // the automatic mode is stored the moment a detected province lands on the filters: the next
    // start must know the user did not pick this province (a saved filter alone reads as a manual
    // choice, which would switch detection off for good)
    writeJson(LS_LOCATION, placeState);
    renderLocationHint();
  }

  /** the card on the home page is shown exactly while there is a province waiting for an answer */
  function renderLocationHint() {
    const show = Boolean(locationPrompt) && state.view === 'home';
    if (show) els.locationHintTitle.textContent = `به نظر می‌رسد در ${locationPrompt} هستید`;
    els.locationHint.classList.toggle('hidden', !show);
  }

  els.btnLocationConfirm.addEventListener('click', () => {
    // «همین است»: confirmed — the card does not come back for this province
    placeState = { mode: AUTO, confirmed: filters.ostan };
    writeJson(LS_LOCATION, placeState);
    locationPrompt = null;
    renderLocationHint();
  });
  els.btnLocationChange.addEventListener('click', () => setAdvanced(true));

  /**
   * Opens or closes the advanced panel. Opening lines the lists up with the applied filters (they
   * may belong to an earlier draft); closing without «اعمال» throws the draft away the same way.
   */
  function setAdvanced(open) {
    if (open || !sameFilters(selectValues(), filters)) {
      setSelects(filters);
      startChains(['ostans', 'fields'], filters);
    }
    if (!open) resetToAuto = false;   // a closed panel drops the «پیش‌فرض» request with the rest of the draft
    panelOpen = open;
    els.advancedPanel.hidden = false; // keep in flow; animate via max-height
    els.btnFilters.classList.toggle('open', open);
    els.btnFilters.setAttribute('aria-expanded', String(open));
    const chip = els.resultsInfo.querySelector('.scope-chip');
    if (chip) chip.setAttribute('aria-expanded', String(open));
    els.advancedPanel.classList.toggle('open', open);
    if (open) {
      els.btnApplyFilters.textContent = (clean(els.query.value) || state.lastQuery) ? 'اعمال و جستجو' : 'اعمال';
      showHeader();
    }
  }
  const advancedIsOpen = () => els.advancedPanel.classList.contains('open');

  els.btnFilters.addEventListener('click', () => setAdvanced(!advancedIsOpen()));
  // the scope chip next to the results title: the way into the filters from a results list
  els.resultsInfo.addEventListener('click', (e) => {
    if (e.target.closest('.scope-chip')) setAdvanced(true);
  });
  els.btnApplyFilters.addEventListener('click', () => {
    applyFilters();
    setAdvanced(false);
    const q = clean(els.query.value) || state.lastQuery;
    if (q) runSearch(q);
  });
  els.btnResetFilters.addEventListener('click', () => {
    resetToAuto = true;
    setSelects(KJ_CORE.DEFAULT_FILTERS);
    startChains(['ostans', 'fields'], KJ_CORE.DEFAULT_FILTERS);
  });

  /* ---------- views: outside home the search box lives in the header ---------- */
  function mountSearchInHeader() {
    if (document.body.classList.contains('search-mode')) return;
    document.body.classList.add('search-mode');
    els.topbarSearch.appendChild(els.searchWrap);
    els.topbarSearch.appendChild(els.advancedPanel);
  }

  function showHome() {
    closeDrawer();
    state.searchSeq++;            // cancel in-flight work
    if (state.abort) state.abort.abort();
    if (countObserver) countObserver.disconnect();
    state.view = 'home';
    document.body.classList.remove('search-mode');
    els.heroFormSlot.insertBefore(els.searchWrap, els.locationHint);
    els.hero.appendChild(els.advancedPanel);
    renderLocationHint();
    els.resultsSection.classList.add('hidden');
    els.savedSection.classList.add('hidden');
    els.cards.innerHTML = '';
    currentRows = [];
    state.selectedRec = null;
    els.hero.classList.remove('compact');
    els.resultsInfo.textContent = '…';
    setAdvanced(false);
    hideSuggestions();
    showHeader();
    window.scrollTo({ top: 0, behavior: 'smooth' });
    setTimeout(focusQuery, 350);
  }

  function showSaved() {
    if (state.view === 'saved') return;
    state.searchSeq++;
    state.view = 'saved';
    setLoading(false);
    hideSuggestions();
    mountSearchInHeader();
    closeDrawer();
    els.resultsSection.classList.add('hidden');
    renderSaved();
    els.savedSection.classList.remove('hidden');
    setAdvanced(false);
    showHeader();
    window.scrollTo({ top: 0, behavior: 'smooth' });
  }

  els.brandBtn.addEventListener('click', showHome);
  els.btnSaved.addEventListener('click', showSaved);

  /* ---------- the bar steps aside while the results are read ---------- */
  /* scrolling down slides the bar (search box included) out of the way; scrolling up, reaching the
     top, or opening something that hangs from the bar brings it back. A merely focused box does not
     count: after a search from the keyboard the box keeps the focus and the bar must still step aside */
  let lastScrollY = window.scrollY;
  const barMustStay = () => document.body.classList.contains('drawer-open') || advancedIsOpen()
    || !els.suggest.classList.contains('hidden');
  const showHeader = () => document.body.classList.remove('header-hidden');
  /* decided right in the scroll event: two reads and a class, too little to need a frame */
  window.addEventListener('scroll', () => {
    const y = window.scrollY;
    const dy = y - lastScrollY;
    lastScrollY = y;
    if (barMustStay() || y <= 4) { showHeader(); return; }
    if (dy > 14) document.body.classList.add('header-hidden');
    else if (dy < -14) showHeader();
  }, { passive: true });
  els.query.addEventListener('focus', showHeader);

  /* ---------- rendering ---------- */
  function skeletonCards(n = 6) {
    els.cards.innerHTML = '';
    for (let i = 0; i < n; i++) {
      const c = document.createElement('article');
      c.className = 'card skel';
      c.style.animationDelay = (i * 60) + 'ms';
      c.innerHTML = '<div class="cover">.</div><div class="card-body"><div class="l1"></div><div class="l2"></div><div class="l3"></div></div>';
      els.cards.appendChild(c);
    }
  }

  function cardHtml(row, i) {
    const title = clean(row.Titles) || 'بدون عنوان';
    const creator = clean(row.Creators).replace(/^اثر\s+/, '') || '—';
    const pub = clean(row.publishercname) || '—';
    const rec = String(row.RecordNumber ?? '');
    const recNo = fa(rec || '—');
    const letter = esc([...title][0]);
    const icon = esc(materialIconUrl(row.MaterialID));
    const delay = Math.min(i * 55, 500);
    return `
      <article class="card" data-rec="${esc(rec)}" style="animation-delay:${delay}ms" tabindex="0" role="button" aria-label="جزئیات ${esc(title)}">
        <button type="button" class="bm-btn" data-bm="${esc(rec)}" aria-pressed="false" aria-label="ذخیره‌ی این کتاب" title="ذخیره">${BM_ICON}</button>
        <div class="cover" style="${coverStyle(title)}">
          <span class="cover-letter">${letter}</span>
          <img class="cover-img" alt="جلد کتاب" loading="lazy" decoding="async" src="${esc(coverUrl(row.RecordNumber))}">
          <img class="mat-icon" alt="" loading="lazy" src="${icon}">
        </div>
        <div class="card-body">
          <h3 class="card-title">${esc(title)}</h3>
          <div class="card-meta"><b>پدیدآور:</b> ${esc(creator)}</div>
          <div class="card-meta"><b>نشر:</b> ${esc(pub)}</div>
          <div class="card-tags">
            <span class="tag neutral">شماره‌ی سند: ${recNo}</span>
            ${row.translators && clean(row.translators) ? `<span class="tag neutral">مترجم: ${esc(clean(row.translators))}</span>` : ''}
          </div>
          <div class="card-libs"><span class="lib-count">در حال دریافت کتابخانه‌ها…</span></div>
        </div>
      </article>`;
  }

  /** wires what fresh cards need: image fallbacks, library counts, save state */
  function wireCards(cards) {
    for (const card of cards) {
      /* graceful fallbacks: broken real cover → generated cover, broken icon → built-in glyph.
         once a real cover loads, the generated letter underneath is hidden */
      const img = card.querySelector('img.cover-img');
      if (img) {
        img.addEventListener('load', () => card.classList.add('has-img'), { once: true });
        img.addEventListener('error', () => img.remove(), { once: true });
        if (img.complete && img.naturalWidth > 0) card.classList.add('has-img');
      }
      const icon = card.querySelector('img.mat-icon');
      if (icon) {
        icon.addEventListener('error', () => {
          if (icon.dataset.fallback) { icon.style.display = 'none'; return; }
          icon.dataset.fallback = '1';
          icon.src = FALLBACK_ICON;
        }, { once: true });
      }
      /* library counts only for cards that are (about to be) on screen */
      if (countObserver) countObserver.observe(card); else fetchLibCount(card, card.dataset.rec);
    }
    syncSaveButtons();
  }

  function paintCards(container, rows) {
    container.innerHTML = rows.map(cardHtml).join('');
    wireCards(Array.from(container.querySelectorAll('.card[data-rec]')));
  }

  /** appends the next page without touching the cards already on screen */
  function appendCards(container, rows) {
    const tpl = document.createElement('template');
    tpl.innerHTML = rows.map((r, i) => cardHtml(r, i)).join('');
    const added = Array.from(tpl.content.querySelectorAll('.card[data-rec]'));
    container.appendChild(tpl.content);
    wireCards(added);
  }

  /* With a page size of 100 the old code fired 100 library requests at once. Cards now ask for
     their count when they scroll near the viewport, and the API layer keeps only 3 in flight. */
  const countObserver = typeof IntersectionObserver === 'function'
    ? new IntersectionObserver((entries) => {
        for (const en of entries) {
          if (!en.isIntersecting) continue;
          countObserver.unobserve(en.target);
          fetchLibCount(en.target, en.target.dataset.rec);
        }
      }, { rootMargin: '300px' })
    : null;

  async function fetchLibCount(card, rec) {
    try {
      const libs = await librariesOf(rec, filters.ostan, filters.city);
      setLibCountLabel(card, libs.length);
    } catch (_) {
      /* a failed request is "unknown", not "not in any library" */
      const label = card.querySelector('.lib-count');
      if (label && card.isConnected) label.textContent = 'کتابخانه‌ها: نامشخص';
    }
  }

  function setLibCountLabel(card, n) {
    const label = card.querySelector('.lib-count');
    if (!label || !card.isConnected) return;
    /* not here? offer to look in other cities — unless "here" already is the whole country */
    const elsewhere = n === 0 && !KJ_CORE.isWholeCountry(filters);
    label.textContent = n > 0
      ? `موجود در ${fa(n)} کتابخانه`
      : (elsewhere ? 'در این مکان نیست — جستجو در شهرهای دیگر' : 'در کتابخانه‌های کشور موجود نیست');
    label.classList.toggle('elsewhere', elsewhere);
    card.classList.toggle('zero-libs', n === 0);
  }

  /* ---------- save buttons everywhere follow the bookmark list ---------- */
  function syncSaveButtons() {
    const n = bookmarks.length;
    els.savedCount.textContent = fa(n);
    els.savedCount.classList.toggle('hidden', n === 0);
    els.btnSaved.setAttribute('aria-label', n ? `ذخیره‌شده‌ها، ${fa(n)} کتاب` : 'ذخیره‌شده‌ها');
    for (const btn of document.querySelectorAll('[data-bm]')) {
      const on = isSaved(btn.dataset.bm);
      btn.classList.toggle('on', on);
      btn.setAttribute('aria-pressed', String(on));
      const label = btn.querySelector('.bm-label');
      if (label) label.textContent = on ? 'ذخیره شد' : 'ذخیره';
    }
  }

  /* the saved list is rebuilt only when the bookmarks themselves change — never from a repaint
     of that list (paintCards syncs the buttons too, which would loop back here) */
  function bookmarksChanged() {
    syncSaveButtons();
    if (state.view === 'saved') renderSaved();
  }

  function renderSaved() {
    currentRows = bookmarks.map(savedRow);
    els.savedInfo.textContent = `${fa(currentRows.length)} کتاب ذخیره‌شده`;
    els.savedEmpty.classList.toggle('hidden', currentRows.length > 0);
    paintCards(els.savedCards, currentRows);
  }

  /* ---------- details drawer: level 1 = the book, level 2 = holdings of one library ---------- */
  const LIB_ICON = '<svg viewBox="0 0 24 24" width="22" height="22" aria-hidden="true"><path fill="currentColor" d="M6.5 10h-2v7h2v-7zm6 0h-2v7h2v-7zm8.5 9H2v2h19v-2zm-2.5-9h-2v7h2v-7zm-7-6.74L16.71 6H6.29l5.21-2.74m0-2.26L2 6v2h19V6l-9.5-5z"/></svg>';
  const CHEV_NEXT = '<svg class="chev" viewBox="0 0 24 24" width="20" height="20" aria-hidden="true"><path fill="currentColor" d="M9.29 6.71a1 1 0 0 0 0 1.41L13.17 12l-3.88 3.88a1 1 0 1 0 1.41 1.41l4.59-4.59a1 1 0 0 0 0-1.41L10.7 6.7a1 1 0 0 0-1.41 0z"/></svg>';
  const CHEV_BACK = '<svg viewBox="0 0 24 24" width="18" height="18" aria-hidden="true"><path fill="currentColor" d="M14.71 6.71a1 1 0 0 0-1.41 0L8.59 11.4a1 1 0 0 0 0 1.41l4.7 4.7a1 1 0 0 0 1.41-1.41L10.83 12l3.88-3.88a1 1 0 0 0 0-1.41z"/></svg>';
  const PIN_ICON = '<svg viewBox="0 0 24 24" width="18" height="18" aria-hidden="true"><path fill="currentColor" d="M12 2C8.13 2 5 5.13 5 9c0 5.25 7 13 7 13s7-7.75 7-13c0-3.87-3.13-7-7-7zm0 9.5A2.5 2.5 0 1 1 14.5 9 2.5 2.5 0 0 1 12 11.5z"/></svg>';
  /* colour legend like the catalog itself: green = present & borrowable, pink = no loan permission, blue = missing */
  const LEGEND = `
    <div class="copies-legend">
      <span class="lg-item"><i class="lg-dot d-ok"></i> موجود با اجازه‌ی امانت</span>
      <span class="lg-item"><i class="lg-dot d-ref"></i> فاقد اجازه‌ی امانت</span>
      <span class="lg-item"><i class="lg-dot d-gone"></i> مفقود یا وجین‌شده</span>
    </div>`;
  const PERSIAN_COLLATOR = new Intl.Collator('fa');

  function detailRowsHtml(d) {
    const put = (label, value) => {
      const v = clean(value);
      return v ? `<div class="d-row"><span class="d-label">${label}</span><span class="d-value">${esc(v)}</span></div>` : '';
    };
    return [
      put('پدیدآور', d.Creators || d.Creator),
      put('مترجم', d.Translator),
      put('سردبیر', d.sardabir),
      put('مشخصات نشر', [clean(d.MahalNashr), clean(d.Nasher), clean(d.saleNashr)].filter(Boolean).join(': ')),
      put('مشخصات ظاهری', d.TedadSafhe),
      put('موضوع', d.mozoe),
      put('رده‌بندی کنگره', d.RadeAsliD),
      put('شابک', d.shabak),
      put('زبان', d.langName),
      put('نوع ماده', d.matName),
      put('عنوان اصلی لاتین', d.TitleE),
      put('یادداشت', d.Yaddasht),
      put('چکیده', d.Chekide),
      put('مواد همراه', d.MavadHamrah),
      put('روی جلد', d.onvanRoyeJeld),
    ].join('');
  }

  /** a few short chips for the header: record number, material type, publisher, year, first ISBN */
  function chipsHtml(d, row) {
    const chips = [`<span class="tag neutral">شماره‌ی سند: ${fa(row.RecordNumber ?? '—')}</span>`];
    if (d) {
      for (const v of [d.matName, d.Nasher, d.saleNashr]) {
        const t = clean(v);
        if (t) chips.push(`<span class="tag neutral">${esc(t)}</span>`);
      }
      const isbn = clean(d.shabak).split(/[،,]/)[0].trim();
      if (isbn) chips.push(`<span class="tag neutral">شابک ${esc(isbn)}</span>`);
    }
    return chips.join('');
  }

  /** level 1: cover, title, a save toggle, the full record (collapsed) and the library list */
  function drawerHtml(row, d) {
    const title = clean(row.Titles) || 'بدون عنوان';
    const creator = clean(row.Creators).replace(/^اثر\s+/, '') || '';
    const coverReal = esc(coverUrl(row.RecordNumber));
    const whole = KJ_CORE.isWholeCountry(filters);
    return `
      <div class="drawer-head">
        <div class="cover cover-lg" style="${coverStyle(title)}">
          <span class="cover-letter">${esc([...title][0])}</span>
          <img class="cover-img" alt="جلد کتاب" src="${coverReal}">
        </div>
        <div class="drawer-head-text">
          <h3 class="drawer-title">${esc(title)}</h3>
          ${creator ? `<div class="drawer-creator">${esc(creator)}</div>` : ''}
          <div class="card-tags" data-chips>${chipsHtml(d, row)}</div>
          <button type="button" class="bm-toggle" data-bm="${esc(row.RecordNumber)}" aria-pressed="false">${BM_ICON}<span class="bm-label">ذخیره</span></button>
        </div>
      </div>
      <details class="specs">
        <summary><span>مشخصات کامل کتاب</span>${CHEV_NEXT}</summary>
        <div class="d-rows" data-details>
          ${d ? detailRowsHtml(d) : '<div class="copies-loading"><span class="spinner"></span> در حال دریافت جزئیات…</div>'}
        </div>
      </details>
      <div class="avail-banner" data-banner hidden></div>
      <div class="finder-entry" data-finder-entry hidden>
        <button type="button" class="btn-finder" data-finder-start>${PIN_ICON}<span>${whole ? 'نمایش کتابخانه‌ها بر اساس استان' : 'جستجو در شهرهای دیگر'}</span></button>
      </div>
      <div class="drawer-libs" data-libs>
        <div class="libs-body-inline" data-drawer-libs>
          ${'<div class="lib-row-sk"><span class="sk"></span><span class="sk"></span></div>'.repeat(5)}
        </div>
      </div>`;
  }

  /** one line under a library's name: how many copies it has and how many are borrowable */
  function copySummary(copies) {
    if (!copies.length) return 'نسخه‌ای ثبت نشده';
    const count = (cls) => copies.filter((c) => c.status.cls === cls).length;
    const ok = count('st-ok');
    const gone = count('st-gone');
    return `${fa(copies.length)} نسخه` +
      (ok ? ` · ${fa(ok)} قابل امانت` : '') +
      (gone ? ` · ${fa(gone)} مفقود` : '');
  }

  function libRowsHtml(libs) {
    return libs.map((l) => `
      <button type="button" class="lib-row" data-org="${esc(l.orgId)}" data-name="${esc(l.name)}">
        <span class="lib-tile" style="--tile-h:${hashHue(l.name)}">${LIB_ICON}</span>
        <span class="lib-text">
          <span class="lib-name">${esc(l.name)}</span>
          <span class="lib-sum" data-sum></span>
        </span>
        ${CHEV_NEXT}
      </button>`).join('');
  }

  /* a row fetches its copy summary when it scrolls into view inside the drawer */
  let sumObserver = null;

  function observeSummaries(rec) {
    if (sumObserver) sumObserver.disconnect();
    sumObserver = null;
    if (typeof IntersectionObserver !== 'function') return;
    sumObserver = new IntersectionObserver((entries) => {
      for (const en of entries) {
        if (!en.isIntersecting) continue;
        sumObserver.unobserve(en.target);
        const row = en.target;
        const sum = row.querySelector('[data-sum]');
        if (sum) sum.innerHTML = '<span class="spinner" aria-hidden="true"></span>';
        copiesOf(rec, row.dataset.org).then((copies) => {
          if (sum) sum.textContent = copySummary(copies);
          row.classList.toggle('has-ok', copies.some((c) => c.status.cls === 'st-ok'));
        }, () => {
          if (sum) sum.textContent = 'برای دیدن نسخه‌ها کلیک کنید';
        });
      }
    }, { root: els.paneBook, rootMargin: '200px' });
    for (const row of els.paneBook.querySelectorAll('.lib-row')) sumObserver.observe(row);
  }

  const libsBox = () => els.paneBook.querySelector('[data-drawer-libs]');
  const bannerEl = () => els.paneBook.querySelector('[data-banner]');
  const finderEntry = () => els.paneBook.querySelector('[data-finder-entry]');

  /** the libraries of the current place, or — while the finder is open — the finder itself */
  async function loadDrawerLibs(rec) {
    const box = libsBox();
    if (!box) return;
    try {
      const libs = await librariesOf(rec, filters.ostan, filters.city);
      if (state.selectedRec !== rec) return; // drawer switched meanwhile
      const sorted = [...libs].sort((a, b) => PERSIAN_COLLATOR.compare(a.name, b.name));
      const whole = KJ_CORE.isWholeCountry(filters);
      const banner = bannerEl();
      if (banner && sorted.length) {
        banner.hidden = false;
        banner.innerHTML = `${LIB_ICON}<div><b>موجود در ${fa(sorted.length)} کتابخانه</b>` +
          `<small>${whole ? 'در سراسر کشور' : 'در مکان انتخاب‌شده'} — برای دیدن نسخه‌های هر کتابخانه، روی نامش کلیک کنید.</small></div>`;
      }
      const entry = finderEntry();
      if (entry) entry.hidden = false;
      if (finder && finder.phase !== 'idle') { renderFinder(); return; }
      if (!sorted.length) {
        box.innerHTML = '<div class="libs-none">در کتابخانه‌های این مکان موجود نیست.</div>';
        /* not here? ask the whole country right away (one request) so the hint is ready */
        if (!whole) startFinder();
      } else {
        box.innerHTML = `
          <div class="drawer-libs-title">کتابخانه‌ها</div>
          <div class="lib-rows">${libRowsHtml(sorted)}</div>`;
        observeSummaries(rec);
      }
      /* the card badge follows the same answer */
      const card = /^\d+$/.test(rec) ? document.querySelector(`.card[data-rec="${rec}"]`) : null;
      if (card) setLibCountLabel(card, sorted.length);
    } catch (_) {
      if (state.selectedRec !== rec) return;
      box.innerHTML = '<div class="libs-error"><span>دریافت کتابخانه‌های این مکان ممکن نشد.</span>' +
        '<button type="button" class="btn-retry" data-retry-libs>تلاش دوباره</button></div>';
    }
  }

  /* ---------- find the book in other cities ---------- */
  /* One request to the whole country says whether the book exists anywhere else; then (when the
     user asks) the provinces are checked three at a time, and a province that is opened has its
     cities checked. The current place is left out: its libraries are already in the list above. */
  let finder = null;   // state of the "other cities" view for the open book

  const finderFresh = (f, seq) => finder === f && f.seq === seq && state.selectedRec === f.rec;
  const finderBox = () => libsBox();

  async function startFinder() {
    const f = finder;
    if (!f) return;
    const seq = ++f.seq;
    Object.assign(f, { phase: 'checking', elsewhere: 0, provinces: [], failedProvinces: 0, done: 0, total: 0, openProvince: null, cities: null, failedCities: 0 });
    renderFinder();
    try {
      const [all, here] = await Promise.all([
        librariesEverywhere(f.rec),
        KJ_CORE.isWholeCountry(filters) ? Promise.resolve([]) : librariesOf(f.rec, filters.ostan, filters.city),
      ]);
      if (!finderFresh(f, seq)) return;
      const hereIds = new Set(here.map((l) => l.orgId));
      f.elsewhere = all.filter((l) => !hereIds.has(l.orgId)).length;
      f.phase = !all.length ? 'none' : (f.elsewhere ? 'hint' : 'only-here');
    } catch (_) {
      if (!finderFresh(f, seq)) return;
      f.phase = 'failed';
    }
    renderFinder();
  }

  async function scanProvinces() {
    const f = finder;
    if (!f) return;
    const seq = ++f.seq;
    f.scanned = true;
    Object.assign(f, { phase: 'scanning', done: 0, total: 0, openProvince: null, cities: null });
    renderFinder();
    try {
      const all = await listOstans(filters.orgType);
      if (!finderFresh(f, seq)) return;
      const whole = KJ_CORE.isWholeCountry(filters);
      const targets = all.filter((p) => p.id !== ALL && (whole || p.id !== filters.ostan));
      f.total = targets.length;
      const results = await scanPlaces(f.rec, targets, null, (done) => {
        if (!finderFresh(f, seq)) return;
        f.done = done;
        renderFinder();
      });
      if (!finderFresh(f, seq)) return;
      f.provinces = KJ_CORE.rankScans(results);
      f.failedProvinces = results.filter((r) => r.libs === null).length;
      // nothing answered at all: that is a network problem, not "not found"
      f.phase = (!f.provinces.length && f.failedProvinces === targets.length) ? 'failed' : 'ready';
    } catch (_) {
      if (!finderFresh(f, seq)) return;
      f.phase = 'failed';
    }
    renderFinder();
  }

  async function toggleProvince(id) {
    const f = finder;
    if (!f) return;
    if (f.openProvince === id) {
      f.seq++;
      f.openProvince = null;
      f.cities = null;
      renderFinder();
      return;
    }
    f.openProvince = id;
    await loadCities(id);
  }

  /** checks every city of the open province (the library list of the province is the fallback) */
  async function loadCities(id) {
    const f = finder;
    if (!f) return;
    const seq = ++f.seq;
    f.cities = undefined;            // undefined = loading, null = failed
    f.failedCities = 0;
    renderFinder();
    try {
      const all = await listCities(id);
      if (!finderFresh(f, seq)) return;
      const results = await scanPlaces(f.rec, all.filter((c) => c.id !== ALL), id);
      if (!finderFresh(f, seq)) return;
      f.cities = KJ_CORE.rankScans(results);
      f.failedCities = results.filter((r) => r.libs === null).length;
    } catch (_) {
      if (!finderFresh(f, seq)) return;
      f.cities = null;
    }
    renderFinder();
  }

  /**
   * Entry point from the panel button. In a whole-country search the country-wide check has
   * nothing to add (the book is known to exist), so it goes straight to the province grouping.
   */
  function launchFinder() {
    if (KJ_CORE.isWholeCountry(filters)) scanProvinces(); else startFinder();
  }

  /** «تلاش دوباره» picks up from whichever step broke */
  function finderRetry() {
    if (!finder) return;
    if (finder.scanned) scanProvinces(); else startFinder();
  }

  /** back to the libraries of the current place */
  function closeFinder() {
    const f = finder;
    if (!f) return;
    f.seq++;
    f.phase = 'idle';
    const banner = bannerEl();
    if (banner) banner.hidden = false;
    loadDrawerLibs(f.rec);
  }

  /** title bar of the finder view; in a whole-country search it is a grouping, not "elsewhere" */
  const finderTitle = (whole) => '<div class="finder-head"><div class="drawer-libs-title">' +
    (whole ? 'کتابخانه‌ها بر اساس استان' : 'کتابخانه‌های شهرهای دیگر') +
    `</div><button type="button" class="finder-back" data-finder-close>${CHEV_BACK}<span>${whole ? 'بازگشت' : 'این مکان'}</span></button></div>`;
  const finderStatus = (text) => `<div class="finder-status"><span class="spinner" aria-hidden="true"></span><span>${text}</span></div>`;
  const finderNone = (text) => `<div class="libs-none" style="padding:14px 4px">${text}</div>`;
  const finderError = (label, attr) => '<div class="libs-error"><span>دریافت ممکن نشد.</span>' +
    `<button type="button" class="btn-retry" ${attr}>${label || 'تلاش دوباره'}</button></div>`;

  /** draws the finder into the place of the library list */
  function renderFinder() {
    const f = finder;
    if (!f) return;
    const box = finderBox();
    if (!box) return;
    if (sumObserver) sumObserver.disconnect();
    const banner = bannerEl();
    if (banner) banner.hidden = true;
    const entry = finderEntry();
    if (entry) entry.hidden = true;
    if (f.phase === 'idle') return;

    const whole = KJ_CORE.isWholeCountry(filters);
    let body = '';
    switch (f.phase) {
      case 'checking':
        body = finderStatus('در حال بررسی کتابخانه‌های کل کشور…');
        break;
      case 'none':
        body = finderNone('این کتاب در هیچ کتابخانه‌ای از کشور ثبت نشده است.');
        break;
      case 'only-here':
        body = finderNone('این کتاب فقط در همین مکان انتخاب‌شده موجود است.');
        break;
      case 'failed':
        body = finderError();
        break;
      case 'hint':
        body = `<div class="finder-card"><p>${
          whole ? `این کتاب در ${fa(f.elsewhere)} کتابخانه از سراسر کشور موجود است.`
                : `در مکان فعلی موجود نیست، اما در ${fa(f.elsewhere)} کتابخانه‌ی دیگر کشور ثبت شده است.`
        }</p><button type="button" class="btn-finder-go" data-finder-scan>${whole ? 'نمایش استان‌ها' : 'جستجو در شهرهای دیگر'}</button></div>`;
        break;
      case 'scanning':
        body = `<p class="scan-note">${f.total ? `در حال بررسی استان‌ها… ${fa(f.done)} از ${fa(f.total)}` : 'در حال دریافت فهرست استان‌ها…'}</p>` +
          `<div class="scan-bar"><i style="width:${f.total ? Math.round(100 * f.done / f.total) : 4}%"></i></div>`;
        break;
      case 'ready':
        body = provincesHtml(f);
        break;
    }
    box.innerHTML = finderTitle(whole) + body;
  }

  function provincesHtml(f) {
    const total = f.provinces.reduce((n, p) => n + p.libs.length, 0);
    let html = f.provinces.length
      ? `<p class="finder-note">${fa(f.provinces.length)} استان، ${fa(total)} کتابخانه — انتخاب هر استان، شهرهایش را نشان می‌دهد</p>`
      : finderNone('در استان دیگری پیدا نشد.');
    if (f.failedProvinces) {
      html += `<button type="button" class="link-btn" data-finder-retry>${fa(f.failedProvinces)} استان بررسی نشد — تلاش دوباره</button>`;
    }
    for (const p of f.provinces) {
      const open = f.openProvince === p.place.id;
      html += `
        <button type="button" class="lib-row prov-row" data-province="${esc(p.place.id)}" aria-expanded="${open}">
          <span class="lib-tile" style="--tile-h:${hashHue(p.place.name)}">${LIB_ICON}</span>
          <span class="lib-text">
            <span class="lib-name">${esc(p.place.name)}</span>
            <span class="lib-sum">${fa(p.libs.length)} کتابخانه</span>
          </span>
          ${CHEV_NEXT}
        </button>`;
      if (open) html += citiesHtml(f, p);
    }
    return html;
  }

  function citiesHtml(f, province) {
    if (f.cities === undefined) return finderStatus('در حال بررسی شهرهای این استان…');
    if (f.cities === null) return finderError('تلاش دوباره', 'data-city-retry');
    let html = f.failedCities
      ? `<button type="button" class="link-btn" data-city-retry>${fa(f.failedCities)} شهر بررسی نشد — تلاش دوباره</button>`
      : '';
    /* no city came up with the book (or the province is not split into cities): the province's own list */
    const groups = f.cities.length ? f.cities : [{ place: { id: '', name: '' }, libs: province.libs }];
    for (const c of groups) {
      if (c.place.id) html += `<div class="city-head">${PIN_ICON}<span>${esc(c.place.name)} — ${fa(c.libs.length)} کتابخانه</span></div>`;
      html += `<div class="lib-rows finder-libs">${libRowsHtml(c.libs)}</div>`;
    }
    return html;
  }

  /* ---------- level 2: holdings of one library ---------- */

  const copyCardHtml = (c) => `
      <div class="copy-card c-${c.status.cls.slice(3)}">
        <div class="copy-head">
          <span class="copy-status ${c.status.cls}">${esc(c.status.label)}</span>
          ${c.copyNo ? `<span class="copy-no">نسخه‌ی ${fa(c.copyNo)}</span>` : ''}
          ${c.volume ? `<span class="copy-no">جلد ${fa(c.volume)}</span>` : ''}
          ${c.reservable ? '<span class="copy-reserve">قابل رزرو</span>' : ''}
        </div>
        ${c.section ? `<div class="copy-line"><b>بخش:</b> ${esc(c.section)}</div>` : ''}
        ${c.rade ? `<div class="copy-line"><b>رده:</b> <span dir="auto">${esc(c.rade)}</span></div>` : ''}
        <div class="copy-line"><b>شماره‌ی ثبت:</b> <span dir="auto">${esc(c.regNo) || '—'}</span></div>
        <div class="copy-line"><b>بارکد:</b> <span class="mono">${esc(c.barcode) || '—'}</span></div>
      </div>`;

  function statsHtml(copies) {
    const count = (cls) => copies.filter((c) => c.status.cls === cls).length;
    const tile = (v, label, cls) => `<div class="stat-tile ${cls}"><b>${fa(v)}</b><span>${label}</span></div>`;
    return `<div class="lp-stats">` +
      tile(copies.length, 'نسخه', 't-all') +
      tile(count('st-ok'), 'قابل امانت', 't-ok') +
      tile(count('st-ref'), 'غیرقابل امانت', 't-ref') +
      tile(count('st-gone'), 'مفقود', 't-gone') +
      '</div>';
  }

  /** "where to find it": section, call number, shelf — repeated values are listed once */
  function findItHtml(copies) {
    const distinct = (key) => [...new Set(copies.map((c) => c[key]).filter(Boolean))];
    const parts = [['بخش', distinct('section')], ['رده‌بندی', distinct('rade')], ['شماره‌ی کنترل', distinct('ctrlNo')], ['قفسه', distinct('shelf')]]
      .filter(([, values]) => values.length)
      .map(([label, values]) =>
        `<div class="copy-line"><b>${label}:</b> ${values.map((v) => `<span dir="auto">${esc(v)}</span>`).join('، ')}</div>`)
      .join('');
    if (!parts) return '';
    return `<div class="lp-find"><div class="lp-find-title">${PIN_ICON}<span>جای کتاب در قفسه</span></div>${parts}</div>`;
  }

  /** copies: null = loading, { error: true } = failed, otherwise the list */
  function renderLibraryPane(lib, copies) {
    let body;
    if (copies === null) {
      body = '<div class="sk w60"></div><div class="lp-stats-sk"><span class="sk"></span><span class="sk"></span><span class="sk"></span><span class="sk"></span></div>' +
        '<div class="sk lp-card-sk"></div><div class="sk lp-card-sk"></div>';
    } else if (copies.error) {
      body = '<div class="libs-error"><span>دریافت نسخه‌ها ممکن نشد.</span>' +
        '<button type="button" class="btn-retry" data-retry-copies>تلاش دوباره</button></div>';
    } else if (!copies.length) {
      body = '<div class="libs-none">نسخه‌ای از این کتاب برای این کتابخانه ثبت نشده است.</div>';
    } else {
      body = statsHtml(copies) + findItHtml(copies) +
        `<div class="copies-title">نسخه‌ها (${fa(copies.length)})</div>${LEGEND}` +
        `<div class="copies-grid">${copies.map(copyCardHtml).join('')}</div>`;
    }
    els.paneLibBody.innerHTML = `
      <div class="lp-head">
        <span class="lib-tile lg" style="--tile-h:${hashHue(lib.name)}">${LIB_ICON}</span>
        <div class="lp-head-text">
          <h3>${esc(lib.name)}</h3>
          <div class="lp-book">${esc(state.selectedTitle)}</div>
        </div>
      </div>${body}`;
  }

  let libOpener = null;   // library row that opened the pane; it gets the focus back on return

  function openLibraryPane(lib, opener) {
    const rec = state.selectedRec;
    if (!rec) return;
    state.openLib = lib;
    libOpener = opener || libOpener;
    renderLibraryPane(lib, null);
    els.paneLib.classList.add('open');
    els.paneLib.setAttribute('aria-hidden', 'false');
    els.paneLib.inert = false;
    /* the book pane is covered now: keep it out of the tab order and out of the accessibility tree */
    els.paneBook.setAttribute('aria-hidden', 'true');
    els.paneBook.inert = true;
    els.libBack.focus({ preventScroll: true });
    els.paneLib.scrollTop = 0;
    const current = () => state.selectedRec === rec && state.openLib === lib;
    copiesOf(rec, lib.orgId).then(
      (copies) => { if (current()) renderLibraryPane(lib, copies); },
      () => { if (current()) renderLibraryPane(lib, { error: true }); }
    );
  }

  /** restoreFocus: coming back with the "return" button or Escape lands on the row that was chosen */
  function closeLibraryPane({ restoreFocus = false } = {}) {
    const focusWasInside = els.paneLib.contains(document.activeElement);
    els.paneLib.classList.remove('open');
    els.paneLib.setAttribute('aria-hidden', 'true');
    els.paneLib.inert = true;
    els.paneBook.removeAttribute('aria-hidden');
    els.paneBook.inert = false;
    state.openLib = null;
    /* only when the user was working inside the pane — never steal the focus from the search box */
    if (restoreFocus && focusWasInside && libOpener && libOpener.isConnected) libOpener.focus({ preventScroll: true });
    libOpener = null;
  }

  /* ---------- opening / closing the drawer ---------- */

  /* the panel starts right under the sticky header. The header changes height when the window is
     narrowed (the search bar wraps) or a phone is turned, so the offset is kept in step with it
     instead of being measured once when the panel opens */
  const topbarEl = document.querySelector('.topbar');
  function syncHeaderHeight() {
    document.documentElement.style.setProperty('--header-h', topbarEl.getBoundingClientRect().height + 'px');
  }
  if (typeof ResizeObserver === 'function') new ResizeObserver(syncHeaderHeight).observe(topbarEl);
  window.addEventListener('resize', syncHeaderHeight);
  syncHeaderHeight();

  async function openDrawer(card) {
    const rec = String(card.dataset.rec);
    const row = currentRows.find((r) => String(r.RecordNumber) === rec);
    if (!row) return;

    /* selection ring moves to the clicked card */
    for (const c of document.querySelectorAll('.card.selected')) c.classList.remove('selected');
    card.classList.add('selected');

    const wasOpen = els.drawer.classList.contains('open');
    state.selectedRec = rec;
    state.selectedTitle = clean(row.Titles) || 'بدون عنوان';

    if (wasOpen) {
      /* Google-Images style: content of the open panel swaps with a small fade */
      els.paneBook.classList.add('swap-out');
      await new Promise((r) => setTimeout(r, 170));
      if (state.selectedRec !== rec) return; // another card was clicked meanwhile
    } else {
      showHeader();                 // the panel hangs from the bar: both visible or neither
      els.drawer.classList.add('open');
      els.drawer.setAttribute('aria-hidden', 'false');
      els.drawer.inert = false;
      document.body.classList.add('drawer-open');   /* results step aside with animation */
    }

    closeLibraryPane();
    if (sumObserver) sumObserver.disconnect();
    /* every opening starts the "other cities" view from scratch */
    finder = { rec, phase: 'idle', seq: 0, scanned: false };
    els.paneBook.innerHTML = drawerHtml(row, null);
    syncSaveButtons();
    els.paneBook.classList.remove('swap-out');
    els.paneBook.scrollTop = 0;
    if (!wasOpen) els.drawerClose.focus({ preventScroll: true });   // keyboard users land inside the panel

    /* real cover: hide the generated letter when it loads; drop img when it fails */
    const img = els.paneBook.querySelector('img.cover-img');
    if (img) {
      img.addEventListener('load', () => img.closest('.cover')?.classList.add('has-img'), { once: true });
      img.addEventListener('error', () => img.remove(), { once: true });
      if (img.complete && img.naturalWidth > 0) img.closest('.cover')?.classList.add('has-img');
    }

    /* the bibliographic record and the library list arrive independently */
    const patch = (selector, html) => {
      if (state.selectedRec !== rec) return;
      const box = els.paneBook.querySelector(selector);
      if (box) box.innerHTML = html;
    };
    detailsOf(rec, row.MaterialID, filters.orgType).then((d) => {
      patch('[data-details]', d ? detailRowsHtml(d) : '<div class="libs-none">جزئیات بیشتری برای این کتاب ثبت نشده است.</div>');
      patch('[data-chips]', chipsHtml(d, row));
    }, () => {
      patch('[data-details]', '<div class="libs-none">دریافت مشخصات ممکن نشد؛ با باز کردن دوباره‌ی کتاب دوباره تلاش می‌شود.</div>');
    });
    loadDrawerLibs(rec);
  }

  function closeDrawer() {
    if (!els.drawer.classList.contains('open')) return;
    const opener = document.querySelector('.card.selected');
    const focusWasInside = els.drawer.contains(document.activeElement);
    closeLibraryPane();
    if (sumObserver) sumObserver.disconnect();
    if (finder) finder.seq++;            // whatever the finder was fetching is no longer shown
    els.drawer.classList.remove('open');
    els.drawer.setAttribute('aria-hidden', 'true');
    els.drawer.inert = true;
    document.body.classList.remove('drawer-open');
    for (const c of document.querySelectorAll('.card.selected')) c.classList.remove('selected');
    state.selectedRec = null;
    state.selectedTitle = '';
    /* back to the card that opened the panel — unless the focus is elsewhere (e.g. the search box) */
    if (focusWasInside && opener && opener.isConnected) opener.focus({ preventScroll: true });
  }

  for (const list of [els.cards, els.savedCards]) {
    list.addEventListener('click', (e) => {
      const card = e.target.closest('.card[data-rec]');
      if (card) { openDrawer(card); return; }
    });
    list.addEventListener('keydown', (e) => {
      if (e.key !== 'Enter' && e.key !== ' ') return;
      const card = e.target.closest('.card[data-rec]');
      if (!card || e.target !== card) return;   // the save button inside the card keeps its own keys
      e.preventDefault();
      openDrawer(card);
    });
  }

  /* bookmark buttons: handled in the capture phase so the click never reaches the card behind them */
  document.addEventListener('click', (e) => {
    const btn = e.target.closest('[data-bm]');
    if (!btn) return;
    const row = currentRows.find((r) => String(r.RecordNumber) === String(btn.dataset.bm));
    if (!row) return;
    e.preventDefault();
    e.stopPropagation();
    const removed = toggleBookmark(row);
    if (removed) toast(`«${clean(row.Titles) || 'این کتاب'}» از ذخیره‌شده‌ها برداشته شد`, 'واگردانی', () => restoreBookmark(removed));
    else toast('ذخیره شد');
  }, true);

  els.paneBook.addEventListener('click', (e) => {
    if (!state.selectedRec) return;
    if (e.target.closest('[data-retry-libs]')) { loadDrawerLibs(state.selectedRec); return; }
    if (e.target.closest('[data-finder-start]')) { launchFinder(); return; }
    if (e.target.closest('[data-finder-close]')) { closeFinder(); return; }
    if (e.target.closest('[data-finder-scan]')) { scanProvinces(); return; }
    if (e.target.closest('[data-finder-retry]')) { finderRetry(); return; }
    const prov = e.target.closest('[data-province]');
    if (prov) { toggleProvince(prov.dataset.province); return; }
    if (e.target.closest('[data-city-retry]') && finder && finder.openProvince) { loadCities(finder.openProvince); return; }
    const row = e.target.closest('.lib-row[data-org]');
    if (row) openLibraryPane({ orgId: row.dataset.org, name: row.dataset.name }, row);
  });
  els.paneLib.addEventListener('click', (e) => {
    if (e.target.closest('[data-retry-copies]') && state.openLib) openLibraryPane(state.openLib);
  });
  els.libBack.addEventListener('click', () => closeLibraryPane({ restoreFocus: true }));

  els.drawerClose.addEventListener('click', closeDrawer);
  /* scrolling inside the drawer must never scroll the main page (even at its top/bottom edge) */
  els.drawer.addEventListener('wheel', (e) => {
    const c = els.paneLib.classList.contains('open') ? els.paneLib : els.paneBook;
    const noOverflow = c.scrollHeight <= c.clientHeight + 1;
    const atTop = c.scrollTop <= 0 && e.deltaY < 0;
    const atBottom = c.scrollTop + c.clientHeight >= c.scrollHeight - 1 && e.deltaY > 0;
    if (noOverflow || atTop || atBottom) e.preventDefault();
  }, { passive: false });
  /** Escape closes the top-most layer: the library pane first, then the book panel */
  function closeTopPanel() {
    if (els.paneLib.classList.contains('open')) closeLibraryPane({ restoreFocus: true });
    else if (els.drawer.classList.contains('open')) closeDrawer();
    else if (advancedIsOpen()) setAdvanced(false);
  }
  /* the search box handles its own Escape (and keeps the typed text); the about dialog closes itself */
  document.addEventListener('keydown', (e) => {
    if (e.key !== 'Escape' || e.defaultPrevented || els.aboutDialog.open) return;
    closeTopPanel();
  });

  /* ---------- states ---------- */
  function showState(which) {
    els.resultsSection.classList.remove('hidden');
    els.emptyState.classList.toggle('hidden', which !== 'empty');
    els.errorState.classList.toggle('hidden', which !== 'error');
    els.loadMore.classList.toggle('hidden', which !== 'results');
    if (which === 'empty' || which === 'error') els.cards.innerHTML = '';
  }

  function setLoading(on) {
    state.loading = on;
    els.btnSearch.disabled = on;
    els.btnSearch.querySelector('span').textContent = on ? 'در حال جستجو…' : 'جستجو';
  }

  /** the line under the last card: more on the way / retry / that was all */
  function renderLoadMore() {
    const el = els.loadMore;
    if (state.loadingMore) {
      el.innerHTML = '<span class="spinner" aria-hidden="true"></span><span>کتاب‌های بیشتر…</span>';
    } else if (state.loadMoreFailed) {
      el.innerHTML = '<span>کتاب‌های بیشتر بارگذاری نشد</span><button type="button" class="btn-retry" data-retry-more>تلاش دوباره</button>';
    } else if (state.endReached && currentRows.length > PAGE_SIZE) {
      el.textContent = `همه‌ی ${fa(state.total)} نتیجه نمایش داده شد`;
    } else {
      el.innerHTML = '';
    }
  }

  /* ---------- search flow: page 1 now, the next pages while scrolling ---------- */
  let currentRows = [];
  const currentFilters = (query) => ({ ...filters, query });

  /**
   * «N نتیجه برای «query»» and, right next to it, the scope chip: where this search looked
   * (the whole country, a province or a city). Tapping the chip opens the filters — from a results
   * list that is the only way in, since the header shows nothing but the search itself.
   */
  function resultsTitleHtml(query, total) {
    const scope = esc(KJ_CORE.scopeChipLabel(filters, optionsOf(els.fOstan), optionsOf(els.fCity)));
    return `${fa(total)} نتیجه برای <mark>«${esc(query)}»</mark>` +
      ` <button type="button" class="scope-chip" aria-haspopup="true" aria-controls="advancedPanel" aria-expanded="${advancedIsOpen()}"` +
      ` aria-label="مکان جستجو: ${scope} — تغییر مکان" title="مکان جستجو">` +
      '<svg viewBox="0 0 24 24" width="14" height="14" aria-hidden="true"><path fill="currentColor" d="M12 2C8.13 2 5 5.13 5 9c0 5.25 7 13 7 13s7-7.75 7-13c0-3.87-3.13-7-7-7zm0 9.5a2.5 2.5 0 0 1 0-5 2.5 2.5 0 0 1 0 5z"/></svg>' +
      `<span>${scope}</span>` +
      '<svg viewBox="0 0 24 24" width="16" height="16" aria-hidden="true"><path fill="currentColor" d="M7.41 8.59 12 13.17l4.59-4.58L18 10l-6 6-6-6z"/></svg>' +
      '</button>';
  }

  async function runSearch(query) {
    query = clean(query);
    if (!query) { els.query.focus(); return; }
    /* searching with the panel open takes the selections on screen */
    if (advancedIsOpen()) applyFilters();
    const seq = ++state.searchSeq;
    if (state.abort) state.abort.abort();   // the previous search is no longer wanted
    state.abort = new AbortController();
    state.lastQuery = query;
    state.page = 0;
    state.endReached = false;
    state.loadMoreFailed = false;
    state.loadingMore = false;

    state.view = 'results';
    mountSearchInHeader();     /* the search box moves into the sticky header */
    hideSuggestions();
    closeDrawer();
    setAdvanced(false);
    setLoading(true);
    els.resultsSection.classList.remove('hidden');
    els.savedSection.classList.add('hidden');
    els.emptyState.classList.add('hidden');
    els.errorState.classList.add('hidden');
    els.loadMore.classList.add('hidden');
    skeletonCards(6);
    currentRows = [];
    showHeader();
    window.scrollTo({ top: 0, behavior: 'smooth' });

    try {
      const { total, rows } = await search({
        filters: currentFilters(query), page: 1, pageSize: PAGE_SIZE, signal: state.abort.signal,
      });
      if (seq !== state.searchSeq) return;

      currentRows = KJ_CORE.mergeRows([], rows);
      state.total = total;
      state.page = 1;
      state.endReached = KJ_CORE.noMorePages(currentRows, rows.length, total);
      pushRecent(query);   // only a search that got an answer
      els.resultsInfo.innerHTML = resultsTitleHtml(query, total);
      if (!currentRows.length) { showState('empty'); return; }
      els.cards.innerHTML = '';
      appendCards(els.cards, currentRows);
      showState('results');
      renderLoadMore();
    } catch (err) {
      if (seq !== state.searchSeq) return;
      currentRows = [];
      els.errorMsg.textContent = 'جزئیات فنی: ' + (err && err.message ? err.message : 'نامشخص');
      showState('error');
    } finally {
      if (seq === state.searchSeq) setLoading(false);
    }
  }

  /**
   * Fetches the next page and appends it. Does nothing when there is no next page, while a page
   * is already on its way, or after a failed page (that one waits for «تلاش دوباره»).
   */
  async function loadMore() {
    if (state.view !== 'results' || state.loading || state.loadingMore || state.endReached
        || state.loadMoreFailed || !state.lastQuery) return;
    const seq = state.searchSeq;
    const next = state.page + 1;
    state.loadingMore = true;
    renderLoadMore();
    try {
      const { rows } = await search({
        filters: currentFilters(state.lastQuery), page: next, pageSize: PAGE_SIZE, signal: state.abort.signal,
      });
      if (seq !== state.searchSeq) return;
      const merged = KJ_CORE.mergeRows(currentRows, rows);
      const added = merged.slice(currentRows.length);
      state.endReached = KJ_CORE.noMorePages(merged, added.length, state.total);
      currentRows = merged;
      state.page = next;
      appendCards(els.cards, added);
    } catch (err) {
      if (seq !== state.searchSeq) return;
      state.loadMoreFailed = true;   // the cards on screen stay; the line below offers a retry
    } finally {
      if (seq === state.searchSeq) { state.loadingMore = false; renderLoadMore(); }
    }
  }

  /** «تلاش دوباره»: no results at all → search again from page 1; otherwise just the page that failed */
  function retry() {
    if (!currentRows.length) runSearch(state.lastQuery);
    else { state.loadMoreFailed = false; renderLoadMore(); loadMore(); }
  }

  /* the status line doubles as the sentinel: coming near its place asks for the next page */
  const moreObserver = typeof IntersectionObserver === 'function'
    ? new IntersectionObserver((entries) => {
        for (const en of entries) if (en.isIntersecting) loadMore();
      }, { rootMargin: '900px' })
    : null;
  if (moreObserver) moreObserver.observe(els.loadMore);
  els.loadMore.addEventListener('click', (e) => {
    if (e.target.closest('[data-retry-more]')) retry();
  });
  /* and the same ask from the scroll position itself, so the next page does not depend on the
     observer: a browser that throttles observers (background tab, slow frames) still gets it */
  window.addEventListener('scroll', () => {
    if (state.view !== 'results') return;
    if (window.scrollY + window.innerHeight >= document.documentElement.scrollHeight - window.innerHeight * 1.5) loadMore();
  }, { passive: true });

  /* the form must never navigate */
  els.form.addEventListener('submit', (e) => { e.preventDefault(); runSearch(els.query.value); });
  els.btnRetry.addEventListener('click', retry);

  /* ---------- about: version, update check, project links ---------- */
  els.btnAbout.addEventListener('click', () => {
    els.aboutVersion.textContent = fa(APP_VERSION);
    if (typeof els.aboutDialog.showModal === 'function') els.aboutDialog.showModal();
    else els.aboutDialog.setAttribute('open', '');
  });

  let updateToken = 0;
  function setUpdateStatus(kind, latest, url) {
    const pill = els.aboutUpdatePill;
    const btn = els.btnCheckUpdate;
    btn.hidden = false;
    btn.disabled = false;
    btn.onclick = null;
    if (kind === 'checking') {
      pill.className = 'copy-status st-idle';
      pill.textContent = '…';
      els.aboutUpdateText.textContent = 'در حال بررسی…';
      btn.hidden = true;
    } else if (kind === 'available') {
      pill.className = 'copy-status st-ref';
      pill.textContent = 'نسخه‌ی جدید';
      els.aboutUpdateText.textContent = `نسخه‌ی ${fa(latest)} منتشر شده است. اپ اندروید را از صفحه‌ی انتشارها بگیرید؛ وب‌اپ با به‌روزرسانی کردن ریپو تازه می‌شود.`;
      btn.textContent = 'دریافت';
      btn.onclick = () => window.open(url, '_blank', 'noopener');
    } else if (kind === 'latest') {
      pill.className = 'copy-status st-ok';
      pill.textContent = 'به‌روز';
      els.aboutUpdateText.textContent = 'شما آخرین نسخه‌ی برنامه را دارید.';
      btn.textContent = 'بررسی دوباره';
    } else {
      pill.className = 'copy-status st-gone';
      pill.textContent = 'نامشخص';
      els.aboutUpdateText.textContent = 'بررسی ممکن نشد؛ اینترنت را بررسی کنید.';
      btn.textContent = 'تلاش دوباره';
    }
  }

  /** asks GitHub for the latest release and compares it with APP_VERSION (never blocks, never throws) */
  async function checkUpdate() {
    const token = ++updateToken;
    setUpdateStatus('checking');
    const ctrl = typeof AbortController === 'function' ? new AbortController() : null;
    const timer = ctrl ? setTimeout(() => ctrl.abort(), 12000) : null;
    try {
      const r = await fetch(GITHUB.latestApi, {
        headers: { Accept: 'application/vnd.github+json' },
        cache: 'no-store',
        signal: ctrl ? ctrl.signal : undefined,
      });
      if (!r.ok) throw new Error('HTTP ' + r.status);
      const j = await r.json();
      if (token !== updateToken) return;
      const latest = String(j.tag_name || '').replace(/^v/, '').trim();
      const url = j.html_url || GITHUB.releases + '/latest';
      if (latest && KJ_CORE.isNewer(latest, APP_VERSION)) setUpdateStatus('available', latest, url);
      else setUpdateStatus('latest', latest);
    } catch (_) {
      if (token !== updateToken) return;
      setUpdateStatus('failed');
    } finally {
      if (timer) clearTimeout(timer);
    }
  }
  els.btnCheckUpdate.addEventListener('click', checkUpdate);

  /* ---------- init ---------- */
  (async function init() {
    syncSaveButtons();
    syncClear();
    const mode = await initApi();
    els.modeBadge.textContent = mode === 'helper'
      ? 'اجرای محلی فعال'
      : 'اتصال مستقیم به سامانه';

    // fast placeholders first («همه» everywhere), then the live lists; the saved filters stay on top
    fillSelect(els.fOrgType, [{ id: KJ_CORE.DEFAULT_FILTERS.orgType, name: 'نهاد کتابخانه‌های عمومی کشور' }], filters.orgType);
    fillSelect(els.fOstan, [{ id: ALL, name: 'همه استان ها' }], ALL);
    fillSelect(els.fCity, [{ id: ALL, name: 'همه شهرها' }], ALL);
    fillSelect(els.fLib, [{ id: ALL, name: 'همه کتابخانه ها' }], ALL);
    fillSelect(els.fLang, [{ id: ALL, name: 'همه زبان ها' }], ALL);
    fillSelect(els.fMat, [{ id: ALL, name: 'همه ماده ها' }], ALL);
    fillSelect(els.fField, [{ id: KJ_CORE.DEFAULT_FILTERS.field, name: 'عنوان' }], filters.field);
    els.fMatch.value = KJ_CORE.DEFAULT_FILTERS.match;
    els.fOrder.value = KJ_CORE.DEFAULT_FILTERS.order;
    syncFilterIndicators();

    // the place from the internet runs alongside the lists; the decision waits for both
    const probe = placeState.mode === AUTO ? detectPlace() : null;

    try {
      fillSelect(els.fOrgType, await listLibTypes(), filters.orgType);
      fillSelect(els.fLang, await listLanguages(), filters.lang);
      fillSelect(els.fMat, await listMaterials(), filters.mat);
    } catch (err) { console.warn('meta load failed', err); }
    // the dependent lists for the saved province/city; a value that no longer exists falls back
    try {
      setSelects(filters);
      await startChains(['ostans', 'fields'], filters);
      filters = KJ_CORE.normalizeFilters(selectValues());
      writeJson(LS_FILTERS, filters);
      syncFilterIndicators();
    } catch (err) { console.warn('meta load failed', err); }

    if (probe) applyDetection(await probe);
    renderLocationHint();

    focusQuery();
  })();
})();
