// Square snow globe, animated. LISA.build() once, then LISA.render(from, to) writes frames/f_NNN.png.
// Every motion is a function of t that repeats after LEN seconds.
var LISA = (function () {
  const fs = require('fs');
  const DIR = '/home/emppu/Projects/Minecraft Datapacks/mods/LetItSnow/dev/icon/';
  const FPS = 60, LEN = 4, H = 50, AUR = 48;
  const CAM_POS = [0, 60, 104], CAM_TARGET = [0, 16, 0];
  const PITCH = -Math.atan2(44, 104) * 180 / Math.PI, RAD = Math.PI / 180;
  const O = new THREE.Vector3(...CAM_TARGET);
  const tex = {};
  function load() {
    Texture.all.slice().forEach(t => t.remove(true));
    for (const f of fs.readdirSync(DIR + 'sprites').filter(f => f.endsWith('.png') && !/^(aur_|globe|skin)/.test(f)))
      tex[f.slice(0, -4)] = new Texture({ name: f }).fromDataURL('data:image/png;base64,' + fs.readFileSync(DIR + 'sprites/' + f).toString('base64')).add(false);
    return Object.keys(tex).length;
  }
  function group(name, origin, parent, rotation) { const g = new Group({ name, origin, rotation: rotation || [0, 0, 0] }); g.addTo(parent); g.init(); return g; }
  function cube(from, to, parent, faces) {
    const c = new Cube({ name: 'c', from, to, box_uv: false }); c.addTo(parent); c.init();
    for (const f in c.faces) c.faces[f].extend(faces[f] ? { texture: tex[faces[f][0]].uuid, uv: faces[f][1] } : { texture: null });
    return c;
  }
  function box(from, to, r, spec) {
    const [w, h, d] = [0, 1, 2].map(i => to[i] - from[i]);
    const dims = { south: [w, h], west: [d, h], up: [w, d] }, faces = {};
    for (const f in dims) {
      let n = f === 'up' ? (spec.top || spec.all) : f === 'south' ? (spec.front || spec.side || spec.all) : (spec.side || spec.all);
      if (!n || !dims[f][0] || !dims[f][1]) continue;
      faces[f] = [n + (f === 'west' ? '_l' : f === 'south' ? '_r' : ''), [0, 0, dims[f][0], dims[f][1]]];
    }
    return cube(from, to, r, faces);
  }
  const south = (r, x0, x1, y0, y1, z, t) => cube([x0, y0, z], [x1, y1, z], r, { south: [t, [0, 0, x1 - x0, y1 - y0]] });
  const west = (r, z0, z1, y0, y1, x, t) => cube([x, y0, z0], [x, y1, z1], r, { west: [t, [0, 0, z1 - z0, y1 - y0]] });
  function skirt(name, x0, x1, z0, z1, y, h, r) { south(r, x0, x1, y - h, y + 0.25, z1 + 0.2, name + '_r'); west(r, z0, z1, y - h, y + 0.25, x0 - 0.2, name + '_l'); }
  function cap(x0, x1, z0, z1, y, h, r, drop) { box([x0, y, z0], [x1, y + h, z1], r, { all: 'snow' }); skirt('hem', x0, x1, z0, z1, y, drop, r); }

  function stand(r) {
    box([-24, -12, -24], [24, -9, 24], r, { all: 'plinth' });
    box([-25, -13.5, -25], [25, -12, 25], r, { all: 'gold' });
    box([-22, -9, -22], [22, -3, 22], r, { all: 'board' });
    box([-23, -3, -23], [23, 0, 23], r, { all: 'gold' });
    for (const [x, z] of [[-23, 20], [-23, -23], [20, 20]]) box([x, -9, z], [x + 3, -3, z + 3], r, { all: 'gold' });
    south(r, -5, 4, -9, -3, 22.3, 'emblem_r'); west(r, -4, 5, -9, -3, -22.3, 'emblem_l');
    box([-23, 0, 20.5], [-12, 1.2, 23], r, { all: 'snow' }); skirt('icicles', -23, -12, 20.5, 23, 0, 5, r);
    box([-23, 0, 14], [-20.5, 1.2, 20.5], r, { all: 'snow' });
    box([15, 0, 21], [23, 1.2, 23], r, { all: 'snow' }); south(r, 15, 23, -4, 0.2, 23.4, 'icicles_r');
  }
  const CHIMNEY = [6, 28.5, 3];   // mouth, in turned coordinates
  function cabin(r) {
    box([-7, 2, -3], [9, 13, 10], r, { all: 'planks' });
    for (const [x, z] of [[-8, 9], [8, 9], [-8, -4]]) box([x, 2, z], [x + 2, 13, z + 2], r, { all: 'log' });
    south(r, -4, 1, 2, 11, 11.1, 'door_r'); south(r, 2.5, 8.5, 4, 10, 11.1, 'lit_r'); west(r, 0, 6, 4, 10, -8.1, 'lit_l');
    for (const [i, z0, z1] of [[0, -6, 13], [1, -2, 9]]) {
      const y = 13 + i * 3.5;
      box([-7, y, z0 + 2], [9, y + 1.5, z1 - 2], r, { all: 'planks' });
      box([-9, y + 1, z0], [11, y + 2, z1], r, { all: 'roofwood' });
      cap(-9, 11, z0, z1, y + 2, 1.8, r, 1.5);
    }
    skirt('icicles', -9, 11, -6, 13, 14, 3, r);
    box([1.5, 4, 11], [9, 5, 12.5], r, { all: 'snow' }); box([-9, 4, -0.5], [-8, 5, 6.5], r, { all: 'snow' });
    cap(-9, 11, 1.5, 5.5, 20.3, 1.5, r, 1);
    // chimney: brick shaft, stone lip, dark mouth, snow on the back rim
    box([4, 17, 1], [8, 27, 5], r, { all: 'brick' });
    box([3, 27, 0], [9, 28.5, 6], r, { all: 'stone' });
    box([4.5, 28.5, 1.5], [7.5, 28.7, 4.5], r, { all: 'soot' });
    box([7.5, 28.5, 0], [9, 29.5, 6], r, { all: 'snow' }); box([3, 28.5, 0], [7.5, 29.5, 1.5], r, { all: 'snow' });
  }
  const A = {};   // moving parts
  function part(name, origin, parent) { return (A[name] = group(name, origin, parent)); }
  function spruce(r) {
    const cx = -10, cz = -10.5;
    box([cx - 1.5, 2, cz - 1.5], [cx + 1.5, 8, cz + 1.5], r, { all: 'log' });
    let y = 7;
    for (const w of [9, 7, 5, 3]) {
      for (const [a, b] of w > 3 ? [[w, w - 2], [w - 2, w]] : [[w, w]]) {
        box([cx - a, y, cz - b], [cx + a, y + 4.5, cz + b], r, { all: 'needles' });
        cap(cx - a, cx + a, cz - b, cz + b, y + 4.5, 1.5, r, 1.5);
      }
      y += 6.5;
    }
    box([cx - 1, y - 0.5, cz - 1], [cx + 1, y + 2.5, cz + 1], r, { all: 'snow' });
    // the lump that slides off a branch
    box([-3, 0, -3], [3, 3.5, 3], part('clump', [0, 0, 0], r), { all: 'snow' });
    for (let i = 0; i < 10; i++) box([-1.2, -1.2, -1.2], [1.2, 1.2, 1.2], part('bit' + i, [0, 0, 0], r), { all: 'snow' });
  }
  function extras(r) {
    box([-15.5, 2, 3.5], [-14, 9, 5], r, { all: 'roofwood' });
    cube([-16.8, 9, 2.2], [-12.8, 13, 6.2], r, { south: ['lamp', [0, 0, 4, 4]], west: ['lamp', [0, 0, 4, 4]], up: ['lamp', [0, 0, 4, 4]] });
    box([-17.3, 13, 1.7], [-12.3, 14, 6.7], r, { all: 'snow' });
    box([4, 2, -20], [20, 4, -15], r, { all: 'snow' }); box([15, 2, -15], [20, 3, -9], r, { all: 'snow' });
    box([14, 2, 2], [20, 3.5, 7], r, { all: 'snow' }); box([11, 2, 12], [19, 3.5, 19], r, { all: 'snow' }); box([13, 3.5, 14], [17, 4.5, 18], r, { all: 'snow' });
    for (const z of [-3, 3]) { box([17, 2, z - 6], [19, 8, z - 4], r, { all: 'log' }); box([16.8, 8, z - 6.2], [19.2, 9, z - 3.8], r, { all: 'snow' }); }
    box([17.5, 5, -7], [18.5, 6, -1], r, { all: 'planks' });
  }
  function lid(r) {
    GLASS.length = 0; const before = Cube.all.length;
    GLASS.push(south(r, -20, 20, 0, H, 20.1, 'pane_r'), west(r, -20, 20, 0, H, -20.1, 'pane_l'), cube([-20, H, -20], [20, H, 20], r, { up: ['pane_t', [0, 0, 40, 40]] }));
    for (const [x0, x1, z0, z1] of [[-20.5, 20.5, -20.5, -18], [18, 20.5, -18, 18], [-20.5, -18, -18, 18], [-20.5, 20.5, 18, 20.5]])
      box([x0, H, z0], [x1, H + 1, z1], r, { all: 'snow' });
    for (const [x, z] of [[-20.7, -20.7], [14.7, -20.7], [14.7, 14.7], [-20.7, 14.7]]) box([x, H + 0.1, z], [x + 6, H + 1.6, z + 6], r, { all: 'snow' });
    south(r, -20.5, 20.5, H - 2, H + 0.1, 20.7, 'hem_r'); west(r, -20.5, 20.5, H - 2, H + 0.1, -20.7, 'hem_l');
    west(r, -20.5, -11, H - 6, H - 1.5, -20.8, 'icicles_l'); south(r, 11, 20.5, H - 6, H - 1.5, 20.8, 'icicles_r');
    // everything on the lid that is not at the far side
    FRONT.length = 0;
    Cube.all.slice(before).forEach(c => { if (!(c.to[0] >= 18 && c.from[0] >= 14) && !(c.to[2] <= -14)) FRONT.push(c); });
    GLASS.forEach(g => { const i = FRONT.indexOf(g); if (i >= 0) FRONT.splice(i, 1); });
  }
  // seeded, so every run makes the same snowfall
  const GLASS = [], FRONT = [];
  let seed = 7; const rnd = () => (seed = (seed * 16807) % 2147483647) / 2147483647;
  const FLAKES = [], PUFFS = 6;
  function build() {
    for (const k in tex) { const t = tex[k]; t.uv_width = t.img.naturalWidth; t.uv_height = t.img.naturalHeight; }
    Outliner.root.slice().forEach(n => n.remove(false));
    const root = group('root', [0, 0, 0]);
    const r = group('turn', [0, 0, 0], root, [0, 45, 0]);
    stand(r);
    for (let f = 0; f < AUR; f++) {
      const g = part('sky' + f, [0, 0, 0], r), n = String(f).padStart(2, '0');
      cube([-20, 0, -20], [20, H, -20], g, { south: ['au0_' + n, [0, 0, 40, H]] });
      cube([20, 0, -20], [20, H, 20], g, { west: ['au1_' + n, [0, 0, 40, H]] });
    }
    cube([-20, 2, -20], [20, 2, 20], r, { up: ['floor2', [0, 0, 40, 40]] });
    south(r, -20, 20, 0, 2, 20, 'snow_r'); west(r, -20, 20, 0, 2, -20, 'snow_l');
    cabin(r); spruce(r); extras(r);
    seed = 7; FLAKES.length = 0;
    for (let i = 0; i < 90; i++) {
      const s = i % 4 === 0 ? 1.3 : 0.8;
      FLAKES.push({ x: rnd() * 36 - 18, z: rnd() * 36 - 18, y: (i + rnd()) / 90, k: i % 5 === 0 ? 2 : 1, sway: rnd() * 6.28, lift: 0.3 + rnd() * 0.7 });
      cube([-s / 2, -s / 2, -s / 2], [s / 2, s / 2, s / 2], part('fl' + i, [0, 0, 0], r), { up: ['lamp', [1, 1, 2, 2]], south: ['snow', [0, 0, 1, 1]], west: ['snow', [0, 0, 1, 1]] });
      A['fl' + i].children[0].faces.up.extend({ texture: tex.snow.uuid, uv: [0, 0, 1, 1] });
    }
    lid(r);
    const screen = group('screen', O.toArray(), root, [PITCH, 0, 0]);
    for (let i = 0; i < PUFFS; i++) {
      const g = part('puff' + i, [0, 0, 0], screen);
      for (let f = 0; f < 8; f++) cube([-8, -8, 0], [8, 8, 0], part('puff' + i + '_' + f, [0, 0, 0], g), { south: ['smoke' + f, [0, 0, 16, 16]] });
    }
    Canvas.updateAll();
    // the glass is drawn last, so nothing behind it gets lost to draw order
    scene.traverse(o => { if (o.isMesh) o.renderOrder = 0; });
    GLASS.forEach(c => c.mesh.renderOrder = 30); FRONT.forEach(c => c.mesh.renderOrder = 30);
    for (let i = 0; i < PUFFS; i++) A['puff' + i].mesh.traverse(o => { o.renderOrder = 20; if (o.isMesh) { o.material.depthTest = false; o.frustumCulled = false; } });
    for (const k in A) A[k].base = A[k].mesh.position.clone();
    const p = Preview.selected; p.setProjectionMode(true);
    p.camera.position.set(...CAM_POS); p.controls.target.set(...CAM_TARGET); p.camera.lookAt(...CAM_TARGET);
    p.camera.zoom = 0.3; p.camera.updateProjectionMatrix(); p.controls.update();
    return Object.keys(A).length;
  }
  const clamp = v => Math.max(0, Math.min(1, v));
  const ease = v => { v = clamp(v); return v * v * (3 - 2 * v); };
  const ramp = (t, a, b) => clamp((t - a) / (b - a));
  const mod = (v, m) => ((v % m) + m) % m;
  const move = (n, x, y, z) => A[n].mesh.position.set(A[n].base.x + x, A[n].base.y + y, A[n].base.z + z);
  const scale = (n, s, sy) => { A[n].mesh.scale.set(s || 1e-5, (sy === undefined ? s : sy) || 1e-5, s || 1e-5); A[n].mesh.visible = s > 0.01; };
  const swirl = () => 0;

  function pose(t) {
    const w = 2 * Math.PI * t / LEN, e = swirl(t);
    for (let f = 0; f < AUR; f++) A['sky' + f].mesh.visible = f === Math.floor(mod(t / LEN, 1) * AUR + 1e-6) % AUR;
    // snow: falls the whole height once or twice a loop; the shake whirls it round and up
    FLAKES.forEach((f, i) => {
      const span = H - 5, h = mod(f.y * span - f.k * span * t / LEN, span);
      const up = Math.min(span, h + e * f.lift * 14 * (1 - h / span));
      const a = e * 2.4 * (0.5 + f.lift), ca = Math.cos(a), sa = Math.sin(a);
      let x = f.x * ca - f.z * sa + Math.sin(w * 2 + f.sway) * 1.2, z = f.x * sa + f.z * ca;
      x = Math.max(-19, Math.min(19, x)); z = Math.max(-19, Math.min(19, z));
      move('fl' + i, x, 3 + up, z); A['fl' + i].mesh.rotation.y = -45 * RAD;
      scale('fl' + i, Math.min(1, h / 2, (span - h) / 2));
    });
    // smoke: a puff every LEN/PUFFS seconds, rising and leaning with the wind
    const c = new THREE.Vector3(...CHIMNEY).applyEuler(new THREE.Euler(0, 45 * RAD, 0));
    for (let i = 0; i < PUFFS; i++) {
      const u = mod(t / LEN * PUFFS - i, PUFFS) / 3.2;
      const g = A['puff' + i];
      g.mesh.visible = u < 1;
      const s = c.clone().sub(O).applyEuler(new THREE.Euler(-PITCH * RAD, 0, 0));
      g.mesh.position.set(s.x - 15 * Math.pow(u, 1.3) + Math.sin(u * 7 + i) * 0.8, s.y + 0.5 + 10 * Math.pow(u, 0.8), s.z + 3);
      for (let f = 0; f < 8; f++) A['puff' + i + '_' + f].mesh.visible = f === Math.min(7, Math.floor(u * 8));
    }
    // a lump of snow tips off the spruce, drops past the dark needles and bursts
    const back = t >= 3.25, tip = back ? 0 : ease(ramp(t, 1.80, 2.12)), fall = back ? 0 : ramp(t, 2.12, 2.48), gone = t >= 2.48 && !back;
    move('clump', -17 - tip * 1.6 - fall, 13 - 11 * fall * fall - tip * 0.8, -3 + tip * 0.6);
    A.clump.mesh.rotation.z = (tip * 24 + fall * 30) * RAD;
    scale('clump', gone ? 0 : t >= 3.25 ? ease(ramp(t, 3.25, 3.85)) : 1);
    for (let i = 0; i < 10; i++) {
      const u = ramp(t, 2.48, 3.12), a = i * 0.628 + 0.2, d = (5 + (i % 3) * 2) * (1 - (1 - u) * (1 - u));
      move('bit' + i, -19.5 + Math.cos(a) * d * 0.6, 3 + (5 + (i % 4) * 2.5) * Math.sin(Math.PI * Math.min(1, u * 1.5)), -1 + Math.sin(a) * d);
      scale('bit' + i, t >= 2.48 && u < 1 ? 1 - u * u * u : 0);
    }
    scene.updateMatrixWorld(true);
  }
  async function render(from, to, dir) {
    const out = dir || DIR + 'frames/', p = Preview.selected;
    for (let i = from; i <= to; i++) {
      pose(mod(i, LEN * FPS) / FPS);
      await new Promise(res => Screencam.advancedScreenshot(p, { angle_preset: 'view', resolution: [1600, 1600], anti_aliasing: 'none', shading: false }, url => {
        fs.writeFileSync(out + 'f_' + String(i).padStart(3, '0') + '.png', Buffer.from(url.split(',')[1], 'base64')); res(); }));
    }
    return 'frames ' + from + '..' + to;
  }
  // the near part of the lid on its own, laid back over every frame so smoke passes behind it
  async function front() {
    pose(0);
    const keep = new Set(FRONT.map(c => c.mesh)), hidden = [];
    scene.traverse(o => { if ((o.isMesh || o.isLine) && o.visible && !keep.has(o)) { o.visible = false; hidden.push(o); } });
    await new Promise(res => Screencam.advancedScreenshot(Preview.selected, { angle_preset: 'view', resolution: [1600, 1600], anti_aliasing: 'none', shading: false }, url => {
      fs.writeFileSync(DIR + 'out/lid_front.png', Buffer.from(url.split(',')[1], 'base64')); res(); }));
    hidden.forEach(o => o.visible = true);
    return FRONT.length;
  }
  return { load, build, pose, render, front };
})();
window.LISA = LISA;
