const { test } = require('node:test');
const assert = require('node:assert/strict');
const vm = require('node:vm');
const fs = require('node:fs');
const path = require('node:path');

const source = fs.readFileSync(path.join(__dirname, '../android/app/src/main/assets/wallpaper/viewer.js'), 'utf8');
const origin = 'https://appassets.androidplatform.net';

function viewer(reducedMotion = false, fetch) {
  const events = new Map();
  const timers = [];
  const frames = [];
  const window = {innerHeight: 712, addEventListener: (key, fn) => events.set(key, fn)};
  const body = {style: {}, appendChild: frame => frames.push(frame)};
  const document = {
    body,
    createElement() {
      const calls = [];
      const runtime = Object.fromEntries(['active', 'sweep', 'connected'].map(key => [key, value => calls.push([key, value])]));
      return {
        calls, contentWindow: {KOneWallpaper: runtime},
        contentDocument: {getElementById: () => ({style: {getPropertyValue: () => '0.6'}})},
        getBoundingClientRect() { return {}; },
        classList: {add() {}}, addEventListener() {},
        remove() { frames.splice(frames.indexOf(this), 1); },
      };
    },
  };
  vm.runInNewContext(source, {window, document, location: {origin}, URLSearchParams, fetch,
    setTimeout: fn => timers.push(fn), matchMedia: () => ({matches: reducedMotion})});
  function notify(frame, type, scene, from = origin) {
    events.get('message')({source: frame.contentWindow, origin: from, data: {type, scene}});
  }
  return {host: window.KOneCity, frames, notify, timers, window, body, events};
}

test('viewport has a definite height before the first renderer measures, and resizes with the device', () => {
  const v = viewer();
  assert.equal(v.body.style.height, '712px');
  v.window.innerHeight = 320;
  v.events.get('resize')();
  assert.equal(v.body.style.height, '320px');
});

test('the outgoing city stays readable while the new city loads, and disappears after its fade', () => {
  const {host, frames, notify, timers} = viewer();
  host.select('tokyo', true);
  const tokyo = frames[0];
  assert.equal(host.daylight('tokyo'), '');
  notify(tokyo, 'city-ready', 'tokyo');
  host.connected(true);
  host.select('london', true);
  const london = frames[1];
  assert.equal(host.daylight('tokyo'), '0.6');
  assert.equal(host.daylight('london'), '');
  notify(london, 'city-ready', 'london');
  assert.equal(host.daylight('london'), '0.6');
  assert.equal(host.daylight('tokyo'), '');
  assert.equal(london.className, 'entering');
  assert.deepEqual(london.calls.slice(-2), [['active', true], ['connected', true]]);
  assert.deepEqual(tokyo.calls.at(-1), ['active', false]);
  timers.shift()();
  assert.deepEqual(frames, [london]);
});

test('late, mismatched and failed loads cannot replace the current city', () => {
  const {host, frames, notify} = viewer();
  host.select('tokyo', true);
  const current = frames[0];
  notify(current, 'city-ready', 'tokyo');
  host.select('london', true);
  const stale = frames[1];
  host.select('paris', true);
  const pending = frames[1];
  notify(stale, 'city-ready', 'london');
  notify(pending, 'city-ready', 'london');
  notify(pending, 'city-ready', 'paris', 'https://example.invalid');
  assert.equal(host.daylight('paris'), '');
  notify(pending, 'city-failed', 'paris');
  assert.deepEqual(frames, [current]);
  assert.equal(host.daylight('tokyo'), '0.6');
});

test('reselecting the displayed city cancels a pending switch and reduced motion skips the fade', () => {
  const {host, frames, notify, timers} = viewer(true);
  host.select('tokyo', true);
  notify(frames[0], 'city-ready', 'tokyo');
  host.select('london', true);
  host.select('tokyo', true);
  assert.equal(frames.length, 1);
  host.active(false);
  host.select('paris', false);
  const paris = frames[1];
  notify(paris, 'city-ready', 'paris');
  assert.deepEqual(frames, [paris]);
  assert.equal(timers.length, 0);
  assert.deepEqual(paris.calls[0], ['active', false]);
});

test('different and concurrent city requests reuse the three immutable library files; failed reads can retry', async () => {
  const files = {'catalog.json': [{id: 'tokyo'}, {id: 'london'}], 'motion.json': {}, 'life.json': {}};
  const reads = [];
  let available = false;
  const {host} = viewer(false, async name => {
    reads.push(name);
    return {ok: available, json: async () => files[name]};
  });
  await assert.rejects(host.sceneData('tokyo'), /Missing bundled resource/);
  available = true;
  const [tokyo, london] = await Promise.all([host.sceneData('tokyo'), host.sceneData('london')]);
  assert.equal(tokyo[0].id, 'tokyo');
  assert.equal(london[0].id, 'london');
  assert.equal(tokyo[1], london[1]);
  assert.equal((await host.sceneData('missing'))[0].id, 'tokyo');
  assert.equal(reads.length, 6);
});

test('a pending switch freezes the visible city, and failure resumes it only with the screen active', () => {
  const {host, frames, notify} = viewer();
  host.select('tokyo', true);
  const tokyo = frames[0];
  notify(tokyo, 'city-ready', 'tokyo');
  host.select('london', true);
  assert.deepEqual(tokyo.calls.at(-1), ['active', false]);
  notify(frames[1], 'city-failed', 'london');
  assert.deepEqual(tokyo.calls.at(-1), ['active', true]);
  host.active(false);
  host.select('paris', true);
  assert.equal(host.isActive(), false);
  notify(frames[1], 'city-failed', 'paris');
  assert.deepEqual(tokyo.calls.at(-1), ['active', false]);
});

test('the native place index tracks every display field in the bundled catalog', () => {
  const assets = path.join(__dirname, '../android/app/src/main/assets/wallpaper');
  const catalog = JSON.parse(fs.readFileSync(path.join(assets, 'catalog.json'), 'utf8'));
  const fields = ['id', 'cityId', 'cityLabel', 'country', 'countryLabel', 'title', 'cityZone'];
  const entries = fs.readFileSync(path.join(assets, 'places.tsv'), 'utf8').trimEnd().split('\n');
  assert.deepEqual(entries, catalog.map(scene => fields.map(field => scene[field] || '').join('\t')));
});
