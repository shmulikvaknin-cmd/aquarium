// Shared deterministic-timeline helpers. Every scene exposes window.seek(t) and window.DURATION.
export const clamp = (x, a = 0, b = 1) => Math.min(b, Math.max(a, x));
export const seg = (t, a, b) => clamp((t - a) / (b - a));
export const ease = x => (x < 0.5 ? 4 * x * x * x : 1 - Math.pow(-2 * x + 2, 3) / 2); // zero velocity at ends
export const easeOut = x => 1 - Math.pow(1 - x, 3);
export const lerp = (a, b, u) => a + (b - a) * u;

export function setup(duration, seek) {
  window.DURATION = duration;
  window.seek = seek;
  const render = new URLSearchParams(location.search).has('render');
  const stage = document.getElementById('stage');
  window.READY = document.fonts.ready.then(() => { seek(0); return true; });
  if (render) return;
  document.body.classList.add('preview');
  const fit = () => {
    const s = Math.min(innerWidth / 1080, innerHeight / 1920);
    stage.style.transform = `scale(${s})`;
  };
  fit();
  addEventListener('resize', fit);
  const t0 = performance.now();
  const loop = () => { seek(((performance.now() - t0) / 1000) % duration); requestAnimationFrame(loop); };
  window.READY.then(loop);
}
