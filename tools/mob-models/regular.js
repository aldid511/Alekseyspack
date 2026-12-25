// Regular infected: ordinary dead people, no blight. This is the only file to edit in this step.
import { MOBS } from './mobs.js';
import { box, part, humanoid, PAL, flat, dark, isRig } from './lib.js';

// Faces are drawn pixel by pixel on a 10x10 grid (finer than the body), copied from the approved drawings.
// . skin  l light  d shaded  D deep shade  b brow  k socket  e dull eye  r raw socket rim  n nose hole  m mouth  t tooth
// x dried blood  h hair. The last two rows belong to the jaw.
const ROWS = 10, JAW_ROWS = 2;
const FACES = {
  walker: ['hhhhhhhhhh', 'hhh.h..h.h', 'h..lll.l.h', '.ddl.ldd..', 'dbbb..bbbd', '.kek..kek.', 'drrrnnrrrd', 'D..dnnd..D', 'dD.mmmm.Dd', 'xd.xddx.dx'],
  runner: ['hhhhhhhhhh', 'hhh.h..hhh', 'h.llllll.h', '.d.dddd.d.', '.bbb..bbb.', 'dkek..kekd', '.krk..krk.', 'dD.dnnd.Dd', 'DD.mtmt.DD', 'Dd.dDDd.dD'],
  brute: ['hhhhhhhhhh', 'h.hh...h.h', '..d.ddd...', '.lll..lll.', 'dbbbddbbbd', 'dkekddkekd', '.rrd..drr.', 'd..dnnd..d', 'D.mmmmmm.D', '.xmDddDmx.'],
  screamer: ['hhhhhhhhhh', 'hhhlllhhhh', 'hh.llll.hh', 'h.d.dd.d.h', 'hbbb..bbbh', 'hkek..kekh', 'hrrkddkrrh', 'Dd.dnnd.dD', 'xtmtmmtmtx', 'dxdxddxdxd'],
};
const deadHead = o => (f, W, H, P) => {
  const pal = o.pal, dk = dark(pal, 0.8), dd = dark(pal, 0.6), lt = dark(pal, 1.1), hair = o.hair;
  P.noise(pal);
  for (let i = 0; i < W * H / 7; i++) P.set(P.r() * W, P.r() * H, P.pick(dk));
  if (f === 'front') {
    const key = {
      l: lt, d: dk, D: dd, b: o.brow || dark(pal, 0.45), k: ['#17110f', '#1c1512'], e: ['#c9c5b4', '#d3cfbe'], r: ['#2a1c19', '#33221e'],
      n: ['#46302a', '#3b2822'], m: ['#1c0d0c', '#241110'], t: ['#b5ad93', '#a39b83'], x: ['#5a3029', '#4e2923'], h: hair,
    };
    FACES[o.face].forEach((row, y) => [...row].forEach((c, x) => { if (key[c]) P.set(x, y, P.pick(key[c])); }));
    return;
  }
  if (f === 'bottom') { for (let i = 0; i < W * H / 3; i++) P.set(P.r() * W, P.r() * H, P.pick(dd)); return; }
  if (f === 'top') { P.noise(hair); if (o.hairStyle === 'buzz') for (let i = 0; i < W * H / 5; i++) P.set(P.r() * W, P.r() * H, P.pick(dk)); return; }
  // sides and back: hair with a ragged edge, an ear with a dark hollow
  const rows = { short: 7, buzz: 5, long: H }[o.hairStyle];
  if (f === 'back') { for (let x = 0; x < W; x++) P.noise(hair, x, 0, 1, rows + (P.r() < 0.5 ? 1 : 0)); return; }
  const fromFront = x => f === 'right' ? x : W - 1 - x; // 0 at the face
  for (let x = 0; x < W; x++) {
    const z = fromFront(x), n = z < 3 ? 2 : z < 5 ? 3 : rows;
    P.noise(hair, x, 0, 1, Math.min(H, n + (P.r() < 0.4 ? 1 : 0)));
    if (z < 3) P.set(x, 7, P.pick(dd)); // hollow cheek
    if (z === 4 || z === 5) { P.set(x, 5, P.pick(z === 5 ? dd : pal)); P.set(x, 6, P.pick(z === 5 ? dd : dk)); }
  }
};

/** humanoid() with a face from FACES. The lower part of the head is the jaw, so the mouth really opens. */
const dead = (s, o) => {
  const ho = { pal: o.skin, ...o.headOpts }, paint = deadHead(ho);
  const m = humanoid(s, { ...o, headPaint: paint });
  const [w, h, d] = m.hs, jawH = h * JAW_ROWS / ROWS, seed = 9000 + Object.keys(FACES).indexOf(ho.face);
  m.head.remove(m.headBox);
  const mouth = ['#1c0d0c', '#241110', '#2c1513'];
  const upper = (f, W, H, P) => f === 'bottom' ? P.noise(mouth) : paint(f, W, H, P);
  const lower = (f, W, H, P) => { if (f === 'top') { P.noise(mouth); for (let x = 1; x < W; x += 2) P.set(x, H - 1, '#a39b83'); } else paint(f, W, H, P); };
  m.headBox = box(m.head, [w, h - jawH, d], [-w / 2, jawH, -d / 2], upper, { tex: [10, ROWS - JAW_ROWS, 10], slice: { h: ROWS, y0: 0, seed } });
  const jaw = part(m.head, [0, jawH, -d / 2 + 1]); jaw.name = 'jaw';
  m.jaw = jaw;
  // gums inside the closed head: they fill the gap when the mouth opens
  if (!o.ownJaw) box(jaw, [w - 1.2, 2.8, d - 1.4], [-(w - 1.2) / 2, -0.3, -0.6], flat(mouth));
  if (!o.ownJaw) box(jaw, [w, jawH, d], [-w / 2, -jawH, -1], lower, { tex: [10, JAW_ROWS, 10], slice: { h: ROWS, y0: ROWS - JAW_ROWS, seed } });
  return m;
};

// 1. Regular walker: ordinary dead civilian in dirty button-up shirt & worn jeans
MOBS.regular_walker = s => {
  const walkerSkin = ['#9d9d90', '#a7a699', '#929285', '#a09a8e', '#8a8a7e'];
  const shirt = ['#a4a8ab', '#adb1b4', '#9a9ea1', '#919598'];
  const shirtDirty = ['#7e8284', '#74787a', '#878988'];
  const hair = ['#2c2721', '#352f28', '#24201b', '#3c352d'];

  const m = dead(s, {
    skin: walkerSkin, hunch: 12, headRot: [-4, 8, 0], headFwd: 1,
    armRot: side => side < 0 ? [-55, 6, 8] : [-14, 0, -8],
    legRot: side => [side * 12, 0, side * 2],
    rigArmRot: side => side < 0 ? [-40, 6, 8] : [-20, -4, -8],
    headOpts: { face: 'walker', hair, hairStyle: 'short' },
    torsoPaint: (f, W, H, P) => {
      P.noise(shirt);
      for (let i = 0; i < W * H / 5; i++) P.set(P.r() * W, P.r() * H, P.pick(shirtDirty));
      if (f === 'front') {
        // Open collar & center button placket
        P.rect(3, 0, 2, 2, P.pick(walkerSkin));
        P.set(2, 0, '#6e7275'); P.set(5, 0, '#6e7275');
        for (let y = 2; y < H - 1; y++) {
          P.set(3, y, y % 2 === 0 ? '#505356' : '#727679');
        }
        // Subtle dried blood near collar & lower hem
        P.set(2, 1, '#582924'); P.set(5, 1, '#4d231f'); P.set(5, 2, '#602f29');
        P.set(1, H - 2, '#542823'); P.set(6, H - 2, '#4d231f');
      }
      if (f === 'back') {
        for (let i = 0; i < 6; i++) {
          const x = 1 + ((P.r() * (W - 2)) | 0), y = 2 + ((P.r() * (H - 4)) | 0);
          P.rect(x, y, 2, 1, P.pick(shirtDirty));
        }
        P.set(W - 2, H - 3, '#542823');
      }
      // Dark belt/waistband at bottom hem
      if (f !== 'top' && f !== 'bottom') {
        P.rect(0, H - 1, W, 1, '#2b2723');
        if (f === 'front') P.rect(3, H - 1, 2, 1, '#686b6e');
      }
    },
    armPaint: () => (f, W, H, P) => {
      P.noise(walkerSkin);
      for (let i = 0; i < W * H / 6; i++) P.set(P.r() * W, P.r() * H, P.pick(dark(walkerSkin, 0.78)));
      // Short rolled shirt sleeve (top 5 rows)
      if (f !== 'bottom') {
        if (f === 'top') P.noise(shirt);
        else {
          P.noise(shirt, 0, 0, W, 5);
          for (let i = 0; i < 4; i++) P.set(P.r() * W, P.r() * 4, P.pick(shirtDirty));
          P.rect(0, 4, W, 1, '#b6babc');
          P.rect(0, 5, W, 1, '#6d7174');
        }
      }
      // Grimy darkened hands
      if (f !== 'top') {
        P.noise(['#4d4a42', '#444139', '#555148'], 0, H - 2, W, 2);
      }
    },
    legPaint: (f, W, H, P) => {
      P.noise(PAL.denim);
      for (let i = 0; i < W * H / 7; i++) P.set(P.r() * W, P.r() * H, P.pick(dark(PAL.denim, 0.8)));
      if (f === 'front') {
        P.noise(['#5c5244', '#4f483e', '#3d4554'], 1, 5, 2, 2);
      }
      if (f !== 'top' && f !== 'bottom') {
        P.rect(0, 0, W, 1, '#242e40');
        P.noise(['#423c34', '#38332c'], 0, H - 3, W, 1);
        P.noise(['#2b2621', '#24201c', '#332d27'], 0, H - 2, W, 2);
      }
    },
  });

  // Rolled sleeve cuffs
  for (const a of m.arms) {
    box(a, [4.3, 1.0, 4.3], [-2.15, -3.2, -2.15], flat(['#aeb2b5', '#a1a5a8', '#969a9d']));
  }
  return m;
};

// 2. Regular runner: gaunt emaciated sprinter in torn burgundy tank top, tattered shorts & one sneaker
MOBS.regular_runner = s => {
  const runnerSkin = ['#aaa294', '#b3ab9d', '#a0988a', '#a99c90', '#968e81'];
  const skinShadow = dark(runnerSkin, 0.74);
  const tank = ['#6e3235', '#78383c', '#622b2e', '#582528', '#7e3f43'];
  const shorts = ['#29313e', '#2f3847', '#232a36', '#354050'];
  const hair = ['#34261b', '#2b1f16', '#3e2e21', '#231912'];

  const m = dead(s, {
    bodyW: 6, bodyH: 12, bodyD: 3, armW: 3, armD: 3, armH: 13, legW: 3, legD: 3, legH: 13,
    skin: runnerSkin, hunch: 28, headRot: [-18, 0, 0], headFwd: 1.5, headS: [7, 7, 7],
    armRot: side => side < 0 ? [48, 0, 10] : [-36, 0, -10],
    legRot: side => side < 0 ? [-38, 0, 0] : [34, 0, 0],
    rigArmRot: side => [-36, 0, side * 8],
    headOpts: { face: 'runner', hair, hairStyle: 'short' },
    torsoPaint: (f, W, H, P) => {
      // Base gaunt skin (exposed upper chest/shoulders & bare lower waist)
      P.noise(runnerSkin);
      for (let i = 0; i < W * H / 5; i++) P.set(P.r() * W, P.r() * H, P.pick(skinShadow));
      if (f === 'front') {
        // Maroon athletic tank top: thin shoulder straps, scooped neckline, ragged torn hem
        P.noise(tank, 0, 2, W, 7);
        P.noise(tank, 0, 0, 1, 2);
        P.noise(tank, W - 1, 0, 1, 2);
        // Ragged torn hem along y=8..9
        for (let x = 0; x < W; x++) {
          if (x === 1 || x === 4) P.set(x, 8, P.pick(runnerSkin));
          if (x === 0 || x === 2 || x === 5) P.set(x, 9, P.pick(tank));
        }
        // Subtle worn grime & creases on tank
        for (let i = 0; i < 6; i++) P.set(P.r() * W, 2 + P.r() * 7, P.pick(dark(tank, 0.72)));
        // Gaunt hollow shading on exposed lower belly & collarbone
        P.set(2, 1, P.pick(skinShadow)); P.set(3, 1, P.pick(skinShadow));
        P.set(1, 10, P.pick(skinShadow)); P.set(4, 10, P.pick(skinShadow));
      } else if (f === 'back') {
        P.noise(tank, 0, 1, W, 8);
        P.noise(runnerSkin, 2, 0, 2, 2); // scooped back neck
        P.noise(tank, 0, 0, 2, 1); P.noise(tank, W - 2, 0, 2, 1);
        for (let x = 0; x < W; x++) {
          if (x === 2 || x === 5) P.set(x, 8, P.pick(runnerSkin));
          if (x === 1 || x === 3) P.set(x, 9, P.pick(tank));
        }
        for (let i = 0; i < 5; i++) P.set(P.r() * W, 2 + P.r() * 6, P.pick(dark(tank, 0.75)));
      } else if (f === 'left' || f === 'right') {
        // Bare armpit cutout at top, tank fabric mid-torso, bare waist below
        P.noise(tank, 0, 3, W, 6);
        if (P.r() < 0.6) P.set(1, 9, P.pick(tank));
      } else if (f === 'top') {
        P.noise(tank, 0, 0, 1, H); P.noise(tank, W - 1, 0, 1, H);
      }
    },
    armPaint: () => (f, W, H, P) => {
      // Completely bare gaunt sinewy arms (no sleeves)
      P.noise(runnerSkin);
      for (let i = 0; i < W * H / 5; i++) P.set(P.r() * W, P.r() * H, P.pick(skinShadow));
      if (f !== 'top' && f !== 'bottom') {
        // Elbow hollow shadow & dirty fingers
        P.rect(0, 6, W, 1, P.pick(skinShadow));
        P.noise(['#625d54', '#57524a', '#6c675d'], 0, H - 2, W, 2);
      }
    },
    legPaint: (f, W, H, P) => {
      // Bare gaunt legs with tattered dark athletic shorts on upper thighs
      P.noise(runnerSkin);
      for (let i = 0; i < W * H / 5; i++) P.set(P.r() * W, P.r() * H, P.pick(skinShadow));
      if (f !== 'bottom') {
        if (f === 'top') P.noise(shorts);
        else {
          P.noise(shorts, 0, 0, W, 5);
          P.rect(0, 0, W, 1, '#1d222c'); // waistband
          // Ragged torn short hem at row 5
          for (let x = 0; x < W; x++) if ((x + (f === 'front' ? 0 : 1)) % 2 === 0) P.set(x, 5, P.pick(shorts));
          // Gaunt knee shadow & dirty bare foot bottom
          P.set(1, 7, P.pick(skinShadow));
          P.noise(['#6d675d', '#625c53'], 0, H - 1, W, 1);
        }
      }
    },
  });

  // Scrawny forward-leaning neck bridging torso to head (attached to m.torso)
  box(m.torso, [3, 2.4, 2.6], [-1.5, 10.6, -1.1], flat(runnerSkin));

  // Asymmetric footwear: right leg has dirty white athletic sock + dark worn sneaker, left leg is barefoot
  const shinR = m.shins[0] || m.legs[0];
  const shinL = m.shins[1] || m.legs[1];
  const footY = m.shins[0] ? -(13 - Math.round(13 / 2)) : -13;
  // Dirty white athletic sock on right ankle
  box(shinR, [3.25, 2.4, 3.25], [-1.625, footY + 1.6, -1.625], (f, W, H, P) => {
    P.noise(['#b8b4a6', '#ada99b', '#c2beb0']);
    if (f !== 'top' && f !== 'bottom') P.rect(0, 0, W, 1, '#6e6a60');
  });
  // Worn dark running sneaker with pale dirty sole on right foot
  box(shinR, [3.4, 1.9, 4.3], [-1.7, footY, -1.7], (f, W, H, P) => {
    P.noise(['#2b2622', '#332d28', '#24201c']);
    if (f !== 'top' && f !== 'bottom') P.rect(0, H - 1, W, 1, '#b5b1a4');
    if (f === 'top') P.set(1, 2, '#9c988c');
  });
  // Bare foot extension on left foot
  box(shinL, [3.0, 1.1, 3.8], [-1.5, footY, -1.5], (f, W, H, P) => {
    P.noise(runnerSkin);
    if (f === 'front') for (let x = 0; x < W; x++) P.set(x, H - 1, P.pick(skinShadow));
  });

  return m;
};

// 3. Regular brute: massive dead construction worker in faded safety vest, tool belt & work boots
MOBS.regular_brute = s => {
  const bruteSkin = ['#9f978d', '#a89f95', '#958d83', '#a0948b', '#8b847a'];
  const skinBruise = ['#6e635a', '#635852', '#786c62'];
  const shirt = ['#4d4b46', '#56544e', '#44423d', '#3e3c38'];
  const vest = ['#946930', '#a17336', '#865e29', '#7b5524', '#aa7c3c'];
  const vestDirty = ['#6f4d22', '#64451e', '#7a5627'];
  const stripe = ['#bcb9ac', '#c7c4b7', '#aca99c', '#9c998c'];
  const belt = ['#3d2d20', '#463425', '#34261b'];
  const hair = ['#585046', '#4c453c', '#645b50', '#433d35'];

  const m = dead(s, {
    bodyW: 14, bodyH: 15, bodyD: 8, armW: 7, armH: 19, armD: 7, legW: 6, legH: 13, legD: 6,
    skin: bruteSkin, hunch: 20, headRot: [-12, 0, 0], headFwd: 2.5, headS: [8, 7, 8],
    armRot: side => side < 0 ? [-22, 0, -13] : [-38, 0, 13],
    legRot: side => [side * 8, 0, side * 3],
    rigArmRot: side => side < 0 ? [-24, 0, -12] : [-34, 0, 12],
    headOpts: { face: 'brute', hair, hairStyle: 'buzz', brow: ['#5a5349', '#514a41'] },
    torsoPaint: (f, W, H, P) => {
      // Dark worn work T-shirt underneath the open vest
      P.noise(shirt);
      for (let i = 0; i < W * H / 5; i++) P.set(P.r() * W, P.r() * H, P.pick(dark(shirt, 0.78)));
      if (f === 'front') {
        // Collar skin peek at top center
        P.noise(bruteSkin, 5, 0, 4, 2);
        // Grime/dirt across chest center
        for (let i = 0; i < 8; i++) P.set(4 + P.r() * 6, 3 + P.r() * 9, '#32302c');
      }
    },
    armPaint: () => (f, W, H, P) => {
      P.noise(bruteSkin);
      for (let i = 0; i < W * H / 5; i++) P.set(P.r() * W, P.r() * H, P.pick(dark(bruteSkin, 0.78)));
      for (let i = 0; i < 6; i++) P.rect((P.r() * (W - 1)) | 0, 7 + ((P.r() * (H - 9)) | 0), 2, 1, P.pick(skinBruise));
      // Torn dark charcoal short work-shirt sleeve (top 7 rows)
      if (f !== 'bottom') {
        if (f === 'top') P.noise(shirt);
        else {
          P.noise(shirt, 0, 0, W, 6);
          for (let i = 0; i < 8; i++) P.set(P.r() * W, P.r() * 6, P.pick(dark(shirt, 0.75)));
          for (let x = 0; x < W; x++) if (P.r() < 0.65) P.set(x, 6, P.pick(shirt));
        }
      }
      // Heavy bruised fists & knuckle lines at bottom
      if (f !== 'top') {
        P.rect(0, H - 4, W, 1, '#665d55');
        P.noise(['#7a6f66', '#6e645b', '#867b70'], 0, H - 3, W, 3);
        if (f === 'front' || f === 'left' || f === 'right') {
          P.rect(2, H - 2, 1, 2, '#4e463e');
          P.rect(4, H - 2, 1, 2, '#4e463e');
        }
      }
    },
    legPaint: (f, W, H, P) => {
      P.noise(PAL.denim);
      for (let i = 0; i < W * H / 6; i++) P.set(P.r() * W, P.r() * H, P.pick(dark(PAL.denim, 0.78)));
      // Torn worn knees exposing dead skin on front
      if (f === 'front') {
        P.rect(1, 4, 4, 3, '#222b3b');
        P.noise(bruteSkin, 2, 5, 2, 2);
        P.set(1, 5, '#4b5568'); P.set(4, 6, '#4b5568');
      }
      // Heavy dark brown work boots at bottom
      if (f !== 'top' && f !== 'bottom') {
        P.noise(['#4f4438', '#453b30'], 0, H - 4, W, 1);
        P.noise(['#3b2f24', '#33281f', '#44372a'], 0, H - 3, W, 2);
        P.noise(['#221c16', '#2a231c'], 0, H - 1, W, 1);
      }
    },
  });

  // Shoulders: the arms sit against the chest, and a thick slope of muscle under the shirt joins them to the neck
  m.arms.forEach((a, i) => {
    const side = i ? 1 : -1;
    a.position.x -= side * 1.6; a.position.y += 0.6;
    box(m.torso, [4.6, 5, 6.4], [side * 8.2 - 2.3, 9.4, -3.2], flat(shirt), { rot: [0, 0, -side * 14] });
  });
  // Sink head slightly between massive raised shoulders
  m.head.position.y -= 0.7;

  // Faded high-vis safety vest panels (all attached to m.torso)
  const vestPanelFront = isLeft => (f, W, H, P) => {
    P.noise(vest);
    for (let i = 0; i < W * H / 5; i++) P.set(P.r() * W, P.r() * H, P.pick(vestDirty));
    if (f === 'front') {
      // Vertical dirty reflective stripe + horizontal reflective band
      const sx = isLeft ? 1 : W - 3;
      P.noise(stripe, sx, 0, 2, H - 3);
      P.noise(stripe, 0, H - 4, W, 2);
      for (let i = 0; i < 4; i++) P.set(P.r() * W, H - 4 + (P.r() * 2), '#8d897c');
      // Ragged worn bottom edge
      for (let x = 0; x < W; x++) if ((x + (isLeft ? 1 : 0)) % 2 === 0) P.set(x, H - 1, '#00000000');
    } else if (f === 'left' || f === 'right') {
      P.noise(stripe, 0, H - 4, W, 2);
    }
  };
  // Front right & front left vest panels (open down the middle showing dark shirt)
  box(m.torso, [4.6, 11.4, 0.9], [-7.2, 3.6, 3.6], vestPanelFront(false));
  box(m.torso, [4.6, 11.4, 0.9], [2.6, 3.6, 3.6], vestPanelFront(true));
  // Back vest panel with twin vertical reflective stripes & horizontal cross band
  box(m.torso, [14.4, 11.6, 0.9], [-7.2, 3.4, -4.5], (f, W, H, P) => {
    P.noise(vest);
    for (let i = 0; i < W * H / 5; i++) P.set(P.r() * W, P.r() * H, P.pick(vestDirty));
    if (f === 'back') {
      P.noise(stripe, 2, 0, 2, H - 3);
      P.noise(stripe, W - 4, 0, 2, H - 3);
      P.noise(stripe, 0, H - 4, W, 2);
      // Grime scuffs across back
      for (let i = 0; i < 10; i++) P.set(P.r() * W, P.r() * H, P.pick(vestDirty));
      // Ragged hem
      for (let x = 0; x < W; x++) if (x % 3 === 1) P.set(x, H - 1, '#00000000');
    }
  });
  // Side vest wraps
  const vestSide = (f, W, H, P) => {
    P.noise(vest);
    for (let i = 0; i < W * H / 5; i++) P.set(P.r() * W, P.r() * H, P.pick(vestDirty));
    if (f === 'left' || f === 'right') P.noise(stripe, 0, H - 4, W, 2);
  };
  box(m.torso, [0.9, 10.2, 8.2], [-7.3, 4.0, -4.1], vestSide);
  box(m.torso, [0.9, 10.2, 8.2], [6.4, 4.0, -4.1], vestSide);
  // Thick raised vest shoulder straps framing the sunken head
  const vestShoulder = (f, W, H, P) => {
    P.noise(vest);
    if (f === 'top') P.noise(stripe, 1, 0, 2, H);
  };
  box(m.torso, [4.8, 1.1, 8.8], [-7.3, 14.4, -4.4], vestShoulder);
  box(m.torso, [4.8, 1.1, 8.8], [2.5, 14.4, -4.4], vestShoulder);

  // Heavy leather tool belt & hip utility pouches (attached to m.torso)
  box(m.torso, [14.6, 2.0, 8.6], [-7.3, 0.5, -4.3], (f, W, H, P) => {
    P.noise(belt);
    if (f === 'front') {
      P.rect(6, 0, 2, 2, '#6d7278');
      P.set(6, 0, '#858a90');
    }
  });
  // Front-left tool pouch + side hip pouches
  box(m.torso, [3.0, 3.4, 2.2], [3.6, -0.5, 3.6], (f, W, H, P) => {
    P.noise(belt);
    if (f === 'front') { P.rect(0, 1, W, 1, '#261b13'); P.set(1, 1, '#787d82'); }
  });
  box(m.torso, [1.8, 3.2, 3.6], [-8.0, -0.4, -1.8], flat(belt));
  box(m.torso, [1.8, 3.2, 3.6], [6.2, -0.4, -1.8], flat(belt));

  return m;
};

// 4. Regular screamer: tall gaunt woman in tattered faded dark blue dress, long dark hair & gaping jaw
MOBS.regular_screamer = s => {
  const screamerSkin = ['#aeaea1', '#b8b7ab', '#a3a396', '#b0a99d', '#99998d'];
  const skinShadow = dark(screamerSkin, 0.72);
  const dress = ['#344760', '#3d526f', '#2b3b52', '#455b7a', '#253347'];
  const dressDirty = ['#283340', '#37424f', '#464540'];
  const hair = ['#1e1b18', '#27231f', '#171513', '#2f2a24'];

  const m = dead(s, {
    bodyW: 7, bodyH: 14, bodyD: 3, armW: 3, armH: 16, armD: 3, legW: 3, legH: 15, legD: 3,
    skin: screamerSkin, hunch: -6, headRot: [-18, 0, 0], headFwd: 0, headS: [7, 8, 7],
    armRot: side => [-12, 0, side * 46],
    rigArmRot: side => [-10, 0, side * 24],
    legRot: side => [0, 0, side * 4],
    headOpts: { face: 'screamer', hair, hairStyle: 'long' },
    ownJaw: true,
    torsoPaint: (f, W, H, P) => {
      // Faded dark blue sleeveless dress bodice with pale scooped neckline
      P.noise(dress);
      for (let i = 0; i < W * H / 5; i++) P.set(P.r() * W, P.r() * H, P.pick(dressDirty));
      if (f === 'front') {
        // Gaunt pale collarbone & scooped neckline
        P.noise(screamerSkin, 1, 0, W - 2, 3);
        P.noise(screamerSkin, 2, 3, W - 4, 1);
        P.set(2, 1, P.pick(skinShadow)); P.set(4, 1, P.pick(skinShadow));
        // Subtle dried dark blood streaks below neck & grime on dress
        P.set(3, 2, '#4a1d1b'); P.set(3, 4, '#3d1918'); P.set(2, 5, '#461e1c');
        // Subtle pinched waist shading
        P.set(0, 8, '#1a2330'); P.set(W - 1, 8, '#1a2330');
        P.set(0, 9, '#1a2330'); P.set(W - 1, 9, '#1a2330');
      } else if (f === 'back') {
        P.noise(screamerSkin, 2, 0, W - 4, 2);
      } else if (f === 'left' || f === 'right') {
        P.noise(screamerSkin, 0, 0, W, 2);
      } else if (f === 'top') {
        P.noise(screamerSkin);
        P.noise(dress, 0, 0, 1, H); P.noise(dress, W - 1, 0, 1, H);
      }
    },
    armPaint: () => (f, W, H, P) => {
      // Long bare skeletal pale arms
      P.noise(screamerSkin);
      for (let i = 0; i < W * H / 5; i++) P.set(P.r() * W, P.r() * H, P.pick(skinShadow));
      if (f !== 'top' && f !== 'bottom') {
        P.rect(0, 7, W, 1, P.pick(skinShadow));
        P.noise(['#666158', '#59554d', '#736e64'], 0, H - 2, W, 2);
      }
    },
    legPaint: (f, W, H, P) => {
      // Pale bare legs below dark blue upper-thigh under-dress
      P.noise(screamerSkin);
      for (let i = 0; i < W * H / 5; i++) P.set(P.r() * W, P.r() * H, P.pick(skinShadow));
      if (f !== 'bottom') {
        if (f === 'top') P.noise(dress);
        else {
          P.noise(dress, 0, 0, W, 6);
          for (let x = 0; x < W; x++) if (x % 2 === 0) P.set(x, 6, P.pick(dress));
          // Dirty bare feet at bottom
          P.noise(['#6d685e', '#5e5950'], 0, H - 1, W, 1);
        }
      }
    },
  });

  // Jaw torn wide open: the piece hangs low even at rest, strips of cheek hold it, the throat is dark behind it
  const jawOpen = part(m.jaw, [0, 0, 0], [30, 0, 0]);
  box(jawOpen, [6.2, 1.8, 6.2], [-3.1, -2.2, -0.4], (f, W, H, P) => {
    P.noise(screamerSkin);
    for (let i = 0; i < W * H / 4; i++) P.set(P.r() * W, P.r() * H, P.pick(skinShadow));
    if (f === 'top') { P.noise(['#2a0f0e', '#1a0808', '#351412']); for (let x = 1; x < W - 1; x += 2) P.set(x, H - 1, '#b5ad93'); }
    if (f === 'front') for (let x = 0; x < W; x++) P.set(x, 0, P.pick(x % 2 ? ['#b5ad93', '#a39b83'] : ['#4e2320', '#5a2a26']));
    if (f === 'left' || f === 'right') for (let x = 0; x < W; x++) if (P.r() < 0.6) P.set(x, 0, '#4e2320');
  }, { tex: [7, 2, 7] });
  box(m.head, [5.6, 3.0, 4.2], [-2.8, -1.3, -2.4], flat(['#1a0808', '#240d0c', '#120505']));
  for (const x of [-3.3, 2.7]) box(m.head, [0.6, 2.6, 2.2], [x, -0.9, -1.4], flat(['#6a3a33', '#5a2f2a', '#7d5a50']));

  // Long dark matted hair: top layer, hanging back curtain & framing side locks (all attached to m.head)
  box(m.head, [7.6, 14.2, 1.8], [-3.8, -6.2, -4.4], (f, W, H, P) => {
    P.noise(hair);
    if (f === 'front' || f === 'back') {
      for (let x = 0; x < W; x++) {
        const cut = (x % 3 === 0) ? 2 : (x % 2 === 0 ? 1 : 0);
        if (cut > 0) P.rect(x, H - cut, 1, cut, '#00000000');
      }
    }
  });
  const sideHair = (f, W, H, P) => {
    P.noise(hair);
    if (f === 'left' || f === 'right') {
      P.set(0, H - 1, '#00000000');
      P.set(W - 1, H - 2, '#00000000'); P.set(W - 1, H - 1, '#00000000');
    }
  };
  box(m.head, [0.8, 10.6, 2.4], [-3.9, -2.6, -3.2], sideHair);
  box(m.head, [0.8, 10.6, 2.4], [3.1, -2.6, -3.2], sideHair);

  // Tattered faded dark blue dress skirt panels (attached to m.torso)
  const skirtPaint = isFront => (f, W, H, P) => {
    P.noise(dress);
    for (let i = 0; i < W * H / 4; i++) P.set(P.r() * W, P.r() * H, P.pick(dressDirty));
    // Subtle grime & muted dried blood toward hem
    for (let i = 0; i < 2; i++) P.set(P.r() * W, H - 4 + P.r() * 3, '#3f2225');
    if (f === 'front' || f === 'back') {
      // Ragged torn hem & center front slit
      for (let x = 0; x < W; x++) {
        const t = ((x * 3 + (isFront ? 1 : 2)) % 4 === 0) ? 2 : (x % 2 === 0 ? 1 : 0);
        if (t > 0) P.rect(x, H - t, 1, t, '#00000000');
      }
      if (isFront && W >= 5) {
        const mid = Math.floor(W / 2);
        P.rect(mid, H - 5, 1, 5, '#00000000');
      }
    }
  };
  // The skirt hangs from the hips in its own bones, so the legs never poke through: front and back follow whichever
  // leg is in front or behind (gen_blighted.py moves them), each side panel moves with its own leg.
  const hip = m.legs[0].position.y;
  const front = part(m.root, [0, hip + 1, 1.5], [-4, 0, 0]); front.name = 'skirt_f';
  const back = part(m.root, [0, hip + 1, -1.5], [6, 0, 0]); back.name = 'skirt_b';
  box(front, [7.6, 10.4, 0.7], [-3.8, -10.4, 0], skirtPaint(true));
  box(back, [7.6, 10.4, 0.7], [-3.8, -10.4, -0.7], skirtPaint(false));
  m.legs.forEach((L, i) => {
    const side = i ? 1 : -1;
    box(L, [0.7, 9.6, 3.9], [side * 1.95 - 0.35, -8.8, -1.95], skirtPaint(false));
  });

  return m;
};
