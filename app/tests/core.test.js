/* ===== Ketabjoo — shared logic (node --test app/tests) =====
 * Mirrors the Android unit tests (data/FiltersTest.kt, api/LocatorTest.kt, api/VersionCompareTest.kt). */
'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const C = require('../assets/js/core.js');

const ALL = C.ALL;
const all = { id: ALL, name: 'همه استان ها' };
const tehran = { id: '10002', name: 'استان تهران' };
const qom = { id: '10031', name: 'استان قم' };
const provinces = [all, tehran, qom];

test('pickId keeps the chosen value when it exists', () => {
  // the old bug: changing the province sent the value back to a hard-wired default
  assert.equal(C.pickId(provinces, '10002'), '10002');
  assert.equal(C.pickId(provinces, '10031'), '10031');
});

test('pickId falls back to «all» when the value is not in the list', () => {
  const cities = [{ id: ALL, name: 'همه شهرها' }, { id: '11499', name: 'جعفرآباد' }];
  assert.equal(C.pickId(cities, '11002'), ALL);
  assert.equal(C.pickId(provinces, null), ALL);
  assert.equal(C.pickId(provinces, ''), ALL);
});

test('pickId uses the first item when there is no «all»', () => {
  const fields = [{ id: 'b200_a', name: 'عنوان' }, { id: 'b700_a', name: 'موضوع' }];
  assert.equal(C.pickId(fields, 'zzz'), 'b200_a');
});

test('pickId survives an empty list', () => {
  assert.equal(C.pickId([], 'x'), 'x');
  assert.equal(C.pickId([], null), ALL);
});

test('normalizeFilters keeps valid saved strings and drops the rest', () => {
  const f = C.normalizeFilters({ ostan: '10002', city: 5, lang: '  ', lib: null, bogus: 'x', match: 'not like' });
  assert.deepEqual(f, { ...C.DEFAULT_FILTERS, ostan: '10002', match: 'not like' });
  assert.deepEqual(C.normalizeFilters(null), C.DEFAULT_FILTERS);
  assert.deepEqual(C.normalizeFilters('junk'), C.DEFAULT_FILTERS);
});

test('scopeLabel names the place or the whole country', () => {
  const cities = [{ id: ALL, name: 'همه شهرها' }, { id: '11002', name: 'تهران' }];
  assert.equal(C.scopeLabel(C.DEFAULT_FILTERS, provinces, cities), 'همه‌ی کتابخانه‌های عمومی کشور');
  assert.equal(C.scopeLabel({ ...C.DEFAULT_FILTERS, ostan: '10002' }, provinces, cities), 'استان تهران');
  assert.equal(C.scopeLabel({ ...C.DEFAULT_FILTERS, ostan: '10002', city: '11002' }, provinces, cities), 'استان تهران، شهر تهران');
  // lists not loaded yet: the label must still make sense
  assert.equal(C.scopeLabel({ ...C.DEFAULT_FILTERS, ostan: '10002', city: '11002' }, [], []), 'کل کشور');
});

test('hasCustomFilters is false for the defaults', () => {
  assert.equal(C.hasCustomFilters(C.DEFAULT_FILTERS), false);
  assert.equal(C.hasCustomFilters({ ...C.DEFAULT_FILTERS, ostan: '10002' }), true);
  assert.equal(C.hasCustomFilters({ ...C.DEFAULT_FILTERS, match: 'not like' }), true);
});

test('mergeRows appends only new records', () => {
  const rows = [1, 2, 3].map((n) => ({ RecordNumber: n }));
  assert.deepEqual(C.mergeRows([rows[0], rows[1]], [rows[1], rows[2]]), rows);
  assert.deepEqual(C.mergeRows([rows[0]], []), [rows[0]]);
});

test('noMorePages knows when the list is complete', () => {
  const rows = Array.from({ length: 20 }, (_, i) => ({ RecordNumber: i }));
  assert.equal(C.noMorePages(rows, 0, 1000), true);    // a page with nothing new means the end
  assert.equal(C.noMorePages(rows, 20, 18), true);
  assert.equal(C.noMorePages(rows, 20, 75), false);
});

test('newer versions are detected segment by segment', () => {
  assert.equal(C.isNewer('1.10', '1.9'), true);
  assert.equal(C.isNewer('1.9', '1.10'), false);
  assert.equal(C.isNewer('1.0.1', '1.0'), true);
  assert.equal(C.isNewer('2.0', '1.9.9'), true);
  assert.equal(C.isNewer('1.2.3', '1.2.3'), false);
  assert.equal(C.isNewer('beta', '1.0'), false);
});

test('rankScans puts the most libraries first, ties alphabetically, and drops empty or failed places', () => {
  const scan = (id, name, libs) => ({ place: { id, name }, libs });
  const ranked = C.rankScans([
    scan('1', 'یزد', ['a']),
    scan('2', 'شیراز', ['a', 'b', 'c']),
    scan('3', 'تبریز', ['a', 'b']),
    scan('4', 'خالی', []),
    scan('5', 'خراب', null),
    scan('6', 'بوشهر', ['a', 'b']),
  ]);
  assert.deepEqual(ranked.map((s) => s.place.id), ['2', '6', '3', '1']);
  assert.deepEqual(C.rankScans([scan('1', 'خالی', [])]), []);
});

test('rankScans can pin one place to the top', () => {
  const scan = (id, libs) => ({ place: { id, name: id }, libs });
  assert.deepEqual(C.rankScans([scan('1', ['a', 'b', 'c']), scan('2', ['a'])], '2').map((s) => s.place.id), ['2', '1']);
});

test('mapConcurrent keeps the input order, never exceeds the limit and turns failures into null', async () => {
  let running = 0;
  let peak = 0;
  const results = await C.mapConcurrent([1, 2, 3, 4, 5, 6, 7], 3, async (n) => {
    peak = Math.max(peak, ++running);
    await new Promise((r) => setTimeout(r, n === 4 ? 30 : 5));
    running--;
    if (n === 4) throw new Error('network');
    return n * 10;
  });
  assert.deepEqual(results, [10, 20, 30, null, 50, 60, 70]);
  assert.ok(peak <= 3, `peak concurrency was ${peak}`);
});

test('mapConcurrent reports progress once per item', async () => {
  const seen = [];
  await C.mapConcurrent(['a', 'b', 'c'], 1, async (x) => x, (done, total) => seen.push([done, total]));
  assert.deepEqual(seen, [[1, 3], [2, 3], [3, 3]]);
});

test('mapConcurrent with nothing to do resolves at once', async () => {
  assert.deepEqual(await C.mapConcurrent([], 3, async (x) => x), []);
});
