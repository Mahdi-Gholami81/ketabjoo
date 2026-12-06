/* ===== Ketabjoo — UI logic ===== */
(() => {
  'use strict';

  /* ---------- defaults (user spec) ---------- */
  const DEFAULTS = {
    orgType: '10000',   // نهاد کتابخانه‌های عمومی کشور
    ostan:   '10031',   // استان قم
    city:    '11284',   // شهر قم
    lib:     '10101010',// همه کتابخانه ها
    lang:    '10101010',// همه زبان ها
    mat:     '10101010',// همه ماده ها
    order:   'onvan_a', // عنوان — صعودی
    field:   'b200_a',  // عنوان
    match:   'like',
  };

  const $ = (id) => document.getElementById(id);
  const els = {
    modeBadge: $('modeBadge'), hero: $('hero'), form: $('searchForm'),
    searchWrap: $('searchWrap'), suggest: $('suggest'), query: $('queryInput'), btnSearch: $('btnSearch'),
    btnAdvanced: $('btnAdvanced'), advancedPanel: $('advancedPanel'),
    fOrgType: $('fOrgType'), fOstan: $('fOstan'), fCity: $('fCity'), fLib: $('fLib'),
    fLang: $('fLang'), fMat: $('fMat'), fField: $('fField'), fMatch: $('fMatch'), fOrder: $('fOrder'),
    resultsSection: $('resultsSection'), resultsInfo: $('resultsInfo'),
    cards: $('cards'), emptyState: $('emptyState'), errorState: $('errorState'),
    errorMsg: $('errorMsg'), btnRetry: $('btnRetry'), pager: $('pager'), pageSize: $('pageSize'),
    brandBtn: $('brandBtn'), topbarSearch: $('topbarSearch'),
    heroFormSlot: $('heroFormSlot'), heroAdvSlot: $('heroAdvSlot'),
    drawer: $('drawer'),
    drawerClose: $('drawerClose'), drawerContent: $('drawerContent'),
    paneBook: $('paneBook'), paneLib: $('paneLib'), paneLibBody: $('paneLibBody'), libBack: $('libBack'),
    btnSaved: $('btnSaved'), savedCount: $('savedCount'),
    savedSection: $('savedSection'), savedInfo: $('savedInfo'),
    savedCards: $('savedCards'), savedEmpty: $('savedEmpty'),
    toast: $('toast'),
  };

  const state = {
    view: 'home',          // 'home' | 'results' | 'saved'
    page: 1, pageSize: 10, total: 0, lastQuery: '',
    loading: false, searchSeq: 0, abort: null,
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

  function fillSelect(sel, items, preferred) {
    sel.innerHTML = '';
    for (const it of items) {
      const o = document.createElement('option');
      o.value = it.id; o.textContent = it.name;
      sel.appendChild(o);
    }
    const val = preferred && items.some(i => i.id === preferred) ? preferred : (items[0] && items[0].id);
    if (val) sel.value = val;
  }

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

  /* ---------- books saved on this device ---------- */
  const LS_BOOKMARKS = 'kj_bookmarks_v1';

  const readJson = (key, fallback) => {
    try { const v = JSON.parse(localStorage.getItem(key)); return v ?? fallback; } catch (_) { return fallback; }
  };
  const writeJson = (key, value) => {
    try { localStorage.setItem(key, JSON.stringify(value)); } catch (_) { /* private mode or full storage */ }
  };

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
      else if (code === 0x200C || (code >= 0x200D && code <= 0x200F) ||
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
    runSearch(1);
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

  els.query.addEventListener('focus', renderSuggestions);
  /* the box is often focused already (auto-focus on the home page): a click on a focused box
     fires no focus event, so the list has to be asked for here too */
  els.query.addEventListener('click', renderSuggestions);
  els.query.addEventListener('input', renderSuggestions);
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

  /* ---------- advanced panel ---------- */
  function setAdvanced(open) {
    els.btnAdvanced.classList.toggle('open', open);
    els.btnAdvanced.setAttribute('aria-expanded', String(open));
    els.advancedPanel.hidden = false; // keep in flow; animate via max-height
    els.advancedPanel.classList.toggle('open', open);
  }
  els.btnAdvanced.addEventListener('click', () => setAdvanced(!els.advancedPanel.classList.contains('open')));

  /* ---------- views: outside home the search box lives in the header ---------- */
  function mountSearchInHeader() {
    if (document.body.classList.contains('search-mode')) return;
    document.body.classList.add('search-mode');
    els.topbarSearch.appendChild(els.searchWrap);
    els.topbarSearch.appendChild(els.btnAdvanced);
    els.topbarSearch.appendChild(els.advancedPanel);
  }

  function showHome() {
    closeDrawer();
    state.searchSeq++;            // cancel in-flight work
    if (state.abort) state.abort.abort();
    if (countObserver) countObserver.disconnect();
    state.view = 'home';
    document.body.classList.remove('search-mode');
    els.heroFormSlot.appendChild(els.searchWrap);
    els.heroAdvSlot.appendChild(els.btnAdvanced);
    els.hero.appendChild(els.advancedPanel);
    els.resultsSection.classList.add('hidden');
    els.savedSection.classList.add('hidden');
    els.cards.innerHTML = '';
    currentRows = [];
    state.selectedRec = null;
    els.hero.classList.remove('compact');
    els.resultsInfo.textContent = '…';
    setAdvanced(false);
    hideSuggestions();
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
    window.scrollTo({ top: 0, behavior: 'smooth' });
  }

  els.brandBtn.addEventListener('click', showHome);
  els.btnSaved.addEventListener('click', showSaved);

  /* ---------- cascading selects ---------- */
  async function loadOstans(preferred = DEFAULTS.ostan) {
    fillSelect(els.fOstan, await listOstans(els.fOrgType.value), preferred);
    await loadCities();
  }
  async function loadCities(preferred = DEFAULTS.city) {
    fillSelect(els.fCity, await listCities(els.fOstan.value), preferred);
    await loadLibs();
  }
  async function loadLibs(preferred = DEFAULTS.lib) {
    fillSelect(els.fLib, await listLibs(els.fCity.value), preferred);
  }
  async function loadFields(preferred = DEFAULTS.field) {
    fillSelect(els.fField, await listFields(els.fMat.value), preferred);
  }

  els.fOrgType.addEventListener('change', () => { loadOstans().catch(console.error); });
  els.fOstan.addEventListener('change', () => { loadCities().catch(console.error); });
  els.fCity.addEventListener('change', () => { loadLibs().catch(console.error); });
  els.fMat.addEventListener('change', () => { loadFields().catch(console.error); });

  /* ---------- filters snapshot ---------- */
  function currentFilters(query) {
    return {
      orgType: els.fOrgType.value, ostan: els.fOstan.value, city: els.fCity.value,
      lib: els.fLib.value, lang: els.fLang.value, mat: els.fMat.value,
      order: els.fOrder.value, field: els.fField.value, match: els.fMatch.value,
      query,
    };
  }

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

  /** fills a card grid and wires what the cards need (fallbacks, library counts, save state) */
  function paintCards(container, rows) {
    container.innerHTML = rows.map(cardHtml).join('');
    /* graceful fallbacks: broken real cover → generated cover, broken icon → built-in glyph.
       once a real cover loads, the generated letter underneath is hidden */
    for (const img of container.querySelectorAll('img.cover-img')) {
      const cover = img.closest('.cover');
      img.addEventListener('load', () => cover && cover.classList.add('has-img'), { once: true });
      img.addEventListener('error', () => img.remove(), { once: true });
      if (img.complete && img.naturalWidth > 0 && cover) cover.classList.add('has-img');
    }
    for (const img of container.querySelectorAll('img.mat-icon')) {
      img.addEventListener('error', () => {
        if (img.dataset.fallback) { img.style.display = 'none'; return; }
        img.dataset.fallback = '1';
        img.src = FALLBACK_ICON;
      }, { once: true });
    }
    /* library counts only for cards that are (about to be) on screen */
    for (const card of container.querySelectorAll('.card[data-rec]')) {
      if (countObserver) countObserver.observe(card); else fetchLibCount(card, card.dataset.rec);
    }
    syncSaveButtons();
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

  const renderRows = (rows) => paintCards(els.cards, rows);

  async function fetchLibCount(card, rec) {
    try {
      const libs = await librariesOf(rec, els.fOstan.value, els.fCity.value);
      setLibCountLabel(card, libs.length);
    } catch (_) {
      /* a failed request is "unknown", not "not in any library" */
      if (card.isConnected) card.querySelector('.lib-count').textContent = 'کتابخانه‌ها: نامشخص';
    }
  }

  function setLibCountLabel(card, n) {
    const label = card.querySelector('.lib-count');
    if (!label || !card.isConnected) return;
    label.textContent = n > 0
      ? `موجود در ${fa(n)} کتابخانه`
      : 'در کتابخانه‌ها موجود نیست';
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
    els.savedInfo.innerHTML = `${fa(currentRows.length)} کتاب ذخیره‌شده`;
    els.savedEmpty.classList.toggle('hidden', currentRows.length > 0);
    paintCards(els.savedCards, currentRows);
  }

  /* ---------- details drawer: level 1 = the book, level 2 = holdings of one library ---------- */
  const LIB_ICON = '<svg viewBox="0 0 24 24" width="22" height="22" aria-hidden="true"><path fill="currentColor" d="M6.5 10h-2v7h2v-7zm6 0h-2v7h2v-7zm8.5 9H2v2h19v-2zm-2.5-9h-2v7h2v-7zm-7-6.74L16.71 6H6.29l5.21-2.74m0-2.26L2 6v2h19V6l-9.5-5z"/></svg>';
  const CHEV_NEXT = '<svg class="chev" viewBox="0 0 24 24" width="20" height="20" aria-hidden="true"><path fill="currentColor" d="M9.29 6.71a1 1 0 0 0 0 1.41L13.17 12l-3.88 3.88a1 1 0 1 0 1.41 1.41l4.59-4.59a1 1 0 0 0 0-1.41L10.7 6.7a1 1 0 0 0-1.41 0z"/></svg>';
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

  async function loadDrawerLibs(rec) {
    const box = els.paneBook.querySelector('[data-drawer-libs]');
    const banner = els.paneBook.querySelector('[data-banner]');
    if (!box) return;
    try {
      const libs = await librariesOf(rec, els.fOstan.value, els.fCity.value);
      if (state.selectedRec !== rec) return; // drawer switched meanwhile
      const sorted = [...libs].sort((a, b) => PERSIAN_COLLATOR.compare(a.name, b.name));
      if (!sorted.length) {
        box.innerHTML = '<div class="libs-none">در کتابخانه‌های انتخاب‌شده موجود نیست.</div>';
      } else {
        box.innerHTML = `
          <div class="drawer-libs-title">کتابخانه‌ها</div>
          <div class="lib-rows">${libRowsHtml(sorted)}</div>`;
        observeSummaries(rec);
      }
      if (banner) {
        banner.hidden = false;
        banner.innerHTML = `${LIB_ICON}<div><b>موجود در ${fa(sorted.length)} کتابخانه</b>` +
          '<small>برای دیدن نسخه‌های هر کتابخانه، روی نامش کلیک کنید.</small></div>';
      }
      /* the card badge follows the same answer */
      const card = /^\d+$/.test(rec) ? document.querySelector(`.card[data-rec="${rec}"]`) : null;
      if (card) setLibCountLabel(card, sorted.length);
    } catch (_) {
      if (state.selectedRec !== rec) return;
      box.innerHTML = '<div class="libs-error"><span>دریافت کتابخانه‌ها ممکن نشد.</span>' +
        '<button type="button" class="btn-retry" data-retry-libs>تلاش دوباره</button></div>';
    }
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
      els.drawer.classList.add('open');
      els.drawer.setAttribute('aria-hidden', 'false');
      els.drawer.inert = false;
      document.body.classList.add('drawer-open');   /* results step aside with animation */
    }

    closeLibraryPane();
    if (sumObserver) sumObserver.disconnect();
    els.paneBook.innerHTML = drawerHtml(row, null);
    syncSaveButtons();
    els.paneBook.classList.remove('swap-out');
    els.paneBook.scrollTop = 0;
    if (!wasOpen) els.drawerClose.focus({ preventScroll: true });   // keyboard users land inside the panel

    /* real cover: hide the generated letter when it loads; drop img when it fails */
    const img = els.paneBook.querySelector('img.cover-img');
    if (img) {
      const cover = img.closest('.cover');
      img.addEventListener('load', () => cover && cover.classList.add('has-img'), { once: true });
      img.addEventListener('error', () => img.remove(), { once: true });
      if (img.complete && img.naturalWidth > 0 && cover) cover.classList.add('has-img');
    }

    /* the bibliographic record and the library list arrive independently */
    const patch = (selector, html) => {
      if (state.selectedRec !== rec) return;
      const box = els.paneBook.querySelector(selector);
      if (box) box.innerHTML = html;
    };
    detailsOf(rec, row.MaterialID, els.fOrgType.value).then((d) => {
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
    if (els.paneLib.classList.contains('open')) closeLibraryPane({ restoreFocus: true }); else closeDrawer();
  }
  /* the search box handles its own Escape (and keeps the typed text) */
  document.addEventListener('keydown', (e) => {
    if (e.key !== 'Escape' || e.defaultPrevented) return;
    closeTopPanel();
  });

  /* ---------- pager ---------- */
  function renderPager() {
    const pages = Math.max(1, Math.ceil(state.total / state.pageSize));
    const cur = state.page;
    const btn = (label, page, opts = {}) =>
      `<button type="button" data-page="${page}" ${opts.disabled ? 'disabled' : ''} class="${opts.active ? 'active' : ''}">${label}</button>`;
    const dots = '<span class="dots">…</span>';

    let nums = [];
    const win = 2;
    for (let p = Math.max(1, cur - win); p <= Math.min(pages, cur + win); p++) {
      nums.push(btn(fa(p), p, { active: p === cur }));
    }
    if (cur - win > 1) nums.unshift(dots);
    if (cur - win > 2) nums.unshift(btn(fa(1), 1));
    if (cur + win < pages) nums.push(dots);
    if (cur + win < pages - 1) nums.push(btn(fa(pages), pages));

    els.pager.innerHTML =
      btn('اول', 1, { disabled: cur === 1 }) +
      btn('قبلی', cur - 1, { disabled: cur === 1 }) +
      nums.join('') +
      btn('بعدی', cur + 1, { disabled: cur === pages }) +
      btn('آخر', pages, { disabled: cur === pages });
    els.pager.classList.toggle('hidden', pages <= 1);
  }

  els.pager.addEventListener('click', (e) => {
    const b = e.target.closest('button[data-page]');
    if (!b || b.disabled) return;
    runSearch(parseInt(b.dataset.page, 10));
  });

  /* ---------- states ---------- */
  function showState(which) {
    els.resultsSection.classList.remove('hidden');
    els.emptyState.classList.toggle('hidden', which !== 'empty');
    els.errorState.classList.toggle('hidden', which !== 'error');
    els.pager.classList.toggle('hidden', which !== 'results');
    if (which === 'empty' || which === 'error') els.cards.innerHTML = '';
  }

  function setLoading(on) {
    state.loading = on;
    els.btnSearch.disabled = on;
    els.btnSearch.querySelector('span').textContent = on ? 'در حال جستجو…' : 'جستجو';
  }

  /* ---------- search flow ---------- */
  let currentRows = [];

  async function runSearch(page = 1) {
    const query = clean(els.query.value);
    if (!query) { els.query.focus(); return; }
    const seq = ++state.searchSeq;
    if (state.abort) state.abort.abort();   // the previous search is no longer wanted
    state.abort = new AbortController();
    state.page = page;
    state.pageSize = parseInt(els.pageSize.value, 10);
    state.lastQuery = query;

    state.view = 'results';
    mountSearchInHeader();     /* the search box moves into the sticky header */
    hideSuggestions();
    closeDrawer();
    setLoading(true);
    els.resultsSection.classList.remove('hidden');
    els.savedSection.classList.add('hidden');
    els.emptyState.classList.add('hidden');
    els.errorState.classList.add('hidden');
    els.pager.classList.add('hidden');
    skeletonCards(6);
    window.scrollTo({ top: 0, behavior: 'smooth' });

    try {
      const { total, rows } = await search({
        filters: currentFilters(query), page, pageSize: state.pageSize, signal: state.abort.signal,
      });
      if (seq !== state.searchSeq) return;

      currentRows = rows;
      state.total = total;
      if (page === 1) pushRecent(query);   // only a search that got an answer, not paging
      if (!rows.length) { currentRows = []; showState('empty'); return; }

      els.resultsInfo.innerHTML = `${fa(total)} نتیجه برای <mark>«${esc(query)}»</mark>`;
      renderRows(rows);
      renderPager();
    } catch (err) {
      if (seq !== state.searchSeq) return;
      currentRows = [];
      els.errorMsg.textContent = 'جزئیات فنی: ' + (err && err.message ? err.message : 'نامشخص');
      showState('error');
    } finally {
      if (seq === state.searchSeq) setLoading(false);
    }
  }

  /* the form must never navigate */
  els.form.addEventListener('submit', (e) => { e.preventDefault(); runSearch(1); });
  els.btnRetry.addEventListener('click', () => runSearch(state.page));
  els.pageSize.addEventListener('change', () => runSearch(1));

  /* ---------- init ---------- */
  (async function init() {
    syncSaveButtons();
    const mode = await initApi();
    els.modeBadge.textContent = mode === 'helper'
      ? 'اجرای محلی فعال'
      : 'اتصال مستقیم به سامانه';

    // fast defaults first, then live metadata
    fillSelect(els.fOstan, [{ id: DEFAULTS.ostan, name: 'استان قم' }], DEFAULTS.ostan);
    fillSelect(els.fCity, [{ id: DEFAULTS.city, name: 'قم' }], DEFAULTS.city);
    fillSelect(els.fLib, [{ id: DEFAULTS.lib, name: 'همه کتابخانه ها' }], DEFAULTS.lib);
    fillSelect(els.fLang, [{ id: DEFAULTS.lang, name: 'همه زبان ها' }], DEFAULTS.lang);
    fillSelect(els.fMat, [{ id: DEFAULTS.mat, name: 'همه ماده ها' }], DEFAULTS.mat);
    fillSelect(els.fField, [{ id: DEFAULTS.field, name: 'عنوان' }], DEFAULTS.field);

    try {
      fillSelect(els.fOrgType, await listLibTypes(), DEFAULTS.orgType);
      await loadOstans();
    } catch (err) { console.warn('meta load failed', err); }
    try {
      fillSelect(els.fLang, await listLanguages(), DEFAULTS.lang);
      fillSelect(els.fMat, await listMaterials(), DEFAULTS.mat);
      await loadFields();
    } catch (err) { console.warn('meta load failed', err); }

    focusQuery();
  })();
})();
