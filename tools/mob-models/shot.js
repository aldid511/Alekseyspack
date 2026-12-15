const { chromium } = require('playwright');
(async () => {
  const jobs = JSON.parse(process.argv[2]);
  const b = await chromium.launch({ args: ['--use-gl=angle','--use-angle=swiftshader','--enable-unsafe-swiftshader'] });
  for (const [qs, out, w, h] of jobs) {
    const p = await b.newPage({ viewport: { width: w, height: h } });
    const errs = []; p.on('console', m => { if (m.type()==='error') errs.push(m.text()); }); p.on('pageerror', e => errs.push(e.message));
    await p.goto('http://localhost:8765/render.html?' + qs + `&w=${w}&h=${h}`);
    await p.waitForFunction('window.DONE', null, { timeout: 30000 }).catch(()=>{});
    if (errs.length) console.log(out, errs.join('\n'));
    await p.screenshot({ path: out }); await p.close();
  }
  await b.close();
})();
