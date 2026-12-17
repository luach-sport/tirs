/* Private conversations. */
(function () {
  'use strict';
  const T = window.T;
  T.V.chats = {
    title: 'הודעות פרטיות',
    tab: 'chats',
    render: () => {
      const v = T.D.view;
      const chats = v ? v.chats.slice().sort((a, b) => b.t - a.t) : [];
      let html = '<div class="page">';
      if (!(v && v.banned)) html += '<button class="btn soft" data-act="go" data-v="people" data-p=\'{"pick":true}\' data-k="newchat">' + T.ic('plus') + 'הודעה חדשה</button>';
      if (!chats.length) {
        html += '<div class="empty">' + T.ic('chat', 'big-i') + '<b>עוד אין הודעות פרטיות</b><span class="small">הודעה פרטית מוצפנת: היא עוברת דרך טלפונים אחרים, אבל רק מי שקיבל אותה יכול לקרוא.</span></div>';
      } else {
        html += '<div class="list">' + chats.map((c) => {
          const p = T.D.person(c.with), unread = !c.mine && c.t > T.prefs.readAt(c.with);
          const last = (c.mine ? (c.got ? '✓✓ ' : '✓ ') : '') + (c.x || (c.img ? '📷 תמונה' : ''));
          return '<button class="row" data-act="go" data-v="chat" data-p=\'' + JSON.stringify({ with: c.with }) + '\' data-k="c' + c.with + '">' + T.avatar(p) +
            '<span class="grow"><span class="t1"><bdi>' + T.esc(T.D.name(c.with)) + '</bdi></span><span class="t2"' + (unread ? ' style="color:var(--ink);font-weight:600"' : '') + '>' + T.esc(last) + '</span></span>' +
            '<span class="side">' + T.esc(T.ago(c.t)) + (unread ? '<span class="badge">חדש</span>' : '') + '</span></button>';
        }).join('') + '</div>';
      }
      return html + '</div>';
    }
  };
})();
