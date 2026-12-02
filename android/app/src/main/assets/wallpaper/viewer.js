/* Keep the displayed city until the next local renderer has loaded its artwork. */
(() => {
  'use strict';
  let current = null, pending = null, outgoing = null;
  let active = true, connected = false;
  // Android WebView can report a zero CSS percentage height before its first child is laid out.
  function fitViewport() {
    const height = window.innerHeight;
    if (height > 0) document.body.style.height = height + 'px';
  }
  fitViewport();
  window.addEventListener('resize', fitViewport);
  // Each city has its own renderers. All use the same immutable metadata for this WebView.
  let library;
  function sceneData(id) {
    if (!library) {
      const read = async name => {
        const response = await fetch(name);
        if (!response.ok) throw Error('Missing bundled resource');
        return response.json();
      };
      library = Promise.all(['catalog.json', 'motion.json', 'life.json'].map(read))
        .then(([catalog, motion, life]) => ({first: catalog[0], scenes: new Map(catalog.map(s => [s.id, s])), motion, life}))
        .catch(error => { library = null; throw error; });
    }
    return library.then(data => [data.scenes.get(id) || data.first, data.motion, data.life]);
  }
  const runtime = slot => slot?.frame.contentWindow?.KOneWallpaper;
  function discard(slot) {
    if (!slot) return;
    runtime(slot)?.active(false);
    slot.frame.remove();
  }
  function select(scene, motion) {
    if (!/^[a-z0-9-]+$/.test(scene)) return;
    const key = scene + '/' + motion;
    if (pending?.key === key) return;
    discard(pending);
    pending = null;
    if (current?.key === key) {
      runtime(current)?.active(active);
      return;
    }
    // Keep the outgoing painting on screen, but give its frame budget to the incoming city.
    runtime(current)?.active(false);
    discard(outgoing);
    outgoing = null;
    const frame = document.createElement('iframe');
    frame.tabIndex = -1;
    pending = {frame, scene, motion, key};
    frame.src = 'index.html?' + new URLSearchParams({scene, motion: motion ? 'on' : 'off'});
    document.body.appendChild(frame);
  }
  window.addEventListener('message', event => {
    const next = pending;
    if (event.origin !== location.origin || !next || event.source !== next.frame.contentWindow ||
        event.data?.scene !== next.scene) return;
    if (event.data.type === 'city-failed') {
      discard(next);
      pending = null;
      runtime(current)?.active(active);
      return;
    }
    if (event.data.type !== 'city-ready') return;
    const previous = current;
    current = next;
    pending = null;
    outgoing = previous;
    runtime(previous)?.active(false);
    runtime(next)?.active(active);
    runtime(next)?.connected(connected);
    const fade = previous && next.motion && active && !matchMedia('(prefers-reduced-motion: reduce)').matches;
    next.frame.className = fade ? 'entering' : '';
    next.frame.getBoundingClientRect();
    next.frame.classList.add('painted');
    const finish = () => {
      if (previous && outgoing === previous) {
        discard(previous);
        outgoing = null;
      }
    };
    if (fade) {
      next.frame.addEventListener('transitionend', finish, {once: true});
      setTimeout(finish, 320);
    } else finish();
  });
  window.KOneCity = {
    select, sceneData,
    isActive() { return active; },
    daylight(scene) {
      if (!current || current.scene !== scene) return '';
      return current.frame.contentDocument?.getElementById('stage')?.style.getPropertyValue('--daylight') || '';
    },
    active(value) {
      active = !!value;
      runtime(pending)?.active(active);
      runtime(current)?.active(active && !pending);
    },
    connected(value) { connected = !!value; runtime(current)?.connected(connected); },
    sweep(back) { runtime(current)?.sweep(back); },
  };
})();
