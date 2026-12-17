/* What the screens show, fetched from Android and refreshed whenever the mesh says something changed. */
(function () {
  'use strict';
  const T = window.T;
  const D = T.D = { state: {}, view: null, env: {}, images: {} };
  let timer = null;

  D.loadAll = () => Promise.all([T.N.call('state'), T.N.call('env')]).then((r) => {
    D.state = r[0] || {};
    D.env = r[1] || {};
    return D.state.joined ? D.loadView() : null;
  });

  D.loadView = () => T.N.call('view').then((v) => { D.view = v && v.people ? v : null; return D.view; });

  D.loadEnv = () => T.N.call('env').then((e) => { D.env = e || {}; return D.env; });

  /** Android says something changed: refresh soon (once for a burst). */
  D.onUpdate = (s) => {
    D.state = s || D.state;
    clearTimeout(timer);
    timer = setTimeout(() => {
      (D.state.joined ? D.loadView() : Promise.resolve(null)).then(() => T.R.refresh());
    }, 250);
  };

  D.people = () => (D.view ? D.view.people : []);
  D.person = (id) => { const p = D.people().filter((x) => x.id === id)[0]; return p || { id, n: '', c: '', ab: '' }; };
  D.name = (id) => {
    if (D.view && id === D.view.me) return 'אני';
    const p = D.person(id);
    return p.n || 'בחור שעוד לא נרשם';
  };
  D.me = () => D.person(D.view ? D.view.me : D.state.me);
  D.isAdmin = () => !!(D.view ? D.view.amAdmin : D.state.amAdmin);
  D.netName = () => (D.view && D.view.netName) || 'הישיבה';

  D.group = (id) => (D.view ? D.view.groups.filter((g) => g.id === id)[0] : null);
  D.chatRow = (id) => (D.view ? D.view.chats.filter((c) => c.id === id)[0] : null);
  D.chatTitle = (id) => {
    if (id === 'main') return D.netName();
    if (id.indexOf('g:') === 0) { const g = D.group(id); return g ? g.n : 'קבוצה'; }
    return D.name(id);
  };

  /** The chat list: the yeshiva's chat first (pinned), then the newest. */
  D.chats = () => {
    if (!D.view) return [];
    const main = D.view.chats.filter((c) => c.main);
    const rest = D.view.chats.filter((c) => !c.main).sort((a, b) => (b.t || b.created || 0) - (a.t || a.created || 0));
    return main.concat(rest);
  };

  D.unreadChats = () => (D.view ? D.view.chats.filter((c) => c.unread > 0).length : 0);

  // ---------- statuses ----------
  D.statusSeen = (k) => !!T.prefs.get('st.' + k, false);
  D.markStatusSeen = (k) => T.prefs.set('st.' + k, true);
  D.myStatuses = () => { if (!D.view) return []; const s = D.view.statuses.filter((x) => x.a === D.view.me)[0]; return s ? s.items : []; };
  D.otherStatuses = () => (D.view ? D.view.statuses.filter((x) => x.a !== D.view.me) : []);
  D.newStatuses = () => D.otherStatuses().filter((s) => s.items.some((i) => !D.statusSeen(i.k))).length;

  /** The picture of a message/status/profile as a data: URL (asked from Android once, then kept). */
  D.image = (k) => {
    if (D.images[k]) return Promise.resolve(D.images[k]);
    return T.N.call('image', { k }).then((r) => {
      const url = r && r.data ? 'data:image/jpeg;base64,' + r.data : '';
      if (url) D.images[k] = url;
      return url;
    });
  };
})();
