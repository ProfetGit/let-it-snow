// Square snow globe, three polish levels: LISG.all() renders out/g_v1..3_raw.png
var LISG = (function () {
  const fs = require('fs');
  const DIR = '/home/emppu/Projects/Minecraft Datapacks/mods/LetItSnow/dev/icon/';
  const tex = {};
  const CAM_POS = [0, 60, 104], CAM_TARGET = [0, 16, 0];
  function load() {
    Texture.all.slice().forEach(t => t.remove(true));
    for (const f of fs.readdirSync(DIR + 'sprites').filter(f => f.endsWith('.png')))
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
    cube(from, to, r, faces);
  }
  const south = (r, x0, x1, y0, y1, z, t) => cube([x0, y0, z], [x1, y1, z], r, { south: [t, [0, 0, x1 - x0, y1 - y0]] });
  const west = (r, z0, z1, y0, y1, x, t) => cube([x, y0, z0], [x, y1, z1], r, { west: [t, [0, 0, z1 - z0, y1 - y0]] });
  function skirt(name, x0, x1, z0, z1, y, h, r) { south(r, x0, x1, y - h, y + 0.25, z1 + 0.2, name + '_r'); west(r, z0, z1, y - h, y + 0.25, x0 - 0.2, name + '_l'); }
  function cap(x0, x1, z0, z1, y, h, r, drop) { box([x0, y, z0], [x1, y + h, z1], r, { all: 'snow' }); skirt('hem', x0, x1, z0, z1, y, drop, r); }

  function stand(r, v) {
    box([-24, -12, -24], [24, -9, 24], r, { all: 'plinth' });
    box([-22, -9, -22], [22, -3, 22], r, { all: 'board' });
    box([-23, -3, -23], [23, 0, 23], r, { all: 'gold' });
    for (const [x, z] of [[-23, 20], [-23, -23], [20, 20]]) box([x, -9, z], [x + 3, -3, z + 3], r, { all: 'gold' });
    south(r, -5, 4, -9, -3, 22.3, 'emblem_r'); west(r, -4, 5, -9, -3, -22.3, 'emblem_l');
    if (v >= 2) box([-25, -13.5, -25], [25, -12, 25], r, { all: 'gold' });
    if (v >= 3) {
      // the mod's own snow settles on the globe too
      box([-23, 0, 20.5], [-12, 1.2, 23], r, { all: 'snow' }); skirt('icicles', -23, -12, 20.5, 23, 0, 5, r);
      box([-23, 0, 14], [-20.5, 1.2, 20.5], r, { all: 'snow' });
      box([15, 0, 21], [23, 1.2, 23], r, { all: 'snow' }); south(r, 15, 23, -4, 0.2, 23.4, 'icicles_r');
    }
  }
  function cabin(r, v) {
    box([-15, 2, -3], [1, 13, 10], r, { all: 'planks' });
    for (const [x, z] of [[-16, 9], [0, 9], [-16, -4]]) box([x, 2, z], [x + 2, 13, z + 2], r, { all: 'log' });
    south(r, -12, -7, 2, 11, 11.1, 'door_r'); south(r, -5.5, 0.5, 4, 10, 11.1, 'lit_r');
    west(r, 0, 6, 4, 10, -16.1, 'lit_l');
    // gable roof, ridge along x
    for (const [i, z0, z1] of [[0, -6, 13], [1, -3, 10], [2, 0, 7]]) {
      const y = 13 + i * 3.5;
      box([-15, y, z0 + 2], [1, y + 1.5, z1 - 2], r, { all: 'planks' });
      box([-17, y + 1, z0], [3, y + 2, z1], r, { all: 'roofwood' });
      cap(-17, 3, z0, z1, y + 2, 1.8, r, 1.5);
    }
    box([-12, 22, 1], [-8, 28, 5], r, { all: 'log' }); box([-12.5, 28, 0.5], [-7.5, 29.5, 5.5], r, { all: 'snow' });
    if (v >= 2) {
      skirt('icicles', -17, 3, -6, 13, 14, 3, r);
      box([-6, 4, 11], [1, 5, 12.5], r, { all: 'snow' }); box([-17, 4, -0.5], [-16, 5, 6.5], r, { all: 'snow' });
    }
  }
  function shift(g, dx, dz) { g.children.forEach(c => { c.from[0] += dx; c.to[0] += dx; c.from[2] += dz; c.to[2] += dz; c.origin[0] += dx; c.origin[2] += dz; }); }
  function spruce(r, v) {
    const cx = v >= 2 ? -10 : 8.5, cz = v >= 2 ? -10.5 : -8.5;
    box([cx - 1.5, 2, cz - 1.5], [cx + 1.5, 8, cz + 1.5], r, { all: 'log' });
    let y = 7;
    for (const w of [9, 7, 5, 3]) {
      const n = v >= 2 && w > 3 ? 2 : 0;
      for (const [a, b] of n ? [[w, w - n], [w - n, w]] : [[w, w]]) {
        box([cx - a, y, cz - b], [cx + a, y + 4.5, cz + b], r, { all: 'needles' });
        cap(cx - a, cx + a, cz - b, cz + b, y + 4.5, 1.5, r, 1.5);
      }
      y += 6.5;
    }
    box([cx - 1, y - 0.5, cz - 1], [cx + 1, y + 2.5, cz + 1], r, { all: 'snow' });
  }
  function extras(r) {
    // snow golem
    box([11, 2, 11], [17, 8, 17], r, { all: 'snow' });
    box([12, 8, 12], [16, 12, 16], r, { all: 'snow' });
    box([11.5, 12, 11.5], [16.5, 17, 16.5], r, { all: 'pumpkinside' });
    south(r, 11.5, 16.5, 12, 17, 16.6, 'pumpkin_r'); west(r, 11.5, 16.5, 12, 17, 11.4, 'pumpkin_l');
    box([9, 9.5, 13.5], [12, 10.5, 14.5], r, { all: 'log' }); box([16, 9.5, 13.5], [19, 10.5, 14.5], r, { all: 'log' });
    // lamp post
    box([-15.5, 2, 3.5], [-14, 9, 5], r, { all: 'roofwood' });
    cube([-16.8, 9, 2.2], [-12.8, 13, 6.2], r, { south: ['lamp', [0, 0, 4, 4]], west: ['lamp', [0, 0, 4, 4]], up: ['lamp', [0, 0, 4, 4]] });
    box([-17.3, 13, 1.7], [-12.3, 14, 6.7], r, { all: 'snow' });
    // drifts and a short fence at the back
    box([4, 2, -20], [20, 4, -15], r, { all: 'snow' }); box([15, 2, -15], [20, 3, -9], r, { all: 'snow' });
    box([14, 2, 2], [20, 3.5, 7], r, { all: 'snow' });
    for (const z of [-3, 3]) { box([17, 2, z - 6], [19, 8, z - 4], r, { all: 'log' }); box([16.8, 8, z - 6.2], [19.2, 9, z - 3.8], r, { all: 'snow' }); }
    box([17.5, 5, -7], [18.5, 6, -1], r, { all: 'planks' });
  }
  function scene(p, v) {
    const r = group('turn', [0, 0, 0], p, [0, 45, 0]);
    stand(r, v);
    const sk = v >= 3 ? 'aur_' : 'sky_';
    south(r, -20, 20, 0, 40, -20, sk + 'l'); west(r, -20, 20, 0, 40, 20, sk + 'r');
    cube([-20, 2, -20], [20, 2, 20], r, { up: [v >= 2 ? 'floor2' : 'floor1', [0, 0, 40, 40]] });
    south(r, -20, 20, 0, 2, 20, 'snow_r'); west(r, -20, 20, 0, 2, -20, 'snow_l');
    const house = group('house', [0, 0, 0], r); cabin(house, v); if (v >= 2) shift(house, 8, 0); spruce(r, v);
    if (v >= 2) extras(r);
    south(r, -20, 20, 0, 40, 20.1, 'pane_r'); west(r, -20, 20, 0, 40, -20.1, 'pane_l');
    cube([-20, 40, -20], [20, 40, 20], r, { up: ['pane_t', [0, 0, 40, 40]] });
    if (v >= 3) {
      // one low snow rim round the lid, a little fuller at the corners
      for (const [x0, x1, z0, z1] of [[-20.5, 20.5, -20.5, -18], [18, 20.5, -18, 18], [-20.5, -18, -18, 18], [-20.5, 20.5, 18, 20.5]])
        box([x0, 40, z0], [x1, 41, z1], r, { all: 'snow' });
      for (const [x, z] of [[-20.7, -20.7], [14.7, -20.7], [14.7, 14.7], [-20.7, 14.7]]) box([x, 40.1, z], [x + 6, 41.6, z + 6], r, { all: 'snow' });
      south(r, -20.5, 20.5, 38, 40.1, 20.7, 'hem_r'); west(r, -20.5, 20.5, 38, 40.1, -20.7, 'hem_l');
      west(r, -20.5, -11, 34, 38.5, -20.8, 'icicles_l'); south(r, 11, 20.5, 34, 38.5, 20.8, 'icicles_r');
    }
  }
  async function shot(name, v) {
    Outliner.root.slice().forEach(n => n.remove(false));
    scene(group('root', [0, 0, 0]), v);
    Canvas.updateAll();
    const p = Preview.selected; p.setProjectionMode(true);
    p.camera.position.set(...CAM_POS); p.controls.target.set(...CAM_TARGET); p.camera.lookAt(...CAM_TARGET);
    p.camera.zoom = 0.3; p.camera.updateProjectionMatrix(); p.controls.update();
    await new Promise(r => setTimeout(r, 400));
    await new Promise(res => Screencam.advancedScreenshot(p, { angle_preset: 'view', resolution: [1600, 1600], anti_aliasing: 'none', shading: false }, url => {
      fs.writeFileSync(DIR + 'out/' + name + '_raw.png', Buffer.from(url.split(',')[1], 'base64')); res(); }));
  }
  async function all() {
    for (const k in tex) { const t = tex[k]; t.uv_width = t.img.naturalWidth; t.uv_height = t.img.naturalHeight; }
    for (const v of [1, 2, 3]) await shot('g_v' + v, v);
    return 'ok';
  }
  return { load, all };
})();
window.LISG = LISG;
