// Bakes the boss dialogue art (/scene) into the mod: smoke, box and vignette. Portraits: faces.py.
// node tools/scene-art/gen.js [name,name]   (needs playwright)
const { chromium } = require('playwright');
const fs = require('fs'), path = require('path');
const SRC = path.join(__dirname, 'src');
const OUT = path.join(__dirname, '../../custom-mods/alekseyshordes/src/main/resources/assets/alekseyshordes/textures/gui/scene');
const only = process.argv[2] ? process.argv[2].split(',') : null;
const want = n => !only || only.includes(n);
const save = (name, url) => {
  fs.writeFileSync(path.join(OUT, name + '.png'), Buffer.from(url.split(',')[1], 'base64'));
  fs.writeFileSync(path.join(OUT, name + '.png.mcmeta'), '{"texture":{"blur":true,"clamp":true}}\n');
  console.log(name);
};
const uri = f => 'data:image/png;base64,' + fs.readFileSync(path.join(SRC, f)).toString('base64');

// smoke: keep only the shape (white), the game tints it
async function smoke([url, flip]) {
  const img = new Image(); img.src = url; await img.decode();
  const c = document.createElement('canvas'); c.width = 600; c.height = 480; const g = c.getContext('2d');
  if (flip) { g.translate(600, 0); g.scale(-1, 1); }
  g.drawImage(img, 0, 0, 600, 480); g.setTransform(1, 0, 0, 1, 0, 0);
  g.globalCompositeOperation = 'source-in'; g.fillStyle = '#fff'; g.fillRect(0, 0, 600, 480);
  return c.toDataURL();
}
function vignette() {
  const c = document.createElement('canvas'); c.width = 480; c.height = 270; const g = c.getContext('2d');
  g.translate(240, 121.5); g.scale(240 * Math.SQRT2, 148.5 * Math.SQRT2);
  const r = g.createRadialGradient(0, 0, 0, 0, 0, 1);
  r.addColorStop(.52, 'rgba(255,255,255,0)'); r.addColorStop(1, 'rgba(255,255,255,1)');
  g.fillStyle = r; g.fillRect(-2, -2, 4, 4);
  return c.toDataURL();
}
// the hand-drawn box with its glow and cracks: 1120x232 with 60 px around it
function box(red) {
  const G = '#59e02b', R = '#ff2a17', main = red ? R : G, alt = red ? G : R, bx = 60, by = 60, bw = 1120, bh = 232;
  const rnd = (s => () => (s = (s * 16807) % 2147483647) / 2147483647)(77);
  const pt = e => { let a = []; const j = () => (rnd() - .5) * 7; const X0 = bx + e, X1 = bx + bw - e, Y0 = by + e, Y1 = by + bh - e, c = 20;
    for (let x = X0 + c; x < X1 - c; x += 38) a.push([x, Y0 + j()]); a.push([X1 - c * .4, Y0 + c * .4]);
    for (let y = Y0 + c; y < Y1 - c; y += 34) a.push([X1 + j(), y]); a.push([X1 - c * .4, Y1 - c * .4]);
    for (let x = X1 - c; x > X0 + c; x -= 38) a.push([x, Y1 + j()]); a.push([X0 + c * .4, Y1 - c * .4]);
    for (let y = Y1 - c; y > Y0 + c; y -= 34) a.push([X0 + j(), y]); a.push([X0 + c * .4, Y0 + c * .4]);
    return a.map(p => p.map(v => v.toFixed(1)).join()).join(' '); };
  const pp = pt(4); let cr = '';
  for (let i = 0; i < 5; i++) { let x = bx + bw - (60 + i * 150 * rnd()), y = i % 2 ? by + 4 : by + bh - 4, d = i % 2 ? 1 : -1, s = `M${x},${y}`;
    for (let n = 0; n < 4; n++) { x += (rnd() - .6) * 34; y += d * rnd() * 17; s += `L${x},${y}`; } cr += `<path d="${s}" stroke="${i % 2 ? alt : main}" stroke-width="3" fill="none"/>`; }
  return `<svg xmlns="http://www.w3.org/2000/svg" width="1240" height="352"><defs><filter id="gl" x="-30%" y="-60%" width="160%" height="220%"><feGaussianBlur stdDeviation="15"/></filter><linearGradient id="bg" x2="0" y2="1"><stop stop-color="${red ? '#1c0705' : '#0a1509'}"/><stop offset="1" stop-color="#060706"/></linearGradient></defs>
<polygon points="${pp}" fill="none" stroke="${main}" stroke-width="18" filter="url(#gl)" opacity=".8"/><polygon points="${pp}" fill="url(#bg)" fill-opacity=".95" stroke="#0b0c0a" stroke-width="15" stroke-linejoin="round"/><polygon points="${pp}" fill="none" stroke="#e9e1c8" stroke-width="6" stroke-linejoin="round"/>${cr}</svg>`;
}
async function raster(svg) {
  const img = new Image(); img.src = 'data:image/svg+xml;charset=utf8,' + encodeURIComponent(svg); await img.decode();
  const c = document.createElement('canvas'); c.width = img.width; c.height = img.height; c.getContext('2d').drawImage(img, 0, 0);
  return c.toDataURL();
}

(async () => {
  fs.mkdirSync(OUT, { recursive: true });
  const b = await chromium.launch();
  const page = await b.newPage();
  if (want('smoke')) for (const [n, f, flip] of [['smoke0', 'smoke0.png'], ['smoke1', 'smoke1.png'], ['smoke2', 'smoke2.png'], ['smoke3', 'smoke1.png', 1]]) save(n, await page.evaluate(smoke, [uri(f), flip]));
  if (want('vignette')) save('vignette', await page.evaluate(vignette));
  if (want('box')) for (const [n, red] of [['box_green', 0], ['box_red', 1]]) save(n, await page.evaluate(raster, box(red)));
  await b.close();
})();
