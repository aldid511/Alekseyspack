// Batch version of vshot.js: node vsheet.js '[["verify.html?...","out/a.png"], ...]'
const { chromium } = require('playwright');
(async () => {
  const jobs = JSON.parse(process.argv[2]);
  const b = await chromium.launch({ args: ['--use-gl=angle', '--use-angle=swiftshader', '--enable-unsafe-swiftshader'] });
  for (const [url, out] of jobs) {
    const p = await b.newPage({ viewport: { width: 700, height: 700 } });
    p.on('pageerror', e => console.log('ERR', out, e.message)); p.on('console', m => { if (m.text().includes('missing')) console.log(out, m.text()); });
    await p.goto('http://localhost:8765/' + url); await p.waitForFunction('window.DONE', null, { timeout: 30000 });
    await p.screenshot({ path: out }); await p.close();
  }
  await b.close();
})();
