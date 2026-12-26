// Renders each tools/render/*.svg to a 1024px PNG in shots/ (used only for checking designs).
const puppeteer = require('puppeteer-core');
const fs = require('fs'), path = require('path');
(async () => {
  const b = await puppeteer.launch({ executablePath: process.env.CHROME, args: ['--no-sandbox'] });
  const dir = 'tools/render';
  for (const f of fs.readdirSync(dir).filter(f => f.endsWith('.svg'))) {
    const p = await b.newPage();
    await p.setViewport({ width: 512, height: 512, deviceScaleFactor: 2 });
    const svg = fs.readFileSync(path.join(dir, f), 'utf8');
    await p.setContent(`<html><body style="margin:0;background:transparent">${svg.replace('<svg ', '<svg width="512" height="512" ')}</body></html>`);
    await p.screenshot({ path: `shots/render-${f.replace('.svg', '.png')}`, omitBackground: true, clip: { x: 0, y: 0, width: 512, height: 512 } });
    await p.close();
  }
  await b.close();
})();
