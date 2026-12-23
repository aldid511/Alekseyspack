// node shoot.js <dir with pos,uv,col,nor,atlas,shots.json>: writes one PNG per shot.
const http = require('http'), fs = require('fs'), path = require('path');
const { chromium } = require('playwright');
const dir = process.argv[2], npm = process.env.MC_NPM || '/tmp/mc';
const srv = http.createServer((q, s) => {
  const f = q.url === '/' ? path.join(__dirname, 'scene.html') : q.url === '/three.module.js' ? npm + '/node_modules/three/build/three.module.js' : q.url.startsWith('/data/') ? path.join(dir, path.basename(q.url)) : null;
  if (!f || !fs.existsSync(f)) { s.writeHead(404); return s.end(); }
  s.writeHead(200, { 'content-type': f.endsWith('.html') ? 'text/html' : f.endsWith('.js') ? 'text/javascript' : f.endsWith('atlas') ? 'image/png' : 'application/octet-stream' });
  fs.createReadStream(f).pipe(s);
}).listen(0, async () => {
  const b = await chromium.launch({ args: ['--use-gl=angle', '--use-angle=swiftshader', '--enable-unsafe-swiftshader', '--ignore-gpu-blocklist'] });
  const p = await b.newPage();
  p.on('pageerror', e => console.error(String(e)));
  await p.goto(`http://127.0.0.1:${srv.address().port}/`);
  await p.waitForFunction(() => window.setup);
  await p.evaluate(() => setup());
  for (const o of JSON.parse(fs.readFileSync(dir + '/shots.json'))) {
    const d = await p.evaluate(o => shot(o), o);
    fs.writeFileSync(o.out, Buffer.from(d.split(',')[1], 'base64'));
  }
  await b.close(); srv.close();
});
