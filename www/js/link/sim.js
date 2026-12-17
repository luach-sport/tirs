/* A pretend mesh for the browser (screen tests and pictures): the same calls as MeshPlugin.java, with sample data.
   ?fresh = start before joining; ?admin = this phone is the admin. */
(function () {
  'use strict';
  const T = window.T;
  const q = location.search;
  const now = Date.now();
  const id = (n) => (n + '00000000000000000000000000000000').slice(0, 32);
  const me = id('me'), rav = id('ad'), moshe = id('a1'), avi = id('a2'), david = id('a3'), shimon = id('a4');
  const admin = q.indexOf('admin') >= 0 ? me : rav;
  const S = {
    joined: q.indexOf('fresh') < 0, run: true, status: 'on', near: 3, lastSync: now - 95e3, seq: 1,
    people: [], msgs: [], groups: [], statuses: [], images: {}, readAt: {},
    update: q.indexOf('upd') >= 0 ? { installed: 4, ready: 5, online: '', progress: 0 } : { installed: 5, ready: 0, online: '', progress: 0, size: 3208148, getting: q.indexOf('getting') >= 0 ? { v: 6, pct: 45, have: 1443666, size: 3208148 } : null,
      sent: q.indexOf('sending') >= 0 ? { u: id('a1'), v: 5, pct: 62, t: now - 20e3 } : null },
    env: { sdk: 30, release: '11', model: 'Xiaomi Qin F21 Pro', xiaomi: true, bt: true, ble: true, btOn: true, locationNeeded: true, locationOn: true, perms: true, notifications: true, batteryFree: false, version: '1.0' }
  };
  const person = (pid, n, c, ab, ago, photo) => {
    const p = { id: pid, n, c, ab: ab || '', t: now - (ago || 3600e3), ph: '', ban: false, adm: pid === admin, me: pid === me };
    if (photo) { p.ph = pid + ':ph'; S.images[p.ph] = 'face:' + photo; }
    S.people.push(p);
  };
  person(me, 'יוסי כהן', 'שיעור ב', 'בעזרת השם', 0);
  person(rav, 'הרב לוי', 'צוות', 'משגיח', 600e3, '#2E7D5B');
  person(moshe, 'משה פרידמן', 'שיעור א', 'לומד בבית המדרש הגדול', 120e3, '#8C3B1F');
  person(avi, 'אברהם גולד', 'שיעור ג', '', 4000e3);
  person(david, 'David Klein', 'שיעור ב', 'From Lakewood', 86400e3 * 2);
  person(shimon, 'שמעון רוזן', 'שיעור א', 'חזן בשבתות', 7200e3, '#6B3F8C');

  const msg = (chat, a, x, ago, extra) => {
    const m = Object.assign({ k: a + ':' + (S.seq++), chat, a, t: now - ago, x, img: false, del: false, got: false, read: false }, extra || {});
    S.msgs.push(m);
    return m;
  };
  const g1 = 'g:aa11bb22cc33dd44', g2 = 'g:ee55ff6677889900';
  S.groups.push({ id: g1, n: 'שיעור ב – חברותות', m: [me, moshe, david, shimon], ad: [me], by: me, created: now - 86400e3 * 3, left: [] });
  S.groups.push({ id: g2, n: 'ועד חדר אוכל', m: [me, avi, rav], ad: [rav], by: rav, created: now - 86400e3 * 5, left: [] });
  msg('main', rav, 'ברוכים הבאים לרשת של הישיבה! 🙂\nכאן כותבים לכולם, בלי אינטרנט.', 7200e3);
  msg('main', avi, 'מישהו מצא מחברת כחולה בבית המדרש? השארתי אותה ליד העמוד אחרי שחרית', 3000e3);
  const pic = msg('main', moshe, 'השיעור של הר"מ מתחיל היום ב-11:30 במקום 11:00', 900e3, { img: true });
  S.images[pic.k] = 'pic';
  const mz = msg('main', david, 'Mazal tov to Avraham!', 300e3);
  msg('main', shimon, 'אמן! מזל טוב', 200e3, { q: { k: mz.k, a: david, x: mz.x, img: false } });
  msg(g1, moshe, 'מי בא לחזור על הסוגיה אחרי מנחה?', 5400e3);
  msg(g1, me, 'אני בפנים 👍', 5300e3);
  msg(g1, shimon, 'גם אני, ליד החלון. @יוסי כהן תביא את הגמרא?', 1500e3, { mn: [me] });
  msg(g2, rav, 'תזכורת: התורנות השבוע של שיעור ג', 86400e3 + 4000e3);
  msg(moshe, moshe, 'אתה בא לסדר א\' היום?', 1800e3);
  msg(moshe, me, 'כן בעזרת השם, אחרי ארוחת בוקר', 1700e3, { got: true, read: true });
  msg(moshe, moshe, 'מעולה, אני שומר לך מקום', 600e3);
  msg(avi, me, 'תודה על הספר!', 86400e3, { got: true });
  S.readAt.main = now - 1000e3; S.readAt[g1] = now - 5350e3; S.readAt[moshe] = now - 1750e3; S.readAt[g2] = now;
  const st = (a, x, ago, bg, img) => { const k = a + ':st' + (S.seq++); S.statuses.push({ a, k, t: now - ago, x, bg: bg || 0, img: !!img }); if (img) S.images[k] = 'pic'; };
  st(moshe, 'בהצלחה לכולם במבחן! 📚', 3600e3, 1);
  st(moshe, 'הבוקר בבית המדרש', 1800e3, 0, true);
  st(shimon, 'מחר אני חזן בשחרית, מי שרוצה ניגון מיוחד שיגיד', 7200e3, 3);
  st(rav, 'שיחה מיוחדת הערב אחרי מעריב', 20000e3, 0);

  const chatOf = (m) => (m.chat === me ? m.a : m.chat);
  const state = () => {
    const s = { joined: S.joined, run: S.run, status: S.status, near: S.near, lastSync: S.lastSync, lastNew: now, syncs: 12, canAdvertise: true, refused: '', update: S.update, lastError: '',
      peers: [{ node: 'a1b2c3d4', u: moshe, seen: now - 20e3, ok: now - 25e3, err: '', rssi: -58 }, { node: 'b2c3d4e5', u: shimon, seen: now - 60e3, ok: now - 400e3, err: 'disconnected 8', rssi: -84 }, { node: '?11:22:33:44:55:66', u: '', seen: now - 900e3, ok: 0, err: 'slow connect', rssi: -90 }] };
    if (S.joined) { s.me = me; s.amAdmin = me === admin; s.count = S.msgs.length; s.banned = false; if (me === admin) s.code = '4831-2207-9154'; }
    return s;
  };
  const changed = () => setTimeout(() => T.N.emit('update', state()), 50);
  const picture = (color) => {
    const face = !!color;
    const c = document.createElement('canvas'); c.width = face ? 192 : 480; c.height = face ? 192 : 300;
    const g = c.getContext('2d');
    if (face) {
      g.fillStyle = color; g.fillRect(0, 0, 192, 192);
      g.fillStyle = 'rgba(255,255,255,.85)'; g.beginPath(); g.arc(96, 78, 36, 0, 7); g.fill();
      g.beginPath(); g.arc(96, 190, 70, Math.PI, 0); g.fill();
    } else {
      const gr = g.createLinearGradient(0, 0, 480, 300); gr.addColorStop(0, '#1F4E8C'); gr.addColorStop(1, '#E8B94A');
      g.fillStyle = gr; g.fillRect(0, 0, 480, 300);
      g.fillStyle = '#fff'; g.font = 'bold 40px sans-serif'; g.textAlign = 'center'; g.fillText('11:30', 240, 165);
    }
    return c.toDataURL('image/jpeg', 0.7).split(',')[1];
  };
  const row = (cid, extra) => {
    const list = S.msgs.filter((m) => chatOf(m) === cid);
    const last = list[list.length - 1];
    const fresh = list.filter((m) => m.a !== me && m.t > (S.readAt[cid] || 0));
    const r = Object.assign({ id: cid, n: '', unread: fresh.length, at: fresh.some((m) => (m.mn || []).indexOf(me) >= 0), t: 0 }, extra || {});
    if (last) Object.assign(r, { t: last.t, from: last.a, mine: last.a === me, x: last.x, img: last.img, del: last.del, got: last.got, read: last.read });
    return r;
  };

  T.sim = {
    S,
    call: (m, a) => {
      switch (m) {
        case 'state': return state();
        case 'env': case 'requestPerms': return S.env;
        case 'view': {
          if (!S.joined) return {};
          const chats = [row('main', { main: true, n: 'ישיבת אור התורה' })];
          S.groups.forEach((g) => { if (g.m.indexOf(me) >= 0) chats.push(row(g.id, { group: true, n: g.n, created: g.created })); });
          [moshe, avi, david, shimon, rav].forEach((p) => { if (S.msgs.some((x) => chatOf(x) === p)) chats.push(row(p)); });
          const sts = {};
          S.statuses.forEach((s) => { (sts[s.a] = sts[s.a] || []).push(Object.assign({ k: s.k, t: s.t, x: s.x, img: s.img, bg: s.bg }, s.a === me ? { views: s.views || [] } : {})); });
          return { me, admin, amAdmin: me === admin, banned: false, netName: 'ישיבת אור התורה', people: T.copy(S.people), chats,
            groups: T.copy(S.groups.filter((g) => g.m.indexOf(me) >= 0)), statuses: Object.keys(sts).map((k) => ({ a: k, items: sts[k] })), count: S.msgs.length };
        }
        case 'chat': return { items: T.copy(S.msgs.filter((x) => chatOf(x) === a.chat).map((x) => Object.assign({ mine: x.a === me }, x, x.del ? { x: '', img: false } : {}))) };
        case 'image': {
          const v = S.images[a.k];
          return { data: !v ? '' : v === 'pic' ? picture() : v.indexOf('face:') === 0 ? picture(v.slice(5)) : v };
        }
        case 'read': S.readAt[a.chat] = Math.max(S.readAt[a.chat] || 0, a.upTo); return {};
        case 'create': case 'join':
          if (m === 'join' && String(a.code || '').replace(/\D/g, '').length !== 12) throw new Error('code');
          S.joined = true; S.people[0].n = a.name; S.people[0].c = a.shiur; changed(); return state();
        case 'profile': {
          const p = S.people[0]; p.n = a.name; p.c = a.shiur; p.ab = a.about;
          if (a.photo === '') p.ph = ''; else if (a.photo) { p.ph = me + ':ph' + (S.seq++); S.images[p.ph] = a.photo; }
          changed(); return state();
        }
        case 'send': {
          const x = msg(a.chat, me, a.x || '', 0);
          if (a.i) { x.img = true; S.images[x.k] = a.i; }
          if (a.q) { const o = S.msgs.filter((y) => y.k === a.q)[0]; if (o) x.q = { k: o.k, a: o.a, x: o.x, img: o.img }; }
          if (a.mn && a.mn.length) x.mn = a.mn;
          changed(); return state();
        }
        case 'status': { const k = me + ':st' + (S.seq++); S.statuses.push({ a: me, k, t: Date.now(), x: a.x, bg: a.bg, img: !!a.i, views: [{ u: moshe, t: Date.now() - 60e3 }, { u: shimon, t: Date.now() - 300e3 }] }); if (a.i) S.images[k] = a.i; changed(); return state(); }
        case 'del':
          S.msgs.forEach((x) => { if (x.k === a.k) x.del = true; });
          S.statuses = S.statuses.filter((s) => s.k !== a.k);
          changed(); return state();
        case 'createGroup': { const gid = 'g:' + Math.random().toString(16).slice(2, 18); S.groups.push({ id: gid, n: a.name, m: [me].concat(a.members), ad: [me], by: me, created: Date.now(), left: [] }); changed(); return { chat: gid }; }
        case 'editGroup': {
          const g = S.groups.filter((x) => x.id === a.g)[0];
          if (a.name) g.n = a.name; if (a.members) g.m = a.members.indexOf(me) < 0 ? [me].concat(a.members) : a.members; if (a.admins) g.ad = a.admins;
          changed(); return state();
        }
        case 'leaveGroup': { const g = S.groups.filter((x) => x.id === a.g)[0]; g.m = g.m.filter((x) => x !== me); changed(); return state(); }
        case 'ban': S.people.forEach((p) => { if (p.id === a.u) p.ban = a.on !== false; }); changed(); return state();
        case 'run': S.run = a.on !== false; S.status = S.run ? 'on' : 'off'; changed(); return state();
        case 'leave': S.joined = false; changed(); return state();
        case 'edit': S.msgs.forEach((x) => { if (x.k === a.k) { x.x = a.x; x.ed = true; } }); changed(); return state();
        case 'takeChat': return { chat: '' };
        case 'statusSeen': return {};
        case 'checkUpdate': S.update.online = 'none'; changed(); return state();
        case 'installUpdate': return { ok: true };
        case 'openLocation': S.env.locationOn = true; return { ok: true };
        case 'openBattery': S.env.batteryFree = true; return { ok: true };
        case 'enableBt': S.env.btOn = true; return { ok: true };
        default: return { ok: true };
      }
    }
  };
})();
