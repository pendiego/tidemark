// Ported from the app: Tide.kt, UsagePresentation.kt, WearSnapshotStore.kt. Keep the numbers in step with it.
export const HIGH = 90;

export function bezier(x1, y1, x2, y2) {
  const at = (a, b, t) => ((1 - 3 * b + 3 * a) * t + (3 * b - 6 * a)) * t * t + 3 * a * t;
  return x => {
    if (x <= 0 || x >= 1) return Math.min(1, Math.max(0, x));
    let lo = 0, hi = 1;
    for (let i = 0; i < 20; i++) {
      const mid = (lo + hi) / 2;
      if (at(x1, x2, mid) < x) lo = mid; else hi = mid;
    }
    return at(y1, y2, lo);
  };
}
export const tideEase = bezier(.23, 1, .32, 1);
export const standard = bezier(.4, 0, .2, 1); // Compose tween() default
export const outCubic = t => 1 - (1 - t) ** 3;
const mod1 = v => v - Math.floor(v);

const n = v => Math.round(v * 10) / 10;

export function waterPath(w, h, level, tide, { least = 0, rest, swell, length }) {
  const shown = level * tide.rise;
  if (shown <= 0) return 'M0 0Z';
  if (shown >= 1) return `M0 0H${n(w)}V${n(h)}H0Z`;
  const top = h - Math.max(shown * h, least);
  const lift = (rest + swell * tide.swell) * 2;
  const half = length / 2;
  const start = (mod1(tide.phase) - 1) * length;
  let d = `M${n(start)} ${n(top)}`;
  let up = -1;
  for (let x = start; x < w; x += half, up = -up) d += `q${n(half / 2)} ${n(lift * up)} ${n(half)} 0`;
  return `${d}V${n(h)}H${n(start)}Z`;
}

export const elapsed = (win, now) => win.reset <= now || now < win.start ? null : (now - win.start) / (win.reset - win.start);

export function pace(win, now) {
  if (win.reset <= now) return { kind: 'unknown' };
  if (win.percent >= 100) return { kind: 'exhausted' };
  const gone = elapsed(win, now);
  if (gone === null || gone < .1 || win.percent === 0) return { kind: 'unknown' };
  const at = win.start + (now - win.start) * 100 / win.percent;
  return at < win.reset - (win.reset - win.start) / 10 ? { kind: 'runsOut', at } : { kind: 'lasts' };
}

const LEVELS = ['ok', 'high', 'runsOut', 'exhausted'];
const levelOf = (win, now) => {
  if (win.percent >= 100) return 'exhausted';
  if (pace(win, now).kind === 'runsOut') return 'runsOut';
  return win.percent >= HIGH ? 'high' : 'ok';
};
const rank = (c, now) => c.level === 'exhausted' ? c.win.reset : c.level === 'runsOut' ? -pace(c.win, now).at : c.win.percent;

export function critical(accounts, now) {
  return accounts
    .flatMap(account => account.windows.map(win => ({ account, win, level: levelOf(win, now) })))
    .filter(c => c.win.reset > now)
    .sort((a, b) => LEVELS.indexOf(b.level) - LEVELS.indexOf(a.level) || rank(b, now) - rank(a, now))[0];
}

export function duration(seconds) {
  const minutes = Math.floor((seconds + 59) / 60);
  const days = Math.floor(minutes / 1440), hours = Math.floor(minutes % 1440 / 60), mins = minutes % 60;
  return days ? `${days}d ${hours}h` : hours ? `${hours}h ${String(mins).padStart(2, '0')}min` : `${mins}min`;
}

export function along(points, x) {
  const i = points.findIndex(p => p[0] >= x);
  if (i < 0) return points.at(-1)[1];
  if (i === 0) return points[0][1];
  const [[x0, y0], [x1, y1]] = [points[i - 1], points[i]];
  return y0 + (y1 - y0) * (x - x0) / (x1 - x0);
}

export function wearCountdown(seconds) {
  const days = Math.floor(seconds / 86400), hours = Math.floor(seconds % 86400 / 3600), mins = Math.floor(seconds % 3600 / 60);
  return days ? `${days}d ${hours}h` : hours ? `${hours}h ${mins}min` : `${Math.max(mins, 1)}min`;
}

export function motion(v, paint, calm) {
  const runs = new Map();
  let frame = 0, last = 0;
  const tick = now => {
    const dt = last ? now - last : 16;
    last = now;
    for (const [key, run] of runs) {
      run.t += dt;
      if (run.t < 0) continue;
      const p = run.ms ? Math.min(1, run.t / run.ms) : 1;
      v[key] = run.from + (run.to - run.from) * run.ease(p);
      if (p === 1) { runs.delete(key); run.done?.(); }
    }
    paint(v);
    frame = runs.size ? requestAnimationFrame(tick) : 0;
    if (!frame) last = 0;
  };
  const to = (key, target, ms, { ease = tideEase, delay = 0, done } = {}) => {
    runs.set(key, { from: v[key], to: target, ms: calm ? 0 : ms, ease, t: calm ? 0 : -delay, done });
    frame ||= requestAnimationFrame(tick);
  };
  to.stop = key => runs.delete(key);
  return to;
}

/** Tide.kt rememberTideMotion: the water stirs when a level changes, then brakes. */
export function surge(to, v, calm) {
  if (calm) return;
  to('swell', 1, 300, { ease: standard, done: () => to('swell', 0, 1800, { ease: standard }) });
  to('phase', v.phase + .67, 1800, { ease: outCubic });
}
