import { spawn } from 'node:child_process';
import { mkdtemp, writeFile, rm, access } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import { join } from 'node:path';

const candidates = [
  process.env.CHROME_PATH,
  'C:/Program Files/Google/Chrome/Application/chrome.exe',
  'C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe'
].filter(Boolean);
let chrome;
for (const path of candidates) {
  try { await access(path); chrome = path; break; } catch {}
}
if (!chrome) throw new Error('Set CHROME_PATH to a Chrome or Edge executable.');
const profile = await mkdtemp(join(tmpdir(), 'daylens-browser-'));
const output = await mkdtemp(join(tmpdir(), 'daylens-screenshots-'));
const server = spawn(process.execPath, ['server.mjs'], {
  cwd: new URL('.', import.meta.url), env: { ...process.env, PORT: '5174' }, windowsHide: true
});
const browser = spawn(chrome, [
  '--headless=new', '--disable-gpu', '--no-first-run', '--no-default-browser-check',
  '--remote-debugging-port=0', `--user-data-dir=${profile}`, 'about:blank'
], { windowsHide: true });
let socket;
const delay = ms => new Promise(r => setTimeout(r, ms));
try {
  const endpoint = await new Promise((resolve, reject) => {
    let log = '';
    const timer = setTimeout(() => reject(new Error('Browser startup timed out')), 30000);
    browser.stderr.on('data', chunk => {
      log += chunk;
      const match = log.match(/DevTools listening on (ws:\/\/[^\s]+)/);
      if (match) { clearTimeout(timer); resolve(match[1]); }
    });
    browser.on('error', reject);
  });
  const origin = new URL(endpoint).origin.replace('ws:', 'http:');
  const targets = await (await fetch(origin + '/json/list')).json();
  socket = new WebSocket(targets.find(t => t.type === 'page').webSocketDebuggerUrl);
  await new Promise((resolve, reject) => { socket.onopen = resolve; socket.onerror = reject; });
  let id = 0;
  const pending = new Map();
  socket.onmessage = event => {
    const data = JSON.parse(event.data);
    if (!data.id || !pending.has(data.id)) return;
    const { resolve, reject } = pending.get(data.id);
    pending.delete(data.id);
    if (data.error) reject(new Error(data.error.message)); else resolve(data.result);
  };
  function call(method, params = {}) {
    return new Promise((resolve, reject) => {
      const key = ++id;
      pending.set(key, { resolve, reject });
      socket.send(JSON.stringify({ id: key, method, params }));
    });
  }
  async function evaluate(expression) {
    const result = await call('Runtime.evaluate', { expression, awaitPromise: true, returnByValue: true });
    if (result.exceptionDetails) throw new Error(result.exceptionDetails.text);
    return result.result.value;
  }
  await call('Page.enable');
  for (const [name, width, height] of [['desktop', 1440, 900], ['tablet', 900, 1100], ['narrow-desktop', 851, 1024], ['small-tablet', 768, 1024], ['mobile', 375, 812], ['small-mobile', 320, 720]]) {
    await call('Emulation.setDeviceMetricsOverride', { width, height, deviceScaleFactor: 1, mobile: false });
    await call('Page.navigate', { url: 'http://127.0.0.1:5174/' });
    for (let i = 0; i < 100; i++) {
      if (await evaluate("document.readyState === 'complete' && location.port === '5174'")) break;
      await delay(100);
    }
    const checks = await evaluate(`(async () => {
      await Promise.all([...document.images].map(img => { img.loading = 'eager'; return img.decode().catch(() => {}); }));
      return {
        width: document.documentElement.clientWidth, scrollWidth: document.documentElement.scrollWidth,
        brokenImages: [...document.images].filter(i => !i.naturalWidth).map(i => i.src),
        missingAnchors: [...document.querySelectorAll('a[href^="#"]')].filter(a => !document.getElementById(a.hash.slice(1))).map(a => a.hash),
        headings: document.querySelectorAll('h1').length,
        clippedCopy: [...document.querySelectorAll('.feature')].filter(section => {
          const box = section.getBoundingClientRect();
          const copy = section.querySelector('.feature-copy').getBoundingClientRect();
          return copy.top < box.top - 1 || copy.bottom > box.bottom + 1;
        }).map(section => section.className)
      };
    })()`);
    if (checks.width !== checks.scrollWidth || checks.brokenImages.length || checks.missingAnchors.length || checks.clippedCopy.length || checks.headings !== 1)
      throw new Error(name + ': ' + JSON.stringify(checks));
    const metrics = await call('Page.getLayoutMetrics');
    const shot = await call('Page.captureScreenshot', {
      format: 'png', captureBeyondViewport: true,
      clip: { x: 0, y: 0, width, height: Math.ceil(metrics.cssContentSize.height), scale: 1 }
    });
    await writeFile(join(output, name + '.png'), Buffer.from(shot.data, 'base64'));
    if (width <= 850) {
      const menu = await evaluate(`(() => {
        const b = document.querySelector('.menu-toggle'); b.click();
        const open = b.getAttribute('aria-expanded') === 'true';
        document.querySelector('.site-nav a[href="#analytics"]').click();
        return { open, closed: b.getAttribute('aria-expanded') === 'false', hash: location.hash };
      })()`);
      if (!menu.open || !menu.closed || menu.hash !== '#analytics') throw new Error('Mobile navigation failed');
    } else {
      const hash = await evaluate(`(() => { document.querySelector('.site-nav a[href="#privacy"]').click(); return location.hash; })()`);
      if (hash !== '#privacy') throw new Error('Navigation failed');
    }
    console.log(name, checks);
  }
  const page = await (await fetch('http://127.0.0.1:5174/')).text();
  const releaseUrl = 'https://github.com/lakshaykamat/daylens/releases/latest/download/daylens-android.apk';
  if ((page.match(/https:\/\/github\.com\/lakshaykamat\/daylens\/releases\/latest\/download\/daylens-android\.apk/g) ?? []).length !== 3)
    throw new Error('Release download links are missing');
  const apk = await fetch(releaseUrl, { method: 'HEAD' });
  if (!apk.ok) throw new Error('Release APK returned ' + apk.status);
  const github = await fetch('https://github.com/lakshaykamat/daylens', { method: 'HEAD' });
  if (!github.ok) throw new Error('GitHub link returned ' + github.status);
  console.log('Download and GitHub links passed. Screenshots:', output);
} finally {
  socket?.close();
  browser.kill();
  server.kill();
  await delay(500);
  await rm(profile, { recursive: true, force: true }).catch(() => {});
}
