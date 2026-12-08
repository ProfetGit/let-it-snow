var LIS = (function () {
  const fs = require('fs');
  const DIR = '/home/emppu/Projects/Minecraft Datapacks/mods/LetItSnow/dev/icon/';
  const CAM_POS = [0, 60, 104], CAM_TARGET = [0, 16, 0];
  const PITCH = -Math.atan2(44, 104) * 180 / Math.PI;
  const O = new THREE.Vector3(...CAM_TARGET), RAD = Math.PI / 180;
  const tex = {};
  function load() {
    Texture.all.slice().forEach(t => t.remove(true));
    for (const f of fs.readdirSync(DIR + 'sprites').filter(f => f.endsWith('.png'))) {
      const t = new Texture({ name: f }).fromDataURL('data:image/png;base64,' + fs.readFileSync(DIR + 'sprites/' + f).toString('base64')).add(false);
      tex[f.slice(0, -4)] = t;
    }
    return Object.keys(tex).length;
  }
  function fixUv() { for (const k in tex) { const t = tex[k]; t.uv_width = t.img.naturalWidth; t.uv_height = t.img.naturalHeight; } }
  function group(name, origin, parent, rotation) { const g = new Group({ name, origin, rotation: rotation || [0, 0, 0] }); g.addTo(parent); g.init(); return g; }
  // box with one texel per unit; spec = {all|top|side|front: textureName}; hide = faces to skip
  function box(from, to, parent, spec) {
    const c = new Cube({ name: 'c', from, to, box_uv: false }); c.addTo(parent); c.init();
    const [w, h, d] = [0, 1, 2].map(i => to[i] - from[i]);
    const dims = { north: [w, h], south: [w, h], east: [d, h], west: [d, h], up: [w, d], down: [w, d] };
    for (const f in dims) {
      let name = f === 'up' ? (spec.top || spec.all) : f === 'south' ? (spec.front || spec.side || spec.all) : (spec.side || spec.all);
      if (name) name += (f === 'west' || f === 'east') ? '_l' : (f === 'south' || f === 'north') ? '_r' : '';
      const [fw, fh] = dims[f];
      if (name && fw && fh) c.faces[f].extend({ texture: tex[name].uuid, uv: [0, 0, fw, fh] }); else c.faces[f].extend({ texture: null });
    }
    return c;
  }
  // a hanging strip (hem, icicles) on the two visible sides of a box footprint
  function skirt(name, x0, x1, z0, z1, y, h, parent) {
    box([x0, y - h, z1 + 0.2], [x1, y + 0.25, z1 + 0.2], parent, { front: name });
    box([x0 - 0.2, y - h, z0], [x0 - 0.2, y + 0.25, z1], parent, { side: name });
  }
  let screen;
  function sprite(name, world, size, z) {
    const root = new THREE.Vector3(...world).applyEuler(new THREE.Euler(0, 45 * RAD, 0));
    const s = root.sub(O).applyEuler(new THREE.Euler(-PITCH * RAD, 0, 0)).add(O);
    const c = new Cube({ name, from: [s.x - size / 2, s.y - size / 2, z], to: [s.x + size / 2, s.y + size / 2, z], box_uv: false }); c.addTo(screen); c.init();
    for (const f in c.faces) c.faces[f].extend(f === 'south' ? { texture: tex[name].uuid, uv: [0, 0, tex[name].img.naturalWidth, tex[name].img.naturalHeight] } : { texture: null });
  }
  function ground(x0, x1, z0, z1, p) { box([x0, -4, z0], [x1, 0, z1], p, { all: 'snow' }); }

  // snow cap with its ragged hem
  function cap(x0, x1, z0, z1, y, h, r, drop = 3) { box([x0, y, z0], [x1, y + h, z1], r, { all: 'snow' }); skirt('hem', x0, x1, z0, z1, y, drop, r); }
  // a skin region per face: [x, y] on the 64x64 skin, size from the box
  function part(from, to, r, at, grow = 0) {
    const c = new Cube({ name: 'p', from, to, box_uv: false, inflate: grow }); c.addTo(r); c.init();
    const [w, h, d] = [0, 1, 2].map(i => to[i] - from[i]);
    const dims = { south: [at.front, w, h, '_r'], west: [at.side, d, h, '_l'], up: [at.top, w, d, ''], east: [at.side, d, h, '_l'], north: [at.front, w, h, '_r'] };
    for (const f in c.faces) {
      const q = dims[f];
      if (q && q[0]) c.faces[f].extend({ texture: tex['skin' + (f === 'south' ? '' : q[3])].uuid, uv: [q[0][0], q[0][1], q[0][0] + q[1], q[0][1] + q[2]] });
      else c.faces[f].extend({ texture: null });
    }
  }
  const scenes = {
    spruce(r) {
      box([-18, -5, -18], [18, 0, 18], r, { all: 'snow' });
      box([-3, 0, -3], [3, 8, 3], r, { all: 'log' });
      let y = 7;
      for (const w of [14, 11, 8, 5]) {
        box([-w, y, -w], [w, y + 7, w], r, { all: 'needles' });
        cap(-w - 0.5, w + 0.5, -w - 0.5, w + 0.5, y + 7, 2, r, 2);
        skirt('icicles', -w, w, -w, w, y, 4, r);
        y += 9;
        if (w > 5) box([-3, y - 0.5, -3], [3, y, 3], r, { all: 'needles' });
      }
      box([-3, y, -3], [3, y + 3, 3], r, { all: 'needles' }); cap(-3.5, 3.5, -3.5, 3.5, y + 3, 2, r, 1);
    },
    player(r) {
      part([-4, 0, -2], [4, 12, 2], r, { front: [20, 20], side: [16, 20], top: [20, 16] });
      part([-4, 0, -2], [4, 12, 2], r, { front: [20, 36], side: [16, 36], top: [20, 32] }, 0.3);
      part([-8, 0, -2], [-4, 12, 2], r, { front: [44, 20], side: [40, 20], top: [44, 16] });
      part([-8, 0, -2], [-4, 12, 2], r, { front: [44, 36], side: [40, 36], top: [44, 32] }, 0.3);
      part([4, 0, -2], [8, 12, 2], r, { front: [36, 52], side: [32, 52], top: [36, 48] });
      part([4, 0, -2], [8, 12, 2], r, { front: [52, 52], side: [48, 52], top: [52, 48] }, 0.3);
      part([-4, 12, -4], [4, 20, 4], r, { front: [8, 8], side: [0, 8], top: [8, 0] });
      part([-4, 12, -4], [4, 20, 4], r, { front: [40, 8], side: [32, 8], top: [40, 0] }, 0.5);
      cap(-4.7, 4.7, -4.7, 4.7, 20.4, 1, r, 1);
      box([-3, 21.4, -3], [2, 22.4, 3], r, { all: 'snow' });
      box([-8, 12, -2], [-4.6, 13, 2], r, { all: 'snow' }); box([4.6, 12, -2], [8, 13, 2], r, { all: 'snow' });
    },
    globe(r) {
      box([-17, -3, -17], [17, 0, 17], r, { all: 'snow' });
      box([-14, 0, -4], [0, 15, 10], r, { all: 'planks' });
      box([-13, 1, 10], [-1, 13, 10.2], r, { front: 'window' }); box([-14.2, 1, -3], [-14.2, 13, 9], r, { side: 'window' });
      cap(-15, 1, -5, 11, 15, 3, r, 2); box([-15, 18, -2], [1, 21, 8], r, { all: 'snow' });
      box([8, 0, -9], [11, 5, -6], r, { all: 'log' });
      let y = 5;
      for (const w of [7, 5, 3]) { box([9.5 - w, y, -7.5 - w], [9.5 + w, y + 4, -7.5 + w], r, { all: 'needles' }); cap(9.5 - w, 9.5 + w, -7.5 - w, -7.5 + w, y + 4, 2, r, 2); y += 7; }
    }
  };
  async function render(name) {
    fixUv();
    Outliner.root.slice().forEach(n => n.remove(false));
    const root = group('root', [0, 0, 0], undefined, [0, name === 'player' ? 22 : 45, 0]);
    screen = group('screen', O.toArray(), undefined, [PITCH, 0, 0]);
    scenes[name](root);
    Canvas.updateAll();
    const p = Preview.selected; p.setProjectionMode(true);
    p.camera.position.set(...CAM_POS); p.controls.target.set(...CAM_TARGET); p.camera.lookAt(...CAM_TARGET);
    p.camera.zoom = 0.28; p.camera.updateProjectionMatrix(); p.controls.update();
    await new Promise(r => setTimeout(r, 300));
    await new Promise(res => Screencam.advancedScreenshot(p, { angle_preset: 'view', resolution: [1600, 1600], anti_aliasing: 'none', shading: false }, url => {
      fs.writeFileSync(DIR + 'out/' + name + '_raw.png', Buffer.from(url.split(',')[1], 'base64')); res(); }));
    return name;
  }
  async function all() { for (const n in scenes) await render(n); return 'ok'; }
  return { load, render, all };
})();
window.LIS = LIS;
