/* אנשי קשר: everyone in the network. Also "new chat" (pick=true): new group, invite, then the people. */
(function () {
  'use strict';
  const T = window.T;
  let filter = '';

  const people = () => T.D.people().filter((x) => !x.me && (!filter || (x.n + ' ' + x.c + ' ' + (x.ab || '')).indexOf(filter) >= 0))
    .sort((a, b) => (b.adm - a.adm) || a.n.localeCompare(b.n, 'he'));

  const rows = () => {
    const l = people();
    if (!l.length) return '<div class="empty">' + T.ic('people', 'big-i') + '<span class="small">' + (filter ? 'לא נמצא אף אחד' : 'עוד לא פגשת אף אחד מהרשת. כשהטלפון יפגוש טלפונים אחרים, הבחורים יופיעו כאן.') + '</span></div>';
    return l.map((x) => '<button class="wa-row" data-act="contactOpen" data-id="' + x.id + '" data-k="p' + x.id + '">' + T.pic(x) +
      '<span class="body"><span class="line1"><span class="name"><bdi>' + T.esc(x.n) + '</bdi></span>' + (x.adm ? '<span class="tag gold">מנהל</span>' : '') + (x.ban ? '<span class="tag red">חסום</span>' : '') + '</span>' +
      '<span class="sub" dir="auto">' + T.esc(x.ab || x.c || '') + '</span></span></button>').join('');
  };

  T.V.contacts = {
    title: (p) => (p.pick ? 'צ\'אט חדש' : 'אנשי קשר'),
    tab: 'contacts',
    top: (p) => (p.pick ? '' : T.tabTop()),
    render: (p) => {
      const n = T.D.people().filter((x) => !x.me).length;
      return (p.pick ? '' : T.netBar()) + '<div style="padding:8px 10px;background:var(--surface)"><input class="input" id="ct-q" type="search" placeholder="חיפוש לפי שם או שיעור" value="' + T.esc(filter) + '"></div>' +
        '<div class="wa-list list-pad">' +
        '<button class="wa-row" data-act="go" data-v="newGroup" data-k="ng"><span class="ic-round">' + T.ic('group') + '</span><span class="body"><span class="name">קבוצה חדשה</span></span></button>' +
        '<button class="wa-row" data-act="go" data-v="invite" data-k="inv"><span class="ic-round">' + T.ic('share') + '</span><span class="body"><span class="name">הזמנת חברים</span></span></button>' +
        '<button class="wa-row" data-act="openChat" data-id="main" data-k="main">' + T.chatPic('main') + '<span class="body"><span class="name"><bdi>' + T.esc(T.D.netName()) + '</bdi></span><span class="sub">הקבוצה של כל הישיבה</span></span></button>' +
        '<div class="wa-head">' + T.plural(n, 'בחור אחד ברשת', 'בחורים ברשת') + '</div><div id="ct-list">' + rows() + '</div></div>';
    },
    mount: (root) => {
      const q = T.$('#ct-q', root);
      q.addEventListener('input', () => { filter = q.value.trim(); T.$('#ct-list', root).innerHTML = rows(); T.loadPhotos(root); });
    }
  };
  T.A.contactOpen = (el) => {
    const id = el.getAttribute('data-id');
    if (T.R.cur().p.pick) T.R.go('chat', { id }, { replace: true }); else T.R.go('chat', { id });
  };
})();
