import { THREE, handMount, box, part, humanoid, PAL, skin, flat, metal, head, torso, arm, leg, blightSpots, veins, dark, faceGeo } from './lib.js';

export const MOBS = {};

// Vanilla-style zombie for scale (generic, upright, arms straight out)
MOBS.vanilla = s => humanoid(s, {
  hunch: 0, headRot: [0, 0, 0], headFwd: 0, armRot: () => [-90, 0, 0], legRot: side => [side * 8, 0, 0],
  headPaint: (f, W, H, P) => { P.noise(['#4f8a3c', '#56923f', '#4a8138']); if (f === 'front') { P.rect(1, 4, 2, 1, '#1a1a1a'); P.rect(5, 4, 2, 1, '#1a1a1a'); P.rect(3, 6, 2, 1, '#2f5a26'); } },
  torsoPaint: flat(['#2f9ea0', '#2c9496', '#33a7a9']),
  armPaint: () => (f, W, H, P) => { P.noise(['#4f8a3c', '#56923f']); if (f !== 'top' && f !== 'bottom') P.noise(['#2f9ea0', '#33a7a9'], 0, 0, W, 4); },
  legPaint: flat(['#3e47a8', '#424bb0', '#3a43a0']),
});

// 1. Blighted walker: the base horde zombie
MOBS.walker = s => {
  const m = humanoid(s, {
    skin: PAL.skin, hunch: 16, headRot: [-8, 8, 0], headFwd: 1.5,
    armRot: side => side < 0 ? [-70, 8, 10] : [-15, 0, -10],
    legRot: side => [side * 14, 0, side * 2],
    rigArmRot: side => side < 0 ? [-50, 6, 8] : [-28, -4, -8],
    headOpts: { torn: 'R', scalp: true, hair: ['#2a2620', '#332e26', '#3a342a'] },
    torsoOpts: { cloth: PAL.cloth, ribs: 'R', tears: 3, blood: 6, blight: 1 },
    armOpts: { cloth: PAL.cloth, blight: 1 },
    legOpts: { cloth: PAL.denim, tear: true },
  });
  // blight growth on shoulder
  const g = part(m.torso, [3, 11, -1]);
  box(g, [3, 3, 3], [-1, 0, -1], (f, W, H, P) => { P.noise(PAL.blight); P.glow(1, 1, PAL.blightGlow[0]); });
  box(g, [2, 2, 2], [1, 1.5, 0], (f, W, H, P) => { P.noise(PAL.blight); P.glow(0, 0, PAL.blightGlow[1]); });
};

// 2. Runner: thin, hooded, sprinting
MOBS.runner = s => {
  const m = humanoid(s, {
    bodyW: 6, bodyD: 3, armW: 3, armD: 3, armH: 13, legW: 3, legD: 3, legH: 13,
    hunch: 32, headRot: [-20, 0, 0], headFwd: 1, headS: [7, 7, 7],
    armRot: side => side < 0 ? [50, 0, 12] : [-35, 0, -12],
    legRot: side => side < 0 ? [-40, 0, 0] : [35, 0, 0],
    rigArmRot: side => [-36, 0, -side * 8],
    skin: PAL.tan, noFaceGeo: true,
    headPaint: (f, W, H, P) => {
      if (f === 'front') { head({ pal: PAL.tan, eye: '#ffb020', eyeY: 3 })(f, W, H, P); for (let x = 0; x < W; x++) { P.set(x, 0, P.pick(PAL.hood)); } for (let y = 0; y < H; y++) { P.set(0, y, P.pick(PAL.hood)); P.set(W - 1, y, P.pick(PAL.hood)); } P.set(1, 1, '#121212'); P.set(W - 2, 1, '#121212'); }
      else P.noise(PAL.hood);
    },
    torsoPaint: (f, W, H, P) => { P.noise(PAL.hood); P.noise(['#9b2a1e', '#a83122'], 0, 3, W, 1); for (let x = 0; x < W; x++) if (P.r() < .5) P.set(x, H - 1, P.pick(PAL.tan)); if (f === 'front') { P.noise(PAL.tan, 2, 6, 2, 3); } },
    armPaint: () => arm({ skin: PAL.tan, cloth: PAL.hood, sleeve: 6 }),
    legOpts: { cloth: ['#3b3b3b', '#444444'], cut: 9, feet: '#e0e0e0' },
  });
  // hood point
  box(m.head, [5, 2, 3], [-2.5, 5.5, -4.5], flat(PAL.hood), { rot: [-20, 0, 0] });
};

// 3. Armored: scrap plates, pot helmet
MOBS.armored = s => {
  const m = humanoid(s, {
    skin: PAL.tan, bodyW: 9, bodyD: 5, hunch: 10, headRot: [-4, -8, 0],
    armRot: side => side < 0 ? [-60, 0, 6] : [-20, 0, -12],
    rigArmRot: side => side < 0 ? [-38, 0, 8] : [-52, 0, -10],
    headOpts: { oneEye: true, torn: 'L' },
    torsoOpts: { cloth: PAL.khaki, tears: 2 },
    armOpts: { cloth: PAL.khaki, sleeve: 6 },
    legOpts: { cloth: PAL.khaki, feet: '#2a2622' },
  });
  // chest plate (car door / sheet metal) with stencil stripe
  box(m.torso, [8, 8, 1.5], [-4, 3, 2.2], (f, W, H, P) => { P.noise(PAL.rust); for (let i = 0; i < 10; i++) P.set(P.r() * W, P.r() * H, P.pick(PAL.steel)); if (f === 'front') { P.rect(0, 2, W, 1, '#b08a2e'); P.set(1, 1, '#222'); P.set(W - 2, 1, '#222'); P.set(1, H - 2, '#222'); P.set(W - 2, H - 2, '#222'); } }, { rot: [0, 0, -4] });
  box(m.torso, [9, 4, 1], [-4.5, 2, -3.6], metal(PAL.steel));
  // shoulder pauldron (hubcap)
  box(m.arms[1], [5.5, 3, 5.5], [-2.75, 0, -2.75], metal(PAL.steel));
  box(m.arms[0], [5, 2.5, 5], [-2.5, 0.5, -2.5], metal(PAL.rust));
  // pot helmet + handle
  box(m.head, [9, 4, 9], [-4.5, 5.5, -4.5], metal(PAL.steel));
  box(m.head, [1, 1, 4], [4.5, 7.5, -2], flat(['#222', '#2a2a2a']));
  // rebar club in right hand
  const c = handMount(m, 1, [80, 0, 0], [112, 0, 0]);
  box(c, [1.5, 14, 1.5], [-0.75, -2, -0.75], flat(PAL.rust));
  box(c, [3, 3, 3], [-1.5, 10, -1.5], (f, W, H, P) => P.noise(['#8a8a86', '#7b7b77', '#999993']));
};

// 4. Miner: hard hat w/ lamp, pick, overalls
MOBS.miner = s => {
  const m = humanoid(s, {
    skin: PAL.jaundice, hunch: 18, headRot: [-10, 8, 0],
    armRot: side => side < 0 ? [-40, 0, 8] : [-150, 0, -10],
    rigArmRot: side => side < 0 ? [-30, 0, 8] : [-45, 0, -10],
    headOpts: { torn: 'R' },
    torsoPaint: (f, W, H, P) => { P.noise(['#58554e', '#5f5c55']); P.noise(PAL.orange, 1, 4, W - 2, H - 4); if (f === 'front') { P.rect(1, 4, 1, 1, '#d0d0d0'); P.rect(W - 2, 4, 1, 1, '#d0d0d0'); P.rect(2, 7, 4, 1, '#e6e04a'); P.noise(PAL.jaundice, 4, 9, 3, 3); } if (f === 'back') P.rect(0, 6, W, 1, '#e6e04a'); },
    armOpts: { cloth: ['#58554e', '#5f5c55'], sleeve: 5, bone: true },
    legOpts: { cloth: PAL.orange, feet: '#2a2015', cut: 10 },
  });
  box(m.head, [9, 2.5, 9], [-4.5, 6.5, -4.5], flat(['#d8b628', '#e0bf30', '#c9a822']));
  box(m.head, [10, 0.8, 10.5], [-5, 6.5, -5], flat(['#c9a822', '#d8b628']));
  box(m.head, [2.5, 2, 1], [-1.25, 7, 4.5], (f, W, H, P) => { P.noise(['#555']); if (f === 'front') { P.grect(0, 0, W, H, '#fff2a0'); } });
  // pick
  const p = handMount(m, 1, [90, 0, 0], [85, 0, 0]);
  box(p, [1.2, 13, 1.2], [-0.6, -3, -0.6], flat(['#6b4a2c', '#5d3f25']));
  box(p, [1.4, 1.6, 12], [-0.7, 9, -6], flat(PAL.steel));
};

// 5. Spitter: throat acid sac, low crouch
MOBS.spitter = s => {
  const m = humanoid(s, {
    skin: PAL.deepGreen, hunch: 38, headRot: [-30, 0, 0], headFwd: 2, legH: 10,
    armRot: side => [-25, 0, side * 15],
    legRot: side => [side * 10 - 15, 0, side * 6],
    rigLegRot: side => [-14, 0, side * 5],
    headOpts: { eye: '#c8ff40', noJaw: true, torn: 'L' },
    torsoOpts: { cloth: ['#3a3d33', '#41443a'], tears: 5, blight: 0 },
    legOpts: { cloth: ['#3a3d33', '#41443a'], cut: 6 },
  });
  // split jaw, wide
  box(m.head, [7, 2, 6], [-3.5, -1.5, -0.5], (f, W, H, P) => { P.noise(PAL.deepGreen); if (f === 'top' || f === 'front') { P.rect(1, 0, W - 2, 1, '#2a3a10'); P.glow(2, 0, '#b8ff3a'); } }, { rot: [30, 0, 0] });
  // acid sac (glowing)
  const sac = part(m.torso, [0, 11, 2.5]);
  box(sac, [7, 6, 5], [-3.5, -5, -1], (f, W, H, P) => { P.noise(['#5d7a22', '#6b8a28', '#52701c']); for (let i = 0; i < 9; i++) P.glow(P.r() * W, P.r() * H, P.pick(PAL.acidGlow)); veins(P, 2); });
  // back pustules
  for (let i = 0; i < 3; i++) box(m.torso, [2.5, 2.5, 2], [-3 + i * 2.5, 4 + i * 2, -3.5], (f, W, H, P) => { P.noise(['#6b8a28']); P.glow(1, 1, '#c8ff40'); });
  // drip
  box(m.head, [1, 3, 1], [0.5, -5, 4], (f, W, H, P) => P.grect(0, 0, W, H, '#a8f030'));
};

// 6. Brute: big, huge arms, small sunk head
MOBS.brute = s => {
  const m = humanoid(s, {
    bodyW: 14, bodyH: 15, bodyD: 8, armW: 7, armH: 19, armD: 7, legW: 6, legH: 13, legD: 6,
    skin: PAL.deepGreen, hunch: 22, headRot: [-14, 0, 0], headFwd: 2.5, headS: [8, 7, 8],
    armRot: side => side < 0 ? [-20, 0, 12] : [-45, 0, -14],
    headOpts: { eyeY: 3, torn: 'L', scalp: true },
    torsoOpts: { cloth: PAL.leather, tears: 7, ribs: 'L', blight: 2, blood: 10 },
    armOpts: { cloth: PAL.leather, sleeve: 2, blight: 2, bone: true },
    legOpts: { cloth: PAL.khaki, cut: 9 },
  });
  m.head.position.y -= 0.5;
  // bone spikes on back/shoulders
  [[-5, 13, -4, -30], [-1, 15, -4, -40], [4, 14, -4, -25], [6, 10, -4, -20]].forEach(([x, y, z, rx]) => box(m.torso, [2, 5, 2], [x, y, z], flat(PAL.bone), { rot: [rx, 0, 0] }));
  // knuckle bones
  for (const { g, dy } of m.hands) box(g, [7.6, 3, 7.6], [-3.8, -17 + dy, -3.8], (f, W, H, P) => { P.noise(PAL.skinDark); for (let x = 0; x < W; x += 2) P.set(x, 0, PAL.bone[0]); });
  // chain around waist
  box(m.torso, [14.6, 1.2, 8.6], [-7.3, 1.5, -4.3], (f, W, H, P) => { for (let x = 0; x < W; x++) P.set(x, 0, x % 2 ? '#6c7279' : '#3a3e44'); });
};

// 7. Bloater: big belly with glowing pustules, thin legs, bursts
MOBS.bloater = s => {
  const m = humanoid(s, {
    bodyW: 14, bodyH: 13, bodyD: 12, armW: 3, armH: 10, armD: 3, legW: 4, legH: 9, legD: 4,
    skin: PAL.jaundice, hunch: 4, headRot: [4, -10, 0], headFwd: 0, headS: [7, 7, 7],
    armRot: side => [-10, 0, side * 40],
    headOpts: { torn: 'R', blight: 1 },
    torsoPaint: (f, W, H, P) => { P.noise(['#b0a46a', '#a89a60', '#bcae74', '#9c8f58']); for (let i = 0; i < W * H / 6; i++) P.set(P.r() * W, P.r() * H, P.pick(['#8a7e4c', '#7e7244'])); veins(P, 4); for (let i = 0; i < (f === 'front' ? 6 : 3); i++) { const x = 1 + P.r() * (W - 3), y = 1 + P.r() * (H - 3); P.rect(x, y, 2, 2, PAL.blight[1]); P.glow(x, y, PAL.blightGlow[0]); P.glow(x + 1, y + 1, PAL.blightGlow[2]); } for (let x = 0; x < W; x++) P.set(x, 0, P.pick(['#4a4d52', '#53565b'])); },
    legOpts: { cloth: PAL.cloth, cut: 5 },
  });
  // stitches across belly
  box(m.torso, [1, 10, 0.5], [0, 1.5, 6], (f, W, H, P) => { for (let y = 0; y < H; y++) P.set(0, y, y % 2 ? '#1a1510' : '#3a2a1e'); });
  // pustule bulbs
  [[4, 9, 5], [-6, 4, 5], [5, 3, 4], [-3, 11, 2]].forEach(([x, y, z]) => box(m.torso, [3, 3, 3], [x, y, z], (f, W, H, P) => { P.noise(PAL.blight); P.glow(1, 1, '#ff8a30'); P.glow(0, 1, '#ff5a1e'); }));
};

// 8. Screamer: tall, gaunt, gaping mouth, long hair
MOBS.screamer = s => {
  const m = humanoid(s, {
    bodyW: 7, bodyH: 14, bodyD: 3, armW: 3, armH: 16, armD: 3, legW: 3, legH: 15, legD: 3,
    skin: PAL.skinPale, hunch: -8, headRot: [-24, 0, 0], headFwd: 0, headS: [7, 10, 7],
    armRot: side => [-10, 0, side * 55],
    rigArmRot: side => [-8, 0, side * 24],
    legRot: side => [0, 0, side * 4],
    headPaint: (f, W, H, P) => {
      P.noise(PAL.skinPale); P.noise(['#1b1a18', '#22211e', '#2a2824'], 0, 0, W, f === 'front' ? 2 : H - 1);
      if (f === 'front') { const dp = dark(PAL.skinPale, .6); for (let i = 0; i < 12; i++) P.set(P.r() * W, 2 + P.r() * 8, P.pick(dark(PAL.skinPale))); P.rect(0, 2, 7, 1, dp[0]); P.set(2, 2, dp[1]); P.set(4, 2, dp[1]); P.rect(1, 3, 2, 2, '#050505'); P.rect(4, 3, 2, 2, '#050505'); P.glow(2, 4, '#b02010'); P.glow(4, 4, '#b02010'); P.set(1, 5, '#3a0e0a'); P.set(1, 6, '#3a0e0a'); P.set(5, 5, '#3a0e0a'); P.set(5, 7, '#3a0e0a'); P.set(3, 5, '#16120e'); P.rect(2, 6, 3, 4, '#060303'); P.set(2, 6, PAL.bone[1]); P.set(4, 6, PAL.bone[3]); P.set(3, 9, PAL.bone[2]); P.set(2, 9, '#2a1010'); }
      if (f === 'top') P.noise(['#1b1a18', '#22211e']);
    },
    torsoPaint: (f, W, H, P) => { P.noise(['#d9d4c4', '#cfc9b8', '#bfb9a8']); for (let i = 0; i < 14; i++) P.set(P.r() * W, P.r() * H, P.pick(['#5a1a14', '#7a2a1a', '#8a7c66'])); for (let x = 0; x < W; x++) { const c = H - 2 - ((P.r() * 3) | 0); P.noise(['#bfb9a8', PAL.skinPale[0]], x, c, 1, H - c); } if (f === 'front') { for (let y = 1; y < 5; y++) P.set(3, y, '#5a1a14'); } },
    legOpts: { cloth: ['#cfc9b8', '#bfb9a8'], cut: 3, feet: PAL.skinDark[0] },
  });
  // long hair hanging
  box(m.head, [8, 12, 2], [-4, -5, -4.5], (f, W, H, P) => { P.noise(['#1b1a18', '#22211e', '#2a2824']); for (let x = 0; x < W; x++) if (P.r() < .5) P.set(x, H - 1, '#00000000'); });
};

// 9. Captain: officer coat, cap, banner on back
MOBS.captain = s => {
  const m = humanoid(s, {
    skin: PAL.greyGreen, bodyW: 9, bodyD: 5, hunch: 4, headRot: [-2, 14, 0],
    armRot: side => side < 0 ? [-10, 0, 10] : [-110, 30, 0],
    rigArmRot: side => side < 0 ? [-14, 0, 10] : [-42, 8, -8],
    headOpts: { torn: 'L' },
    torsoPaint: (f, W, H, P) => { P.noise(PAL.olive); if (f === 'front') { for (let y = 1; y < H - 1; y += 3) { P.set(2, y, PAL.gold[0]); P.set(W - 3, y, PAL.gold[0]); } P.rect(0, 9, W, 1, PAL.leather[0]); P.set(4, 9, PAL.gold[1]); P.noise(PAL.greyGreen, 5, 2, 2, 3); } P.rect(0, 0, W, 1, PAL.red[0]); for (let x = 0; x < W; x++) if (P.r() < .4) P.set(x, H - 1, '#00000000'); },
    armOpts: { cloth: PAL.olive, sleeve: 9 },
    legOpts: { cloth: ['#2a2a24', '#30302a'], feet: '#141210', cut: 8 },
  });
  // coat tails
  box(m.torso, [9, 6, 1], [-4.5, -5, -3], (f, W, H, P) => { P.noise(PAL.olive); for (let x = 0; x < W; x++) if (P.r() < .5) P.rect(x, H - 2, 1, 2, '#00000000'); }, { rot: [12, 0, 0] });
  // epaulettes
  for (const a of m.arms) box(a, [5, 1.5, 5], [-2.5, 1.5, -2.5], (f, W, H, P) => { P.noise(PAL.gold); for (let x = 0; x < W; x++) P.set(x, H - 1, '#e0c060'); });
  // officer cap
  box(m.head, [9, 3, 9], [-4.5, 6.5, -4.5], (f, W, H, P) => { P.noise(PAL.olive); P.rect(0, H - 1, W, 1, PAL.red[1]); if (f === 'front') P.glow(4, 1, '#ff5a1e'); });
  box(m.head, [9, 0.8, 3], [-4.5, 6.5, 4], flat(['#141210']));
  // banner pole + flag
  const b = part(m.torso, [-2, 4, -3.5], [-6, 0, 6]);
  box(b, [1, 34, 1], [-0.5, 0, -0.5], flat(['#3b2a1e', '#43301f']));
  box(b, [9, 12, 0.6], [0.5, 20, -0.3], (f, W, H, P) => { P.noise(PAL.red); for (let y = 0; y < H; y++) if (P.r() < .4) P.set(W - 1, y, '#00000000'); P.grect(3, 3, 3, 3, '#ff5a1e'); P.set(4, 4, '#2a0a0a'); for (let i = 0; i < 4; i++) P.set(P.r() * W, H - 1, '#00000000'); });
  // saber
  const sw = handMount(m, 1, [0, 0, 0], [82, 0, 0]);
  box(sw, [0.8, 15, 2], [-0.4, -1, 0], flat(['#b8bcc2', '#a8acb2', '#c8ccd2']));
  box(sw, [2.5, 1, 3], [-1.25, -1, -0.5], flat(PAL.gold));
};

// 10. Juggernaut: brute in heavy riot/steel armor, glowing visor
MOBS.juggernaut = s => {
  const m = humanoid(s, {
    bodyW: 16, bodyH: 16, bodyD: 9, armW: 7, armH: 19, armD: 7, legW: 7, legH: 14, legD: 7,
    hunch: 14, headRot: [4, -6, 0], headFwd: 2, headS: [9, 8, 9],
    armRot: side => side < 0 ? [-30, 0, 14] : [-15, 0, -16],
    rigArmRot: side => side < 0 ? [-28, 0, 10] : [-40, 0, -12],
    headPaint: (f, W, H, P) => { P.noise(['#2c2f33', '#33373c', '#282b2f']); for (let i = 0; i < 6; i++) P.set(P.r() * W, P.r() * H, P.pick(PAL.rust)); if (f === 'front') { P.rect(1, 3, W - 2, 1, '#080808'); P.glow(2, 3, '#ff3a12'); P.glow(W - 3, 3, '#ff3a12'); P.rect(2, 5, W - 4, 1, '#151515'); for (let x = 2; x < W - 2; x += 2) P.set(x, 6, '#151515'); } },
    torsoPaint: (f, W, H, P) => { P.noise(['#2c2f33', '#33373c', '#282b2f']); for (let i = 0; i < 20; i++) P.set(P.r() * W, P.r() * H, P.pick(PAL.rust)); if (f === 'front') { P.rect(2, 3, W - 4, 1, '#1a1a1a'); P.rect(2, 8, W - 4, 1, '#1a1a1a'); P.grect(7, 5, 2, 2, '#ff5a1e'); for (let y = 10; y < H - 1; y++) P.set(5 + (y % 2), y, '#d0b020'); } if (f === 'back') { P.noise(PAL.blight, 4, 4, 8, 6); for (let i = 0; i < 6; i++) P.glow(4 + P.r() * 8, 4 + P.r() * 6, PAL.blightGlow[0]); } },
    armPaint: () => (f, W, H, P) => { P.noise(['#2c2f33', '#33373c']); for (let y = 0; y < H; y += 5) P.rect(0, y, W, 1, '#1a1a1a'); for (let i = 0; i < 8; i++) P.set(P.r() * W, P.r() * H, P.pick(PAL.rust)); },
    legPaint: (f, W, H, P) => { P.noise(['#2c2f33', '#33373c']); P.rect(0, 5, W, 1, '#1a1a1a'); P.rect(0, H - 2, W, 2, '#141414'); },
  });
  m.head.position.y -= 3;
  // riot shield on left arm
  box(m.hands[0].g, [2, 20, 14], [3, -18 + m.hands[0].dy, -7], (f, W, H, P) => { P.noise(['#3a4048', '#434a52', '#353a42']); for (let i = 0; i < 25; i++) P.set(P.r() * W, P.r() * H, P.pick(PAL.rust)); if (f === 'right') { P.rect(1, 8, W - 2, 1, '#d0b020'); P.rect(2, 2, W - 4, 4, '#1c2a3a'); for (let i = 0; i < 5; i++) P.set(1 + P.r() * (W - 2), P.r() * H, '#1a1a1a'); } }, { rot: [0, 10, 0] });
  // shoulder plates
  box(m.arms[1], [9, 4, 9], [-4.5, -0.5, -4.5], metal(['#2c2f33', '#33373c']));
  box(m.arms[0], [9, 4, 9], [-4.5, -0.5, -4.5], metal(['#2c2f33', '#33373c']));
  // sledge hammer
  const h = handMount(m, 1, [100, 0, 0], [112, 0, 0]);
  box(h, [1.6, 20, 1.6], [-0.8, -4, -0.8], flat(['#3b2a1e', '#43301f']));
  box(h, [5, 5, 10], [-2.5, 14, -5], metal(['#4a4f56', '#53585f']));
  // blight tubes on back
  box(m.torso, [3, 10, 3], [-6, 5, -6.5], (f, W, H, P) => { P.noise(PAL.steel); P.grect(1, 1, 1, H - 2, '#ff5a1e'); });
  box(m.torso, [3, 10, 3], [3, 5, -6.5], (f, W, H, P) => { P.noise(PAL.steel); P.grect(1, 1, 1, H - 2, '#ff5a1e'); });
};

// Player-sized reference (Steve-like generic survivor, for boss scale)
MOBS.survivor = s => humanoid(s, {
  hunch: 0, headRot: [0, 0, 0], headFwd: 0, armRot: side => side < 0 ? [-60, 0, 0] : [0, 0, 0], legRot: () => [0, 0, 0],
  headPaint: (f, W, H, P) => { P.noise(['#c89a74', '#bf9068']); P.noise(['#3b2a1e', '#43301f'], 0, 0, W, f === 'front' ? 2 : f === 'top' ? H : 3); if (f === 'front') { P.rect(1, 4, 2, 1, '#fff'); P.set(2, 4, '#3050a0'); P.rect(5, 4, 2, 1, '#fff'); P.set(5, 4, '#3050a0'); } },
  torsoPaint: flat(['#5a6a3a', '#627240']), armPaint: () => arm({ skin: ['#c89a74', '#bf9068'], cloth: ['#5a6a3a', '#627240'] }),
  legPaint: flat(['#3a3a40', '#42424a']),
});

// =========== BOSS: The Gravewarden (H3 den boss) ===========
MOBS.gravewarden = s => {
  const root = new THREE.Group(); root.name = 'root'; s.add(root);
  const S = PAL.tan, SD = dark(PAL.tan, 0.7);
  const skinP = (b = 1) => (f, W, H, P) => { P.noise(S); for (let i = 0; i < W * H / 5; i++) P.set(P.r() * W, P.r() * H, P.pick(SD)); for (let i = 0; i < W * H / 14; i++) P.set(P.r() * W, P.r() * H, P.pick(PAL.skin)); veins(P, (W * H / 160) | 0); blightSpots(P, b);
    // stitches
    if (P.r() < .6) { const y = (P.r() * H) | 0; for (let x = 0; x < W; x++) P.set(x, y, x % 2 ? '#1a1510' : '#5a4a3a'); } };
  // legs: thick, digitigrade-ish, wrapped in chains
  const legs = [];
  for (const side of [-1, 1]) {
    const L = part(root, [side * 8, 30, 0], [side * 6 - 4, side * -8, side * 3]);
    box(L, [10, 16, 10], [-5, -16, -5], skinP(0));
    const shin = part(L, [0, -15, 0], [18, 0, 0]);
    box(shin, [9, 15, 9], [-4.5, -15, -4.5], skinP(0));
    box(shin, [11, 4, 13], [-5.5, -17, -6], (f, W, H, P) => { P.noise(PAL.skinDark); if (f === 'front') for (let x = 0; x < W; x += 3) P.set(x, H - 1, PAL.bone[0]); }, { rot: [-18, 0, 0] });
    box(L, [11, 2, 11], [-5.5, -10, -5.5], (f, W, H, P) => { for (let x = 0; x < W; x++) P.set(x, 0, x % 2 ? '#6c7279' : '#3a3e44'); for (let x = 0; x < W; x++) P.set(x, 1, x % 2 ? '#3a3e44' : '#6c7279'); });
    L.name = side < 0 ? 'leg_r' : 'leg_l'; shin.name = side < 0 ? 'shin_r' : 'shin_l';
    legs.push(L);
  }
  // pelvis + loincloth of tarp
  const pel = part(root, [0, 30, 0]); pel.name = 'pelvis';
  box(pel, [22, 6, 12], [-11, -3, -6], (f, W, H, P) => { P.noise(['#2f4a5a', '#36505f', '#2a4250']); for (let i = 0; i < 12; i++) P.set(P.r() * W, P.r() * H, P.pick(['#1e2e38', '#4a6070'])); });
  box(pel, [12, 10, 1], [-6, -11, 6], (f, W, H, P) => { P.noise(['#2f4a5a', '#36505f']); for (let x = 0; x < W; x++) if (P.r() < .5) P.rect(x, H - 2, 1, 2, '#00000000'); }, { rot: [10, 0, 0] });
  // torso: massive, hunched
  const T = part(root, [0, 32, 0], [26, 8, 0]); T.name = 'torso';
  box(T, [28, 24, 16], [-14, 0, -8], (f, W, H, P) => {
    P.noise(S); for (let i = 0; i < W * H / 5; i++) P.set(P.r() * W, P.r() * H, P.pick(SD)); veins(P, 3);
    if (f === 'front') {
      // open chest cavity with ribs and glowing blight heart (weak point)
      P.rect(7, 6, 14, 13, '#1e0c08');
      for (let y = 7; y < 19; y += 3) { P.rect(7, y, 5, 1, PAL.bone[0]); P.rect(16, y, 5, 1, PAL.bone[1]); }
      P.grect(12, 10, 4, 5, '#ff4414'); P.grect(13, 11, 2, 3, '#ffb060'); P.glow(11, 12, '#ff5a1e'); P.glow(16, 12, '#ff5a1e');
      // stitched edges
      for (let y = 6; y < 19; y++) { P.set(6, y, y % 2 ? '#1a1510' : '#5a4a3a'); P.set(21, y, y % 2 ? '#1a1510' : '#5a4a3a'); }
    }
    if (f === 'back' || f === 'top') blightSpots(P, 6, true);
    if (f === 'right' || f === 'left') { blightSpots(P, 2); for (let y = 2; y < H - 2; y += 4) { P.rect(3, y, 6, 1, '#5a4a3a'); } }
  });
  // rebar spine spikes + blight sacs on back
  [[-9, 18], [-3, 22], [3, 23], [9, 19], [-6, 10], [6, 12], [0, 14]].forEach(([x, y], i) => {
    const sp = part(T, [x, y, -7.5], [-55 + (i % 3) * 12, 0, x * 2]);
    box(sp, [1.5, 9 + (i % 3) * 3, 1.5], [-0.75, 0, -0.75], flat(PAL.rust));
  });
  const SACS = part(T, [0, 8, -9]); SACS.name = 'sacs';
  [[-8, 6], [7, 4], [0, 9]].forEach(([x, y]) => box(SACS, [6, 6, 4], [x - 3, y - 8, -2], (f, W, H, P) => { P.noise(PAL.blight); for (let i = 0; i < 5; i++) P.glow(P.r() * W, P.r() * H, P.pick(PAL.blightGlow)); veins(P, 1); }));
  // chain draped across
  box(T, [30, 1.5, 17], [-15, 15, -8.5], (f, W, H, P) => { for (let x = 0; x < W; x++) P.set(x, 0, x % 2 ? '#6c7279' : '#3a3e44'); for (let x = 0; x < W; x++) P.set(x, 1, x % 2 ? '#3a3e44' : '#6c7279'); }, { rot: [0, 0, -20] });
  // shoulder humps: head sits low between them
  for (const sx of [-1, 1]) box(T, [9, 6, 12], [sx > 0 ? 5 : -14, 20, -6], skinP(1), { rot: [0, 0, sx * -10] });
  // head: sunk low and forward, heavy brow, underbite jaw with teeth
  const Hd = part(T, [0, 19, 8], [-30, -8, 0]); Hd.name = 'head';
  box(Hd, [11, 10, 10], [-5.5, 0, -5], (f, W, H, P) => {
    P.noise(S); for (let i = 0; i < W * H / 4; i++) P.set(P.r() * W, P.r() * H, P.pick(SD));
    if (f === 'top') for (let i = 0; i < 6; i++) P.set(P.r() * W, P.r() * H, PAL.bone[1]);
    if (f === 'front') {
      const dd = dark(S, .4)[0];
      P.rect(0, 2, W, 2, dd); // brow shadow
      P.rect(1, 4, 3, 2, '#080605'); P.rect(7, 4, 3, 2, '#080605');
      P.glow(3, 4, '#ff3a12'); P.glow(7, 4, '#ff3a12');
      P.set(1, 6, dd); P.set(9, 6, dd); P.set(5, 6, '#140e0a'); P.set(5, 7, '#140e0a'); P.set(4, 7, dd);
      for (let y = 0; y < 9; y++) P.set(5 + (y % 2), y, y % 2 ? '#1a1510' : '#4a3a2a');
      P.rect(1, 8, 9, 2, '#120a08'); for (let x = 1; x < 10; x += 2) P.set(x, 8, PAL.bone[1]);
    }
  });
  box(Hd, [13, 3, 3], [-6.5, 6, 3], (f, W, H, P) => { P.noise(SD); if (f === 'front' || f === 'bottom') for (let x = 0; x < W; x++) P.set(x, H - 1, dark(S, .45)[0]); }); // brow ridge
  // underbite jaw
  const J = part(Hd, [0, 1, 3], [14, 0, 0]); J.name = 'jaw';
  box(J, [12, 4, 8], [-6, -4, -6], (f, W, H, P) => { P.noise(S); for (let i = 0; i < W * H / 4; i++) P.set(P.r() * W, P.r() * H, P.pick(SD)); if (f === 'front' || f === 'top') { P.rect(0, 0, W, 1, '#120a08'); for (let x = 0; x < W; x += 2) P.set(x, 0, PAL.bone[0]); } });
  for (const tx of [-5, 3.5]) box(J, [1.5, 4, 1.5], [tx, -1, 1], (f, W, H, P) => { P.noise(PAL.bone); P.set(0, H - 1, PAL.bone[3]); });
  // rebar driven through the skull
  for (let i = 0; i < 4; i++) { const c = part(Hd, [-4 + i * 2.6, 9.5, -2 + (i % 2) * 2], [-25, 0, (i - 1.5) * 16]); box(c, [1.2, 5 + (i % 2) * 4, 1.2], [-0.6, 0, -0.6], flat(PAL.rust)); }
  // RIGHT arm: siege arm, fused concrete + rebar mass
  const RA = part(T, [-17, 20, 0], [-20, 0, -16]); RA.name = 'arm_r';
  box(RA, [11, 18, 11], [-5.5, -16, -5.5], skinP(2));
  const RF = part(RA, [0, -15, 0], [-30, 0, 0]); RF.name = 'fist_r';
  box(RF, [10, 16, 10], [-5, -16, -5], skinP(1));
  // concrete fist: jagged cluster of broken slabs with rebar
  const conc = (f, W, H, P) => { P.noise(['#8a8880', '#94928a', '#7f7d76', '#9d9b93']); for (let i = 0; i < W * H / 7; i++) P.set(P.r() * W, P.r() * H, P.pick(['#64625c', '#55534e'])); for (let i = 0; i < 2; i++) { const x = (P.r() * W) | 0; for (let y = 0; y < H; y++) if (P.r() < .6) P.set(x, y, P.pick(PAL.rust)); } if (P.r() < .5) { const x = (P.r() * W) | 0, y = (P.r() * H) | 0; P.set(x, y, P.pick(PAL.blight)); } };
  box(RF, [14, 12, 14], [-7, -27, -7], conc, { rot: [8, 18, 6] });
  box(RF, [10, 9, 8], [-9, -23, 2], conc, { rot: [-14, 30, 12] });
  box(RF, [8, 10, 9], [2, -24, -8], conc, { rot: [20, -10, -16] });
  box(RF, [9, 6, 10], [-4, -31, -5], conc, { rot: [0, 40, 0] });
  box(RF, [6, 7, 6], [-3, -18, -9], conc, { rot: [30, 10, 20] });
  [[-6, -24, 7, 40], [4, -18, 8, 60], [7, -27, -3, -30], [-8, -16, -5, -60], [0, -30, 6, 80]].forEach(([x, y, z, r]) => box(RF, [1.2, 10, 1.2], [x, y, z], flat(PAL.rust), { rot: [r, 0, r / 2] }));
  // LEFT arm: long, thin, clawed
  const LA = part(T, [16, 20, 0], [-25, -10, 26]); LA.name = 'arm_l';
  box(LA, [8, 18, 8], [-4, -16, -4], skinP(1));
  const LF = part(LA, [0, -15, 0], [-55, 0, 0]); LF.name = 'claw_l';
  box(LF, [7, 18, 7], [-3.5, -18, -3.5], skinP(1));
  for (let i = 0; i < 3; i++) { const cl = part(LF, [-2.5 + i * 2.5, -18, 0], [20, 0, (i - 1) * 12]); box(cl, [1.5, 10, 1.5], [-0.75, -10, -0.75], (f, W, H, P) => { P.noise(PAL.bone); P.rect(0, H - 3, W, 3, '#3a2010'); }); }
  // shoulder plate (car hood) on left
  box(LA, [13, 4, 13], [-6.5, -1, -6.5], (f, W, H, P) => { P.noise(['#7a1e1a', '#8a2420', '#6a1814']); for (let i = 0; i < 20; i++) P.set(P.r() * W, P.r() * H, P.pick(PAL.rust)); if (f === 'top') { P.rect(2, 5, W - 4, 1, '#d8d0b0'); } });
  return root;
};

// In-game ids (exported in rig mode: named bones, split limbs, jaw)
MOBS.blighted_walker = MOBS.walker;
MOBS.blighted_runner = MOBS.runner;
MOBS.blighted_brute = MOBS.brute;
for (const k of ['armored', 'miner', 'spitter', 'bloater', 'screamer', 'captain', 'juggernaut']) MOBS['blighted_' + k] = MOBS[k];

// ---------------------------------------------------------------------------------------------
// World walkers: the dulled-down, worn-out cousins of the Blighted walker that replace natural zombie spawns.
// Same rig and animations as the Blighted walker. One look per biome family; grey-green rot, no blight, dim eyes.
// Mood refs: dry desiccated skin, tattered clothes, hooded burlap wraps, glowing eyes (original designs, not copies).
const WW = {
  rest: { hunch: 8, rigArm: side => side < 0 ? [-45, 4, 6] : [-30, -3, -6] },
};
function worldWalker(s, o) {
  const m = humanoid(s, {
    skin: o.skin, hunch: 8, headRot: [-4, 5, 0], headFwd: 1,
    armRot: side => side < 0 ? [-62, 6, 8] : [-30, 0, -8],
    legRot: side => [side * 10, 0, side],
    rigArmRot: WW.rest.rigArm,
    headOpts: { pal: o.skin, eye: o.eye, torn: o.torn || 'R', hair: o.hair, noJaw: false },
    torsoOpts: { cloth: o.shirt, skin: o.skin, tears: o.tears ?? 4, ribs: o.ribs, blood: 0 },
    armOpts: { cloth: o.sleeve || o.shirt, skin: o.skin, sleeve: o.sleeveLen ?? 5 },
    legOpts: { cloth: o.pants, skin: o.skin, tear: true, feet: o.feet },
  });
  return m;
}
const patchy = (pal, n) => (f, W, H, P) => { P.noise(pal); for (let i = 0; i < n; i++) P.rect((P.r() * W) | 0, (P.r() * H) | 0, 2, 1, P.pick(dark(pal, 0.75))); };
const WGREY = ['#76806a', '#7e8872', '#6e7862', '#848e78', '#66705c'];

// Parched walker (desert, badlands, savanna): cracked leathery skin, burlap hood and wraps, amber eyes.
MOBS.parched_walker = s => {
  const skin = ['#8b7b5c', '#948365', '#80704f', '#9b8a6b', '#76674a'];
  const burlap = ['#8a6a44', '#94724a', '#7e5f3c', '#9c7a50'];
  const m = worldWalker(s, { skin, eye: '#ffa21a', shirt: ['#7c6a4a', '#86744f', '#705f42'], pants: ['#4a4036', '#52473b', '#42392f'],
    hair: null, feet: '#3a3126', ribs: 'L', tears: 6, sleeveLen: 3 });
  // hood: top, back, two sides (open face), draped over shoulders
  box(m.head, [9, 1.5, 9.4], [-4.5, 8, -4.7], patchy(burlap, 5));
  box(m.head, [9, 8, 1.2], [-4.5, 0.2, -4.8], patchy(burlap, 6));
  box(m.head, [1.2, 7.5, 9], [-5.1, 0.5, -4.5], patchy(burlap, 4));
  box(m.head, [1.2, 7.5, 9], [3.9, 0.5, -4.5], patchy(burlap, 4));
  box(m.torso, [11, 2.2, 6.4], [-5.5, 10, -3.2], patchy(burlap, 6));       // shoulder drape
  box(m.torso, [9.4, 3, 4.8], [-4.7, 6.4, -2.4], patchy(burlap, 6), { rot: [0, 0, 4] }); // chest wrap
  box(m.torso, [9.2, 1.2, 4.7], [-4.6, 3, -2.35], flat(['#5a4a34', '#4e402c']));    // rope belt
};
// Tattered walker (plains, forest, hills, taiga floor): worn work shirt and trousers, grey-green skin, pale eyes.
MOBS.tattered_walker = s => {
  const m = worldWalker(s, { skin: WGREY, eye: '#c8e6a0', shirt: ['#5a6a5e', '#617266', '#546458', '#6a7a6e'], pants: ['#3e4258', '#444960', '#383c50'],
    hair: ['#2a2620', '#332e26', '#3a342a'], feet: '#2c2620', ribs: 'R', tears: 5 });
  box(m.torso, [3, 1, 4.4], [1, 11.4, -2.2], patchy(['#4a5a30', '#53653a', '#3f4e2a'], 3));   // moss on shoulder
  box(m.torso, [1.4, 7, 0.8], [-0.7, 2.2, 1.7], flat(['#3a4540', '#323c37']));                 // open placket strip
};
// Frostbitten walker (snow, ice, cold taiga): blue-grey frozen skin, frost crust, fur-trim coat, pale blue eyes.
MOBS.frostbitten_walker = s => {
  const skin = ['#7d8c92', '#86969c', '#738288', '#8e9ea4', '#6c7a80'];
  const m = worldWalker(s, { skin, eye: '#9ee4ff', shirt: ['#5a5048', '#635850', '#4f463f'], pants: ['#454a54', '#4b505b', '#3f444d'],
    hair: ['#d8e2e6', '#c8d4da'], feet: '#2c2824', torn: 'L', tears: 4 });
  box(m.torso, [10, 2.4, 6], [-5, 9.8, -3], flat(['#c9c2b4', '#d4cdbf', '#bbb4a5']));            // fur collar
  box(m.head, [8.6, 1.2, 8.6], [-4.3, 7.8, -4.3], flat(['#eef4f7', '#e2ecf0', '#f6fafc']));      // frost crust
  box(m.torso, [4, 1, 5], [-5, 11.6, -2.5], flat(['#eef4f7', '#e2ecf0']));                         // snow on shoulder
  box(m.arms[0], [1, 3, 1], [-2.6, -9, 1], flat(['#cfe8f2', '#e4f4fa']));                          // icicle
};
// Sodden walker (swamp, jungle, mangrove, rivers): dark wet-green skin, moss and algae, hanging weeds, teal eyes.
MOBS.sodden_walker = s => {
  const skin = ['#5c6e52', '#64765a', '#546649', '#6c7e62', '#4e5f44'];
  const m = worldWalker(s, { skin, eye: '#5affc8', shirt: ['#3f4a3a', '#465242', '#384233'], pants: ['#2f3a30', '#364236', '#2a342b'],
    hair: ['#2c3a26', '#364630'], feet: '#26301f', torn: 'L', tears: 5 });
  const mud = ['#4a3b28', '#55442e', '#40331f'], weed = ['#3a5a26', '#446830', '#2f4a20'];
  box(m.torso, [8.4, 3, 4.4], [-4.2, 0.2, -2.2], patchy(mud, 7));
  box(m.torso, [5, 0.6, 5], [-1, 11.8, -2.5], flat(['#4f7a2e', '#58863a', '#467028']), { rot: [0, 20, 6] }); // lily pad
  for (const [x, h] of [[-3.5, 7], [-1.2, 9], [2.2, 8]]) box(m.torso, [0.8, h, 0.8], [x, 4 - h, 2.6], flat(weed));  // hanging weed
  box(m.head, [8.4, 1.2, 8.4], [-4.2, 7.9, -4.2], patchy(weed, 8));                                // algae cap
  box(m.arms[1], [4.4, 1.2, 4.4], [-2.2, -6, -2.2], patchy(weed, 3));
};

// ---------------------------------------------------------------------------------------------
// Blighted steed: a starved horse FUSED with its lancer (one entity). Original design: emaciated hide with ribs showing,
// bone spine spikes, blight growths, tattered saddle blanket, rider in a rusted pot helmet couching a long lance.
// Rig-only. Forward is +z. Bones: root, body, leg_{f,b}{r,l}, shin_*, neck, head, jaw, tail, rtorso, rhead, arm_r/fore_r, arm_l/fore_l.
MOBS.blighted_steed = s => {
  const root = new THREE.Group(); root.name = 'root'; s.add(root);
  const HIDE = ['#5d5a50', '#66635a', '#555248', '#6d6a60'];
  const hide = (b = 0, ribs = false) => (f, W, H, P) => {
    P.noise(HIDE); for (let i = 0; i < W * H / 5; i++) P.set(P.r() * W, P.r() * H, P.pick(dark(HIDE, 0.7)));
    if (ribs && (f === 'left' || f === 'right')) for (let x = 4; x < W - 3; x += 3) P.rect(x, 3, 1, H - 7, '#2a2420');
    if (f === 'top' || f === 'bottom') { /* plain */ } else veins(P, 1);
    if (b) blightSpots(P, b, true);
  };
  // legs hang from the root; body (pivot at the hind hip) can rear up without lifting the hind legs
  const mkLeg = (name, x, z, front) => {
    const L = part(root, [x, 20, z]); L.name = 'leg_' + name;
    box(L, [4, 10, 4], [-2, -10, -2], hide(0));
    const S = part(L, [0, -10, 0]); S.name = 'shin_' + name;
    box(S, [3, 8, 3], [-1.5, -8, -1.5], hide(0));
    box(S, [4.2, 2, 5], [-2.1, -10, -2.6], (f, W, H, P) => { P.noise(['#1d1a17', '#26221e']); });
  };
  mkLeg('fr', -4, 9, true); mkLeg('fl', 4, 9, true); mkLeg('br', -4, -9, false); mkLeg('bl', 4, -9, false);
  const body = part(root, [0, 20, -9]); body.name = 'body';
  box(body, [12, 12, 26], [-6, -1, -4], hide(2, true));
  // spine spikes
  for (let i = 0; i < 5; i++) box(body, [1.5, 5, 1.5], [-0.75, 11, -2 + i * 5], flat(PAL.bone), { rot: [-12, 0, 0] });
  // saddle blanket: torn tarp
  box(body, [14, 1, 11], [-7, 10.5, 2], (f, W, H, P) => { P.noise(['#7a1e1a', '#8a2420', '#6a1814']); for (let x = 0; x < W; x++) if (P.r() < .4) P.set(x, H - 1, '#00000000'); });
  const tail = part(body, [0, 9, -4], [35, 0, 0]); tail.name = 'tail';
  box(tail, [2.5, 14, 2.5], [-1.25, -14, -1.25], (f, W, H, P) => { P.noise(['#1b1a18', '#22211e', '#2a2824']); for (let y = 0; y < H; y++) if (P.r() < .2) P.set(0, y, '#00000000'); });
  const neck = part(body, [0, 10, 18], [32, 0, 0]); neck.name = 'neck';
  box(neck, [6, 17, 7], [-3, 0, -3.5], hide(1));
  box(neck, [1.5, 12, 1.5], [-0.75, 2, -5.5], (f, W, H, P) => { P.noise(['#1b1a18', '#22211e']); }, { rot: [-8, 0, 0] }); // mane stubble
  const hh = part(neck, [0, 16, 0], [28, 0, 0]); hh.name = 'head';
  const horseHead = (f, W, H, P) => {
    P.noise(HIDE); for (let i = 0; i < W * H / 4; i++) P.set(P.r() * W, P.r() * H, P.pick(dark(HIDE, 0.7)));
    if (f === 'left' || f === 'right') { P.rect(2, 2, 2, 2, '#0d0c0a'); P.glow(3, 3, '#ff3a12'); P.set(W - 3, 1, '#16120e'); P.set(W - 2, H - 2, PAL.bone[1]); P.set(W - 4, H - 2, PAL.bone[3]); }
    if (f === 'front') { P.set(1, 2, '#16120e'); P.set(W - 2, 2, '#16120e'); P.rect(0, H - 2, W, 1, '#120a08'); P.set(1, H - 2, PAL.bone[1]); P.set(W - 2, H - 2, PAL.bone[2]); }
    if (f === 'top') blightSpots(P, 2);
  };
  box(hh, [6, 7, 12], [-3, -3.5, -2], horseHead);
  box(hh, [1.5, 3, 1.5], [-3, 3.5, -1.5], flat(PAL.skinDark)); box(hh, [1.5, 3, 1.5], [1.5, 3.5, -1.5], flat(PAL.skinDark)); // ears
  const jaw = part(hh, [0, -2, 0]); jaw.name = 'jaw';
  box(jaw, [5, 2, 10], [-2.5, -2, 0], (f, W, H, P) => { P.noise(HIDE); if (f === 'top') for (let x = 0; x < W; x += 2) P.set(x, 2, PAL.bone[0]); });
  // fused rider
  const rt = part(body, [0, 11, 6], [12, 0, 0]); rt.name = 'rtorso';
  box(rt, [8, 12, 4], [-4, 0, -2], torso({ cloth: PAL.khaki, tears: 3, ribs: 'R', blood: 6, blight: 1, skin: PAL.tan }));
  box(rt, [8.4, 5, 4.4], [-4.2, 3, -2.2], metal(PAL.steel)); // scrap chest plate
  const rh = part(rt, [0, 12, 1], [-14, 0, 0]); rh.name = 'rhead';
  box(rh, [8, 8, 8], [-4, 0, -4], head({ pal: PAL.tan, eye: '#ffb020', eyeY: 3 }));
  box(rh, [9, 4, 9], [-4.5, 5, -4.5], metal(PAL.steel)); box(rh, [1, 1, 4], [4.5, 7, -2], flat(['#222', '#2a2a2a']));
  for (const side of [-1, 1]) { // rider legs gripping the flanks
    const rl = part(body, [side * 6.5, 10, 4]); rl.name = side < 0 ? 'rleg_r' : 'rleg_l';
    box(rl, [3, 10, 4], [-1.5, -10, -2], (f, W, H, P) => { P.noise(PAL.khaki); P.rect(0, H - 3, W, 3, '#2a2622'); });
  }
  for (const side of [-1, 1]) {
    const A = part(rt, [side * 5.5, 10, 0], [-50, 0, side * -6]); A.name = side < 0 ? 'arm_r' : 'arm_l';
    box(A, [3, 5, 3], [-1.5, -5, -1.5], arm({ skin: PAL.tan, cloth: PAL.khaki, sleeve: 5 }));
    const F = part(A, [0, -5, 0], [-20, 0, 0]); F.name = side < 0 ? 'fore_r' : 'fore_l';
    box(F, [3, 6, 3], [-1.5, -6, -1.5], arm({ skin: PAL.tan, sleeve: 0 }));
    if (side < 0) { // lance, couched forward
      const lz = part(F, [0, -5, 0], [-22, 0, 0]);
      box(lz, [1.6, 44, 1.6], [-0.8, -10, -0.8], flat(['#3b2a1e', '#43301f', '#35261a']));
      box(lz, [3, 8, 3], [-1.5, 34, -1.5], metal(['#8a8a86', '#7b7b77', '#999993'], false));
      box(lz, [5, 1, 3], [-2.5, 33, -1.5], flat(PAL.rust));
    }
  }
  return root;
};
