import strings from './strings.js';
import { HIGH, along, critical, duration, elapsed, motion, outCubic, pace, surge, waterPath, wearCountdown } from './tide.js';

const lang = document.documentElement.lang;
const S = strings[lang.slice(0, 2)];
const calm = matchMedia('(prefers-reduced-motion: reduce)').matches;
const fmt = (key, ...args) => S[key].replace(/%(\d)\$[sd]/g, (_, n) => args[n - 1]).replaceAll('%%', '%');
const put = (el, text) => { if (el.textContent !== text) el.textContent = text; };
const icon = (name, cls = '') => `<svg class="i ${cls}" aria-hidden="true"><use href="#${name}"/></svg>`;

/* A made-up Monday afternoon, read by the same rules as the app. */
const HOUR = 3600, START = Date.UTC(2026, 11, 21, 14) / 1000, END = START + 5 * HOUR;
const FIVE = 5 * HOUR, WEEK = 168 * HOUR, SWAP = START + 68 * 60;
const claudeFive = [[0, 0], [.04, .03], [.1, .14], [.2, .25], [.3, .36], [.4, .5], [.5, .66], [.56, .72], [.64, .84], [.7, .92], [.78, 1], [1, 1]];
const claudeWeek = [[0, 0], [.12, .1], [.25, .17], [.4, .33], [.52, .41], [.6, .5]];
const codexFive = [[0, 0], [.1, .07], [.2, .16], [.33, .24], [.5, .31], [.65, .4], [.8, .45]];
const codexWeek = [[0, 0], [.1, .09], [.22, .16], [.36, .31], [.5, .38], [.6, .49], [.68, .55]];
const codexDays = [11, 16, 13, 9, 0, 4, 17, 12, 4, 12, 15, 3, 8, 13];

const win = (kind, start, length, used, curve) =>
  ({ kind, start, reset: start + length, level: used, percent: Math.round(used * 100), curve });

function world(minute) {
  const now = START + minute * 60, used = along(claudeFive, minute / 300), renewed = now >= END;
  const swapped = now >= SWAP;
  return {
    now,
    accounts: [
      { name: 'Claude 1', icon: 'claude', windows: [
        renewed ? win('5h', END, FIVE, 0, [[0, 0]]) : win('5h', START, FIVE, used, claudeFive),
        win('7d', START - 102 * HOUR, WEEK, .5 + .08 * used, claudeWeek),
      ] },
      { name: 'Codex 1', icon: 'codex', windows: [
        swapped ? win('5h', SWAP, FIVE, along(codexFive, (now - SWAP) / FIVE), codexFive) : win('5h', SWAP - FIVE, FIVE, .62, [[0, 0]]),
        win('7d', START - 114 * HOUR, WEEK, .55, codexWeek),
      ] },
    ],
  };
}

const intl = options => new Intl.DateTimeFormat(lang, { timeZone: 'UTC', ...options });
const time = intl({ hour: '2-digit', minute: '2-digit', hourCycle: 'h23' });
const weekday = intl({ weekday: 'short' }), monthDay = intl({ month: 'short', day: 'numeric' });
const sameDay = (a, b) => Math.floor(a / 86400) === Math.floor(b / 86400);
const clock = (at, now) => sameDay(at, now) ? time.format(at * 1000) : `${weekday.format(at * 1000)}${lang === 'en' ? '' : ','} ${time.format(at * 1000)}`;
const atLabel = (at, now) => sameDay(at, now) ? fmt('at_today', clock(at, now)) : clock(at, now);
const resets = (w, now) => fmt(sameDay(w.reset, now) ? 'resets_today' : 'resets_later', clock(w.reset, now));
const kindLabel = w => S[w.kind === '5h' ? 'window_5h' : 'window_7d'];
const [ACCENT, DARK, DANGER] = [['var(--accent)', 'var(--on-accent)'], ['var(--ink2)', 'var(--cream)'], ['var(--danger)', 'var(--cream)']];
const water = w => w.percent >= HIGH ? DANGER : w.kind === '5h' ? ACCENT : DARK;

const header = refresh => `<div class="bar"><span class="brand">${icon('mark')}tidemark</span>${refresh ? `<span class="round">${icon('refresh', 'line')}</span>` : ''}</div>`;
const nav = on => `<div class="nav" style="--i:${on}"><span class="slide"></span>${['usage', 'accounts', 'settings'].map((tab, i) =>
  `<span class="${i === on ? 'on' : ''}">${i ? icon(tab, 'line') : '<svg class="i tank-icon" viewBox="0 0 24 24"><g clip-path="url(#tank-clip)"><path transform="translate(4 1)"/></g><rect x="4" y="1" width="16" height="22" rx="5"/></svg>'}${S[`nav_${tab}`]}</span>`).join('')}</div><span class="handle"></span>`;
const heads = `<div class="heads" role="status">${icon('mark')}<div><b></b><p></p></div></div>`;
const face = (label, cls = '') => `<div class="face ${cls}"><span>${label}</span><b></b><i></i></div>`;
const tank = key => `<div><div class="tank">${face(S[key])}${face(S[key], 'wet')}</div><p></p></div>`;
const account = a => `<div class="acct"><h4>${icon(a.icon, a.icon)}${a.name}${icon('go', 'line go')}</h4><div class="pair">${tank('window_5h')}${tank('window_7d')}</div></div>`;

function roll(el, text, up) {
  if (el.textContent === text) return;
  const quiet = performance.now() - (el.rolled || 0) > 220;
  const first = !el.textContent;
  el.rolled = performance.now();
  el.textContent = text;
  if (quiet && !first && !calm) el.animate([{ transform: `translateY(${up ? 50 : -50}%)`, opacity: 0 }, {}], { duration: 220, easing: 'cubic-bezier(.23,1,.32,1)' });
}

function paintTank(el, w, now, level, tide) {
  const [dry, wet] = el.querySelectorAll('.face'), [bg, fg] = water(w);
  for (const f of [dry, wet]) {
    const number = f.children[1];
    roll(number, `${w.percent}%`, w.percent > parseInt(number.textContent));
    f.lastElementChild.style.transform = `translateY(${Math.min(77.5, Math.max(0, 80 * (1 - elapsed(w, now)) - 1.25))}px)`;
  }
  wet.style.background = bg;
  wet.style.color = fg;
  wet.style.clipPath = `path("${waterPath(162, 80, level, tide, { least: 4, rest: 1.5, swell: 2.5, length: 20 })}")`;
  put(el.lastElementChild, resets(w, now));
}

const paintTabIcon = (root, level, tide) =>
  root.querySelector('.tank-icon path').setAttribute('d', waterPath(16, 22, level, tide, { least: 2, rest: 1, swell: 1, length: 10 }));

const line = points => points.map(([x, y]) => `L${x.toFixed(1)} ${y.toFixed(1)}`).join('').replace('L', 'M');

function usageScreen(root) {
  const { accounts } = world(0);
  root.innerHTML = `${heads}${header(true)}<div class="hero-tide"><p class="row"><span></span><span>${S.usage_updated_now}</span></p><h3></h3><p class="sub t16"></p><p class="full">100%</p>
<svg class="tide-chart" viewBox="0 0 384 120"><path class="rule" d="M0 8H384M0 119.5H384"/><path class="past"/><path class="next"/><path class="block"/><path class="top"/><path class="dash"/><path class="end" d="M342 8V120"/><circle class="hit" r="4" cy="8"/><circle class="here" r="6"/></svg>
<p class="now"><span>${S.chart_now}</span></p><p class="row"><span></span><span></span></p></div>${accounts.map(account).join('')}<p class="legend">${S.tank_legend}</p>${nav(0)}`;
  const $ = s => root.querySelector(s), [from, to] = root.querySelectorAll('.now + .row span');
  const tanks = [...root.querySelectorAll('.pair > div')];
  return ({ now, accounts }, v) => {
    const c = critical(accounts, now), w = c.win, p = pace(w, now), gone = elapsed(w, now), [color] = water(w);
    put($('.row span'), `${c.account.name} · ${kindLabel(w)}`);
    const title = p.kind === 'runsOut' ? fmt('hero_runs_out', atLabel(p.at, now)) : S[{ exhausted: 'status_limit_reached', high: 'hero_high', ok: 'status_within_limits' }[c.level]];
    put($('h3'), title);
    $('h3').classList.toggle('bad', c.level === 'exhausted');
    put($('.sub'), p.kind === 'runsOut' ? fmt('hero_early', duration(w.reset - p.at)) : `${resets(w, now)} · ${fmt('resets_in', duration(w.reset - now))}`);
    const label = at => w.kind === '5h' ? clock(at, now) : monthDay.format(at * 1000);
    put(from, label(w.start));
    put(to, label(w.reset));
    $('.now span').style.cssText = `left:${gone * 342}px;transform:translateX(${-gone * 100}%);opacity:${gone >= .2 && gone <= .8 ? 1 : 0}`;

    const at = (t, u) => [t * 342, 120 - 112 * Math.min(1, u) * v.rise];
    const here = at(gone, w.level), blocked = p.kind === 'runsOut' ? (p.at - w.start) / (w.reset - w.start) : p.kind === 'exhausted' ? gone : null;
    const ahead = blocked !== null ? at(blocked, 1) : p.kind === 'lasts' ? at(1, w.level / gone) : here;
    const draw = (s, d) => $(s).setAttribute('d', d);
    $('.tide-chart').style.setProperty('--water', color);
    draw('.past', `${line([[0, 120], ...w.curve.filter(q => q[0] < gone).map(q => at(...q)), here, [here[0], 120]])}Z`);
    draw('.next', `${line([[here[0], 120], here, ahead, [ahead[0], 120]])}Z`);
    draw('.dash', line([here, ahead]));
    draw('.block', blocked === null ? '' : `M${blocked * 342} 8H342V120H${blocked * 342}Z`);
    draw('.top', blocked === null ? '' : `M${blocked * 342} 8H342`);
    $('.hit').style.display = p.kind === 'runsOut' ? '' : 'none';
    $('.hit').setAttribute('cx', ahead[0]);
    $('.hit').setAttribute('cy', ahead[1]);
    $('.here').setAttribute('cx', here[0]);
    $('.here').setAttribute('cy', here[1]);
    const windows = accounts.flatMap(a => a.windows);
    windows.forEach((w, i) => paintTank(tanks[i], w, now, v[i], v));
    paintTabIcon(root, Math.max(v[0], v[1], v[2], v[3]), v);
    return `${c.account.name}, ${kindLabel(w)}: ${w.percent}%. ${title}`;
  };
}

/* Watch, in the 480px of the real screen. */
const ring = (r, width, cls, arc) => `<circle class="${cls}" cx="240" cy="240" r="${r}" stroke-width="${width}" pathLength="360" transform="rotate(${arc === 360 ? -90 : -55} 240 240)" stroke-dasharray="${arc} 360"/>`;
const setRing = (el, arc, level) => { el.setAttribute('stroke-dasharray', `${arc * level} 360`); el.style.display = level > 0 ? '' : 'none'; };
const wearTime = '<text class="time"><textPath href="#wear-arc" startOffset="50%"></textPath></text>';
const glyph = (name, x, y, size, cls = '') => `<svg x="${x}" y="${y}" width="${size}" height="${size}" class="${cls}"><use href="#${name}"/></svg>`;

function wearPage(a, page) {
  return `<svg viewBox="0 0 480 480" class="wear" aria-hidden="true">${ring(225, 17, 'track', 290)}${ring(225, 17, 'outer', 0)}${ring(203, 10.6, 'track', 290)}${ring(203, 10.6, 'inner', 0)}${wearTime}
<path class="sliders" d="M221 77.500h38M221 92.500h38"/><circle cx="235" cy="77.5" r="5"/><circle cx="245" cy="92.5" r="5"/>
<g class="who">${glyph(a.icon, 143, 134, 43, a.icon)}<text x="199" y="168" class="serif" font-size="34">${a.name}</text></g>
<text x="240" y="262" class="big"></text><text x="240" y="310" font-size="23" class="soft"></text><text x="240" y="368" font-size="28" class="soft"></text><text x="240" y="405" font-size="23" class="soft"></text>
${[0, 1].map(i => `<circle cx="${225 + 30 * i}" cy="454" r="${i === page ? 7 : 5.5}" class="${i === page ? '' : 'dot'}"/>`).join('')}</svg>`;
}

function paintWear(svg, a, now, v, i) {
  const texts = svg.querySelectorAll('text'), [five, week] = a.windows;
  put(svg.querySelector('textPath'), time.format(now * 1000));
  setRing(svg.querySelector('.outer'), 290, v[i] * v.rise);
  setRing(svg.querySelector('.inner'), 290, v[i + 1] * v.rise);
  texts[2].innerHTML = `${five.percent}<tspan font-size="46" font-weight="400">%</tspan>`;
  put(texts[3], `5h · ${fmt('renewal_in', wearCountdown(five.reset - now))}`);
  texts[4].innerHTML = `${S.window_7d}<tspan dx="14" font-size="32" font-weight="500" class="cream">${week.percent}%</tspan>`;
  put(texts[5], fmt('renewal_in', wearCountdown(week.reset - now)));
}

function tile({ now, accounts }) {
  const row = (a, y) => `${glyph(a.icon, 85, y - 26, 34, a.icon)}<text x="130" y="${y}" font-size="32" font-weight="500" class="left cream">${a.name}</text>
<text x="395" y="${y + 11}" font-size="60" font-weight="600" class="right cream">${a.windows[0].percent}<tspan font-size="30" font-weight="500">%</tspan></text>
<text x="85" y="${y + 45}" font-size="24" class="left soft">${S.window_5h} · ${wearCountdown(a.windows[0].reset - now)}</text>`;
  return `<svg viewBox="0 0 480 480" class="wear" aria-hidden="true">${ring(220, 15, 'track', 360)}${ring(220, 15, 'outer', 0)}${ring(197.5, 8.5, 'track', 360)}${ring(197.5, 8.5, 'inner', 0)}${row(accounts[0], 171)}<path class="cut" d="M85 240H395"/>${row(accounts[1], 300)}</svg>`;
}

const onSeen = (el, run) => new IntersectionObserver((entries, io) => {
  if (entries.some(e => e.isIntersecting)) { io.disconnect(); run(); }
}, { threshold: .35 }).observe(el);
const seen = (el, run) => calm ? run() : onSeen(el, run);

const levels = accounts => Object.fromEntries(accounts.flatMap(a => a.windows).map((w, i) => [i, w.level]));
const REST = 168; // 16:48, the hour the still screens show

function headsUp(root) {
  const box = root.querySelector('.heads');
  let timer = 0;
  return (title, body) => {
    clearTimeout(timer);
    box.classList.toggle('on', !!title);
    if (!title) return;
    put(box.querySelector('b'), title);
    put(box.querySelector('p'), body);
    timer = setTimeout(() => box.classList.remove('on'), 4000);
  };
}

const demos = {
  hours(root) {
    const from = calm ? REST : 30;
    const ticks = [60, 120, 180, 240, 300].map(m => `<span style="--at:${(m - 30) / 276}">${time.format((START + m * 60) * 1000)}</span>`).join('');
    root.insertAdjacentHTML('afterbegin', '<svg class="tide" aria-hidden="true"><path/></svg>');
    root.insertAdjacentHTML('beforeend', `<div class="hours"><label for="hour">${S.site_hours}</label><output for="hour"></output><input type="range" id="hour" min="30" max="306" value="${from}"><div class="ticks" aria-hidden="true">${ticks}</div></div>`);
    const tide = root.querySelector('.tide'), size = { width: 0, height: 0 };
    const input = root.querySelector('input'), output = root.querySelector('output'), watch = root.querySelector('.watch');
    const phone = root.querySelector('.screen'), paintPhone = usageScreen(phone), notify = headsUp(phone);
    let state = world(from), percents = '', mood = '';
    watch.innerHTML = wearPage(state.accounts[0], 0);
    const v = { rise: 0, swell: calm ? 0 : 1, phase: 0, minute: from, resize: 0, ...levels(state.accounts) };
    const to = motion(v, () => {
      tide.firstElementChild.setAttribute('d', waterPath(size.width, size.height, v[0], v, { rest: 4, swell: 10, length: 240 }));
      document.body.classList.toggle('flooded', size.height * (1 - v[0] * v.rise) < 36);
      if (input.valueAsNumber !== Math.round(v.minute)) input.value = v.minute;
      state = world(v.minute);
      const windows = state.accounts.flatMap(a => a.windows), next = windows.map(w => w.percent).join();
      if (next !== percents) {
        percents = next;
        windows.forEach((w, i) => to(i, w.level, 900));
        surge(to, v, calm);
      }
      const { percent } = windows[0], claude = state.accounts[0].name;
      const now = percent >= HIGH ? 'high' : percent ? 'ok' : 'renewed';
      if (now !== mood) {
        document.body.classList.toggle('high', now === 'high');
        if (now === 'high' && mood === 'ok') notify(S.notification_high_usage_title, `${claude} · 5h ${percent}%`);
        else if (now === 'renewed') notify(fmt('notification_renewed_title_5h', claude), fmt('notification_renewed_text', 100));
        else notify();
        mood = now;
      }
      const spoken = paintPhone(state, v), hour = time.format(state.now * 1000);
      paintWear(watch.firstElementChild, state.accounts[0], state.now, v, 0);
      put(output, fmt('site_reading', `${percent}%`, hour));
      input.setAttribute('aria-valuetext', `${hour}. ${spoken}`);
      input.style.setProperty('--p', `${(v.minute - 30) / 2.76}%`);
    }, calm);
    new ResizeObserver(([{ contentRect }]) => { Object.assign(size, { width: contentRect.width, height: contentRect.height }); to('resize', 0, 0); }).observe(tide);
    to('rise', 1, 900);
    to('minute', REST, 2400, { ease: outCubic, delay: 700 });
    input.addEventListener('input', () => to('minute', input.valueAsNumber, 0));
  },

  detail(root) {
    const { now, accounts } = world(REST), a = accounts[1], top = Math.max(20, ...codexDays);
    const phone = root.querySelector('.screen');
    phone.innerHTML = `${header(true)}<div class="stack"><p class="back">${icon('back', 'line')}${a.name}</p>
<fieldset class="switch"><legend class="sr">${a.name}</legend><span class="slide"></span>${a.windows.map((w, i) => `<label><input type="radio" name="window" value="${i}" ${i ? 'checked' : ''}>${kindLabel(w)}</label>`).join('')}</fieldset>
<div><p class="huge"><b></b><span>${S.usage_used}</span></p><p class="pace t16"></p></div>
<div><svg class="area" viewBox="0 0 336 180"><rect width="336" height="180" rx="8"/><g clip-path="url(#reveal)"><path class="fill"/><path class="edge"/><path class="even" d="M0 180L336 0"/><circle r="4"/></g></svg><p class="now"><span>${S.chart_now}</span></p><p class="row"><span></span><span></span></p></div>
<p class="muted">${S.chart_legend}</p><p class="rowline"><b class="t16">${S.detail_resets}</b><span></span></p>
<div class="days"><h4>${S.history_title}</h4><p class="muted">${S.history_helper}</p><svg viewBox="0 0 336 72">${codexDays.map((d, i) => `<rect x="${i * 24.29}" y="${72 - d / top * 72}" width="20.29" height="${d / top * 72}" class="${i === 13 ? 'today' : ''}"/>`).join('')}<path d="M0 ${72 * (1 - 100 / 7 / top)}H336"/></svg><p class="row"><span>${monthDay.format((now - 13 * 86400) * 1000)}</span><span>${S.history_today}</span></p></div></div>${nav(0)}`;
    const $ = s => phone.querySelector(s), [from, until] = phone.querySelectorAll('.now + .row span'), reveal = document.querySelector('#reveal rect');
    const widget = root.querySelector('.widget');
    widget.innerHTML = accounts.map(acc => `<div><h4>${icon(acc.icon, acc.icon)}${acc.name}</h4>${acc.windows.map(w => {
      const p = pace(w, now), out = p.kind === 'runsOut';
      return `<p class="${out ? 'bad' : ''}"><span>${fmt(`widget_window_${w.kind}`, out ? fmt('widget_runs_out', clock(p.at, now)) : clock(w.reset, now))}</span><b>${w.percent}%</b></p><i class="${w.kind === '5h' ? 'five' : ''}"><i style="transform:translateX(${w.percent - 100}%)"></i></i>`;
    }).join('')}</div>`).join('');
    const tide = { rise: 0, swell: calm ? 0 : 1, phase: 0, reveal: 0 };
    const to = motion(tide, v => {
      reveal.setAttribute('width', 344 * v.reveal);
      paintTabIcon(phone, .72, v);
    }, calm);
    const show = i => {
      const w = a.windows[i], gone = elapsed(w, now), p = pace(w, now), number = $('.huge b');
      const points = [...w.curve.filter(q => q[0] < gone), [gone, w.level]].map(([t, u]) => [t * 336, 180 * (1 - u)]);
      const label = at => w.kind === '5h' ? clock(at, now) : monthDay.format(at * 1000);
      $('.switch').style.setProperty('--i', i);
      roll(number, `${w.percent}%`, w.percent > parseInt(number.textContent));
      put($('.pace'), S[p.kind === 'lasts' ? 'pace_lasts' : 'pace_unknown']);
      $('.area').style.setProperty('--water', water(w)[0]);
      $('.area .edge').setAttribute('d', line(points));
      $('.area .fill').setAttribute('d', `${line(points)}V180H0Z`);
      $('.area circle').setAttribute('cx', points.at(-1)[0]);
      $('.area circle').setAttribute('cy', points.at(-1)[1]);
      $('.now span').style.cssText = `left:${gone * 336}px;transform:translateX(${-gone * 100}%)`;
      put(from, label(w.start));
      put(until, label(w.reset));
      put($('.rowline span'), `${atLabel(w.reset, now)} · ${fmt('resets_in', duration(w.reset - now))}`);
      tide.reveal = 0;
      to('reveal', 1, 450, { delay: 100 });
    };
    show(1);
    to.stop('reveal');
    seen(phone, () => { to('rise', 1, 900); surge(to, tide, calm); to('reveal', 1, 450, { delay: 100 }); root.classList.add('seen'); });
    $('.switch').addEventListener('change', e => show(+e.target.value));
  },

  watch(root) {
    const state = world(REST), v = { rise: 0, ...levels(state.accounts) }, pager = root.querySelector('.pager'), tileBox = root.querySelector('.tile');
    pager.innerHTML = state.accounts.map(wearPage).join('');
    tileBox.innerHTML = tile(state);
    const to = motion(v, () => {
      [...pager.children].forEach((svg, i) => paintWear(svg, state.accounts[i], state.now, v, i * 2));
      setRing(tileBox.querySelector('.outer'), 360, v[0] * v.rise);
      setRing(tileBox.querySelector('.inner'), 360, v[2] * v.rise);
    }, calm);
    const turn = page => pager.scrollTo({ left: page * pager.clientWidth, behavior: calm ? 'auto' : 'smooth' });
    to('rise', 0, 0);
    seen(root, () => to('rise', 1, 900));
    pager.addEventListener('click', () => turn(pager.scrollLeft < pager.clientWidth / 2 ? 1 : 0));
    root.insertAdjacentHTML('beforeend', `<p class="hint">${S.site_swipe}</p>`);
  },

  alerts(root) {
    const { now, accounts } = world(REST), claude = accounts[0], [five] = claude.windows, phone = root.querySelector('.screen');
    const rows = [
      ['high_alerts', true, S.notification_high_usage_title, `${claude.name} · 5h 90%`],
      ['pace', false, fmt('overview_runs_out', claude.name), fmt('pace_runs_out_window', S.window_5h, atLabel(pace(five, now).at, now))],
      ['renewal', true, fmt('notification_renewed_title_5h', claude.name), fmt('notification_renewed_text', 100)],
    ];
    const row = ([key, on]) => `<button type="button" role="switch" aria-checked="${on}"><span><b class="t16">${S[`settings_${key}_title`]}</b><span class="t14">${S[`settings_${key}_helper`]}</span></span><i></i></button>`;
    phone.innerHTML = `${heads}${header(false)}<div class="stack settings"><h3>${S.settings_title}</h3><h4>${S.settings_alerts_section}</h4><div class="card">${rows.map(row).join('')}</div><h4>${S.settings_watch_section}</h4><div class="card"><div class="still"><span><b class="t16">${S.settings_tile_title}</b><span class="t14">${S.settings_tile_helper_two}</span></span><i class="on"></i></div></div></div>${nav(2)}`;
    paintTabIcon(phone, .72, { rise: 1, swell: 0, phase: 0 });
    const watch = root.querySelector('.watch'), pref = (y, name, help) => `<g transform="translate(21 ${y})"><rect width="438" height="112" rx="34" class="track-fill"/><text x="26" y="46" font-size="28" font-weight="500" class="left cream">${S[name]}</text><text x="26" y="82" font-size="23" class="left soft">${S[help]}</text><rect class="pill" x="332" y="31" width="85" height="51" rx="25.5"/><circle class="knob" cx="394" cy="56.5" r="17"/></g>`;
    watch.innerHTML = `<svg viewBox="0 0 480 480" class="wear" aria-hidden="true">${wearTime}<text x="240" y="125" class="serif" font-size="34">${S.wear_settings_title}</text>${pref(150, 'wear_setting_seven_day', 'wear_setting_seven_day_help')}${pref(275, 'wear_setting_alerts', 'wear_setting_alerts_help')}<text x="240" y="428" font-size="23" class="soft">${S.wear_sync_synced}</text></svg>`;
    put(watch.querySelector('textPath'), time.format(now * 1000));
    const notify = headsUp(phone), mirror = watch.querySelectorAll('g')[1];
    phone.querySelectorAll('button').forEach((button, i) => button.addEventListener('click', () => {
      const on = button.getAttribute('aria-checked') !== 'true';
      button.setAttribute('aria-checked', on);
      notify(on && rows[i][2], rows[i][3]);
      if (i === 0) setTimeout(() => mirror.classList.toggle('off', button.getAttribute('aria-checked') !== 'true'), 400); // the Data Layer takes a moment
    }));
    onSeen(phone, () => setTimeout(notify, calm ? 0 : 600, rows[0][2], rows[0][3]));
    root.insertAdjacentHTML('beforeend', `<p class="hint">${S.site_switches}</p>`);
  },

  connect(root) {
    const phone = root.querySelector('.screen');
    const cards = [['claude', 'Claude'], ['codex', 'Codex'], ['opencode', 'OpenCode Go'], ['copilot', 'Copilot']];
    phone.innerHTML = `<svg class="sea" viewBox="0 0 384 853" aria-hidden="true"><path/></svg>${header(false)}<div class="stack connect"><div class="ask"><h3>${S.onboarding_connect_title}</h3><p class="t16">${S.onboarding_connect_body}</p></div>
${cards.map(([id, name], i) => `<div class="card arrive" style="--d:${60 * i}ms">${icon(id, id)}<span><b class="t16">${fmt('accounts_connect', name)}</b><span class="t14">${S[`connect_${id}_body`]}</span></span>${icon('go', 'line go')}</div>`).join('')}
<div class="lock arrive" style="--d:240ms">${icon('lock', 'line')}<span><b class="t16">${S.accounts_privacy_title}</b><span class="t14">${S.accounts_privacy_body}</span></span></div></div><span class="ghost">${S.onboarding_skip}</span><span class="handle"></span>`;
    const v = { rise: 1, swell: 0, phase: 0, level: .35 }, path = phone.querySelector('path');
    const to = motion(v, () => path.setAttribute('d', waterPath(384, 853, .12 + v.level, v, { rest: 4, swell: 6, length: 240 })), calm);
    to('level', .35, 0);
    seen(phone, () => { to('level', 0, 900); surge(to, v, calm); root.classList.add('seen'); });
  },
};

const fit = new ResizeObserver(entries => entries.forEach(({ target, contentRect }) => target.firstElementChild.style.setProperty('--k', contentRect.width * 1080 / 1180 / 384)));
document.documentElement.classList.add('js');
document.querySelectorAll('[data-demo]').forEach(root => {
  const phone = root.querySelector('.phone');
  if (phone) { phone.innerHTML = '<div class="screen"></div>'; fit.observe(phone); }
  demos[root.dataset.demo](root);
});
if (!calm) document.querySelectorAll('.reveal').forEach(el => {
  el.classList.add('wait');
  seen(el, () => el.classList.remove('wait'));
});
