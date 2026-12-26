/* ===== Ketabjoo — API layer for samanpl.ir =====
 *
 * Two modes:
 *  - helper : served by the local Node helper; calls go through /api/proxy/* (no CORS issues on desktop).
 *  - direct : pure static file; calls go straight to https://www.samanpl.ir (works inside an Android
 *             WebView with universal access, or from the future Kotlin app that calls the same endpoints).
 * Loaded after core.js (uses KJ_CORE.ALL and KJ_CORE.mapConcurrent).
 */
const SAMAN_BASE = 'https://www.samanpl.ir';
const ALL = KJ_CORE.ALL;   // «همه» in the catalog's dropdowns

const KJ = { mode: 'direct', base: SAMAN_BASE + '/' };

async function initApi() {
  try {
    const r = await fetch('/api/health', { cache: 'no-store' });
    if (r.ok) {
      const j = await r.json();
      if (j && j.helper) { KJ.mode = 'helper'; KJ.base = '/api/proxy/'; }
    }
  } catch (_) { /* file:// or plain static hosting → direct mode */ }
  return KJ.mode;
}

/* every request waits for mode detection so nothing races ahead to the wrong base */
let readyPromise = null;
function ensureReady() {
  if (!readyPromise) readyPromise = initApi();
  return readyPromise;
}

const url = (path) => KJ.base + path;

/* ---------- request helpers ---------- */

/* The catalog slows down under many parallel requests. Requests that are made per item
   (libraries of a record, copies in a library) go through this limiter: at most 3 in flight. */
function createLimiter(limit) {
  let active = 0;
  const waiting = [];
  const pump = () => {
    if (active >= limit) return;
    const next = waiting.shift();
    if (!next) return;
    active++;
    next().then(done, done);
  };
  const done = () => { active--; pump(); };
  return (task) => new Promise((resolve, reject) => {
    waiting.push(() => task().then(resolve, reject));
    pump();
  });
}
const limited = createLimiter(3);

/* Availability data (libraries, copies) is requested from several places at once — the card
   badge, the book drawer, the library pane. Identical in-flight requests are joined and the
   answer is reused for a few minutes. A failed request is not cached, so a retry really retries. */
const VOLATILE_TTL = 3 * 60 * 1000;
const STATIC_TTL = 24 * 60 * 60 * 1000;
const memCache = new Map();   // key → { t, promise }

function memo(key, ttl, produce) {
  const hit = memCache.get(key);
  if (hit && Date.now() - hit.t < ttl) return hit.promise;
  const entry = { t: Date.now(), promise: null };
  entry.promise = produce().catch((err) => { memCache.delete(key); throw err; });
  memCache.set(key, entry);
  return entry.promise;
}

/* ---------- dropdown metadata cache ---------- */

const META_CACHE_TTL = 24 * 60 * 60 * 1000;
const metaMemo = new Map();

function metaCacheKey(name, qs) { return 'kj_meta_v1::' + name + '::' + qs; }

async function getMeta(path, { qs = '', name = path, cached = true } = {}) {
  const key = metaCacheKey(name, qs);
  if (cached) {
    const hit = metaMemo.get(key);
    if (hit) return hit;
    try {
      const raw = localStorage.getItem(key);
      if (raw) {
        const { t, v } = JSON.parse(raw);
        if (Date.now() - t < META_CACHE_TTL) { metaMemo.set(key, v); return v; }
      }
    } catch (_) { /* ignore cache errors */ }
  }
  const sep = path.includes('?') ? '&' : '?';
  const full = path + sep + qs;
  const data = await memo('get:' + full, META_CACHE_TTL, () => getJson(full));
  if (cached) {
    metaMemo.set(key, data);
    try { localStorage.setItem(key, JSON.stringify({ t: Date.now(), v: data })); } catch (_) {}
  }
  return data;
}

function cleanJson(text) {
  return JSON.parse(String(text).replace(/^\uFEFF/, '').trim());
}

async function getJson(path) {
  await ensureReady();
  const r = await fetch(url(path), {
    method: 'GET',
    credentials: 'include',
    headers: { 'Accept': 'application/json, text/javascript, */*; q=0.01' },
  });
  if (!r.ok) throw new Error('HTTP ' + r.status + ' for ' + path);
  return cleanJson(await r.text());
}

async function postForm(path, body, signal) {
  await ensureReady();
  const r = await fetch(url(path), {
    method: 'POST',
    credentials: 'include',
    headers: {
      'Content-Type': 'application/x-www-form-urlencoded; charset=UTF-8',
      'Accept': 'application/json, text/javascript, */*; q=0.01',
    },
    body,
    signal,
  });
  return r;
}

/* ---------- dropdown metadata ---------- */

const listLibTypes   = () => getMeta('RapidSearch/Search/GetLibOrgsType', { name: 'libTypes' })
  .then(a => a.map(x => ({ id: String(x.OrgId), name: x.OrgName })));

const listOstans   = (typeId)  => getMeta('LSearch/LSearch/GetLibOrgsOstan',  { qs: 'parentId=' + typeId,  name: 'ostan'  + typeId })
  .then(a => a.map(x => ({ id: String(x.OrgId), name: x.OrgName })));

const listCities   = (ostanId) => getMeta('LSearch/LSearch/GetLibOrgsShahr', { qs: 'parentId=' + ostanId, name: 'shahr'  + ostanId })
  .then(a => a.map(x => ({ id: String(x.OrgId), name: x.OrgName })));

const listLibs     = (cityId)  => getMeta('LSearch/LSearch/GetLibs',          { qs: 'parentId=' + cityId,  name: 'libs'   + cityId })
  .then(a => a.map(x => ({ id: String(x.OrgId), name: x.OrgName })));

const listLanguages = () => getMeta('Search/MyLibrarySearch/GetLanguage', { name: 'langs' })
  .then(a => a.map(x => ({ id: String(x.LanguageNumber), name: x.LanguageNameFarsi })));

const listMaterials = () => getMeta('Search/MyLibrarySearch/GetMaterials', { name: 'mats' })
  .then(a => a.map(x => ({ id: String(x.ID), name: x.Name })));

const listFields = (matId) => getMeta('Search/ProfessionalSearch/GetCascadeField', { qs: 'MatId=' + matId, name: 'fields' + matId })
  .then(a => a.map(x => ({ id: x.SubfieldCode, name: x.SearchLable })));

/* ---------- search ---------- */

/* criteria rows 2..10 are sent empty exactly like the original site does */
function buildCriteria(f) {
  const p = new URLSearchParams();
  p.set('OrgIDType',   f.orgType);
  p.set('OrgIdOstan',  f.ostan);
  p.set('OrgIdShahr',  f.city);
  p.set('OrgId',       f.lib);
  p.set('Language',    f.lang);
  p.set('MaterialNew', f.mat);
  p.set('Order',       f.order);
  p.set('popen1', ' ');  p.set('Field1', f.field);  p.set('types1', f.match);
  p.set('QS1', f.query); p.set('pclose1', ' ');     p.set('andor1', 'and');
  for (let i = 2; i <= 10; i++) {
    p.set('popen' + i, ' '); p.set('Field' + i, 'b200_a'); p.set('types' + i, 'like');
    p.set('QS' + i, '');     p.set('pclose' + i, ' ');     p.set('andor' + i, 'and');
  }
  p.set('noCon', ''); p.set('hRecordNumber', ''); p.set('hNoskheId', '');
  p.set('hOrgId', ''); p.set('hUserType', ''); p.set('linkNoskheha', '');
  return p.toString();
}

function buildGridBody(draw, start, length) {
  const cols = [
    ['MaterialID', false], ['RowNumber', true], ['RecordNumber', true], ['Titles', true],
    ['Creators', true], ['publishercname', true], ['buttontitle', false], ['buttonlist', false],
  ];
  const p = new URLSearchParams();
  p.set('draw', String(draw));
  cols.forEach(([name, orderable], i) => {
    p.set(`columns[${i}][data]`, name);
    p.set(`columns[${i}][name]`, '');
    p.set(`columns[${i}][searchable]`, 'true');
    p.set(`columns[${i}][orderable]`, orderable ? 'true' : 'false');
    p.set(`columns[${i}][search][value]`, '');
    p.set(`columns[${i}][search][regex]`, 'false');
  });
  p.set('order[0][column]', '0');
  p.set('order[0][dir]', 'asc');
  p.set('start', String(start));
  p.set('length', String(length));
  p.set('search[value]', '');
  p.set('search[regex]', 'false');
  return p.toString();
}

/* `signal` lets a superseded search be cut off at the network level */
async function search({ filters, page = 1, pageSize = 10, signal }) {
  /* 1) submit criteria (server stores them in the session; response body is intentionally empty).
        A failure here must stop the search: the grid would otherwise answer with the previous criteria */
  const submitted = await postForm('ProfessionalSearch/Index', buildCriteria(filters), signal);
  if (!submitted.ok) throw new Error('HTTP ' + submitted.status + ' on ProfessionalSearch/Index');

  /* 2) fetch the paged result grid */
  const start = (page - 1) * pageSize;
  const fetchGrid = () => postForm('ProfessionalSearch/ProSearchGrid', buildGridBody(1, start, pageSize), signal);
  let res = await fetchGrid();
  if (!res.ok) throw new Error('HTTP ' + res.status + ' on ProSearchGrid');
  let j = cleanJson(await res.text());

  /* session occasionally settles one beat later — one gentle retry on a truly empty first page */
  if (j && (j.recordsTotal ?? 0) === 0 && page === 1) {
    await new Promise(r => setTimeout(r, 900));
    res = await fetchGrid();
    if (!res.ok) throw new Error('HTTP ' + res.status + ' on ProSearchGrid');
    j = cleanJson(await res.text());
  }

  const rows = (j && Array.isArray(j.data)) ? j.data : [];
  if (rows.length === 1 && rows[0] && rows[0].onvanAsli === 'NoData') {
    return { total: 0, rows: [] };
  }
  return { total: (j && j.recordsFiltered) || rows.length, rows };
}

/* ---------- libraries holding a record ---------- */

async function librariesOf(recordNumber, ostan, city) {
  const key = 'libs:' + recordNumber + ':' + ostan + ':' + city;
  return memo(key, VOLATILE_TTL, () => limited(async () => {
    const path = 'LSearch/LSearch/Libs_Show/?recordnumber=' + encodeURIComponent(recordNumber) +
                 '&OrgIdOstan=' + encodeURIComponent(ostan) +
                 '&OrgIdShahr=' + encodeURIComponent(city);
    const r = await postForm(path, '{}');
    if (!r.ok) throw new Error('HTTP ' + r.status + ' on Libs_Show');
    const data = cleanJson(await r.text());
    if (!Array.isArray(data)) return [];
    return data.filter(x => x.BarcodeLetter !== '-1').map(x => ({ orgId: String(x.OrgId), name: x.OrgName }));
  }));
}

/* ---------- looking for a record in other places ---------- */

/* every library in the country that has the record — one request (a large answer for bestsellers) */
const librariesEverywhere = (recordNumber) => librariesOf(recordNumber, ALL, ALL);

/**
 * Looks for the record in each place of `places`: provinces (within = null, each with all of its
 * cities) or the cities of province `within`. At most 3 requests at a time; a failed place comes
 * back with libs = null so the rest of the scan still completes.
 * Resolves to [{ place, libs }] in the input order.
 */
function scanPlaces(recordNumber, places, within = null, onProgress = null) {
  return KJ_CORE.mapConcurrent(places, 3,
    (p) => (within ? librariesOf(recordNumber, within, p.id) : librariesOf(recordNumber, p.id, ALL)),
    onProgress,
  ).then((results) => places.map((place, i) => ({ place, libs: results[i] })));
}

/* ---------- copies (نسخه‌ها) of a record inside one library ---------- */

/* status colouring exactly like the catalog's own legend:
   green = موجود با اجازه‌ی امانت، pink = فاقد اجازه‌ی امانت، blue = مفقود یا وجین‌شده */
const GONE_COPY_CODES = new Set([2, 8, 19, 20, 21, 22, 23]);

function parseCopy(c) {
  const gone = GONE_COPY_CODES.has(c.VaziatNoskhe);
  return {
    section: c.SectionName || '',
    shelf: c.ShelfNumber || '',
    barcode: c.Barcode || '',
    regNo: c.ShomareSabt || '',
    ctrlNo: c.ShomareKaterD || '',
    volume: c.ShomareJeldNoskhe || '',
    copyNo: c.ShomareNoskhe || '',
    rade: [c.RadeAsliD, c.RadeFareiD].filter(Boolean).join('/'),
    reservable: c.EjazeReserv === true && !gone,
    status: gone
      ? { label: 'مفقود یا وجین‌شده', cls: 'st-gone' }
      : (c.EjazeAmanat ? { label: 'موجود و امانت‌پذیر', cls: 'st-ok' } : { label: 'فاقد اجازه‌ی امانت', cls: 'st-ref' }),
  };
}

async function copiesOf(recordNumber, orgId) {
  const key = 'copies:' + recordNumber + ':' + orgId;
  return memo(key, VOLATILE_TTL, () => limited(async () => {
    const path = 'LSearch/LSearch/GetSectionsLib/?recordNumber=' + encodeURIComponent(recordNumber) +
                 '&OrgId=' + encodeURIComponent(orgId);
    const r = await postForm(path, '{}');
    if (!r.ok) throw new Error('HTTP ' + r.status + ' on GetSectionsLib');
    const data = cleanJson(await r.text());
    return Array.isArray(data) ? data.map(parseCopy) : [];
  }));
}

/* material-type icon (plain <img>; goes through the helper when available) */
const materialIconUrl = (materialId) => materialId
  ? url('Content/materialIcons/' + encodeURIComponent(materialId) + '.png')
  : '';

/* ---------- real cover images (separate image host of the catalog) ---------- */

/* pattern used by the catalog itself: /CatalogImage/{floor(recNo/10000)}/{recNo}.jpg */
function coverUrl(recordNumber) {
  const n = parseInt(recordNumber, 10);
  if (!Number.isFinite(n) || n <= 0) return '';
  return 'https://image.samanpl.ir/CatalogImage/' + Math.trunc(n / 10000) + '/' + n + '.jpg';
}

/* ---------- full bibliographic details ---------- */

async function detailsOf(recordNumber, matId, orgType) {
  const key = 'details:' + recordNumber + ':' + matId + ':' + orgType;
  return memo(key, STATIC_TTL, async () => {
    const path = 'Search/FSearch/GetBookDetailsN/?recordNumber=' + encodeURIComponent(recordNumber) +
                 '&matId=' + encodeURIComponent(matId ?? '') +
                 '&OrgIDType=' + encodeURIComponent(orgType ?? '');
    const r = await postForm(path, '{}');
    if (!r.ok) throw new Error('HTTP ' + r.status + ' on GetBookDetailsN');
    const data = cleanJson(await r.text());
    return Array.isArray(data) && data.length ? data[0] : null;
  });
}
