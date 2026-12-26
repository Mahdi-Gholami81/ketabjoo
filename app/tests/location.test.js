/* ===== Ketabjoo — place detection from the internet (node --test app/tests) =====
 * Mirrors the Android unit tests (data/LocationTest.kt). */
'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const C = require('../assets/js/core.js');

const ALL = C.ALL;

/* the province names exactly as the catalog's list spells them */
const provinceNames = [
  'آذربایجان شرقی', 'آذربایجان غربی', 'اردبیل', 'اصفهان', 'البرز', 'ایلام', 'بوشهر', 'تهران',
  'چهارمحال و بختیاری', 'خراسان جنوبی', 'خراسان رضوی', 'خراسان شمالی', 'خوزستان', 'زنجان', 'سمنان',
  'سیستان و بلوچستان', 'فارس', 'قزوین', 'قم', 'کردستان', 'کرمان', 'کرمانشاه', 'کهگیلویه و بویراحمد',
  'گلستان', 'گیلان', 'لرستان', 'مازندران', 'مرکزی', 'هرمزگان', 'همدان', 'یزد',
];

/* the names the place services usually answer with */
const englishNames = [
  'East Azerbaijan', 'West Azerbaijan', 'Ardabil', 'Isfahan', 'Alborz', 'Ilam', 'Bushehr', 'Tehran',
  'Chahar Mahall and Bakhtiari', 'South Khorasan', 'Razavi Khorasan', 'North Khorasan', 'Khuzestan',
  'Zanjan', 'Semnan', 'Sistan and Baluchestan', 'Fars', 'Qazvin', 'Qom', 'Kurdistan', 'Kerman',
  'Kermanshah', 'Kohgiluyeh and Boyer-Ahmad', 'Golestan', 'Gilan', 'Lorestan', 'Mazandaran', 'Markazi',
  'Hormozgan', 'Hamadan', 'Yazd',
];

const ostans = [
  { id: ALL, name: 'همه استان ها' },
  { id: '10033', name: 'استان پایگاه تخصصی کتابخانه های عمومی' },
  ...provinceNames.map((name, i) => ({ id: String(10001 + i), name: `استان ${name}` })),
];

test('every province is found from the name the services return', () => {
  assert.equal(englishNames.length, 31);
  for (let i = 0; i < englishNames.length; i++) {
    const persian = C.provinceByName(`${englishNames[i]} Province`);
    assert.equal(C.findProvince(persian, ostans).name, `استان ${provinceNames[i]}`, englishNames[i]);
  }
});

test('a province name survives alternate spellings and diacritics', () => {
  assert.equal(C.provinceByName('Āz̄arbāyjān-e Gharbī'), 'آذربایجان غربی');
  assert.equal(C.provinceByName('Chahār Maḥāl va Bakhtīārī'), 'چهارمحال و بختیاری');
  assert.equal(C.provinceByName('Sistan & Baluchestan'), 'سیستان و بلوچستان');
  assert.equal(C.provinceByName('Khorasan'), 'خراسان رضوی');
  assert.equal(C.provinceByName('Ostan-e Qom'), 'قم');
  assert.equal(C.provinceByName('Khoozestan Province'), 'خوزستان');
  assert.equal(C.provinceByName('Kermanshah'), 'کرمانشاه');
  assert.equal(C.provinceByName('کرمانشاه'), 'کرمانشاه');           // the Persian name itself
  assert.equal(C.provinceByName('استان قم'), 'قم');                 // with the catalog's prefix
  assert.equal(C.provinceByName('استان كرمان'), 'کرمان');           // ك
  assert.equal(C.provinceByName('  Province of  TEHRAN '), 'تهران');
  assert.equal(C.provinceByName('Lorestān'), 'لرستان');
});

test('an unknown name gives null', () => {
  assert.equal(C.provinceByName(''), null);
  assert.equal(C.provinceByName('   '), null);
  assert.equal(C.provinceByName(null), null);
  assert.equal(C.provinceByName(undefined), null);
  assert.equal(C.provinceByName('Atlantis'), null);
  assert.equal(C.provinceByName('همه استان ها'), null);
  assert.equal(C.provinceByName('پایگاه تخصصی کتابخانه های عمومی'), null);
  assert.equal(C.provinceByName('نا مشخص'), null);
  assert.equal(C.findProvince('کرمانشاه', ostans).id, '10022');
});

test('nothing outside Iran is taken as a place', () => {
  assert.equal(C.provinceFromIp({ country: 'US', region: 'Tehran', city: 'Tehran' }), null);
  assert.equal(C.provinceFromIp({ country: 'ir', region: 'Qom Province', city: 'Qom' }), 'قم');
  // a missing country is not a reason to refuse
  assert.equal(C.provinceFromIp({ country: '', region: 'Qom Province', city: 'Qom' }), 'قم');
  assert.equal(C.provinceFromIp({ country: null, region: 'Qom Province', city: 'Qom' }), 'قم');
  assert.equal(C.provinceFromIp(null), null);
});

test('the city is the fallback when the region is unknown', () => {
  assert.equal(C.provinceFromIp({ country: 'IR', region: 'Some District', city: 'Isfahan' }), 'اصفهان');
  assert.equal(C.provinceFromIp({ country: 'IR', region: 'Some District', city: 'Nowhere' }), null);
});

test('both service answers are parsed', () => {
  assert.deepEqual(
    C.parseIpWho('{"success":true,"country_code":"IR","region":"Qom Province","city":"Qom"}'),
    { country: 'IR', region: 'Qom Province', city: 'Qom' },
  );
  assert.equal(C.parseIpWho('{"success":false,"message":"Too Many Requests"}'), null);
  assert.equal(C.parseIpWho('not json'), null);
  assert.equal(C.parseIpWho(''), null);
  assert.equal(C.parseIpWho('{"success":true,"country_code":5}').country, '');

  assert.deepEqual(
    C.parseIpApi('{"status":"success","countryCode":"IR","regionName":"Tehran Province","city":"Tehran"}'),
    { country: 'IR', region: 'Tehran Province', city: 'Tehran' },
  );
  assert.equal(C.parseIpApi('{"status":"fail","message":"private range"}'), null);
  assert.equal(C.parseIpApi('<html>'), null);
});

test('a manual place is never touched', () => {
  const manual = { mode: 'manual', confirmed: null };
  assert.equal(C.planLocation(manual, '10031', { ostan: ALL }), 'keep');
  assert.equal(C.planLocation(manual, null, { ostan: '10002' }), 'keep');
  assert.equal(C.planLocation(null, '10031', { ostan: ALL }), 'keep');
});

test('nothing detected, nothing changes', () => {
  assert.equal(C.planLocation({ mode: 'auto', confirmed: null }, null, { ostan: '10031' }), 'keep');
});

test('another province is applied when the user travelled', () => {
  const state = { mode: 'auto', confirmed: '10002' };
  assert.equal(C.planLocation(state, '10031', { ostan: '10002', city: '11002' }), 'apply');
});

test('it asks until the user confirms, then stays quiet', () => {
  const current = { ostan: '10031' };
  assert.equal(C.planLocation({ mode: 'auto', confirmed: null }, '10031', current), 'ask');
  assert.equal(C.planLocation({ mode: 'auto', confirmed: '10031' }, '10031', current), 'keep');
  // the province the user confirmed once is not the one on screen any more: apply, then ask again
  assert.equal(C.planLocation({ mode: 'auto', confirmed: '10002' }, '10031', { ostan: '10002' }), 'apply');
});

test('someone who chose a place in an older version starts in manual mode', () => {
  assert.deepEqual(C.initialLocationState(null), { mode: 'auto', confirmed: null });
  assert.deepEqual(C.initialLocationState(C.DEFAULT_FILTERS), { mode: 'auto', confirmed: null });
  assert.deepEqual(C.initialLocationState({ ...C.DEFAULT_FILTERS, ostan: '10031' }), { mode: 'manual', confirmed: null });
});

test('a stored state is read, and a broken one is refused', () => {
  assert.deepEqual(C.parseLocationState({ mode: 'manual', confirmed: null }), { mode: 'manual', confirmed: null });
  assert.deepEqual(C.parseLocationState({ mode: 'auto', confirmed: '10002' }), { mode: 'auto', confirmed: '10002' });
  assert.deepEqual(C.parseLocationState({ mode: 'whatever', confirmed: '' }), { mode: 'auto', confirmed: null });
  assert.equal(C.parseLocationState(null), null);
  assert.equal(C.parseLocationState('auto'), null);
  assert.equal(C.parseLocationState(5), null);
});

test('the chip label is short', () => {
  const provinces = [{ id: ALL, name: 'همه استان ها' }, { id: '10031', name: 'استان قم' }];
  const cities = [{ id: ALL, name: 'همه شهرها' }, { id: '11284', name: 'قم' }];
  assert.equal(C.scopeChipLabel({ ostan: ALL }, provinces, cities), 'کل کشور');
  assert.equal(C.scopeChipLabel({ ostan: '10031' }, provinces, cities), 'استان قم');
  assert.equal(C.scopeChipLabel({ ostan: '10031', city: '11284' }, provinces, cities), 'استان قم، شهر قم');
});

test('a detected place always lights the dot on the settings tag', () => {
  assert.equal(C.hasCustomFilters({ ...C.DEFAULT_FILTERS, ostan: '10031' }), true);
  assert.equal(C.hasCustomFilters(C.DEFAULT_FILTERS), false);
});
