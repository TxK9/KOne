const { test } = require('node:test');
const assert = require('node:assert/strict');
const vm = require('node:vm');
const fs = require('node:fs');
const path = require('node:path');

const source = fs.readFileSync(path.join(__dirname, '../android/app/src/main/assets/wallpaper/viewer.js'), 'utf8');
const origin = 'https://appassets.androidplatform.net';

function viewer(reducedMotion = false) {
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
  vm.runInNewContext(source, {window, document, location: {origin}, URLSearchParams,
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
