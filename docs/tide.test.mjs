import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import test from 'node:test';
import strings from './strings.js';
import { critical, duration, pace, waterPath } from './tide.js';

const read = path => readFileSync(new URL(`../${path}`, import.meta.url), 'utf8');
const xml = path => Object.fromEntries([...read(path).matchAll(/<string name="(\w+)">([^]*?)<\/string>/g)]
  .map(([, name, text]) => [name, text.replaceAll("\\'", "'").replaceAll('\\n', '\n')]));

test('strings match the app', () => {
  for (const [lang, folder] of [['en', 'values-en'], ['pt', 'values']]) {
    const app = { ...xml(`wear/src/main/res/${folder}/strings.xml`), ...xml(`app/src/main/res/${folder}/strings.xml`) };
    for (const [key, text] of Object.entries(strings[lang])) if (!key.startsWith('site_')) assert.equal(text, app[key], `${lang}.${key}`);
  }
});

test('palette matches the app', () => {
  const [light, dark] = read('docs/site.css').match(/--bg:[^}]*/g);
  const names = { bg: 'bg', cream: 'surface_cream', warm: 'surface_warm', ink: 'ink', ink2: 'ink2', muted: 'muted_ink', line: 'paper_line', border: 'control_border', accent: 'accent', 'accent-active': 'accent_active', danger: 'danger_ink' };
  for (const [css, folder] of [[light, 'values'], [dark, 'values-night']]) {
    const colors = read(`app/src/main/res/${folder}/colors.xml`);
    for (const [name, id] of Object.entries(names))
      assert.equal(css.match(new RegExp(`--${name}:(#\\w+)`))[1], colors.match(new RegExp(`name="${id}">(#\\w+)`))[1], `${folder}.${name}`);
  }
});

test('pace and critical window follow UsagePresentation.kt', () => {
  const win = (percent, extra) => ({ start: 0, reset: 18000, percent, ...extra });
  assert.deepEqual(pace(win(72), 10080), { kind: 'runsOut', at: 14000 });
  assert.equal(pace(win(50), 10080).kind, 'lasts');
  assert.equal(pace(win(5), 1000).kind, 'unknown');
  assert.equal(pace(win(100), 15000).kind, 'exhausted');
  const accounts = [{ name: 'a', windows: [win(72), win(80, { reset: 604800, start: -400000 })] }, { name: 'b', windows: [win(99, { reset: 5000, start: -13000 })] }];
  assert.equal(critical(accounts, 10080).win.percent, 72);
  assert.equal(duration(4020), '1h 07min');
});

test('water is empty at 0, full at 1 and a wave between', () => {
  const at = level => waterPath(162, 80, level, { rise: 1, swell: 0, phase: 0 }, { least: 4, rest: 1.5, swell: 2.5, length: 20 });
  assert.equal(at(0), 'M0 0Z');
  assert.equal(at(1), 'M0 0H162V80H0Z');
  assert.match(at(.5), /^M-20 40q5 -3 10 0q5 3 10 0.*V80H-20Z$/);
});
