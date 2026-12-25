const { chromium } = require('playwright'); const fs = require('fs');
(async () => {
  const [mob, outdir] = process.argv.slice(2);
  const b = await chromium.launch(); const p = await b.newPage();
  p.on('pageerror', e => console.log('ERR', e.message));
  await p.goto('http://localhost:8765/export.html?mob=' + mob);
  await p.waitForFunction('window.OUT', null, { timeout: 20000 });
  const o = await p.evaluate(() => window.OUT);
  fs.writeFileSync(`${outdir}/${mob}.geo.json`, o.geo);
  fs.writeFileSync(`${outdir}/${mob}.png`, Buffer.from(o.tex.split(',')[1], 'base64'));
  // GeckoLib can't load an empty glow texture (the model turns black), so regular infected get none
  if (!mob.startsWith('regular_')) fs.writeFileSync(`${outdir}/${mob}_glowmask.png`, Buffer.from(o.glow.split(',')[1], 'base64'));
  console.log(JSON.stringify(o.stats)); await b.close();
})();
