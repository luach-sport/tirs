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

  D.loadView = () => T.N.call('view', { max: 300 }).then((v) => { D.view = v && v.people ? v : null; return D.view; });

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
  D.person = (id) => { const p = D.people().filter((x) => x.id === id)[0]; return p || { id, n: '', c: '' }; };
  D.name = (id) => { const p = D.person(id); return p.n || 'בחור שעוד לא נרשם'; };
  D.me = () => D.person(D.view ? D.view.me : D.state.me);
  D.isAdmin = () => !!(D.view ? D.view.amAdmin : D.state.amAdmin);

  D.unreadChats = () => {
    if (!D.view) return 0;
    return D.view.chats.filter((c) => !c.mine && c.t > T.prefs.readAt(c.with)).length;
  };
  D.unreadFeed = () => {
    if (!D.view) return 0;
    const seen = T.prefs.readAt('feed');
    return D.view.posts.filter((p) => p.a !== D.view.me && p.t > seen && !p.del).length;
  };

  /** The picture of a post/message as a data: URL (asked from Android once, then kept). */
  D.image = (k) => {
    if (D.images[k]) return Promise.resolve(D.images[k]);
    return T.N.call('image', { k }).then((r) => {
      const url = r && r.data ? 'data:image/jpeg;base64,' + r.data : '';
      if (url) D.images[k] = url;
      return url;
    });
  };
})();
