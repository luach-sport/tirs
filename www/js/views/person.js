/* A person's page: photo, name, about, shiur; message; the admin can block. */
(function () {
  'use strict';
  const T = window.T;
  T.V.person = {
    title: 'פרטי איש קשר',
    notabs: true,
    render: (p) => {
      const x = T.D.person(p.id), me = T.D.view && T.D.view.me === p.id;
      const groups = T.D.view ? T.D.view.groups.filter((g) => g.m.indexOf(p.id) >= 0) : [];
      let html = '<div class="info-top">' + T.pic(x, 'xl') + '<h2><bdi>' + T.esc(x.n || 'בלי שם') + '</bdi></h2>' +
        (x.c ? '<span class="muted">' + T.esc(x.c) + '</span>' : '') +
        '<span>' + (x.adm ? '<span class="tag gold">מנהל הרשת</span> ' : '') + (x.ban ? '<span class="tag red">חסום</span>' : '') + '</span>' +
        (x.t && !me ? '<span class="small faint">פעילות אחרונה ' + T.esc(T.ago(x.t)) + '</span>' : '') +
        (!me && !(T.D.view && T.D.view.banned) ? '<div class="info-actions"><button class="btn soft" data-act="go" data-v="chat" data-p=\'' + JSON.stringify({ id: p.id }) + '\'>' + T.ic('chat') + 'הודעה</button></div>' : '') +
        '</div>';
      if (x.ab) html += '<div class="info-block"><div class="lbl">אודות</div><div dir="auto">' + T.esc(x.ab) + '</div></div>';
      if (groups.length) html += '<div class="info-block" style="padding:0"><div class="wa-head">קבוצות משותפות</div>' + groups.map((g) =>
        '<button class="wa-row" data-act="openChat" data-id="' + g.id + '">' + T.chatPic(g.id, 's') + '<span class="body"><span class="name"><bdi>' + T.esc(g.n) + '</bdi></span></span></button>').join('') + '</div>';
      if (me) html += '<div style="padding:10px"><button class="btn soft" data-act="go" data-v="profileEdit">' + T.ic('pencil') + 'עריכת הפרופיל שלי</button></div>';
      else if (T.D.isAdmin() && !x.adm) {
        html += '<div style="padding:10px">' + (x.ban ? '<button class="btn plain" data-act="banOff">' + T.ic('check') + 'ביטול החסימה</button>'
          : '<button class="btn danger" data-act="banOn">' + T.ic('ban') + 'חסימה מהרשת</button>') + '</div>';
      }
      return html;
    }
  };
  const ban = (on) => {
    const id = T.R.cur().p.id, name = T.D.name(id);
    T.confirm(on ? { title: 'לחסום את ' + name + '?', text: 'ההודעות שלו יוסתרו אצל כולם, והטלפון שלו לא יוכל להתחבר לרשת. אפשר לבטל.', ok: 'חסימה', danger: true }
      : { title: 'לבטל את החסימה של ' + name + '?', ok: 'ביטול חסימה' }).then((yes) => {
      if (!yes) return;
      T.N.call('ban', { u: id, on }).then(() => { T.toast(on ? 'נחסם' : 'החסימה בוטלה'); T.D.loadView().then(() => T.R.refresh()); },
        (e) => T.toast('לא הצליח: ' + (e && e.message ? e.message : e)));
    });
  };
  T.A.banOn = () => ban(true);
  T.A.banOff = () => ban(false);
})();
