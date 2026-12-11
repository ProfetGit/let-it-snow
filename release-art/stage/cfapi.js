// CurseForge authors-site client. Runs inside a signed-in authors.curseforge.com tab (Claude in Chrome), using the
// page's own session. Permission and limits: CURSEFORGE.md "Rules" (Overwolf support, 2026-11-15). Endpoints were
// read from the site's bundle (static/js/main.*.js) on 2026-11-15: they are the calls its own Save buttons make.
(() => {
  if (location.origin !== 'https://authors.curseforge.com') throw new Error('cfapi: not on authors.curseforge.com');
  const MAX_WRITES = 25;
  const DETAIL_KEYS = ['summary', 'slug', 'name', 'avatarUrl', 'primaryCategoryId', 'subCategoryIds', 'allowComments',
    'enableProjectPages', 'wikiUrl', 'donationTypeId', 'donationIdentifier', 'links', 'unlisted', 'isFreemium'];
  const api = window.cfapi = { log: [], writes: 0, dry: false, owned: {} };

  async function call(method, path, body, form) {
    const write = method !== 'GET';
    if (write) {
      if (api.writes >= MAX_WRITES) throw new Error(`cfapi: write budget (${MAX_WRITES}) used; reload the page if this is intended`);
      if (api.dry) { api.log.push({ method, path, dry: true }); return { dry: true, method, path, body }; }
      api.writes++;
    }
    const opt = { method, credentials: 'include', headers: { Accept: 'application/json' } };
    if (form) opt.body = form;
    else if (body !== undefined) { opt.body = JSON.stringify(body); opt.headers['content-type'] = 'application/json'; }
    const r = await fetch('/_api/' + path, opt);
    const text = await r.text();
    api.log.push({ method, path: path.split('?')[0], status: r.status });
    if ([401, 403, 429, 503].includes(r.status) || /<title>Just a moment/.test(text))
      throw new Error(`cfapi: STOP, ${r.status} on ${method} ${path.split('?')[0]} (sign-in, permission, rate limit or bot check)`);
    let json = null;
    try { json = text ? JSON.parse(text) : null; } catch (e) { /* not JSON */ }
    if (!r.ok) throw new Error(`cfapi: ${r.status} on ${method} ${path.split('?')[0]}: ${(json && json.message) || text.slice(0, 200)}`);
    return json === null ? text : json;
  }
  const list = (res, filter = {}, range = [0, 24], sort = ['id', 'DESC']) =>
    `${res}?filter=${encodeURIComponent(JSON.stringify(filter))}&range=${encodeURIComponent(JSON.stringify(range))}&sort=${encodeURIComponent(JSON.stringify(sort))}`;

  async function own(id) {
    id = String(id);
    if (!api.owned[id]) {
      const p = await call('GET', `projects/${id}`);
      if (p.role !== 'owner') throw new Error(`cfapi: project ${id} role is ${p.role}, not owner`);
      api.owned[id] = true;
    }
    return id;
  }

  // Markdown -> HTML with the site's own converter (showdown, github flavor + its two extensions), as the Markdown
  // editor does before it saves: the server stores HTML (DescriptionType 1).
  api.md = (markdown) => {
    if (!api._md) {
      const src = window.__cfjs;
      if (!src) throw new Error('cfapi: run await cfapi.init() first');
      let req; window.webpackChunkui.push([[Symbol('cfapi')], {}, r => { req = r; }]);
      const a = src.indexOf('const Hpe=');
      const tail = 'Kpe.setOption("backslashEscapesHTMLTags",!0);';
      const b = src.indexOf(tail);
      const conv = src.indexOf('Kpe=new zpe.Converter');
      if (a < 0 || b < 0 || conv < a || conv > b) throw new Error('cfapi: the site bundle changed; re-map the Markdown converter');
      const sdId = (src.slice(src.lastIndexOf('zpe=n(', conv), conv).match(/zpe=n\((\d+)\)/) || [])[1];
      const sd = req(Number(sdId));
      api._md = new Function('__sd', src.slice(a, b + tail.length).replace('new zpe.Converter', 'new __sd.Converter') + ';return Zpe;')(sd.default || sd);
    }
    return api._md(markdown);
  };
  api.init = async () => {
    const js = [...document.scripts].map(s => s.src).find(s => /\/static\/js\/main\.[0-9a-f]+\.js$/.test(s));
    if (!js) throw new Error('cfapi: main bundle not found');
    window.__cfjs = await fetch(js).then(r => r.text());
    api.md('x');
    return { bundle: js.split('/').pop(), ok: true };
  };

  // Files staged with file_upload: cfapi.stage() adds an input labelled "cfapi files"; find it, file_upload, then
  // refer to the files by name.
  api.stage = () => {
    document.querySelectorAll('#cfapi-files').forEach(e => e.remove());
    const i = document.createElement('input');
    i.type = 'file'; i.multiple = true; i.id = 'cfapi-files'; i.setAttribute('aria-label', 'cfapi files');
    i.style.cssText = 'position:fixed;top:0;left:0;z-index:99999;display:block';
    document.body.appendChild(i);
    return 'find "file input labelled cfapi files", then file_upload';
  };
  const staged = (name) => {
    const i = document.getElementById('cfapi-files');
    const f = i && [...i.files].find(f => f.name === name);
    if (!f) throw new Error(`cfapi: ${name} is not staged (${i ? [...i.files].map(f => f.name).join(', ') : 'no input'})`);
    return f;
  };
  api.unstage = () => { document.querySelectorAll('#cfapi-files').forEach(e => e.remove()); return true; };

  // Reads
  api.get = (path) => call('GET', path);
  api.project = (id) => call('GET', `projects/${id}`);
  api.description = async (id) => { const d = await call('GET', `projects/description/${id}`); return { html: d.Description, type: d.DescriptionType }; };
  api.links = async (id) => (await call('GET', `projects/social-links/${id}`)).links;
  api.license = (id) => call('GET', `project-license/license/${id}`);
  api.source = (id) => call('GET', `project-source/source/${id}`);
  api.gallery = (id) => call('GET', list(`image-attachments/${id}`));
  api.files = (id, n = 10) => call('GET', list('project-files', { status: [4, 5, 1, 16, 13], projectId: String(id) }, [0, n - 1], ['DateCreated', 'DESC']));
  api.file = (id, fileId) => call('GET', `project-files/${id}/files/${fileId}`);
  api.categories = (classId = 6) => call('GET', `projects/${classId}/categories`);
  api.subCategories = (classId = 6) => call('GET', `projects/${classId}/sub-categories`);
  api.licenseTypes = () => call('GET', 'project-license/license-types');
  // New comments (type 2) and replies to the author (type 9) on every project, newest first. The text is cut at 50
  // characters: the full text comes from the public comments page (cfcomments.js).
  // Pages of 50 (a bigger range answers 500); stops at the first page that reaches `after` or at `n` notifications.
  api.comments = async ({ after = 0, n = 200 } = {}) => {
    const rows = [];
    for (let i = 0; i < n; i += 50) {
      const page = await call('GET', list('notifications/v2', {}, [i, i + 49], ['creationDate', 'DESC']));
      rows.push(...page);
      if (page.length < 50 || page.some(x => x.metadata && x.metadata.commentId && x.metadata.commentId <= after)) break;
    }
    return rows.filter(x => [2, 9].includes(x.notificationType) && x.metadata.commentId > after).map(x => ({
      commentId: x.metadata.commentId, replyTo: x.metadata.replyCommentId || null, projectId: x.metadata.projectId,
      project: x.metadata.name, url: `https://www.curseforge.com/${x.metadata.slug}/comments`,
      author: x.metadata.commentAuthor, date: x.dateCreated, preview: x.metadata.commentText }));
  };

  // Writes (each one checks the project is ours first)
  api.setDescription = async (id, { markdown, html, file }) => {
    await own(id);
    if (file) markdown = await staged(file).text();
    const body = html !== undefined ? html : api.md(markdown);
    await call('PUT', `projects/description/${id}`, { description: body, descriptionType: 1 });
    const back = await api.description(id);
    return { sent: body.length, stored: back.html.length, type: back.type };
  };
  api.setDetails = async (id, patch) => {
    await own(id);
    const bad = Object.keys(patch).filter(k => !DETAIL_KEYS.includes(k));
    if (bad.length) throw new Error(`cfapi: not a details field: ${bad.join(', ')}`);
    const p = await api.project(id);
    const cur = Object.fromEntries(DETAIL_KEYS.map(k => [k, p[k]]));
    cur.wikiUrl = cur.wikiUrl || ''; cur.donationIdentifier = cur.donationIdentifier || '';
    cur.links = await api.links(id);
    const res = await call('PUT', `projects/${id}/update-details`, { ...cur, ...patch });
    return { saved: Object.keys(patch), res };
  };
  api.setLicense = async (id, { licenseBody, licenseId = -1, allowDistribution = true }) => {
    await own(id);
    return call('PUT', `project-license/${id}/update`, { licenseBody, licenseId, allowDistribution });
  };
  api.setSource = async (id, { sourceHostUrl, sourceHost = 3 }) => {
    await own(id);
    const s = await api.source(id);
    return call('PUT', `project-source/${id}/update`, { sourceHost, sourceHostUrl, packagerMode: s.packagerMode,
      cfSourceRepoType: s.sourceRepoType, repoToRestoreRawName: null });
  };
  const upload = (url, fields, files, key) => {
    const fd = new FormData();
    for (const [k, v] of Object.entries(fields)) if (v !== undefined) fd.append(k, String(v));
    for (const f of files) fd.append(key, f);
    return call('POST', url, undefined, fd);
  };
  // Logo: uploads to the CDN, then saves it as the project's avatarUrl. id null = a project not created yet.
  api.uploadLogo = async (id, file, crop) => {
    if (id !== null) await own(id);
    const f = staged(file);
    const c = crop ? { cropLeft: crop.x, cropTop: crop.y, cropWidth: crop.width, cropHeight: crop.height } : {};
    const url = await upload(id === null ? 'projects/game/432/upload-avatar' : `projects/${id}/upload-avatar`,
      { id: id === null ? undefined : id, ...c }, [f], 'file');
    const avatarUrl = typeof url === 'string' ? url.replace(/^"|"$/g, '') : (url.url || url.avatarUrl || url);
    if (id === null) return { avatarUrl };
    return { avatarUrl, details: await api.setDetails(id, { avatarUrl }) };
  };
  api.uploadGallery = async (id, files) => {
    await own(id);
    const fs = files.map(staged);
    const big = fs.filter(f => f.size > 2097152).map(f => `${f.name} ${f.size}`);
    if (big.length) throw new Error(`cfapi: over the 2 MB gallery limit: ${big.join(', ')}`);
    return upload(`image-attachments/image/${id}`, { id }, fs, 'files');
  };
  api.editImage = async (id, attId, patch) => {
    await own(id);
    const ok = ['title', 'description', 'isFeatured'];
    const bad = Object.keys(patch).filter(k => !ok.includes(k));
    if (bad.length) throw new Error(`cfapi: not an image field: ${bad.join(', ')}`);
    const a = (await api.gallery(id)).find(a => a.id === attId);
    if (!a) throw new Error(`cfapi: no image ${attId} in project ${id}`);
    return call('PUT', `image-attachments/${id}`, { ...a, ...patch });
  };
  api.deleteImage = async (id, attId, { confirm } = {}) => {
    if (confirm !== attId) throw new Error('cfapi: pass {confirm: <same attachment id>} to delete');
    await own(id);
    const a = (await api.gallery(id)).find(a => a.id === attId);
    if (!a) throw new Error(`cfapi: no image ${attId} in project ${id}`);
    return call('DELETE', `image-attachments/${id}/${a.id}/${a.type}`);
  };
  // New project: the wizard's own body (details + license + gameId + description + links). Untested until the
  // next new mod; check every field against the wizard before the first real use.
  api.createProject = async ({ name, summary, avatarUrl, classId = 6, primaryCategoryId, subCategoryIds = [],
    markdown, licenseBody, licenseId = -1, allowDistribution = true, links = [], allowComments = false, unlisted = false }) => {
    const miss = Object.entries({ name, summary, avatarUrl, primaryCategoryId, markdown, licenseBody }).filter(([, v]) => !v).map(([k]) => k);
    if (miss.length) throw new Error(`cfapi: missing ${miss.join(', ')}`);
    return call('POST', 'projects', { name, summary, avatarUrl, classId, primaryCategoryId, subCategoryIds, allowComments,
      unlisted, isExperimental: false, allowDistribution, licenseBody, licenseId, gameId: 432,
      description: api.md(markdown), descriptionType: 1, links });
  };
  return 'cfapi loaded';
})();
