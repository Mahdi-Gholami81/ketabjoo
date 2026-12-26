/* ===== Ketabjoo — pure helpers shared by the UI =====
 * No DOM, no network: the same rules the Android app has in data/Filters.kt and api/Locator.kt.
 * Kept apart from app.js so they can be unit-tested with `node --test app/tests`.
 */
(function (root) {
  'use strict';

  /** «همه» in the catalog's dropdowns (all provinces / cities / libraries / languages / materials) */
  const ALL = '10101010';

  /** Default filters: every public library in the country */
  const DEFAULT_FILTERS = Object.freeze({
    orgType: '10000',   // نهاد کتابخانه‌های عمومی کشور
    ostan: ALL,
    city: ALL,
    lib: ALL,
    lang: ALL,
    mat: ALL,
    order: 'onvan_a',   // عنوان — صعودی
    field: 'b200_a',    // عنوان
    match: 'like',      // شامل باشد
  });

  /** the search covers the whole country, not one province or city */
  const isWholeCountry = (f) => f.ostan === ALL;

  /**
   * Keeps `preferred` when it is in the list; otherwise «همه», otherwise the first item.
   * This is what makes the province → city → library chain behave: changing the province drops a
   * city that is no longer in the list onto «all cities», never onto a hard-wired default.
   */
  function pickId(items, preferred) {
    if (preferred != null && items.some((it) => it.id === preferred)) return preferred;
    const all = items.find((it) => it.id === ALL);
    return all ? all.id : (items.length ? items[0].id : (preferred != null ? preferred : ALL));
  }

  /** only known keys, only non-blank strings; anything else falls back to the default */
  function normalizeFilters(saved) {
    const out = { ...DEFAULT_FILTERS };
    if (saved && typeof saved === 'object') {
      for (const key of Object.keys(DEFAULT_FILTERS)) {
        if (typeof saved[key] === 'string' && saved[key].trim()) out[key] = saved[key];
      }
    }
    return out;
  }

  /** did the user move any filter away from the defaults? (the dot on the settings tag) */
  function hasCustomFilters(f) {
    return Object.keys(DEFAULT_FILTERS).some((key) => f[key] !== DEFAULT_FILTERS[key]);
  }

  /** short label of the search scope: the whole country, a province, or a city */
  function scopeLabel(f, ostans, cities) {
    const nameOf = (id, items) => (items || []).find((it) => it.id === id)?.name;
    if (isWholeCountry(f)) return 'همه‌ی کتابخانه‌های عمومی کشور';
    const ostan = nameOf(f.ostan, ostans);
    const city = nameOf(f.city, cities);
    if (!ostan) return 'کل کشور';
    if (f.city === ALL || !city) return ostan;
    return `${ostan}، شهر ${city}`;
  }

  /**
   * Appends the next page to the list. A record that is already there is not added again: with
   * endless scrolling a record can shift between two requests while the catalog is updated.
   */
  function mergeRows(existing, next) {
    const known = new Set(existing.map((r) => String(r.RecordNumber)));
    const added = [];
    for (const r of next) {
      const key = String(r.RecordNumber);
      if (!known.has(key)) { known.add(key); added.push(r); }
    }
    return existing.concat(added);
  }

  /** is the list complete? `added` = rows the last page contributed, `total` = what the catalog reported */
  function noMorePages(merged, added, total) {
    return added === 0 || (total > 0 && merged.length >= total);
  }

  /** is `latest` newer than `current`? numeric segment by segment: «1.10» is newer than «1.9» */
  function isNewer(latest, current) {
    const parts = (v) => String(v).split('.').map((s) => parseInt(s, 10) || 0);
    const l = parts(latest);
    const c = parts(current);
    for (let i = 0; i < Math.max(l.length, c.length); i++) {
      const a = l[i] || 0;
      const b = c[i] || 0;
      if (a > b) return true;
      if (a < b) return false;
    }
    return false;
  }

  /**
   * Places that have the book, most libraries first; ties in Persian alphabetical order.
   * `preferredId` (when present) always comes first. Failed and empty places are left out.
   */
  function rankScans(scans, preferredId = null) {
    const byName = new Intl.Collator('fa');
    return scans
      .filter((s) => Array.isArray(s.libs) && s.libs.length > 0)
      .sort((a, b) => {
        if (preferredId) {
          const pa = a.place.id === preferredId;
          const pb = b.place.id === preferredId;
          if (pa !== pb) return pa ? -1 : 1;
        }
        return (b.libs.length - a.libs.length) || byName.compare(a.place.name, b.place.name);
      });
  }

  /**
   * Runs `task` for every item, at most `limit` at a time. The result keeps the input order and a
   * failed item is null, so the rest still completes. `onDone(done, total)` fires after each item.
   */
  async function mapConcurrent(items, limit, task, onDone) {
    const results = new Array(items.length).fill(null);
    let next = 0;
    let done = 0;
    const worker = async () => {
      while (next < items.length) {
        const i = next++;
        try { results[i] = await task(items[i]); } catch (_) { results[i] = null; }
        done++;
        if (onDone) onDone(done, items.length);
      }
    };
    const workers = [];
    for (let i = 0; i < Math.min(limit, items.length); i++) workers.push(worker());
    await Promise.all(workers);
    return results;
  }

  /* ===== where the search looks: the place detected from the internet =====
   * Mirrors data/Location.kt (Android). The services that map an IP to a place answer in English
   * ("Qom Province"), the catalog's lists are Persian; the table below is the bridge. Every
   * province is in it and none is preferred over another.
   */
  const LOCATION_MODE = Object.freeze({ AUTO: 'auto', MANUAL: 'manual' });

  const PROVINCE_ALIASES = [
    ['east azerbaijan', 'آذربایجان شرقی'], ['east azarbaijan', 'آذربایجان شرقی'],
    ['eastern azerbaijan', 'آذربایجان شرقی'], ['azarbayjan e sharqi', 'آذربایجان شرقی'],
    ['azarbayjan sharqi', 'آذربایجان شرقی'], ['azerbaijan sharqi', 'آذربایجان شرقی'],
    ['west azerbaijan', 'آذربایجان غربی'], ['west azarbaijan', 'آذربایجان غربی'],
    ['western azerbaijan', 'آذربایجان غربی'], ['azarbayjan e gharbi', 'آذربایجان غربی'],
    ['azarbayjan gharbi', 'آذربایجان غربی'], ['azerbaijan gharbi', 'آذربایجان غربی'], ['ardabil', 'اردبیل'],
    ['ardebil', 'اردبیل'], ['isfahan', 'اصفهان'], ['esfahan', 'اصفهان'], ['sepahan', 'اصفهان'],
    ['isphahan', 'اصفهان'], ['alborz', 'البرز'], ['alburz', 'البرز'], ['ilam', 'ایلام'], ['eilam', 'ایلام'],
    ['bushehr', 'بوشهر'], ['booshehr', 'بوشهر'], ['bushire', 'بوشهر'], ['bouchehr', 'بوشهر'], ['tehran', 'تهران'],
    ['teheran', 'تهران'], ['chahar mahall and bakhtiari', 'چهارمحال و بختیاری'],
    ['chaharmahal and bakhtiari', 'چهارمحال و بختیاری'], ['chahar mahaal and bakhtiari', 'چهارمحال و بختیاری'],
    ['chaharmahal va bakhtiari', 'چهارمحال و بختیاری'], ['chahar mahall va bakhtiari', 'چهارمحال و بختیاری'],
    ['chahar mahal va bakhtiari', 'چهارمحال و بختیاری'], ['chahar mahal and bakhtiari', 'چهارمحال و بختیاری'],
    ['chaharmahal va bakhtiyari', 'چهارمحال و بختیاری'], ['chaharmahal and bakhtiyari', 'چهارمحال و بختیاری'],
    ['chaharmahal bakhtiari', 'چهارمحال و بختیاری'], ['chahar mahall bakhtiari', 'چهارمحال و بختیاری'],
    ['charmahal and bakhtiari', 'چهارمحال و بختیاری'], ['south khorasan', 'خراسان جنوبی'],
    ['southern khorasan', 'خراسان جنوبی'], ['khorasan e jonubi', 'خراسان جنوبی'],
    ['khorasan jonubi', 'خراسان جنوبی'], ['khorasan e janubi', 'خراسان جنوبی'],
    ['khorasan janubi', 'خراسان جنوبی'], ['razavi khorasan', 'خراسان رضوی'], ['khorasan e razavi', 'خراسان رضوی'],
    ['khorasan razavi', 'خراسان رضوی'], ['khorasan', 'خراسان رضوی'], ['khorassan', 'خراسان رضوی'],
    ['razavi khorassan', 'خراسان رضوی'], ['khorassan e razavi', 'خراسان رضوی'], ['north khorasan', 'خراسان شمالی'],
    ['northern khorasan', 'خراسان شمالی'], ['khorasan e shomali', 'خراسان شمالی'],
    ['khorasan shomali', 'خراسان شمالی'], ['khorasan e shamali', 'خراسان شمالی'],
    ['north khorassan', 'خراسان شمالی'], ['khorassan e shomali', 'خراسان شمالی'], ['khuzestan', 'خوزستان'],
    ['khoozestan', 'خوزستان'], ['khuzistan', 'خوزستان'], ['khozestan', 'خوزستان'], ['zanjan', 'زنجان'],
    ['zenjan', 'زنجان'], ['semnan', 'سمنان'], ['sistan and baluchestan', 'سیستان و بلوچستان'],
    ['sistan and baluchistan', 'سیستان و بلوچستان'], ['sistan va baluchestan', 'سیستان و بلوچستان'],
    ['sistan va baluchistan', 'سیستان و بلوچستان'], ['sistan baluchestan', 'سیستان و بلوچستان'],
    ['sistan and baloochestan', 'سیستان و بلوچستان'], ['fars', 'فارس'], ['pars', 'فارس'], ['qazvin', 'قزوین'],
    ['ghazvin', 'قزوین'], ['qazwin', 'قزوین'], ['ghazwin', 'قزوین'], ['kasvin', 'قزوین'], ['qom', 'قم'],
    ['ghom', 'قم'], ['qum', 'قم'], ['kurdistan', 'کردستان'], ['kordestan', 'کردستان'], ['kurdestan', 'کردستان'],
    ['kerman', 'کرمان'], ['kirman', 'کرمان'], ['kermanshah', 'کرمانشاه'], ['kermanshahan', 'کرمانشاه'],
    ['kermashan', 'کرمانشاه'], ['kirmanshah', 'کرمانشاه'], ['kohgiluyeh and boyer ahmad', 'کهگیلویه و بویراحمد'],
    ['kohgiluyeh and boyerahmad', 'کهگیلویه و بویراحمد'], ['kohgiluyeh va boyerahmad', 'کهگیلویه و بویراحمد'],
    ['kohgiluyeh va bowyer ahmad', 'کهگیلویه و بویراحمد'], ['kohgiluyeh and buyer ahmad', 'کهگیلویه و بویراحمد'],
    ['kohgiluyeh boyerahmad', 'کهگیلویه و بویراحمد'], ['kohgiluyeh and bouyer ahmad', 'کهگیلویه و بویراحمد'],
    ['golestan', 'گلستان'], ['gilan', 'گیلان'], ['guilan', 'گیلان'], ['lorestan', 'لرستان'],
    ['loristan', 'لرستان'], ['luristan', 'لرستان'], ['mazandaran', 'مازندران'], ['mazanderan', 'مازندران'],
    ['tabarestan', 'مازندران'], ['markazi', 'مرکزی'], ['central', 'مرکزی'], ['hormozgan', 'هرمزگان'],
    ['hamadan', 'همدان'], ['hamedan', 'همدان'], ['yazd', 'یزد'],
  ];

  /** drops the combining marks of Latin diacritics (ā, ī, ḥ …), which the services sometimes use */
  function stripMarks(s) {
    return String(s).normalize('NFD').replace(/[\u0300-\u036f]/g, '');
  }

  /**
   * One shape for matching a place name: lowercase, no diacritics, unified Persian letters, single
   * spaces instead of hyphens and quotes; «province», «ostan» and the «استان» prefix are dropped.
   */
  function normalizePlace(name) {
    if (name == null) return '';
    return stripMarks(String(name).toLowerCase())
      .replace(/&/g, ' and ')
      .replace(/\u064a/g, 'ی')                                      // ي
      .replace(/\u0643/g, 'ک')                                      // ك
      .replace(/[\u0622\u0623\u0625]/g, 'ا')                        // آ أ إ
      .replace(/[^\p{L}\p{N}]+/gu, ' ')
      .replace(/\s+/g, ' ').trim()
      .replace(/ province$/, '').replace(/ ostan$/, '')
      .replace(/^province of /, '').replace(/^ostan e /, '').replace(/^ostan /, '')
      .replace(/^استان /, '')
      .trim();
  }

  /** normalized English spelling → Persian name */
  const aliasIndex = new Map(PROVINCE_ALIASES.map(([en, fa]) => [normalizePlace(en), fa]));
  /** normalized Persian name → Persian name (for a service that already answers in Persian) */
  const persianIndex = new Map(PROVINCE_ALIASES.map(([, fa]) => [normalizePlace(fa), fa]));

  /** the Persian name (as the catalog spells it) of a province answered by a service; null when unknown */
  function provinceByName(name) {
    const key = normalizePlace(name);
    if (!key) return null;
    return aliasIndex.get(key) || persianIndex.get(key) || null;
  }

  /** the province `province` (Persian name) inside the catalog's list; null when the list has no such province */
  function findProvince(province, ostans) {
    const key = normalizePlace(province);
    return (ostans || []).find((it) => normalizePlace(it.name) === key) || null;
  }

  /**
   * The province an IP lookup points at, as the catalog spells it. Outside Iran, or nothing
   * recognizable: null — which means nothing changes.
   */
  function provinceFromIp(place) {
    if (!place) return null;
    if (place.country && place.country.trim().toUpperCase() !== 'IR') return null;
    return provinceByName(place.region) || provinceByName(place.city) || null;
  }

  const placeField = (v) => (typeof v === 'string' ? v : '');

  /** ipwho.is: {"success":true,"country_code":"IR","region":"Qom Province","city":"Qom"} */
  function parseIpWho(raw) {
    try {
      const o = JSON.parse(raw);
      if (!o || o.success !== true) return null;
      return { country: placeField(o.country_code), region: placeField(o.region), city: placeField(o.city) };
    } catch (_) { return null; }
  }

  /** ip-api.com: {"status":"success","countryCode":"IR","regionName":"Qom Province","city":"Qom"} */
  function parseIpApi(raw) {
    try {
      const o = JSON.parse(raw);
      if (!o || o.status !== 'success') return null;
      return { country: placeField(o.countryCode), region: placeField(o.regionName), city: placeField(o.city) };
    } catch (_) { return null; }
  }

  /**
   * What should happen after one detection. `detectedId` is the detected province in the catalog's
   * list (null = nothing detected), `current` the applied filters. Answers 'keep', 'apply' (another
   * province was detected: apply it and ask) or 'ask' (same province, not confirmed yet).
   * A manual place is never touched.
   */
  function planLocation(location, detectedId, current) {
    if (!location || location.mode === LOCATION_MODE.MANUAL) return 'keep';
    if (!detectedId) return 'keep';
    if (current.ostan !== detectedId) return 'apply';
    if (location.confirmed !== detectedId) return 'ask';
    return 'keep';
  }

  /** the starting state for someone arriving from an older version: a place they chose is manual */
  function initialLocationState(savedFilters) {
    return (savedFilters && !isWholeCountry(savedFilters))
      ? { mode: LOCATION_MODE.MANUAL, confirmed: null }
      : { mode: LOCATION_MODE.AUTO, confirmed: null };
  }

  /** reads a stored state; anything broken gives null, so the caller falls back to `initialLocationState` */
  function parseLocationState(raw) {
    if (!raw || typeof raw !== 'object') return null;
    return {
      mode: raw.mode === LOCATION_MODE.MANUAL ? LOCATION_MODE.MANUAL : LOCATION_MODE.AUTO,
      confirmed: (typeof raw.confirmed === 'string' && raw.confirmed.trim()) ? raw.confirmed : null,
    };
  }

  /** short label for the scope chip next to the results title: «کل کشور», or the province/city label */
  function scopeChipLabel(f, ostans, cities) {
    return isWholeCountry(f) ? 'کل کشور' : scopeLabel(f, ostans, cities);
  }

  /* ===== end: place detection ===== */

  const core = {
    ALL, DEFAULT_FILTERS, isWholeCountry, pickId, normalizeFilters, hasCustomFilters, scopeLabel,
    mergeRows, noMorePages, isNewer, rankScans, mapConcurrent,
    LOCATION_MODE, normalizePlace, provinceByName, findProvince, provinceFromIp, parseIpWho, parseIpApi,
    planLocation, initialLocationState, parseLocationState, scopeChipLabel,
  };
  root.KJ_CORE = core;
  if (typeof module !== 'undefined' && module.exports) module.exports = core;
})(typeof globalThis !== 'undefined' ? globalThis : this);
