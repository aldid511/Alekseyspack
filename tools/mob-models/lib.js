import * as THREE from './node_modules/three/build/three.module.js';
export { THREE };

// ---------- seeded rng ----------
export function rng(seed) {
  let a = seed >>> 0;
  return () => { a |= 0; a = a + 0x6D2B79F5 | 0; let t = Math.imul(a ^ a >>> 15, 1 | a); t = t + Math.imul(t ^ t >>> 7, 61 | t) ^ t; return ((t ^ t >>> 14) >>> 0) / 4294967296; };
}
let SEED = 1;

// ---------- pixel painter ----------
// paint(face, W, H, P) ; face in right,left,top,bottom,front,back
const FACES = ['right', 'left', 'top', 'bottom', 'front', 'back'];
// slice = { h: full height, y0: first row, seed }: paint the box as if it were the full-height box
// (same random decisions) and keep only rows y0..y0+h. Used to split limbs into two bones.
// opts.tex = [w, h, d]: texture size of the box in pixels when it should differ from its size (finer faces).
function makeFaceMats(w, h, d, paint, seed, slice) {
  const mats = [];
  FACES.forEach((f, i) => {
    let W, H;
    const side = !(f === 'top' || f === 'bottom');
    if (f === 'right' || f === 'left') { W = d; H = h; }
    else if (f === 'top' || f === 'bottom') { W = w; H = d; }
    else { W = w; H = h; }
    W = Math.max(1, Math.round(W)); H = Math.max(1, Math.round(H));
    if (slice) seed = slice.seed;
    const outH = H, y0 = slice && side ? slice.y0 : 0;
    if (slice && side) H = slice.h;
    let c = document.createElement('canvas'); c.width = W; c.height = H;
    let g = document.createElement('canvas'); g.width = W; g.height = H;
    const cx = c.getContext('2d'), gx = g.getContext('2d');
    gx.fillStyle = '#000'; gx.fillRect(0, 0, W, H);
    const r = rng(seed * 31 + i * 7 + 3);
    let anyGlow = false;
    const P = {
      W, H, r, face: f,
      set(x, y, col) { if (x < 0 || y < 0 || x >= W || y >= H) return; cx.fillStyle = col; cx.fillRect(x | 0, y | 0, 1, 1); },
      glow(x, y, col) { if (x < 0 || y < 0 || x >= W || y >= H) return; anyGlow = true; cx.fillStyle = col; cx.fillRect(x | 0, y | 0, 1, 1); gx.fillStyle = col; gx.fillRect(x | 0, y | 0, 1, 1); },
      rect(x, y, w, h, col) { for (let i = 0; i < w; i++) for (let j = 0; j < h; j++) P.set(x + i, y + j, col); },
      grect(x, y, w, h, col) { for (let i = 0; i < w; i++) for (let j = 0; j < h; j++) P.glow(x + i, y + j, col); },
      noise(pal, x = 0, y = 0, w = W, h = H) { for (let i = 0; i < w; i++) for (let j = 0; j < h; j++) P.set(x + i, y + j, pal[(r() * pal.length) | 0]); },
      pick(pal) { return pal[(r() * pal.length) | 0]; },
    };
    paint(f, W, H, P);
    if (slice && side) { // crop to this segment's rows
      for (const k of ['c', 'g']) {
        const src = k === 'c' ? c : g, dst = document.createElement('canvas'); dst.width = W; dst.height = outH;
        dst.getContext('2d').drawImage(src, 0, y0, W, outH, 0, 0, W, outH);
        if (k === 'c') c = dst; else g = dst;
      }
      if (anyGlow) { const d2 = g.getContext('2d').getImageData(0, 0, W, outH).data; let lit = false; for (let q = 0; q < d2.length; q += 4) if (d2[q] + d2[q + 1] + d2[q + 2] > 30) { lit = true; break; } anyGlow = lit; }
    }
    const t = new THREE.CanvasTexture(c); t.magFilter = THREE.NearestFilter; t.minFilter = THREE.NearestFilter; t.colorSpace = THREE.SRGBColorSpace;
    const m = new THREE.MeshLambertMaterial({ map: t, alphaTest: 0.5 });
    if (anyGlow) { const gt = new THREE.CanvasTexture(g); gt.magFilter = THREE.NearestFilter; gt.minFilter = THREE.NearestFilter; gt.colorSpace = THREE.SRGBColorSpace; m.emissiveMap = gt; m.emissive = new THREE.Color(1, 1, 1); m.emissiveIntensity = 1.4; }
    m.userData = { face: f, canvas: c, glow: anyGlow ? g : null };
    mats.push(m);
  });
  return mats;
}

// box: size [w,h,d], offset (min corner relative to parent pivot) [x,y,z], paint
export function box(parent, s, o, paint, opts = {}) {
  const [w, h, d] = s;
  const geo = new THREE.BoxGeometry(w, h, d);
  const m = new THREE.Mesh(geo, makeFaceMats(...(opts.tex || s), paint, SEED++, opts.slice));
  m.position.set(o[0] + w / 2, o[1] + h / 2, o[2] + d / 2);
  if (opts.rot) m.rotation.set(...opts.rot.map(a => a * Math.PI / 180));
  m.castShadow = true; m.receiveShadow = true;
  parent.add(m);
  return m;
}
export function part(parent, pivot, rot = [0, 0, 0]) {
  const g = new THREE.Group();
  g.position.set(...pivot);
  g.rotation.set(...rot.map(a => a * Math.PI / 180));
  parent.add(g);
  return g;
}

// ---------- palettes ----------
export const PAL = {
  skin: ['#8b877b', '#948f82', '#827e72', '#9b968a', '#7a766b'],         // ashen grey
  tan: ['#9c8c6a', '#a59473', '#928262', '#ad9c7a', '#877858'],          // dried tan
  jaundice: ['#a99c5e', '#b2a566', '#9e9156', '#bbae70', '#928650'],     // sick yellow
  deepGreen: ['#45503a', '#4c5840', '#3f4a35', '#535f45', '#39432f'],    // deep rot green
  greyGreen: ['#6e7262', '#767a69', '#676b5b', '#7e8270'],
  skinPale: ['#a8a396', '#b1ac9f', '#9e998c', '#bab5a8', '#948f83'],
  skinDark: ['#5e5a50', '#655f55', '#575348', '#6b665a'],
  bone: ['#d8d0b0', '#cfc5a4', '#e2dbc0', '#bdb393'],
  blight: ['#5a1a12', '#6a2016', '#4a150f', '#7a2a18'],
  blightGlow: ['#e8641e', '#f08a2a', '#d84a14'],
  rust: ['#6b3b22', '#7c4628', '#5d321d', '#8a512d', '#4e2b19'],
  steel: ['#5a5f66', '#62686f', '#535860', '#6c7279', '#4a4f56'],
  cloth: ['#4a4d52', '#53565b', '#45484c', '#4e5156'],
  denim: ['#2f3d55', '#34435c', '#2b384e', '#3a4963'],
  khaki: ['#5b5638', '#635d3e', '#544f33', '#6a6443'],
  olive: ['#3d4a2c', '#435031', '#384428', '#4a5736'],
  hood: ['#2a2b2e', '#303134', '#26272a', '#35363a'],
  orange: ['#c8641e', '#d06c22', '#bb5c1b'],
  acidGlow: ['#b8ff3a', '#9cf02a', '#d0ff60'],
  leather: ['#3b2a1e', '#43301f', '#35261a'],
  red: ['#6e1414', '#7a1818', '#621111'],
  gold: ['#b08a2e', '#c29a36', '#9c7a26'],
};

// ---------- common painters ----------
export function blightSpots(P, n, big = false) {
  for (let i = 0; i < n; i++) {
    const x = (P.r() * P.W) | 0, y = (P.r() * P.H) | 0;
    P.set(x, y, P.pick(PAL.blight)); P.set(x + 1, y, P.pick(PAL.blight)); P.set(x, y + 1, P.pick(PAL.blight));
    P.glow(x, y, P.pick(PAL.blightGlow));
    if (big) { P.set(x - 1, y, P.pick(PAL.blight)); P.set(x, y - 1, P.pick(PAL.blight)); P.glow(x + 1, y + 1, P.pick(PAL.blightGlow)); }
  }
}
export function veins(P, n) {
  for (let i = 0; i < n; i++) {
    let x = (P.r() * P.W) | 0, y = (P.r() * P.H) | 0;
    for (let k = 0; k < 4; k++) { P.set(x, y, P.pick(PAL.blight)); x += P.r() < .5 ? 1 : 0; y += 1; }
  }
}
export const skin = (pal = PAL.skin, blight = 0.3) => (f, W, H, P) => {
  P.noise(pal);
  for (let i = 0; i < W * H / 6; i++) P.set(P.r() * W, P.r() * H, P.pick(dark(pal)));
  if (P.r() < blight) blightSpots(P, 1);
  if (P.r() < 0.5) veins(P, 1);
};
export const flat = (pal) => (f, W, H, P) => P.noise(pal);
export const metal = (pal = PAL.rust, rivets = true) => (f, W, H, P) => {
  P.noise(pal);
  if (rivets && W > 3 && H > 3) { P.set(1, 1, '#2a2a2a'); P.set(W - 2, 1, '#2a2a2a'); P.set(1, H - 2, '#2a2a2a'); P.set(W - 2, H - 2, '#2a2a2a'); }
  for (let i = 0; i < W * H / 8; i++) P.set(P.r() * W, P.r() * H, P.pick(PAL.rust));
};

// ---------- color helpers ----------
export function shade(hex, k) { const n = parseInt(hex.slice(1), 16); let r = n >> 16, g = (n >> 8) & 255, b = n & 255; r = Math.max(0, Math.min(255, r * k)) | 0; g = Math.max(0, Math.min(255, g * k)) | 0; b = Math.max(0, Math.min(255, b * k)) | 0; return '#' + ((1 << 24) | (r << 16) | (g << 8) | b).toString(16).slice(1); }
export const dark = (pal, k = 0.72) => pal.map(c => shade(c, k));

// head painter: serious, sunken, angry face
// o: pal, eye (glow color), hair, scalp (bald patch), torn ('L'|'R'), noJaw, blight, eyeY
export const head = (o = {}) => (f, W, H, P) => {
  const pal = o.pal || PAL.skin, dk = dark(pal, 0.7), dd = dark(pal, 0.45);
  P.noise(pal);
  for (let i = 0; i < W * H / 6; i++) P.set(P.r() * W, P.r() * H, P.pick(dk));
  // hair: thin, patchy
  if (o.hair && f !== 'bottom') {
    const rows = f === 'top' ? H : f === 'front' ? 1 : 3;
    for (let x = 0; x < W; x++) for (let y = 0; y < rows; y++) if (P.r() < 0.7) P.set(x, y, P.pick(o.hair));
  }
  if (f === 'front') {
    const cx = Math.floor(W / 2), ey = o.eyeY ?? Math.round(H * 0.4);
    const eye = o.eye || '#ff3a12';
    // brow shadow, V-shaped (angry), heavier toward center
    for (let x = 0; x < W; x++) P.set(x, ey - 2, P.pick(dk));
    P.set(cx - 2, ey - 1, dd); P.set(cx + 1, ey - 1, dd); P.set(cx - 1, ey - 1, P.pick(dk)); P.set(cx, ey - 1, P.pick(dk));
    // sunken sockets
    P.rect(cx - 3, ey, 2, 1, '#0d0c0a'); P.rect(cx + 1, ey, 2, 1, '#0d0c0a');
    P.set(cx - 3, ey - 1, dd); P.set(cx + 2, ey - 1, dd);
    P.set(cx - 3, ey + 1, dd); P.set(cx - 2, ey + 1, P.pick(dk)); P.set(cx + 1, ey + 1, P.pick(dk)); P.set(cx + 2, ey + 1, dd);
    // pinpoint pupils (inner side = glare)
    P.glow(cx - 2, ey, eye); if (!o.oneEye) P.glow(cx + 1, ey, eye);
    // rotted nose: dark cavity
    P.set(cx - 1, ey + 2, '#16120e'); P.set(cx, ey + 2, '#16120e'); P.set(cx - 1, ey + 1, dd);
    // cheek hollows
    P.set(cx - 4, ey + 2, dd); P.set(cx + 3, ey + 2, dd);
    // mouth: lipless, teeth exposed, dark gums
    if (!o.noJaw) {
      const my = Math.min(H - 2, ey + 3);
      for (let x = cx - 3; x <= cx + 2; x++) { P.set(x, my, x % 2 ? PAL.bone[1] : PAL.bone[3]); P.set(x, my + 1, '#120c0a'); }
      P.set(cx - 3, my, '#2a1512'); P.set(cx + 2, my + 1, PAL.bone[2]); P.set(cx - 1, my + 1, PAL.bone[0]);
    }
    // torn cheek showing teeth/jawbone
    if (o.torn) { const tx = o.torn === 'L' ? 0 : W - 2; P.rect(tx, ey + 2, 2, 3, '#2a1512'); P.set(tx, ey + 3, PAL.bone[0]); P.set(tx + 1, ey + 3, PAL.bone[2]); P.set(tx + (o.torn === 'L' ? 1 : 0), ey + 4, PAL.bone[1]); }
    // grime streaks under eyes
    P.set(cx - 2, ey + 2, P.pick(dk)); P.set(cx + 1, ey + 3, P.pick(dk));
  }
  if (o.blight && f !== 'bottom' && f !== 'front') blightSpots(P, o.blight);
  if (o.scalp && f === 'top') { const x = (P.r() * (W - 3)) | 0, y = (P.r() * (H - 3)) | 0; P.rect(x, y, 3, 2, PAL.bone[1]); P.set(x + 1, y + 1, PAL.bone[3]); P.set(x + 3, y, PAL.blight[0]); }
};
// add a brow ridge + cheekbone geometry to a head group (gives a hard, shadowed silhouette)
export function faceGeo(Hd, hs, pal, o = {}) {
  const [w, h, d] = hs; const ey = o.eyeY ?? Math.round(h * 0.4);
  const yTop = h - ey + 1; // brow sits just above eye row (canvas y=ey-1)
  box(Hd, [w, 1, 1], [-w / 2, yTop - 1, d / 2 - 0.2], (f, W, H, P) => { P.noise(dark(pal, 0.8)); }, { rot: [0, 0, 0] });
  let J = Hd;
  if (RIG) { J = part(Hd, [0, 0, -d / 2 + 1]); J.name = 'jaw'; }
  const jz = RIG ? -0.2 : -d / 2 + 0.8;
  if (!o.noJaw) box(J, [w - 2, 1.4, d - 1], [-(w - 2) / 2, -1.2, jz], (f, W, H, P) => { P.noise(dark(pal, 0.85)); if (f === 'front') for (let x = 0; x < W; x += 2) P.set(x, 0, PAL.bone[1]); });
}

// torso painter: shirt with tears showing skin + ribs
export const torso = (o = {}) => (f, W, H, P) => {
  const cl = o.cloth || PAL.cloth;
  P.noise(cl);
  // tears
  const tears = o.tears ?? 3;
  for (let i = 0; i < tears; i++) {
    const x = (P.r() * (W - 2)) | 0, y = (P.r() * (H - 3)) | 0, w = 2 + ((P.r() * 2) | 0), h = 2 + ((P.r() * 3) | 0);
    P.noise(o.skin || PAL.skin, x, y, w, h);
  }
  // ragged hem
  for (let x = 0; x < W; x++) if (P.r() < .45) P.set(x, H - 1, P.pick(o.skin || PAL.skin));
  if (f === 'front' && o.ribs) {
    const x0 = o.ribs === 'L' ? 1 : W - 4;
    P.rect(x0, 3, 3, 6, '#2a1d17');
    for (let y = 4; y < 9; y += 2) { P.set(x0, y, PAL.bone[0]); P.set(x0 + 1, y, PAL.bone[1]); P.set(x0 + 2, y, PAL.bone[2]); }
  }
  if (o.blood) for (let i = 0; i < o.blood; i++) P.set(P.r() * W, P.r() * H, P.pick(['#4a1410', '#3a100c']));
  if (o.blight && f !== 'front') blightSpots(P, o.blight, true);
};

// arm: sleeve top rows, skin, darker claw tips
export const arm = (o = {}) => (f, W, H, P) => {
  const sp = o.skin || PAL.skin; P.noise(sp);
  for (let i = 0; i < W * H / 6; i++) P.set(P.r() * W, P.r() * H, P.pick(dark(sp)));
  const sl = o.sleeve ?? 4;
  if (o.cloth && f !== 'bottom') { if (f === 'top') P.noise(o.cloth); else { P.noise(o.cloth, 0, 0, W, sl); for (let x = 0; x < W; x++) if (P.r() < .5) P.set(x, sl, P.pick(o.cloth)); } }
  if (f !== 'top') { for (let x = 0; x < W; x++) P.set(x, H - 1, P.r() < .5 ? '#2b2a22' : PAL.bone[3]); }
  if (o.bone && f === 'front') { P.rect(1, sl + 2, 2, 4, PAL.bone[0]); P.set(1, sl + 3, PAL.bone[3]); }
  if (o.blight && P.r() < 0.5) blightSpots(P, 1);
};
export const leg = (o = {}) => (f, W, H, P) => {
  const cl = o.cloth || PAL.denim;
  P.noise(cl);
  const cut = o.cut ?? H - 3;
  for (let x = 0; x < W; x++) { const c = cut + ((P.r() * 2) | 0); P.noise(o.skin || PAL.skin, x, c, 1, H - c); }
  P.rect(0, H - 2, W, 2, o.feet || '#2f2a22');
  if (o.feet) P.noise([o.feet, '#2a241c'], 0, H - 2, W, 2);
  if (o.tear) { const y = 3 + ((P.r() * 4) | 0); P.noise(o.skin || PAL.skin, 1, y, 2, 2); }
};

// ---------- rig mode (in-game models) ----------
// Sketch mode poses the mob for a still picture. Rig mode builds the animatable version: named bones,
// limbs split at elbow/knee, a jaw bone, and a neutral rest pose (o.rigArmRot / o.rigLegRot).
let RIG = false;
export function setRig(v) { RIG = !!v; }
export const isRig = () => RIG;

// ---------- humanoid builder ----------
// returns {root, legs:[], torso, head, arms:[]}
export function humanoid(scene, o) {
  const root = new THREE.Group(); root.name = 'root'; scene.add(root);
  const bw = o.bodyW ?? 8, bh = o.bodyH ?? 12, bd = o.bodyD ?? 4;
  const lw = o.legW ?? 4, lh = o.legH ?? 12, ld = o.legD ?? 4;
  const aw = o.armW ?? 4, ah = o.armH ?? 12, ad = o.armD ?? 4;
  const hs = o.headS ?? [8, 8, 8];
  const rs = side => side < 0 ? '_r' : '_l';
  const legs = [], shins = [];
  for (const side of [-1, 1]) {
    const rot = RIG ? (o.rigLegRot ? o.rigLegRot(side) : [0, 0, 0]) : (o.legRot ? o.legRot(side) : [side * 12, 0, 0]);
    const L = part(root, [side * (bw / 4), lh, 0], rot);
    const paint = o.legPaint || leg(Object.assign({ skin: o.skin || PAL.skin }, o.legOpts || {}));
    if (RIG) {
      L.name = 'leg' + rs(side);
      const h1 = Math.round(lh / 2), h2 = lh - h1, seed = SEED++;
      box(L, [lw, h1, ld], [-lw / 2, -h1, -ld / 2], paint, { slice: { h: lh, y0: 0, seed } });
      const S = part(L, [0, -h1, 0]); S.name = 'shin' + rs(side);
      box(S, [lw, h2, ld], [-lw / 2, -h2, -ld / 2], paint, { slice: { h: lh, y0: h1, seed } });
      shins.push(S);
    } else box(L, [lw, lh, ld], [-lw / 2, -lh, -ld / 2], paint);
    legs.push(L);
  }
  const T = part(root, [0, lh, 0], [o.hunch ?? 14, o.twist ?? 0, 0]); T.name = 'torso';
  box(T, [bw, bh, bd], [-bw / 2, 0, -bd / 2], o.torsoPaint || torso(Object.assign({ skin: o.skin || PAL.skin }, o.torsoOpts || {})));
  const Hd = part(T, [0, bh, o.headFwd ?? 1], o.headRot || [-(o.hunch ?? 14) + 4, 0, 0]); Hd.name = 'head';
  const sk = o.skin || PAL.skin;
  const ho = Object.assign({ pal: sk }, o.headOpts || {});
  const headBox = box(Hd, hs, [-hs[0] / 2, 0, -hs[2] / 2], o.headPaint || head(ho));
  if (!o.headPaint && !o.noFaceGeo) faceGeo(Hd, hs, ho.pal, ho);
  const arms = [], fores = [], hands = [];
  for (const side of [-1, 1]) {
    const rot = RIG && o.rigArmRot ? o.rigArmRot(side) : (o.armRot ? o.armRot(side) : (side < 0 ? [-85, 0, 4] : [-55, 0, -6]));
    const A = part(T, [side * (bw / 2 + aw / 2), bh - 2, 0], rot);
    const paint = o.armPaint ? o.armPaint(side) : arm(Object.assign({ skin: sk }, o.armOpts || {}));
    if (RIG) {
      A.name = 'arm' + rs(side);
      const a1 = Math.round(ah / 2), a2 = ah - a1, seed = SEED++;
      box(A, [aw, a1, ad], [-aw / 2, 2 - a1, -ad / 2], paint, { slice: { h: ah, y0: 0, seed } });
      const F = part(A, [0, 2 - a1, 0]); F.name = 'fore' + rs(side);
      box(F, [aw, a2, ad], [-aw / 2, -a2, -ad / 2], paint, { slice: { h: ah, y0: a1, seed } });
      fores.push(F); hands.push({ g: F, dy: a1 - 2 });
    } else { box(A, [aw, ah, ad], [-aw / 2, -ah + 2, -ad / 2], paint); hands.push({ g: A, dy: 0 }); }
    arms.push(A);
  }
  return { root, legs, shins, torso: T, head: Hd, headBox, arms, fores, hands, bw, bh, bd, aw, ah, ad, hs };
}

// weapon mount at the hand of arm i (0 = side -1, 1 = side +1): works in sketch and rig mode
export function handMount(m, i, rot = [0, 0, 0], rigRot = rot) {
  const y = RIG ? -(m.ah - Math.round(m.ah / 2)) + 1 : -(m.ah - 2) + 1;
  return part(m.hands[i].g, [0, y, 0], RIG ? rigRot : rot);
}

// ---------- scene ----------
export function stage(opts = {}) {
  const W = opts.w || 600, H = opts.h || 760;
  const renderer = new THREE.WebGLRenderer({ antialias: true, alpha: true, preserveDrawingBuffer: true });
  renderer.setPixelRatio(1); renderer.setSize(W, H);
  renderer.shadowMap.enabled = true; renderer.shadowMap.type = THREE.PCFSoftShadowMap;
  renderer.outputColorSpace = THREE.SRGBColorSpace;
  document.body.appendChild(renderer.domElement);
  const scene = new THREE.Scene();
  const view = opts.view || 48; // world units of height visible
  const cam = new THREE.OrthographicCamera(-view * W / H / 2, view * W / H / 2, view / 2, -view / 2, -500, 500);
  const yaw = (opts.yaw ?? 32) * Math.PI / 180, pitch = (opts.pitch ?? 14) * Math.PI / 180;
  const ty = opts.targetY ?? view / 2 - 6;
  cam.position.set(Math.sin(yaw) * 100 * Math.cos(pitch), ty + Math.sin(pitch) * 100, Math.cos(yaw) * 100 * Math.cos(pitch));
  cam.lookAt(0, ty, 0);
  if (opts.neutral) { // plain daylight, close to how the game lights mobs
    renderer.setClearColor('#7c7c7c', 1);
    scene.add(new THREE.HemisphereLight('#ffffff', '#8a8a8a', 2.0));
    const key = new THREE.DirectionalLight('#ffffff', 1.5); key.position.set(30, 80, 70); scene.add(key);
    return { renderer, scene, cam, render() { renderer.render(scene, cam); } };
  }
  scene.add(new THREE.HemisphereLight('#e0d0dc', '#5a463c', 1.6));
  const sun = new THREE.DirectionalLight('#ffd6c0', 2.2); sun.position.set(40, 80, 60); sun.castShadow = true;
  sun.shadow.mapSize.set(2048, 2048); const sc = sun.shadow.camera; sc.left = -80; sc.right = 80; sc.top = 80; sc.bottom = -80;
  scene.add(sun);
  const rim = new THREE.DirectionalLight('#ff6a3a', 1.0); rim.position.set(-60, 30, -60); scene.add(rim);
  // ground: grass blocks 16px each
  const gsize = opts.ground ?? 96;
  const ground = new THREE.Group(); scene.add(ground);
  const gpaint = (f, W, H, P) => { P.noise(['#4c6a32', '#557538', '#46622e', '#5d7d3d', '#3f5a29']); for (let i = 0; i < 20; i++) P.set(P.r() * W, P.r() * H, P.pick(['#6a4a32', '#3b5226'])); };
  for (let x = -gsize / 2; x < gsize / 2; x += 16) for (let z = -gsize / 2; z < gsize / 2; z += 16) {
    const b = box(ground, [16, 16, 16], [x, -16, z], gpaint); b.castShadow = false;
  }
  return { renderer, scene, cam, render() { renderer.render(scene, cam); } };
}
