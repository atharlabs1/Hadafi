// Takes phone-size screenshots of the web app in each theme (used only for checking the look).
const puppeteer = require('puppeteer-core');
const path = require('path');
(async () => {
  const b = await puppeteer.launch({ executablePath: process.env.CHROME, args: ['--no-sandbox'] });
  const url = 'file://' + path.resolve('www/index.html');
  const cfgs = [['auto', 'light', 'blue', 0], ['dark', 'dark', 'purple', 1], ['light', 'light', 'teal', 0], ['ramadan', 'light', 'rose', 0], ['auto', 'dark', 'green', 1]];
  for (const [th, scheme, acc, am] of cfgs) {
    const p = await b.newPage();
    await p.setViewport({ width: 400, height: 860, deviceScaleFactor: 2 });
    await p.emulateMediaFeatures([{ name: 'prefers-color-scheme', value: scheme }, { name: 'prefers-reduced-motion', value: 'reduce' }]);
    await p.goto(url);
    const click = s => p.evaluate(s => { const e = document.querySelector(s); if (e) e.click(); }, s);
    await click('[data-a="lang"][data-v="ar"]'); await click('[data-a="onb1"]'); await click('[data-a="onb2"]');
    await p.evaluate(() => { const t = [...document.querySelectorAll('[data-a="tick"]')]; t.slice(0, 4).forEach(e => e.click()); });
    await click('[data-tab="more"]');
    await click(`[data-a="theme"][data-v="${th}"]`);
    await click(`[data-a="acc"][data-v="${acc}"]`);
    if (am) await p.evaluate(() => { const i = document.querySelector('[data-a="amoled"]'); if (i) { i.checked = true; i.dispatchEvent(new Event('change', { bubbles: true })); } });
    await new Promise(r => setTimeout(r, 300));
    await p.screenshot({ path: `shots/${th}-${scheme}-${acc}-${am}-settings.png` });
    await click('[data-tab="today"]');
    await p.evaluate(() => { document.getElementById('toast') && (document.getElementById('toast').style.display = 'none'); window.scrollTo(0, 0); });
    await new Promise(r => setTimeout(r, 900));
    await p.screenshot({ path: `shots/${th}-${scheme}-${acc}-${am}-today.png` });
    await p.close();
  }
  await b.close();
})();
