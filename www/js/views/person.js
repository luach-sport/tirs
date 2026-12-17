/* One person: write to them; the admin can block or unblock. */
(function () {
  'use strict';
  const T = window.T;
  T.V.person = {
    title: (p) => T.D.name(p.id),
    render: (p) => {
      const x = T.D.person(p.id), me = T.D.view && T.D.view.me === p.id;
      let html = '<div class="page"><div class="card center" style="display:flex;flex-direction:column;align-items:center;gap:6px">' +
        '<span class="avatar" style="width:64px;height:64px;font-size:1.4em;background:' + T.color(p.id) + '">' + T.esc(T.initials(x.n)) + '</span>' +
        '<h2><bdi>' + T.esc(x.n || 'בלי שם') + '</bdi></h2>' + (x.c ? '<span class="muted">' + T.esc(x.c) + '</span>' : '') +
        '<span>' + (x.adm ? '<span class="tag gold">מנהל הרשת</span> ' : '') + (x.ban ? '<span class="tag red">חסום</span>' : '') + '</span>' +
        (x.t && !me ? '<span class="small faint">פעילות אחרונה ' + T.esc(T.ago(x.t)) + '</span>' : '') +
        (x.posts ? '<span class="small faint">' + T.plural(x.posts, 'פוסט אחד', 'פוסטים') + '</span>' : '') + '</div>';
      if (me) html += '<button class="btn soft" data-act="go" data-v="profileEdit">' + T.ic('user') + 'עריכת הפרופיל שלי</button>';
      else {
        if (!(T.D.view && T.D.view.banned)) html += '<button class="btn" data-act="go" data-v="chat" data-p=\'' + JSON.stringify({ with: p.id }) + '\'>' + T.ic('chat') + 'שליחת הודעה פרטית</button>';
        if (T.D.isAdmin() && !x.adm) {
          html += x.ban ? '<button class="btn plain" data-act="banOff">' + T.ic('check') + 'ביטול החסימה</button>'
            : '<button class="btn danger" data-act="banOn">' + T.ic('ban') + 'חסימה מהרשת</button>';
        }
      }
      return html + '</div>';
    }
  };
  const ban = (on) => {
    const id = T.R.cur().p.id, name = T.D.name(id);
    T.confirm(on ? { title: 'לחסום את ' + name + '?', text: 'הפוסטים שלו יוסתרו אצל כולם, והטלפון שלו לא יוכל להתחבר לרשת. החסימה עוברת בין הטלפונים כמו הודעה, ואפשר לבטל אותה.', ok: 'חסימה', danger: true }
      : { title: 'לבטל את החסימה של ' + name + '?', ok: 'ביטול חסימה' }).then((yes) => {
      if (!yes) return;
      T.N.call('ban', { u: id, on }).then(() => { T.toast(on ? 'נחסם' : 'החסימה בוטלה'); T.D.loadView().then(() => T.R.refresh()); },
        (e) => T.toast('לא הצליח: ' + (e && e.message ? e.message : e)));
    });
  };
  T.A.banOn = () => ban(true);
  T.A.banOff = () => ban(false);
})();
