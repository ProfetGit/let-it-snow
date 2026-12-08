(async () => { await window.LISA.render(60, 60);
const flat = []; scene.traverse(o => { if (o.isMesh && o.renderOrder === 5) { const v = new THREE.Vector3(); o.getWorldPosition(v); let p = o, vis = true; while (p) { vis = vis && p.visible; p = p.parent; } if (vis) flat.push([v.toArray().map(Math.round), o.material.depthTest, o.material.transparent]); } });
return JSON.stringify(flat); })()
