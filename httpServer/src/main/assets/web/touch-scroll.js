/* Add momentum to Ace 1.4's touch scrolling without intercepting taps,
 * selection, pinch gestures, editing or its existing touchmove handler. */
(function () {
  'use strict';
  window.installAceTouchInertia = function (editor) {
    if (!editor || editor.$apkTouchInertia) return;
    editor.$apkTouchInertia = true;
    var target = editor.container;
    var gesture = null;
    var animation = 0;
    var lastTouch = 0;
    var now = function () { return window.performance && performance.now ? performance.now() : Date.now(); };
    function stop() {
      if (animation) cancelAnimationFrame(animation);
      animation = 0;
    }
    function start(event) {
      stop();
      lastTouch = now();
      if (event.touches.length !== 1 || (event.target.closest && event.target.closest('.ace_scrollbar'))) {
        gesture = null;
        return;
      }
      var touch = event.touches[0];
      gesture = { session: editor.session, x: touch.clientX, y: touch.clientY,
        scroll: editor.session.getScrollTop(), samples: [{ y: touch.clientY, t: lastTouch }],
        began: lastTouch, moved: false, blocked: false };
    }
    function move(event) {
      if (!gesture) return;
      if (event.touches.length !== 1) { gesture = null; return; }
      var touch = event.touches[0];
      var time = now();
      var dx = touch.clientX - gesture.x;
      var dy = touch.clientY - gesture.y;
      if (!gesture.moved && Math.abs(dy) + Math.abs(dx) > 8) {
        gesture.moved = true;
        // A long press is likely selection: leave it entirely to Ace/browser.
        if (time - gesture.began > 300) gesture.blocked = true;
      }
      gesture.samples.push({ y: touch.clientY, t: time });
      while (gesture.samples.length > 2 && time - gesture.samples[0].t > 120) gesture.samples.shift();
      if (gesture.samples.length > 12) gesture.samples.shift();
    }
    function end(event) {
      lastTouch = now();
      var g = gesture;
      gesture = null;
      if (!g || event.touches.length || g.blocked || !g.moved || editor.session !== g.session) return;
      var samples = g.samples;
      var first = samples[0], last = samples[samples.length - 1];
      var dt = last.t - first.t;
      if (dt <= 0 || lastTouch - last.t > 100 || Math.abs(last.y - first.y) < 8) return;
      // Start inertia only if Ace actually scrolled during the gesture.
      var moved = editor.session.getScrollTop() - g.scroll;
      var velocity = -(last.y - first.y) / dt;
      if (Math.abs(moved) < 1 || moved * velocity <= 0 || Math.abs(velocity) < 0.15) return;
      velocity = Math.max(-3, Math.min(3, velocity));
      var previous = lastTouch;
      function tick(time) {
        animation = 0;
        if (document.hidden || editor.session !== g.session || !target.getClientRects().length) return;
        var elapsed = Math.min(40, Math.max(0, time - previous));
        if (!elapsed) { animation = requestAnimationFrame(tick); return; }
        previous = time;
        var renderer = editor.renderer;
        if (!renderer.isScrollableBy(0, velocity)) return;
        var min = -renderer.scrollMargin.top;
        var max = Math.max(min, renderer.layerConfig.maxHeight - renderer.$size.scrollerHeight + renderer.scrollMargin.bottom);
        var current = g.session.getScrollTop();
        var next = Math.max(min, Math.min(max, current + velocity * elapsed));
        if (next === current) return;
        g.session.setScrollTop(next);
        velocity *= Math.exp(-elapsed / 240);
        if (Math.abs(velocity) >= 0.02) animation = requestAnimationFrame(tick);
      }
      animation = requestAnimationFrame(tick);
    }
    // Capture phase observes Ace's gesture even when Ace stops propagation;
    // passive listeners never cancel native events or selection.
    target.addEventListener('touchstart', start, { capture: true, passive: true });
    target.addEventListener('touchmove', move, { capture: true, passive: true });
    target.addEventListener('touchend', end, { capture: true, passive: true });
    target.addEventListener('touchcancel', function () { gesture = null; stop(); }, { capture: true, passive: true });
    target.addEventListener('wheel', stop, { passive: true });
    target.addEventListener('mousedown', function () { if (now() - lastTouch > 500) stop(); }, true);
    target.addEventListener('keydown', stop, true);
    editor.on('change', function () { gesture = null; stop(); });
    editor.on('changeSession', function () { gesture = null; stop(); });
    document.addEventListener('visibilitychange', function () { if (document.hidden) { gesture = null; stop(); } });
  };
}());
