/* A pretend mesh for the browser (screen tests and pictures): the same calls as MeshPlugin.java, with sample data.
   ?fresh = start before joining; ?admin = this phone is the admin. */
(function () {
  'use strict';
  const T = window.T;
  const q = location.search;
  const now = Date.now();
  const me = 'me000000000000000000000000000000';
  const admin = q.indexOf('admin') >= 0 ? me : 'ad000000000000000000000000000000';
  const P = (id, n, c, t) => ({ id, n, c, t: t || now - 3600e3, posts: 0, ban: false, adm: id === admin, me: id === me });
  const S = {
    joined: q.indexOf('fresh') < 0, run: true, status: 'on', near: 3, lastSync: now - 95e3,
    people: [P(me, 'יוסי כהן', 'שיעור ב'), P('ad000000000000000000000000000000', 'הרב לוי', 'צוות', now - 600e3), P('a1000000000000000000000000000000', 'משה פרידמן', 'שיעור א', now - 120e3),
      P('a2000000000000000000000000000000', 'אברהם גולד', 'שיעור ג'), P('a3000000000000000000000000000000', 'David Klein', 'שיעור ב', now - 86400e3 * 2)],
    posts: [], dms: [], seq: 1, env: { sdk: 30, release: '11', model: 'Xiaomi Qin F21 Pro', xiaomi: true, bt: true, ble: true, btOn: true, locationNeeded: true, locationOn: false, perms: true, notifications: true, batteryFree: false, version: '1.0' },
    images: {}
  };
  const post = (a, x, ago, img) => { const k = a + ':' + (S.seq++); S.posts.unshift({ k, a, t: now - ago, x, img: !!img, del: false, ban: false }); if (img) S.images[k] = 'pic'; return k; };
  post('ad000000000000000000000000000000', 'ברוכים הבאים לרשת של הישיבה! 🙂\nכאן מפרסמים הודעות לכולם, בלי אינטרנט.', 7200e3);
  post('a2000000000000000000000000000000', 'מישהו מצא מחברת כחולה בבית המדרש? השארתי אותה ליד העמוד אחרי שחרית', 3000e3);
  post('a1000000000000000000000000000000', 'השיעור של הר"מ מתחיל היום ב-11:30 במקום 11:00', 900e3, true);
  post('a3000000000000000000000000000000', 'Mazal tov to Avraham!', 300e3);
  const dm = (from, to, x, ago, got) => S.dms.push({ k: from + ':' + (S.seq++), a: from, o: to, t: now - ago, x, img: false, got: !!got });
  dm('a1000000000000000000000000000000', me, 'אתה בא לסדר א\' היום?', 1800e3);
  dm(me, 'a1000000000000000000000000000000', 'כן בעזרת השם, אחרי ארוחת בוקר', 1700e3, true);
  dm('a1000000000000000000000000000000', me, 'מעולה, אני שומר לך מקום', 600e3);
  dm('a2000000000000000000000000000000', me, 'תודה על הספר!', 86400e3);

  const state = () => {
    const s = { joined: S.joined, run: S.run, status: S.status, near: S.near, lastSync: S.lastSync, lastNew: now, syncs: 12, canAdvertise: true, refused: '' };
    if (S.joined) { s.me = me; s.amAdmin = me === admin; s.count = S.posts.length + S.dms.length; s.banned = false; if (me === admin) s.code = '4831-2207-9154'; }
    return s;
  };
  const changed = () => setTimeout(() => T.N.emit('update', state()), 50);
  const picture = () => {
    const c = document.createElement('canvas'); c.width = 480; c.height = 300;
    const g = c.getContext('2d'); const gr = g.createLinearGradient(0, 0, 480, 300);
    gr.addColorStop(0, '#1F4E8C'); gr.addColorStop(1, '#E8B94A'); g.fillStyle = gr; g.fillRect(0, 0, 480, 300);
    g.fillStyle = '#fff'; g.font = 'bold 40px sans-serif'; g.textAlign = 'center'; g.fillText('11:30', 240, 165);
    return c.toDataURL('image/jpeg', 0.7).split(',')[1];
  };

  T.sim = {
    S,
    call: (m, a) => {
      switch (m) {
        case 'state': return state();
        case 'env': case 'requestPerms': return S.env;
        case 'view': {
          if (!S.joined) return {};
          const chats = {};
          S.dms.forEach((d) => { const w = d.a === me ? d.o : d.a; const c = chats[w] || { with: w, n: 0 }; c.n++; Object.assign(c, { t: d.t, x: d.x, img: d.img, mine: d.a === me, got: d.got }); chats[w] = c; });
          return { me, admin, amAdmin: me === admin, banned: false, netName: 'ישיבת אור התורה', people: T.copy(S.people), posts: T.copy(S.posts.filter((p) => me === admin || !p.del)), chats: Object.keys(chats).map((k) => chats[k]), count: 9 };
        }
        case 'chat': return { items: S.dms.filter((d) => (d.a === me && d.o === a.with) || (d.a === a.with && d.o === me)).map((d) => Object.assign({ mine: d.a === me }, d)) };
        case 'image': return { data: S.images[a.k] ? (S.images[a.k] === 'pic' ? picture() : S.images[a.k]) : '' };
        case 'create': case 'join':
          if (m === 'join' && String(a.code || '').replace(/\D/g, '').length !== 12) throw new Error('code');
          S.joined = true; S.people[0].n = a.name; S.people[0].c = a.shiur; changed(); return state();
        case 'profile': S.people[0].n = a.name; S.people[0].c = a.shiur; changed(); return state();
        case 'post': { const k = post(me, a.x || '', 0, !!a.i); if (a.i) S.images[k] = a.i; changed(); return state(); }
        case 'dm': { dm(me, a.to, a.x || '', 0, false); const d = S.dms[S.dms.length - 1]; if (a.i) { d.img = true; S.images[d.k] = a.i; } changed(); return state(); }
        case 'del': S.posts.forEach((p) => { if (p.k === a.k) p.del = true; }); changed(); return state();
        case 'ban': S.people.forEach((p) => { if (p.id === a.u) p.ban = a.on !== false; }); changed(); return state();
        case 'run': S.run = a.on !== false; S.status = S.run ? 'on' : 'off'; changed(); return state();
        case 'leave': S.joined = false; changed(); return state();
        case 'openLocation': S.env.locationOn = true; return { ok: true };
        case 'openBattery': S.env.batteryFree = true; return { ok: true };
        case 'enableBt': S.env.btOn = true; return { ok: true };
        default: return { ok: true };
      }
    }
  };
})();
