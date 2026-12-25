// Regular infected: ordinary dead people, no blight. This is the only file to edit in this step.
import { MOBS } from './mobs.js';
import { box, part, humanoid, PAL, flat, head, faceGeo, dark } from './lib.js';

// Face with dull, milky eyes instead of the blighted's glowing ones. Use it for every regular zombie.
const deadHead = o => (f, W, H, P) => {
  head({ ...o, eye: '#080808' })(f, W, H, P);
  if (f === 'front') { const cx = Math.floor(W / 2), ey = o.eyeY ?? Math.round(H * 0.4); P.set(cx - 2, ey, '#b9b49c'); P.set(cx + 1, ey, '#a39e88'); }
};
const dead = (s, o) => { // humanoid() with that face
  const ho = { pal: o.skin || PAL.skin, ...o.headOpts };
  const m = humanoid(s, { ...o, headPaint: deadHead(ho) });
  faceGeo(m.head, m.hs, ho.pal, ho);
  return m;
};

// Finished example. Improve it if the concept art calls for it.
MOBS.regular_walker = s => dead(s, {
  skin: PAL.skinPale, hunch: 12, headRot: [-4, 10, 0], headFwd: 1,
  armRot: side => side < 0 ? [-55, 6, 8] : [-12, 0, -8],
  legRot: side => [side * 12, 0, side * 2],
  rigArmRot: side => side < 0 ? [-40, 6, 8] : [-20, -4, -8],
  headOpts: { hair: ['#3a2c1e', '#43331f', '#2f2418'] },
  torsoOpts: { cloth: ['#6d7a86', '#75828e', '#65717d'], tears: 1, blood: 8 },
  armOpts: { cloth: ['#6d7a86', '#75828e', '#65717d'] },
  legOpts: { cloth: PAL.denim },
});

// To do: MOBS.regular_runner, MOBS.regular_brute, MOBS.regular_screamer
