// Takes phone-size screenshots of the web app in each theme (used only for checking the look).
const puppeteer = require('puppeteer-core');
const path = require('path');
(async () => {
  const b = await puppeteer.launch({ executablePath: process.env.CHROME, args: ['--no-sandbox'] });
  const url = 'file://' + path.resolve('www/index.html');
  const cfgs = [['auto', 'light', 'green', 0], ['dark', 'dark', 'green', 0], ['light', 'light', 'blue', 0], ['ramadan', 'light', 'green', 0]];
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
    if (th === 'auto' || th === 'dark') {
      // fake 10 weeks of history so the chart has something to show
      await p.evaluate(() => { const S = JSON.parse(localStorage.getItem('hadafi-v1')); const pad = n => String(n).padStart(2, '0'); const T = new Date();
        S.goals.forEach(g => { g.c = '2026-09-20'; }); S.areas = [{ k: 'uw', n: 'العمل', ic: 'work', c: 'teal' }]; S.goals.push({ id: 'gw', a: 'uw', n: 'اجتماع الفريق', f: 'w', t: 2, c: '2026-09-20' });
        for (let i = 1; i < 75; i++) { const d = new Date(T.getFullYear(), T.getMonth(), T.getDate() - i), k = `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`; const x = S.log[k] || {};
          S.goals.forEach((g, j) => { if ((g.f === 'd' || g.f === 'w') && Math.sin(i * 1.7 + j * 2.3) + i / 60 < .9) x[g.id] = 1; }); S.log[k] = x; }
        localStorage.setItem('hadafi-v1', JSON.stringify(S)); });
      await p.reload(); await new Promise(r => setTimeout(r, 300));
      await click('[data-tab="goals"]'); await new Promise(r => setTimeout(r, 300));
      await p.screenshot({ path: `shots/${th}-${scheme}-${acc}-${am}-goals.png` });
      await p.evaluate(() => { const b = [...document.querySelectorAll('[data-a="area"]')].pop(); b && b.scrollIntoView(); window.scrollBy(0, -300); });
      await p.screenshot({ path: `shots/${th}-${scheme}-${acc}-${am}-goals2.png` });
      await click('[data-a="area"][data-ar="uw"]'); await new Promise(r => setTimeout(r, 300));
      await p.screenshot({ path: `shots/${th}-${scheme}-${acc}-${am}-area.png` });
      await click('[data-a="shx"]');
      await click('[data-tab="year"]'); await new Promise(r => setTimeout(r, 300));
      await p.evaluate(() => { const c = document.querySelector('.trend'); c && c.scrollIntoView(); window.scrollBy(0, -200); });
      await p.screenshot({ path: `shots/${th}-${scheme}-${acc}-${am}-year.png` });
    }
    await p.close();
  }
  await b.close();
})();
