// Takes phone-size screenshots of the web app in each theme (used only for checking the look).
const puppeteer = require('puppeteer-core');
const path = require('path');
(async () => {
  const b = await puppeteer.launch({ executablePath: process.env.CHROME, args: ['--no-sandbox'] });
  const url = 'file://' + path.resolve('www/index.html');
  for (const lang of ['ar']) for (const th of ['ramadan', 'light']) for (const scheme of th === 'auto' ? ['light', 'dark'] : ['light']) {
    const p = await b.newPage();
    await p.setViewport({ width: 400, height: 860, deviceScaleFactor: 2 });
    await p.emulateMediaFeatures([{ name: 'prefers-color-scheme', value: scheme }, { name: 'prefers-reduced-motion', value: 'reduce' }]);
    await p.goto(url);
    const click = s => p.evaluate(s => { const e = document.querySelector(s); if (e) e.click(); }, s);
    await click('[data-a="lang"][data-v="ar"]'); await click('[data-a="onb1"]'); await click('[data-a="onb2"]');
    await p.evaluate(() => { const t = [...document.querySelectorAll('[data-a="tick"]')]; t.slice(0, 4).forEach(e => e.click()); });
    await click('[data-tab="more"]');
    await click(`[data-a="theme"][data-v="${th}"]`);
    await new Promise(r => setTimeout(r, 300));
    await p.screenshot({ path: `shots/${th}-${scheme}-settings.png` });
    await click('[data-tab="today"]');
    await p.evaluate(() => { document.getElementById('toast') && (document.getElementById('toast').style.display = 'none'); window.scrollTo(0, 0); });
    await new Promise(r => setTimeout(r, 900));
    await p.screenshot({ path: `shots/${th}-${scheme}-today.png` });
    await p.close();
  }
  await b.close();
})();
