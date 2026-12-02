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
    if (current?.key === key) return;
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
    select,
    daylight(scene) {
      if (!current || current.scene !== scene) return '';
      return current.frame.contentDocument?.getElementById('stage')?.style.getPropertyValue('--daylight') || '';
    },
    active(value) { active = !!value; runtime(current)?.active(active); },
    connected(value) { connected = !!value; runtime(current)?.connected(connected); },
    sweep(back) { runtime(current)?.sweep(back); },
  };
})();
