const { chromium } = require('playwright');
(async () => { const [url, out] = process.argv.slice(2); const b = await chromium.launch({ args: ['--use-gl=angle','--use-angle=swiftshader','--enable-unsafe-swiftshader'] });
const p = await b.newPage({ viewport: { width: 700, height: 700 } }); p.on('pageerror', e => console.log('ERR', e.message));
await p.goto('http://localhost:8765/' + url); await p.waitForFunction('window.DONE', null, { timeout: 30000 }); await p.screenshot({ path: out }); await b.close(); })();
