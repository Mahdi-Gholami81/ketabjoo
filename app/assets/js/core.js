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

  const core = {
    ALL, DEFAULT_FILTERS, isWholeCountry, pickId, normalizeFilters, hasCustomFilters, scopeLabel,
    mergeRows, noMorePages, isNewer, rankScans, mapConcurrent,
  };
  root.KJ_CORE = core;
  if (typeof module !== 'undefined' && module.exports) module.exports = core;
})(typeof globalThis !== 'undefined' ? globalThis : this);
