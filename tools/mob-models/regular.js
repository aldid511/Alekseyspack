// Regular infected: ordinary dead people, no blight. This is the only file to edit in this step.
import { MOBS } from './mobs.js';
import { box, part, humanoid, PAL, flat, head, faceGeo, dark } from './lib.js';

// Shared dull-eye face painter for regular infected (no glow, no blight).
const deadHead = o => (f, W, H, P) => {
  const pal = o.pal || PAL.skin, dk = dark(pal, 0.72), dd = dark(pal, 0.45);
  // Base head (uses near-black eye so lib.js head() does not add visible glow)
  head({ ...o, hair: null, eye: '#080808' })(f, W, H, P);

  // Re-paint front face for crisp deep sockets + dull milky eyes (centered for both 7px and 8px heads)
  if (f === 'front') {
    const cx = Math.floor(W / 2), ey = o.eyeY ?? Math.round(H * 0.4);
    const lx = W === 7 ? 1 : cx - 3;
    const rx = W === 7 ? 4 : cx + 1;
    // Repaint lower face cleanly so socket/mouth proportions are crisp
    P.noise(pal, 0, Math.max(0, ey - 1), W, H - Math.max(0, ey - 1));
    for (let i = 0; i < W * 2; i++) P.set(P.r() * W, ey + P.r() * (H - ey), P.pick(dk));
    // Heavy brow shadow
    for (let x = 0; x < W; x++) P.set(x, ey - 2, P.pick(dk));
    P.set(lx, ey - 1, P.pick(dd)); P.set(lx + 1, ey - 1, P.pick(dd));
    P.set(rx, ey - 1, P.pick(dd)); P.set(rx + 1, ey - 1, P.pick(dd));
    for (let x = lx + 2; x < rx; x++) P.set(x, ey - 1, P.pick(dk));
    // Deep sunken dark sockets (dark pit with subtle cheek shadow below so dull milky eye reads clearly)
    P.rect(lx, ey, 2, 1, '#0d0b09');
    P.rect(rx, ey, 2, 1, '#0d0b09');
    P.set(lx, ey + 1, P.pick(dd)); P.set(lx + 1, ey + 1, P.pick(dk));
    P.set(rx, ey + 1, P.pick(dk)); P.set(rx + 1, ey + 1, P.pick(dd));
    // Dull milky dead eyes (unlit, pale cataract grey-white)
    P.set(lx + 1, ey, '#dfdacc');
    P.set(rx, ey, '#d2cdbd');
    // Rotted dark nose cavity
    if (W === 7) {
      P.set(3, ey + 1, P.pick(dk)); P.set(3, ey + 2, '#17120e');
    } else {
      P.set(cx - 1, ey + 1, P.pick(dk)); P.set(cx, ey + 1, P.pick(dk));
      P.set(cx - 1, ey + 2, '#17120e'); P.set(cx, ey + 2, '#17120e');
    }
    // Subtle cheek hollows
    P.set(0, ey + 2, P.pick(dk)); P.set(W - 1, ey + 2, P.pick(dk));
    // Grim mouth aligned to bottom of head so faceGeo jaw connects cleanly as one mouth
    if (!o.noJaw && !o.customMouth) {
      const mx0 = W === 7 ? 2 : cx - 2;
      const mw = W === 7 ? 3 : 4;
      const my = H >= 8 ? H - 2 : H - 1;
      P.rect(mx0, my, mw, H - my, '#18110f');
      for (let x = mx0; x < mx0 + mw; x += 2) P.set(x, my, PAL.bone[3]);
      if (o.chinGrime) {
        P.set(mx0 - 1, H - 1, '#4a2621');
        P.set(mx0 + mw, H - 1, '#4a2621');
      }
    }
    if (o.frontExtra) o.frontExtra(W, H, P, ey, dk, dd);
  }

  // Hair styles (proper coverage on top, back, sides, and ragged hairline)
  if (o.hair && f !== 'bottom') {
    const style = o.hairStyle || 'short';
    if (f === 'top') {
      P.noise(o.hair);
      if (style === 'buzz') {
        for (let i = 0; i < W * H / 4; i++) P.set(P.r() * W, P.r() * H, P.pick(dk));
      }
    } else if (f === 'back') {
      const rows = style === 'long' ? H : style === 'buzz' ? Math.round(H * 0.6) : H - 2;
      P.noise(o.hair, 0, 0, W, rows);
      for (let x = 0; x < W; x++) if (P.r() < 0.55) P.set(x, rows, P.pick(o.hair));
    } else if (f === 'left' || f === 'right') {
      const topRows = style === 'long' ? H - 1 : style === 'buzz' ? 2 : 3;
      P.noise(o.hair, 0, 0, W, topRows);
      // In Three.js BoxGeometry: right (+x) has back (-z) on the RIGHT (u near W), left (-x) has back (-z) on the LEFT (u near 0)
      const backColW = Math.ceil(W * 0.6);
      const backColStart = f === 'right' ? W - backColW : 0;
      const sideH = style === 'long' ? H : style === 'buzz' ? Math.round(H * 0.55) : H - 2;
      P.noise(o.hair, backColStart, 0, backColW, sideH);
      const edgeX = f === 'right' ? backColStart - 1 : backColW;
      for (let y = 0; y < sideH; y++) if (P.r() < 0.5) P.set(edgeX, y, P.pick(o.hair));
    } else if (f === 'front') {
      if (style === 'short') {
        P.noise(o.hair, 0, 0, W, 1);
        for (let x = 0; x < W; x++) if (P.r() < 0.45) P.set(x, 1, P.pick(o.hair));
        P.set(0, 1, P.pick(o.hair)); P.set(W - 1, 1, P.pick(o.hair));
      } else if (style === 'buzz') {
        for (let x = 0; x < W; x++) if (P.r() < 0.65) P.set(x, 0, P.pick(o.hair));
      } else if (style === 'long') {
        P.noise(o.hair, 0, 0, W, 1);
        P.set(0, 1, P.pick(o.hair)); P.set(W - 1, 1, P.pick(o.hair));
        P.set(0, 2, P.pick(o.hair)); P.set(W - 1, 2, P.pick(o.hair));
        P.set(1, 1, P.pick(o.hair)); P.set(W - 2, 1, P.pick(o.hair));
      }
    }
  }
};

const dead = (s, o) => { // humanoid() with that face
  const ho = { pal: o.skin || PAL.skin, ...o.headOpts };
  const m = humanoid(s, { ...o, headPaint: deadHead(ho) });
  faceGeo(m.head, m.hs, ho.pal, ho);
  return m;
};

// 1. Regular walker: ordinary dead civilian in dirty button-up shirt & worn jeans
MOBS.regular_walker = s => {
  const walkerSkin = ['#8e8879', '#857f71', '#969081', '#7d776a', '#8b8577'];
  const shirt = ['#a4a8ab', '#adb1b4', '#9a9ea1', '#919598'];
  const shirtDirty = ['#7e8284', '#74787a', '#878988'];
  const hair = ['#2c2721', '#352f28', '#24201b', '#3c352d'];

  const m = dead(s, {
    skin: walkerSkin, hunch: 12, headRot: [-4, 8, 0], headFwd: 1,
    armRot: side => side < 0 ? [-55, 6, 8] : [-14, 0, -8],
    legRot: side => [side * 12, 0, side * 2],
    rigArmRot: side => side < 0 ? [-40, 6, 8] : [-20, -4, -8],
    headOpts: { hair, hairStyle: 'short', chinGrime: true },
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

  // Subtle messy hair top layer & rolled sleeve cuffs (attached to m.head and m.arms)
  box(m.head, [8.3, 1.0, 8.3], [-4.15, 7.2, -4.15], (f, W, H, P) => {
    P.noise(hair);
    if (f === 'front') {
      for (let x = 0; x < W; x++) if (x % 3 === 1) P.set(x, 0, '#00000000');
    }
  });
  for (const a of m.arms) {
    box(a, [4.3, 1.0, 4.3], [-2.15, -3.2, -2.15], flat(['#aeb2b5', '#a1a5a8', '#969a9d']));
  }
  return m;
};

// 2. Regular runner: gaunt emaciated sprinter in torn burgundy tank top, tattered shorts & one sneaker
MOBS.regular_runner = s => {
  const runnerSkin = ['#a2927a', '#998971', '#ab9b83', '#8e7f68', '#9c8c74'];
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
    headOpts: { hair, hairStyle: 'short', eyeY: 2 },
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
        P.noise(['#665b4c', '#594f42', '#706554'], 0, H - 2, W, 2);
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
          P.noise(['#7a6d5a', '#6d6150'], 0, H - 1, W, 1);
        }
      }
    },
  });

  // Scrawny forward-leaning neck bridging torso to head (attached to m.torso)
  box(m.torso, [3, 2.4, 2.6], [-1.5, 10.6, -1.1], flat(runnerSkin));

  // Messy tousled hair tuft cap on top of head (attached to m.head)
  box(m.head, [7.3, 0.9, 7.3], [-3.65, 6.3, -3.65], (f, W, H, P) => {
    P.noise(hair);
    if (f === 'front') {
      for (let x = 0; x < W; x++) if (x === 2 || x === 5) P.set(x, 0, '#00000000');
    }
  });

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
  const bruteSkin = ['#9a9085', '#90867b', '#a3998e', '#847b70', '#948b80'];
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
    headOpts: { hair, hairStyle: 'buzz', eyeY: 2, chinGrime: true },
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
  const screamerSkin = ['#b0aca0', '#a6a296', '#b8b4a8', '#9c988c', '#aaa69a'];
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
    headOpts: {
      hair, hairStyle: 'long', eyeY: 3, noJaw: true, customMouth: true,
      frontExtra: (W, H, P, ey) => {
        // Deep gaping upper mouth cavity with uneven teeth & dried blood stains
        P.rect(1, H - 2, W - 2, 2, '#100606');
        P.set(1, H - 2, PAL.bone[2]); P.set(3, H - 2, PAL.bone[1]); P.set(5, H - 2, PAL.bone[3]);
        P.set(1, H - 1, '#3b1514'); P.set(5, H - 1, '#3b1514');
        // Dark gaunt hollows beneath eyes
        P.set(1, ey + 1, '#2a2622'); P.set(5, ey + 1, '#2a2622');
      },
    },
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

  // Unhinged gaping lower jaw (attached to 'jaw' bone in rig mode or m.head in sketch mode)
  const jawPivot = m.head.getObjectByName('jaw') || part(m.head, [0, 0, -2.5]);
  const jawOpen = part(jawPivot, [0, 0, 0], [22, 0, 0]);
  box(jawOpen, [5.4, 1.8, 5.8], [-2.7, -2.2, 0.1], (f, W, H, P) => {
    P.noise(screamerSkin);
    for (let i = 0; i < W * H / 5; i++) P.set(P.r() * W, P.r() * H, P.pick(skinShadow));
    if (f === 'top') {
      P.rect(0, 0, W, H, '#120606');
      P.set(1, H - 1, PAL.bone[1]); P.set(3, H - 1, PAL.bone[2]);
    }
    if (f === 'front') {
      P.rect(0, 0, W, 1, '#3b1514');
      P.set(1, 0, PAL.bone[1]); P.set(3, 0, PAL.bone[3]); P.set(4, 0, PAL.bone[2]);
    }
  });
  // Dark mouth/throat interior behind the gaping jaw
  box(m.head, [4.6, 2.2, 3.6], [-2.3, -1.6, -0.8], flat(['#100606', '#170808']));

  // Long dark matted hair: top layer, hanging back curtain & framing side locks (all attached to m.head)
  box(m.head, [7.4, 0.9, 7.4], [-3.7, 7.3, -3.7], flat(hair));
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
  box(m.torso, [7.4, 10.2, 0.7], [-3.7, -8.8, 1.3], skirtPaint(true), { rot: [-7, 0, 0] });
  box(m.torso, [7.4, 10.2, 0.7], [-3.7, -8.8, -2.0], skirtPaint(false), { rot: [9, 0, 0] });
  box(m.torso, [0.7, 9.5, 3.8], [-3.9, -8.1, -1.9], skirtPaint(false), { rot: [0, 0, -6] });
  box(m.torso, [0.7, 9.5, 3.8], [3.2, -8.1, -1.9], skirtPaint(false), { rot: [0, 0, 6] });

  return m;
};
