/* Starts the app: loads the data, picks the first screen, and listens to the mesh, the back button and the clock. */
(function () {
  'use strict';
  const T = window.T;

  const start = () => {
    T.N.on('update', T.D.onUpdate);
    T.onBack(() => { if (!T.R.back()) T.exitApp(); });
    T.onResume(() => {
      Promise.all([T.D.loadEnv(), T.N.call('state')]).then((r) => { T.D.state = r[1] || T.D.state; return T.D.state.joined ? T.D.loadView() : null; })
        .then(() => T.R.refresh());
    });
    // "5 minutes ago" keeps moving
    setInterval(() => { if (!document.hidden) T.R.refresh(); }, 60000);
    /** A tapped notification opens its chat. */
    const fromNotification = () => T.N.call('takeChat').then((r) => {
      if (r && r.chat && T.D.state.joined) { T.R.go('chats', {}, { root: true }); T.R.go('chat', { id: r.chat }); }
    }, () => {});
    T.onResume(() => setTimeout(fromNotification, 150));
    T.D.loadAll().then(() => {
      T.R.go(T.D.state.joined ? 'chats' : 'welcome', {}, { root: true });
      fromNotification();
    }, (e) => {
      T.$('#screen').innerHTML = '<div class="page"><div class="banner">משהו לא נטען: ' + T.esc(e && e.message ? e.message : e) + '</div></div>';
    });
  };
  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', start); else start();
})();
